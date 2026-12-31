package studio.rice.whale;

// A damped pendulum driven by the moving grab point. Units are seconds and dp.
final class Swing {
 float angle,speed,stretch,lastX,lastY;
 long last;
 void grab(float x,float y,long time){lastX=x;lastY=y;last=time;angle=speed=stretch=0;}
 void move(float x,float y,long time){
  float dt=Math.max(.012f,(time-last)*.001f);
  float dx=x-lastX,dy=y-lastY;
  speed=limit(speed+dx*.87f+dx/dt*.002f,480);
  stretch=limit(stretch-dy*.0016f,.12f);
  lastX=x;lastY=y;last=time;
 }
 void step(float sec){
  for(float left=Math.min(.1f,sec);left>0;left-=.008f){
   float dt=Math.min(.008f,left);
   speed+=(-109*angle-8*speed)*dt;
   angle=limit(angle+speed*dt,27);
   stretch*=1-9*dt;
  }
 }
 static float limit(float x,float m){return Math.max(-m,Math.min(m,x));}
}
