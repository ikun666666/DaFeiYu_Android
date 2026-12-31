package studio.rice.whale;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.json.*;
public class PtcTest {
 static final String JS="var rows=parallel([['work',{id:1}],['work',{id:2}],['work',{id:3}]]);"+
  "assert(rows[0].indexOf('1990')===0);var cents=rows.reduce(function(sum,s){return sum+parseInt(s,10);},0);"+
  "assert(cents===5000);console.log(cents/100);";
 static Ptc runner(int width,AtomicInteger high,boolean fail){
  int[] cents={1990,2010,1000};
  AtomicInteger active=new AtomicInteger();
  return new Ptc(JavaScript::run,(name,a)->{
   int id=a.getInt("id");
   if(fail&&id==2)throw new IllegalArgumentException("fixture failure");
   high.accumulateAndGet(active.incrementAndGet(),Math::max);
   try{Thread.sleep(120);return cents[id-1]+" 机密行"+"资料".repeat(1300);}
   finally{active.decrementAndGet();}
  },()->true,width);
 }
 static void reject(Ptc p,String code)throws Exception{
  try{String s=p.run(code);throw new AssertionError(s);}
  catch(Deep.Failure ok){assert !ok.getMessage().contains("机密行");}
 }
 public static void main(String[] args)throws Exception{
  assert JavaScript.run("console.log(typeof call,typeof parallel,typeof __read)").equals("完成：undefined undefined undefined");
  assert JavaScript.run("console.log('OK')").equals("完成：OK");
  for(int w:new int[]{1,3}){
   long[] samples=new long[5];
   for(int i=0;i<5;i++){
    AtomicInteger high=new AtomicInteger();
    Ptc p=runner(w,high,false);
    String result=p.run(JS);
    assert result.equals("50")&&p.calls==3&&high.get()==w:p.stats();
    samples[i]=p.ms;
   }
   Arrays.sort(samples);
   System.out.println("PTC 3 x 120 ms simulated I/O, width "+w+" p50="+samples[2]+" ms "+Arrays.toString(samples));
  }
  AtomicInteger seen=new AtomicInteger();
  reject(runner(3,seen,true),JS);
  reject(runner(3,seen,false),"call('screen',{x:20});console.log('fake')");
  reject(runner(3,seen,false),"console.log('fake')");
  reject(runner(3,seen,false),"call('work',{id:1});call('mcp',{id:1});");
  reject(new Ptc(JavaScript::run,(t,o)->true,()->true,3),"for(var i=0;i<9;i++)call('titles');console.log('too many')");
  reject(new Ptc(JavaScript::run,(t,o)->true,()->false,3),JS);
  Ptc mcp=new Ptc(JavaScript::run,(name,a)->{
    assert name.equals("mcp");return a.getJSONObject("arguments").getString("city").equals("杭州")?"21":"27";
   },()->true,3);
  String mcpResult=mcp.run("var t=parallel(['杭州','深圳'].map(function(c){return ['mcp',{server:'天气',tool:'temp',arguments:{city:c}}];}));console.log(t[1]-t[0]);");
  assert mcpResult.equals("6");
  String q="比较作品 #1、#2 和 #3，帮我求和";
  String payload=new JSONObject().put("program",JS).toString();
  Queue<AgentTest.Connection> calls=new ArrayDeque<>();
  AgentTest.Connection begin=ActionTest.action("ptc",payload);
  AgentTest.Connection end=new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","共 50 元"))+"data: [DONE]\n");
  calls.add(begin);calls.add(end);
  Deep d=new Deep(path->calls.remove());d.agent(q,null,new Output("auto","stella"),Collections.emptySet());
  d.ptc=runner(3,seen,false);
  Recall r=new Recall(q,-1,"自动");
  assert d.answer("demo",r.assemble(q,"温和",true),r,null,x->{}).equals("共 50 元");
  assert begin.body().getJSONArray("tools").toString().contains("\"ptc\"");
  assert !end.body().has("tools")&&!end.body().toString().contains("机密行");
  JSONArray feedback=end.body().getJSONArray("messages");
  assert feedback.getJSONObject(feedback.length()-1).getString("content").contains("50");
  assert calls.isEmpty()&&d.ptc.calls==3;
  System.out.println(d.ptcReceipt+"; two mock API requests; tool follow-up disabled, raw results absent");
  calls.add(ActionTest.action("ptc",new JSONObject(payload).put("save","xlsx").toString()));
  d=new Deep(path->calls.remove());d.agent(q,null,new Output("auto","stella"),Collections.emptySet());
  d.ptc=runner(3,seen,false);d.saveResult=(fmt,s)->fmt+" "+s;
  assert d.answer("demo",r.assemble(q,"温和",true),r,null,x->{}).equals("xlsx 50");
  assert calls.isEmpty();
  System.out.println("PTC save with one mock API call, deny missing source, mixed data, arbitrary actions, overrun, cancellation OK");
  calls.add(ActionTest.action("mcp","{action:'describe',server:'天气',tool:'temp'}"));
  String program="var rows=parallel(['杭州','深圳'].map(function(city){return ['mcp',{server:'天气',tool:'temp',arguments:{city:city}}];}));console.log(rows[1]-rows[0]);";
  AgentTest.Connection afterDescribe=ActionTest.action("ptc",new JSONObject().put("program",program).toString());
  calls.add(afterDescribe);
  AgentTest.Connection finish=new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","相差6度"))+"data: [DONE]\n");
  calls.add(finish);
  d=new Deep(path->calls.remove());d.agent("比较杭州和深圳的气温",null,new Output("auto","stella"),Collections.emptySet());
  d.services="天气 [temp]";d.extension=a->"{city:string}";
  d.ptc=new Ptc(JavaScript::run,(tool,a)->{
   assert tool.equals("mcp")&&a.getString("server").equals("天气");
   return a.getJSONObject("arguments").getString("city").equals("杭州")?"21":"27";
  },()->true,2);
  assert d.answer("demo",new JSONArray(),r,null,x->{}).equals("相差6度");
  assert afterDescribe.body().getJSONArray("tools").length()==2;
  assert afterDescribe.body().getJSONArray("tools").toString().contains("ptc");
  assert !finish.body().has("tools")&&calls.isEmpty()&&d.ptc.calls==2;
  Ptc remoteOnly=runner(1,seen,false);remoteOnly.requireRemote();reject(remoteOnly,JS);
  System.out.println("Describe -> remote-only parallel PTC -> no tools OK");
 }
}
