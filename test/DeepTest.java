package studio.rice.whale;
import org.json.*;
import java.io.*;
public class DeepTest {
 static BufferedReader input(String s){return new BufferedReader(new StringReader(s));}
 public static void main(String[] args)throws Exception{
  String events=": ping\ndata: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}\n\n";
  for(String word:new String[]{"你好","呀！"})events+="data: "+new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("delta",new JSONObject().put("content",word))))+"\n\n";
  Deep d=new Deep();
  StringBuilder first=new StringBuilder();
  assert d.decode(input(events+"data: [DONE]\n"),first::append).equals("你好呀！");
  assert first.toString().startsWith("你好");
  try{d.decode(input(events),x->{});throw new AssertionError();}catch(IOException expected){}
  d.stop();assert d.decode(input(events),x->{}).isEmpty();
  JSONObject j=new JSONObject(new String(Deep.request(new JSONArray().put(Deep.message("user","早上好"))),"UTF-8"));
  assert j.getBoolean("stream") && j.getJSONArray("messages").length()==1;
  assert Deep.error(401).contains("密钥") && Deep.error(402).contains("余额");
  System.out.println("Stream, truncation, cancellation and request tests passed");
 }
}
