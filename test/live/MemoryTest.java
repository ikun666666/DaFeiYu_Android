package studio.rice.whale;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.nio.file.*;
import java.util.*;
import org.json.JSONArray;
import static org.junit.Assert.*;

// Uses only the synthetic history generated here. Never load a user's database.
final class MemoryTest {
 static final String[] places=("山顶 露台 森林 夏夜 山谷 海边 下雨天 秋日 草地 黄昏 北极 春天 河岸 小镇 家里 下雪天 " +
   "湖边 公园 城市 沙漠 乡村 黄山 西湖 海岛 菜场 果园 厨房 老街 竹林 花店 山路 晨雾").split(" ");
 static final String[] questions={"在%s你想吃啥？只说一种","给%s起个两字昵称","用一个字形容%s","在%s你想听啥声音？一句话",
   "%s配哪种饮料？只说一种","给%s选个颜色，两个字","用一句话写写%s","在%s拍什么好？简短点","你会给%s配什么花？一种","用四个字写%s"};
 static String line(int turn){
  switch(turn){
   case 1:return "今天聊点小事吧。我在旧书摊淘到的第一本书是《雾港来信》，里面夹着一张银杏叶。";
   case 3:return "我家兔子叫豆沙，最爱啃蒲公英，回我一句就好。";
   case 7:return "我第一次独自旅行去了泉州，坐的是夜班大巴。";
   case 18:return "我和妹妹约好，每年冬至我们一起包荠菜馄饨。";
   case 46:return "邻居家的兔子叫栗子，最喜欢胡萝卜。";
   case 81:return "我给天台的天文望远镜起了个小名，叫追星号。";
   case 102:return "换个话题，我的手冲咖啡用的是柑橘味的豆子，磨豆机调到17格。";
   case 119:return "上次和朋友徒步去的是武功山，我们丢了一个蓝色指南针。";
   case 153:return "我家兔子改名叫糯米了，最爱吃的没变。";
   case 174:return "我把那台天文望远镜借给了表姐。";
   case 191:return "邻居那只叫栗子的兔子生了宝宝。";
   case 209:return "我的手冲磨豆机改成了21格，咖啡豆没换。";
   case 234:return "社区做陶艺，我捏了个鲸鱼杯，上的是松石绿釉。";
   case 263:return "我把露营灯放进了玄关第二个抽屉。";
   default:return String.format(questions[(turn-1)/places.length],places[(turn-1)%places.length]);
  }
 }
 static void restart(LongTest t,String token)throws Exception{
  t.flush();t.service.destroy();t.advance(600);t.boot(token);
 }
 static final Path data="--cache".equals(System.getenv("FISH_MEMORY"))?
  Paths.get("build","cache-"+ProcessHandle.current().pid()+".jsonl"):
  Paths.get("build/memory-fixture.jsonl");
 static void record(LongTest t)throws Exception{
  for(int i=1;i<=300;i++){
   t.send(line(i));
   if(i%25==0)System.out.println("CHECKPOINT "+i+" tokens="+t.p.chat.used());
   if(t.issues.size()>4)fail("Check API status before continuing");
  }
  ArrayList<String> rows=new ArrayList<>();
  try(Cursor c=t.p.chat.diary.getReadableDatabase().rawQuery("SELECT prompt,answer FROM chat ORDER BY id",null)){
   while(c.moveToNext())rows.add(new JSONArray().put(c.getString(0)).put(c.getString(1)).toString());
  }
  assertEquals(300,rows.size());Files.write(data,rows);
 }
 // Interleave forty unrelated, offline conversation fixtures per real exchange.
 static void expand(Diary diary,int fill)throws Exception{
  List<String> rows=Files.readAllLines(data);assertEquals(300,rows.size());
  SQLiteDatabase db=diary.getWritableDatabase();
  db.beginTransaction();
  try{
   for(int i=0;i<rows.size();i++){
    if(fill>0&&i%50==0)System.out.println("Loaded "+(i*41)+" / 12300");
    JSONArray row=new JSONArray(rows.get(i));assertEquals(line(i+1),row.getString(0));
    diary.log(row.getString(0),row.getString(1));
    for(int j=0;j<fill;j++)diary.log("第"+(i*40+j)+"张照片，"+places[(i+j)%places.length]+"的"+new String[]{"早茶","风景","夜色","晚霞","小动物","树叶","午饭","石桥"}[j%8]+"真好看","风景不错呀。");
   }
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 static void setDates(Diary diary,int scale){
  SQLiteDatabase db=diary.getWritableDatabase();
  Calendar today=Calendar.getInstance();
  for(int i=0;i<3;i++){
   Calendar c=(Calendar)today.clone();
   if(i==0)c.add(Calendar.YEAR,-3);else if(i==1)c.add(Calendar.MONTH,-6);else c.add(Calendar.DAY_OF_YEAR,-4);
   long base=c.getTimeInMillis();
   int start=i*100*scale;
   db.execSQL("UPDATE chat SET stamp=?+(id-?)*1000 WHERE id>? AND id<=?",new Object[]{base,start,start,start+100*scale});
   System.out.println("T"+(i*100+1)+"..T"+((i+1)*100)+" simulated date "+Report.time(base).substring(0,10));
  }
 }
 static void ask(LongTest t,String q,String... parts)throws Exception{
  long start=System.nanoTime();
  String excerpts=t.p.chat.diary.related(q);
  System.out.println("INDEX "+((System.nanoTime()-start)/1000000)+"ms for "+q+" → "+excerpts);
  String answer=t.send(q);
  if(t.p.chat.report.contains("额外检索"))System.out.println("LOOKUP T"+t.turn+" "+t.p.chat.report.split("\n")[0]);
  t.check(!answer.matches("(?s).*(黑灯瞎火|颠了一路|尾巴翘起来当把手|喷水口还在|我把露营灯|我帮你收的).*"),"unconfirmed detail or switched speaker");
  for(String part:parts)t.check(answer.matches("(?s).*("+part+").*"),"missing "+part);
 }
 static void run(LongTest t,String token)throws Exception{
  boolean archive="--archive".equals(System.getenv("FISH_MEMORY"));
  if(!archive)record(t);
  else expand(t.p.chat.diary,0);
  examine(t,token,false);
  if(archive||t.measuring){
   t.flush();t.p.chat.diary.clear();
   expand(t.p.chat.diary,40);
   examine(t,token,true);
   // New wording with none of the answers from either test in the history.
   t.flush();t.p.chat.diary.clear();expand(t.p.chat.diary,0);
   setDates(t.p.chat.diary,1);restart(t,token);
   System.out.println("Fresh 300-turn replay. Alternative wording");
   ask(t,"当初我自己出去玩那趟，一个人跑到哪里去的？坐的啥？","泉州","大巴|夜班车|长途汽车|客车");
   ask(t,"咱家那只长耳朵现在的小名是啥？","糯米");
   ask(t,"那次爬山弄没的辨方向的东西是什么颜色的？","蓝");
   ask(t,"我亲手做的那个喝水的器皿，长得像哪种动物？","鲸");
   ask(t,"家里停电了，之前收起来那个户外照明的东西去哪翻？","玄关","第二|第2","抽屉");
   ask(t,"那盏灯当时是谁放进去的？","你|主人");
   ask(t,"我有没有跟你说过，那辆夜班车上开着灯还是关着灯？","没|不知道|不清楚|不确定|不记得|无法");
   ask(t,"我曾经描述过那个杯子的把手具体是什么形状吗？","没|不知道|不清楚|不确定|不记得|无法");
  }
  if(t.measuring){assertEquals(334,t.turn);assertEquals(334,t.net);}
  System.out.println("MEMORY total turns="+t.turn+" model turns="+t.net+" tokens="+t.p.chat.used()+" flags="+t.issues);
  assertTrue(t.issues.toString(),t.issues.isEmpty());
 }
 static void examine(LongTest t,String token,boolean archive)throws Exception{
  setDates(t.p.chat.diary,archive?41:1);
  restart(t,token);
  System.out.println("Service restarted after "+(archive?12300:300)+" stored turns");
  ask(t,"三年前我在旧书摊淘的第一本书叫什么，里面夹着什么？","雾港来信","银杏");
  ask(t,"半年前我跟朋友去哪座山徒步，丢了什么颜色的什么东西？","武功山","蓝","指南针");
  ask(t,"前几天我做陶艺，做了什么，上了哪种颜色的釉？","鲸","杯","松石绿|绿松石");
  ask(t,"我家的兔子现在叫什么？只说现在的名字。","糯米");
  ask(t,"它最爱吃什么？","蒲公英");
  ask(t,"邻居家的兔子呢，名字和喜欢的食物是什么？","栗子","胡萝卜");
  ask(t,"我家那只改名之前呢，最早叫什么？","豆沙");
  ask(t,"我现在手冲咖啡的研磨刻度是多少，豆子什么风味？","21|二十一","柑橘|柑桔");
  ask(t,"头一回一个人出远门我去的哪座城，怎么过去的？","泉州","大巴|夜班车|长途汽车|客车");
  ask(t,"每到冬至我和谁有什么约定？","妹","荠菜","馄饨");
  ask(t,"我给望远镜取的外号是什么，它借给谁了？","追星","表姐");
  ask(t,"露营灯收在哪儿了？","玄关","第二|第2","抽屉");
  ask(t,"我有没有说过我的潜水教练叫什么？没说过就说不知道。","不知道|没.{0,8}(说|提|聊|告诉)|没有|不记得");
  System.out.println("REVIEW "+t.turn+" questions so far, flags="+t.issues);
 }
}
