package studio.rice.whale;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.*;
import com.sun.net.httpserver.HttpServer;
public class ProtocolTest {
 static void mcp()throws Exception{
  HttpServer fake=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  List<String> order=Collections.synchronizedList(new ArrayList<>());
  fake.createContext("/mcp",exchange->{
   try{
    assert "Bearer dummy".equals(exchange.getRequestHeaders().getFirst("Authorization"));
    if(exchange.getRequestMethod().equals("DELETE")){order.add("end");exchange.sendResponseHeaders(204,-1);return;}
    JSONObject q=new JSONObject(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
    String m=q.getString("method");order.add(m);
    if(!m.equals("initialize")){
     assert exchange.getRequestHeaders().getFirst("Mcp-Session-Id").equals("test-19");
     assert exchange.getRequestHeaders().getFirst("Mcp-Protocol-Version").equals(Mcp.VERSION);
    }
    if(m.equals("notifications/initialized")){assert !q.has("id");exchange.sendResponseHeaders(202,-1);return;}
    JSONObject result=new JSONObject();
    if(m.equals("initialize")){
     result.put("protocolVersion",Mcp.VERSION).put("capabilities",new JSONObject("{tools:{}}"));
     exchange.getResponseHeaders().add("Mcp-Session-Id","test-19");
    }else if(m.equals("tools/list")){
     if(q.getJSONObject("params").has("cursor"))result.put("tools",new JSONArray("[{name:'unsafe',inputSchema:{},annotations:{destructiveHint:true,readOnlyHint:true}}]"));
     else result.put("nextCursor","second").put("tools",new JSONArray("[{name:'temp',inputSchema:{type:'object'},annotations:{readOnlyHint:true}},{name:'write',inputSchema:{}}]"));
    }else{
     assert "temp".equals(q.getJSONObject("params").getString("name"));
     result.put("content",new JSONArray("[{type:'text',text:'22°C'}]"));
    }
    String body=new JSONObject().put("jsonrpc","2.0").put("id",q.getInt("id")).put("result",result).toString();
    boolean sse=m.equals("tools/call");
    if(sse)body=": ready\n\ndata: {\"jsonrpc\":\"2.0\",\"method\":\"notifications/progress\"}\n\nevent: message\ndata: "+body+"\n\n";
    exchange.getResponseHeaders().add("Content-Type",sse?"text/event-stream":"application/json");
    byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);
   }finally{exchange.close();}
  });fake.start();
  final String address="http://127.0.0.1:"+fake.getAddress().getPort()+"/mcp";
  try{
  try(Mcp client=new Mcp(address,"dummy")){
   client.init();assert client.tools.keySet().equals(Set.of("temp"));
   try{client.call("unsafe",new JSONObject());throw new AssertionError();}catch(Deep.Failure expected){}
   assert client.call("temp",new JSONObject()).trim().equals("22°C");
  }
  assert order.equals(List.of("initialize","notifications/initialized","tools/list","tools/list","tools/call","end")):order;
  Ptc external=new Ptc(JavaScript::run,(name,args)->{
   assert name.equals("mcp")&&Mcp.grounded(args.getJSONObject("arguments"),"杭州和成都气温",0);
   try(Mcp client=new Mcp(address,"dummy")){
    client.init();return client.call(args.getString("tool"),args.getJSONObject("arguments"));
   }
  },()->true,2);
  external.requireRemote();
  String temps=external.run("var all=parallel(['杭州','成都'].map(function(x){return ['mcp',{server:'天气',tool:'temp',arguments:{city:x}}];}));console.log(all.map(function(v){return v.trim();}).join('/'));");
  assert temps.equals("22°C/22°C")&&external.calls==2;
  assert Collections.frequency(order,"tools/call")==3&&Collections.frequency(order,"end")==3;
  System.out.println("PTC via two local HTTP MCP sessions and SSE replies: "+temps);
  }finally{fake.stop(0);}
  assert Mcp.grounded(new JSONObject("{city:'杭州'}"),"去查杭州天气",0);
  assert !Mcp.grounded(new JSONObject("{secret:'old data'}"),"看看天气",0);
  for(String s:List.of("http://example.org","http://127.0.0.1@other.com/","ftp://127.0.0.1/")){
   try{new Mcp(s,"");throw new AssertionError(s);}catch(IOException ok){}
  }
  Queue<AgentTest.Connection> calls=new ArrayDeque<>();
  calls.add(ActionTest.action("mcp","{\"action\":\"describe\",\"server\":\"天气\"}"));
  calls.add(ActionTest.action("mcp","{\"action\":\"call\",\"server\":\"天气\",\"tool\":\"temp\"}"));
  AgentTest.Connection finalCall=new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","22度"))+"data: [DONE]\n");
  calls.add(finalCall);
  Deep d=new Deep(path->calls.remove());d.agent("查杭州天气",null,new Output("auto","stella"),Collections.emptySet());
  d.services="天气 [temp]";d.extension=req->req.getString("action").equals("describe")?"temp":"22度";
  assert d.answer("demo",new JSONArray(),new Recall("查天气",-1,"自动"),null,t->{}).equals("22度");
  assert !finalCall.body().has("tools")&&d.exchanges==2;
  System.out.println("Streamable HTTP + SSE and Chinese tool result: "+order+"; model discovery and call confirmed");
 }
 static class Split extends AgentTest.Connection{
  final CountDownLatch partial=new CountDownLatch(1),close=new CountDownLatch(1);
  Split()throws Exception{super(200,AgentTest.delta(new JSONObject().put("content","{\"actions\":[{\"op\":\"tap\",\"x\":400,")));}
  @Override public void disconnect(){close.countDown();}
  @Override public InputStream getInputStream(){
   return new InputStream(){
    final ByteArrayInputStream head=new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    public int read(){throw new UnsupportedOperationException();}
    public int read(byte[] buf,int start,int length)throws IOException{
     if(head.available()>0)return head.read(buf,start,length);
     try{close.await(2,TimeUnit.SECONDS);}catch(InterruptedException ex){throw new IOException(ex);}
     return -1;
    }
   };
  }
 }
 static void interrupt()throws Exception{
  long[] delays=new long[30];
  for(int k=0;k<delays.length;k++){
   ScreenTask task=new ScreenTask("在搜索框输入茶");
   task.completed(Sight.direct("点击 200 400"));task.expect("搜索框可见");
   Split split=new Split();Deep slow=new Deep(path->split);int v=task.begin(slow);
   AtomicBoolean accepted=new AtomicBoolean();
   Thread w=new Thread(()->{try{
    slow.stream("demo",new JSONArray(),256,false,x->split.partial.countDown());
    accepted.set(task.accept(v,slow));
   }catch(Exception ignored){}});
   w.start();assert split.partial.await(2,TimeUnit.SECONDS);
   long start=System.nanoTime();task.invalidate("弹窗遮挡");Deep next=new Deep();
   int revision=task.begin(next);String now=task.input();
   assert revision==v+1&&now.contains("弹窗遮挡")&&now.contains("搜索框可见")&&now.contains("tap")&&!now.contains("400");
   assert split.close.await(600,TimeUnit.MILLISECONDS);delays[k]=System.nanoTime()-start;
   w.join(1500);assert !w.isAlive()&&!accepted.get()&&task.accept(revision,next);
  }
  Arrays.sort(delays);System.out.printf(Locale.ROOT,"30/30 partial streams rejected. Local simulated cancellation-to-resume p50 %.2f ms, p95 %.2f ms%n",delays[14]/1e6,delays[28]/1e6);
 }
 public static void main(String[] args)throws Exception{mcp();interrupt();}
}
