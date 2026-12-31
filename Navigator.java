package studio.rice.whale;
import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.view.accessibility.*;
import java.util.*;

// Navigation is local. ScreenPilot only runs during an owner-initiated session.
public final class Navigator extends AccessibilityService {
 static Navigator active;
 protected void onServiceConnected(){active=this;}
 public void onDestroy(){if(active==this)active=null;super.onDestroy();}
 public void onInterrupt(){}
 public void onAccessibilityEvent(AccessibilityEvent event){
  Pet p=Pet.active;
  if(p!=null&&p.chat!=null&&p.chat.screen!=null)p.chat.screen.changed(event);
  if(p==null||p.foreground==null||!p.foreground.enabled||event==null||
    event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED||event.getPackageName()==null)return;
  p.foreground.changed(event.getPackageName().toString());
 }
 static final String ENABLE="请发“打开无障碍设置”，按需开启“大肥鱼页面导航”。系统会授予读取页面和操作控件的权限，导航仅在本机执行。";
 static String perform(String cmd,String expected){
  if(active==null)return ENABLE;
  try{return active.run(cmd,expected);}catch(RuntimeException e){return "页面已变化，请再试一次。";}
 }
 String run(String cmd,String expected){
  if(getSystemService(KeyguardManager.class).isKeyguardLocked())return "请先解锁。";
  if(cmd.matches("回桌面|回到桌面|最近任务|打开最近任务")){
   boolean ok=performGlobalAction(cmd.contains("最近")?GLOBAL_ACTION_RECENTS:GLOBAL_ACTION_HOME);
   return ok?"已请求切换页面。":"系统没有响应。";
  }
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null)return expected==null?"暂时读不到页面。":null;
  String pkg=String.valueOf(root.getPackageName());
  if(expected!=null&&!pkg.equals(expected))return null;
  if(pkg.equals(getPackageName())||pkg.matches(".*(permissioncontroller|packageinstaller|systemui|keyguard|password|securitycenter).*"))return "这个页面不操作。";
  boolean list=cmd.matches("查看页面|页面控件|看看当前页面|当前页面");
  boolean scroll=cmd.matches("上翻|下翻|向上翻页|向下翻页|上一页|往下翻|往上翻|向下滚动|向上滚动");
  String target=cmd.replaceFirst("^(点击|点一下|点开|点)","").trim();
  if(!list&&!scroll&&!Plan.navigation(target))return "仅支持导航项。说“页面控件”查看。";
  ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(root);
  Set<String> labels=new LinkedHashSet<>();Set<AccessibilityNodeInfo> hits=new LinkedHashSet<>();
  int count=0,action=scroll?(cmd.contains("下")?4096:8192):16;
  while(!queue.isEmpty()&&count++<450){
   AccessibilityNodeInfo node=queue.removeFirst();
   if(node.isPassword()&&node.isVisibleToUser())return "密码页面不操作。";
   if(node.isEditable())continue;
   if(node.isVisibleToUser()&&node.isEnabled()){
    if(scroll){
     if(node.isScrollable()&&(node.getActions()&action)!=0)hits.add(node);
    }else{
     for(CharSequence value:new CharSequence[]{node.getText(),node.getContentDescription()}){
      if(value==null||value.length()>16)continue;
      String label=value.toString().trim();if(!Plan.navigation(label))continue;
      AccessibilityNodeInfo button=node;
      for(int depth=0;depth<3&&button!=null&&!button.isClickable();depth++)button=button.getParent();
      if(button==null||!button.isClickable()||button.isCheckable()||button.isEditable()||!button.isEnabled()||!pkg.contentEquals(String.valueOf(button.getPackageName())))continue;
      labels.add(label);if(label.equals(target))hits.add(button);
     }
    }
   }
   for(int i=0;i<node.getChildCount()&&queue.size()<450;i++){
    AccessibilityNodeInfo child=node.getChild(i);if(child!=null)queue.add(child);
   }
  }
  if(list)return labels.isEmpty()?"当前页没有识别到可用导航项。":"可以说“点击”加以下名称\n"+String.join("、",labels);
  if(hits.isEmpty())return expected!=null?null:"没有找到可操作的控件。";
  if(!scroll&&(hits.size()!=1||!queue.isEmpty()))return "页面有重名项或过于复杂，未点击。";
  for(AccessibilityNodeInfo hit:hits)if(hit.refresh()&&hit.performAction(action))return scroll?"已请求翻页。":"已点击“"+target+"”。";
  return "控件没有响应。";
 }
}
