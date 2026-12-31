package studio.rice.whale;
import org.json.*;
import java.util.*;
import java.io.*;
import java.util.regex.*;

final class Choices {
 final Talk c;
 volatile Map<String,Catalog.Model> models=Collections.emptyMap();
 final Deep refresh=new Deep();
 Choices(Talk chat){
  c=chat;
  try{models=Catalog.models(c.settings.getString("models",""));}catch(Exception ignored){}
  try{Output.voices=Catalog.voices(c.settings.getString("voices",""));}catch(Exception e){Output.voices=Output.defaults();}
  check();
  c.main.postDelayed(daily,86400000L);
 }
 final Runnable daily=new Runnable(){
  public void run(){if(!c.dead){check();c.main.postDelayed(this,86400000L);}}
 };
 void close(){c.main.removeCallbacks(daily);refresh.stop();}
 String selected(){return c.settings.getString("model",Catalog.DEFAULT);}
 String level(){return c.settings.getString("effort","auto");}
 String status(){
  String preference=level();
  if(preference.equals("auto")){
   String regular=client("",false).effort;
   String code=client("",false,true).effort;
   preference="自动（日常 "+regular+"，做网页 "+code+"）";
  }
  return "模型 "+selected()+"，思考 "+preference+"，音色 "+c.preferences().voice;
 }
 void check(){
  if(!c.vault.configured()||System.currentTimeMillis()-c.settings.getLong("checked",0)<86400000)return;
  c.net.execute(()->{
   try{updateModels(refresh);updateVoices(refresh);c.settings.edit().putLong("checked",System.currentTimeMillis()).apply();}
   catch(Exception ignored){}
  });
 }
 void updateModels(Deep d)throws Exception{
  String raw=d.fetch(c.vault.read());Map<String,Catalog.Model> result=Catalog.models(raw);
  if(!d.stopped){models=result;c.settings.edit().putString("models",raw).apply();}
 }
 void updateVoices(Deep d)throws Exception{
  String raw=d.fetch(null);Map<String,String> result=Catalog.voices(raw);
  if(!d.stopped){Output.voices=result;c.settings.edit().putString("voices",raw).apply();}
 }
 Deep client(String q,boolean image){return client(q,image,false);}
 Deep client(String q,boolean image,boolean coding){
  Deep d=new Deep();boolean save=c.settings.getString("mode","自动").equals("省电");
  d.model=Catalog.route(models,selected(),q,save,image);
  Catalog.Model m=models.get(d.model);
  d.effort=Catalog.effort(m,d.model,level(),q,save,coding);
  if(m!=null)d.maxOutput=m.output;
  return d;
 }
 String list(boolean voice){
  StringBuilder b=new StringBuilder(status());
  if(voice){
   for(Map.Entry<String,String> e:Output.voices.entrySet())b.append("\n").append(e.getValue()).append(" · ").append(e.getKey());
   return b+"\n说“试听”或“换成”加音色名。";
  }
  for(Catalog.Model m:models.values())b.append("\n\n").append(m.describe());
  return b+"\n说“切换模型”加ID或名称，也可说“模型自动”。上限不等于实际用量。";
 }
 String sound(String name){
  for(Map.Entry<String,String> e:Output.voices.entrySet())
   if(name.equalsIgnoreCase(e.getKey())||name.equals(e.getValue()))return e.getKey();
  return null;
 }
 void preview(String id){
  if(!c.vault.configured()){c.say("请先设置密钥。");return;}
  c.respond("你好，我是大肥鱼。这是"+Output.voices.get(id)+"的声音，今天想和我聊点什么？",new Output("both",id),true);
 }
 void setVoice(Output prefs,String answer,boolean spoken){
  if(prefs.voice.equals(c.preferences().voice)){c.respond(answer,prefs,spoken);return;}
  if(!c.vault.configured()){c.say("请先设置密钥。");return;}
  int n=c.serial;Deep d=new Deep();c.call=d;c.waiting=true;c.say("正在验证新音色…");
  c.net.execute(()->{
   try{
    new MediaApi(d,c.vault.read()).speak("你好",prefs.voice,in->{if(MediaApi.read(in,1000000).length<1024)throw new IOException();});
    c.main.post(()->{if(n==c.serial){c.call=null;c.waiting=false;c.respond(answer,prefs,spoken);}});
   }catch(Exception e){c.fail(n,"音色试用失败，保留原音色。");}
  });
 }
 boolean command(String q,boolean spoken){
  String t=Output.normalize(q).replaceFirst("^(请|帮我|请帮我)","");
  boolean voices=t.matches("(你|现在|目前)?(都)?(有|有哪些|都有|支持|支持哪些|有什么|有多少|有多少种|有几种|哪几种|可用|刷新|查询|查看|更新|查一下|查查)?音色(可选|列表|选择|有哪些)?|你有哪些音色可以选|有哪些新音色|音色更新");
  boolean listing=t.matches("(你|现在|当前)?(有|有哪些|支持哪些|支持|有什么|有几种|可用|刷新|查询|查看|更新|查一下|查查)?模型(列表|能力|参数|有哪些|信息|上限)?|当前模型|思考档位|支持的模型|有哪些新模型");
  if(t.matches("模型状态|思考状态|当前思考强度")){c.respond(status(),c.preferences(),spoken);return true;}
  Matcher voice=Pattern.compile("(?:把音色)?(试听|试试音色|换成|切换到|音色换成|使用音色|切换音色|音色设为|音色)([一-龥a-z0-9_-]{1,64})").matcher(t);
  if(!voices&&voice.matches()){
   String id=sound(voice.group(2));
   if(id!=null){
    if(t.startsWith("试听")||t.startsWith("试试"))preview(id);
    else{Output out=c.preferences();out.change(out.mode,id,true);setVoice(out,"记住啦！"+out.describe(),spoken);}
    return true;
   }
   if(t.startsWith("试听")||t.contains("音色")||t.matches("换成(贝壳|白浪)"))voices=true;
  }
  Matcher model=Pattern.compile("(?:把)?(?:模型(?:切换到|切换为|换成|改成|设为|设置为|选择|用)?|切换模型(?:到|为)?|使用模型|换模型|换成)([a-z0-9./_-]+|自动)").matcher(t);
  Matcher thinking=Pattern.compile("(?:把)?(?:思考强度|思考模式|思考|推理强度)(?:调到|改成|设置为|设为|改为)?(自动|关闭|低|高|最大|最高|[a-z0-9_-]+)").matcher(t);
  String want=model.matches()?model.group(1):t.matches("自动选择模型|模型自动选择|你自己选模型|自动模型")?"自动":null;
  String effort=thinking.matches()?thinking.group(1):t.matches("关闭思考|关闭深度思考|快速回答")?"关闭":t.matches("自动思考|思考强度自动")?"自动":t.matches("开启深度思考|开启思考")?"高":null;
  if(!voices&&!listing&&want==null&&effort==null)return false;
  if("自动".equals(effort)||"关闭".equals(effort)){
   c.settings.edit().putString("effort",effort.equals("自动")?"auto":"off").apply();c.say(status());return true;
  }
  if(!voices&&!c.vault.configured()){c.say("请先设置密钥。");return true;}
  final boolean audio=voices;
  int n=c.serial;Deep d=new Deep();c.call=d;c.waiting=true;c.say(audio?"正在核对官方音色…":"正在查询可用模型…");
  c.net.execute(()->{
   try{
    if(audio)updateVoices(d);else updateModels(d);
    if(d.stopped)return;
    if(audio||listing){reply(n,list(audio),spoken);return;}
    String chosen=want==null?selected():want.equals("自动")?"auto":Catalog.match(models,want);
    if(chosen==null||chosen.isEmpty()){reply(n,"没有唯一匹配的模型。"+list(false),spoken);return;}
    String strength=effort==null?level():effort.equals("低")?"low":effort.equals("高")?"high":effort.matches("最大|最高")?"max":effort;
    Set<String> targets=new LinkedHashSet<>();
    if(chosen.equals("auto")){
     targets.add(Catalog.route(models,chosen,"你好",false,false));
     targets.add(Catalog.route(models,chosen,"详细分析",false,false));
    }else targets.add(chosen);
    for(String id:targets){
     Catalog.Model m=models.get(id);
     if(m==null||!strength.equals("auto")&&!m.levels.contains(strength)){
      reply(n,"该组合不支持，原设置不变。"+list(false),spoken);return;
     }
     if(want==null)continue;
     d.model=id;d.effort="off";d.dispatch=true;
     d.stream(c.vault.read(),new JSONArray().put(Deep.message("user","仅回复 OK")),16,false,x->{});
     if(d.stopped)return;
    }
    c.main.post(()->{
     if(n!=c.serial)return;
     c.countUsage(d);c.call=null;c.waiting=false;
     c.settings.edit().putString("model",chosen).putString("effort",strength).apply();
     c.respond("已更新。"+status()+(chosen.equals("auto")?"。复杂任务优先 Pro，日常优先 Flash，费用可能不同。":""),c.preferences(),spoken);
    });
   }catch(Exception e){
    String why=e instanceof Deep.Failure?e.getMessage():"未能获取或验证，保留原设置。";
    reply(n,why+(audio||listing?"\n上次记录 · "+list(audio):""),spoken);
   }
  });return true;
 }
 void reply(int n,String msg,boolean spoken){
  c.main.post(()->{if(c.serial==n){c.call=null;c.waiting=false;c.respond(msg,c.preferences(),spoken);}});
 }
}
