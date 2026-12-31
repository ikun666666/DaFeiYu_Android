package studio.rice.whale;
import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.concurrent.*;

// Separate from the chat lane: one decision at a time, with an agent-selected
// interval. No UI, arbitrary device actions, payment or account access in the tool set.
final class Mind {
 final Home home;
 final Talk chat;
 final SharedPreferences disk;
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 private static final int LETTER=48206;
 long due;
 Deep current;
 String account="";
 boolean paused;
 Mind(Home h){
  home=h;chat=h.chat;disk=h.disk;
  due=disk.getLong("due",h.body.minutes+8);paused=disk.getBoolean("paused",false);
 }
 String status(){
  return !chat.vault.configured()?"本地生活，未连接模型":paused?"后台模型已暂停":
   "可自主生活，最近一次查询的余额"+(account.isEmpty()?"未知":"为"+account);
 }
 boolean setting(String text){
  if(text.equals("暂停自主生活")||text.equals("恢复自主生活")){
   paused=text.startsWith("暂停");disk.edit().putBoolean("paused",paused).apply();
   if(paused)stop();
   chat.say(paused?"后台模型调用已暂停，身体时间和触摸照料照常。":"恢复自主生活，连接密钥后可自行思考和创作。");return true;
  }
  if(text.equals("自主生活状态")){chat.say(status());return true;}
  return false;
 }
 void schedule(int minutes){
  due=home.body.minutes+minutes;disk.edit().putLong("due",due).apply();
 }
 boolean interruptible(){
  return !chat.dead&&!home.closed&&!home.body.gone()&&!home.touching&&!chat.hands.call&&!chat.hands.guest&&
    !chat.waiting&&chat.voice.current==null&&chat.voice.playback==null&&chat.root==null&&home.tray==null&&
    SystemClock.elapsedRealtime()-home.lastTouch>=60000;
 }
 void consider(){
  if(paused||current!=null||home.body.minutes<due||!interruptible()||!chat.vault.configured())return;
  String mode=chat.settings.getString("mode","自动");
  boolean save=mode.equals("省电");
  String memory=home.body.senses()+"。"+home.journal.recall("",18)+"。"+chat.cacheToday();
  int limit=chat.settings.getInt("limit",-1);
  int turns=limit<0?(save?1:4):Math.min(4,limit);
  Deep client=chat.choices.client("",false);client.json=true;
  current=client;chat.logs.event("后台思考 · "+client.effort);
  // Also prevents retry storms after a process restart or network error.
  schedule(save?180:60);
  worker.execute(()->{
   try{
    String key=chat.vault.read();
    String balance=client.balance(key);
    if(client.stopped)return;
    if(!balance.startsWith("账户可用")){
     deliver(client,balance,null);return;
    }
    String history=turns==0?"":Report.safe(chat.diary.recall("",turns,0));
    String prompt=Intentions.reflectionPrompt(chat.diary.trait,memory+"\n近期对话摘录 "+Recall.cut(history,1050)+
     "\n自己的作品 "+chat.diary.titles(4),balance,mode);
    JSONArray messages=new JSONArray().put(Deep.message("system",prompt)).put(Deep.message("user","现在由你自己决定，用 JSON 回答。"));
    String result=client.stream(key,messages,save?400:720,false,t->{});
    if(!client.stopped)deliver(client,balance,Intentions.own(result));
   }catch(Exception bad){
    chat.main.post(()->{
     if(current!=client)return;
     current=null;chat.countUsage(client,Talk.Source.AUTONOMOUS);
     chat.logs.event("自主思考未完成，将延后重试");
    });
   }
  });
 }
 void deliver(Deep client,String balance,Intentions intent){
  chat.main.post(()->{
   if(current!=client||client.stopped||home.closed)return;
   current=null;chat.countUsage(client,Talk.Source.AUTONOMOUS);
   account=balance;
   if(intent==null){schedule(360);return;}
   if(!interruptible()||paused){schedule(15);return;}
   enact(intent);
  });
 }
 void enact(Intentions intent){
  boolean save="省电".equals(chat.settings.getString("mode","自动"));
  schedule(save?Math.max(120,intent.after):intent.after);
  home.journal.reflect(intent.notes);
  chat.logs.event("自主思考结束");
  switch(intent.kind){
   case "idle":break;
   case "wave":if(!home.body.asleep)home.pet.view.wave();break;
   case "study":case "write":case "page":
    chat.tasks.independent(intent);break;
   default:home.interact(Life.Care.valueOf(intent.kind.toUpperCase(java.util.Locale.ROOT)),false);break;
  }
  if(!intent.words.isEmpty()&&!home.body.asleep)message(intent.words);
 }
 void message(String words){
  if(home.closed||home.body.gone()||chat.hands.guest)return;
  long last=disk.getLong("letterWhen",-120);
  if(home.body.minutes-last<120)return;
  String text=Report.safe(words);
  disk.edit().putString("letter",text).putLong("letterWhen",home.body.minutes).apply();
  home.journal.add("主动留言给主人 · "+text);
  if(!chat.hands.locked()&&home.pet.getSystemService(PowerManager.class).isInteractive()&&!home.pet.dock.parked()
    &&chat.speech.bubble==null&&interruptible()){
   chat.respond(text,chat.preferences(),false);return;
  }
  try{
   NotificationManager nm=home.pet.getSystemService(NotificationManager.class);
   if(!nm.areNotificationsEnabled())return;
   nm.createNotificationChannel(new NotificationChannel("letters","大肥鱼的悄悄话",NotificationManager.IMPORTANCE_DEFAULT));
   PendingIntent open=PendingIntent.getService(home.pet,3,new Intent(home.pet,Pet.class).setAction("letter"),PendingIntent.FLAG_IMMUTABLE);
   Notification hint=new Notification.Builder(home.pet,"letters").setSmallIcon(android.R.drawable.star_on)
    .setContentTitle("大肥鱼").setContentText("有一条新消息").build();
   nm.notify(LETTER,new Notification.Builder(home.pet,"letters").setSmallIcon(android.R.drawable.star_on)
    .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hint).setContentTitle("大肥鱼")
    .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(open).build());
  }catch(RuntimeException e){chat.logs.event("系统未能显示留言通知");}
 }
 void readLetter(){
  chat.main.postDelayed(()->{
   if(home.closed||chat.hands.guest||chat.hands.locked()||home.body.gone()||chat.waiting)return;
   String words=disk.getString("letter","");
   if(!words.isEmpty())chat.say(words);
  },550);
 }
 void stop(){
  if(current!=null){current.stop();current=null;}
  chat.tasks.cancelIndependent();
 }
 void forget(){
  stop();home.journal.forgetConversation();
  disk.edit().remove("letter").apply();
  home.pet.getSystemService(NotificationManager.class).cancel(LETTER);
 }
 void resetAccount(){stop();account="";schedule(8);}
 void close(){stop();worker.shutdownNow();}
}
