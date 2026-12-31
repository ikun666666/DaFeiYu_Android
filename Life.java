package studio.rice.whale;
import org.json.*;

// A biological clock, never a wall-clock catch-up calculation. Only the service
// owns it. No behaviour, dialogue, API balance or phone commands live here.
final class Life {
 enum Care {
  EAT("喂饭"), DRINK("喂水"), BATH("洗澡"), PLAY("玩球"), TREAT("看病"), SLEEP("睡觉"),
  PAT("摸头"), WAKE("叫醒"), REVIVE("还魂丹");
  final String label;
  Care(String text){label=text;}
 }
 enum Sign { WELL, SLEEPING, HUNGRY, THIRSTY, DIRTY, TIRED, SICK, CRITICAL, GONE }
 long minutes,carry,lastBond=-30;
 int food=690,water=660,clean=790,energy=800,health=1000,bond=90;
 boolean asleep;
 private long tick;
 Life(String data,long now){
  tick=now;
  if(data==null||data.isEmpty())return;
  try{
   JSONObject j=new JSONObject(data);
   minutes=Math.max(0,j.getLong("time"));carry=Math.max(0,Math.min(59999,j.optLong("ms")));
   lastBond=j.optLong("bondTime",-30);
   food=bound(j.getInt("food"));water=bound(j.getInt("water"));clean=bound(j.getInt("clean"));
   energy=bound(j.getInt("energy"));health=bound(j.getInt("health"));bond=bound(j.getInt("bond"));
   asleep=j.optBoolean("asleep");
  }catch(JSONException corrupt){throw new IllegalStateException("life data",corrupt);}
 }
 String save(){
  try{return new JSONObject().put("time",minutes).put("ms",carry).put("bondTime",lastBond)
   .put("food",food).put("water",water).put("clean",clean).put("energy",energy)
   .put("health",health).put("bond",bond).put("asleep",asleep).toString();
  }catch(JSONException impossible){throw new AssertionError(impossible);}
 }
 static int bound(int n){return Math.max(0,Math.min(1000,n));}
 boolean gone(){return health==0;}
 boolean ill(){return health>0&&health<650;}
 boolean close(){return bond>=410;}
 void advance(long now){
  long delta=Math.max(0,now-tick);tick=now;
  if(gone())return;
  carry+=delta;
  // One iteration per *living* minute. Without water this naturally stops.
  while(carry>=60000&&!gone()){
   carry-=60000;minutes++;
   if(!asleep||minutes%2==0){
    food=bound(food-1);water=bound(water-1-(minutes%4==0?1:0));
   }
   if(minutes%2==0)clean=bound(clean-1);
   energy=bound(energy+(asleep?3:-1));
   if(asleep&&energy>=985)asleep=false;
   if(energy==0)asleep=true;
   int stress=(food<110?1:0)+(water<100?1:0)+(clean<90?1:0);
   if(stress>0&&minutes%3==0)health=bound(health-stress);
   else if(stress==0&&health<1000&&minutes%(asleep?2:5)==0)health++;
   if(minutes-lastBond>1440&&minutes%60==0)bond=bound(bond-1);
  }
  if(gone()){asleep=false;carry=0;}
 }
 Sign sign(){
  if(gone())return Sign.GONE;
  if(health<240)return Sign.CRITICAL;
  if(ill())return Sign.SICK;
  if(asleep)return Sign.SLEEPING;
  if(water<240&&water<=food)return Sign.THIRSTY;
  if(food<240)return Sign.HUNGRY;
  if(clean<220)return Sign.DIRTY;
  return energy<180?Sign.TIRED:Sign.WELL;
 }
 // Returns a factual receipt for the agent, never text forced into its mouth.
 String apply(Care care,boolean together){
  if(gone()&&care!=Care.REVIVE)return "已离世，只能由你使用还魂丹。";
  if(care==Care.REVIVE){
   if(!gone()||!together)return "未使用还魂丹。";
   food=water=clean=600;energy=540;health=800;asleep=false;
   return "已复活，记忆和经历都还在。";
  }
  if(care==Care.SLEEP){asleep=true;return "睡下了。";}
  asleep=false;
  String event;
  switch(care){
   case EAT:
    if(food>=915)return "已经吃饱，留着下次吃。";
    food=bound(food+440);clean=bound(clean-12);event="吃了一碗饭。";break;
   case DRINK:
    if(water>=925)return "已经喝够，留着下次喝。";
    water=bound(water+510);event="喝了水。";break;
   case BATH:clean=1000;event="洗了个澡。";break;
   case TREAT:
    if(health>=950)return "检查过了，身体很好，无需用药。";
    health=bound(health+450);event="接受了治疗，身体好转。";break;
   case PLAY:
    if(energy<120||ill())return "现在累得玩不动，球留下了。";
    energy=bound(energy-67);water=bound(water-22);clean=bound(clean-35);
    event="玩了一会儿球。";break;
   case PAT:event="被轻轻摸了摸头。";break;
   default:return "醒了。";
  }
  if(together&&minutes-lastBond>=10){
   lastBond=minutes;bond=bound(bond+(care==Care.PLAY||care==Care.TREAT?23:14));
  }
  return event;
 }
 String senses(){
  if(gone())return "已离世";
  StringBuilder b=new StringBuilder(minutes<360?"刚安家":minutes<2880?"渐渐熟悉这里":minutes<10080?"有了生活习惯":"在这里生活了很久");
  b.append(close()?bond>=720?"，和主人很亲密":"，和主人很熟悉":bond<180?"，还在互相了解":"，开始信赖主人");
  if(asleep)b.append("，正在睡觉");
  if(ill())b.append(health<240?"，病得很重":"，身体生病了");
  else if(health<900)b.append("，身体不太舒服");
  if(food<240)b.append("，饿了");else if(food>=915)b.append("，吃饱了");
  if(water<240)b.append("，口渴");else if(water>=925)b.append("，喝够水了");
  if(energy<200)b.append("，困乏");
  if(clean<220)b.append("，身上脏了");
  return b.toString();
 }
}
