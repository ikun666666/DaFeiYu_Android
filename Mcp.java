package studio.rice.whale;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

// One negotiated Streamable HTTP session per tool run, never in chat history.
final class Mcp implements AutoCloseable {
 static final String VERSION="2025-06-18";
 interface Transport{HttpURLConnection open(URL url)throws IOException;}
 final URL endpoint;final String token;
 final Transport transport;
 String sid="",version=VERSION;
 int sequence;
 volatile boolean stopped;
 volatile HttpURLConnection current;
 final Map<String,JSONObject> tools=new LinkedHashMap<>();
 Mcp(String url,String t)throws Exception{this(url,t,u->(HttpURLConnection)u.openConnection());}
 Mcp(String url,String t,Transport tr)throws Exception{
  URI u=new URI(url);
  if(url.length()>1800||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||
    !("https".equals(u.getScheme())||"http".equals(u.getScheme())&&"127.0.0.1".equals(u.getHost())))throw new IOException();
  if(t.length()>3000||t.matches("(?s).*[\\r\\n].*"))throw new IOException();
  endpoint=u.toURL();transport=tr;token=t;
 }
 static boolean grounded(Object value,String q,int depth)throws JSONException{
  if(depth>6)return false;
  if(value instanceof JSONObject){
   JSONObject obj=(JSONObject)value;
   Iterator<String> keys=obj.keys();while(keys.hasNext())if(!grounded(obj.get(keys.next()),q,depth+1))return false;return true;
  }
  if(value instanceof JSONArray){
   JSONArray list=(JSONArray)value;for(int i=0;i<list.length();i++)if(!grounded(list.get(i),q,depth+1))return false;return true;
  }
  return value instanceof Boolean||q.toLowerCase(Locale.ROOT).contains(String.valueOf(value).toLowerCase(Locale.ROOT));
 }
 static boolean safe(JSONObject tool){
  JSONObject a=tool.optJSONObject("annotations");
  String name=tool.optString("name","");
  return name.matches("[a-zA-Z0-9_.-]{1,96}")&&a!=null&&a.optBoolean("readOnlyHint",false)&&!a.optBoolean("destructiveHint",false)
    &&!name.matches("(?i).*(delete|remove|destroy|charge|send|execute|shell|upload|reset|write|publish|transfer|install|payment|purchase|truncate).*");
 }
 void stop(){
  stopped=true;HttpURLConnection h=current;if(h!=null)new Thread(h::disconnect,"cancel-mcp").start();
 }
 private HttpURLConnection open(String method)throws Exception{
  HttpURLConnection h=transport.open(endpoint);current=h;
  h.setInstanceFollowRedirects(false);h.setConnectTimeout(6500);h.setReadTimeout(14000);h.setRequestMethod(method);
  h.setRequestProperty("Accept","application/json, text/event-stream");
  h.setRequestProperty("Content-Type","application/json");
  if(!token.isEmpty())h.setRequestProperty("Authorization","Bearer "+token);
  if(!sid.isEmpty())h.setRequestProperty("Mcp-Session-Id",sid);
  if(sequence>1||!method.equals("POST"))h.setRequestProperty("MCP-Protocol-Version",version);
  return h;
 }
 private JSONObject receive(InputStream in,boolean stream,int id)throws Exception{
  if(!stream)return new JSONObject(new String(MediaApi.read(in,512*1024),StandardCharsets.UTF_8));
  ByteArrayOutputStream line=new ByteArrayOutputStream();StringBuilder msg=new StringBuilder();
  long end=System.nanoTime()+20000000000L;BufferedInputStream read=new BufferedInputStream(in);
  for(int count=0;count<512*1024&&!stopped;count++){
   int b=read.read();if(b<0||System.nanoTime()>end)break;
   if(b=='\r')continue;
   if(b!='\n'){line.write(b);continue;}
   String s=line.toString("UTF-8");line.reset();
   if(s.startsWith("data:"))msg.append(s.substring(5).trim()).append('\n');
   if(!s.isEmpty()||msg.length()==0)continue;
   JSONObject data=new JSONObject(msg.toString());msg.setLength(0);
   if(data.optInt("id",-1)==id&&!data.has("method"))return data;
  }
  throw new IOException();
 }
 JSONObject send(String method,JSONObject params)throws Exception{
  if(stopped)throw new InterruptedIOException();
  boolean notify=method.startsWith("notifications/");int id=++sequence;
  JSONObject payload=new JSONObject().put("jsonrpc","2.0").put("method",method).put("params",params);
  if(!notify)payload.put("id",id);
  byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);
  HttpURLConnection h=open("POST");
  try{
   h.setDoOutput(true);h.setFixedLengthStreamingMode(bytes.length);
   if(stopped)throw new InterruptedIOException();
   try(OutputStream out=h.getOutputStream()){out.write(bytes);}
   int code=h.getResponseCode();
   if(code<200||code>=300)throw new Deep.Failure("MCP 服务返回 HTTP "+code+"，请检查服务地址和授权。");
   if(notify)return new JSONObject();
   String s=h.getHeaderField("Mcp-Session-Id");
   if(method.equals("initialize")&&s!=null&&s.matches("[!-~]{1,256}"))sid=s;
   try(InputStream in=h.getInputStream()){
    JSONObject res=receive(in,String.valueOf(h.getContentType()).startsWith("text/event-stream"),id);
    if(!"2.0".equals(res.optString("jsonrpc"))||res.optInt("id",-1)!=id||res.has("error"))throw new Deep.Failure("MCP 未返回对应工具的有效结果。");
    return res.getJSONObject("result");
   }
  }finally{current=null;h.disconnect();}
 }
 void init()throws Exception{
  JSONObject info=new JSONObject().put("name","dafeiyu").put("version","0.19");
  JSONObject init=send("initialize",new JSONObject().put("protocolVersion",VERSION).put("capabilities",new JSONObject()).put("clientInfo",info));
  version=init.optString("protocolVersion","");
  if(!version.matches("2025-03-26|2025-06-18|2025-11-25"))throw new Deep.Failure("MCP 协议版本不兼容。");
  send("notifications/initialized",new JSONObject());
  JSONObject params=new JSONObject();
  for(int i=0;i<6;i++){
   JSONObject response=send("tools/list",params);JSONArray items=response.getJSONArray("tools");
   for(int j=0;j<items.length()&&tools.size()<128;j++){
    JSONObject tool=items.getJSONObject(j);
    if(safe(tool)&&tool.optJSONObject("inputSchema")!=null)tools.put(tool.getString("name"),tool);
   }
   String cursor=response.optString("nextCursor","");
   if(cursor.isEmpty()||tools.size()>=128)return;
   params.put("cursor",cursor);
  }
 }
 String call(String name,JSONObject args)throws Exception{
  if(!tools.containsKey(name)||args.toString().length()>4000||!Report.safe(args.toString()).equals(args.toString()))
   throw new Deep.Failure("未找到获准的只读工具，或参数可能含私密内容。");
  JSONObject r=send("tools/call",new JSONObject().put("name",name).put("arguments",args));
  if(r.optBoolean("isError"))throw new Deep.Failure("MCP 工具报告执行失败。");
  if(r.has("structuredContent"))return Recall.cut(r.get("structuredContent").toString(),6000);
  JSONArray a=r.getJSONArray("content");StringBuilder s=new StringBuilder();
  for(int i=0;i<a.length()&&s.length()<6000;i++){
   JSONObject item=a.getJSONObject(i);
   if("text".equals(item.optString("type")))s.append(item.optString("text")).append('\n');
  }
  if(s.length()==0)throw new Deep.Failure("MCP 工具没有可读的文本结果。");
  return Recall.cut(s.toString(),6000);
 }
 public void close(){
  if(stopped||sid.isEmpty())return;
  try{HttpURLConnection h=open("DELETE");try{h.setReadTimeout(2500);h.getResponseCode();}finally{h.disconnect();current=null;}}catch(Exception ignored){}
 }
 static JSONObject schema(String services)throws JSONException{
  JSONObject fields=new JSONObject().put("server",new JSONObject().put("type","string"))
    .put("tool",new JSONObject().put("type","string"))
    .put("arguments",new JSONObject().put("type","object").put("description","仅传用户本轮指定的公开参数，禁止传历史、设备、凭据、附件、位置或个人信息"));
  return Intentions.actionSchema("mcp","已连接的外部只读工具 "+services+"。仅本轮明确委托查询时使用。先 describe 查输入，再 call 调用。", "describe|call",fields);
 }
}
