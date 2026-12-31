package studio.rice.whale;
import android.content.*;
import android.os.*;
import java.util.*;
import org.json.*;

final class Controls implements SharedPreferences.OnSharedPreferenceChangeListener {
 final Talk c;
 final SharedPreferences store;
 final Set<String> keys=new TreeSet<>(Arrays.asList("mode","limit","model","effort","avoid","voice","output"));
 final TreeMap<String,Object> current=new TreeMap<>();
 final SharedPreferences history;
 int get(Knobs.Key k){return store.getInt(k.name(),k.initial);}
 Controls(Talk chat){
  c=chat;store=c.settings;history=c.pet.getSharedPreferences("config-history",0);
  for(Knobs.Key key:Knobs.Key.values())keys.add(key.name());
  current.putAll(snapshot());store.registerOnSharedPreferenceChangeListener(this);
 }
 void close(){store.unregisterOnSharedPreferenceChangeListener(this);}
 Map<String,Object> snapshot(){
  TreeMap<String,Object> state=new TreeMap<>();
  for(Map.Entry<String,?> e:store.getAll().entrySet())if(keys.contains(e.getKey()))state.put(e.getKey(),e.getValue());
  return state;
 }
 public void onSharedPreferenceChanged(SharedPreferences p,String item){
  if(!keys.contains(item))return;
  Map<String,Object> latest=snapshot();if(current.equals(latest))return;
  try{
   JSONArray old=new JSONArray(history.getString("changes","[]")),keep=new JSONArray();
   for(int i=Math.max(0,old.length()-7);i<old.length();i++)keep.put(old.get(i));
   keep.put(new JSONObject(current));history.edit().putString("changes",keep.toString()).apply();
   current.clear();current.putAll(latest);
  }catch(JSONException ignored){}
 }
 String restore(boolean reset){
  try{
   JSONArray changes=new JSONArray(history.getString("changes","[]"));
   if(!reset&&changes.length()==0)return "还没有可撤销的配置。";
   JSONObject target=reset?new JSONObject():changes.getJSONObject(changes.length()-1);
   if(!reset){changes.remove(changes.length()-1);history.edit().putString("changes",changes.toString()).apply();}
   SharedPreferences.Editor e=store.edit();
   Map<String,Object> next=new TreeMap<>();
   for(String key:keys){
    if(!target.has(key)){e.remove(key);continue;}
    Object val=target.get(key);next.put(key,val);
    if(val instanceof Integer)e.putInt(key,(Integer)val);
    else if(val instanceof Boolean)e.putBoolean(key,(Boolean)val);
    else e.putString(key,val.toString());
   }
   if(!reset){current.clear();current.putAll(next);}
   e.apply();
   if(c.pet.side!=get(Knobs.Key.size))c.pet.resizeTo(get(Knobs.Key.size));
   c.pet.view.delay(get(Knobs.Key.nap));
   c.pet.foreground.enabled=store.getBoolean("avoid",true);c.pet.foreground.restart();
   if(!c.pet.foreground.enabled&&c.pet.dock.automatic)c.pet.dock.restore();
   return (reset?"已恢复默认配置。":"已撤销上次配置。")+"未改动记忆、作品、权限、连接和密钥。\n"+summary();
  }catch(Exception ex){return "配置快照不可用，没有清空个人资料。";}
 }
 String set(Knobs.Key k,int n){
  if(!k.allows(n))return "没有修改。"+k.label+"有效范围为 "+k.min+" 到 "+k.max+k.unit+"。";
  store.edit().putInt(k.name(),n).apply();
  if(k==Knobs.Key.size)c.pet.resizeTo(n);
  if(k==Knobs.Key.nap)c.pet.view.delay(n);
  if(k==Knobs.Key.interval)c.pet.view.activity();
  return "已把"+k.label+"设为 "+n+k.unit+"。可以说“撤销上次配置”。";
 }
 String summary(){
  StringBuilder text=new StringBuilder(c.choices.status()+"，输出 "+c.preferences().mode+"，上下文 "+(store.contains("limit")?store.getInt("limit",0)+" 轮":"自动"));
  for(Knobs.Key key:Knobs.Key.values())text.append("\n").append(key.label).append(" ").append(get(key)).append(key.unit);
  return text+"\n自动避让"+(store.getBoolean("avoid",true)?"开":"关")+"，页面导航"+(Navigator.active==null?"未连接":"已连接")+"，屏幕识别"+(c.screen.enabled()?"已允许":"未允许")+"。MCP 服务 "+c.extensions.index.getAll().size()+" 个。";
 }
 String inspect(){
  return "大肥鱼 v0.19 · 安卓 "+Build.VERSION.RELEASE+"\n"+summary()+"\n"+
   "本机运行悬浮窗、身体时钟、待机动作、照料、记忆检索、文件导出与任务队列。"+c.pet.home.mind.status()+"。\n"+
   "对话按预算带入近期消息、事件、相关记忆与设备状态，必要时调用回忆检索。后台最多同时处理三件工作。\n"+
   "点＋可读 Word、Excel、PPT、文本、图片、PDF，生成 Word、Excel 和源码副本。能改版网页和在独立进程运行 JS，没有系统终端。\n"+
   "PTC 能在隔离脚本里并行读取作品、检索旧对话，或单独查询外部只读工具。脚本不能点击屏幕、发送消息或更改手机。说“PTC状态”看上次开销。\n"+
   "“应用列表”只列可启动项。“关闭当前应用”移除最近任务卡片。屏幕委托让手机维护目标和步骤，界面变化会丢弃旧坐标，视觉推理需联网。\n"+
   "“配置状态”“撤销上次配置”“恢复默认配置”可管理偏好。“MCP列表”管理外部只读工具。“检查更新包”核对并交给系统安装。应用升级不能靠聊天改签名，也不会回滚数据。";
 }
 boolean command(String text){
  String q=text.trim().replaceFirst("[。！!]+$","");
  if(q.matches("(?i)(开启|启用|关闭|停用) *PTC")){c.say(set(Knobs.Key.ptc,q.matches("^(开启|启用).*")?Knobs.Key.ptc.initial:0));return true;}
  if(q.matches("(?i)PTC *(状态|耗时|记录|说明)")){
   int n=get(Knobs.Key.ptc);
   c.say((n>0?"PTC 已开启，最多 "+n+" 路并发。":"PTC 已关闭。")+"一次最多读 8 项，可发“PTC并发 2”或“关闭PTC”。\n"+store.getString("lastPtc","还没有完成过组合查询。"));return true;
  }
  if(q.matches("自检|自我检查|查看自身设计|你的设计|自我说明|你是怎么运行的|功能自检|能力详情")){c.say(inspect());return true;}
  if(q.matches("我的配置|当前配置|配置状态|查看配置|配置列表|你的配置")){c.say(summary());return true;}
  if(q.matches("撤销上次配置|撤销配置|回退配置|复原配置|恢复上次配置|恢复默认配置|重置配置")){
   c.say(restore(q.contains("默认")||q.contains("重置")));return true;
  }
  if(q.matches("检查更新包|安装大肥鱼更新|升级大肥鱼")){
   if(c.hands.locked()){c.say("请先解锁。");return true;}
   try{c.pet.startActivity(new Intent(c.pet,Access.class).putExtra("upgrade",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
   catch(Exception ex){c.say("请在文件管理器选择同签名的新版安装包。");}return true;
  }
  for(Knobs.Key k:Knobs.Key.values()){
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:把)?"+k.label+"(?:调到|改为|设为|设置为|设成|改成)?\\s*([0-9]{1,5})(?:秒|毫秒|次|dp)?").matcher(q);
   if(m.matches()){c.say(set(k,Integer.parseInt(m.group(1))));return true;}
  }
  return false;
 }
 String apply(JSONObject req,String q){
  String act=req.optString("action");
  if(act.equals("inspect"))return inspect();
  if(q.matches("(?s).*(?:别|不要|不用|之前|上次改|如何|怎么|如果|能不能|为什么|可以吗|吗[。？！?]?$).*"))return "没有更改配置。";
  if(act.equals("undo")&&q.matches("(?s).*(?:复原|回滚|回退|撤销|改回|恢复|退回).*"))return restore(false);
  if(act.equals("reset")&&q.matches("(?s).*(?:重置配置|默认设置|默认配置|出厂配置).*"))return restore(true);
  if(act.equals("set")&&q.matches("(?s).*(?:改|设|调|换|大点|小点|快一?点|慢一?点|多一?点|少一?点|增|减|优化|自己决定).*")){
   try{return set(Knobs.Key.valueOf(req.optString("key")),req.getInt("value"));}catch(Exception ignored){}
  }
  return "没有更改配置。可以查看“配置状态”。";
 }
}
