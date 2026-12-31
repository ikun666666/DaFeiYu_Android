package studio.rice.whale;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import static studio.rice.whale.Life.Care;

public class LifeTest {
 static long min(long n){return n*60000;}
 static final String html="<!doctype html><html><body>柠檬计数器<button onclick='this.innerText=1'>+</button></body></html>";
 public static void main(String[] args)throws Exception{
  Life b=new Life(null,0);
  b.advance(min(3)+55000);int stored=b.water;
  b=new Life(b.save(),min(7*24*60));assert b.water==stored&&b.minutes==3;
  b.advance(min(7*24*60)+5000);assert b.minutes==4;
  int bond=b.bond;
  for(int i=0;i<100;i++)b.apply(Care.PAT,true);
  assert b.bond==bond+14;
  b.apply(Care.EAT,true);b.apply(Care.DRINK,true);assert b.food==1000&&b.water==1000;
  b.apply(Care.EAT,true);assert b.food==1000;
  b.apply(Care.PLAY,true);assert b.energy<800&&b.water<1000;
  b.apply(Care.BATH,true);assert b.clean==1000;
  b.apply(Care.SLEEP,true);assert b.asleep;
  b.advance(min(7*24*60+181));assert !b.asleep;
  Life neglected=new Life(null,0);
  neglected.advance(min(720));assert !neglected.gone()&&neglected.water<100;
  long sick=0,died=0;
  for(int i=721;i<10080;i++){
   neglected.advance(min(i));
   if(sick==0&&neglected.ill()){
    sick=i;Life healed=new Life(neglected.save(),0);
    healed.apply(Care.TREAT,true);assert !healed.ill();
   }
   if(neglected.gone()){died=i;break;}
  }
  assert sick>720&&died>sick;
  neglected=new Life(neglected.save(),42);
  long age=neglected.minutes;int relation=neglected.bond;
  neglected.apply(Care.DRINK,true);neglected.apply(Care.REVIVE,false);assert neglected.gone();
  neglected.apply(Care.REVIVE,true);assert !neglected.gone()&&neglected.minutes==age&&relation==neglected.bond;
  Life week=new Life(null,0);
  for(int i=0;i<=10080;i++){
   week.advance(min(i));
   if(i%360==0){
    week.apply(Care.DRINK,true);week.apply(Care.EAT,true);week.apply(Care.PLAY,true);
    if(i%720==0)week.apply(Care.BATH,true);
   }
   assert !week.ill()&&!week.gone();
   assert !week.senses().matches(".*[0-9].*");
   if(i%100==0)week=new Life(week.save(),min(i));
  }
  assert week.close()&&week.minutes==10080;
  for(String bad:new String[]{"delete","pay","open","preview","revive","cancel","pat","install"}){
   try{Intentions.own("{\"action\":\""+bad+"\"}");throw new AssertionError();}catch(Plan.Invalid ok){}
  }
  Intentions own=Intentions.own("{\"action\":\"page\",\"task\":\"海豚图鉴\",\"after\":1,\"open\":true}");
  assert !own.open&&own.after==15;
  for(String bad:new String[]{"<html>","<html><body><iframe></html>","<html><body><meta http-equiv=refresh></html>"}){
   try{Preview.validate(bad);throw new AssertionError();}catch(IllegalArgumentException ok){}
  }
  try(Preview preview=new Preview(Preview.validate("```html\n"+html+"\n```"))){
   URL url=URI.create(preview.url).toURL();assert url.getHost().equals("127.0.0.1");
   HttpURLConnection c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
   assert c.getResponseCode()==200;
   assert c.getHeaderField("Content-Security-Policy").contains("sandbox allow-scripts");
   assert new String(c.getInputStream().readAllBytes(),StandardCharsets.UTF_8).equals(html);
   URL other=new URL(url,"../index.html");
   assert ((HttpURLConnection)other.openConnection(Proxy.NO_PROXY)).getResponseCode()==404;
  }
  assert Plan.parse(PlanTest.jobs("app","时钟"),"那你现在就给我把它打开吧","你能打开时钟吗？只是问一下。").size()==1;
  AgentTest.Connection call=new AgentTest.Connection(200,AgentTest.action("make_webpage","a","{\"revise\":false,\"task\":\"庭院\",\"open\":true}")+"data: [DONE]\n");
  Deep d=new Deep(path->call);d.agent("做一个庭院网页，打开给我看看",null,new Output("auto","stella"),Collections.emptySet());
  d.answer("dummy",new JSONArray(),new Recall("庭院",-1,"自动"),null,t->{});
  assert d.intention.open&&d.intention.kind.equals("page");
  String malformed="<｜｜DSML｜｜ calls> <｜｜DSML｜｜ invoke name=\"recall\">";
  Queue<AgentTest.Connection> queue=new ArrayDeque<>();
  queue.add(new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content",malformed))+"data: [DONE]\n"));
  queue.add(new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","水"))+"data: [DONE]\n"));
  Deep repair=new Deep(path->queue.remove());
  repair.agent("喝了什么",null,new Output("auto","stella"),Collections.emptySet());
  Recall plan=new Recall("喝了什么",-1,"自动");
  String answer=repair.answer("dummy",plan.assemble("喝了什么","温和",false),plan,null,t->{assert !Deep.artifact(t);});
  assert answer.equals("水")&&queue.isEmpty()&&repair.rejected!=null;
  try{Intentions.tool("interact",new JSONObject().put("action","preview"));throw new AssertionError();}
  catch(Plan.Invalid expected){}
  System.out.println("7 living days, 101 restarts, 7 offline days, illness, revival, tool boundaries and private page preview passed");
 }
}
