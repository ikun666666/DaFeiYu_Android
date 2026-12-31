package studio.rice.whale;
import java.util.*;
import java.util.regex.*;
import org.json.*;

// An app is resolved against the device, never against a model-supplied package id.
final class Apps {
 final String action,filter;
 final int page;
 Apps(String kind,String name,int n){action=kind;filter=name.trim();page=n;}
 static final String NO=".*(?:不要|别|不许|不准|不用|禁止|不想|举例|比如|示例|为什么|上次|刚才|刚刚|说过|你说|我说|假如|如果|不需要|取消|失败|怎么|是否|能否|能不能|你会|不能|强[制行]|清空|全部|所有|清理|卸载|删除|清除|进程|吗|[“”「」？?]).*";
 static final String TARGET="([\\p{L}\\p{N}][\\p{L}\\p{N} ._+·&()-]{0,62}?)";
 static final Pattern CLOSE=Pattern.compile("(?:把|将)?"+TARGET+"(?:的)?(?:应用|软件|任务卡片)?(?:给我|帮我)?(?:关掉|关闭|划掉|划走|退出|关了)");
 static final Pattern VERB=Pattern.compile("(?:帮我|给我)?(?:关掉|关闭|划掉|划走|退出|关一下|关掉后台的|关闭后台的)(?:一下)?(?:应用|软件)?\\s*"+TARGET);
 static String clean(String q){
  return q.trim().replaceFirst("[。！!]+$","").replaceFirst("^(?:大肥鱼[，, ]*)?(?:那就)?(?:请|麻烦)?(?:你)?(?:帮我|给我|替我)?","").replaceFirst("(?:吧|呀|一下吧)$","").trim();
 }
 static Apps local(String q){
  if(q.length()>180)return null;
  String s=clean(q);
  Matcher m=Pattern.compile("(?i)(?:打开|看看|看下|查看|列出|显示|列一下|列出来|查一下|查查|看一下|看|查询)?(?:我的?|这台|这部)?(?:手机|桌面)?(?:上|里)?(?:都)?(?:安装了|装了|装的|安装的|已安装的?|可启动的?|有|都有哪些|有哪些)?(?:哪些|什么|全部|所有)?(?:应用|软件|app)(?:列表|清单|有哪些|都有啥|有哪些呢)?(?:\\s*第?([0-9]{1,4})页?)?[？?]?").matcher(s);
  if(m.matches())return new Apps("list","",m.group(1)==null?1:Math.max(1,Integer.parseInt(m.group(1))));
  m=Pattern.compile("(?i)(?:搜索应用|查找应用|搜应用|找应用|查应用|应用列表搜|应用列表过滤)\\s*(.{1,60})").matcher(s);
  if(m.matches())return new Apps("list",m.group(1),1);
  if(s.matches(NO))return null;
  m=Pattern.compile("(?:打开|查看)?"+TARGET+"的?应用(?:信息|详情)").matcher(s);
  if(m.matches())return new Apps("details",m.group(1),1);
  m=VERB.matcher(s);
  if(!m.matches()){m=CLOSE.matcher(s);if(!m.matches())return null;}
  String name=m.group(1).trim();
  if(name.matches(".*(?:桌宠|大肥鱼|语音|朗读|收音|自动|唤醒|气泡|音量|通话|监听|麦克风|窗口|模式|思考|通知|闹钟|提醒|任务|设置密钥|蓝牙|网络|导航|同时|然后|再打开).*"))return null;
  return new Apps("dismiss",name,1);
 }
 static Apps parse(JSONObject arg,String q){
  String kind=arg.optString("action"),name=arg.optString("name","").trim();
  int page=Math.max(1,Math.min(9999,arg.optInt("page",1)));
  if(kind.equals("list")&&name.length()<=64)return new Apps(kind,name,page);
  Apps exact=local(q);
  if(exact!=null&&exact.action.equals(kind)&&(name.isEmpty()||canonical(exact.filter).equals(canonical(name))))return exact;
  throw new Plan.Invalid("关闭应用需要这次明确指定一个应用，例如“把微信关掉”或“关闭当前应用”。不支持强制停止。");
 }
 static String canonical(String s){return s.toLowerCase(Locale.ROOT).replace(" ","");}
 static JSONObject schema()throws JSONException{
  return Intentions.actionSchema("phone_apps","查询本机可启动的应用列表用 list，可选名称片段和页数。明确要求关掉单个应用用 dismiss，填本轮完整名称或当前应用，只能移除最近任务卡片，不能强停。details 打开指定应用信息。结果直接在本机展示。启动应用使用 dispatch。","list|dismiss|details",
   new JSONObject().put("name",new JSONObject().put("type","string")).put("page",new JSONObject().put("type","integer")));
 }
}
