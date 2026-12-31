package studio.rice.whale;

// Coordinates normalized to the eye line and the lowest point of each pose.
final class Transition {
 static final float[] eye={.395f,.42f,.407f,.403f,.409f,.408f,.494f,.417f,.415f,.421f,.524f};
 static final float[] foot={.954f,.989f,.989f,.988f,.988f,.988f,.984f,.989f,.989f,.989f,.987f};
 static final class Pose {
  float bottom,top,eyes,angle,width,pivot;
  void set(int i,float height,float y,float a,float sx,float sy,float p){
   float h=height*sy;
   bottom=y-height*p*(1-sy)-h*(1-foot[i+1]);
   top=bottom-h*foot[i+1];
   eyes=top+h*eye[i+1];
   angle=a;width=height*sx;pivot=height*p;
  }
  void mix(Pose from,Pose to,float k){
   bottom=lerp(from.bottom,to.bottom,k);top=lerp(from.top,to.top,k);
   eyes=lerp(from.eyes,to.eyes,k);angle=lerp(from.angle,to.angle,k);
   width=lerp(from.width,to.width,k);pivot=lerp(from.pivot,to.pivot,k);
  }
 }
 static float lerp(float a,float b,float k){return a+(b-a)*k;}
 static float ease(float t){
  t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);
 }
 final Pose current=new Pose(),origin=new Pose(),target=new Pose();
 int old=-2,id=-2;
 long changed;
 float blend=1,duration;
 void update(long time,int next,float height,float y,float angle,float sx,float sy,float pivot){
  target.set(next,height,y,angle,sx,sy,pivot);
  if(id==-2){id=old=next;current.mix(target,target,1);return;}
  if(next!=id){
   old=blend<.5f?old:id;id=next;changed=time;
   origin.mix(current,current,1);
   duration=(id==0||old==0)?75:(id==5||old==5)?360:
    (id==9?105:old==9?205:(id>=6&&old>=6)?88:(id>=6||old>=6)?135:
    (id==3&&old==4||id==4&&old==3)?130:185);
  }
  float u=duration==0?1:(time-changed)/duration;
  current.mix(origin,target,ease(u));
  blend=ease((u-.17f)/.66f);
 }
}
