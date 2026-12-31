package studio.rice.whale;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.View;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowPackageManager;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

// Boots the production service. Robolectric supplies Android services, not ColorOS
// or a real model. Tests inspect outgoing intents and notifications at that boundary.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=36)
public class AndroidTest {
 private ServiceController<Pet> service;
 private Pet p;
 private NotificationManager notifications;

 @Before public void boot(){
  // The default test app targets an old Android version that fabricates RemoteViews.
  RuntimeEnvironment.getApplication().getApplicationInfo().targetSdkVersion=35;
  service=Robolectric.buildService(Pet.class).create();
  p=service.get();
  // Config.NONE skips the app install. Mount the compiled resources for the
  // same peek artwork that the full Android emulator draws.
  try{
   android.content.res.AssetManager am=p.getResources().getAssets();
   am.getClass().getMethod("addAssetPath",String.class).invoke(am,new java.io.File("build/Rice.apk").getAbsolutePath());
  }catch(Exception e){throw new AssertionError("Unable to mount APK resources",e);}
  shadowOf(p.getSystemService(AppOpsManager.class)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),p.getPackageName(),AppOpsManager.MODE_DEFAULT);
  notifications=p.getSystemService(NotificationManager.class);
  shadowOf(notifications).setNotificationsEnabled(true);
 }
 @After public void stop(){if(service!=null)service.destroy();}
 private void advance(long millis){shadowOf(Looper.getMainLooper()).idleFor(millis,TimeUnit.MILLISECONDS);}
 private Intent next(){return shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();}
 private Intent launched(String action){
  Intent i=next();
  assertNotNull(p.chat.displayed,i);
  assertEquals(action,i.getAction());
  assertTrue((i.getFlags()&Intent.FLAG_ACTIVITY_NEW_TASK)!=0);
  assertNull(next());
  return i;
 }
 private void registerApp(String pkg,String label){
  ShadowPackageManager manager=shadowOf(p.getPackageManager());
  ComponentName component=new ComponentName(pkg,pkg+".Home");
  ActivityInfo activity=manager.addActivityIfNotPresent(component);
  activity.nonLocalizedLabel=label;
  activity.exported=true;
  manager.addOrUpdateActivity(activity);
  IntentFilter launcher=new IntentFilter(Intent.ACTION_MAIN);
  launcher.addCategory(Intent.CATEGORY_LAUNCHER);
  manager.addIntentFilterForActivity(component,launcher);
 }
 @Test public void alarmListEditorAndCountdownAreDifferentActions(){
  p.chat.submit("打开闹钟");
  launched(AlarmClock.ACTION_SHOW_ALARMS);
  p.chat.submit("帮我设个闹钟");
  Intent editor=launched(AlarmClock.ACTION_SET_ALARM);
  assertFalse(editor.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI,true));
  assertFalse(editor.hasExtra(AlarmClock.EXTRA_HOUR));
  p.chat.submit("倒计时两分钟");
  Intent timer=launched(AlarmClock.ACTION_SET_TIMER);
  assertEquals(120,timer.getIntExtra(AlarmClock.EXTRA_LENGTH,0));
  assertFalse(timer.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI,true));
 }
 @Test public void contextualDispatchOpensOnlyOneLauncher()throws Exception{
  registerApp("test.reader","阅读器");
  JSONObject args=new JSONObject("{\"jobs\":[{\"kind\":\"app\",\"text\":\"阅读器\"}]}");
  p.chat.tasks.start(Plan.parse(args,"那就打开它吧","阅读器"),false);
  Intent opened=launched(Intent.ACTION_MAIN);
  assertTrue(opened.hasCategory(Intent.CATEGORY_LAUNCHER));
  assertEquals(new ComponentName("test.reader","test.reader.Home"),opened.getComponent());
  registerApp("test.other","阅读器");
  p.chat.submit("打开阅读器");
  assertNull(next());
 }
 @Test public void lockedOrNegatedRequestDoesNotLaunch(){
  p.chat.submit("别打开闹钟");
  assertNull(next());
  shadowOf(p.getSystemService(KeyguardManager.class)).setKeyguardLocked(true);
  p.chat.submit("打开闹钟");
  assertNull(next());
  assertTrue(p.chat.displayed.contains("解锁"));
 }
 @Test public void batteryAppAndReminderRunInOneTurn(){
  shadowOf(p.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,67);
  p.chat.submit("电量，同时打开闹钟，三秒后提醒我喝水");
  launched(AlarmClock.ACTION_SHOW_ALARMS);
  assertTrue(p.chat.displayed,p.chat.displayed.contains("67%"));
  assertEquals(1,p.chat.tasks.jobs.size());
  advance(2500);
  assertNull(shadowOf(notifications).getNotification(11));
  advance(600);
  Notification reminder=shadowOf(notifications).getNotification(11);
  assertNotNull(reminder);
  assertEquals("喝水",reminder.extras.getString(Notification.EXTRA_TEXT));
 }
 @Test public void cancellingAPendingReminderSuppressesNotification(){
  p.chat.submit("两秒后提醒我休息");
  assertEquals(1,p.chat.tasks.jobs.size());
  p.chat.submit("取消提醒");
  advance(3000);
  assertNull(shadowOf(notifications).getNotification(11));
 }
 @Test public void disabledNotificationsRequestAccessWithoutHiding(){
  shadowOf(notifications).setNotificationsEnabled(false);
  p.chat.submit("上岛十分钟");
  Intent access=next();
  assertNotNull(p.chat.displayed,access);
  assertEquals(Access.class.getName(),access.getComponent().getClassName());
  assertTrue(access.hasExtra("island"));
  assertEquals(0,Island.Api36.state(notifications));
  assertFalse(p.dock.parked());
  assertNull(p.dock.handle);
 }
 @Test public void nativeCountdownRequestsPromotionButDoesNotAssumeIt(){
  Island.Api36.post(p,notifications,8000,true);
  Notification n=shadowOf(notifications).getNotification(Island.ID);
  assertNotNull(n);
  assertEquals(Island.CHANNEL,n.getChannelId());
  assertTrue(n.extras.getBoolean("android.requestPromotedOngoing"));
  assertTrue(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN));
  assertEquals(8000,n.getTimeoutAfter());
  assertTrue(n.hasPromotableCharacteristics());
  assertEquals(1,Island.Api36.state(notifications));
  assertEquals("restore",shadowOf(n.contentIntent).getSavedIntent().getAction());
 }
 private void askForIsland(String text){
  p.chat.submit(text);
  Intent permission=next();
  if(permission==null)return;
  assertEquals(Access.class.getName(),permission.getComponent().getClassName());
  ActivityController<Access> page=Robolectric.buildActivity(Access.class,permission).create();
  Intent settings=next();
  assertNotNull(settings);
  assertEquals(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS,settings.getAction());
  assertEquals(p.getPackageName(),settings.getStringExtra(Settings.EXTRA_APP_PACKAGE));
  page.get().onActivityResult(10,Activity.RESULT_CANCELED,null);
  page.destroy();
 }
 @Test public void ordinaryNotificationNeverCreatesFakeTopHandle(){
  askForIsland("上岛十分钟");
  assertEquals(1,Island.Api36.state(notifications));
  advance(3500);
  assertEquals(0,Island.Api36.state(notifications));
  assertFalse(p.dock.parked());
  assertNull(p.dock.handle);
  assertEquals(View.VISIBLE,p.view.getVisibility());
 }
 @Test public void followUpDurationCreatesOnlyOneActualCountdown(){
  askForIsland("上岛");
  assertTrue(p.chat.displayed,p.chat.displayed.contains("多久"));
  assertEquals(0,Island.Api36.state(notifications));
  askForIsland("那就两分钟");
  assertEquals(1,Island.Api36.state(notifications));
  assertEquals(120000,shadowOf(notifications).getNotification(Island.ID).getTimeoutAfter());
  p.onStartCommand(new Intent("restore"),0,1);
  assertFalse(p.dock.parked());
  assertEquals(0,Island.Api36.state(notifications));
 }
 @Test public void simulatedPromotionAndDismissalHideThenRestoreThePet(){
  askForIsland("上岛十分钟");
  assertFalse(p.dock.parked());
  // Explicit fixture for a positive System UI response. No OEM rendering is simulated.
  shadowOf(notifications).getNotification(Island.ID).flags|=Notification.FLAG_PROMOTED_ONGOING;
  assertEquals(2,Island.Api36.state(notifications));
  advance(900);
  assertEquals(Berth.TOP,p.dock.mode);
  assertEquals(View.GONE,p.view.getVisibility());
  assertNull(p.dock.handle);
  notifications.cancel(Island.ID);
  advance(4000);
  assertFalse(p.dock.parked());
  assertEquals(View.VISIBLE,p.view.getVisibility());
  assertNull(p.dock.handle);
 }
 @Test public void hiddenEdgeAndRestoredStatesAreDistinctAndRemembered()throws Exception{
  p.chat.submit("暂时隐藏");
  advance(900);
  assertEquals(Berth.HIDDEN,p.dock.mode);
  assertEquals(View.GONE,p.view.getVisibility());
  assertNull(p.dock.handle);
  p.onStartCommand(new Intent("restore"),0,1);
  advance(900);
  assertEquals(View.VISIBLE,p.view.getVisibility());
  String history=p.chat.local.submit(()->p.chat.diary.find("暂时隐藏",0)).get(10,TimeUnit.SECONDS);
  assertTrue(history,history.contains("完全隐藏"));
  p.chat.submit("贴边");
  advance(900);
  assertNotNull(p.dock.handle);
  p.dock.handle.performClick();
  advance(900);
  assertFalse(p.dock.parked());
  assertNull(p.dock.handle);
  assertEquals(View.VISIBLE,p.view.getVisibility());
 }
 private void touch(int code,float x,float y){
  long now=SystemClock.uptimeMillis();
  android.view.MotionEvent event=android.view.MotionEvent.obtain(now,now,code,x,y,0);
  p.view.dispatchTouchEvent(event);event.recycle();
 }
 private void tap(float fraction){
  touch(0,p.p.width/2,p.p.height*fraction);advance(35);touch(1,p.p.width/2,p.p.height*fraction);
 }
 @Test public void realTouchDistinguishesSingleDoubleAndCare(){
  advance(180);
  tap(.25f);advance(410);
  assertEquals(Life.Care.PAT,p.view.art.action);assertNull(p.home.tray);
  tap(.76f);advance(410);
  assertNotNull(p.home.tray);
  assertEquals(6,p.home.tray.getChildCount());
  int water=p.home.body.water;
  p.home.tray.getChildAt(1).performClick();
  assertTrue(p.home.body.water>water);assertNull(p.home.tray);
  int food=p.home.body.food;
  tap(.76f);advance(75);tap(.76f);advance(450);
  assertNull(p.home.tray);assertNotNull(p.chat.root);assertEquals(food,p.home.body.food);
 }
 @Test public void careDismissesOnDragRotationAndHiding(){
  advance(200);
  p.home.reveal();advance(300);assertNotNull(p.home.tray);
  touch(0,40,40);touch(2,80,90);touch(1,80,90);
  advance(350);assertNull(p.home.tray);
  p.home.reveal();advance(150);p.onConfigurationChanged(p.getResources().getConfiguration());assertNull(p.home.tray);
  p.home.reveal();advance(150);p.chat.submit("暂时隐藏");advance(610);assertNull(p.home.tray);
 }
 @Test public void treatmentRevivalAndRestartKeepHistory()throws Exception{
  p.chat.diary.log("窗台上的花","蓝色的花");
  p.home.journal.reflect("日记只留给自己");
  String original=p.chat.diary.trait;
  p.home.body.health=120;p.home.sync();
  assertEquals(Life.Sign.CRITICAL,p.view.art.sign);
  p.home.interact(Life.Care.TREAT,true);assertTrue(p.home.body.health>120);
  p.home.body.health=0;p.home.sync();p.home.reveal();advance(250);
  assertEquals(1,p.home.tray.getChildCount());
  assertEquals("还魂丹",p.home.tray.getChildAt(0).getContentDescription());
  p.home.tray.getChildAt(0).performClick();assertFalse(p.home.body.gone());
  p.home.interact(Life.Care.DRINK,true);
  int bond=p.home.body.bond,water=p.home.body.water;
  service.destroy();service=null;advance(800);boot();
  assertEquals(original,p.chat.diary.trait);
  assertEquals(bond,p.home.body.bond);assertEquals(water,p.home.body.water);
  assertTrue(p.home.context("最近").contains("喝了水"));
  assertTrue(p.chat.diary.find("窗台",0).contains("蓝色"));
  String log=p.chat.logs.export(true);
  assertFalse(log.contains("日记只留给自己"));assertFalse(log.contains("喝了水"));
  assertFalse(p.chat.diary.notes().contains("日记只留给自己"));
 }
 @Test public void selfCareIsIndependentAndLettersArePrivate()throws Exception{
  int before=p.home.body.water,relation=p.home.body.bond;
  shadowOf(p.getSystemService(KeyguardManager.class)).setKeyguardLocked(true);
  Intentions a=Intentions.own("{\"action\":\"drink\",\"words\":\"云好像小鱼\",\"after\":43,\"reflection\":\"想学画云\"}");
  p.home.mind.enact(a);
  assertTrue(p.home.body.water>before);assertEquals(relation,p.home.body.bond);
  assertEquals(43,p.home.mind.due-p.home.body.minutes);
  assertTrue(p.home.context("今天").contains("想学画云"));
  Notification msg=shadowOf(notifications).getNotification(48206);
  assertNotNull(msg);assertEquals(Notification.VISIBILITY_PRIVATE,msg.visibility);
  assertEquals("云好像小鱼",msg.extras.getString(Notification.EXTRA_TEXT));
  assertFalse(msg.publicVersion.extras.getString(Notification.EXTRA_TEXT).contains("云好像小鱼"));
  assertFalse(p.chat.logs.export(true).contains("云好像小鱼"));
  assertNull(next());p.chat.submit("暂停自主生活");assertTrue(p.home.mind.paused);
  p.chat.submit("恢复自主生活");assertFalse(p.home.mind.paused);
 }
 @Test public void longHistorySearchWithoutGuestOrJournalLeak()throws Exception{
  p.chat.diary.log("我最喜欢桔梗花，养的猫叫栗子","记得啦");
  for(int i=0;i<300;i++)p.chat.diary.log("第"+i+"次听雨","带伞");
  p.chat.diary.log("猫改名叫团子了","好的");
  String found=p.chat.diary.related("我的猫叫什么，最喜欢什么花？");
  assertTrue(found,found.contains("桔梗花")&&found.contains("团子"));
  assertTrue(p.chat.diary.find("桔梗花",0).contains("栗子"));
  p.chat.diary.log("给窗台上的薄荷取名叫小岛","好，记住了");
  p.chat.diary.log("不用贴边，我说的是植物","明白。");
  for(int i=0;i<200;i++)p.chat.diary.log("第"+i+"次听雨","雨声");
  p.chat.diary.log("花园取名海盐","我记住啦。");
  String entities=p.chat.diary.related("植物和花园分别叫什么？");
  assertTrue(entities,entities.contains("小岛")&&entities.contains("海盐"));
  p.home.journal.reflect("私密的计划");
  p.chat.hands.guest=true;
  p.chat.submit("给我日志，带上聊天记录");
  assertTrue(p.chat.displayed.contains("访客"));assertNull(next());
  assertFalse(p.chat.logs.export(true).contains("私密的计划"));
  p.chat.hands.endCall();
  p.home.mind.forget();assertFalse(p.home.context("记忆").contains("私密的计划"));
 }
 @Test public void interruptStopsPendingTurnButNotOtherJobs()throws Exception{
  p.chat.submit("五秒后提醒我去看落日");
  Deep current=new Deep();p.chat.call=current;p.chat.waiting=true;
  p.chat.submit("手机电量");assertTrue(current.stopped);
  assertFalse(p.chat.tasks.jobs.get(1).done);
  Intentions cancel=Intentions.turn(new JSONObject("{\"action\":\"cancel\",\"id\":1}"));
  p.chat.perform(cancel,"不要取消正在跑的那个提醒",p.chat.preferences(),false);
  assertFalse(p.chat.tasks.jobs.get(1).done);
  p.chat.perform(cancel,"刚才的不用提醒了",p.chat.preferences(),false);advance(6000);
  assertEquals("已取消",p.chat.tasks.jobs.get(1).state);
  assertNull(shadowOf(notifications).getNotification(11));
 }
 @Test public void realLocalStoreToExternalBrowserIntent()throws Exception{
  long id=p.chat.diary.publish("天气","page","<!doctype html><html><body>晴天</body></html>");
  assertEquals(1,id);
  Intentions preview=Intentions.turn(new JSONObject("{\"action\":\"preview\",\"id\":1}"));
  p.chat.perform(preview,"用浏览器打开它",p.chat.preferences(),false);
  for(int i=0;i<200&&!p.chat.tasks.jobs.get(1).done;i++){Thread.sleep(15);advance(20);}
  assertTrue(p.chat.tasks.jobs.get(1).result,p.chat.tasks.jobs.get(1).done);
  Intent launch=launched(Intent.ACTION_VIEW);
  assertEquals("127.0.0.1",launch.getData().getHost());
  assertTrue(launch.hasCategory(Intent.CATEGORY_BROWSABLE));
  java.net.URL url=new java.net.URL(launch.getDataString());
  try(java.io.InputStream in=url.openConnection(java.net.Proxy.NO_PROXY).getInputStream()){
   assertTrue(new String(in.readAllBytes(),"UTF-8").contains("晴天"));
  }
 }
 @Test public void offlineVerbalShortcutAndUpgradePreserveWorks()throws Exception{
  p.chat.diary.log("早安","我在");
  String before=p.chat.diary.find("早安",0);
  android.database.sqlite.SQLiteDatabase db=p.chat.diary.getWritableDatabase();
  db.execSQL("DROP TABLE works");p.chat.diary.onUpgrade(db,1,2);
  assertEquals(before,p.chat.diary.find("早安",0));
  p.chat.diary.publish("第一版","page","<!doctype html><html><body>一</body></html>");
  p.chat.diary.publish("第二版","page","<!doctype html><html><body>二</body></html>");
  assertTrue(p.chat.diary.project(1,true).contains("一"));
  assertTrue(p.chat.diary.project(0,true).contains("二"));
  p.chat.submit("打开网页 1");
  for(int i=0;i<180&&p.chat.tasks.preview==null;i++){Thread.sleep(15);advance(20);}
  Intent i=launched(Intent.ACTION_VIEW);
  java.net.URL url=new java.net.URL(i.getDataString());
  try(java.io.InputStream in=url.openConnection(java.net.Proxy.NO_PROXY).getInputStream()){
   assertTrue(new String(in.readAllBytes(),"UTF-8").contains("一"));
  }
  assertTrue(p.chat.displayed,p.chat.displayed.contains("预览"));
 }
 @Test public void stoppingAndRestartingDoesNotConsumeOfflineTime(){
  int water=p.home.body.water;long minutes=p.home.body.minutes;
  service.destroy();service=null;
  org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofDays(7));boot();
  assertEquals(minutes,p.home.body.minutes);assertEquals(water,p.home.body.water);
  assertFalse(p.home.body.gone());assertFalse(p.chat.vault.configured());
  p.home.interact(Life.Care.DRINK,true);assertTrue(p.home.body.water>water);
 }
 @Test public void keepingALongJournalBoundedAndChronological(){
  for(int i=0;i<1200;i++)p.home.journal.add("小事"+i);
  String story=p.home.context("小事");
  assertTrue(story.contains("小事1199"));assertFalse(story.contains("小事1023"));
  assertTrue(story.length()<1800);
  assertTrue(p.home.disk.getString("events","").split("\\n").length<=96);
 }
 @Test public void thinkingAppliesToForegroundProjectsAndOwnWork()throws Exception{
  assertEquals("low",p.chat.choices.client("你好",false).effort);
  assertEquals("high",p.chat.tasks.new Job(new Plan("page","花园",0),false).deep.effort);
  p.chat.submit("关闭思考");
  assertEquals("off",p.chat.choices.client("",false).effort);
  assertEquals("off",p.chat.tasks.new Job(new Plan("revise","改颜色",0),false).deep.effort);
  p.chat.submit("自动思考");p.chat.submit("省钱模式");
  assertEquals("off",p.chat.choices.client("",false).effort);
  p.chat.settings.edit().putString("effort","high").apply();
  assertEquals("high",p.chat.choices.client("",false).effort);
  assertEquals("high",p.chat.tasks.new Job(new Plan("revise","改字体",0),false).deep.effort);
 }
 private void switchTo(String app){
  shadowOf(p.getSystemService(PowerManager.class)).setIsInteractive(true);
  shadowOf(p.getSystemService(KeyguardManager.class)).setKeyguardLocked(false);
  p.foreground.launchers.add("test.desktop");
  p.foreground.changed(app);advance(765);
 }
 @Test public void launchingAppsShowsAHeadUntilUserRecalls(){
  switchTo("test.desktop");assertFalse(p.dock.parked());
  switchTo("example.movies");assertTrue(p.dock.automatic);assertTrue(p.dock.handle instanceof Peek);
  p.dock.handle.performClick();advance(600);
  assertFalse(p.dock.parked());
  switchTo("example.movies");assertFalse(p.dock.parked());
  switchTo("com.android.systemui");assertFalse(p.dock.parked());
  switchTo("com.android.inputmethod.latin");assertFalse(p.dock.parked());
  switchTo("example.movies");assertFalse(p.dock.parked());
  switchTo("example.reader");assertTrue(p.dock.handle instanceof Peek);
  switchTo("test.desktop");assertFalse(p.dock.parked());
  assertFalse(p.chat.logs.export(true).contains("example.movies"));
 }
 @Test public void manualWhaleTailAndHiddenStateRemainAcrossApps(){
  p.chat.submit("贴边");advance(800);
  assertNotNull(p.dock.handle);assertFalse(p.dock.handle instanceof Peek);
  View tail=p.dock.handle;
  switchTo("example.movies");switchTo("test.desktop");
  assertSame(tail,p.dock.handle);assertFalse(p.dock.automatic);
  tail.performLongClick();assertEquals(Berth.HIDDEN,p.dock.mode);
  switchTo("another.app");switchTo("test.desktop");
  assertEquals(Berth.HIDDEN,p.dock.mode);assertNull(p.dock.handle);
 }
 @Test public void headAndTailCanBothBeDraggedBack(){
  for(boolean auto:new boolean[]{true,false}){
   if(auto)switchTo("example.reader");else{p.chat.submit("贴边");advance(800);}
   View grip=p.dock.handle;
   assertNotNull(grip);assertEquals(auto,grip instanceof Peek);
   int side=p.dock.mode==Berth.RIGHT?-1:1;
   long now=SystemClock.uptimeMillis();
   for(int a:new int[]{0,2,1}){
    android.view.MotionEvent e=android.view.MotionEvent.obtain(now,SystemClock.uptimeMillis(),a,12+(a==0?0:side*p.dp(75)),20,0);
    grip.dispatchTouchEvent(e);e.recycle();advance(45);
    if(a==2)assertTrue(p.dock.pulling);
   }
   advance(400);assertFalse(p.dock.parked());assertNull(p.dock.handle);
   assertEquals(View.VISIBLE,p.view.getVisibility());assertFalse(p.dock.automatic);
   assertEquals(0,p.p.flags&android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
   switchTo("example.reader");assertFalse(p.dock.parked());
  }
 }
 @Test public void foregroundPermissionSettingsAndDisable(){
  p.chat.submit("开启自动避让");
  Intent open=next();assertNotNull(open);assertTrue(open.getBooleanExtra("usage",false));
  ActivityController<Access> access=Robolectric.buildActivity(Access.class,open).create();
  Intent settings=next();assertEquals(Settings.ACTION_USAGE_ACCESS_SETTINGS,settings.getAction());
  access.get().onActivityResult(2,Activity.RESULT_CANCELED,null);access.destroy();
  p.chat.submit("关闭自动避让");switchTo("example.reader");assertFalse(p.dock.parked());
  assertFalse(p.chat.settings.getBoolean("avoid",true));
 }
 @Test public void foregroundChangesNeverStealAnActiveInteraction(){
  p.home.reveal();advance(250);switchTo("example.reader");assertFalse(p.dock.parked());
  p.home.dismiss();advance(1200);assertTrue(p.dock.automatic);
  p.dock.restore();advance(650);p.chat.submit("关闭自动避让");
  switchTo("another.app");assertFalse(p.dock.parked());
 }
 @Test public void yearsOfHistoryRemainFindableAndClearTogether()throws Exception{
  Diary diary=p.chat.diary;
  android.database.sqlite.SQLiteDatabase db=diary.getWritableDatabase();
  diary.log("我的兔子叫白糖，最爱吃海棠叶","好呀");
  diary.log("我家的咖啡机原来刻度是13","好的");
  db.execSQL("UPDATE chat SET stamp=?",new Object[]{MemoryIndex.period("三年前")[0]+60000000});
  db.beginTransaction();
  try{
   for(int i=0;i<2200;i++)diary.log("我在公园看了第"+i+"次落日","夕阳");
   diary.log("我家的咖啡机现在用26格","好");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  diary.log("我家兔子改名叫丸子了","好的");
  String result=diary.related("我家兔子现在叫什么？");
  assertTrue(result,result.contains("白糖")&&result.contains("丸子")&&result.indexOf("白糖")<result.indexOf("丸子"));
  assertTrue(diary.related("最爱吃什么？").contains("海棠叶"));
  String coffee=diary.related("我的咖啡机三年前和现在分别是几格？");
  assertTrue(coffee,coffee.contains("13")&&coffee.contains("26"));
  diary.log("[附件] 这块化石藏在东门","附件的内容");
  diary.log("去河畔公园","【设备回执】完成");
  assertTrue(diary.related("化石").isEmpty());assertTrue(diary.related("河畔").isEmpty());
  diary.log("我第一次独自旅行去了泉州，坐的是夜班大巴。","真好。");
  for(int i=0;i<25;i++)diary.log("今天给哪座城市取名？"+i,"旅行很好。");
  assertTrue(diary.related("头一回一个人出远门我去的哪座城，怎么过去的？").contains("泉州"));
  String cited=diary.recall("旅行",1,0);
  assertTrue(cited,cited.contains("泉州")&&cited.contains("主人原话")&&cited.contains("大肥鱼当时的回复"));
  assertTrue(MemoryIndex.terms("第二天").contains("#2"));
  assertTrue(MemoryIndex.terms("第2回").contains("#2"));
  assertTrue(diary.recall("远行|出游|旅行",3,0).contains("独自旅行"));
  assertEquals("[]",diary.recall("||",4,0));
  diary.remember("万寿菊");
  diary.clear();
  assertTrue(diary.related("我家兔子").isEmpty());
  try(android.database.Cursor c=db.rawQuery("SELECT count(*) FROM memory_terms",null)){
   assertTrue(c.moveToFirst());assertEquals(0,c.getLong(0));
  }
  assertTrue(diary.notes().contains("万寿菊"));
  diary.log("晚安","晚安");assertTrue(diary.related("兔子").isEmpty());
 }
 @Test public void datedSearchCanFindMiddleOfRepeatedTopicAndRebuildOnUpgrade(){
  Diary diary=p.chat.diary;
  android.database.sqlite.SQLiteDatabase db=diary.getWritableDatabase();
  long[] y=MemoryIndex.period("三年前"),half=MemoryIndex.period("半年前"),days=MemoryIndex.period("4天前");
  assertTrue(y[1]<=half[0]&&half[1]<=days[0]);
  assertEquals(86400000,days[1]-days[0],3600000);
  assertArrayEquals(y,MemoryIndex.period("3年前"));
  assertArrayEquals(MemoryIndex.period("两年前"),MemoryIndex.period("前年"));
  db.execSQL("DROP TABLE memory_terms");
  for(int i=0;i<220;i++){
   long when=(i<80?y:i==80?half:days)[0]+43200000;
   db.execSQL("INSERT INTO chat VALUES(NULL,?,?,?)",new Object[]{when,"园区纪念章编号是"+i,"收好啦"});
  }
  diary.onUpgrade(db,2,3);
  String then=diary.related("半年前的园区纪念章编号");
  assertTrue(then,then.contains("编号是80"));
  assertTrue(then.length()<1700);
  StringBuilder big=new StringBuilder();for(int i=0;i<820;i++)big.append("夜");
  diary.log(big+"我的钢笔叫宁静号","好的");
  assertTrue(diary.related("钢笔").contains("宁静号"));
 }
 @Test public void resumingATopicRetrievesCorrectionAsWellAsOriginal()throws Exception{
  Diary diary=p.chat.diary;
  diary.log("我在布置一个阳台花园，名字叫海盐，花盆是橙色的。","好啊。");
  diary.log("你觉得要不要种香菜？","都行。");
  diary.log("浇水壶是绿色的，喷头漏水。","可以先看看。");
  diary.log("我更新一下，刚才看错了，花盆是紫色的，水壶没变。","好的。");
  diary.log("我的花园叫什么名字来着？","海盐。");
  for(int i=0;i<30;i++)diary.log("听说木屋可以有第"+i+"种造型","哦");
  String q="不聊木屋了，继续花园的话题。";
  String source=diary.related(q);
  assertTrue(source,source.contains("海盐")&&source.contains("紫色"));
  Recall prior=new Recall("小木屋",-1,"自动");
  diary.context("小木屋",prior,true);diary.log("小木屋","林栖",prior);
  String wire=diary.context(q,new Recall(q,-1,"自动"),true).toString();
  assertTrue(wire,wire.contains("海盐")&&wire.indexOf("紫色")>wire.indexOf("橙色")&&wire.contains("橙色"));
 }
 @Test public void cacheCountsSurviveServiceRestartAndExcludeMissingData()throws Exception{
  Talk chat=p.chat;
  chat.submit("缓存命中率");
  assertTrue(chat.displayed.contains("暂无缓存统计"));
  Deep d=new Deep();d.tokens=403;
  d.usage.add(new JSONObject("{'prompt_tokens':400,'prompt_cache_hit_tokens':300,'prompt_cache_miss_tokens':100}"));
  d.usage.add(new JSONObject("{'total_tokens':3}"));
  chat.countUsage(d);
  chat.submit("缓存命中率");
  assertTrue(chat.displayed,chat.displayed.contains("75.00%")&&chat.displayed.contains("1/2"));
  assertFalse(chat.waiting);assertEquals(403,chat.used());
  service.destroy();service=null;advance(700);boot();
  assertTrue(p.chat.logs.snapshot(false).contains("75.00%"));
  Deep work=new Deep(),own=new Deep();
  work.usage.add(new JSONObject("{'prompt_tokens':24,'prompt_cache_hit_tokens':7,'prompt_cache_miss_tokens':17,'completion_tokens':9}"));
  own.usage.add(new JSONObject("{'prompt_tokens':38,'prompt_cache_hit_tokens':7,'prompt_cache_miss_tokens':31,'completion_tokens':13}"));
  p.chat.countUsage(work,Talk.Source.WORK);p.chat.countUsage(own,Talk.Source.AUTONOMOUS);
  String costs=p.chat.cacheStatus();
  assertTrue(costs,costs.contains("未命中 148")&&costs.contains("设置未命中 100")&&costs.contains("交办任务 17")&&costs.contains("自主生活 31")&&costs.contains("记录输出 22"));
  p.chat.settings.edit().putString("date","20000101").commit();
  assertTrue(p.chat.cacheToday().contains("暂无缓存统计"));assertEquals(0,p.chat.used());
  Deep next=new Deep();next.tokens=103;
  next.usage.add(new JSONObject("{'prompt_tokens':100,'prompt_cache_hit_tokens':0,'prompt_cache_miss_tokens':100}"));
  p.chat.countUsage(next);
  assertTrue(p.chat.cacheToday().contains("命中率 0.00%"));assertEquals(103,p.chat.used());
  assertTrue(p.chat.cacheStatus().contains("自主生活 0"));
 }
 @Test public void committedOwnerPrefixIsStableAndInvalidatedOnChanges()throws Exception{
  Diary d=p.chat.diary;
  d.remember("仅笔记出现的冬青");
  String q="灯塔建好了";
  Recall first=new Recall(q,-1,"自动");
  first.live=new String[]{"刚喝了水","朗读关闭"};
  org.json.JSONArray old=d.context(q,first,true);
  assertTrue(old.toString().contains("仅笔记出现的冬青"));
  d.log(q,"好",first);
  // An unfinished turn can be superseded. Its tool repair must not leak.
  Recall cancelled=new Recall("取消的请求",-1,"自动");
  org.json.JSONArray pending=d.context("取消的请求",cancelled,true);
  pending.getJSONObject(0).put("content","临时工具指示");
  pending.getJSONObject(1).put("content","受污染的文本");
  pending.put(Deep.message("tool","设备假数据"));
  Recall next=new Recall("灯塔在哪",-1,"自动");
  next.live=new String[]{"吃饱了","朗读关闭"};
  org.json.JSONArray now=d.context("灯塔在哪",next,true);
  for(int i=0;i<old.length();i++)assertEquals(old.getJSONObject(i).toString(),now.getJSONObject(i).toString());
  String tail=now.getJSONObject(now.length()-1).getString("content");
  assertTrue(tail.contains("吃饱了")&&!tail.contains("朗读关闭")&&!tail.contains("灯塔建好了"));
  assertFalse(now.toString().matches("(?s).*(受污染|取消的请求|设备假数据|临时工具指示).*"));
  d.log("灯塔在哪","海边",next);
  d.log("离右边近点","【设备回执】已在右边");
  Recall receipt=new Recall("现在呢",-1,"自动");
  String withAction=d.context("现在呢",receipt,true).toString();
  assertTrue(withAction.contains("吃饱了")&&withAction.contains("当时的操作结果是 已在右边")&&!withAction.contains("【设备回执】"));
  assertFalse(d.find("",0).matches("(?s).*(本轮资料|冬青|喝了水).*"));
  Recall manual=new Recall("聊天",1,"自动");
  assertEquals(4,d.context("聊天",manual,false).length());
  assertNull(manual.segment);
  assertEquals(2,d.context("单聊",new Recall("单聊",0,"自动"),false).length());
  Recall changed=new Recall("换个模型",-1,"自动");changed.active="other";
  assertFalse(d.context("换个模型",changed,true).toString().contains("刚喝了水"));
  d.forget("1");
  Recall fresh=new Recall("再聊聊",-1,"自动");
  String clean=d.context("再聊聊",fresh,true).toString();
  assertFalse(clean.contains("冬青")||clean.contains("刚喝了水"));
  assertTrue(clean.contains("灯塔建好了"));
  d.log("再聊聊","嗨",fresh);
  d.clear();
  assertFalse(d.context("今天",new Recall("今天",-1,"自动"),true).toString().contains("灯塔"));
 }
 @Test public void segmentCompactionRetainsRecallAndTopicalEvidence()throws Exception{
  Diary d=p.chat.diary;
  d.log("老家的花园叫北辰，猫叫月亮","好的");
  d.log("现在猫改名叫星星了","好的");
  int reuses=0,compactions=0;
  org.json.JSONArray last=null;
  for(int i=0;i<120;i++){
   String q="第"+i+"次散步，从公园出发";
   Recall r=new Recall(q,-1,"自动");
   r.live=new String[]{"无任务","在家"};
   org.json.JSONArray m=d.context(q,r,true);
   if(last!=null&&m.length()==last.length()+2){
    for(int j=0;j<last.length();j++)assertEquals(last.get(j).toString(),m.get(j).toString());
    reuses++;
   }else compactions++;
   assertTrue(r.turns>=Math.min(i+2,r.limit)&&r.turns<=ContextSegment.MAX_TURNS);
   last=m;d.log(q,"到了长椅旁边",r);
  }
  assertTrue("reuses="+reuses,reuses>95&&compactions>2);
  String ask="还记得老家的花园和猫现在都叫什么吗";
  Recall wide=new Recall(ask,-1,"自动");
  String first=d.context(ask,wide,true).toString();
  assertTrue(first,first.contains("北辰")&&first.contains("月亮")&&first.contains("星星"));
  assertTrue(wide.turns>=24);
  d.log(ask,"北辰和星星",wide);
  Recall again=new Recall(ask,-1,"自动");
  String second=d.context(ask,again,true).toString();
  assertTrue(second.contains("老家的花园叫北辰"));
  assertEquals(2,second.split("老家的花园叫北辰",-1).length);
  assertTrue(d.find("月亮",0).contains("北辰"));
 }
 @Test public void excerptsRemainSearchableAfterAnotherQueryOnSameRow()throws Exception{
  Diary d=p.chat.diary;
  String body="我的师父叫红叶。"+new String(new char[450]).replace('\0','风')+"我的船叫珊瑚。";
  d.log(body,"好");
  for(int n=0;n<40;n++)d.log("第"+n+"盏路灯","嗯");
  Recall first=new Recall("师父叫什么",-1,"自动");
  assertTrue(d.context("师父叫什么",first,true).toString().contains("红叶"));
  d.log("师父叫什么","红叶",first);
  Recall second=new Recall("船叫什么",-1,"自动");
  assertTrue(d.context("船叫什么",second,true).toString().contains("珊瑚"));
 }
 @Test public void deviceSettingsRollbackDoesNotLoseContent()throws Exception{
  long id=p.chat.diary.publish("随手记","note","鱼食");
  p.chat.submit("待机动作间隔 14秒");
  assertEquals(14,p.chat.controls.get(Knobs.Key.interval));
  p.chat.submit("落点预览 320毫秒");
  assertEquals(320,p.chat.controls.get(Knobs.Key.previewMs));
  p.chat.submit("撤销上次配置");
  assertEquals(115,p.chat.controls.get(Knobs.Key.previewMs));
  assertEquals(14,p.chat.controls.get(Knobs.Key.interval));
  p.chat.submit("恢复默认配置");
  assertEquals(9,p.chat.controls.get(Knobs.Key.interval));
  p.chat.submit("撤销上次配置");
  assertEquals(14,p.chat.controls.get(Knobs.Key.interval));
  assertEquals("鱼食",p.chat.diary.work((int)id,"").body);
  p.chat.submit("开启屏幕操作");
  assertFalse(p.chat.screen.enabled());
  p.chat.submit("允许屏幕识别");assertTrue(p.chat.screen.enabled());
  p.chat.submit("关闭屏幕操作");assertFalse(p.chat.screen.enabled());
  assertTrue(p.chat.controls.inspect().contains("MCP"));
 }
 @Test public void appListingIsLocalAndCloseDoesNotForceStop()throws Exception{
  registerApp("com.reader.one","海浪阅读");
  registerApp("com.reader.two","海浪书店");
  p.chat.submit("搜索应用 海浪");
  for(int i=0;i<200&&p.chat.displayed.startsWith("正在");i++){Thread.sleep(5);advance(1);}
  assertTrue(p.chat.displayed,p.chat.displayed.contains("海浪阅读")&&p.chat.displayed.contains("海浪书店"));
  assertFalse(p.chat.diary.find("海浪书店",0).contains("海浪"));
  p.chat.submit("关闭海浪阅读");
  for(int i=0;i<200&&p.chat.displayed.startsWith("正在");i++){Thread.sleep(5);advance(1);}
  assertTrue(p.chat.displayed,p.chat.displayed.contains("页面导航"));
  assertNull(next());
  p.chat.submit("打开海浪阅读的应用信息");
  for(int i=0;i<200&&p.chat.displayed.startsWith("正在");i++){Thread.sleep(5);advance(1);}
  assertEquals("package:com.reader.one",launched(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).getDataString());
  assertFalse(PhoneApps.matchesCard("海浪阅读体验版","海浪阅读"));
 }
 @Test public void fileCreationAndExportDoNotOverwritePreviousVersions()throws Exception{
  byte[] raw=Office.export("docx","第一版\n时间待定。");
  p.chat.submit("提取正文",false,new MediaApi.FileData("计划.docx",raw));
  Tasks.Job job=p.chat.tasks.jobs.get(1);
  for(int i=0;i<300&&!job.done;i++){Thread.sleep(5);advance(5);}
  assertTrue(job.result,job.result.contains("时间待定"));
  assertEquals("第一版\n时间待定。",p.chat.diary.work(1,"").body);
  p.chat.submit("导出作品 1 为Word");
  Tasks.Job export=p.chat.tasks.jobs.get(2);
  assertNotNull(export);
  for(int i=0;i<300&&!export.done;i++){Thread.sleep(5);advance(5);}
  Intent save=next();assertNotNull(save);
  assertEquals("docx",save.getStringExtra("ext"));
  assertEquals(1,save.getIntExtra("work",0));
  assertEquals("第一版\n时间待定。",p.chat.diary.work(1,"").body);
 }
 @Test public void defaultIdleMovesContinueAfterOldSleepThreshold(){
  assertEquals(0,p.view.seconds);
  advance(32000);
  assertFalse(p.home.body.asleep);
  assertTrue(p.view.free.began>0);
  p.chat.submit("闲置 6 秒后睡觉");advance(7600);
  assertTrue(p.home.body.asleep);
  p.chat.submit("运行状态");assertFalse(p.home.body.asleep);
 }
 @Test public void onlyCorrectedCodeIsUsed()throws Exception{
  java.util.List<String> attempts=new java.util.ArrayList<>();
  java.util.Queue<String> scripts=new java.util.ArrayDeque<>();
  scripts.add("var sum=2+2;assert(sum===5,'expected five');");
  scripts.add("var sum=2+3;assert(sum===5);console.log(sum);");
  Deep d=new Deep(path->new ScriptResponse(scripts.remove(),attempts));
  org.json.JSONArray initial=new org.json.JSONArray().put(Deep.message("user","把二和三相加，输出结果"));
  String[] result=Workspace.generate(d,"fake",initial,true,JavaScript::run,x->{},2);
  assertEquals("完成：5",result[1]);
  assertEquals(2,attempts.size());
  assertTrue(attempts.get(1),attempts.get(1).contains("expected five")&&attempts.get(1).contains("实际运行报错"));
 }
 static class ScriptResponse extends javax.net.ssl.HttpsURLConnection{
  final String script;final java.util.List<String> attempts;
  final java.io.ByteArrayOutputStream body=new java.io.ByteArrayOutputStream();
  ScriptResponse(String s,java.util.List<String> calls)throws java.io.IOException{super(new java.net.URL("https://example.invalid/"));script=s;attempts=calls;}
  public String getCipherSuite(){return "";}
  public java.security.cert.Certificate[] getServerCertificates(){return null;}
  public java.security.cert.Certificate[] getLocalCertificates(){return null;}
  public void connect(){} public void disconnect(){} public boolean usingProxy(){return false;}
  public int getResponseCode(){return 200;}
  public java.io.OutputStream getOutputStream(){return body;}
  public java.io.InputStream getInputStream(){
   attempts.add(body.toString());
   return new java.io.ByteArrayInputStream(("data: {\"choices\":[{\"delta\":{\"content\":"+JSONObject.quote(script)+"}}]}\n\ndata: [DONE]\n").getBytes());
  }
 }
 @Test public void upgradeRejectsOtherProductSignatureAndDowngrade(){
  PackageInfo me=new PackageInfo(),other=new PackageInfo();other.packageName=me.packageName="test";
  me.signatures=other.signatures=new Signature[]{new Signature(new byte[]{1})};
  me.setLongVersionCode(21);other.setLongVersionCode(20);assertNotNull(Upgrade.validate(me,other));
  other.setLongVersionCode(22);assertNull(Upgrade.validate(me,other));
  other.signatures=new Signature[]{new Signature(new byte[]{2})};assertNotNull(Upgrade.validate(me,other));
  other.signatures=me.signatures;other.packageName="different";assertNotNull(Upgrade.validate(me,other));
 }
 @Test public void ptcIsConfigurableAndRestorable()throws Exception{
  Talk c=p.chat;
  c.submit("关闭PTC");assertEquals(0,c.controls.get(Knobs.Key.ptc));
  Deep d=new Deep();ProgramTools.prepare(c,d,"比较作品 #1 #2",c.serial,0,true);
  assertNull(d.ptc);
  c.submit("撤销上次配置");assertEquals(3,c.controls.get(Knobs.Key.ptc));
  c.submit("PTC并发 2");assertEquals(2,c.controls.get(Knobs.Key.ptc));
  c.submit("PTC状态");assertTrue(c.displayed,c.displayed.contains("2 路"));
  c.submit("恢复默认配置");assertEquals(3,c.controls.get(Knobs.Key.ptc));
 }
 @Test public void ptcScopesReadsToRequestedWorksAndRejectsOldTurns()throws Exception{
  Talk c=p.chat;
  int a=(int)c.diary.publish("白饭","txt","12"),b=(int)c.diary.publish("鱼干","txt","18");
  String request="把作品 #"+a+" 和 #"+b+" 合计成 Excel 表格并保存";
  Deep d=new Deep();ProgramTools.prepare(c,d,request,c.serial,0,true);
  assertNotNull(d.ptc);
  assertEquals("12",d.ptc.source.get("work",new JSONObject().put("id",a)));
  assertEquals("18",d.ptc.source.get("work",new JSONObject().put("id",b)));
  String receipt=d.saveResult.save("xlsx","合计元\n30");
  assertTrue(receipt,receipt.contains("xlsx"));
  assertEquals("合计元\n30",c.diary.work(0,"xlsx").body);
  try{d.ptc.source.get("work",new JSONObject().put("id",b+1));fail();}catch(IllegalArgumentException good){}
  try{d.saveResult.save("docx","30");fail();}catch(Deep.Failure good){}
  c.halt();
  try{d.ptc.source.get("work",new JSONObject().put("id",b));fail();}catch(InterruptedException good){}
  d.stop();
 }
 @Test public void ptcKeepsLocalLibraryAndRecallControls()throws Exception{
  Talk c=p.chat;int n=(int)c.diary.publish("标题","txt","正文");
  Deep d=new Deep();ProgramTools.prepare(c,d,"比较最近三个作品",c.serial,0,false);
  assertNotNull(d.ptc);
  assertEquals("正文",d.ptc.source.get("work",new JSONObject().put("id",n)));
  assertTrue(d.ptc.source.get("titles",new JSONObject()).toString().contains("标题"));
  try{d.ptc.source.get("recall",new JSONObject().put("keyword","鱼"));fail();}catch(IllegalArgumentException good){}
  d.stop();
 }

}
