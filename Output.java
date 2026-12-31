package studio.rice.whale;
import org.json.*;
import java.util.Locale;
final class Output {
 // Automatic reads spoken conversations, while typing stays quiet.
 String mode,voice;
 static volatile java.util.Map<String,String> voices=defaults();
 static java.util.Map<String,String> defaults(){
  java.util.Map<String,String> m=new java.util.LinkedHashMap<>();m.put("stella","海星");m.put("tide","暗潮");return m;
 }
 boolean persist,changed;
 Output(String m,String v){mode=m;voice=v;}
 boolean read(boolean spoken){return mode.equals("voice")||mode.equals("both")||mode.equals("auto")&&spoken;}
 boolean bubble(){return !mode.equals("voice");}
 String describe(){
  return (mode.equals("auto")?"语音提问时朗读并显示气泡，打字时只显示气泡":mode.equals("voice")?"只朗读":mode.equals("both")?"气泡和朗读都开启":"只显示气泡")
   +"，音色是"+voices.getOrDefault(voice,voice)+"。";
 }
 void change(String next,String sound,boolean save){
  if(!next.matches("auto|voice|both|text")||!voices.containsKey(sound))throw new IllegalArgumentException();
  mode=next;voice=sound;changed=true;persist=save;
 }
 static String normalize(String q){return q.toLowerCase(Locale.ROOT).replaceAll("[，,。！？!、\\s]","");}
 boolean local(String q){
  String t=normalize(q);
  boolean once=t.startsWith("这次")||t.startsWith("这条");
  t=t.replaceFirst("^(这次|这条|以后|今后|请|帮我|改成|切换到|切换成|我要)","");
  String next=mode,sound=voice;
  if(t.matches("恢复输出|自动模式回复|自动回复模式|自动输出|自动交流"))next="auto";
  else if(t.matches("文字模式|文字交流|只发文字|只用文字|只打字|别出声|静音|关闭朗读|不要朗读|只显示气泡|只发气泡|关闭语音"))next="text";
  else if(t.matches("只说话不冒泡|只说话|不冒泡|不要气泡|关闭气泡|只朗读|只发语音|纯语音|隐藏气泡"))next="voice";
  else if(t.matches("打开气泡|显示气泡|开启气泡"))next=mode.equals("voice")?"both":mode;
  else if(t.matches("打开朗读|开启朗读|打开语音|开启语音|语音交流|语音模式|语音和气泡|气泡和语音|都开启"))next="both";
  else if(t.matches("换个音色|换个声音|换声音|换音色")){
   java.util.List<String> ids=new java.util.ArrayList<>(voices.keySet());sound=ids.get((ids.indexOf(voice)+1)%ids.size());
  }
  else if(t.matches("(换成|音色|使用|换|用|切换至)?(海星|女声|stella)(音色)?"))sound="stella";
  else if(t.matches("(换成|音色|使用|换|用|切换至)?(暗潮|男声|tide)(音色)?"))sound="tide";
  else return false;
  change(next,sound,!once);return true;
 }
 void tool(JSONObject args)throws Exception{
  change(args.getString("mode"),args.getString("voice"),args.optBoolean("remember",false));
 }
 JSONObject schema()throws Exception{
  java.util.Map<String,String> available=new java.util.TreeMap<>(voices);
  JSONObject props=new JSONObject()
   .put("mode",new JSONObject().put("type","string").put("enum",new JSONArray().put("text").put("voice").put("both").put("auto")))
   .put("voice",new JSONObject().put("type","string").put("enum",new JSONArray(available.keySet())))
   .put("remember",new JSONObject().put("type","boolean"));
  JSONObject fn=new JSONObject().put("name","set_output")
   .put("description","用户希望调整交流时调用。text=仅气泡，voice=仅朗读，both=两者，auto=打字不朗读语音两者。可选音色"+available+"。仅用户明确长期偏好时remember=true，临时调整为false。保留未要求变动的选项。")
   .put("parameters",new JSONObject().put("type","object").put("properties",props)
    .put("required",new JSONArray().put("mode").put("voice").put("remember")));
  return new JSONObject().put("type","function").put("function",fn);
 }
}
