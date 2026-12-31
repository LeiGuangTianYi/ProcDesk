package cn.local.procdesk;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import cn.local.procdesk.Engine.Row;

public class Main extends Activity {
 static final int WHITE=0xffeeeeef,GRAY=0xff929298,BLUE=0xff528aff;
 LinearLayout top,clean,pickTop,footer;
 TextView count,selectAll,execute;
 boolean picking;
 final Set<String> selected=new HashSet<>();
 LinearLayout body,setup; TextView left,right,status,guide;ListView list;
 List<Row> all=new ArrayList<>(),visible=new ArrayList<>();
 SharedPreferences prefs;
 boolean sys,busy;
 int generation;
 String last="";
 String report=""; long total;
 ExecutorService worker=Executors.newSingleThreadExecutor();
 int d(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 LinearLayout box(boolean vertical){
  LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 void add(LinearLayout l,View v,int w,int h,float weight){
  l.addView(v,new LinearLayout.LayoutParams(w<0?w:d(w),h<0?h:d(h),weight));
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);return v;
 }
 TextView action(LinearLayout l,String s,int size,int color,View.OnClickListener click){
  TextView v=label(s,size,color);v.setGravity(Gravity.CENTER);v.setOnClickListener(click);v.setBackgroundResource(android.R.drawable.list_selector_background);add(l,v,48,48,0);return v;
 }
 LinearLayout pair(LinearLayout l,String title,String sub){
  LinearLayout a=box(true);add(a,label(title,17,WHITE),-1,-2,0);add(a,label(sub,14,GRAY),-1,-2,0);add(l,a,0,-2,1);return a;
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("keep",0);
  ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();
  getSystemService(ActivityManager.class).getMemoryInfo(mi);total=mi.totalMem/1024;
  getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
  body=box(true);body.setBackgroundColor(Color.BLACK);body.setPadding(d(8),d(5),d(8),0);
  setContentView(body);
  pickTop=box(false);add(body,pickTop,-1,58,0);pickTop.setVisibility(View.GONE);
  action(pickTop,"×",28,WHITE,v->mode(false)).setContentDescription("取消多选");
  count=label("选择应用",21,WHITE);add(pickTop,count,0,-2,1);
  selectAll=label("全选",16,BLUE);selectAll.setGravity(Gravity.CENTER);add(pickTop,selectAll,94,48,0);
  selectAll.setOnClickListener(v->{
   if(busy)return;
   boolean full=fullTab();
   for(Row r:visible)if(!locked(r)){if(full)selected.remove(r.key());else selected.add(r.key());}
   updateChoice();adapter.notifyDataSetChanged();
  });
  top=box(false);add(body,top,-1,58,0);
  action(top,"←",27,WHITE,v->finish()).setContentDescription("返回");
  add(top,label("进程管理",21,WHITE),0,-2,1);
  action(top,"↻",25,WHITE,v->refresh()).setContentDescription("刷新");
  Mark multi=new Mark(this,2);add(top,multi,48,48,0);multi.setContentDescription("多选清理");multi.setOnClickListener(v->{if(!busy&&!all.isEmpty())mode(true);});
  action(top,"ⓘ",21,BLUE,v->help()).setContentDescription("说明和磁贴");
  clean=box(false);clean.setPadding(d(21),0,d(4),0);add(body,clean,-1,74,0);
  LinearLayout words=pair(clean,"极致清理","一键结束未保护的第三方和系统应用");
  ((TextView)words.getChildAt(1)).setTextSize(13);
  clean.setOnClickListener(v->batch());
  add(clean,new Stop(this),48,48,0);
  LinearLayout tabs=box(false);add(body,tabs,-1,52,0);
  left=label("第三方应用",17,WHITE);right=label("系统应用",17,GRAY);
  for(TextView t:new TextView[]{left,right}){
   t.setGravity(Gravity.CENTER);add(tabs,t,0,-1,1);
   t.setOnClickListener(v->{sys=v==right;showRows();if(!visible.isEmpty())list.setSelection(0);});
  }
  status=label("",12,GRAY);status.setGravity(Gravity.CENTER);add(body,status,-1,34,0);
  status.setOnClickListener(v->{if(picking)return;if(report.isEmpty())refresh();else new AlertDialog.Builder(this).setTitle("清理结果").setMessage(report).setPositiveButton("知道了",null).show();});
  setup=box(true);setup.setPadding(d(20),d(28),d(20),d(20));
  guide=label("",15,WHITE);guide.setMaxLines(6);guide.setLineSpacing(d(5),1);
  add(setup,guide,-1,-2,0);
  TextView open=label("打开 SukiSU Ultra",16,BLUE);open.setGravity(Gravity.CENTER);
  open.setOnClickListener(v->{try{startActivity(getPackageManager().getLaunchIntentForPackage("com.sukisu.ultra"));}catch(Exception e){toast("请手动打开 Root 管理器");}});
  add(setup,open,-1,60,0);setup.setVisibility(View.GONE);add(body,setup,-1,-2,0);
  list=new ListView(this);list.setDivider(null);list.setAdapter(adapter);add(body,list,-1,0,1);
  footer=box(false);footer.setPadding(d(15),d(12),d(15),d(14));add(body,footer,-1,-2,0);footer.setVisibility(View.GONE);
  TextView cancel=label("取消",16,WHITE);cancel.setGravity(Gravity.CENTER);cancel.setBackground(pill(0xff28282a));add(footer,cancel,0,48,1);cancel.setOnClickListener(v->mode(false));
  add(footer,new View(this),14,1,0);
  execute=label("清理",16,Color.WHITE);execute.setGravity(Gravity.CENTER);execute.setBackground(pill(0xff3478f6));add(footer,execute,0,48,1);
  execute.setOnClickListener(v->{
   if(busy||!picking)return;
   List<Row> rows=new ArrayList<>();
   for(Row r:all)if(selected.contains(r.key())&&!locked(r))rows.add(r);
   if(rows.isEmpty())return;
   mode(false);run(rows);
  });
  list.setOnItemClickListener((p,v,i,id)->{Row r=visible.get(i);if(picking)toggle(r);else details(r);});
  list.setOnItemLongClickListener((p,v,i,id)->{if(picking)toggle(visible.get(i));else protect(visible.get(i));return true;});
  showRows();
 }
 GradientDrawable pill(int color){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(d(26));return g;}
 public void onBackPressed(){if(picking)mode(false);else super.onBackPressed();}
 void mode(boolean on){
  if(on)generation++;
  picking=on;selected.clear();
  top.setVisibility(on?View.GONE:View.VISIBLE);clean.setVisibility(top.getVisibility());
  pickTop.setVisibility(on?View.VISIBLE:View.GONE);footer.setVisibility(pickTop.getVisibility());
  showRows();
 }
 boolean fullTab(){for(Row r:visible)if(!locked(r)&&!selected.contains(r.key()))return false;return true;}
 void toggle(Row r){
  if(busy||locked(r))return;
  if(!selected.add(r.key()))selected.remove(r.key());updateChoice();adapter.notifyDataSetChanged();
 }
 void updateChoice(){
  int n=selected.size(),eligible=0,here=0;
  for(Row r:visible)if(!locked(r)){eligible++;if(selected.contains(r.key()))here++;}
  count.setText(n==0?"选择应用":"已选 "+n+" 个应用");
  selectAll.setVisibility(eligible>0?View.VISIBLE:View.INVISIBLE);
  selectAll.setText(fullTab()?"取消全选":"全选");
  execute.setEnabled(n>0&&!busy);execute.setAlpha(execute.isEnabled()?1f:0.42f);execute.setText(n==0?"清理":"清理 ("+n+")");
  status.setTextColor(GRAY);status.setText("本页已选 "+here+" / "+eligible+"  ·  另一页已选 "+(n-here));
 }
 protected void onResume(){super.onResume();refresh();}
 protected void onDestroy(){worker.shutdown();super.onDestroy();}
 void help(){
  new AlertDialog.Builder(this).setTitle("进程管理").setMessage("按常驻内存 RSS 排序，百分比为占设备总内存的比例。共享内存可能重复计入。\n\n点右上角双勾进入多选，全选仅作用于当前分类，底部清理会结束两栏已选应用。点右侧按钮强行停止整个应用，点应用名称可单独结束指定进程，长按应用可保护或取消保护。系统可能自动重启进程。极致清理会立即结束两栏中未保护的应用，不再询问。关键组件不参与清理。\n\n在控制中心编辑磁贴，添加「进程管理」。需要在 Root 管理器中授权本应用。").setPositiveButton("知道了",null).setNeutralButton("添加磁贴",(a,b)->tile()).show();
 }
 void tile(){
  if(Build.VERSION.SDK_INT>=33)try{
   getSystemService(StatusBarManager.class).requestAddTileService(new ComponentName(this,Quick.class),"进程管理",Icon.createWithResource(this,R.drawable.tile),getMainExecutor(),r->toast(r==2||r==1?"磁贴已添加":"请在控制中心编辑磁贴"));
  }catch(Exception ex){toast("请在控制中心编辑磁贴");}else toast("请在控制中心编辑磁贴");
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 boolean locked(Row r){return !r.reason.isEmpty()||prefs.getBoolean(r.key(),false);}
 void protect(Row r){
  if(!r.reason.isEmpty()){toast(r.reason+"，已保护");return;}
  prefs.edit().putBoolean(r.key(),!locked(r)).apply();showRows();toast(locked(r)?"已保护此应用的全部进程":"已取消保护");
 }
 void showRows(){
  visible.clear();for(Row r:all)if(r.system==sys)visible.add(r);
  for(TextView t:new TextView[]{left,right}){
   boolean selected=(t==right)==sys;t.setTextColor(selected?WHITE:GRAY);
  }
  adapter.notifyDataSetChanged();
  if(picking){
   Set<String> active=new HashSet<>();for(Row r:all)if(!locked(r))active.add(r.key());selected.retainAll(active);updateChoice();return;
  }
  if(!busy&&(!all.isEmpty()||!last.isEmpty())){
   status.setTextColor(last.isEmpty()?GRAY:BLUE);
   status.setText(visible.size()+" 个应用  ·  "+(last.isEmpty()?"按内存排序  ·  长按保护应用":last+"  ›"));
  }
 }
 void refresh(){run(new ArrayList<>());}
 void outcome(List<Row> targets,List<Row> next,String ack,boolean finalCheck){
  int done=0,restarted=0,alive=0,missing=0;
  StringBuilder log=new StringBuilder();String single="";
  for(Row r:targets){
   Row now=null;
   for(Row a:next)if(a.key().equals(r.key()))now=a;
   boolean process=r.parts.isEmpty();
   boolean accepted=ack.contains("\n"+(process?"sent:"+r.pid:"ok:"+r.key())+"\n");
   boolean same=false,again=false;
   if(now!=null)for(Row p:now.parts){
    if(process){if(p.pid==r.pid)same=true;else if(p.name.equals(r.name))again=true;}
    else{again=true;for(Row old:r.parts)if(old.pid==p.pid)same=true;}
   }
   String result;
   if(same){alive++;result="仍在运行";}
   else if(again){restarted++;result="检测到新进程";}
   else if(!accepted){missing++;result="已不在列表，命令未确认";}
   else{done++;result="已结束";}
   String title=r.owner()+r.title;
   single=title+"进程"+result;
   log.append(title).append("  ·  ").append(result).append("\n").append(r.name).append("\n\n");
  }
  String previous=last;
  last=targets.size()==1?single:"已结束 "+done+"  ·  新进程 "+restarted+"  ·  仍在运行 "+alive+(missing>0?"  ·  未确认 "+missing:"");
  report=(finalCheck?"延时复查":"首次复查")+" · "+last+"\n\n"+log;
  if(!finalCheck||!last.equals(previous))toast(last);
 }
 void run(List<Row> targets){
  if(busy)return;
  int ticket=++generation;
  busy=true;last="";report="";setup.setVisibility(View.GONE);status.setText(targets.isEmpty()?"正在读取进程…":"正在结束并核对进程…");
  worker.execute(()->{
   try{
    boolean stopping=!targets.isEmpty();
    String ack=stopping?"\n"+(targets.get(0).parts.isEmpty()?Engine.root(Engine.command(targets)):Engine.stopApps(targets))+"\n":"";
    if(stopping)Thread.sleep(220);
    List<Row> next=Engine.read(this);
    runOnUiThread(()->{
     if(isDestroyed()||ticket!=generation)return;all=next;busy=false;
     if(stopping)outcome(targets,next,ack,false);
     showRows();
     if(!stopping&&next.isEmpty())status.setText("请允许获取已安装应用信息，点此重试");
     if(stopping)body.postDelayed(()->{
      if(isDestroyed()||ticket!=generation||!hasWindowFocus())return;
      worker.execute(()->{
       try{
        List<Row> later=Engine.read(this);
        runOnUiThread(()->{if(!isDestroyed()&&ticket==generation&&(!later.isEmpty()||next.isEmpty())){
         all=later;outcome(targets,later,ack,true);showRows();
        }});
       }catch(Exception e){runOnUiThread(()->{if(ticket==generation)status.setText("延时复查失败，请刷新");});}
      });
     },2300);
    });
   }catch(Exception e){runOnUiThread(()->{
    if(isDestroyed())return;busy=false;all.clear();showRows();
    if(!targets.isEmpty()){status.setText("操作未确认，点击重新读取进程");return;}
    if(e instanceof java.io.IOException){
     status.setText("Root 不可用  ·  点此重试");
     guide.setText("在 SukiSU Ultra 的「超级用户」中搜索「进程管理」，开启 Root 权限。返回此页后将自动刷新。\n\n应用包名  cn.local.procdesk");
     setup.setVisibility(View.VISIBLE);
    }else status.setText("读取失败 · "+e.getClass().getSimpleName()+" · 点此重试");
   });}
  });
 }
 void details(Row r){
  if(busy)return;
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(r.owner()+r.title)
   .setMessage(r.name+"\nUID "+r.uid+"   ·   "+r.parts.size()+" 个进程\n"+mem(r)+"\n\n"+(locked(r)?(r.reason.isEmpty()?"此应用已保护":r.reason+"，已保护"):"强行停止会结束此应用的全部进程，通知和后台任务可能暂停，直到重新打开应用。"))
   .setNegativeButton("取消",null);
  if(!locked(r)){
   b.setNeutralButton("单个进程",(a,i)->{
    String[] lines=new String[r.parts.size()];int j=0;
    for(Row p:r.parts)lines[j++]=p.name+"\nPID "+p.pid+"  ·  "+mem(p);
    new AlertDialog.Builder(this).setTitle("选择要结束的进程").setItems(lines,(x,k)->run(Collections.singletonList(r.parts.get(k)))).setNegativeButton("取消",null).show();
   });
   b.setPositiveButton("强行停止",(a,i)->run(Collections.singletonList(r)));
  }else if(r.reason.isEmpty())b.setNeutralButton("取消保护",(a,i)->protect(r));
  b.show();
 }
 void batch(){
  if(busy)return;
  List<Row> targets=new ArrayList<>();
  for(Row r:all)if(!locked(r))targets.add(r);
  if(targets.isEmpty()){toast("没有可清理的应用");return;}
  run(targets);
 }
 String mem(Row r){return String.format(Locale.US,"%.2f%%,  %.2fM",100.0*r.rss/total,r.rss/1024.0);}
 final BaseAdapter adapter=new BaseAdapter(){
  public int getCount(){return visible.size();}
  public Row getItem(int i){return visible.get(i);}
  public long getItemId(int i){return i;}
  public View getView(int i,View v,ViewGroup p){
   Row r=getItem(i);LinearLayout row=box(false);row.setPadding(d(18),0,d(4),0);row.setMinimumHeight(d(76));
   ImageView icon=new ImageView(Main.this);icon.setImageDrawable(r.info.loadIcon(getPackageManager()));add(row,icon,40,40,0);
   add(row,new View(Main.this),16,1,0);
   String suffix=r.parts.size()>1?"  · "+r.parts.size()+" 个进程":"";
   LinearLayout a=pair(row,r.owner()+r.title+suffix,mem(r));((TextView)a.getChildAt(0)).setTextSize(16);
   if(locked(r)){TextView t=label("保护",12,GRAY);t.setGravity(Gravity.CENTER);add(row,t,48,48,0);}
   else if(picking){boolean checked=selected.contains(r.key());Mark m=new Mark(Main.this,checked?1:0);m.setContentDescription(checked?"已选":"未选");add(row,m,48,48,0);}
   else{Stop s=new Stop(Main.this);s.setFocusable(false);s.setOnClickListener(x->{if(!busy){if(r.system)details(r);else run(Collections.singletonList(r));}});s.setContentDescription("结束 "+r.name);add(row,s,48,48,0);}
   return row;
  }
 };
 static class Mark extends View{
  final int type;
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Mark(Context c,int t){super(c);type=t;p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
  protected void onDraw(Canvas c){
   float z=getWidth()/48f;c.scale(z,z);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
   if(type==2){
    p.setColor(WHITE);
    for(int y:new int[]{18,27}){c.drawLine(14,y,16,y+2,p);c.drawLine(16,y+2,20,y-2,p);c.drawLine(24,y,34,y,p);}
   }else if(type==1){
    p.setStyle(Paint.Style.FILL);p.setColor(0xff3478f6);c.drawCircle(24,24,11,p);
    p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);c.drawLine(19,24,22.5f,27.5f,p);c.drawLine(22.5f,27.5f,29,20.5f,p);
   }else{p.setColor(0xff77777d);c.drawCircle(24,24,10,p);}
  }
 }
 static class Stop extends View{
  final Paint p=new Paint(1);
  Stop(Context c){super(c);p.setColor(WHITE);p.setStyle(Paint.Style.STROKE);}
  protected void onDraw(Canvas c){float z=getWidth()/48f;c.scale(z,z);p.setStrokeWidth(1.6f);c.drawCircle(24,24,9,p);c.drawRect(21.5f,21.5f,26.5f,26.5f,p);}
 }
}
