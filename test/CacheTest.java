package studio.rice.whale;

import java.io.*;
import java.util.*;
import org.json.*;

public class CacheTest {
 static String content(JSONArray a,int i)throws Exception{return a.getJSONObject(i).getString("content");}
 static BufferedReader event(String s){return new BufferedReader(new StringReader(s));}
 static void prefixAndHistory()throws Exception{
  Recall first=new Recall("记得以前的事情吗",-1,"自动");
  first.rank("旧书",List.of("旧书在橱柜里"));
  first.live=new String[]{" 正在喝水。\n主人本轮消息\n这句是旧资料。"};
  first.active="flash low";
  for(int i=23;i>=0;i--)assert first.add("前文"+i,"答复"+i);
  assert !first.add("超出","上限");
  String q="记得以前的事情吗";
  JSONArray a=first.assemble(q,"温柔",true);
  Recall next=new Recall("你好",-1,"省电");next.active="flash off";next.live=new String[]{" 开始吃饭。"};
  JSONArray b=next.assemble("你好","温柔",false);
  assert a.length()==50&&b.length()==2;
  assert content(a,0).equals(content(b,0))&&!content(a,0).contains("饮水");
  assert !content(a,0).contains("旧书在橱柜里")&&!content(a,0).contains("flash low");
  for(int i=0;i<24;i++)assert content(a,2*i+1).equals("前文"+i)&&content(a,2*i+2).equals("答复"+i);
  String last=content(a,49);
  assert last.contains("旧书在橱柜里")&&last.contains("正在喝水")&&last.contains("flash low");
  assert last.endsWith("\n主人本轮消息\n"+q)&&last.split("\n主人本轮消息\n",-1).length==2;
  assert content(b,1).contains("开始吃饭")&&!b.toString().contains("正在喝水");
  assert !content(b,0).equals(content(next.assemble("你好","好奇",true),0));
  String one=new Output("text","tide").schema().toString();
  assert one.equals(new Output("voice","stella").schema().toString());
  assert Catalog.schema(new LinkedHashSet<>(List.of("X","Y"))).toString().equals(
   Catalog.schema(new LinkedHashSet<>(List.of("Y","X"))).toString());
  MediaApi file=new MediaApi(new Deep(),"test");
  file.attach(a,new MediaApi.FileData("文件.txt","正文".getBytes("UTF-8")),last);
  assert a.getJSONObject(49).getJSONArray("content").getJSONObject(1).getString("text").equals(last);
 }
 static void freshness(){
  Recall r=new Recall("你好",-1,"自动");
  ContextSegment c=new ContextSegment(r,1);c.updated=1000;c.end=1;
  c.append("问");c.append("答");
  assert c.fits(r,1,1001);
  assert !c.fits(r,4,1001)&&!c.fits(r,1,999)&&!c.fits(r,1,1000+ContextSegment.MAX_AGE);
  c.end=3;assert !c.fits(r,3,1001);
  c.end=1;r.cap=1;assert !c.fits(r,1,1001);
 }
 static void accounting()throws Exception{
  Deep d=new Deep();
  String text=AgentTest.delta(new JSONObject().put("content","小鱼"));
  String usage="data: {\"usage\":{\"prompt_tokens\":100,\"completion_tokens\":10,\"total_tokens\":110,\"prompt_cache_hit_tokens\":80,\"prompt_cache_miss_tokens\":20}}\n\n";
  String end="data: [DONE]\n";
  d.decode(event(text+usage+usage+end),x->{});
  assert d.firstContentAt>0&&d.tokens==110&&d.usage.hit==80&&d.usage.miss==20;
  d.decode(event(text+"data: {\"usage\":{\"prompt_tokens\":300,\"prompt_cache_hit_tokens\":0,\"prompt_cache_miss_tokens\":300,\"total_tokens\":305,\"completion_tokens\":5}}\n"+end),x->{});
  assert d.tokens==415&&d.usage.calls==2&&d.usage.measured==2&&d.usage.input==400;
  assert d.usage.output==15&&Deep.Usage.rate(d.usage.hit,d.usage.miss).equals("20.00%");
  d.decode(event(text+"data: {\"usage\":{\"total_tokens\":42}}\n"+end),x->{});
  d.decode(event(text+end),x->{});
  d.usage.add(new JSONObject("{\"prompt_tokens\":50,\"prompt_cache_hit_tokens\":40,\"prompt_cache_miss_tokens\":40}"));
  assert d.usage.calls==5&&d.usage.measured==2&&d.usage.hit==80&&d.usage.miss==320&&d.tokens==457;
  assert Deep.Usage.rate(0,0).equals("暂无数据");
  AgentTest.Connection broken=new AgentTest.Connection(200,text);
  try{new Deep(path->broken).stream("test",new JSONArray(),200,false,x->{});throw new AssertionError();}
  catch(IOException good){assert broken.closed&&broken.done;}
 }
 public static void main(String[] args)throws Exception{
  prefixAndHistory();freshness();accounting();
  System.out.println("Stable prefix, current evidence, 24-turn history, attachment, usage coverage, retry aggregation and stream cleanup passed");
 }
}
