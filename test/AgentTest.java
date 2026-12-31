package studio.rice.whale;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.util.*;
import org.json.*;

public class AgentTest {
 static class Connection extends HttpsURLConnection{
  int status;String text;ByteArrayOutputStream post=new ByteArrayOutputStream();boolean done,closed;
  Connection(int code,String response)throws Exception{super(new URL("https://api.deepseek.com/"));status=code;text=response;}
  public String getCipherSuite(){return "";}
  public java.security.cert.Certificate[] getServerCertificates(){return null;}
  public java.security.cert.Certificate[] getLocalCertificates(){return null;}
  public void connect(){}
  public void disconnect(){done=true;}
  public boolean usingProxy(){return false;}
  public int getResponseCode(){return status;}
  public OutputStream getOutputStream(){return post;}
  public InputStream getInputStream()throws IOException{return new ByteArrayInputStream(text.getBytes("UTF-8")){public void close()throws IOException{closed=true;super.close();}};}
  JSONObject body()throws Exception{return new JSONObject(post.toString("UTF-8"));}
 }
 static String delta(JSONObject piece)throws Exception{
  return "data: "+new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("delta",piece)))+"\n\n";
 }
 static String action(String name,String id,String args)throws Exception{
  JSONObject fn=new JSONObject().put("arguments",args);
  if(name!=null)fn.put("name",name);
  JSONObject item=new JSONObject().put("index",0).put("function",fn);
  if(id!=null)item.put("id",id);
  return delta(new JSONObject().put("tool_calls",new JSONArray().put(item)));
 }
 public static void main(String[] args)throws Exception{
  String question="上次说的奶茶还记得吗";
  Recall p=new Recall(question,-1,"自动");
  assert p.limit>new Recall("你好",-1,"自动").limit;
  assert Recall.number("把上下文改成 16 轮")==16;
  assert Recall.number("上下文自动")==-1;
  assert !new Recall(question,0,"自动").add("a","b");
  assert new Recall(question,-1,"省电").limit<=4;
  assert new Recall("帮我分析",-1,"自动").output>650;
  assert p.add("今天","晴天")&&p.add("昨天","阴天");
  List<String> data=new ArrayList<>();
  for(int i=0;i<40;i++)data.add("兴趣"+i);
  data.add("喜欢奶茶");p.rank(question,data);
  assert p.facts.getString(0).equals("喜欢奶茶");
  JSONArray msg=p.assemble(question,"温柔",true);
  assert msg.getJSONObject(1).getString("content").equals("昨天");
  assert msg.getJSONObject(4).getString("content").equals("晴天");
  String end="data: {\"usage\":{\"total_tokens\":133}}\n\ndata: [DONE]\n";
  Connection a=new Connection(200,action("recall","abc","{\"keyword\":\"奶")+action(null,null,"茶\",\"count\":44}")+end);
  Connection b=new Connection(200,delta(new JSONObject().put("content","你说喜欢少糖。"))+end);
  Queue<Connection> connections=new ArrayDeque<>(Arrays.asList(a,b));
  Deep d=new Deep(path->{assert path.equals("/chat/completions");return connections.remove();});
  String text=d.answer("test",msg,p,(keyword,n)->{assert keyword.equals("奶茶")&&n==12;return "[\"少糖\"]";},x->{});
  assert text.contains("少糖")&&p.expanded&&p.extra==1&&d.tokens==266&&connections.isEmpty();
  assert a.body().has("tools")&&!b.body().has("tools");
  assert b.body().getJSONArray("messages").getJSONObject(7).getString("tool_call_id").equals("abc");
  assert a.closed&&b.closed&&!a.done&&!b.done&&!b.getInstanceFollowRedirects();
  Connection recent=new Connection(200,action("recall","def","{\"keyword\":\"\",\"count\":7}")+end);
  connections.add(recent);connections.add(new Connection(200,delta(new JSONObject().put("content","继续"))+end));
  Deep recentCall=new Deep(path->connections.remove());
  assert recentCall.answer("test",new JSONArray(),p,(k,n)->{assert k.isEmpty()&&n==7;return "[]";},x->{}).equals("继续");
  Connection ask=new Connection(200,action("recall","look","{\"keyword\":\"书\",\"alternatives\":[\"小说\",\"读物\"],\"count\":4}")+end);
  Connection refine=new Connection(200,action("recall","again","{\"keyword\":\"文学\",\"alternatives\":[\"散文\"],\"count\":3}")+end);
  Connection finish=new Connection(200,delta(new JSONObject().put("content","你说读过《海边》。"))+end);
  connections.addAll(Arrays.asList(ask,refine,finish));
  Recall topic=new Recall("以前的读物",-1,"自动");
  Deep reader=new Deep(path->connections.remove());reader.agent("以前的读物",null,new Output("auto","stella"),Collections.emptySet());
  ArrayList<String> requests=new ArrayList<>();
  String answer=reader.answer("test",topic.assemble("以前的读物","温柔",true),topic,(terms,count)->{
   requests.add(terms);return count==4?"[]":"[\"读过散文《海边》\"]";
  },chunk->{});
  assert requests.equals(Arrays.asList("书|小说|读物","文学|散文"))&&answer.contains("海边")&&topic.extra==1;
  assert refine.body().getJSONArray("tools").length()==1;
  assert refine.body().getJSONArray("tools").getJSONObject(0).getJSONObject("function").getString("name").equals("recall");
  assert !finish.body().has("tools")&&!reader.dispatch&&reader.jobs==null&&reader.intention==null;
  connections.add(new Connection(200,action("recall","old","{\"keyword\":\"文件\",\"count\":4}")+end));
  connections.add(new Connection(200,action("dock_pet","spurious","{\"position\":\"edge\"}")+end));
  Deep closed=new Deep(path->connections.remove());closed.agent("之前的文件",null,new Output("auto","stella"),Collections.emptySet());
  try{
   closed.answer("test",topic.assemble("之前的文件","温柔",true),topic,(keywords,count)->"[\"贴边\"]",chunk->{});
   throw new AssertionError();
  }catch(IOException expected){assert closed.dockPosition==null;}
  Connection money=new Connection(200,"{\"is_available\":true,\"balance_infos\":[{\"currency\":\"CNY\",\"total_balance\":\"4.25\"}]}");
  assert new Deep(path->{assert path.equals("/user/balance");return money;}).balance("demo").contains("4.25");
  assert money.done&&money.post.size()==0;
  for(int status:new int[]{401,402,429,500}){
   Connection bad=new Connection(status,"");
   try{new Deep(path->bad).balance("demo");throw new AssertionError();}catch(Deep.Failure f){assert f.getMessage().equals(Deep.error(status));}
   assert bad.done;
  }
  Recall bound=new Recall(question,60,"自动");
  for(int j=0;j<100;j++)bound.add("x".repeat(1800),"y".repeat(5000));
  assert bound.chars<=bound.cap&&bound.turns<=60;
  System.out.println("Auto selection, limits, relevance, tool round trip, usage, balance and errors OK");
 }
}
