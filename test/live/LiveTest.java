package studio.rice.whale;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.AlarmClock;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

// Optional: real DeepSeek and synthetic chat only. Phone operations go to Robolectric.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=36)
public class LiveTest {
 Pet p;
 void advance(long millis){shadowOf(Looper.getMainLooper()).idleFor(millis,TimeUnit.MILLISECONDS);}
 Intent next(){return shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();}
 void send(String question)throws Exception{
  p.chat.submit(question);
  long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(50);
  while(p.chat.waiting&&System.nanoTime()<deadline){Thread.sleep(30);advance(20);}
  assertFalse("Model timed out",p.chat.waiting);
  advance(850);
  System.out.println(question+" → "+(p.dock.parked()?p.dock.result():p.chat.displayed));
 }
 @Test public void conversation()throws Exception{
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxy!=null){
   java.net.URI uri=java.net.URI.create(proxy);
   System.setProperty("https.proxyHost",uri.getHost());System.setProperty("https.proxyPort",""+uri.getPort());
  }
  RuntimeEnvironment.getApplication().getApplicationInfo().targetSdkVersion=35;
  ServiceController<Pet> service=Robolectric.buildService(Pet.class).create();
  p=service.get();
  try{
   // This framework test has no renderer. Deliver the embedded page's normal READY callback.
   android.webkit.WebView page=(android.webkit.WebView)p.view.getChildAt(0);
   page.getWebChromeClient().onReceivedTitle(page,"READY");
   NotificationManager nm=p.getSystemService(NotificationManager.class);
   shadowOf(nm).setNotificationsEnabled(true);
   shadowOf(p.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,67);
   assertNotNull("Run interactively",System.console());
   char[] password=System.console().readPassword("DeepSeek testing key (paid API calls): ");
   p.chat.vault.token=new String(password);java.util.Arrays.fill(password,' ');
   send("手机上能不能打开时钟");
   assertNull(next());
   send("那你帮我把它打开吧");
   Intent i=next();assertNotNull(p.chat.displayed,i);
   assertEquals(AlarmClock.ACTION_SHOW_ALARMS,i.getAction());
   assertNull(next());
   send("我没叫你打开闹钟，是问你能不能做到");
   assertNull(next());
   send("你瞅瞅电还够不够，再过三分钟喊我去晾衣服");
   assertTrue(p.chat.displayed,p.chat.displayed.contains("67%"));
   assertEquals(1,p.chat.tasks.jobs.size());
   assertEquals(180,p.chat.tasks.jobs.get(1).plan.seconds);
   advance(181000);
   Notification note=shadowOf(nm).getNotification(11);
   assertNotNull(note);
   assertTrue(note.extras.getString(Notification.EXTRA_TEXT).contains("衣服"));
   send("字都被你盖住啦，能给我让点地方吗");
   assertNotNull(p.dock.handle);
   p.dock.handle.performClick();advance(900);
   send("能先消失一会吗，什么都别留在屏幕上");
   assertEquals(Berth.HIDDEN,p.dock.mode);assertNull(p.dock.handle);
   p.onStartCommand(new Intent("restore"),0,1);advance(900);
   send("你上一次躲哪儿了");
   assertFalse(p.dock.parked());
   assertTrue(p.chat.displayed,p.chat.displayed.matches("(?s).*(隐藏|完全|消失|藏).*"));
   send("挪到摄像头旁那个岛待半分钟，时间到了再回来");
   assertFalse(p.dock.parked());assertNull(p.dock.handle);
   assertEquals(30,p.dock.island.seconds);
   Intent permission=next();
   if(permission!=null)assertEquals(Access.class.getName(),permission.getComponent().getClassName());
   else assertNotNull(shadowOf(nm).getNotification(Island.ID));
  }finally{p.chat.vault.clear();service.destroy();}
 }
}
