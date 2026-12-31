package studio.rice.whale;
public class TransitionTest {
 public static void main(String[] args){
  for(int a=-1;a<=9;a++)for(int b=-1;b<=9;b++){
   Transition s=new Transition();
   s.update(0,a,180,195,3,1,1,0);
   float start=s.current.bottom;
   s.update(1,b,151,167,-15,1,1,.77f);
   if(a!=b)assert Math.abs(s.current.bottom-start)<.001;
   for(int i=1;i<=450;i++){
    s.update(i,b,151,167,-15,1,1,.77f);
    assert s.current.top<s.current.eyes && s.current.eyes<s.current.bottom;
    assert s.blend>=0&&s.blend<=1;
   }
   assert s.blend==1 && Math.abs(s.current.bottom-s.target.bottom)<.001;
  }
  Transition s=new Transition();
  long time=0;
  for(int frame:new int[]{-1,1,3,6,7,6,9,2,5,4}){
   float start=s.current.eyes;
   s.update(time,frame,frame>=6?151:180,frame>=6?167:195,4,1,1,0);
   if(time>0)assert Math.abs(start-s.current.eyes)<.001;
   time+=32;
   s.update(time,frame,180,195,4,1,1,0);
   time+=16;
  }
  System.out.println("121 pose pairs and interrupted actions OK");
 }
}
