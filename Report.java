package studio.rice.whale;
import java.util.*;
import org.json.*;

final class Report {
 static int request(String q){
  String s=q.replaceAll("[，,。！!?？、\\s]","");
  if(s.length()>60||!s.contains("日志")||s.matches(".*(不要|别给|怎么|为什么|能不能导出日志功能|不能|无法|失败|问题|分析|报错|不支持|加上|开发).*"))return 0;
  if(!s.matches("(?:你好)?(?:大肥鱼|大飞鱼)?(?:请|麻烦|你|帮我|给我|把|发我|我要|我想要|我想看|导出|生成|发送|查看|提供|拿|看|一下|一份|个|一下子|给|我|份|的|一起|和|跟|带上|带|包含|包括|附带|附上|含|最近|对话|聊天|记录|反馈|诊断|运行|操作|调试|错误|日志|发给我|发|出来|发一下|出来|吧|呀|呢|啊|好|吗)++"))return 0;
  return s.contains("对话")||s.contains("聊天")?2:1;
 }
 static String safe(String s){
  if(s==null)return "";
  if(s.matches("(?is).*(私密唤醒|暗号|密码|口令|验证码|声纹|密钥|api[ _-]?key|authorization|cookie|bearer\\s|access[_ -]?token).*"))return "[敏感内容已省略]";
  return s.replaceAll("(?i)sk-[a-z0-9_-]{4,}","[已隐藏]")
   .replaceAll("(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}","[邮箱]")
   .replaceAll("[0-9]{7,}","[长号码]");
 }
 private static final java.time.format.DateTimeFormatter TIME=
   java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS",Locale.ROOT);
 static String time(long ms){
  return TIME.format(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()));
 }
 // Controls whether to hold back streamed text for verification. Never gates tool access.
 static boolean canDock(String q){
  return q.length()<=120&&q.matches("(?s).*(岛|贴边|屏幕边|靠边|让开|躲开|挡住|挡着|移到|收起来|挪开|去旁边|躲到|流体云).*")
   &&!q.matches("(?s).*(别上|不要|不用|不许|别去|别贴|别靠|取消|不能|不想|为什么|怎么|之前|上次|刚才|日志|失败|问题|测试结果|不让|不准|不需要|没法|上不了|贴不了|已经|刚刚).*");
 }
 static JSONObject schema()throws JSONException{
  JSONObject field=new JSONObject().put("type","string").put("enum",new JSONArray(Arrays.asList("top","left","right","edge","hide")));
  JSONObject seconds=new JSONObject().put("type","integer").put("minimum",0).put("maximum",86400).put("description","仅top。指定时长换算成秒，明确要求短暂演示则8，否则0，不能猜。");
  JSONObject fn=new JSONObject().put("name","dock_pet").put("description","这就是移动自己的接口。用户希望你让出画面、换位置或收起来时直接调用，无需固定口令。结合上下文理解省略。top申请系统实时活动，edge就近贴边，left左侧，right右侧，hide完全隐藏。询问历史、否定、描述故障不移动。")
   .put("parameters",new JSONObject().put("type","object").put("properties",new JSONObject().put("position",field).put("seconds",seconds)).put("required",new JSONArray().put("position")));
  return new JSONObject().put("type","function").put("function",fn);
 }
 static int mode(String pos,int x,int size,int w){
  switch(pos){
   case "top":return Berth.TOP; case "left":return Berth.LEFT;case "right":return Berth.RIGHT;
   case "edge":return Berth.command("贴边",x,size,w);
   case "hide":return Berth.HIDDEN;default:return 0;
  }
 }
}
