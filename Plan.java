package studio.rice.whale;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Plan {
 static final String HELP="点头摸摸，点围裙选饭、水、洗澡、玩球、看病或睡觉，可以把物品拖给我。我能记住相处的经历，自己学习、做作品。发“暂停自主生活”停止后台模型调用，发“恢复自主生活”继续。你也可以让我写个网页在浏览器里打开。发“我的作品”查看编号，“打开网页 1”或“查看笔记 2”可离线查看。\n"+"说“上岛十分钟”可请求系统实时活动显示倒计时。能否上岛由系统决定，不会用悬浮窗模拟。说“系统岛状态”查看支持情况。说“开启自动避让”，切换应用时我会在边上探头，可以拖回来。手动“贴边”保留鲸尾。“暂时隐藏”能让开画面，点桌面图标或常驻通知恢复。\n"+
  "试试“联网查杭州天气，同时看手机状态，十分钟后提醒我喝水”。提醒在我运行时有效，休眠可能延迟。说“任务列表”“查看任务 1”“停止任务 1”“取消提醒”管理任务。\n"+
  "我能列出、搜索、打开桌面应用，授权页面导航后可尝试移除指定应用的最近任务卡片，不能强停进程。点＋可提取文档正文，制作 Word、Excel，运行 JavaScript。还能用 PTC 同时读几份作品，汇总或比较。说“我的作品”“导出作品 1”“查看源码 2”。我能打开设置、搜地图、调音量、启动系统计时器。说“打开时钟”看闹钟，“设个闹钟”进入系统界面，时间由你选择并保存。\n"+
  "说“自我说明”“配置状态”“撤销上次配置”“PTC状态”“MCP列表”“开启屏幕操作”查看和管理能力。开启无障碍后可说“回桌面”“向下翻页”“点击发现”。还可以发附件、查记录、调音色，或说“模型列表”“自动思考”“给我日志”。我不会自行付款、发消息或删除数据。";
 static final String TYPES="status|battery|network|storage|memory|volume|time|web|write|remind|app|map|timer|alarm";
 final String kind,text;final int seconds;
 Plan(String k,String t,int s){kind=k;text=t;seconds=s;}
 boolean foreground(){return kind.matches("app|map|timer|alarm");}
 String title(){
  switch(kind){
   case "web":return "搜索 "+text;
   case "document":return "处理文档";
   case "script":return "编程与运行";
   case "page":return "制作网页 "+text;
   case "revise":return "改版网页 "+text;
   case "list":return "整理作品";
   case "read":return "查看笔记";
   case "preview":return "预览网页";
   case "write":return "撰写 "+text;
   case "remind":return "提醒 "+text;
   case "test":return "语音自检";
   default:return "设备操作";
  }
 }
 static JSONObject schema()throws JSONException{
  JSONObject props=new JSONObject()
   .put("kind",new JSONObject().put("type","string").put("enum",new JSONArray(Arrays.asList(TYPES.split("\\|")))))
   .put("text",new JSONObject().put("type","string").put("description","具体任务、地点、提醒内容或用户说的应用名。app只填名称，例如时钟或微信。无则空字符串"))
   .put("evidence",new JSONObject().put("type","string").put("description","逐字摘录本轮要求执行这一项的原话，保留对象、时间与否定词。无需固定口令。"))
   .put("seconds",new JSONObject().put("type","integer").put("description","提醒或系统计时的秒数，其他填0"));
  JSONObject item=new JSONObject().put("type","object").put("properties",props).put("required",new JSONArray().put("kind").put("text").put("seconds"));
  JSONObject fn=new JSONObject().put("name","dispatch").put("description","用户本轮明确要求操作才调用，询问能力、举例、否定和反馈问题时不调用。最多4项，仅一个前台动作。status手机概况，battery电池，network网络，storage存储，memory运行内存，volume查询媒体音量，time时间，web联网搜索，write后台写作，remind相对时间提醒，map地图搜索，timer系统计时器，app打开应用、系统设置或查看闹钟。明确说打开它时可用紧邻上一轮用户唯一提到的应用名。alarm仅打开新建闹钟界面，由用户选择时间并保存。桌宠移动和上岛不属于此工具。")
   .put("parameters",new JSONObject().put("type","object").put("properties",new JSONObject().put("jobs",new JSONObject().put("type","array").put("items",item))).put("required",new JSONArray().put("jobs")));
  return new JSONObject().put("type","function").put("function",fn);
 }
 static final class Invalid extends IllegalArgumentException{
  Invalid(String message){super(message);}
 }
 static List<Plan> parse(JSONObject args,String q){return parse(args,q,null);}
 static List<Plan> parse(JSONObject args,String q,String recentUser){
  if(q==null||q.trim().isEmpty())throw new Invalid("没有收到你的要求，请再说一次。");
  JSONArray a=args==null?null:args.optJSONArray("jobs");
  if(a==null||a.length()==0)throw new Invalid("你想先办哪件事？");
  if(a.length()>4)throw new Invalid("一次最多安排四项任务，请分两次说。");
  List<Plan> out=new ArrayList<>();int front=0;
  for(int i=0;i<a.length();i++){
   JSONObject job=a.optJSONObject(i);
   if(job==null)throw new Invalid("第"+(i+1)+"项任务格式不完整，请单独说这项任务。");
   String k=job.optString("kind","");
   if(!k.matches(TYPES))throw new Invalid("我现在还没有能完成这项操作的工具。");
   String t=job.opt("text") instanceof String?job.optString("text").trim():"";
   if(t.length()>500)throw new Invalid("第"+(i+1)+"项内容太长，请缩短到500字以内。");
   String evidence=job.optString("evidence","").trim();
   boolean grounded=evidence.length()>=4&&q.contains(evidence)
    &&!q.matches("(?s).*(?:别|停止|取消|请勿|不必|不用|不要|不许|不需要|没让|不想|禁止|举例|比如|示例|只是问|能否|能不能|会不会|之前|刚才|为什么|失败).*");
   int s=0;
   if(k.matches("timer|remind")){
    double duration=job.optDouble("seconds",0);
    if(!(duration>=1&&duration<=86400&&duration==(int)duration))throw new Invalid("请给出1秒到24小时之间的时长，例如“十分钟后提醒我喝水”。");
    s=(int)duration;
   }
   switch(k){
    case "web":
     if(t.isEmpty()||!grounded&&!requested(q,"联网|上网|搜索|搜一下|搜一搜|帮我搜|网上查|网上找|查网页|全网查"))throw new Invalid("你想让我查什么？");
     break;
    case "write":
     if(t.isEmpty()||!grounded&&!requested(q,"后台|同时|并行|一边|顺便"))throw new Invalid("你想让我写什么主题？");
     break;
    case "remind":
     if(t.isEmpty()||!(grounded&&evidence.matches("(?s).*(?:秒|分钟|小时|刻钟|钟头).*"))&&!requested(q,"提醒|叫我|喊我|通知我|提示我"))throw new Invalid("你想多久后收到提醒，提醒什么事？");
     break;
    case "timer":
     if(!requested(q,"倒计时|计时|倒数|定时器")||q.matches("(?s).*(上岛|灵动岛|系统岛|流体云).*"))throw new Invalid("没有启动系统计时器。需要计时可以说“倒计时十分钟”。");
     break;
    case "map":
     if(t.isEmpty()||!q.contains(t)||!requested(q,"地图"))throw new Invalid("你想在地图上找哪个地方？");
     break;
    case "app":case "alarm":
     if(k.equals("alarm"))t="闹钟";
     if(compact(t).matches(REF)&&appRequest(q,"闹钟",recentUser))t="闹钟";
     if(clockName(t)&&alarmRequest(q)){k="alarm";t="";}
     else{
      if(!appRequest(q,t,recentUser)){
       if(clockName(t)&&q.matches("(?is).*(?:闹钟|时钟|闹铃|clock).*"))
        throw new Invalid("我能打开时钟查看闹钟，也能打开新建闹钟界面。你想看已有的，还是新建一个？");
       throw new Invalid("还没有打开应用。你想让我打开哪一个？");
      }
      k="app";
     }
     break;
   }
   Plan p=new Plan(k,t,s);
   if(p.foreground()&&++front>1)throw new Invalid("一次只能打开一个界面。请先选一个应用、地图、闹钟或计时器。");
   out.add(p);
  }
  return out;
 }
 private static final String CLOCK="(?:(?:手机(?:自带)?|系统(?:自带)?|自带|我的)的?)?(?:闹钟|闹铃|闹表|时钟|钟表|clock|alarmclock|alarm)(?:的?(?:app|应用|软件|界面|页面|列表))?";
 private static final String OPEN="(?:打开|启动|进入|点开|开启|调出来?|拉起|切换到|切到|开|进)";
 private static final Pattern LITERAL=Pattern.compile("(?:打开|启动|进入|点开|调出来?|拉起|切换到|切到|开一?下)(?:一?下)?\\s*(.{1,24})");
 private static final String REF="(?:刚才|刚刚|之前)?(?:说的|提到的)?(?:它|那个|这个|那款|这款)(?:app|应用|软件)?";
 private static final String SEPARATE="[，,、 ]*(?:同时|并行|顺便|以及|然后|[；;]|[，,](?=[0-9一二三四五六七八九十两]+(?:秒钟?|分钟|小时)后))[，,、 ]*";
 private static String compact(String text){
  return text.toLowerCase(Locale.ROOT).replaceAll("\\s","");
 }
 private static boolean requested(String raw,String actions){
  String q=compact(raw);
  // A reminder may contain a negation in its body, e.g. “提醒我不要迟到”.
  return Pattern.compile(actions).matcher(q).find()
   &&!Pattern.compile("(?:不要|别|不许|不用|不准|不想|禁止|无需|不必|请勿|取消|停止|没让|不是让)[^，。！？,!?；;]{0,8}(?:"+actions+")").matcher(q).find();
 }
 static boolean clockName(String name){return compact(name).matches(CLOCK);}
 private static String phrase(String raw){
  if(raw.length()>160)return "";
  return compact(raw).replaceAll("[，,。！!?？～~]","")
   .replaceFirst("^(?:嗯|好吧|好的|好|行|对)?(?:大肥鱼)?(?:那就|那么|那(?!个|款)|就)?(?:请|麻烦)?(?:你)?(?:现在|直接|再)?","")
   .replaceFirst("^(?:(?:能不能|可以|能)?(?:帮我|给我|替我|让我|带我)|我想要?|我要)","")
   .replaceFirst("(?:好吗|好不好|行吗|可以吗|吧|呀|啊|呗|吗|呢)$","");
 }
 private static boolean newAlarm(String raw){
  // Time is only a cue for opening the editor. Never translate it to alarm extras.
  String when="(?:[今明后天早晚每上下中午夜凌晨周末工作日点半刻时分一二三四五六七八九十零两0-9:：]{1,18}的?)?";
  return phrase(raw).matches(when+"(?:帮我|给我)?(?:设置?|定|订|加|新建|创建|来|安排)(?:一?个)?"+when+"(?:系统)?(?:闹钟|闹铃|闹表)");
 }
 private static boolean alarmRequest(String raw){
  for(String part:raw.split(SEPARATE))if(newAlarm(part))return true;
  return false;
 }
 private static boolean appName(String name){
  String t=compact(name);
  return name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} ._+·&-]{0,23}")&&!t.matches(REF+"|什么.*|哪个.*|哪些.*|应用|软件|app|下")
   &&!t.matches(".*(上岛|灵动岛|系统岛|流体云|贴边|隐藏|打开|启动|一下|看看|帮我|给我|然后|顺便|点击|能不能|可以吗|怎么|为什么|比如|失败|是不是|付款|支付(?!宝)|转账|发送|发消息|删除|卸载|密码|解锁).*")
   &&!t.matches(".*(?:吧|吗|呢|呀|啊|呗|之后|以后|好不好|行不行|试试|干什么|做什么)");
 }
 private static String targetPattern(String name){
  String target=clockName(name)?CLOCK:Pattern.quote(compact(name))+"(?:app|应用|软件)?";
  return "(?:桌面上?的?|手机上?的?|那个|这个)?"+target;
 }
 private static boolean launch(String phrase,String name){
  String target=targetPattern(name);
  String tail="(?:一下|看看|看一下|试试|给我看看|让我看看|试一下)?";
  return phrase.matches("(?:"+OPEN+"|去到?|用|试试|(?:去)?看(?:看|一?下)?|查看)(?:一?下|个)?"+target+tail)
    ||phrase.matches("(?:把|将)?"+target+"(?:给我|帮我)?"+OPEN+tail);
 }
 private static boolean mentionsLaunch(String raw,String name){
  // Allow surrounding conversation, but require a nearby verb and the complete
  // target. For instance, “打开微信读书” never authorizes “微信”.
  String text=compact(raw);
  if(text.length()>240||text.matches(".*(别|勿|不(?:要|用|让|想|准|可|能|会|该|需|是|再|许|去|必|打|开)|没(?:让|叫|说|要|有|法|打算)|无法|禁止|取消|例如|演示|示例|如果|假如|是否|能否|如何|什么|哪些|教我|我说|你说|听说|之前|刚才|刚刚|上次|昨天|已经|失败|问题|报错|打不开|打开了|吗[。？?!！]*$|[“”「」]).*"))return false;
  String target=targetPattern(name);
  String begin="(?:^|[，。！？,!?]|把|将|帮我|给我|麻烦你|请你)";
  String end="(?=$|[，。！,!]|看看|看一?下|看一眼|试试|试一?下|给我|让我|就行|就好|谢谢|吧|呀|一下)";
  String before="(?:"+OPEN+"|去看看|切换至|跳转到|调取|唤起|找出)(?:一?下|个)?"+target+end;
  String after=begin+target+"(?:给我|帮我|先|直接)?(?:"+OPEN+"|唤起)"+end;
  return Pattern.compile(before+"|"+after).matcher(text).find();
 }
 private static boolean appRequest(String raw,String name,String recentUser){
  if(!appName(name)||raw.matches("(?s).*(不要|别打开|不用|不许|不想|禁止|取消|举例|比如|怎么|为什么|付款|支付(?!宝)|转账|删除|发消息|发送|卸载|解锁|密码).*"))return false;
  for(String part:raw.split(SEPARATE))if(launch(phrase(part),name))return true;
  if(mentionsLaunch(raw,name))return true;
  if(recentUser==null)return false;
  String q=phrase(raw).replaceFirst("^(?:现在|就|直接|赶快|马上|帮我|给我|请你|先)+","");
  String suffix="(?:给我看看|让我看看|给我看一眼|看看|试试|看一下|试一下)?";
  if(!q.matches("(?:"+OPEN+"(?:一?下)?(?:"+REF+")?|(?:把|将)?"+REF+"(?:"+OPEN+"(?:一下)?)?)"+suffix))return false;
  // A follow-up may refer to one explicit target in the last user utterance only.
  String prev=phrase(recentUser.replaceFirst("[，,。?!？！]+(?:我)?(?:只是|就是|先)?(?:好奇|问问|问一?下|想知道)[呀吗啊。？！?!]*$",""))
   .replaceFirst("^(?:在?(?:我的|这台|这部)?手机上?)?(?:你)?(?:能不能|可不可以|可以|支持|能|会)?(?:帮我|给我)?","")
   .replaceFirst("^打开(?:什么|哪些)(?:app|应用|软件)(?:比如|例如)","");
  return launch(prev,name)||prev.equals(compact(name))||clockName(name)&&(clockName(prev)||newAlarm(prev));
 }
 static int number(String n){
  if(n.matches("[0-9]{1,6}"))return Integer.parseInt(n);
  String digits="零一二三四五六七八九";n=n.replace('两','二');
  if(n.matches("[一二三四五六七八九]?十[一二三四五六七八九]?")){
   int i=n.indexOf('十');return (i==0?1:digits.indexOf(n.charAt(0)))*10+(i+1==n.length()?0:digits.indexOf(n.charAt(i+1)));
  }
  return n.length()==1?digits.indexOf(n):-1;
 }
 static boolean navigation(String label){
  return label.matches("首页|主页|我的|我|发现|通讯录|聊天|消息|微信|朋友|好友|联系人|动态|视频号|收藏|我的收藏|搜索|设置|历史|历史记录|关注|推荐|播放列表|本地|下载管理|浏览|相册|照片|分类|日历|文件|最近|通知|显示与亮度|声音与振动|电池|关于本机|关于手机|应用管理|存储空间|更多设置|系统设置|辅助功能|时钟|闹钟|秒表|计时器");
 }
 static Plan direct(String raw){
  String q=raw.trim().replaceFirst("^(请)?(帮我|给我)?","").replaceFirst("[。！？!?]+$","");
  Matcher m=Pattern.compile("(?:倒计时|计时)?([0-9一二三四五六七八九十两]{1,6})\\s*(秒钟?|分钟|小时)(?:后[，, ]*(?:提醒我?|叫我|喊我)[，, ]*(.+))?").matcher(q);
  if(m.matches()){
   long sec=(long)number(m.group(1))*(m.group(2).equals("小时")?3600:m.group(2).equals("分钟")?60:1);
   if(sec>0&&sec<=86400&&(m.group(3)!=null||q.contains("计时")))return new Plan(m.group(3)==null?"timer":"remind",m.group(3)==null?"":m.group(3),(int)sec);
  }
  if(q.matches("网络状态|网络"))return new Plan("network","",0);
  if(q.matches("存储空间|剩余空间"))return new Plan("storage","",0);
  if(q.matches("内存|运行内存"))return new Plan("memory","",0);
  if(q.matches("媒体音量|音量"))return new Plan("volume","",0);
  if(q.matches("几点了|现在几点|时间"))return new Plan("time","",0);
  if(q.matches("手机状态|设备状态|手机概况|看手机状态|检查手机状态"))return new Plan("status","",0);
  if(q.matches("电量|电池状态|还剩多少电|手机电量"))return new Plan("battery","",0);
  if(q.equals("语音自检"))return new Plan("test","",0);
  if(q.matches("(?s)(联网|上网查|搜索|搜一下|网上查).+"))return new Plan("web",q,0);
  if(q.matches("后台.+"))return new Plan("write",q.substring(2),0);
  if(newAlarm(q))return new Plan("alarm","",0);
  Matcher open=LITERAL.matcher(q);
  if(open.matches()&&appName(open.group(1).trim()))return new Plan("app",open.group(1).trim(),0);
  if(launch(phrase(q),"闹钟"))return new Plan("app","闹钟",0);
  if(q.matches("地图搜(?:索)?.+"))return new Plan("map",q.replaceFirst("^地图搜索?",""),0);
  if(q.matches("媒体音量(调到|设为)?[0-9]{1,3}%?"))return new Plan("setVolume","",Integer.parseInt(q.replaceAll("[^0-9]","")));
  return null;
 }
 static List<Plan> local(String q){
  List<Plan> list=new ArrayList<>();int front=0;
  for(String part:q.split(SEPARATE)){
   Plan p=direct(part);
   if(p==null||p.foreground()&&++front>1||list.size()>=4)return null;
   list.add(p);
  }
  return list.isEmpty()?null:list;
 }
}
