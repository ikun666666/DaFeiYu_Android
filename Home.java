package studio.rice.whale;
import android.content.SharedPreferences;
import android.os.SystemClock;
import static studio.rice.whale.Life.Care;
import static studio.rice.whale.Life.Sign;

// Single writer for the pet's body and autobiographical memory (main thread).
final class Home {
 final Pet pet;
 final Talk chat;
 final Life body;
 final Journal journal;
 final SharedPreferences disk;
 final Mind mind;
 CareTray tray;
 boolean closed,touching;
 long lastTouch;
 private final Runnable beat=this::tick;
 Home(Pet p){
  pet=p;chat=p.chat;disk=p.getSharedPreferences("home",0);
  long now=SystemClock.elapsedRealtime();
  body=new Life(disk.getString("body",null),now);
  journal=new Journal(disk);
  mind=new Mind(this);
  lastTouch=now;
 }
 void start(){sync();pet.view.activity();chat.main.postDelayed(beat,60000);}
 void checkpoint(){disk.edit().putString("body",body.save()).apply();}
 void sync(){
  Sign before=body.sign();boolean sleeping=body.asleep;
  body.advance(SystemClock.elapsedRealtime());
  Sign after=body.sign();
  if(after!=before){
   if(after==Sign.GONE){
    dismiss();mind.stop();chat.hands.wake=false;chat.hands.endCall();chat.halt();chat.hide();chat.speech.dismiss();
    chat.tasks.command("停止所有任务",false);pet.dock.restore();
    journal.add("病重后离世。");
   }else if(after==Sign.CRITICAL||after==Sign.SICK)journal.add(body.senses());
  }
  if(sleeping!=body.asleep)journal.add(body.asleep?"太累，睡着了。":"睡醒了。");
  pet.view.condition(after,body.asleep);
 }
 void tick(){
  if(closed)return;
  chat.main.removeCallbacks(beat);
  sync();checkpoint();mind.consider();
  chat.main.postDelayed(beat,60000);
 }
 void touched(){lastTouch=SystemClock.elapsedRealtime();pet.view.activity();}
 void reveal(){
  if(closed||pet.dock.parked()||chat.root!=null)return;
  sync();touched();
  if(tray!=null){dismiss();return;}
  if(!chat.waiting)chat.speech.dismiss();
  tray=new CareTray(this);tray.show();
 }
 void dismiss(){if(tray!=null)tray.close();}
 String interact(Care care,boolean together){
  if(closed)return "";
  if(together)touched();
  dismiss();sync();
  if(body.gone()&&care!=Care.REVIVE)return "需要还魂丹。";
  if(care==Care.REVIVE&&(!body.gone()||!together))return "未使用还魂丹。";
  boolean declined=(care==Care.EAT&&body.food>=915)||(care==Care.DRINK&&body.water>=925)||
                   (care==Care.PLAY&&(body.energy<120||body.ill()));
  String event=body.apply(care,together);
  journal.add((together?"和主人一起 · ":"自己 · ")+event);
  pet.view.condition(body.sign(),body.asleep);
  pet.view.reaction(care,declined,body.close());
  checkpoint();return event;
 }
 void entered(){
  dismiss();touched();sync();
  if(body.asleep)interact(Care.WAKE,true);
 }
 String context(String q){
  return "身体感受 "+body.senses()+"。"+mind.status()+"。"+journal.recall(q,8);
 }
 void close(){
  closed=true;chat.main.removeCallbacks(beat);dismiss();mind.close();
  body.advance(SystemClock.elapsedRealtime());checkpoint();
 }
}
