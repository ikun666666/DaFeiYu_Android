package studio.rice.whale;
import org.json.*;

public class PlanTest {
 static JSONObject jobs(String kind,String text)throws Exception{
  JSONObject item=new JSONObject().put("kind",kind).put("text",text).put("seconds",0);
  return new JSONObject().put("jobs",new JSONArray().put(item));
 }
 static void rejected(JSONObject jobs,String q,String prev){
  try{Plan.parse(jobs,q,prev);throw new AssertionError("Unexpected dispatch for "+q);}
  catch(Plan.Invalid e){assert e.getMessage()!=null&&!e.getMessage().isEmpty();}
 }
 public static void main(String[] args)throws Exception{
  JSONObject clock=jobs("app","时钟"),wechat=jobs("app","微信"),alarm=jobs("alarm","");
  for(String q:new String[]{"打开闹钟","调出闹铃","打开系统时钟","请打开一下闹表","帮我打开 Clock"}){
   Plan p=Plan.direct(q);
   assert p!=null&&p.kind.equals("app")&&Plan.clockName(p.text):q;
   assert Plan.parse(clock,q).get(0).foreground():q;
  }
  for(String q:new String[]{"我想看看闹铃","带我去时钟应用","把系统闹钟打开吧","我找半天找不到了，你帮忙把时钟调出来给我看一眼"})
   assert Plan.parse(clock,q).get(0).kind.equals("app"):q;
  for(String q:new String[]{"带我去微信","可以帮我进一下微信吗","那你把微信调出来吧","我在忙，麻烦你直接切换到微信，谢谢"})
   assert Plan.parse(wechat,q).get(0).text.equals("微信"):q;
  String example="嗯，那你可以打开什么应用？比如打开闹钟";
  for(String q:new String[]{"帮我打开","就那个","把它打开吧","那就打开一下"})
   assert Plan.parse(clock,q,example).get(0).kind.equals("app"):q;
  String prior="手机上能不能打开时钟",follow="那你帮我把它打开吧";
  assert Plan.parse(clock,follow,prior).get(0).text.equals("时钟");
  assert Plan.clockName(Plan.parse(jobs("app","它"),follow,prior).get(0).text);
  assert Plan.parse(clock,"打开给我看看","那你可以打开什么应用，比如打开闹钟").get(0).kind.equals("app");
  assert Plan.parse(wechat,"打开它","你能打开微信吗").get(0).text.equals("微信");
  for(String prev:new String[]{null,"","打开时钟和微信","不要打开时钟","微信","你可以打开什么应用",
    "手机上能不能打开微信或时钟","手机上不能打开时钟","那你可以打开什么应用，比如打开闹钟和相机"}){
   rejected(clock,"就那个",prev);
   rejected(clock,follow,prev);
   rejected(clock,"打开给我看看",prev);
  }
  rejected(wechat,follow,"手机上能不能打开微信读书");
  rejected(jobs("app","它"),follow,"手机上能不能打开时钟和日历");
  for(String q:new String[]{example,"你可以设置闹钟吗","别打开闹钟","怎么打开时钟","为什么打开闹钟失败了","请勿打开闹铃","随便聊聊","开一下微信","我说的是打开闹钟","上岛十分钟"})
   rejected(clock,q,"打开闹钟");
  for(String q:new String[]{"打开微信读书","进入企业微信","打开微信，帮我转账","没有让你打开微信","如果我打开微信，会发生什么","不要打开微信","打开微信然后删除聊天记录"})
   rejected(wechat,q,null);
  for(String q:new String[]{example,"打开它","打开那个","打开什么应用","打开闹钟后要怎么做","打开微信然后帮我发消息","打开微信看看能做什么","打开灵动岛","你可以设置闹钟吗"})
   assert Plan.local(q)==null:q;
  for(String q:new String[]{"来个闹钟","帮我设个明早七点半的闹钟","给我定一个明天早上7:30的闹铃"}){
   assert Plan.direct(q).kind.equals("alarm"):q;
   Plan p=Plan.parse(alarm,q).get(0);
   assert p.foreground()&&p.kind.equals("alarm")&&p.seconds==0&&p.text.isEmpty():q;
  }
  assert Plan.parse(alarm,"打开闹钟").get(0).kind.equals("app");
  assert Plan.parse(clock,"设个闹钟").get(0).kind.equals("alarm");
  rejected(alarm,"你可以设置闹钟吗",null);
  rejected(alarm,"不要设置闹钟",null);
  rejected(null,"打开时钟",null);
  rejected(new JSONObject().put("jobs",new JSONArray().put("bad")),"打开时钟",null);
  rejected(jobs("timer",""),"计时五分钟",null);
  rejected(jobs("map","西湖"),"不要打开地图搜西湖",null);
  rejected(jobs("web","天气"),"不用联网查天气",null);
  JSONObject reminder=jobs("remind","喝水");
  reminder.getJSONArray("jobs").getJSONObject(0).put("seconds",60);
  rejected(reminder,"别再提醒我喝水",null);
  JSONObject multi=jobs("app","微信");
  multi.getJSONArray("jobs").put(clock.getJSONArray("jobs").getJSONObject(0));
  rejected(multi,"打开微信然后打开时钟",null);
  JSONObject task=jobs("remind","关火");
  task.getJSONArray("jobs").getJSONObject(0).put("seconds",900).put("evidence","一刻钟后催我关火");
  assert Plan.parse(task,"锅里煮着东西，一刻钟后催我关火").get(0).seconds==900;
  rejected(task,"我只是举例，一刻钟后催我关火",null);
  rejected(task,"晚饭吃什么",null);
  System.out.println("App launch, clock UI, follow-ups, refusals and malformed dispatch passed");
 }
}
