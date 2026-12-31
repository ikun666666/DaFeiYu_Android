package studio.rice.whale;
import org.json.*;
public class ReportTest {
 public static void main(String[] args)throws Exception{
  for(String s:new String[]{"给我日志","大肥鱼，把日志发给我。","请导出运行日志","给我一份日志","给我日志吧","导出日志"})assert Report.request(s)==1:s;
  for(String s:new String[]{"给我日志和聊天记录","给我日志，带上聊天记录。","导出日志含对话","把日志和聊天记录一起给我","给我日志，包括我和你的对话"})assert Report.request(s)==2:s;
  for(String s:new String[]{"不要给我日志","怎么导出日志","给我分析日志","我觉得你的日志有问题","清除日志"})assert Report.request(s)==0:s;
  assert Report.safe("sk-abcd1234").equals("[已隐藏]");
  assert !Report.safe("密码是abc").contains("abc");
  assert !Report.safe("abc@site.com").contains("@");
  assert !Report.safe("我的电话13812345678").contains("138");
  for(String q:new String[]{"上岛","上岛，灵动岛","灵动岛","去灵动岛","大肥鱼，请你上岛吧","上档","进灵动岛里面去"})assert Berth.command(q,10,100,400,true)==3:q;
  for(String q:new String[]{"大肥鱼，请你贴边一下","靠边去","贴到屏幕边缘去","贴边","铁边"})assert Berth.command(q,10,100,400,true)==1:q;
  assert Berth.command("上档",10,100,400,false)==0;
  assert !Report.canDock("为什么不能上岛")&&!Report.canDock("不要贴边");
  assert Report.canDock("你能躲到灵动岛里让我看看吗");
  AgentTest.Connection conn=new AgentTest.Connection(200,AgentTest.action("dock_pet","move","{\"position\":\"top\"}")+"data: [DONE]\n");
  Deep d=new Deep(path->conn);d.dispatch=d.dockEnabled=true;
  d.answer("demo",new JSONArray(),new Recall("q",-1,"自动"),null,t->{});
  assert Report.mode(d.dockPosition,10,100,400)==3;
  assert conn.body().getJSONArray("tools").toString().contains("dock_pet");
  System.out.println("Log requests, redaction, voice aliases and model docking passed");
 }
}
