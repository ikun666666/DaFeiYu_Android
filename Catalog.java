package studio.rice.whale;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import java.io.*;

final class Catalog {
 static final String DEFAULT="deepseek-flash";
 static final class Model{
  final String id,name;
  final int context,output;
  final List<String> levels=new ArrayList<>();
  final boolean image;
  Model(JSONObject o)throws JSONException{
   id=o.getString("id");name=o.optString("name",id);
   context=Math.max(0,o.optInt("context_window",0));output=Math.max(0,o.optInt("max_output_tokens",0));
   JSONObject effort=o.optJSONObject("effort");
   JSONArray a=effort==null?null:effort.optJSONArray("supported_levels");
   if(a!=null)for(int i=0;i<a.length();i++){
    String l=a.optString(i);if(l.matches("[a-z0-9_-]{1,24}"))levels.add(l);
   }
   JSONArray input=o.optJSONArray("input_modalities");
   image=input==null||input.toString().contains("\"image\"");
  }
  String describe(){
   return name+" ("+id+")\n上下文 "+(context>0?context:"未知")+"，输出上限 "+(output>0?output:"未知")+" tokens\n思考 "+(levels.isEmpty()?"未声明":String.join(" / ",levels));
  }
 }
 static Map<String,Model> models(String raw)throws Exception{
  JSONArray data=new JSONObject(raw).getJSONArray("data");Map<String,Model> out=new LinkedHashMap<>();
  for(int i=0;i<data.length();i++){
   Model m=new Model(data.getJSONObject(i));
   if(m.id.matches("[a-zA-Z0-9._/-]{1,100}"))out.put(m.id,m);
  }
  if(out.isEmpty())throw new IOException();return out;
 }
 static Map<String,String> voices(String doc)throws Exception{
  Map<String,String> out=new LinkedHashMap<>();
  Matcher m=Pattern.compile("(?m)^\\| *`([a-zA-Z0-9_-]{1,64})` *\\| *([一-龥a-zA-Z0-9_-]{1,24})[^|\\r\\n]*\\| *\\r?$").matcher(doc);
  int start=doc.indexOf("## 音色");if(start<0)throw new IOException();
  int end=doc.indexOf("\n## ",start+5);m.region(start,end<0?doc.length():end);
  while(m.find())if(!m.group(1).equals("voice_id"))out.put(m.group(1),m.group(2));
  if(out.isEmpty())throw new IOException();return out;
 }
 static String match(Map<String,Model> models,String wanted){
  String found=null;
  for(Model m:models.values()){
   if(m.id.equalsIgnoreCase(wanted)||m.name.equalsIgnoreCase(wanted))return m.id;
   if(m.id.toLowerCase(Locale.ROOT).endsWith("-"+wanted.toLowerCase(Locale.ROOT)))found=found==null?m.id:"";
  }
  return found;
 }
 static JSONObject schema(Set<String> ids)throws JSONException{
  JSONObject props=new JSONObject().put("action",new JSONObject().put("type","string")
   .put("enum",new JSONArray(Arrays.asList("models","voices","model","effort","context","status"))))
   .put("value",new JSONObject().put("type","string").put("description","查询填空。模型为实际ID或auto，思考为off、auto或支持的档位，上下文为0到60的轮数或auto。"));
  JSONObject spec=new JSONObject().put("name","configure").put("description","根据用户本轮明确要求查模型和音色或调整模型、思考、上下文。仅问能力时只查。不要依据历史记录改设置。可选模型 "+new java.util.TreeSet<>(ids))
   .put("parameters",new JSONObject().put("type","object").put("properties",props).put("required",new JSONArray().put("action").put("value")));
  return new JSONObject().put("type","function").put("function",spec);
 }
 static String instruction(JSONObject request,String q){
  String action=request.optString("action"),value=request.optString("value").trim();
  if(action.equals("models"))return "模型列表";
  if(action.equals("voices"))return "刷新音色";
  if(action.equals("status"))return "模型状态";
  if(!q.matches("(?s).*(切换|调整|换|改|设置|开|关|调|用|选择|自己决定|自动|保留).*"))return null;
  if(action.equals("context")&&q.contains("上下文")){
   if(value.equals("auto"))return "上下文自动";
   if(value.matches("[0-9]{1,2}")&&Integer.parseInt(value)<=60)return "上下文"+value+"轮";
  }
  if(action.equals("model")&&q.matches("(?is).*(模型|flash|pro|deepseek).*")&&value.matches("[a-zA-Z0-9._/-]{1,100}"))
   return "切换模型"+(value.equals("auto")?"自动":value);
  if(action.equals("effort")&&q.matches("(?s).*(思考|推理).*")&&value.matches("[a-z0-9_-]{1,24}"))
   return "思考强度"+(value.equals("auto")?"自动":value.equals("off")?"关闭":value);
  return null;
 }
 static boolean complex(String q){return q.matches("(?s).*(推理|证明|详细分析|深入分析|复杂|深度思考|仔细思考|编程|写代码|排查|制定方案).*");}
 static String effort(Model model,String mode,String q,boolean save){
  return effort(model,model==null?DEFAULT:model.id,mode,q,save,false);
 }
 static String effort(Model model,String id,String mode,String q,boolean save,boolean coding){
  // Flash currently exposes low/high/max. It is the built-in model used before
  // the first model-list refresh. Never assume levels on an unknown model.
  boolean cold=model==null&&DEFAULT.equals(id);
  if(!mode.equals("auto"))return model==null||mode.equals("off")||model.levels.contains(mode)?mode:"off";
  if(save)return "off";
  boolean harder=coding||complex(q)||q.length()>180;
  if(harder&&(cold||model!=null&&model.levels.contains("high")))return "high";
  return cold||model!=null&&model.levels.contains("low")?"low":"off";
 }
 static String route(Map<String,Model> list,String current,String q,boolean save,boolean image){
  if(!current.equals("auto"))return current;
  String best=match(list,!save&&!image&&complex(q)?"pro":"flash");
  return best==null||best.isEmpty()?DEFAULT:best;
 }
}
