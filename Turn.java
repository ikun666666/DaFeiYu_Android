package studio.rice.whale;
final class Turn {
 int quiet,active,elapsed;
 double noise=90;
 // 40 ms blocks. Require several active blocks before accepting a turn.
 boolean add(short[] block){
  double sum=0;for(short v:block)sum+=(double)v*v;
  double rms=Math.sqrt(sum/block.length);
  elapsed++;
  if(rms>Math.max(230,noise*2.6)){
   active++;quiet=0;
  }else{
   quiet++;noise=.96*noise+.04*rms;
   if(quiet>6&&active<5)active=0;
  }
  return active>=5&&quiet>=24||active<5&&elapsed>=300||elapsed>=1125;
 }
 static double similarity(float[] a,float[] b){
  if(a.length!=b.length)return -1;
  double aa=0,ab=0,bb=0;
  for(int i=0;i<a.length;i++){aa+=a[i]*a[i];bb+=b[i]*b[i];ab+=a[i]*b[i];}
  return ab/Math.sqrt(aa*bb+1e-20);
 }
}
