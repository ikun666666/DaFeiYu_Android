package studio.rice.whale;
import java.util.Random;

// Time is local to a performance. Resting never changes hunger, trust or sleep.
final class Pastime {
 static final int LOOK=1,STRETCH=2,BALL=3,BUTTERFLY=4,BOOK=5,DANCE=6;
 static final float[] LENGTH={0,3.65f,3.2f,4.0f,4.45f,5.6f,3.55f};
 private final Random random;
 private int previous,bag;
 int move;
 long began;
 Pastime(){this(new Random());}
 Pastime(Random r){random=r;}
 int next(boolean tired){
  int options=tired?((1<<LOOK)|(1<<BOOK)|(1<<STRETCH)):126;
  int left=bag&options&~(1<<previous);
  if(left==0){bag=options;left=bag&~(1<<previous);}
  int skip=random.nextInt(Integer.bitCount(left));
  while(skip-->0)left&=left-1;
  previous=Integer.numberOfTrailingZeros(left);
  bag&=~(1<<previous);return previous;
 }
 int rest(){return 5500+random.nextInt(7501);}
 static float envelope(int i,float t){
  return Transition.ease(t/.45f)*Transition.ease((LENGTH[i]-t)/.5f);
 }
 static float bounce(float t){
  float k=(t*.96f)%1;
  return 4*k*(1-k);
 }
 static int pose(int i,float t){
  switch(i){
   case STRETCH:return t<.55f?1:t<2.3f?3:2;
   case BALL:return t<.35f?0:t<3.2f?3:2;
   case BUTTERFLY:return t<2.55f?0:t<3.55f?3:1;
   case BOOK:return t>2.25f&&t<2.5f?1:0;
   case DANCE:return t<.38f?1:t<2.86f?((int)(t*3)%2==0?3:2):0;
   default:return t>1.48f&&t<1.67f?1:0;
  }
 }
 static float tilt(int i,float t){
  switch(i){
   case STRETCH:return (float)Math.sin(2*t)*.62f;
   case BALL:return (1-bounce(t))*.72f;
   case BUTTERFLY:return (float)Math.cos(t*2.18)*.92f;
   case BOOK:return -.44f+(float)Math.sin(t*3)*.15f;
   case DANCE:return (float)Math.sin(t*9.42)*.87f;
   default:return (float)Math.tanh(3*Math.sin(t*1.86));
  }
 }
}
