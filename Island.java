package studio.rice.whale;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;

// Only System UI can present a live update. Never draw a replacement above the pet.
final class Island {
 static final int ID=0x5748;
 static final String CHANNEL="island_timer";
 final Pet pet;
 final Handler main=new Handler(Looper.getMainLooper());
 final Runnable tick=this::sync;
 long due,askUntil,started;
 int seconds,epoch,attempt,access;
 boolean confirmed,waiting,spoken;
 String prompt;
 Island(Pet p){pet=p;}
 NotificationManager manager(){return pet.getSystemService(NotificationManager.class);}
 boolean allowed(){
  try{return Build.VERSION.SDK_INT>=36&&Api36.allowed(manager());}
  catch(RuntimeException|LinkageError e){return false;}
 }
 String permissions(){
  if(Build.VERSION.SDK_INT<36)return "系统实时通知需要 Android 16 或更高版本";
  boolean notify=manager().areNotificationsEnabled();
  String live;
  try{live=Api36.allowed(manager())?"允许":"未允许";}catch(RuntimeException|LinkageError ex){live="读取失败";}
  NotificationChannel channel=manager().getNotificationChannel(CHANNEL);
  return "应用通知"+(notify?"开启":"关闭")+"，实时活动"+live+"，倒计时通知渠道"+(channel==null?"未创建":channel.getImportance()<=NotificationManager.IMPORTANCE_MIN?"受限":"可用");
 }
 boolean channelBlocked(){
  NotificationChannel ch=manager().getNotificationChannel(CHANNEL);
  return ch!=null&&ch.getImportance()<=NotificationManager.IMPORTANCE_MIN;
 }
 String status(){
  String last=pet.chat.settings.getString("islandLast","还没有尝试。");
  return permissions()+"。\n"+(Build.VERSION.SDK_INT<36?"我可以贴边或完全隐藏。":!manager().areNotificationsEnabled()||channelBlocked()||!allowed()?"可以让我打开系统岛设置。":"可以申请倒计时实时活动。是否在前摄旁显示由系统决定。")
   +"\n上次结果 · "+last;
 }
 void settings(){request(-1,null,false);}
 void request(int duration,String q,boolean voice){
  stop();
  Talk chat=pet.chat;
  seconds=duration;prompt=q;spoken=voice;epoch=chat.serial;waiting=true;
  chat.logs.event("请求实时活动 · "+permissions()+" · "+duration+"秒");
  if(Build.VERSION.SDK_INT<36){reply("这个安卓版本不支持实时通知。我可以贴到侧边，或者完全隐藏。");return;}
  if(duration<0||!manager().areNotificationsEnabled()||channelBlocked()||!allowed()){
   chat.say(!manager().areNotificationsEnabled()?"需要你允许应用通知，才能申请实时活动。":"请检查实时活动和倒计时通知权限。");
   try{
    pet.startActivity(new Intent(pet,Access.class).putExtra("island",++access).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    return;
   }catch(RuntimeException ex){pet.chat.logs.event("权限页面不可用 "+ex.getClass().getSimpleName());}
  }
  proceed();
 }
 // At most one visit per permission per request. Recheck the effective settings on return.
 void permission(Activity page,int id,int step){
  if(!waiting||id!=access||pet.chat.serial!=epoch){page.finish();return;}
  try{
   Intent target=null;int next=0;
   if(!manager().areNotificationsEnabled()){
    if(step==0&&page.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!pet.chat.settings.getBoolean("askedNotice",false)){
     pet.chat.settings.edit().putBoolean("askedNotice",true).apply();
     page.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);return;
    }
    if(step==0){target=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);next=8;}
   }else if(channelBlocked()){
    if(step<9){target=new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID,CHANNEL);next=9;}
   }else if(step<10&&(!allowed()||seconds<0&&step==0)){
    target=new Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS);next=10;
   }
   if(target!=null){
    target.putExtra(Settings.EXTRA_APP_PACKAGE,pet.getPackageName());
    try{page.startActivityForResult(target,next);}
    catch(ActivityNotFoundException e){
     page.startActivityForResult(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,pet.getPackageName()),10);
    }
    return;
   }
  }catch(RuntimeException e){pet.chat.logs.event("权限页返回 "+e.getClass().getSimpleName());}
  page.finish();proceed();
 }
 void proceed(){
  pet.chat.logs.event("权限复查 · "+permissions());
  if(seconds<0){waiting=false;pet.chat.respond(status(),pet.chat.preferences(),spoken);return;}
  if(!manager().areNotificationsEnabled()){reply("应用通知还没开，无法发送实时活动。我留在桌面。");return;}
  if(channelBlocked()){reply("倒计时通知被限制了。需要允许该通知并提高重要程度。");return;}
  started=SystemClock.elapsedRealtime();
  if(seconds>0)due=started+seconds*1000L;
  else for(Tasks.Job j:pet.chat.tasks.jobs.values())
   if(!j.done&&j.plan.kind.equals("remind"))due=IslandTime.pick(started,due,j.due);
  if(due==0){
   askUntil=started+90000;
   reply("系统岛需要进行中的任务。想让我离开多久？到时间我就回来。");return;
  }
  try{
   Api36.post(pet,manager(),due-started,seconds>0);
   pet.chat.logs.event("已提交倒计时通知，等待系统确认");
   pet.chat.say("正在确认系统有没有接收实时活动…");
   main.postDelayed(tick,180);
  }catch(RuntimeException|LinkageError e){
   pet.chat.logs.event("提交通知失败 "+e.getClass().getSimpleName());
   stopNotice();reply("没能发出倒计时通知。我留在桌面。");
  }
 }
 int followUp(String raw,boolean voice){
  long until=askUntil;askUntil=0;
  if(SystemClock.elapsedRealtime()>=until)return 0;
  String t=Berth.normalize(raw,voice);
  if(t.matches("试试|演示|演示看看"))return 8;
  return IslandTime.seconds("上岛"+t.replaceFirst("^(?:就|那就|先)",""));
 }
 void report(String s){pet.chat.logs.event("系统岛 · "+s);pet.chat.settings.edit().putString("islandLast",s).apply();}
 void reply(String text){
  waiting=false;report(text);pet.dock.last=text;
  if(pet.chat.serial==epoch){
   pet.chat.action(prompt,text);pet.chat.respond(text,pet.chat.preferences(),spoken);
  }
  prompt=null;
 }
 void stopNotice(){
  main.removeCallbacks(tick);
  if(due!=0)try{manager().cancel(ID);}catch(RuntimeException ignored){}
  due=0;confirmed=false;attempt=0;
 }
 void stop(){access++;stopNotice();waiting=false;prompt=null;askUntil=0;}
 void sync(){
  main.removeCallbacks(tick);
  Dock dock=pet.dock;
  if(due==0||pet.chat.dead)return;
  if(!confirmed&&(!waiting||pet.chat.serial!=epoch||dock.parked())){stop();return;}
  long remaining=due-SystemClock.elapsedRealtime();
  if(remaining<=0){
   if(confirmed)dock.restore();
   else {stopNotice();reply("倒计时已结束，系统没有确认实时活动。");}
   return;
  }
  int state=-1;
  try{state=Api36.state(manager());}catch(RuntimeException|LinkageError ignored){}
  if(!confirmed){
   pet.chat.logs.event("检查实时通知 "+(++attempt)+" · "+(state==2?"已提升":state==1?"普通通知":state==0?"未找到":"状态未知"));
   if(state!=2){
    if(attempt<5){main.postDelayed(tick,Math.min(remaining,attempt*300L));return;}
    stopNotice();
    reply(state==1?"系统只显示了普通通知。我已撤回上岛申请，留在桌面。":"没查到已提升的实时活动。我留在桌面，原来的提醒不受影响。");return;
   }
   confirmed=true;waiting=false;
   report("安卓已提升为实时活动，无法确认前摄位置。");
   dock.park(Berth.TOP,pet.p.x,pet.p.y,prompt,spoken);prompt=null;
  }else if(state==0||state==1){
   report("实时活动已消失或降级，自动返回。");dock.restore();return;
  }
  main.postDelayed(tick,Math.min(remaining,3000));
 }
 static final class Api36 {
  static boolean allowed(NotificationManager nm){return nm.canPostPromotedNotifications();}
  static int state(NotificationManager nm){
   for(StatusBarNotification s:nm.getActiveNotifications())
    if(s.getId()==ID)return (s.getNotification().flags&Notification.FLAG_PROMOTED_ONGOING)!=0?2:1;
   return 0;
  }
  static void post(Pet pet,NotificationManager nm,long duration,boolean back){
   NotificationChannel channel=new NotificationChannel(CHANNEL,"上岛倒计时",NotificationManager.IMPORTANCE_LOW);
   channel.setSound(null,null);channel.setShowBadge(false);nm.createNotificationChannel(channel);
   if(nm.getNotificationChannel(CHANNEL).getImportance()<=NotificationManager.IMPORTANCE_MIN)throw new IllegalStateException();
   PendingIntent restore=PendingIntent.getService(pet,2,new Intent(pet,Pet.class).setAction("restore"),PendingIntent.FLAG_IMMUTABLE);
   Bundle extras=new Bundle();extras.putBoolean("android.requestPromotedOngoing",true);
   Notification n=new Notification.Builder(pet,CHANNEL).setSmallIcon(R.drawable.whale_timer)
    .setContentTitle(back?"大肥鱼 · 返回倒计时":"大肥鱼 · 提醒倒计时")
    .setContentText(back?"计时结束自动回来，也可以点此提前召回":"点此召回大肥鱼，原提醒继续计时")
    .setWhen(System.currentTimeMillis()+duration).setUsesChronometer(true).setChronometerCountDown(true)
    .setShowWhen(true).setOnlyAlertOnce(true).setOngoing(true).setContentIntent(restore)
    .setTimeoutAfter(duration).setVisibility(Notification.VISIBILITY_PRIVATE).addExtras(extras).build();
   try{
    if(!n.hasPromotableCharacteristics()){
     Notification legacy=Notification.Builder.recoverBuilder(pet,n.clone()).setColorized(true).build();
     if(legacy.hasPromotableCharacteristics())n=legacy;
    }
    if(pet.chat!=null)pet.chat.logs.event("符合实时通知结构 "+n.hasPromotableCharacteristics());
   }catch(RuntimeException|LinkageError ignored){}
   nm.notify(ID,n);
  }
 }
}
