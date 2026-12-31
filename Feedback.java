package studio.rice.whale;
import android.view.View;
import android.graphics.*;
import android.content.Context;
import android.os.SystemClock;

final class Feedback extends View {
 static final int IDLE=0,PAT=1,FOOD=2,SLEEP=3,WAVE=4,HELD=5,LAND=6;
 private final Paint paint=new Paint(3);
 private final Path heart=new Path();
 private final Swing swing=new Swing();
 private final Bitmap daily,lift,rest;
 private final Rect[] clips={
  new Rect(80,3,439,494),new Rect(593,5,953,494),new Rect(1096,0,1456,494),
  new Rect(83,510,445,1009),new Rect(585,510,945,1009),new Rect(1075,542,1481,997),
  new Rect(83,5,516,628),new Rect(615,2,1162,625),new Rect(44,659,574,1275),new Rect(651,736,1134,1278)
 };
 private final RectF dst=new RectF();
 private int pastime;
 void play(int i){pastime=i;show(7);}
 private int mode=WAVE;
 private long start=SystemClock.uptimeMillis(),last=start;
 private float releaseAngle;
 Feedback(Context c){
  super(c);
  rest=BitmapFactory.decodeResource(getResources(),R.drawable.rice);
  daily=BitmapFactory.decodeResource(getResources(),R.drawable.daily);
  lift=BitmapFactory.decodeResource(getResources(),R.drawable.lift);
  heart.moveTo(0,8);heart.cubicTo(-21,-6,-6,-14,0,-6);heart.cubicTo(6,-14,21,-6,0,8);
  paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.DEFAULT_BOLD);
 }
 void show(int m){mode=m;start=SystemClock.uptimeMillis();invalidate();}
 void tap(boolean top){show(mode==SLEEP?WAVE:top?PAT:FOOD);}
 void grab(float x,float y,long time){swing.grab(x,y,time);show(HELD);}
 void pull(float x,float y,long time){swing.move(x,y,time);invalidate();}
 void release(){releaseAngle=swing.angle;show(LAND);}
 private static float sin(double a){return (float)Math.sin(a);}
 private final Transition motion=new Transition();
 private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final PorterDuffXfermode add=new PorterDuffXfermode(PorterDuff.Mode.ADD);
 private final Rect part=new Rect();
 private void drawFrame(Canvas c,int i,int alpha){
  if(alpha==0)return;
  Bitmap b=i<0?rest:i<6?daily:lift;
  Rect r=i<0?null:clips[i];
  int x=r==null?0:r.left,y=r==null?0:r.top;
  int w=r==null?b.getWidth():r.width(),h=r==null?b.getHeight():r.height();
  Transition.Pose p=motion.current;
  float half=p.width*.5f*w/h;
  int seam=Math.round(h*Transition.eye[i+1]);
  int foot=Math.round(h*Transition.foot[i+1]);
  float end=p.bottom+(h-foot)*(p.bottom-p.eyes)/(foot-seam);
  ink.setAlpha(alpha);
  // Snap both halves to the same eye line while the pose changes.
  part.set(x,y,x+w,y+seam);dst.set(-half,p.top,half,p.eyes);
  c.drawBitmap(b,part,dst,ink);
  part.set(x,y+seam,x+w,y+h);dst.set(-half,p.eyes,half,end);
  c.drawBitmap(b,part,dst,ink);
 }
 private void pose(Canvas c,int i,float height,float y,float angle,float sx,float sy,float pivot){
  motion.update(last,i,height,y,angle,sx,sy,pivot);
  Transition.Pose p=motion.current;
  c.save();c.translate(100,0);c.rotate(p.angle,0,p.bottom-p.pivot);
  int a=Math.round(255*motion.blend);
  if(a==255||motion.old==i)drawFrame(c,i,255);
  else if(a==0)drawFrame(c,motion.old,255);
  else {
   // Premultiplied weighted sum keeps opaque regions solid through the dissolve.
   c.saveLayer(-110,-30,110,220,null);
   drawFrame(c,motion.old,255-a);ink.setXfermode(add);
   drawFrame(c,i,a);ink.setXfermode(null);c.restore();
  }
  c.restore();
 }
 private void love(Canvas c,float t){
  for(int j=0;j<6;j++){
   float u=(t-j*.16f)/1.05f;
   if(u<=0||u>=1)continue;
   c.save();c.translate(j%2==0?32-j*3:166+j*3,110-93*u);
   float r=.35f+.6f*sin(u*Math.PI);c.scale(r,r);c.rotate(j%2==0?-14:14);
   paint.setColor(j%2==0?0xffff4986:0xffff92ac);paint.setAlpha((int)(255*Math.min(1,(1-u)*4)));c.drawPath(heart,paint);c.restore();
  }
 }
 protected void onDraw(Canvas c){
  long now=SystemClock.uptimeMillis();
  float t=(now-start)*.001f,dt=(now-last)*.001f;last=now;
  if((mode==PAT&&t>1.96)||(mode==WAVE&&t>1.48)||(mode==FOOD&&t>3.7)||(mode==LAND&&t>1.38)){show(IDLE);t=0;}

  c.save();c.scale(getWidth()/200f,getHeight()/200f);
  float breath=sin(t*2.25);
  switch(mode){
   case 7:{
    float a=Pastime.envelope(pastime,t),tilt=Pastime.tilt(pastime,t)*a;
    int f=Pastime.pose(pastime,t)-1;
    float hop=pastime==Pastime.DANCE?12*Math.abs(sin(t*9.42)):pastime==Pastime.STRETCH?6*Math.max(0,sin((t-.45)*1.6)):0;
    pose(c,f,f<0?189:180,(f<0?202:195)-hop*a,tilt*5.8f,1,1+.012f*breath,0);
    break;
   }
   case HELD:
    swing.step(dt);
    int kick=t<.23?0:(int)((t-.23)*5)%4;
    int frame=kick==0||kick==2?6:kick==1?7:8;
    pose(c,frame,151,167+2*sin(13*t),swing.angle+3*sin(t*12),1,1+swing.stretch,.77f);
    break;
   case LAND:
    if(t<.16f)pose(c,6,151,167+28*t*t/.0256f,releaseAngle*(1-t/.16f),1,1,.77f);
    else if(t<1.1f){
     float q=t-.16f, bounce=(float)Math.exp(-q*6)*sin(q*21);
     pose(c,9,141,195-8*Math.max(0,-bounce),sin(14*q)*4,1+.11f*bounce,1-.24f*bounce,0);
    }else pose(c,2,180,195-10*sin((t-1.1)*11.2),0,1,1,0);
    break;
   case SLEEP:
    pose(c,5,148,194,1.8f*breath,1,1+.02f*breath,0);
    for(int j=0;j<3;j++){
     float u=(t*.51f+j/3f)%1;
     paint.setTextSize(10+10*u);
     paint.setColor(0xffffffff);paint.setAlpha((int)(250*sin(u*3.14159)));
     paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);
     float x=150+28*u,y=67-54*u;
     c.drawText("Z",x,y,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(0xff4159af);
     paint.setAlpha((int)(250*sin(u*3.14159)));c.drawText("Z",x,y,paint);
    }break;
   case FOOD:
    float bite=t%.94f;
    if(t<2.82f)pose(c,bite<.39?3:4,180,195,-1.6f*sin(bite*6.685),1,1-.035f*Math.abs(sin(bite*12)),0);
    else {pose(c,1,180,195,2*breath,1,1,0);love(c,t-2.82f);}
    break;
   case PAT:
    pose(c,1,178,195,5*sin(t*6),1,1-.032f*Math.abs(sin(t*6)),0);love(c,t);break;
   case WAVE:
    pose(c,2,180,195-9*Math.max(0,sin(8*t)),4*sin(t*10),1,1,0);break;
   default:
    float phase=t%4.8f;
    int id=(phase>2.2&&phase<2.36)?0:-1;
    pose(c,id,id==0?181:189,id==0?195:202,1.3f*sin(t*1.67),1,1+.014f*breath,0);
  }
  c.restore();
  if(isShown()){
   if(now-motion.changed<motion.duration || (mode!=IDLE && mode!=SLEEP))postInvalidateOnAnimation();
   else postInvalidateDelayed(mode==SLEEP?80:40);
  }
 }
}
