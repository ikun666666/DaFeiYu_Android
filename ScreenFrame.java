package studio.rice.whale;
import android.graphics.*;
import android.os.SystemClock;
import android.view.accessibility.*;
import java.util.*;

// A small pixel signature and geometry snapshot for a single display.
final class ScreenFrame {
 final String pkg;final int window,width,height;final long at;final int[] pixels;
 final Bitmap bitmap;
 final Tree tree;
 static final class Tree{
  final int window;
  final String pkg;
  final List<Box> boxes=new ArrayList<>();
  Tree(AccessibilityNodeInfo root){
   if(root==null)throw new IllegalArgumentException("没有前台窗口。");
   window=root.getWindowId();pkg=String.valueOf(root.getPackageName());
   if(Sight.protectedApp(pkg))throw new IllegalArgumentException("系统或敏感页面不操作。");
   ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);
   int count=0;
   while(!q.isEmpty()){
    if(++count>500)throw new IllegalArgumentException("页面过于复杂，请先缩小操作范围。");
    AccessibilityNodeInfo node=q.remove();
    if(node.isVisibleToUser()){
     String text=node.getText()==null?"":node.getText().toString().trim();
     String desc=node.getContentDescription()==null?"":node.getContentDescription().toString().trim();
     if(node.isPassword()||sensitive(text)||sensitive(desc))throw new IllegalArgumentException("有密码、验证码或支付信息，已停下。");
     if(node.isEnabled()&&(node.isClickable()||node.isEditable()||!text.isEmpty()||!desc.isEmpty()))boxes.add(new Box(node,text,desc));
    }
    for(int i=0;i<node.getChildCount()&&q.size()<501;i++){
     AccessibilityNodeInfo child=node.getChild(i);if(child!=null)q.add(child);
    }
   }
  }
  static boolean sensitive(String s){return s.matches("(?is).*(?:密码|密钥|验证码|信用卡号|支付确认|确认支付|口令|转账金额|密码管理|password|passcode|card number|verification code|sk-[a-z0-9_-]{14,}).*");}
  String layout(){
   StringBuilder key=new StringBuilder();
   for(Box b:boxes)if(b.node.isClickable()||b.node.isEditable())key.append(b.bounds.toShortString()).append(b.node.getViewIdResourceName()).append('|');
   return key.toString();
  }
  String change(Tree other){
   if(!same(other))return "前台窗口变化，可能出现或关闭了弹窗。先核实遮挡，只能关闭无风险提示，不能接受授权。";
   if(!layout().equals(other.layout()))return "可操作控件的数量或位置改变，重新定位目标。";
   return "";
  }
  boolean same(Tree b){return b!=null&&window==b.window&&pkg.equals(b.pkg);}
  String around(int x,int y){
   StringBuilder b=new StringBuilder();
   for(Box z:boxes)if(z.bounds.contains(x,y))b.append(z.key()).append('|');
   return b.toString();
  }
  Box choose(Sight.Action action,int x,int y,boolean manual){
   Box match=null;
   for(Box b:boxes)if(b.bounds.contains(x,y)){
    if(Sight.sensitive(b.text)||Sight.sensitive(b.desc)||b.node.isCheckable())throw new IllegalArgumentException("目标涉及敏感操作或开关，我停下了。");
    if(action.op.equals("type")&&b.node.isEditable())match=b;
    if(action.op.equals("tap")&&(manual&&b.node.isClickable()||!action.label.isEmpty()&&
       (action.label.equals(b.text)||action.label.equals(b.desc))))match=b;
   }
   if(action.op.equals("type")&&match==null)throw new IllegalArgumentException("找不到指定的可编辑区域。");
   if(action.op.equals("tap")&&match==null)throw new IllegalArgumentException("目标文字或控件位置不一致，未点击。");
   return match;
  }
 }
 static final class Box{
  final AccessibilityNodeInfo node;
  final Rect bounds=new Rect();
  final String text,desc;
  Box(AccessibilityNodeInfo n,String t,String d){node=n;text=t;desc=d;n.getBoundsInScreen(bounds);}
  String key(){return bounds.toShortString()+node.getViewIdResourceName()+":"+text+":"+desc;}
 }
 ScreenFrame(Tree t,Bitmap b,int w,int h,long stamp){
  tree=t;pkg=t.pkg;window=t.window;bitmap=b;width=w;height=h;at=stamp;
  Bitmap small=Bitmap.createScaledBitmap(b,Sight.W,Sight.H,true);
  pixels=new int[Sight.W*Sight.H];small.getPixels(pixels,0,Sight.W,0,0,Sight.W,Sight.H);
  if(small!=b)small.recycle();
 }
 boolean differs(ScreenFrame other,Sight.Action a){
  if(!tree.same(other.tree)||width!=other.width||height!=other.height||Sight.changed(pixels,other.pixels,a))return true;
  int x=a.x*width/1000,y=a.y*height/1000;
  return !tree.around(x,y).equals(other.tree.around(x,y));
 }
 byte[] jpeg(){
  Bitmap result=bitmap.copy(Bitmap.Config.ARGB_8888,true);
  Canvas c=new Canvas(result);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  int w=c.getWidth(),h=c.getHeight();
  p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(Math.max(12,w*.021f));
  for(int i=1;i<10;i++){
   float x=w*i/10f,y=h*i/10f;
   p.setColor(0x8866c9ff);c.drawLine(x,0,x,h,p);c.drawLine(0,y,w,y,p);
   String v=""+(100*i);float n=p.measureText(v)+4;
   p.setColor(0xdc0b2840);c.drawRect(x-n/2,0,x+n/2,p.getTextSize()+5,p);c.drawRect(0,y-p.getTextSize(),n,y+3,p);
   p.setColor(Color.WHITE);c.drawText(v,x-n/2+2,p.getTextSize(),p);c.drawText(v,2,y,p);
  }
  java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
  result.compress(Bitmap.CompressFormat.JPEG,81,bytes);result.recycle();return bytes.toByteArray();
 }
}
