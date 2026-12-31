package studio.rice.whale;

import android.graphics.*;
import android.os.SystemClock;
import static studio.rice.whale.Life.Care;
import static studio.rice.whale.Life.Sign;

// All artwork uses the same coordinates on the Cubism and Canvas renderers.
final class LifeArt {
 private static final int NAVY=0xff333d79, MILK=0xfffffdfa, BLUE=0xff69cfff, ROSE=0xffff769d, GOLD=0xffffc459;
 private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path shape=new Path();
 Sign sign=Sign.WELL;
 Care action;
 boolean close,refused;
 long began;
 LifeArt(){pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);}
 private Paint paint(int color,float stroke){
  pen.setStyle(stroke==0?Paint.Style.FILL:Paint.Style.STROKE);pen.setColor(color);pen.setStrokeWidth(stroke);return pen;
 }
 private void dot(Canvas c,float x,float y,float r,int color){
  c.drawCircle(x,y,r,paint(color,0));c.drawCircle(x,y,r,paint(NAVY,1.65f));
 }
 private void box(Canvas c,float x,float y,float w,float h,float radius,int fill){
  c.drawRoundRect(x,y,x+w,y+h,radius,radius,paint(fill,0));c.drawRoundRect(x,y,x+w,y+h,radius,radius,paint(NAVY,1.65f));
 }
 private void star(Canvas c,float x,float y,float r,int fill){
  shape.reset();shape.moveTo(x,y-r);shape.quadTo(x,y,x+r*.8f,y);shape.quadTo(x,y,x,y+r);
  shape.quadTo(x,y,x-r*.8f,y);shape.quadTo(x,y,x,y-r);c.drawPath(shape,paint(fill,0));c.drawPath(shape,paint(MILK,.9f));
 }
 private void bubble(Canvas c,float x,float y,float r){
  c.drawCircle(x,y,r,paint(0x9cc5edff,0));c.drawCircle(x,y,r,paint(0xff7eafe6,1.35f));
  c.drawCircle(x-r*.27f,y-r*.36f,r*.22f,paint(Color.WHITE,0));
 }
 // Hand-drawn objects, 40 units square. No dependency on OEM emoji fonts.
 void icon(Canvas c,Care kind,float x,float y,float radius){
  c.save();c.translate(x,y);c.scale(radius/20,radius/20);
  switch(kind){
   case EAT:
    box(c,-6,10,12,5,2,0xff9fbffa);
    shape.reset();shape.moveTo(-14,0);shape.quadTo(-17,-8,-10,-9);shape.quadTo(-9,-15,-3,-13);
    shape.quadTo(2,-18,6,-12);shape.quadTo(12,-13,13,-7);shape.quadTo(17,-5,14,1);shape.close();
    c.drawPath(shape,paint(MILK,0));c.drawPath(shape,paint(NAVY,1.7f));
    c.drawLine(-7,-7,-5,-8,paint(0xffdfbb97,1.6f));c.drawLine(4,-8,6,-6,pen);
    shape.reset();shape.moveTo(-16,-1);shape.lineTo(16,-1);shape.cubicTo(13,17,-13,17,-16,-1);
    c.drawPath(shape,paint(0xff70abfc,0));c.drawPath(shape,paint(NAVY,1.8f));
    c.drawLine(-13,2,13,2,paint(MILK,1.7f));star(c,0,7,4,MILK);break;
   case DRINK:
    c.drawCircle(10,3,7,paint(NAVY,5.6f));c.drawCircle(10,3,7,paint(MILK,2.5f));
    box(c,-14,-8,24,22,6,0xffe1f6ff);
    c.drawRoundRect(-12,-2,8,12,4,4,paint(BLUE,0));
    c.drawLine(-8,1,-8,7,paint(MILK,2));c.drawLine(1,0,4,-13,paint(NAVY,3.6f));
    c.drawLine(4,-13,10,-16,pen);c.drawLine(1,0,4,-13,paint(ROSE,1.5f));c.drawLine(4,-13,10,-16,pen);break;
   case BATH:
    c.rotate(-14);box(c,-16,-4,31,18,7,0xffef98b9);
    c.drawRoundRect(-14.5f,-3,13.5f,9,7,7,paint(0xffffcddd,0));
    c.drawLine(-9,0,-4,0,paint(MILK,2));bubble(c,-7,-10,4);bubble(c,5,-7,7);bubble(c,14,-15,2.8f);break;
   case PLAY:
    dot(c,0,0,15,0xffffeed5);c.rotate(24);
    c.drawArc(-15,-15,15,15,180,120,true,paint(ROSE,0));
    c.drawArc(-15,-15,15,15,0,76,true,paint(0xff6ccbe7,0));
    c.drawCircle(0,0,15,paint(NAVY,1.65f));dot(c,0,0,4,GOLD);
    c.drawArc(-11,-11,11,11,190,35,false,paint(MILK,2.5f));break;
   case TREAT:
    box(c,-7,-15,14,10,3,0xff8ab7ff);box(c,-16,-9,32,23,5,MILK);
    c.drawLine(-5,2,5,2,paint(0xfffa627f,5));c.drawLine(0,-3,0,7,pen);break;
   case SLEEP:case WAKE:
    shape.reset();shape.moveTo(1,-15);shape.cubicTo(-23,-12,-14,25,9,12);shape.quadTo(15,9,15,3);
    shape.cubicTo(3,9,-7,-4,1,-15);c.drawPath(shape,paint(GOLD,0));c.drawPath(shape,paint(NAVY,1.7f));
    star(c,10,-9,7,0xff817dff);break;
   case REVIVE:
    dot(c,0,1,14,GOLD);c.drawCircle(0,1,10,paint(0xfff39752,0));
    star(c,0,0,10,MILK);star(c,12,-12,6,GOLD);break;
   default:
    shape.reset();shape.moveTo(0,14);shape.cubicTo(-30,-5,-9,-19,0,-9);shape.cubicTo(9,-19,30,-5,0,14);
    c.drawPath(shape,paint(ROSE,0));c.drawPath(shape,paint(MILK,2));break;
  }
  c.restore();
 }
 void start(Care c,boolean declined,boolean bonded){
  action=c;refused=declined;close=bonded;began=SystemClock.uptimeMillis();
 }
 private static float sin(double n){return (float)Math.sin(n);}
 void draw(Canvas c,int size){
  float t=(SystemClock.uptimeMillis()-began)/1000f;
  float clock=(SystemClock.uptimeMillis()%18000)/1000f;
  c.save();c.scale(size/200f,size/200f);
  if(sign==Sign.GONE){
   float y=33+sin(clock*2.1)*4;
   c.drawOval(72,y,128,y+13,paint(MILK,8));c.drawOval(72,y,128,y+13,paint(GOLD,4));
   star(c,130,y,7,GOLD);
  }
  if(action!=null&&t<2.65f){
   float k=Math.min(1,Math.min(t*4,(2.65f-t)*3));
   if(refused){
    for(int j=0;j<3;j++)c.drawCircle(151+j*10,38+3*sin(7*t-j),3*k,paint(MILK,0));
   }else switch(action){
    case BATH:
     for(int j=0;j<16;j++){
      float u=(t*.59f+j*.307f)%1;
      bubble(c,23+(j*47)%155+8*sin(u*7+j),188-u*172,(5+j%5*2)*k*sin(u*Math.PI));
     }break;
    case DRINK:
     c.save();c.rotate(14+6*sin(7*t),112,115);icon(c,action,112,115+24*(1-k),24*k);c.restore();
     for(int j=0;j<3;j++)bubble(c,140+j*10,104-46*((t+j*.2f)%1),k*4);break;
    case PLAY:
     float u=(t*1.28f)%1;
     float x=100-70*sin(t*4),y=164-87*4*u*(1-u);
     c.save();c.rotate(300*t,x,y);icon(c,action,x,y,26*k);c.restore();break;
    case TREAT:
     for(int j=0;j<3;j++)icon(c,action,29+j*64,133-88*((t*.66f+j*.3f)%1),k*(j==1?0:14));
     break;
    case REVIVE:case PAT:case EAT:
     if(action==Care.REVIVE||close)for(int j=0;j<10;j++){
      float a=j*.6283f+t*1.4f;star(c,100+85*sin(a),103+86*sin(a+1.57f),k*(8+4*sin(t*6+j)),GOLD);
     }break;
    default:break;
   }
  }else if(sign==Sign.SICK||sign==Sign.CRITICAL){
   c.save();c.rotate(-8,165,68);
   box(c,160,39,10,39,5,MILK);c.drawLine(165,67,165,sign==Sign.CRITICAL?44:54,paint(ROSE,4));
   dot(c,165,74,8,ROSE);c.restore();
   for(int i=0;i<3;i++)bubble(c,39-i*6,70-42*((clock*.7f+i*.3f)%1),4-i);
  }else if(sign!=Sign.GONE&&sign!=Sign.WELL&&sign!=Sign.SLEEPING){
   Care need=sign==Sign.HUNGRY?Care.EAT:sign==Sign.THIRSTY?Care.DRINK:sign==Sign.DIRTY?Care.BATH:Care.SLEEP;
   float y=34+3*sin(clock*2.1);
   dot(c,145,y+22,4,MILK);dot(c,165,y,24,MILK);icon(c,need,165,y,20);
  }
  c.restore();
 }
 void pastime(Canvas c,int side,int kind,float t){
  float a=Pastime.envelope(kind,t);
  if(a<=0)return;
  c.save();c.scale(side/200f,side/200f);
  switch(kind){
   case Pastime.BALL:{
    float b=Pastime.bounce(t);
    float x=170+10*(float)Math.sin(3*t),y=173-95*b;
    c.drawOval(x-13,185-b,x+13,189+b,paint(0x44272f6c,0));
    c.save();c.translate(x,y);c.rotate(t*270);c.scale(a,a*(.80f+.2f*Math.min(1,5*b)));
    icon(c,Care.PLAY,0,0,16);c.restore();break;
   }
   case Pastime.BUTTERFLY:{
    float x=100+79*(float)Math.cos(t*2.18),y=48+26*(float)Math.sin(t*4.36);
    c.save();c.translate(x,y);c.rotate(17*(float)Math.sin(t*5));
    c.scale(a,a);
    for(int i=0;i<2;i++){
     c.save();c.scale((i==0?1:-1)*(.61f+.39f*(float)Math.sin(t*18)),1);
     dot(c,9,-5,7,0xffa9b7ff);dot(c,7,4,5,0xffffa9cb);
     c.drawCircle(10,-6,2,paint(MILK,0));c.restore();
    }
    c.drawLine(0,-6,0,6,paint(NAVY,3));c.restore();break;
   }
   case Pastime.BOOK:{
    c.save();c.translate(100,128+(float)Math.sin(t*3)*2);c.scale(a,a);
    for(int i=0;i<2;i++){
     c.save();c.scale(i==0?1:-1,1);c.skew(0,-.18f);
     box(c,0,-13,28,30,3,0xff5374bc);box(c,0,-17,26,29,2,MILK);
     for(int j=0;j<4;j++)c.drawLine(5,j*5-11,20,j*5-11,paint(0xff95afda,1.5f));c.restore();
    }
    float turn=(float)Math.cos(Transition.ease((t-2.1f)/.64f)*Math.PI);
    c.scale(turn,1);c.skew(0,-.18f);box(c,0,-17,24,29,2,0xfffff6db);star(c,12,-3,7,GOLD);c.restore();break;
   }
   case Pastime.LOOK:
    star(c,Pastime.tilt(kind,t)>0?174:26,63,10*a*Math.abs(Pastime.tilt(kind,t)),GOLD);break;
   case Pastime.STRETCH:
    for(int sign=-1;sign<=1;sign+=2)for(int i=0;i<3;i++){
     float y=61-i*14,x=100+sign*(66-i*7);
     c.drawLine(x,y,x+(8+i)*a*sign,y-(4+i*3)*a,paint(MILK,5*a));
     c.drawLine(x,y,x+(8+i)*a*sign,y-(4+i*3)*a,paint(GOLD,2.6f*a));
    }break;
   case Pastime.DANCE:
    for(int j=0;j<6;j++){
     float k=(t*.85f+j*.19f)%1;
     star(c,(j%2==0?22:178)+9*(float)Math.sin(6*k),170-139*k,a*(float)Math.sin(k*Math.PI)*12,j%2==0?ROSE:BLUE);
    }break;
  }
  c.restore();
 }
}
