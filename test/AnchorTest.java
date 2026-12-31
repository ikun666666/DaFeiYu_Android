package studio.rice.whale;
public class AnchorTest {
 public static void main(String[] args){
  int cases=0;
  for(int w:new int[]{320,360,412,780})for(int h:new int[]{320,640,920})
   for(int s:new int[]{88,142,268,320})for(int y=0;y<=h-s;y+=8)for(int x=0;x<=w-s;x+=8)
    for(int height:new int[]{52,Math.min(244,h/3)}){
     int width=Math.min(w-16,294);
     Anchor a=new Anchor(w,h,x,y,s,width,height,8);
     assert a.x>=0&&a.x+width<=w&&a.y>=0&&a.y+height<=h;
     assert a.tip>=24&&a.tip<=width-24;
     if(y>height+8)assert a.above;
     if(y==0&&h-s>=height)assert !a.above;
     cases++;
    }
  System.out.println("Bubble positions checked: "+cases);
 }
}
