package studio.rice.whale;

// Work in the same coordinate space as the pet window.
final class Anchor {
 final int x,y,tip;
 final boolean above;
 Anchor(int screenW,int screenH,int px,int py,int size,int w,int h,int gap){
  int cx=px+size/2;
  x=Math.max(0,Math.min(screenW-w,cx-w/2));
  above=py>=h+gap || py>screenH-py-size;
  int target=above?py-h+gap:py+size-gap;
  y=Math.max(0,Math.min(screenH-h,target));
  tip=Math.min(w-gap*3,Math.max(gap*3,cx-x));
 }
}
