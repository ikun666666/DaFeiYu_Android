package studio.rice.whale;
import android.accessibilityservice.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

// Only one foreground request can own the pointer. Accessibility events and
// local frames continue to arrive while a request is in flight.
final class ScreenPilot {
 final Talk c;
 Session session;
 long lastShot;
 ScreenPilot(Talk t){c=t;}
 static long now(){return SystemClock.elapsedRealtime();}
 boolean enabled(){return c.settings.getBoolean("vision",false);}
 void stop(){if(session!=null)session.end(null);}
 void changed(AccessibilityEvent e){
  if(session==null||e==null||e.getPackageName()==null||c.pet.getPackageName().contentEquals(e.getPackageName()))return;
  session.event(e);
 }
 boolean command(String q){
  if(q.matches("屏幕耗时|屏幕操作耗时|屏幕操作状态")){c.say(c.settings.getString("lastScreen","还没有屏幕操作记录。"));return true;}
  if(q.equals("停止屏幕操作")||q.equals("停止操作")){stop();c.say("已停止屏幕操作。");return true;}
  if(q.equals("关闭屏幕操作")){stop();c.settings.edit().putBoolean("vision",false).apply();c.say("屏幕识别已关闭。");return true;}
  if(q.equals("开启屏幕操作")||q.equals("屏幕操作说明")){
   c.say("需要开启“大肥鱼页面导航”。仅在你委托操作时取图，带网格的当前画面会发给 DeepSeek。不会保存截图。坐标为左上 0,0 到右下 1000,1000。了解后发“允许屏幕识别”，随时可说“停止操作”。");return true;
  }
  if(q.equals("允许屏幕识别")){
   if(!c.hands.locked())c.settings.edit().putBoolean("vision",true).apply();
   c.say(enabled()?"已允许。说“预览操作 点开搜索”先看位置，或说“看屏幕，帮我点开搜索”。"+(Navigator.active==null?Navigator.ENABLE:""):"请先解锁。");return true;
  }
  if(q.matches("^(?:请)?(?:帮我)?(?:操作屏幕|屏幕操作|看屏幕|看一下屏幕|看下屏幕|看着屏幕|预览操作|看看屏幕|看图操作|屏幕预览|(?:点击|滑动|放大|缩小)坐标).*")){
   start(q,q.contains("预览"));return true;
  }
  return false;
 }
 void start(String q,boolean preview){
  if(Build.VERSION.SDK_INT<30){c.say("屏幕识别需要 Android 11 或更高版本。");return;}
  if(!enabled()){command("开启屏幕操作");return;}
  if(c.hands.locked()||c.hands.guest||Sight.sensitiveGoal(q)||q.matches("(?s).*(?:别点|不要操作|禁止操作|不要点击|别操作).*")){c.say("已停下，锁屏、访客或敏感操作不能代办。");return;}
  if(Navigator.active==null){c.say(Navigator.ENABLE);return;}
  String goal=Sight.goal(q);
  if(goal.isEmpty())goal="只描述当前屏幕，不执行操作";
  try{
   Sight.Action local=Sight.direct(goal);
   if(local==null&&!c.vault.configured()){c.say("看图需要先连接 DeepSeek。指定网格坐标可离线预览。");return;}
   stop();session=new Session(Navigator.active,goal,preview,local);
   c.waiting=true;c.speech.dismiss();c.pet.view.setAlpha(0);
   session.later(session::plan,130);
  }catch(Exception ex){c.say("请核对坐标，避开系统栏。");}
 }
 interface Locator{
  String locate(Deep d,ScreenFrame frame,String goal,String state)throws Exception;
 }
 private String locate(Deep d,ScreenFrame frame,String goal,String state)throws Exception{
  byte[] jpeg=frame.jpeg();
  if(d.stopped)return "";
  JSONArray messages=new JSONArray().put(Deep.message("system",Sight.PROMPT)).put(Deep.message("user",goal));
  String key=c.vault.read();
  new MediaApi(d,key).attach(messages,new MediaApi.FileData("frame.jpg",jpeg),state);
  return d.stream(key,messages,480,false,t->{});
 }
 final class Session{
  final Locator locator;
  final Navigator nav;final String goal;final boolean preview;
  final Sight.Action direct;
  final long started=now(); final int epoch=c.serial;
  final ScreenTask task;
  final ArrayDeque<Sight.Action> actions=new ArrayDeque<>();
  int generation,executed,replans,attempts,seen;
  long change,requestAt,firstAt,modelMs,shotMs,firstAction;
  String app="",trace="";
  ScreenFrame basis,latest;
  boolean sampling,thinking,acting,more,review;
  Deep model;View dot;
  Session(Navigator n,String g,boolean p,Sight.Action a){this(n,g,p,a,ScreenPilot.this::locate);}
  Session(Navigator n,String g,boolean p,Sight.Action a,Locator l){
   nav=n;goal=g;preview=p;direct=a;task=new ScreenTask(g);locator=l;
  }
  boolean valid(){
   if(session!=this)return false;
   if(c.dead||c.serial!=epoch||nav!=Navigator.active||c.hands.guest||c.hands.locked()||!enabled()||c.pet.dock.parked()){
    end(c.dead?null:"已停下，操作环境发生变化。");return false;
   }
   return true;
  }
  void later(Runnable r,long ms){
   int gen=generation;
   c.main.postDelayed(()->{if(gen==generation&&valid())try{r.run();}catch(IllegalArgumentException e){end(e.getMessage());}catch(RuntimeException e){end("页面已变化，操作停止。");}},ms);
  }
  void reconsider(){
   review=false;
   if(acting||basis==null)return;
   ScreenFrame.Tree now=inspect();
   String cause=basis.tree.change(now);
   if(!cause.isEmpty())stale(cause);
  }
  void event(AccessibilityEvent e){
   int type=e.getEventType();
   if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED||type==AccessibilityEvent.TYPE_WINDOWS_CHANGED){
    change=now();
    if(!acting&&basis!=null&&!review){review=true;later(this::reconsider,36);}
   }else if(type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED||type==AccessibilityEvent.TYPE_VIEW_SCROLLED){
    if(!acting&&basis!=null&&!review){review=true;later(this::reconsider,65);}
   }
  }
  ScreenFrame.Tree inspect(){
   ScreenFrame.Tree t=new ScreenFrame.Tree(nav.getRootInActiveWindow());
   if(t.pkg.equals(c.pet.getPackageName())||!app.isEmpty()&&!app.equals(t.pkg))throw new IllegalArgumentException("前台应用已经切换，已停止。");
   if(app.isEmpty())app=t.pkg;
   return t;
  }
  void plan(){
   if(now()-started>35000||++attempts>4){end("多次变动或等待过久，已停下。");return;}
   capture(frame->{
    basis=latest=frame;
    if(direct!=null){actions.add(direct);check();return;}
    final Deep d=c.choices.client(goal,true);
    Catalog.Model info=c.choices.models.get(d.model);
    if(info!=null&&!info.image){end("当前模型不支持图片，请切换视觉模型。");return;}
    d.effort="off";d.json=true;model=d;thinking=true;int gen=generation;
    requestAt=now();
    final int version=task.begin(d);
    c.net.execute(()->{
     try{
      if(d.stopped)return;
      String text=locator.locate(d,frame,goal,task.input());
      if(d.stopped)return;
      JSONObject obj=new JSONObject(text);
      List<Sight.Action> batch=Sight.read(obj,goal);
      c.main.post(()->{
       if(gen!=generation||!valid()||!task.accept(version,d))return;
       more=obj.optBoolean("more")&&!preview;
       task.expect(obj.optString("expect",""));
       c.countUsage(d,Talk.Source.WORK);modelMs+=now()-requestAt;thinking=false;model=null;
       if(batch.isEmpty()){end(executed==0?"屏幕判断（未操作）"+Recall.cut(obj.optString("reason","没有确定目标。"),200):"已完成请求的手势。");return;}
       actions.addAll(batch);
       fresh();
      });
     }catch(Exception e){
      c.main.post(()->{if(gen==generation&&valid())end(e instanceof Deep.Failure||e instanceof IllegalArgumentException?e.getMessage():"视觉接口未返回可验证坐标，已停止。");});
     }
    });
    later(this::observe,490);
    later(()->{if(thinking)end("定位等待超时，未使用旧坐标。");},c.controls.get(Knobs.Key.planTimeout)*1000L);
   });
  }
  void observe(){
   if(!thinking)return;
   capture(f->{
    latest=f;
    String why=basis.tree.change(f.tree);
    if(!why.isEmpty()||Sight.changed(basis.pixels,f.pixels,null)){stale(why.isEmpty()?"屏幕出现大范围变化，旧动作失效。":why);return;}
    if(thinking)later(this::observe,500);
   });
  }
  void fresh(){
   if(sampling){later(this::fresh,40);return;}
   if(now()-latest.at<180&&change<latest.at){check();return;}
   capture(f->{latest=f;check();});
  }
  void check(){
   Sight.Action a=actions.peek();
   if(a==null){end("已完成请求的手势。");return;}
   if(basis.differs(latest,a)||now()-basis.at>c.controls.get(Knobs.Key.planTimeout)*1000L){stale();return;}
   int x=a.x*latest.width/1000,y=a.y*latest.height/1000;
   ScreenFrame.Tree current=inspect();
   if(!current.same(latest.tree)||!current.around(x,y).equals(latest.tree.around(x,y))){stale();return;}
   if(!preview&&a.op.equals("tap")&&actions.size()>1){
    Iterator<Sight.Action> batch=actions.iterator();batch.next();Sight.Action following=batch.next();
    if(following.op.equals("type")){
     int tx=following.x*latest.width/1000,ty=following.y*latest.height/1000;
     for(ScreenFrame.Box box:current.boxes)if(box.node.isEditable()&&box.bounds.contains(x,y)&&box.bounds.contains(tx,ty)){
      actions.remove();check();return;
     }
    }
   }
   try{if(!preview)current.choose(a,x,y,direct!=null);}
   catch(IllegalArgumentException e){end(e.getMessage());return;}
   mark(x,y);long markerAt=now();
   later(()->{
    unmark();
    if(preview){end("只预览了 "+a+"，没有操作。");return;}
    ScreenFrame.Tree t=inspect();
    if(!t.same(current)||!t.around(x,y).equals(current.around(x,y))||change>markerAt||now()-latest.at>435+c.controls.get(Knobs.Key.previewMs)){
     stale();return;
    }
    try{
     ScreenFrame.Box box=t.choose(a,x,y,direct!=null);acting=true;actions.remove();
     if(firstAction==0)firstAction=now()-started;
     if(a.op.equals("type")){
      Bundle value=new Bundle();value.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,a.text);
      // Never replace an existing draft or submit an input field.
      if(!box.node.refresh()||box.node.isPassword()||box.node.getText()!=null&&box.node.getText().length()!=0&&!box.node.isShowingHintText()){end("输入框已有内容或已变化，未替换文字。");return;}
      if(box.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,value))done(a);else end("控件没有接受输入。");
     }else if(!nav.dispatchGesture(gesture(a,latest.width,latest.height),new AccessibilityService.GestureResultCallback(){
      public void onCompleted(GestureDescription g){if(valid())done(a);}
      public void onCancelled(GestureDescription g){if(valid())end("手势被系统取消。");}
     },c.main))end("系统拒绝手势。");
    }catch(RuntimeException e){end("目标状态已经改变，没有继续。");}
   },preview?1150:c.controls.get(Knobs.Key.previewMs));
  }
  void done(Sight.Action a){
   executed++;trace+=" "+a;acting=false;task.completed(a);
   if(actions.isEmpty()&&more&&executed<6&&attempts<4){
    task.invalidate("已执行一步，核实效果后继续未完成的部分。");
    generation++;review=false;sampling=false;basis=latest=null;more=false;later(this::plan,300);return;
   }
   if(actions.isEmpty()||executed>=6){end("已执行"+trace+"。");return;}
   later(this::fresh,240);
  }
  void stale(){stale("局部像素、窗口或控件变化，放弃尚未执行的坐标。");}
  void stale(String reason){
   if(session!=this)return;
   unmark();generation++;actions.clear();basis=latest=null;review=false;
   task.invalidate(reason);if(thinking)modelMs+=now()-requestAt;
   if(model!=null){model.stop();model=null;}thinking=false;sampling=false;
   if(direct!=null||++replans>c.controls.get(Knobs.Key.reroute)){end("画面变化，已放弃旧坐标。");return;}
   later(this::plan,300);
  }
  void capture(java.util.function.Consumer<ScreenFrame> next){
   if(Build.VERSION.SDK_INT<30){end("需要 Android 11。");return;}
   if(sampling||now()-lastShot<380){later(()->capture(next),Math.max(50,380-(now()-lastShot)));return;}
   ScreenFrame.Tree tree;
   try{tree=inspect();}catch(IllegalArgumentException e){end(e.getMessage());return;}
   sampling=true;lastShot=now();
   int gen=generation;long stamp=now();
   Api30.read(nav,c.main,tree,frame->{
    if(gen!=generation||!valid())return;
    sampling=false;
    if(frame==null){end("系统不允许截图，已停止。");return;}
    if(!tree.same(inspect())){stale();return;}
    seen++;shotMs+=now()-stamp;if(firstAt==0)firstAt=now()-started;
    next.accept(frame);
   });
   later(()->{if(sampling&&lastShot<=stamp)end("取图超时，已停止。");},2600);
  }
  void mark(int x,int y){
   unmark();int size=c.pet.dp(36);
   dot=new View(nav){
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    protected void onDraw(Canvas canvas){
     float r=getWidth()/2f;p.setColor(0x662f84ff);canvas.drawCircle(r,r,r-3,p);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(Color.WHITE);canvas.drawCircle(r,r,r-4,p);
     p.setColor(0xff1475ff);canvas.drawCircle(r,r,r-8,p);p.setStyle(Paint.Style.FILL);canvas.drawCircle(r,r,5,p);
    }
   };
   WindowManager.LayoutParams w=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
     WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
   w.gravity=Gravity.TOP|Gravity.LEFT;w.x=x-size/2;w.y=y-size/2;
   nav.getSystemService(WindowManager.class).addView(dot,w);
  }
  void unmark(){
   if(dot!=null)try{nav.getSystemService(WindowManager.class).removeViewImmediate(dot);}catch(RuntimeException ignored){}finally{dot=null;}
  }
  void end(String msg){
   if(session!=this)return;
   generation++;session=null;unmark();if(model!=null)model.stop();
   if(!c.dead){c.waiting=false;if(!c.pet.dock.parked())c.pet.view.setAlpha(1);}
   String timing="屏幕操作 · 本机取图 "+seen+" 次 "+shotMs+"ms · 首帧 "+firstAt+"ms · 模型 "+modelMs+"ms · 首动作 "+firstAction+"ms · 重定位 "+replans+" · 已执行 "+executed+" · 总耗时 "+(now()-started)+"ms";
   c.logs.event(timing);c.settings.edit().putString("lastScreen",timing).apply();
   if(msg!=null&&!c.dead&&!c.hands.locked())c.say(msg+(executed>0&&!msg.startsWith("已执行")?" 已执行 "+executed+" 步。":""));
  }
 }
 static GestureDescription gesture(Sight.Action a,int w,int h){
  float x=w*a.x/1000f,y=h*a.y/1000f;
  GestureDescription.Builder plan=new GestureDescription.Builder();
  if(a.op.startsWith("zoom")){
   boolean in=a.op.equals("zoom_in");
   for(int sign=-1;sign<=1;sign+=2){
    Path line=new Path();line.moveTo(x+sign*w*(in?.049f:.158f),y);line.lineTo(x+sign*w*(in?.158f:.049f),y);
    plan.addStroke(new GestureDescription.StrokeDescription(line,0,320));
   }
  }else{
   Path line=new Path();line.moveTo(x,y);
   boolean swipe=a.op.equals("swipe");if(swipe)line.lineTo(a.x2*w/1000f,a.y2*h/1000f);
   plan.addStroke(new GestureDescription.StrokeDescription(line,0,swipe?275:55));
  }
  return plan.build();
 }
 static final class Api30 {
  static void read(Navigator nav,Handler handler,ScreenFrame.Tree tree,java.util.function.Consumer<ScreenFrame> next){
   long stamp=now();
   nav.takeScreenshot(Display.DEFAULT_DISPLAY,nav.getMainExecutor(),new AccessibilityService.TakeScreenshotCallback(){
    public void onSuccess(AccessibilityService.ScreenshotResult data){
     ScreenFrame frame=null;
     try(android.hardware.HardwareBuffer buf=data.getHardwareBuffer()){
      Bitmap hw=Bitmap.wrapHardwareBuffer(buf,data.getColorSpace());
      if(hw!=null){
       int w=hw.getWidth(),h=hw.getHeight();
       float r=Math.min(1,1000f/Math.max(w,h));
       Bitmap scaled=Bitmap.createScaledBitmap(hw,Math.round(w*r),Math.round(h*r),true);
       Bitmap b=scaled.copy(Bitmap.Config.ARGB_8888,false);if(scaled!=hw)scaled.recycle();hw.recycle();
       frame=new ScreenFrame(tree,b,w,h,stamp);
      }
     }catch(RuntimeException ignored){}
     try{next.accept(frame);}catch(RuntimeException ex){next.accept(null);}
    }
    public void onFailure(int code){next.accept(null);}
   });
  }
 }
}
