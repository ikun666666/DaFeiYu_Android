package studio.rice.whale;
import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.widget.Toast;

final class Dock {
 final Pet pet;
 final Island island;
 int mode,homeX,homeY;
 ValueAnimator motion;
 View handle;
 boolean automatic,pulling;
 void peek(){
  if(parked())return;
  int where=pet.p.x*2+pet.p.width<=pet.w?Berth.LEFT:Berth.RIGHT;
  automatic=true;
  park(where,pet.p.x,pet.p.y,null,false);
 }
 Dock(Pet p){pet=p;island=new Island(p);}
 String prompt;
 boolean spoken;
 String last="本次启动后还没有移动记录";
 String result(){return last+(last.endsWith("。")?"":"。")+(parked()?"正在避让。":"现在在桌面上，角色可见。");}
 void record(String value){last=value;pet.chat.logs.event(value);}
 boolean parked(){return mode!=0;}
 Berth target(){return new Berth(mode,pet.w,pet.h,homeY+pet.p.height/2,pet.dp(automatic?43:21),pet.dp(28),pet.dp(automatic?65:58));}
 void request(int where,int seconds,String q,boolean voice){
  if(where==Berth.TOP){island.request(seconds,q,voice);return;}
  park(where,pet.p.x,pet.p.y,q,voice);
 }
 void park(int where,int x,int y,String q,boolean voice){
  if(parked()||where==0)return;
  if(where==Berth.TOP&&!island.confirmed)return;
  if(where!=Berth.TOP)island.stop();
  prompt=q;spoken=voice;
  if(!automatic)pet.chat.moves.remember(where,android.os.SystemClock.elapsedRealtime());
  record("开始避让 · "+Berth.label(where));
  mode=where;homeX=x;homeY=y;
  Talk c=pet.chat;
  c.hands.endCall();c.voice.stop();c.hide();c.speech.dismiss();
  pet.hideTarget();pet.home.dismiss();

  animate(false);
 }
 void stopMotion(){
  if(motion!=null){motion.removeAllListeners();motion.cancel();motion=null;}
 }
 void touch(boolean yes){
  if(yes)pet.p.flags&=~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
  else pet.p.flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
 }
 void animate(boolean back){
  stopMotion();touch(false);
  Berth b=target();
  int side=pet.p.width;
  float x0=back?homeX:pet.p.x,y0=back?homeY:pet.p.y;
  float x1=b.x+(b.w-side)/2f,y1=b.y+(b.h-side)/2f;
  pet.view.setVisibility(View.VISIBLE);
  motion=ValueAnimator.ofFloat(back?1:0,back?0:1);
  motion.setDuration(mode==Berth.TOP||mode==Berth.HIDDEN?420:290);
  motion.addUpdateListener(a->{
   float t=(float)a.getAnimatedValue(),s=1-(automatic?.53f:.89f)*t;
   int x=Math.round(x0+(x1-x0)*t);
   int y=Math.round(y0+(y1-y0)*t-pet.dp(22)*4*t*(1-t));
   if(automatic){
    float gait=(float)Math.sin(Math.PI*t*4);
    y-=Math.round(pet.dp(8)*Math.abs(gait));pet.view.setRotation(gait*8);
   }
   pet.move(x,y);
   pet.view.setTranslationX(x-pet.p.x);pet.view.setTranslationY(y-pet.p.y);
   pet.view.setScaleX(s);pet.view.setScaleY(s);
   pet.view.setAlpha(Math.min(1,(1-t)*5));
  });
  motion.addListener(new AnimatorListenerAdapter(){
   public void onAnimationEnd(Animator a){motion=null;if(back)finish();else settle();}
  });
  motion.start();
 }
 void restore(){
  boolean pending=island.waiting;
  island.stop();
  if(!parked()){if(pending)pet.chat.say("已取消实时活动申请。");return;}
  pet.foreground.manual();
  if(pulling){pulling=false;pet.view.release();}
  prompt=null;removeHandle();animate(true);
 }
 void finish(){
  pet.chat.logs.event("桌宠恢复");
  mode=0;automatic=false;pulling=false;touch(true);pet.view.setRotation(0);pet.view.setVisibility(View.VISIBLE);
  pet.view.setTranslationX(0);pet.view.setTranslationY(0);
  pet.view.setScaleX(1);pet.view.setScaleY(1);pet.view.setAlpha(1);
  pet.move(homeX,homeY);pet.view.wave();pet.chat.tasks.pump();
 }
 void settle(){
  pet.view.setVisibility(View.GONE);
  pet.chat.logs.event("收起动画完成");
  if(mode==Berth.TOP)record("系统确认了实时活动，无法确认是否显示在前摄旁");
  else if(mode==Berth.HIDDEN)record("已完全隐藏，没有留在屏幕边缘");
  else showHandle();
  if(!parked())return;
  String message=mode==Berth.HIDDEN?"我藏好啦，点桌面图标就能叫我回来。":mode==Berth.TOP?"系统接收了倒计时，到点我就回来。":"我贴到"+Berth.label(mode)+"啦，点尾巴叫我回来。";
  if(prompt!=null){
   Talk c=pet.chat;
   c.action(prompt,result());prompt=null;c.lastReply=message;
   Output pref=c.preferences();
   if(pref.read(spoken)&&c.vault.configured())c.voice.read(message,pref.voice);
   else Toast.makeText(pet,message,Toast.LENGTH_SHORT).show();
  }
 }
 void showHandle(){
  if((mode!=Berth.LEFT&&mode!=Berth.RIGHT)||handle!=null)return;
  Berth b=target();
  WindowManager.LayoutParams p=new WindowManager.LayoutParams(b.w,b.h,2038,
   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  p.gravity=Gravity.LEFT|Gravity.TOP;p.x=b.x;p.y=b.y;
  handle=automatic?new Peek(pet,mode==Berth.RIGHT):new View(pet){
   final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
   final Path tail=new Path();
   protected void onDraw(Canvas c){
    float d=getResources().getDisplayMetrics().density,w=getWidth()/d,h=getHeight()/d;
    c.scale(d,d);
    brush.setColor(isPressed()?0xf03557a2:0xd51c294e);
    c.drawRoundRect(mode==Berth.LEFT?-14:1,3,mode==Berth.RIGHT?w+14:w-1,h-3,13,13,brush);
    c.translate(w/2,h/2-1);
    c.rotate(mode==Berth.LEFT?90:-90);
    brush.setColor(0xff98dfff);
    tail.reset();tail.moveTo(0,6);tail.cubicTo(-1,-1,-9,4,-10,-5);
    tail.quadTo(-3,-6,0,-1);tail.quadTo(3,-6,10,-5);
    tail.cubicTo(9,4,1,-1,0,6);c.drawPath(tail,brush);
    brush.setColor(0xfff2fbff);c.drawCircle(-16,-1,1.3f,brush);c.drawCircle(16,-1,1.3f,brush);
   }
  };
  if(!automatic)handle.setContentDescription("叫大肥鱼回来");
  handle.setOnClickListener(v->restore());
  handle.setOnTouchListener(new View.OnTouchListener(){
   float anchorX,anchorY;
   public boolean onTouch(View v,MotionEvent e){
    if(handle!=v||motion!=null)return false;
    float x=e.getRawX(),y=e.getRawY();
    float density=pet.getResources().getDisplayMetrics().density;
    switch(e.getActionMasked()){
     case MotionEvent.ACTION_DOWN:
      anchorX=x;anchorY=y;return false;
     case MotionEvent.ACTION_MOVE:
      if(!pulling){
       if(Math.hypot(x-anchorX,y-anchorY)<pet.dp(7))return false;
       v.cancelLongPress();v.setPressed(false);v.animate().cancel();v.setAlpha(0);
       pulling=true;pet.foreground.manual();pet.home.touched();
       pet.view.setVisibility(View.VISIBLE);pet.view.setScaleX(1);pet.view.setScaleY(1);
       pet.view.setTranslationX(0);pet.view.setTranslationY(0);pet.view.setRotation(0);pet.view.setAlpha(1);
       pet.view.grab(anchorX/density,anchorY/density,e.getEventTime());
       v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
      }
      pet.view.pull(x/density,y/density,e.getEventTime());
      pet.move(Math.round(x)-pet.p.width/2,b.y+(b.h-pet.p.height)/2+Math.round(y-anchorY));return true;
     case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:
      if(!pulling)return false;
      homeX=pet.p.x;homeY=pet.p.y;removeHandle();finish();pet.view.release();
      record("从侧边拖回桌宠");return true;
    }
    return false;
   }
  });
  handle.setOnLongClickListener(v->{if(pulling)return true;automatic=false;island.stop();removeHandle();mode=Berth.HIDDEN;record("已完全隐藏，没有留在屏幕边缘");
   Toast.makeText(pet,"已隐藏，点桌面图标或常驻通知恢复",Toast.LENGTH_SHORT).show();return true;});
  try{pet.wm.addView(handle,p);record(automatic?"已自动避让，在"+Berth.label(mode)+"探头":"已添加"+Berth.label(mode)+"鲸尾");pet.chat.logs.event("侧边悬浮窗已添加 "+b.x+","+b.y+" "+b.w+"×"+b.h);handle.setAlpha(0);handle.animate().alpha(.84f).setDuration(140).start();}
  catch(RuntimeException e){record("添加侧边悬浮窗失败 "+e.getClass().getSimpleName());handle=null;island.stop();finish();pet.chat.action(prompt,"未能贴边，我留在桌面。");prompt=null;pet.chat.say("未能贴边，我留在桌面。");}
 }
 void rotate(){
  if(!parked())return;
  if(pulling){pet.view.release();removeHandle();finish();return;}
  stopMotion();removeHandle();settle();
 }
 void removeHandle(){
  if(handle==null)return;
  View old=handle;handle=null;old.animate().cancel();old.setOnTouchListener(null);
  if(old.getParent()!=null)pet.wm.removeViewImmediate(old);
 }
 void close(){island.stop();stopMotion();removeHandle();}
}
