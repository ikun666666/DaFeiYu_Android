package studio.rice.whale;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.*;

// Replies never take keyboard focus. Only the visible bubble receives touches.
final class Speech {
 final Pet pet;
 final Handler main=new Handler(Looper.getMainLooper());
 final Runnable remove=this::dismiss;
 Balloon bubble;
 TextView label;
 WindowManager.LayoutParams params;
 boolean reading,streaming,muted;
 Deep following;
 int cueStart;
 final Runnable resume=()->{reading=false;scrollCue();};
 final android.text.style.BackgroundColorSpan highlightBg=new android.text.style.BackgroundColorSpan(0xffbce7ff);
 final android.text.style.ForegroundColorSpan highlightFg=new android.text.style.ForegroundColorSpan(0xff1036a5);
 void follow(Deep owner,String text){
  if(bubble==null||label==null||!text.contentEquals(label.getText()))return;
  main.removeCallbacks(remove);main.removeCallbacks(resume);
  following=owner;reading=false;cueStart=0;
  label.setText(text,TextView.BufferType.SPANNABLE);
  bubble.scrollTo(0,0);
 }
 void scrollCue(){
  if(following==null||label==null||reading)return;
  android.text.Layout layout=label.getLayout();
  if(layout==null)return;
  int line=layout.getLineForOffset(cueStart);
  int visible=bubble.getHeight()-bubble.getPaddingTop()-bubble.getPaddingBottom();
  int target=Math.max(0,layout.getLineTop(line)-visible/4);
  bubble.smoothScrollTo(0,target);
 }
 void clearHighlight(){
  if(label!=null&&label.getText() instanceof android.text.Spannable){
   android.text.Spannable s=(android.text.Spannable)label.getText();
   s.removeSpan(highlightBg);s.removeSpan(highlightFg);
  }
 }
 void highlight(Deep owner,Cues.Part part){
  if(owner!=following||label==null||!(label.getText() instanceof android.text.Spannable))return;
  android.text.Spannable s=(android.text.Spannable)label.getText();
  if(part.to>s.length())return;
  clearHighlight();cueStart=part.from;
  s.setSpan(highlightBg,part.from,part.to,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  s.setSpan(highlightFg,part.from,part.to,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  scrollCue();
 }
 void finish(Deep owner){
  if(following!=owner)return;
  following=null;clearHighlight();main.removeCallbacks(resume);main.removeCallbacks(remove);
  if(bubble!=null)main.postDelayed(remove,reading?30000:14000);
 }
 int width,height;
 Speech(Pet p){pet=p;}
 int dp(int x){return pet.dp(x);}
 final class Balloon extends ScrollView{
  final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path path=new Path();
  boolean above;int tip;
  Balloon(){
   super(pet);setWillNotDraw(false);setClipToPadding(true);
   setOverScrollMode(OVER_SCROLL_NEVER);setVerticalScrollBarEnabled(true);
   setBackgroundColor(Color.TRANSPARENT);
  }
  protected void onDraw(Canvas c){
   float r=dp(16),g=dp(9),w=getWidth(),h=getHeight(),top=above?1:g,base=above?h-g:h-1;
   c.save();c.translate(0,getScrollY());
   path.reset();path.addRoundRect(1,top,w-1,base,r,r,Path.Direction.CW);
   float y=above?base:top;
   path.moveTo(tip-g,y);path.lineTo(tip,above?h:0);path.lineTo(tip+g,y);path.close();
   ink.setColor(0xfff6fbff);ink.setStyle(Paint.Style.FILL);c.drawPath(path,ink);
   ink.setColor(0x805282b6);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp(1));
   c.drawRoundRect(1,top,w-1,base,r,r,ink);
   ink.setStyle(Paint.Style.FILL);ink.setColor(0xfff6fbff);
   c.drawRect(tip-g+1,y-1,tip+g-1,y+1,ink);
   c.restore();super.onDraw(c);
  }
  public boolean dispatchTouchEvent(MotionEvent e){
   int a=e.getActionMasked();
   if(a==MotionEvent.ACTION_DOWN){main.removeCallbacks(remove);main.removeCallbacks(resume);reading=true;}
   boolean ok=super.dispatchTouchEvent(e);
   if((a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)&&bubble==this&&!streaming)
    if(following!=null)main.postDelayed(resume,2600);else main.postDelayed(remove,30000);
   return ok;
  }
 }
 void display(String message,boolean live){
  if(pet.dock.parked()||muted&&live)return;
  muted=false;
  if(message.isEmpty()||!pet.view.isAttachedToWindow())return;
  main.removeCallbacks(remove);
  following=null;main.removeCallbacks(resume);
  boolean fresh=bubble==null;
  if(fresh){
   bubble=new Balloon();
   label=new TextView(pet);label.setTextSize(16);label.setTextColor(0xff203558);
   label.setLineSpacing(dp(3),1);label.setPadding(dp(14),0,dp(14),0);
   label.setOnClickListener(v->{boolean wasLive=streaming;dismiss();muted=wasLive;});
   bubble.addView(label,new ScrollView.LayoutParams(-1,-2));
   params=new WindowManager.LayoutParams(-2,-2,2038,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
     WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
   params.gravity=Gravity.TOP|Gravity.LEFT;
   reading=false;
  }
  streaming=live;
  label.setText(message);
  int maxW=Math.min(pet.w-dp(16),dp(294));
  label.measure(View.MeasureSpec.makeMeasureSpec(maxW,View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  width=Math.min(maxW,Math.max(dp(88),label.getMeasuredWidth()));
  height=Math.min(Math.min(dp(244),Math.max(dp(82),pet.h/3)),label.getMeasuredHeight()+dp(31));
  params.width=width;params.height=height;
  position();
  if(fresh){
   try{pet.wm.addView(bubble,params);}catch(RuntimeException e){dismiss();return;}
   bubble.setAlpha(0);bubble.animate().alpha(1).setDuration(130).start();
  }
  if(!reading){
   final Balloon current=bubble;
   current.post(()->{if(bubble==current)current.scrollTo(0,live?label.getHeight():0);});
  }
  if(!live)main.postDelayed(remove,reading?30000:Math.min(60000,Math.max(8000,message.length()*280L)));
 }
 void position(){
  if(bubble==null)return;
  Anchor a=new Anchor(pet.w,pet.h,pet.p.x,pet.p.y,pet.p.width,width,height,dp(8));
  params.x=a.x;params.y=a.y;
  bubble.tip=a.tip;bubble.above=a.above;
  bubble.setPadding(0,dp(a.above?11:20),0,dp(a.above?20:11));
  bubble.invalidate();
  if(bubble.isAttachedToWindow())pet.wm.updateViewLayout(bubble,params);
 }
 void dismiss(){
  following=null;main.removeCallbacks(resume);
  main.removeCallbacks(remove);
  if(bubble!=null&&bubble.isAttachedToWindow())pet.wm.removeViewImmediate(bubble);
  bubble=null;label=null;streaming=false;reading=false;muted=false;
 }
}
