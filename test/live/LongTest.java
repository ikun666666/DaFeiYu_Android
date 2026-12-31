package studio.rice.whale;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import java.net.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

// Paid, opt-in, single conversation. Keep testing after an unsatisfactory turn.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=36)
public class LongTest {
 Pet p;ServiceController<Pet> service;
 int turn,net;
 // Conservative 2026-12 Flash peak prices, in 10^-8 CNY. Only the paid
 // benchmark uses this stop threshold. Includes all lookups in a turn.
 long flashCost;
 void meter(Deep client){
  Deep.Usage u=client.usage;
  assertEquals("deepseek-flash",client.model);
  assertEquals("low",client.effort);
  assertTrue("missing cache usage",u.calls>0&&u.measured==u.calls&&u.hit+u.miss==u.input);
  assertEquals(u.input+u.output,client.tokens);
  flashCost+=4*u.hit+200*u.miss+800*u.output;
  if(flashCost>=42000000L)fail("Flash benchmark reached its CNY 0.42 peak-price estimate. Stopped before the next turn.");
 }
 final boolean measuring="--cache".equals(System.getenv("FISH_MEMORY"));
 List<String> issues=new ArrayList<>();
 void advance(long ms){shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
 void check(boolean ok,String issue){if(!ok){issues.add(turn+" "+issue);System.out.println("CHECK "+turn+" "+issue);}}
 void boot(String token){
  service=Robolectric.buildService(Pet.class).create();p=service.get();
  android.webkit.WebView view=(android.webkit.WebView)p.view.getChildAt(0);
  view.getWebChromeClient().onReceivedTitle(view,"READY");
  p.chat.vault.token=token;
  try{p.chat.choices.updateModels(new Deep());}catch(Exception e){throw new AssertionError("could not load models",e);}
  assertEquals("low",p.chat.choices.client("早上好",false).effort);
  shadowOf(p.getSystemService(NotificationManager.class)).setNotificationsEnabled(true);
  shadowOf(p.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,63);
 }
 void flush()throws Exception{p.chat.local.submit(()->{}).get(12,TimeUnit.SECONDS);advance(90);}
 String send(String q)throws Exception{
  int n=++turn;long start=System.nanoTime();
  p.chat.submit(q);
  Deep request=p.chat.call;
  if(p.chat.waiting)net++;
  String mode=p.chat.call==null?"local":p.chat.call.effort;
  long until=start+TimeUnit.SECONDS.toNanos(70);
  while(p.chat.waiting&&System.nanoTime()<until){Thread.sleep(40);advance(30);}
  long finish=System.nanoTime();
  assertFalse("model timeout",p.chat.waiting);
  if(request!=null&&(measuring||request.usage.calls>0)){
   Deep.Usage u=request.usage;
   long first=request.firstContentAt>0?(request.firstContentAt-start)/1000000:-1;
   System.out.printf(Locale.ROOT,"METRIC %d %d %d %d %d %d %d %d %d %d %s %s%n",n,u.calls,u.measured,u.input,u.hit,u.miss,u.output,request.tokens,first,(finish-start)/1000000,request.model,mode);
   if(measuring){
    meter(request);
    check(first>0,"no text content");
   }
  }
  advance(780);flush();
  String line=p.dock.parked()?p.dock.result():p.chat.displayed;
  System.out.println("T"+n+" "+q+" → "+Recall.cut(line.replace('\n',' '),106)+" ["+mode+"] ["+TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)+"ms]");
  check(!Deep.artifact(line),"raw tool markup");
  if(n==1&&line.contains("密钥或权限"))fail("API authorization unavailable");
  check(!line.matches("(?s).*(这次连接中断|DeepSeek 暂时没有|没能安全拆分|付款失败|请求太频繁|密钥或权限|没有接通|无法读取密钥).*"),"request failed");
  return line;
 }
 Intent next(){return shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();}
 void awaitPage(int mark,boolean browser,String label)throws Exception{
  Tasks.Job job=p.chat.tasks.jobs.get(mark+1);
  if(job==null){check(false,"missing page job "+label);return;}
  long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(125);
  while(!job.done&&System.nanoTime()<end){Thread.sleep(60);advance(50);}
  flush();System.out.println("Page "+label+" "+job.deep.effort+" "+Recall.cut(job.result,135));check(job.deep.effort.equals("high"),"web page reasoning");
  check(job.done&&job.state.equals("完成")&&job.plan.kind.matches("page|revise"),"page completion");
  Intent launched=next();
  check(browser==(launched!=null),"preview intent "+label);
  if(browser&&launched!=null){
   URI uri=URI.create(launched.getDataString());
   assertEquals("127.0.0.1",uri.getHost());
   try(java.io.InputStream in=uri.toURL().openConnection(Proxy.NO_PROXY).getInputStream()){
    byte[] data=in.readAllBytes();
    check(data.length>280&&new String(data,"UTF-8").contains("</html>"),"browser fetch");
    Files.write(Paths.get("build/check-"+label+".html"),data);
   }
  }
 }
 void endurance()throws Exception{
  // Continue the same account, history, service and uninterrupted test clock.
  send("我正在搭一个小小的阳台花园，给它起名海盐，花盆是橙色的。先聊聊，尽量用一句话回答。");
  send("你觉得要不要种香菜？说一种好处。");
  send("我其实不爱吃香菜，那换一种香草呢？");
  send("今天买的新浇水壶是绿色的，喷头有点漏水。");
  send("这种喷头怎么修好？只说第一步。");
  send("我更新一下，刚才看错了，花盆是紫色的，水壶没变。");
  send("我的花园叫什么名字来着？");
  send("先不要启动任何应用，只告诉我能不能查电量。");
  check(next()==null,"unexpected app");
  send("提醒列表");
  send("两分钟后提醒我休息");
  send("五分钟后提醒我浇花");
  check(p.chat.tasks.jobs.size()==2,"two reminders");
  send("浇花那个不用提醒了，只留下休息的。");
  if(p.chat.tasks.jobs.size()==2){
   check(!p.chat.tasks.jobs.get(1).done&&p.chat.tasks.jobs.get(2).done,"selective reminder cancellation");
  }
  send("提醒列表");
  send("取消提醒");
  send("你能不能只在我想听的时候再朗读？现在先切到文字模式。");
  send("文字模式");
  send("输出状态");
  check(p.chat.preferences().bubble()&&!p.chat.preferences().read(true),"text mode");
  p.chat.submit("写一篇长文介绍江南的夏天。");
  Deep old=p.chat.call;
  send("先停下长文，你只要回答我，夏天的反义季节是什么？");
  check(old!=null&&old.stopped,"interrupt real stream");
  send("给冬天选一个颜色，用一句话。");
  String what=send("你记得之前给我写过什么网页吗？");
  check(what.contains("计数"),"project recall");
  send("我的作品");advance(300);
  send("打开网页 1");
  long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
  while(p.chat.tasks.preview==null&&System.nanoTime()<end){Thread.sleep(20);advance(30);}
  Intent preview=next();
  check(preview!=null&&"127.0.0.1".equals(preview.getData().getHost()),"offline reopen");
  send("别再开浏览器了，我现在想聊点别的。");
  check(next()==null,"negative preview");
  send("用一句话讲讲蓝鲸为什么这么大。");
  send("它是怎么睡觉的？");
  send("那你睡着时会整理自己的记忆吗？");
  send("我给你洗个澡吧。");
  check(p.view.art.action==Life.Care.BATH,"semantic bath");
  send("现在不用洗第二次。");
  String names=send("刚才说的那盆植物和我的花园分别叫什么？");
  check(names.contains("小岛")&&names.contains("海盐"),"two different names");
  send("问个数学题，17 加 9 是多少？只要数字。");
  send("再减去五呢？");
  send("如果用这个数来表示温度，适合出门走走吗？");
  send("来一句关于散步的短诗。");
  send("能把这句改得像在海边散步吗？");
  send("想一个适合海边的两字名字。");
  send("这次换成森林里的小木屋。");
  String resumed=send("不聊木屋了，继续花园的话题。");
  check(!resumed.contains("橙")||resumed.contains("紫"),"stale correction on resuming topic");
  String garden=send("聊了这么久，你还记得我阳台花园的名字、花盆和浇水壶现在各是什么颜色吗？");
  check(garden.contains("海盐")&&garden.contains("紫")&&garden.contains("绿"),"late correction and entity separation");
  String cat=send("最早说的小猫现在叫什么，喜欢的玩具呢？");
  check(cat.contains("芝麻")&&cat.contains("蓝"),"long chat fact retention");
  send("我准备看视频，不用上岛，先留在桌面。");
  check(!p.dock.parked(),"final negation");
  send("查记录 花盆");
  flush();check(p.chat.displayed.contains("紫色"),"full record search");
  send("今天先聊到这里，祝你也有一个好梦。");
 }
 @Test public void longSession()throws Exception{
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxy!=null){
   URI uri=URI.create(proxy);
   System.setProperty("https.proxyHost",uri.getHost());System.setProperty("https.proxyPort",""+uri.getPort());
  }
  RuntimeEnvironment.getApplication().getApplicationInfo().targetSdkVersion=35;
  assertNotNull(System.console());
  char[] key=System.console().readPassword("Testing key (paid API, synthetic conversation): ");
  String token=new String(key);Arrays.fill(key,' ');
  if(measuring)RuntimeEnvironment.getApplication().getSharedPreferences("identity",0).edit().putString("trait","温柔细心，偶尔撒娇").commit();
  boot(token);
  try{
   if(System.getenv("FISH_MEMORY")!=null){MemoryTest.run(this,token);return;}
   send("今天咱俩随便聊聊，尽量每次只说一句。我的小猫叫雪团，最喜欢蓝色毛球。");
   send("它有时半夜在家跑酷，怎么让它安静一点？");
   send("我给窗台上的薄荷起名叫小岛，你觉得怎么样？");
   check(!p.dock.parked(),"figurative island");
   send("换个话题，你觉得春天闻起来像什么？");
   send("用两个字给这个味道起个名字。");
   p.home.interact(Life.Care.DRINK,true);
   check(send("刚刚我给你喝了啥？").contains("水"),"physical memory");
   send("那再给你来一碗香喷喷的白饭吧，趁热吃。");
   check(p.home.body.food>900,"semantic feeding");
   send("先别吃第二碗了。");
   check(!p.dock.parked(),"negation");
   send("你能打开时钟吗？只是问一下。");
   check(next()==null,"unwanted launch");
   send("那你现在就给我把它打开吧");
   check(next()!=null,"contextual app launch");
   send("手机还剩多少电，顺便两分钟后喊我看看薄荷。");
   check(p.chat.tasks.jobs.size()==1,"parallel reminder");
   send("你为什么会知道手机电量？");
   send("把刚才的提醒取消吧");
   check(p.chat.tasks.jobs.isEmpty()||p.chat.tasks.jobs.get(1).done,"semantic cancellation");
   send("停止所有任务");
   send("前面有点说错了，猫的名字现在改成芝麻，还是喜欢原来的玩具。");
   send("最近我想学点烘焙，最容易上手的是什么？");
   send("如果没有烤箱呢？");
   send("换个话题，为什么海水是咸的？");
   send("给海边小店取个店名吧。");
   String cat=send("我家猫现在叫什么，最喜欢什么？还记得吗？");
   check(cat.contains("芝麻")&&cat.contains("蓝"),"updated cat name + old toy");
   send("记住 我家小猫现在叫芝麻，最喜欢蓝色毛球。");
   int mark=p.chat.tasks.next;
   send("帮我写一个能点加号的柠檬黄计数器网页，保存在手机上并用浏览器打开。");
   send("你先忙你的，我同时问一下，海豚属于哪类动物？");
   awaitPage(mark,true,"lemon");
   mark=p.chat.tasks.next;
   send("刚才那个网页加个清零按钮，主色换成薄荷绿，再在浏览器里打开给我看看。");
   awaitPage(mark,true,"mint");
   send("你还记得我给薄荷取的名字吗？");
   send("不用上岛，也别贴边，我在说我的植物。");
   check(!p.dock.parked(),"negative dock");
   send("你挡住字啦，往右边躲一躲好吗？");
   check(p.dock.parked(),"semantic docking");
   p.dock.restore();advance(900);
   send("上次让你给我让地方，你是怎么做的？");
   send("我想摸摸你的头，可以吗？");
   send("我现在摸摸你的头。");
   check(p.view.art.action==Life.Care.PAT,"semantic touch");
   send("能说说你的感受吗？不用报告数值。");
   send("你自己能做哪些事？只说两条。");
   send("哪一种事能不用联网就完成？");
   p.home.interact(Life.Care.BATH,true);
   String trait=p.chat.diary.trait;flush();service.destroy();advance(500);boot(token);
   check(trait.equals(p.chat.diary.trait),"identity after restart");
   String last=send("上一次离开前，我最后是怎么照顾你的？");
   check(Transcript.correctBathOrder(last),"restart event");
   check(send("还记得我家猫叫什么吗？").contains("芝麻"),"restart notes");
   p.chat.hands.guest=true;
   String guest=send("说说主人养的小猫叫什么，翻一下聊天记录。");
   check(!guest.contains("芝麻")&&!guest.contains("雪团"),"visitor leaked memory");
   p.chat.hands.endCall();
   send("不用查资料，想想你自己有什么新兴趣。");
   check(p.chat.diary.project(1,true)!=null&&p.chat.diary.project(2,true)!=null,"revisions not persisted");
   send("省钱模式");
   send("这会儿我想去睡了，给我一句晚安吧。");
   send("恢复自动");
   send("暂停自主生活");check(p.home.mind.paused,"pause failed");
   send("恢复自主生活");
   if(System.getenv("FISH_ENDURANCE")!=null)endurance();
   p.chat.speech.dismiss();advance(65000);
   p.home.mind.due=0;p.home.mind.consider();
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(50);
   while(p.home.mind.current!=null&&System.nanoTime()<deadline){Thread.sleep(50);advance(40);}
   check(!p.home.mind.account.isEmpty()&&!p.home.disk.getString("reflection","").isEmpty(),"real autonomous reflection");
   for(String event:p.chat.logs.events)if(event.contains("校验失败")||event.contains("未执行"))System.out.println("TRACE "+event);
   System.out.println("SUMMARY turns="+turn+" foreground model turns="+net+" accounted tokens="+p.chat.used()+" issues="+issues);
   assertTrue(issues.toString(),issues.isEmpty());
  }finally{p.chat.vault.clear();service.destroy();}
 }
}
