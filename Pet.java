package studio.rice.whale;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
public class Pet extends Service {
 WindowManager wm; Companion view; WindowManager.LayoutParams p;
 Talk chat;Home home;Foreground foreground;
 final Dock dock=new Dock(this);
 static Pet active;
 Notification ongoing;
 boolean micReady;
 boolean enableMic(){
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0)return false;
  try{
   if(Build.VERSION.SDK_INT>=30)startForeground(1,ongoing,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE|(Build.VERSION.SDK_INT>=34?android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE:0));
   micReady=true;return true;
  }catch(RuntimeException ex){micReady=false;return false;}
 }
 void resize(boolean big){
  change(big?268:142);
 }
 int side;
 void change(int value){
  getSharedPreferences("tuning",0).edit().putInt("size",value).apply();
  resizeTo(value);
 }
 void resizeTo(int value){
  int old=p.width;side=value;large=value>142;size();int offset=(old-p.width)/2;move(p.x+offset,p.y+offset);
 }
 int w,h; boolean large;
 public IBinder onBind(Intent i){return null;}
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void size(){
  android.util.DisplayMetrics m=getResources().getDisplayMetrics();
  w=m.widthPixels;h=m.heightPixels;
  p.width=p.height=Math.min(Math.min(w,h),dp(side));
 }
 void move(int x,int y){
  p.x=Math.max(0,Math.min(x,w-p.width));p.y=Math.max(0,Math.min(y,h-p.height));
  if(view.isAttachedToWindow())wm.updateViewLayout(view,p);
  if(chat!=null)chat.speech.position();
 }
 public void onConfigurationChanged(android.content.res.Configuration c){
  super.onConfigurationChanged(c);if(home!=null)home.dismiss();if(chat!=null){chat.voice.end(true);chat.hide();chat.speech.dismiss();}size();move(p.x,p.y);dock.rotate();
 }
 TextView target;
 final int[] location=new int[2];
 void showTarget(){
  if(target!=null)return;
  target=new TextView(this);target.setGravity(Gravity.CENTER);target.setTextSize(15);
  target.setTextColor(Color.WHITE);paintTarget(false);
  WindowManager.LayoutParams q=new WindowManager.LayoutParams(dp(160),dp(50),2038,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
  q.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;q.y=dp(20);
  try{wm.addView(target,q);}catch(RuntimeException ignored){target=null;}
 }
 void paintTarget(boolean active){
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
  bg.setCornerRadius(dp(25));bg.setColor(active?0xffaa3c61:0xee27345d);
  target.setBackground(bg);target.setText(active?"松开退出":"拖到这里退出");
 }
 void hideTarget(){if(target!=null){wm.removeViewImmediate(target);target=null;}}
 public void onCreate(){
  super.onCreate();
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("pet","桌面陪伴",NotificationManager.IMPORTANCE_LOW));
  PendingIntent close=PendingIntent.getService(this,0,new Intent(this,Pet.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent quiet=PendingIntent.getService(this,1,new Intent(this,Pet.class).setAction("quiet"),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent restore=PendingIntent.getService(this,2,new Intent(this,Pet.class).setAction("restore"),PendingIntent.FLAG_IMMUTABLE);
  ongoing=new Notification.Builder(this,"pet").setSmallIcon(android.R.drawable.star_on)
    .setContentIntent(restore).setContentTitle("大肥鱼在桌面陪你").setContentText("点通知召回 · 拖到屏幕边缘避让").setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setSound(null)
    .addAction(new Notification.Action.Builder(null,"停止监听",quiet).build())
    .addAction(new Notification.Action.Builder(null,"退出",close).build()).build();
  if(Build.VERSION.SDK_INT>=34)startForeground(1,ongoing,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
  else if(Build.VERSION.SDK_INT>=30)startForeground(1,ongoing,0);
  else startForeground(1,ongoing);
  active=this;
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==0)enableMic();
  wm=getSystemService(WindowManager.class);
  view=new Companion(this);chat=new Talk(this);
  side=chat.settings.getInt("size",142);large=side>142;view.delay(chat.settings.getInt("nap",0));
  p=new WindowManager.LayoutParams(-2,-2,2038,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
  p.gravity=Gravity.TOP|Gravity.LEFT;size();move(w-p.width,(h-p.height)*2/3);
  home=new Home(this);foreground=new Foreground(this);
  view.setOnTouchListener(new View.OnTouchListener(){
   float a,b,px,py; int x,y,edge;boolean drag,over,holding;
   long last;
   float density=getResources().getDisplayMetrics().density;
   boolean head;
   Runnable single=()->{
    if(active!=Pet.this||drag||holding||home.touching||dock.parked())return;
    if(head&&!home.body.gone())home.interact(Life.Care.PAT,true);else home.reveal();
   };
   Runnable speak=()->{if(!drag&&active==Pet.this&&!home.body.gone()){holding=true;last=0;home.entered();chat.voice.begin();}};
   Runnable grab=()->{
    drag=true;last=0;view.grab(a/density,b/density,SystemClock.uptimeMillis());
    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    showTarget();
   };
   public boolean onTouch(View v,MotionEvent e){
    float dx=e.getRawX()-a,dy=e.getRawY()-b;
    switch(e.getActionMasked()){
     case MotionEvent.ACTION_DOWN:
      v.removeCallbacks(single);home.touching=true;home.touched();home.dismiss();
      a=e.getRawX();b=e.getRawY();x=p.x;y=p.y;edge=0;drag=over=holding=false;chat.voice.stop();
      v.postDelayed(speak,360);break;
     case MotionEvent.ACTION_MOVE:
      if(holding){chat.voice.move(dy < -dp(55));break;}
      if(!drag&&Math.hypot(dx,dy)>dp(10)){v.removeCallbacks(speak);grab.run();}
      if(drag){
       view.pull(e.getRawX()/density,e.getRawY()/density,e.getEventTime());
       move(x+(int)dx,y+(int)dy);
       if(target!=null){
        int[] pos=location;target.getLocationOnScreen(pos);
        boolean in=Math.abs(e.getRawX()-pos[0]-target.getWidth()/2)<dp(88)
          &&Math.abs(e.getRawY()-pos[1]-target.getHeight()/2)<dp(42);
        int next=in?0:Berth.drag(x,y,(int)dx,(int)dy,p.width,w,dp(14));
        if(in!=over||edge!=next){
         over=in;edge=next;paintTarget(in);
         if(edge!=0)target.setText(edge==Berth.TOP?"松开申请实时活动":"松开贴边");
         if(in||edge!=0)v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
       }
      }break;
     case MotionEvent.ACTION_UP:
      home.touching=false;
      v.removeCallbacks(speak);
      if(holding){holding=false;chat.voice.end(dy < -dp(55));break;}
      if(drag){hideTarget();if(over)stopSelf();else {view.release();if(edge==Berth.TOP){move(x,y);dock.island.request(0,null,false);}else if(edge!=0)dock.park(edge,x,y,null,false);}last=0;break;}
      if(home.body.gone()){last=0;home.reveal();break;}
      if(last!=0 && e.getEventTime()-last<320 && Math.hypot(a-px,b-py)<dp(42)){
       last=0;home.entered();view.wave();chat.open();
       }
      else {last=e.getEventTime();px=a;py=b;head=e.getY()<v.getHeight()*.535f;v.postDelayed(single,305);}break;
     case MotionEvent.ACTION_CANCEL:home.touching=false;v.removeCallbacks(single);v.removeCallbacks(speak);if(holding){holding=false;chat.voice.end(true);}hideTarget();if(drag)view.release();break;
    }return true;
   }
  });
  try{
   wm.addView(view,p);home.start();foreground.restart();
   Toast.makeText(this,"摸头 · 点围裙照料 · 双击聊天 · 长按说话",Toast.LENGTH_LONG).show();
  }
  catch(RuntimeException e){Toast.makeText(this,"请在设置中允许大肥鱼显示悬浮窗",Toast.LENGTH_LONG).show();stopSelf();}
 }
 public int onStartCommand(Intent i,int flags,int id){if(i!=null&&"stop".equals(i.getAction()))stopSelf();
  if(i!=null&&"restore".equals(i.getAction())){foreground.manual();dock.restore();}
  if(i!=null&&"letter".equals(i.getAction())){dock.restore();home.mind.readLetter();}
  if(i!=null&&"quiet".equals(i.getAction())&&chat!=null){chat.voice.end(true);chat.halt();chat.hands.command("停止监听",false);}return START_NOT_STICKY;}
 public void onDestroy(){active=null;if(foreground!=null)foreground.close();if(home!=null)home.close();dock.close();if(chat!=null)chat.destroy();hideTarget();if(view!=null&&view.isAttachedToWindow())wm.removeViewImmediate(view);if(view!=null)view.close();super.onDestroy();}
}
