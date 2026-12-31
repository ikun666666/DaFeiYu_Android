package studio.rice.whale;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.json.*;
public class MediaTest {
 static JSONArray question()throws Exception{return new JSONArray().put(Deep.message("user","解读"));}
 public static void main(String[] args)throws Exception{
  Output o=new Output("auto","stella");
  assert o.read(true)&&!o.read(false)&&o.bubble();
  for(String m:new String[]{"text","voice","both","auto"})for(String voice:new String[]{"stella","tide"}){
   o.change(m,voice,true);assert o.read(true)||o.bubble();assert o.read(false)||o.bubble();
  }
  assert o.local("以后只说话，不冒泡。")&&o.read(false)&&!o.bubble()&&o.persist;
  assert o.local("这次只发文字")&&o.bubble()&&!o.read(true)&&!o.persist;
  assert o.local("换个声音")&&o.voice.equals("stella");
  try{o.change("none","tide",true);throw new AssertionError();}catch(IllegalArgumentException expected){}
  String action=AgentTest.action("set_output","out","{\"mode\":\"voice\",\"voice\":\"tide\",\"remember\":true}")+"data: [DONE]\n";
  AgentTest.Connection cfg=new AgentTest.Connection(200,action);
  Deep model=new Deep(path->cfg);model.outputSettings=o;
  String r=model.answer("test",question(),new Recall("q",-1,"自动"),null,x->{});
  assert r.contains("暗潮")&&o.persist&&!o.bubble()&&o.read(false);
  assert cfg.body().getJSONArray("tools").length()==1;
  byte[] pcm=new byte[32000];byte[] wav=MediaApi.wav(pcm);
  ByteBuffer b=ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
  assert b.getInt(24)==16000&&b.getInt(40)==32000&&b.getShort(34)==16&&b.getInt(4)==wav.length-8;
  AgentTest.Connection asr=new AgentTest.Connection(200,"{\"text\":\" 你好 \"}");
  MediaApi api=new MediaApi(new Deep(path->{assert path.equals("/v1/tools/asr");return asr;}),"test");
  assert api.recognize(pcm).equals("你好")&&asr.post.toString("ISO-8859-1").contains("RIFF");
  AgentTest.Connection tts=new AgentTest.Connection(200,"audio!");
  api=new MediaApi(new Deep(path->{assert path.equals("/v1/tools/tts");return tts;}),"test");
  api.speak("你好","tide",in->{assert MediaApi.read(in,40).length==6;});
  assert tts.body().getString("voice_id").equals("tide")&&tts.body().getString("format").equals("pcm");
  JSONArray msg=question();api.attach(msg,new MediaApi.FileData("图.jpg",new byte[]{1,2,3}),"解读");
  assert msg.getJSONObject(0).getJSONArray("content").getJSONObject(0).getJSONObject("image_url").getString("url").equals("data:image/jpeg;base64,AQID");
  msg=question();api.attach(msg,new MediaApi.FileData("文档.md","测试".getBytes("UTF-8")),"问题");
  assert msg.toString().contains("测试");
  AgentTest.Connection pdf=new AgentTest.Connection(200,"{\"id\":\"file-api-test\"}"),cleanup=new AgentTest.Connection(200,"{}");
  api=new MediaApi(new Deep(path->path.equals("/files")?pdf:cleanup),"test");
  msg=question();api.attach(msg,new MediaApi.FileData("demo.pdf",new byte[]{1}),"解读");
  assert msg.toString().contains("file-api-test")&&pdf.post.toString("UTF-8").indexOf("purpose")<pdf.post.toString("UTF-8").indexOf("filename");
  assert api.cleanup()&&cleanup.getRequestMethod().equals("DELETE");
  try{MediaApi.read(new ByteArrayInputStream(pcm),10);throw new AssertionError();}catch(Deep.Failure expected){}
  System.out.println("ASR, TTS, output invariants, tool switching, images, text, file cleanup OK");
 }
}
