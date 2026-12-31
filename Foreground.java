package studio.rice.whale;

import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.content.pm.*;

import android.os.*;

import java.util.*;
import java.util.concurrent.*;

// The only retained app identifier is the current foreground package in RAM.
// No screen content, history table, chat context or model calls.
final class Foreground {
 final Pet pet;
 final Handler main;
 final ExecutorService reader=Executors.newSingleThreadExecutor();
 boolean enabled,closed,busy,authorized;
 String current;
 final Set<String> launchers=new HashSet<>();
 long lastQuery;
 int generation;
 private final Runnable poll=this::sample,consider=this::avoid;
 Foreground(Pet p){
  pet=p;main=p.chat.main;
  enabled=p.chat.settings.getBoolean("avoid",true);
  refreshHomes();
 }
 void refreshHomes(){
  launchers.clear();
  try{
   PackageManager pm=pet.getPackageManager();
   Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
   for(ResolveInfo r:pm.queryIntentActivities(i,PackageManager.MATCH_DEFAULT_ONLY))
    if(r.activityInfo!=null)launchers.add(r.activityInfo.packageName);
   ResolveInfo home=pm.resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY);
   if(home!=null&&home.activityInfo!=null)launchers.add(home.activityInfo.packageName);
  }catch(RuntimeException ignored){}
 }
 boolean permission(){
  try{
   return pet.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
     android.os.Process.myUid(),pet.getPackageName())==AppOpsManager.MODE_ALLOWED;
  }catch(RuntimeException unavailable){return false;}
 }
 boolean visible(){
  return pet.getSystemService(PowerManager.class).isInteractive()&&!pet.getSystemService(KeyguardManager.class).isKeyguardLocked();
 }
 void restart(){
  main.removeCallbacks(poll);main.removeCallbacks(consider);generation++;current=null;
  authorized=permission();lastQuery=System.currentTimeMillis();
  if(!closed&&enabled)main.postDelayed(poll,500);
 }
 void sample(){
  if(closed||!enabled)return;
  main.removeCallbacks(poll);
  long now=System.currentTimeMillis();
  boolean events=Navigator.active!=null;
  if(!events)authorized=permission();
  boolean active=visible();
  main.postDelayed(poll,events||!authorized?6000:active?1150:3500);
  if(events||!authorized||!active||busy){
   if(!busy)lastQuery=now;
   if(!events&&!authorized&&pet.dock.automatic&&pet.dock.motion==null&&!pet.dock.pulling)pet.dock.restore();
   return;
  }
  int ticket=generation;
  long from=Math.max(now-8000,Math.min(lastQuery,now));lastQuery=now;
  busy=true;
  reader.execute(()->{
   String newest=null;
   try{
    UsageEvents items=pet.getSystemService(UsageStatsManager.class).queryEvents(from,now);
    UsageEvents.Event event=new UsageEvents.Event();
    while(items!=null&&items.hasNextEvent()){
     items.getNextEvent(event);
     if(event.getEventType()==UsageEvents.Event.MOVE_TO_FOREGROUND&&!skip(event.getPackageName()))
      newest=event.getPackageName();
    }
   }catch(RuntimeException unavailable){}
   String pkg=newest;
   main.post(()->{busy=false;if(ticket==generation&&Navigator.active==null&&pkg!=null)changed(pkg);});
  });
 }
 boolean skip(String pkg){
  return pkg==null||pkg.isEmpty()||pkg.equals(pet.getPackageName())||pkg.equals("android")
    ||pkg.matches(".*[.](systemui|permissioncontroller|packageinstaller|inputmethod|keyboard|keyguard|screenshot|screenrecorder|ime)([.].*)?");
 }
 void changed(String pkg){
  if(!enabled||closed||skip(pkg)||pkg.equals(current)||!visible())return;
  current=pkg;main.removeCallbacks(consider);
  // A new package transition, not a stream of repeated window events, arms this.
  main.postDelayed(consider,230);
 }
 void avoid(){
  if(closed||!enabled||current==null||!visible())return;
  Dock d=pet.dock;Talk c=pet.chat;
  if(d.pulling||d.motion!=null){main.postDelayed(consider,450);return;}
  if(launchers.contains(current)){
   if(d.automatic)d.restore();
   return;
  }
  if(d.parked()||pet.home.body.gone())return;
  if(pet.home.touching||pet.home.tray!=null||c.waiting||c.root!=null||c.voice.current!=null||
    c.voice.playback!=null||c.hands.call||c.hands.capturing||d.island.waiting||d.island.askUntil>SystemClock.elapsedRealtime()){
   main.postDelayed(consider,850);return;
  }
  // Do not dismiss an unread reply when an app was opened by a tool.
  if(c.speech.bubble!=null){main.postDelayed(consider,750);return;}
  d.peek();
 }
 void manual(){main.removeCallbacks(consider);}
 String status(){
  if(!enabled)return "自动避让已关闭。手动贴边仍会留下鲸尾。";
  if(Navigator.active==null&&!permission())return "自动避让需要系统的使用情况访问权限。说“开启自动避让”可前往授权。";
  return "自动避让已开启。切换应用时我会在侧边探头，点一下或拖回来就好。手动贴边仍是鲸尾。";
 }
 boolean command(String q){
  String s=q.replaceAll("[，。！ ]","");
  if(s.matches("自动避让|自动避让状态|自动贴边状态")){pet.chat.say(status());return true;}
  if(!s.matches("(开启|打开|启用|关闭|停用|取消)(自动避让|自动贴边)"))return false;
  enabled=s.startsWith("开")||s.startsWith("打")||s.startsWith("启");
  pet.chat.settings.edit().putBoolean("avoid",enabled).apply();
  restart();
  if(!enabled&&pet.dock.automatic)pet.dock.restore();
  if(enabled&&!authorized&&Navigator.active==null){
   pet.chat.hide();
   pet.chat.say("请在系统里允许大肥鱼访问使用情况，只在本机判断应用切换。");
   try{pet.startActivity(new Intent(pet,Access.class).putExtra("usage",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
   catch(RuntimeException e){pet.chat.say("请在系统设置中搜索“使用情况访问权限”，为大肥鱼开启。");}
  }else pet.chat.say(status());
  return true;
 }
 void close(){closed=true;generation++;main.removeCallbacks(poll);main.removeCallbacks(consider);reader.shutdownNow();current=null;}
}
