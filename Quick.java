package cn.local.procdesk;
import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.TileService;
public class Quick extends TileService {
 public void onClick(){
  Runnable open=()->{
   Intent i=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
   if(android.os.Build.VERSION.SDK_INT>=34) startActivityAndCollapse(PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
   else startActivityAndCollapse(i);
  };
  if(isLocked()) unlockAndRun(open);else open.run();
 }
}
