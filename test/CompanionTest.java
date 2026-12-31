package studio.rice.whale;
import java.util.*;
import org.json.*;
public class CompanionTest {
 public static void main(String[] args)throws Exception{
  String source="  第一轮，数字3.14要保留。第二段很长很长，需要切分。"+"你".repeat(63)+"🐳"+"好".repeat(82);
  List<Cues.Part> parts=Cues.split(source);assert parts.size()>=4;
  Cues.Clock clock=new Cues.Clock();int frame=0,last=0;
  for(Cues.Part p:parts){
   assert p.from>=last&&p.text.equals(source.substring(p.from,p.to));
   assert !Character.isLowSurrogate(p.text.charAt(0))&&!Character.isHighSurrogate(p.text.charAt(p.text.length()-1));
   clock.mark(frame,p);last=p.to;frame+=24000;
  }
  assert clock.advance(0)==null&&clock.advance(1)==parts.get(0);
  assert clock.advance(24000)==null&&clock.advance(24001)==parts.get(1);
  assert clock.advance(frame)==parts.get(parts.size()-1)&&clock.advance(frame)==null;
  assert Cues.split("。。。").isEmpty();
  Turn t=new Turn();short[] block=new short[640];
  for(int i=0;i<299;i++)assert !t.add(block);assert t.add(block)&&t.active==0;
  t=new Turn();Arrays.fill(block,(short)1100);for(int i=0;i<15;i++)assert !t.add(block);
  Arrays.fill(block,(short)0);for(int i=0;i<23;i++)assert !t.add(block);assert t.add(block);
  assert Turn.similarity(new float[]{1,0},new float[]{2,0})>.99;
  assert Turn.similarity(new float[]{1,0},new float[]{0,2})<.01;
  List<Plan> list=Plan.local("联网查杭州天气，同时看手机状态，十分钟后提醒我喝水");
  assert list.size()==3&&list.get(0).kind.equals("web")&&list.get(1).kind.equals("status")&&list.get(2).seconds==600;
  assert Plan.local("打开相机然后打开日历")==null;
  assert Plan.direct("二十五分钟后提醒我看书").seconds==1500;
  assert Plan.direct("100小时后提醒我看书")==null;
  assert Plan.direct("打开悬浮通知设置").text.equals("悬浮通知设置");
  assert Plan.navigation("发现")&&!Plan.navigation("支付")&&!Plan.navigation("发送")&&!Plan.navigation("删除");
  JSONObject item=new JSONObject().put("kind","app").put("text","微信");
  JSONObject jobs=new JSONObject().put("jobs",new JSONArray().put(item));
  assert Plan.parse(jobs,"请打开微信").size()==1;
  for(String kind:new String[]{"app","delete","web","remind","write","timer","setVolume"}){
   item.put("kind",kind);
   try{Plan.parse(jobs,"早上好");throw new AssertionError();}catch(IllegalArgumentException ok){}
  }
  String end="data: [DONE]\n";
  item.put("kind","battery");
  AgentTest.Connection c=new AgentTest.Connection(200,AgentTest.action("dispatch","id",jobs.toString())+end);
  Deep d=new Deep(path->c);d.dispatch=true;
  d.answer("demo",new JSONArray(),new Recall("电量",-1,"自动"),null,x->{});
  assert d.jobs!=null&&c.body().getJSONArray("tools").length()==1;
  JSONObject cite=new JSONObject().put("url_citation",new JSONObject().put("url","https://example.org").put("title","来源"));
  AgentTest.Connection w=new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","资料").put("annotations",new JSONArray().put(cite)))+end);
  Deep search=new Deep(path->w);search.web=true;
  assert search.stream("demo",new JSONArray(),600,false,x->{}).equals("资料")&&search.searched&&search.sources.size()==1;
  assert w.body().getJSONArray("tools").length()==2;
  System.out.println("Playback cues, endpoint detection, plans, navigation, tool dispatch and citations OK");
 }
}
