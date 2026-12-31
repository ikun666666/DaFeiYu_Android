package studio.rice.whale;
import org.json.*;
import java.util.*;
import java.util.regex.*;

final class WorkOrder {
 final String action,format,spec;
 final int id;
 final boolean save;
 WorkOrder(String a,String f,int n,String text,boolean export){
  action=a;format=f;id=n;spec=text;save=export;
 }
 static JSONObject schema()throws JSONException{
  JSONObject fields=new JSONObject()
   .put("format",new JSONObject().put("type","string").put("enum",new JSONArray(Arrays.asList("docx","xlsx","txt","md","csv","js","original"))))
   .put("id",new JSONObject().put("type","integer").put("description","作品编号，0 指最近，制作新文件省略"))
   .put("task",new JSONObject().put("type","string").put("description","完整要求和必要信息，编程可给测试样例，无需在这里生成正文"))
   .put("export",new JSONObject().put("type","boolean").put("description","要保存到手机公共目录或把文件交给主人时为 true"));
  return Intentions.actionSchema("work_file","制作文件 create，修订已有作品 revise，查看正文或源码 source，导出已有作品 export，运行已存JS脚本 run。要求写程序并执行/测试用 create + js，后台会运行并据报错修正。生成Word用 docx、表格用 xlsx。网页制作仍用 make_webpage。","create|revise|source|export|run",fields);
 }
 static WorkOrder parse(JSONObject a,String q){
  String op=a.optString("action"),ext=a.optString("format","original").toLowerCase(Locale.ROOT);
  double id=a.optDouble("id",a.has("id")?-1:0);
  String text=a.optString("task","").trim();
  if(!op.matches("create|revise|source|export|run")||!ext.matches("docx|xlsx|txt|md|csv|js|original")||
     id<0||id!=(int)id||text.length()>3500||op.equals("create")&&ext.equals("original"))
   throw new Plan.Invalid("请指定工作类型、文件格式和有效的作品编号。");
  if(op.equals("run")&&(!q.matches("(?is).*(?:运行|执行|测试|跑一下|跑一遍).*")||q.matches("(?s).*(?:不要|别|假设|举例|不能|不想|只是问).*")))
   throw new Plan.Invalid("本轮没有要求运行脚本。");
  return new WorkOrder(op,ext,(int)id,text.isEmpty()?q:text,a.optBoolean("export")||op.equals("export"));
 }
 static String format(String q){
  Matcher m=Pattern.compile("(?i)(?<![a-z])(docx|txt|xlsx|md|csv|js)(?![a-z])|word|excel|markdown|javascript|表格|电子表|文档|纯文本|脚本|[.](docx|txt|xlsx|md|csv|js)").matcher(q);
  if(!m.find())return "original";
  String f=m.group().toLowerCase(Locale.ROOT).replace(".","");
  if(f.matches("word|文档"))return "docx";
  if(f.matches("excel|表格|电子表"))return "xlsx";
  if(f.equals("markdown"))return "md";
  if(f.matches("javascript|脚本"))return "js";
  return f;
 }
 static WorkOrder local(String q){
  Matcher m=Pattern.compile("(?i)(导出|保存|查看源码|查看源代码|查看作品|查看文档|查看脚本|运行|执行)(?:作品|脚本|代码|文档|网页|文件|笔记|JS)?\\s*#?([0-9]{1,8})(?:为|成|\\s)*(word|excel|txt|docx|xlsx|md|csv|原格式)?").matcher(q);
  if(!m.matches())return null;
  String act=m.group(1).matches("运行|执行")?"run":m.group(1).startsWith("查看")?"source":"export";
  return new WorkOrder(act,format(m.group(3)==null?"":m.group(3)),Integer.parseInt(m.group(2)),"",act.equals("export"));
 }
}
