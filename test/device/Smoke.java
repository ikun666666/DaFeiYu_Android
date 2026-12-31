package studio.rice.whale;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;

// Installed in a separate instrumentation APK only on a disposable emulator.
public class Smoke extends Instrumentation {
 Pet pet;boolean extended;
 android.view.accessibility.AccessibilityNodeInfo find(String text){
  if(Navigator.active==null)return null;
  android.view.accessibility.AccessibilityNodeInfo root=Navigator.active.getRootInActiveWindow();
  if(root==null)return null;
  for(android.view.accessibility.AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText(text))
   if(n.isVisibleToUser()&&text.equals(String.valueOf(n.getText())))return n;
  return null;
 }
 void waitFor(String text){
  for(int i=0;i<50;i++){if(find(text)!=null)return;SystemClock.sleep(180);}
  throw new AssertionError("didn't see "+text);
 }
 void waitStop(){
  for(int i=0;i<130;i++){
   boolean[] running={false};runOnMainSync(()->running[0]=pet.chat.screen.session!=null);
   if(!running[0])return;
   SystemClock.sleep(120);
  }
  throw new AssertionError("screen task timed out");
 }
 void pilot(String cmd,String expect){
  long begin=SystemClock.elapsedRealtime();
  runOnMainSync(()->pet.chat.submit(cmd));
  waitStop();
  log("screen "+cmd+" / "+pet.chat.displayed+" / "+(SystemClock.elapsedRealtime()-begin)+"ms");
  if(expect!=null)waitFor(expect);
 }
 // Simulate a slow, cancellable visual model. Everything else here (window,
 // screenshots, location checks, dispatch, button handlers) runs on Android.
 void movingTarget()throws Exception{
  Talk c=pet.chat;ScreenPilot s=c.screen;
  java.util.concurrent.atomic.AtomicInteger passes=new java.util.concurrent.atomic.AtomicInteger();
  java.util.concurrent.atomic.AtomicLong cancel=new java.util.concurrent.atomic.AtomicLong(-1);
  java.util.concurrent.atomic.AtomicBoolean resumed=new java.util.concurrent.atomic.AtomicBoolean();
  ScreenPilot.Locator locate=(d,f,goal,state)->{
   int n=passes.incrementAndGet();
   if(n==1){
    long start=SystemClock.elapsedRealtime();
    runOnMainSync(()->find("Move").performAction(16));
    for(int i=0;i<160&&!d.stopped;i++)SystemClock.sleep(20);
    if(d.stopped)cancel.set(SystemClock.elapsedRealtime()-start);
    // Stale response deliberately arrives after cancellation.
    return "{actions:[{op:'tap',x:500,y:500,label:'Decoy'}]}";
   }
   for(ScreenFrame.Box box:f.tree.boxes)if(box.text.equals("Target")){
    int y=1000*box.bounds.centerY()/f.height;
    if(y>560&&state.contains("点按 Target")&&!state.contains("尚未观察"))resumed.set(true);
    return "{actions:[{op:'tap',x:500,y:"+y+",label:'Target'}]}";
   }
   return "{actions:[]}";
  };
  long start=SystemClock.elapsedRealtime();
  runOnMainSync(()->{
   c.halt();c.waiting=true;c.speech.dismiss();pet.view.setAlpha(0);
   ScreenPilot.Session job=s.new Session(Navigator.active,"点按 Target",false,null,locate);
   s.session=job;job.later(job::plan,350);
  });
  waitStop();
  log("Moved target -> "+c.displayed+" / total "+(SystemClock.elapsedRealtime()-start)+"ms, cancel "+cancel.get()+"ms, requests "+passes.get()+", resumed "+resumed.get());
  check(cancel.get()>=0&&passes.get()>=2&&resumed.get(),"task did not restart with new state");
  waitFor("HitMoved");log("Moved target verified, decoy was not hit");
 }
 void features()throws Exception{
  Talk c=pet.chat;
  String op="var amounts=[19.9,20.1,10];var sum=amounts.reduce(function(a,b){return a+b;},0);assert(sum===50);console.log(sum);";
  try(java.io.InputStream js=getContext().getAssets().open("sample.js")){
   op=new String(MediaApi.read(js,60000),"UTF-8");
  }catch(java.io.FileNotFoundException missing){}
  long start=SystemClock.elapsedRealtime();
  try{String out=ScriptService.execute(pet,op);log("script "+out.substring(Math.max(0,out.length()-88))+" time "+(SystemClock.elapsedRealtime()-start));}
  catch(Throwable e){log("script failure "+e);}
  for(String fmt:new String[]{"docx","xlsx"}){
   try{
    byte[] file=Office.export(fmt,"鱼食\t数量\n虾米\t12");
    log("office "+Office.read(new MediaApi.FileData("test."+fmt,file)));
   }catch(Exception e){log("office failed "+e);}
  }
  runOnMainSync(()->{c.submit("应用列表");});
  for(int n=0;n<50&&c.displayed.startsWith("正在");n++)SystemClock.sleep(180);
  log("list "+c.displayed);
  try{
   int a=(int)c.diary.publish("早餐","txt","1990");
   int b=(int)c.diary.publish("中饭","txt","2010");
   int e=(int)c.diary.publish("晚餐","txt","1000");
   Deep d=new Deep();
   ProgramTools.prepare(c,d,"把作品 #"+a+"、#"+b+" 和 #"+e+" 合计成 Excel 表格并保存",c.serial,0,true);
   String total=d.ptc.run("var r=parallel([['work',{id:"+a+"}],['work',{id:"+b+"}],['work',{id:"+e+"}]]);"+
    "var n=r.reduce(function(sum,x){return sum+Number(x)},0);assert(n===5000);console.log('合计元\\n'+(n/100));");
   check(total.equals("合计元\n50"),"unexpected PTC output");
   String receipt=d.saveResult.save("xlsx",total);
   Workspace.Work saved=c.diary.work(0,"xlsx");
   check(saved.body.equals(total),"PTC saved a different result");
   log("PTC verified "+d.ptc.stats()+" / "+total+" / "+receipt);
  }catch(Throwable x){log("PTC failed "+x);}
  for(int n=0;n<50&&Navigator.active==null;n++)SystemClock.sleep(150);
  check(Navigator.active!=null,"no Navigator service");
  pet.startActivity(new Intent().setClassName("studio.rice.whale.smoke","studio.rice.whale.Stage").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  waitFor("Target");
  runOnMainSync(()->c.submit("允许屏幕识别"));
  SystemClock.sleep(800);
  log("screen enabled "+c.screen.enabled());
  try{pilot("预览操作 点击坐标 500 500","Ready");}catch(Throwable x){log("preview failed "+x);}
  try{pilot("点击坐标 500 500","Hit");}catch(Throwable x){log("tap failed "+x);}
  try{pilot("滑动坐标 820 800 到 820 380","Swipe");}catch(Throwable x){log("swipe failed "+x);}
  try{pilot("放大坐标 500 700","Zoom");}catch(Throwable x){log("zoom failed "+x);}
  try{
   long then=SystemClock.elapsedRealtime();
   runOnMainSync(()->{
    try{
     c.halt();c.waiting=true;c.speech.dismiss();pet.view.setAlpha(0);
     ScreenPilot s=c.screen;
     Sight.Action typing=new Sight.Action(new org.json.JSONObject("{op:'type',x:500,y:222,text:'Whale'}"),"输入 Whale");
     ScreenPilot.Session job=s.new Session(Navigator.active,"输入 Whale",false,typing);
     s.session=job;job.later(job::plan,130);
    }catch(Exception ex){throw new AssertionError(ex);}
   });
   waitStop();log("Type -> "+c.displayed+" / "+(SystemClock.elapsedRealtime()-then)+"ms");
   waitFor("Whale");log("Type verified in field");
  }catch(Throwable x){log("input failed "+x);}
  try{
   runOnMainSync(()->{
    try{
     c.halt();c.waiting=true;c.speech.dismiss();pet.view.setAlpha(0);
     ScreenPilot s=c.screen;
     ScreenPilot.Session job=s.new Session(Navigator.active,"点击目标",false,Sight.direct("点击坐标 500 500"));
     s.session=job;
     job.later(()->job.capture(first->{
      job.basis=job.latest=first;
      job.actions.add(job.direct);
      find("Popup").performAction(16);
      job.later(job::fresh,870);
     }),640);
    }catch(Exception e){throw new AssertionError(e);}
   });
   waitStop();
   log("Popup during decision -> "+c.displayed);
   waitFor("Changed");
   Navigator.active.performGlobalAction(1);
   SystemClock.sleep(900);
   waitFor("Zoom");log("Popup dismissed, old action did not reach button");
  }catch(Throwable x){log("popup check failed "+x);}
  try{movingTarget();}catch(Throwable x){log("moving target check failed "+x);}
  runOnMainSync(()->c.submit("关闭当前应用"));
  SystemClock.sleep(5800);
  log("Close current -> "+c.displayed);
  String events=c.logs.snapshot(false);log(events.substring(Math.max(0,events.length()-1250)));
 }

 void log(String line){
  Bundle b=new Bundle();b.putString("stream","\n"+line+"\n");sendStatus(0,b);
 }
 void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
 public void onCreate(Bundle args){super.onCreate(args);extended=args!=null&&args.containsKey("features");start();}
 public void onStart(){
  Bundle result=new Bundle();
  try{
   Context c=getTargetContext();
   check(Settings.canDrawOverlays(c),"missing test overlay permission");
   c.startActivity(new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   for(int i=0;i<240&&pet==null;i++){
    SystemClock.sleep(500);
    runOnMainSync(()->{if(Pet.active!=null&&Pet.active.chat!=null)pet=Pet.active;});
   }
   check(pet!=null,"service did not start");
   if(extended){
    features();result.putString("stream","Feature checks finished.\n");finish(Activity.RESULT_OK,result);return;
   }
   runOnMainSync(()->{
    check(pet.view.isAttachedToWindow(),"overlay not attached");
    check(!pet.chat.vault.configured(),"smoke tests require a clean emulator");
    log("Pet visible, SDK "+Build.VERSION.SDK_INT+" "+pet.dock.island.permissions());
    pet.chat.submit("缓存命中率");
    check(!pet.chat.waiting&&pet.chat.displayed.contains("缓存"),"cache command requires a model");
    log("Local usage command: "+pet.chat.displayed);
    pet.chat.submit("电量，同时打开闹钟，三秒后提醒我喝水");
    log(pet.chat.displayed);
    check(pet.chat.tasks.jobs.size()==1,"missing reminder");
   });
   SystemClock.sleep(4500);
   runOnMainSync(()->{
    check(pet.chat.tasks.jobs.get(1).done,"reminder never fired");
    log("Reminder complete");
    pet.chat.submit("贴边");
   });
   SystemClock.sleep(2000);
   runOnMainSync(()->{
    check(pet.dock.handle!=null,"side handle missing");
    log(pet.dock.result());pet.dock.handle.performClick();
   });
   SystemClock.sleep(2000);
   runOnMainSync(()->{
    check(!pet.dock.parked()&&pet.dock.handle==null,"restore did not clear handle");
    pet.chat.submit("暂时隐藏");
   });
   SystemClock.sleep(2000);
   runOnMainSync(()->{
    check(pet.dock.mode==Berth.HIDDEN&&pet.dock.handle==null,"hide failed");
    log(pet.dock.result());pet.dock.restore();
   });
   SystemClock.sleep(2000);
   runOnMainSync(()->{
    check(!pet.dock.parked(),"restore failed");
    pet.chat.submit("上岛30秒");
   });
   SystemClock.sleep(4400);
   runOnMainSync(()->{
    check(pet.dock.handle==null,"overlay masquerading as live notification");
    log(pet.dock.island.status()+"\n"+pet.dock.result()+"\n"+pet.chat.displayed);
    if(pet.dock.mode==Berth.TOP)check(pet.dock.island.confirmed,"missing promotion");
   });
   // Test the native notification separately, without assuming the emulator can
   // offer a promotion-settings screen or impersonating a user's grant.
   if(Build.VERSION.SDK_INT>=36){
    runOnMainSync(()->{
     Island island=pet.dock.island;
     if(pet.dock.parked())pet.dock.restore();else island.stop();
     Island.Api36.post(pet,island.manager(),60000,true);
    });
    SystemClock.sleep(2200);
    runOnMainSync(()->{
     NotificationManager nm=pet.dock.island.manager();
     int state=Island.Api36.state(nm);
     log("Independent NotificationManager check: "+(state==2?"promoted":state==1?"ordinary":"missing"));
     nm.cancel(Island.ID);
     check(state>0,"countdown not listed by NotificationManager");
    });
   }
   result.putString("stream","\nDevice checks finished.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable t){
   result.putString("stream","\nDevice check failed: "+t+"\n");finish(Activity.RESULT_CANCELED,result);
  }
 }
}
