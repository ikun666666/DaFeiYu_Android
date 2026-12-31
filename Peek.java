package studio.rice.whale;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

// The smile is the pet's own bundled artwork. The window is only as wide as
// the visible head, leaving the rest of the foreground app touchable.
final class Peek extends View {
 final Bitmap smile;
 final Rect source;
 final RectF box=new RectF();
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 final boolean right;
 final long born=SystemClock.uptimeMillis();
 Peek(Pet pet,boolean right){
  super(pet);
  this.right=right;
  BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=4;
  smile=BitmapFactory.decodeResource(getResources(),R.drawable.rice,options);
  source=smile==null?null:new Rect(0,0,smile.getWidth(),Math.round(smile.getHeight()*.501f));
  setContentDescription("大肥鱼探头，点一下或拖回屏幕");
 }
 protected void onDraw(Canvas c){
  if(smile==null)return;
  float w=getWidth(),h=getHeight(),t=(SystemClock.uptimeMillis()-born)*.001f;
  float bob=(float)Math.sin(t*2.2)*.023f*h;
  float center=w*(right?.74f:.26f),unit=h*.81f;
  c.save();c.translate(center,h*.5f+bob);
  c.rotate((right?-1:1)*(13+2.5f*(float)Math.sin(t*1.7)));
  float half=unit*.5f*source.width()/source.height();
  box.set(-half,-unit/2,half,unit/2);c.drawBitmap(smile,source,box,paint);
  c.restore();
  if(isShown())postInvalidateDelayed(110);
 }
}
