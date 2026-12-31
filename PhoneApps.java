package studio.rice.whale;
import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

final class PhoneApps {
 private final Talk c;
 private final PackageManager pm;
 PhoneApps(Talk chat){c=chat;pm=c.pet.getPackageManager();}
 private static final class Item {
  final String name,pkg;
  Item(String n,String p){name=n;pkg=p;}
  String label(){return name+"  ·  "+pkg;}
 }
 private static final int PER=24;
 private String last;
 private int page;
 private boolean allowed(int n){return n==c.serial&&!c.dead&&!c.hands.guest&&!c.hands.locked();}
 boolean command(String q,boolean spoken){
  Apps req=Apps.local(q);
  if(q.matches("应用下一页|下一页应用|下一页软件|更多应用")&&last!=null)req=new Apps("list",last,page+1);
  if(req==null)return false;
  execute(req,spoken);return true;
 }
 private List<Item> load(){
  Map<String,Item> apps=new LinkedHashMap<>();
  for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   if(r.activityInfo==null||!r.activityInfo.enabled||!r.activityInfo.exported)continue;
   String pkg=r.activityInfo.packageName;
   String label=String.valueOf(r.loadLabel(pm)).replaceAll("[\\p{Cntrl}\\p{Cf}]","").trim();
   if(!apps.containsKey(pkg))apps.put(pkg,new Item(label.isEmpty()?pkg:Recall.cut(label,72),pkg));
  }
  List<Item> result=new ArrayList<>(apps.values());
  java.text.Collator order=java.text.Collator.getInstance(Locale.CHINA);
  result.sort((a,b)->{int d=order.compare(a.name,b.name);return d!=0?d:a.pkg.compareTo(b.pkg);});
  return result;
 }
 void execute(Apps req,boolean spoken){
  int epoch=c.serial;
  if(!allowed(epoch)){c.say("请解锁后再查看应用。");return;}
  c.say(req.action.equals("list")?"正在读取本机应用…":"正在核对应用…");
  c.net.execute(()->{
   try{
    List<Item> apps=load();
    c.main.post(()->{if(allowed(epoch))try{apply(req,apps,epoch);}catch(RuntimeException e){c.say("系统未允许操作，没有确认关闭。");}});
   }catch(RuntimeException issue){c.main.post(()->{if(allowed(epoch))c.say("暂时无法读取桌面应用。");});}
  });
 }
 private void apply(Apps req,List<Item> apps,int epoch){
  String key=Apps.canonical(req.filter);
  if(req.action.equals("list")){
   Set<String> labels=new HashSet<>(),duplicates=new HashSet<>();
   List<Item> found=new ArrayList<>();
   for(Item item:apps)if(Apps.canonical(item.label()).contains(key)){
    if(!labels.add(item.name))duplicates.add(item.name);
    found.add(item);
   }
   if(found.isEmpty()){c.say(key.isEmpty()?"系统没有返回可启动的桌面应用。":"没有找到匹配的桌面应用。");return;}
   last=req.filter;int pages=(found.size()+PER-1)/PER;page=Math.min(pages,req.page);
   StringBuilder b=new StringBuilder("可启动应用 "+found.size()+" 个 · "+page+"/"+pages+" 页\n");
   for(int i=(page-1)*PER;i<Math.min(page*PER,found.size());i++){
    Item item=found.get(i);if(i%PER!=0)b.append("、");
    b.append(!key.isEmpty()||duplicates.contains(item.name)?item.label():item.name);
   }
   if(page<pages)b.append("\n说“下一页应用”继续。");
   // Do not add installed apps to the chat transcript, cloud context or TTS.
   c.say(b.toString());return;
  }
  Navigator nav=Navigator.active;
  boolean current=key.matches("当前(的)?(应用|软件|app|页面)?|这个(应用|软件|app)|前台(应用|软件|app)|正在用的(应用|软件)");
  if(current){
   if(nav==null){c.say(Navigator.ENABLE);return;}
   AccessibilityNodeInfo root=nav.getRootInActiveWindow();
   if(root==null){c.say("没有识别到前台应用。");return;}
   key=String.valueOf(root.getPackageName());
  }
  Item match=null;
  for(Item item:apps)if(key.equals(Apps.canonical(item.name))||key.equals(Apps.canonical(item.pkg))){
   if(match!=null){c.say("应用重名了，请用“搜索应用 "+req.filter+"”核对包名。");return;}
   match=item;
  }
  if(match==null){c.say("没有找到唯一的桌面应用。可以说“应用列表”核对全名。");return;}
  if(req.action.equals("details")){
   c.say(c.tasks.phone.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+match.pkg)),"已请求打开应用信息"));return;
  }
  String home=homePackage();
  if(match.pkg.equals(c.pet.getPackageName())||match.pkg.equals(home)||match.pkg.equals("com.android.systemui")){
   c.say("桌面和桌宠不在清理范围内。");return;
  }
  for(Item other:apps)if(match!=other&&Apps.canonical(match.name).equals(Apps.canonical(other.name))){
   c.say("任务卡片重名，无法可靠区分，没有关闭。");return;
  }
  if(nav==null){c.say("移除“"+match.name+"”的最近任务卡片需要页面导航权限。"+Navigator.ENABLE+"也可以说“打开"+match.name+"的应用信息”。");return;}
  new Removal(match,nav,home,epoch).start();
 }
 private String homePackage(){
  ResolveInfo home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
  return home==null||home.activityInfo==null?"":home.activityInfo.packageName;
 }
 static boolean matchesCard(String desc,String label){
  String s=Apps.canonical(desc),key=Apps.canonical(label);
  if(key.isEmpty())return false;
  return s.equals(key)||s.equals(key+"的任务")||s.equals(key+"应用")||s.equals("关闭"+key)||s.equals("移除"+key)
     ||s.equals("dismiss"+key)||s.equals("close"+key)||s.equals("remove"+key);
 }
 private final class Removal implements Runnable{
  final Item target;final Navigator nav;final String home;final int epoch;
  long start;int missing;boolean sent;String prior="";boolean noted;
  Removal(Item app,Navigator n,String h,int e){target=app;nav=n;home=h;epoch=e;}
  void start(){
   c.speech.dismiss();
   if(!nav.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)){c.say("系统没有打开最近任务。");return;}
   start=SystemClock.uptimeMillis();c.main.postDelayed(this,420);
  }
  public void run(){
   if(!allowed(epoch)||Navigator.active!=nav||c.root!=null)return;
   try{inspect();}catch(RuntimeException e){c.say("最近任务页面发生变化，无法确认关闭。");}
  }
  void inspect(){
   AccessibilityNodeInfo root=nav.getRootInActiveWindow();
   String pkg=root==null?"":String.valueOf(root.getPackageName());
   boolean overview=false,found=false,workspace=false;int snapshots=0;AccessibilityNodeInfo snapshot=null;
   Set<AccessibilityNodeInfo> targets=new HashSet<>();
   if(root!=null&&(!home.isEmpty()&&pkg.equals(home)||pkg.equals("com.android.systemui")||systemRecents(pkg))){
    ArrayDeque<AccessibilityNodeInfo> todo=new ArrayDeque<>();todo.add(root);
    for(int n=0;n<420&&!todo.isEmpty();n++){
     AccessibilityNodeInfo node=todo.remove();
     String id=String.valueOf(node.getViewIdResourceName()).toLowerCase(Locale.ROOT);
     if(id.endsWith(":id/workspace")&&node.isVisibleToUser())workspace=true;
     if(id.matches(".*(overview_panel|recent|task_view|taskview|task_thumbnail|clear_all|task_icon).*"))overview=true;
     if(node.isVisibleToUser()&&node.isEnabled()&&pkg.equals(String.valueOf(node.getPackageName()))){
      CharSequence a=node.getContentDescription(),b=node.getText();
      if(a!=null&&matchesCard(a.toString(),target.name)||b!=null&&matchesCard(b.toString(),target.name)){
       found=true;
       // Quickstep often exposes only a label on the preview, without
       // ACTION_DISMISS. Only use a unique, stable, single-task snapshot.
       if(id.endsWith(":id/snapshot")||id.endsWith(":id/task_thumbnail")){
        AccessibilityNodeInfo container=node.getParent();
        if(container!=null&&String.valueOf(container.getViewIdResourceName()).matches(".*:id/(task_view_single|task_view|recent_task_view)")){
         snapshot=node;snapshots++;
        }
       }
       AccessibilityNodeInfo card=node;
       for(int depth=0;card!=null&&depth<4;depth++,card=card.getParent()){
        if(!pkg.equals(String.valueOf(card.getPackageName())))break;
        if(card.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS)){
         targets.add(card);break;
        }
       }
      }
     }
     for(int j=0;j<node.getChildCount()&&todo.size()<420;j++){
      AccessibilityNodeInfo child=node.getChild(j);if(child!=null)todo.add(child);
     }
    }
    if(!todo.isEmpty()){c.say("最近任务过于复杂，未确认移除。");return;}
   }
   long elapsed=SystemClock.uptimeMillis()-start;
   if(overview&&!noted&&elapsed>550){
    noted=true;c.logs.event("最近任务 · 匹配 "+found+" · 标准动作 "+targets.size()+" · 单卡片 "+snapshots);
   }
   if(overview&&!sent&&(snapshots>1||targets.size()>1)){c.say("发现多张同名卡片，未关闭。");return;}
   if(overview&&!sent&&targets.size()==1&&elapsed>=660){
    AccessibilityNodeInfo card=targets.iterator().next();
    if(!card.refresh()||!card.isVisibleToUser()||!card.performAction(AccessibilityNodeInfo.ACTION_DISMISS)){
     c.say("系统拒绝移除这张卡片。");return;
    }
    sent=true;start=SystemClock.uptimeMillis();
   }else if(overview&&!sent&&targets.isEmpty()&&snapshots==1&&snapshot!=null&&elapsed>=650){
    android.graphics.Rect r=new android.graphics.Rect();snapshot.getBoundsInScreen(r);
    String mark=String.valueOf(root.getWindowId())+":"+r.toShortString();
    if(mark.equals(prior)&&r.width()>=c.pet.dp(108)&&r.height()>=c.pet.dp(150)&&r.top>0&&snapshot.refresh()&&snapshot.isVisibleToUser()){
     android.graphics.Rect current=new android.graphics.Rect();snapshot.getBoundsInScreen(current);
     AccessibilityNodeInfo top=nav.getRootInActiveWindow();
     String label=String.valueOf(snapshot.getContentDescription());
     if(!matchesCard(label,target.name)||!current.equals(r)||top==null||!pkg.equals(String.valueOf(top.getPackageName()))||top.getWindowId()!=root.getWindowId()){
      c.say("任务位置变了，没有滑动。");return;
     }
     android.graphics.Path path=new android.graphics.Path();
     path.moveTo(r.centerX(),r.top+r.height()*.72f);path.lineTo(r.centerX(),Math.max(20,r.top*.4f));
     android.accessibilityservice.GestureDescription gesture=new android.accessibilityservice.GestureDescription.Builder()
      .addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(path,0,245)).build();
     if(!nav.dispatchGesture(gesture,null,null)){c.say("系统拒绝移除这张卡片。");return;}
     sent=true;start=SystemClock.uptimeMillis();
    }
    prior=mark;
   }else if(sent&&((overview&&!found)||workspace&&pkg.equals(home))&&elapsed>=650){
    if(++missing>=2){c.say("“"+target.name+"”的卡片已从当前任务视图消失，后台进程由系统管理。");return;}
   }else missing=0;
   if(elapsed>3800&&!sent||sent&&SystemClock.uptimeMillis()-start>3000){
    c.logs.event("最近任务 · 未核实，已派发 "+sent+" · 概览 "+overview+" · 同名 "+found+" · 单卡片 "+snapshots);
    c.say(sent?"已请求移除，无法核实卡片是否消失。":"系统没有提供可识别的“"+target.name+"”任务卡片。请在最近任务手动划掉，或说“打开"+target.name+"的应用信息”。");return;
   }
   c.main.postDelayed(this,210);
  }
  boolean systemRecents(String pkg){
   if(!pkg.matches("(com\\.(oppo|oplus|coloros|miui|huawei|android|google\\.android\\.apps|sec\\.android\\.app|vivo)\\..*(launcher|recents|quickstep|home|overview).*)"))return false;
   try{return (pm.getApplicationInfo(pkg,0).flags&ApplicationInfo.FLAG_SYSTEM)!=0;}catch(Exception e){return false;}
  }
 }
}
