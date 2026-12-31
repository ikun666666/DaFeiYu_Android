package studio.rice.whale;
import java.util.*;
import org.json.*;

public class ActionTest {
 static AgentTest.Connection action(String tool,String args)throws Exception{
  return new AgentTest.Connection(200,AgentTest.action(tool,"call-01",args)+"data: [DONE]\n");
 }
 static Deep route(Queue<AgentTest.Connection> queue,String request,String previous)throws Exception{
  Deep d=new Deep(path->queue.remove());
  d.agent(request,previous,new Output("auto","stella"),Collections.singleton("deepseek-flash"));
  Recall r=new Recall(request,-1,"自动");
  d.answer("demo",r.assemble(request,"随和",true),r,null,x->{});
  assert queue.isEmpty();
  return d;
 }
 public static void main(String[] args)throws Exception{
  Queue<AgentTest.Connection> queue=new ArrayDeque<>();
  AgentTest.Connection one=action("dispatch","{\"jobs\":[{\"kind\":\"app\",\"text\":\"隐藏\"}]}");
  AgentTest.Connection two=action("dock_pet","{\"position\":\"hide\"}");
  queue.add(one);queue.add(two);
  Deep repaired=route(queue,"能先让我看完整张图吗，你消失一会儿",null);
  assert repaired.validated==null&&repaired.jobs==null&&repaired.rejected!=null&&repaired.clarification==null;
  assert "hide".equals(repaired.dockPosition);
  assert one.body().getJSONArray("tools").toString().contains("dock_pet");
  JSONArray conversation=two.body().getJSONArray("messages");
  assert conversation.length()==4;
  assert conversation.getJSONObject(2).getJSONArray("tool_calls").getJSONObject(0).getString("id").equals("call-01");
  assert conversation.getJSONObject(3).getString("tool_call_id").equals("call-01");
  assert conversation.getJSONObject(3).getString("content").contains("没有执行");
  queue.add(action("dispatch","{\"jobs\":[{\"kind\":\"app\",\"text\":\"时钟\"}]}"));
  Deep follow=route(queue,"把它打开吧","你能打开闹钟吗");
  assert follow.validated.size()==1&&follow.validated.get(0).kind.equals("app");
  queue.add(action("dock_pet","{\"position\":\"top\",\"seconds\":120}"));
  Deep timed=route(queue,"去那儿待两分钟","你能申请上岛吗");
  assert timed.dockSeconds==120&&"top".equals(timed.dockPosition);
  queue.add(action("dispatch","{"));
  queue.add(action("dock_pet","{\"position\":\"top\",\"seconds\":1000000}"));
  Deep no=route(queue,"试着处理一下",null);
  assert no.validated==null&&no.dockPosition==null&&no.clarification!=null;
  queue.add(action("dock_pet","{\"position\":\"edge\"}"));
  queue.add(action("dock_pet","{\"position\":\"edge\"}"));
  assert route(queue,"别贴边，我只是问问",null).dockPosition==null;
  queue.add(new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","我帮你去申请那个岛啦"))+"data: [DONE]\n"));
  queue.add(action("dock_pet","{\"position\":\"top\",\"seconds\":30}"));
  Deep retry=route(queue,"到岛上待半分钟",null);
  assert retry.dockSeconds==30&&retry.rejected!=null;
  System.out.println("Semantic tool routing, one bounded repair, contextual app, timed live request and negation passed");
 }
}
