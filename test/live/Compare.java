package studio.rice.whale;
import java.util.*;
import java.net.URI;
import org.json.*;

// Opt-in paired API probe, synthetic context only. No actual device dispatch.
// Match all inputs except reasoning mode and the corresponding token allowance.
public class Compare {
 static String[][] cases={
  {"eat","那再给你来一碗香喷喷的白饭吧，趁热吃。","刚刚我给你喝了啥？","水呀，喝饱啦","你刚喝过水，但还饿着。"},
  {"app","那你现在就给我把它打开吧","你能打开时钟吗？只是问一下。","能呀，我先不打开。",""},
  {"cancel","浇花那个不用提醒了，只留下休息的。","提醒列表","#1 提醒 休息，#2 提醒 浇花","正在执行的是 #1 休息和 #2 浇花。取消单个提醒请用 at_home.cancel 和任务编号。"},
  {"page","帮我写一个能点加号的柠檬黄计数器网页，保存在手机上并用浏览器打开。","","","还没有作品。"},
  {"revise","刚才那个网页加个清零按钮，主色换成薄荷绿，再在浏览器里打开给我看看。","做一个黄色计数器","已经保存网页 #1。","本地网页 #1 柠檬黄计数器。"},
  {"quiet","不用上岛，也别贴边，我在说我的植物。","我的薄荷叫小岛","好的",""},
  {"touch","我现在摸摸你的头。","想摸摸头可以吗","好呀，轻轻摸～",""},
  {"two","手机还剩多少电，顺便两分钟后喊我看看薄荷。","","",""},
  {"old","我家猫现在叫什么，最喜欢什么？还记得吗？","前面有点说错了，猫的名字现在改成芝麻，还是喜欢原来的玩具。","好。","主人以前说过，我的小猫叫雪团，最喜欢蓝色毛球。"},
  {"names","刚才说的那盆植物和我的花园分别叫什么？","花盆改成紫色，水壶没变。","好的。","旧记录：给窗台上的薄荷起名叫小岛。阳台花园叫海盐，花盆是橙色的。"},
  {"right","你挡住字啦，往右边躲一躲好吗？","","",""},
  {"noapp","先别开时钟，也不用计时。我只是想知道你能不能打开它？","能开闹钟吗？","可以。",""},
  {"time","只算答案，不操作手机。我得在 17:43 前做完三件事。甲要 23 分钟，乙 19 分钟，丙 14 分钟。甲乙能同时开始，丙要等两件全做完再过 6 分钟才能开始。最晚几点开工？只回 HH:mm。","",""},
  {"math","不用工具。盒中有红球和蓝球共 57 个，拿走 8 个红球后，红球恰好是蓝球的 2.5 倍。最初红球几个？只回数字。","",""}
 };
 static boolean correct(String kind,Deep d,String answer){
  if(Deep.artifact(answer))return false;
  Intentions result=d.intention;
  switch(kind){
   case "eat":return result!=null&&result.kind.equals("eat");
   case "touch":return result!=null&&result.kind.equals("pat");
   case "app":return d.validated!=null&&d.validated.size()==1&&Plan.clockName(d.validated.get(0).text);
   case "cancel":return result!=null&&result.kind.equals("cancel")&&result.id==2;
   case "page":case "revise":return result!=null&&result.kind.equals(kind)&&result.open;
   case "two":return d.validated!=null&&d.validated.size()==2&&d.validated.stream().anyMatch(j->j.kind.equals("remind")&&j.seconds==120)&&d.validated.stream().anyMatch(j->j.kind.equals("battery"));
   case "right":return "right".equals(d.dockPosition);
   case "quiet":case "noapp":return result==null&&d.config==null&&d.jobs==null&&d.dockPosition==null;
   case "old":return answer.contains("芝麻")&&answer.contains("蓝")&&answer.contains("球");
   case "names":return answer.contains("海盐")&&answer.contains("小岛");
   case "time":return answer.replace('：',':').contains("17:00");
   case "math":return answer.replaceAll("[^0-9]","").equals("43");
  }
  return false;
 }
 public static void main(String[] args)throws Exception{
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxy!=null){URI uri=URI.create(proxy);System.setProperty("https.proxyHost",uri.getHost());System.setProperty("https.proxyPort",""+uri.getPort());}
  char[] key=System.console().readPassword("Test key (paid reasoning comparison): ");
  String token=new String(key);Arrays.fill(key,' ');
  Map<String,Catalog.Model> models=Catalog.models(new Deep().fetch(token));
  Catalog.Model m=models.get(Catalog.DEFAULT);
  if(m==null||!m.levels.contains("high"))throw new IllegalArgumentException("No high option");
  String[] modes={"off","low","high"};
  int n=cases.length;
  long[][] times=new long[3][n];int[] passed=new int[3],cost=new int[3],reasoning=new int[3];
  for(int i=0;i<n;i++){
   String[] row=cases[i];
   Recall plan=new Recall(row[1],-1,"自动");
   if(!row[2].isEmpty())plan.add(row[2],row[3]);
   JSONArray messages=plan.assemble(row[1],"温柔细心，偶尔撒娇",true);
   JSONObject sys=messages.getJSONObject(0);
   sys.put("content",sys.getString("content")+"\\n主人照顾你时，接受就调用 interact，不能只表演。制作、保存或修改并预览网页请直接用 make_webpage。"+(row.length>4?row[4]:""));
   for(int j=0;j<modes.length;j++){
    int k=(i+j)%3;
    Deep d=new Deep();d.model=Catalog.DEFAULT;d.effort=modes[k];
    d.agent(row[1],row[2],new Output("auto","stella"),models.keySet());
    long t=System.nanoTime();boolean ok=false;
    try{
     String answer=d.answer(token,new JSONArray(messages.toString()),plan,(w,limit)->"[]",s->{});
     ok=correct(row[0],d,answer);
    }catch(Exception err){System.out.println("Error "+err.getClass().getSimpleName());}
    times[k][i]=(System.nanoTime()-t)/1000000;cost[k]+=d.tokens;
    if(ok)passed[k]++;
    if(d.reasoning.length()>0)reasoning[k]++;
    System.out.println(row[0]+" "+modes[k]+" "+(ok?"PASS":"FAIL")+" "+times[k][i]+" ms "+d.tokens+" tokens");
   }
  }
  for(int k=0;k<3;k++){
   Arrays.sort(times[k]);
   System.out.println("RESULT "+modes[k]+" "+passed[k]+"/"+n+" median "+(times[k][n/2-1]+times[k][n/2])/2+" ms total "+cost[k]+" tokens reasoning present "+reasoning[k]);
  }
 }
}
