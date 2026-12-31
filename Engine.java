package cn.local.procdesk;
import android.content.*;
import android.content.pm.*;
import android.provider.Settings;
import android.app.ActivityManager;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

final class Engine {
 static class Row {
  ApplicationInfo info;
  String name,title,reason="";
  int uid,pid,rss;
  boolean system;
  List<Row> parts=new ArrayList<>();
  String owner(){return uid/100000==999?"分身 · ":uid>=100000?"用户 "+uid/100000+" · ":"";}
  String key(){return uid+"/"+info.packageName;}
 }
 static String root(String cmd) throws Exception {
  Process p=new ProcessBuilder("su","-c",cmd).redirectErrorStream(true).start();
  ByteArrayOutputStream data=new ByteArrayOutputStream();
  Thread t=new Thread(()->{try(InputStream i=p.getInputStream()){
   byte[] buf=new byte[8192];int n;while((n=i.read(buf))>0)data.write(buf,0,n);
  }catch(IOException ignored){}});
  t.start();
  if(!p.waitFor(30,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Root 请求超时");}
  t.join(1500);
  if(p.exitValue()!=0||t.isAlive())throw new IOException("Root 命令未完成");
  return data.toString("UTF-8");
 }
 static final String SNAP="test \"$(id -u)\" = 0 || exit 1; ps -A -o UID,PID,RSS,NAME";
 static List<Row> read(Context c) throws Exception {
  PackageManager pm=c.getPackageManager();
  Map<String,ApplicationInfo> apps=new HashMap<>();
  Map<Integer,Integer> counts=new HashMap<>();
  for(ApplicationInfo a:pm.getInstalledApplications(0)){
   apps.put(a.packageName,a);
   counts.put(a.uid,counts.getOrDefault(a.uid,0)+1);
  }
  Set<String> critical=new HashSet<>(Arrays.asList(c.getPackageName(),"com.sukisu.ultra","com.android.systemui","com.android.phone","com.android.providers.media.module","com.android.providers.downloads","com.android.providers.contacts","com.android.bluetooth","com.miui.home","com.miui.securitycenter","com.miui.powerkeeper","com.android.permissioncontroller","com.google.android.permissioncontroller","com.android.nfc","com.xiaomi.xmsf","com.miui.securitycore","com.android.networkstack","com.google.android.networkstack","com.android.settings","com.google.android.gms","com.android.shell","com.android.keychain","com.android.providers.settings","com.android.incallui","com.android.server.telecom","com.android.vending","com.miui.miwallpaper","com.android.deskclock","com.android.dialer","com.google.android.dialer","com.android.contacts","moe.shizuku.privileged.api"));
  ResolveInfo home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
  if(home!=null)critical.add(home.activityInfo.packageName);
  for(String k:new String[]{"default_input_method","enabled_accessibility_services","enabled_notification_listeners","always_on_vpn_app"}){
   String v;try{v=Settings.Secure.getString(c.getContentResolver(),k);}catch(SecurityException denied){continue;}
   if(v!=null)for(String item:v.split(":"))critical.add(item.split("/",2)[0]);
  }
  List<Row> out=new ArrayList<>();
  String raw=root(SNAP);
  if(!raw.contains("RSS"))throw new IOException();
  for(String l:raw.split("\n")){
   String[] a=l.trim().split("\\s+");
   if(a.length!=4||!a[3].matches("[a-zA-Z0-9_.$:]+"))continue;
   ApplicationInfo ai=apps.get(a[3].split(":",2)[0]);
   if(ai==null)continue;
   Row r=new Row();r.info=ai;r.name=a[3];
   try{r.uid=Integer.parseInt(a[0]);r.pid=Integer.parseInt(a[1]);r.rss=Integer.parseInt(a[2]);}catch(Exception ex){continue;}
   int user=r.uid/100000;
   if((user!=0&&user!=999)||r.uid%100000!=ai.uid||r.pid<=1)continue;
   r.title=ai.loadLabel(pm).toString();
   r.system=(ai.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
   if(ai.uid<10000||counts.get(ai.uid)>1||critical.contains(ai.packageName)||(ai.flags&ApplicationInfo.FLAG_PERSISTENT)!=0)
    r.reason="关键组件或共享 UID";
   out.add(r);
  }
  Map<String,Row> groups=new HashMap<>();
  for(Row r:out){
   Row g=groups.get(r.key());
   if(g==null){
    g=new Row();g.info=r.info;g.name=r.info.packageName;g.title=r.title;g.uid=r.uid;g.reason=r.reason;g.system=r.system;groups.put(r.key(),g);
   }
   g.parts.add(r);g.rss+=r.rss;
  }
  out=new ArrayList<>(groups.values());
  out.sort((a,b)->Integer.compare(b.rss,a.rss));
  return out;
 }
 static String stopApps(List<Row> rows) throws Exception {
  StringBuilder b=new StringBuilder("test \"$(id -u)\" = 0 || exit 1\n");
  for(Row r:rows){
   String pkg=r.info.packageName;int user=r.uid/100000;
   if(!r.reason.isEmpty()||r.uid%100000<10000||!pkg.matches("[a-zA-Z0-9_.]+")||(user!=0&&user!=999))continue;
   b.append("cmd activity force-stop --user ").append(user).append(" '").append(pkg).append("' && echo ok:").append(r.key()).append("\n");
  }
  return root(b.append("exit 0").toString());
 }
 static String command(List<Row> rows){
  StringBuilder b=new StringBuilder("test \"$(id -u)\" = 0 || exit 1\n");
  b.append("stop_one(){ p=$1; u=$2; n=$3; [ -r /proc/$p/status ] || return; read actual rest < /proc/$p/comm || return; uid=$(awk '/^Uid:/{print $2}' /proc/$p/status 2>/dev/null); [ \"$uid\" = \"$u\" ] || return; name=$(tr '\\000' '\\n' < /proc/$p/cmdline 2>/dev/null | head -n 1); [ \"$name\" = \"$n\" ] || return; kill -9 \"$p\" 2>/dev/null && echo sent:$p; }\n");
  for(Row r:rows)if(r.reason.isEmpty()&&r.pid>1&&r.uid%100000>=10000&&r.name.matches("[a-zA-Z0-9_.$:]+"))
   b.append("stop_one ").append(r.pid).append(" ").append(r.uid).append(" '").append(r.name).append("'\n");
  return b.append("exit 0").toString();
 }
}
