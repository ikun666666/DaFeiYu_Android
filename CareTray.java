package studio.rice.whale;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static studio.rice.whale.Life.Care;

// A temporary row attached to the pet. Only the objects receive touches.
final class CareTray extends LinearLayout {
 final Pet pet;
 final Home home;
 final LifeArt art=new LifeArt();
 final Runnable dismiss=this::close;
 View ghost;
 WindowManager.LayoutParams floating;
 CareTray(Home h){
  super(h.pet);home=h;pet=h.pet;
  setOrientation(HORIZONTAL);setGravity(Gravity.CENTER);
  setPadding(dp(7),dp(4),dp(7),dp(4));
  GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xfffdfdff,0xffe5edff});
  bg.setCornerRadius(dp(25));bg.setStroke(dp(1),0xffa1b4e8);
  setBackground(bg);
  Care[] list=h.body.gone()?new Care[]{Care.REVIVE}:
   new Care[]{Care.EAT,Care.DRINK,Care.BATH,Care.PLAY,Care.TREAT,h.body.asleep?Care.WAKE:Care.SLEEP};
  for(Care item:list)addView(new Item(item),new LayoutParams(0,-1,1));
 }
 int dp(int n){return pet.dp(n);}
 WindowManager.LayoutParams params(int w,int h,int flags){
  WindowManager.LayoutParams p=new WindowManager.LayoutParams(w,h,2038,flags|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
  p.gravity=Gravity.LEFT|Gravity.TOP;return p;
 }
 void show(){
  int w=Math.min(pet.w-dp(8),dp(getChildCount()*49+14)),h=dp(72);
  Anchor a=new Anchor(pet.w,pet.h,pet.p.x,pet.p.y,pet.p.width,w,h,dp(4));
  WindowManager.LayoutParams p=params(w,h,WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
  p.x=a.x;p.y=a.y;
  setPivotX(a.tip);setPivotY(a.above?h:0);setScaleX(.82f);setScaleY(.75f);setAlpha(0);
  try{
   pet.wm.addView(this,p);
   animate().alpha(1).scaleX(1).scaleY(1).setDuration(175).start();
   postDelayed(dismiss,10500);
  }catch(RuntimeException e){close();}
 }
 public boolean dispatchTouchEvent(MotionEvent e){
  if(e.getActionMasked()==MotionEvent.ACTION_OUTSIDE){post(dismiss);return false;}
  return super.dispatchTouchEvent(e);
 }
 void close(){
  removeCallbacks(dismiss);animate().cancel();
  if(ghost!=null&&ghost.isAttachedToWindow())pet.wm.removeViewImmediate(ghost);
  ghost=null;
  if(isAttachedToWindow())pet.wm.removeViewImmediate(this);
  if(home.tray==this)home.tray=null;
 }
 final class Item extends View {
  final Care item;
  final Paint label=new Paint(Paint.ANTI_ALIAS_FLAG);
  float x,y;
  final int[] window=new int[2];
  Item(Care kind){
   super(pet);item=kind;setContentDescription(kind.label);setFocusable(true);setClickable(true);
   label.setColor(0xff354572);label.setTextAlign(Paint.Align.CENTER);
   label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
   setOnClickListener(v->{close();home.interact(item,true);});
  }
  protected void onDraw(Canvas c){
   float mid=getWidth()*.5f;
   art.icon(c,item,mid,dp(21),Math.min(mid-2,dp(isPressed()?17:20)));
   label.setTextSize(dp(12));c.drawText(item.label,mid,dp(56),label);
  }
  boolean over(float a,float b){
   pet.view.getLocationOnScreen(window);
   return Math.abs(a-window[0]-pet.p.width/2f)<=pet.p.width*.51f&&Math.abs(b-window[1]-pet.p.height/2f)<=pet.p.height*.51f;
  }
  public boolean onTouchEvent(MotionEvent e){
   float a=e.getRawX(),b=e.getRawY();
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     CareTray.this.removeCallbacks(dismiss);x=a;y=b;setPressed(true);invalidate();break;
    case MotionEvent.ACTION_MOVE:
     if(ghost==null&&Math.hypot(a-x,b-y)>dp(9)){
      ghost=new View(pet){protected void onDraw(Canvas c){art.icon(c,item,getWidth()/2f,getHeight()/2f,dp(24));}};
      floating=params(dp(52),dp(52),WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
      try{pet.wm.addView(ghost,floating);}catch(RuntimeException ex){close();return true;}
      setAlpha(.38f);
     }
     if(ghost!=null){
      floating.x=(int)a-dp(26);floating.y=(int)b-dp(38);
      pet.view.getLocationOnScreen(window);floating.y-=window[1]-pet.p.y;
      if(ghost.isAttachedToWindow())pet.wm.updateViewLayout(ghost,floating);
     }break;
    case MotionEvent.ACTION_UP:
     if(ghost==null&&Math.hypot(a-x,b-y)<=dp(12)||over(a,b)){
      performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);performClick();
     }else close();
     break;
    case MotionEvent.ACTION_CANCEL:close();break;
   }
   return true;
  }
 }
}
