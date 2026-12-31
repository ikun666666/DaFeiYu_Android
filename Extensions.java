package studio.rice.whale;
import java.util.*;
import java.util.regex.*;
import org.json.*;

// URLs and bearer credentials live only in the encrypted vault. Only tool names
// and schemas can be offered to the model; ordinary turns do not contact servers.
final class Extensions {
 final Talk c;
 final android.content.SharedPreferences index;
 Extensions(Talk chat){c=chat;index=c.pet.getSharedPreferences("mcp-services",0);}
 String catalog(){
  List<String> rows=new ArrayList<>();for(String server:new TreeSet<>(index.getAll().keySet()))
   rows.add(server+" ["+index.getString(server,"")+"]");
  return String.join("\n",rows);
 }
 static final String NAME="([\\p{L}0-9_-]{1,28})";
 boolean command(String raw,boolean spoken){
  String q=raw.trim();
  if(!q.matches("(?is).*(?:MCP|Bearer\\s+).*"))return false;
  if(c.hands.locked()||c.hands.guest){c.say("请主人解锁后管理 MCP。");return true;}
  if(q.matches("(?i)(?:我的|查看|已连接的?)?MCP(?:列表|工具|服务|状态|配置|服务列表)?")){
   String available=catalog();
   c.say((available.isEmpty()?"还没有连接的 MCP。":"只读工具\n"+available)+"\n打字“连接 MCP 名称 https://服务地址/mcp”，按需追加 Bearer 和专用令牌。仅连接可信服务，查询参数交给该服务，工具结果发送给 DeepSeek。说“刷新 MCP 名称”或“断开 MCP 名称”。");return true;
  }
  Matcher add=Pattern.compile("(?i)(?:连接|添加|接入)\\s*MCP\\s+"+NAME+"\\s+(https?://\\S+)(?:\\s+Bearer\\s+(\\S+))?").matcher(q);
  Matcher other=Pattern.compile("(?i)(刷新|更新|断开|移除)\\s*MCP\\s*"+NAME).matcher(q);
  boolean create=add.matches();
  if(!create&&!other.matches()){
   if(q.matches("(?is).*(https?://|Bearer\\s+|token|令牌|密钥|连接\\s*MCP|添加\\s*MCP).*")){
    c.say("配置没有发送。请打字“连接 MCP 名称 https://地址/mcp”，仅使用该服务的专用凭据。");return true;
   }return false;
  }
  String name=create?add.group(1):other.group(2),item="mcp."+name;
  if(spoken||create&&index.contains(name)){c.say("请打字设置。已有同名服务请先断开，或换一个名字。");return true;}
  if(!create&&other.group(1).matches("断开|移除")){
   c.vault.remove(item);index.edit().remove(name).apply();c.say("已断开 "+name+"，本机的连接凭据已移除。");return true;
  }
  String address=create?add.group(2):"",bearer=create&&add.group(3)!=null?add.group(3):"";
  if(index.getAll().size()>=8&&create){c.say("最多同时保留 8 个服务。");return true;}
  int epoch=c.serial;c.waiting=true;c.say("正在协商 MCP 协议和查询只读工具…");
  c.net.execute(()->{
   try{
    JSONObject auth=create?new JSONObject().put("url",address).put("token",bearer):new JSONObject(c.vault.read(item));
    try(Mcp remote=connect(auth)){
     remote.init();if(epoch!=c.serial)return;
     String tools=String.join("、",remote.tools.keySet());
     if(create)c.vault.save(item,auth.toString());
     if(epoch!=c.serial){if(create)c.vault.remove(item);return;}
     index.edit().putString(name,Recall.cut(tools,600)).apply();
     c.main.post(()->{if(c.serial==epoch){c.waiting=false;c.say("已连接 "+name+"。"+(tools.isEmpty()?"未发现声明只读且非破坏性的工具。":"可用工具 "+tools));}});
    }
   }catch(Exception e){c.fail(epoch,e instanceof Deep.Failure?e.getMessage():"连接失败。请检查 HTTPS 地址、凭据和 Streamable HTTP 支持。");}
  });
  return true;
 }
 Mcp connect(JSONObject auth)throws Exception{return new Mcp(auth.getString("url"),auth.getString("token"));}
 void prepare(Deep d,String q){
  String names=catalog();
  if(names.isEmpty())return;
  d.services=names;
  d.extension=(arg)->{
   String name=arg.getString("server"),tool=arg.optString("tool","");
   if(!index.contains(name)||c.dead||c.hands.locked()||c.hands.guest||d.stopped)throw new Deep.Failure("该 MCP 服务当前不可用。");
   Mcp remote=connect(new JSONObject(c.vault.read("mcp."+name)));
   try(Mcp connected=remote){
    d.external.add(remote);
    if(d.stopped)throw new java.io.IOException();
    remote.init();
    if(d.stopped||!index.contains(name))throw new java.io.IOException();
    if("describe".equals(arg.optString("action"))){
     JSONArray a=new JSONArray();
     for(JSONObject t:remote.tools.values())if(tool.isEmpty()||tool.equals(t.optString("name"))){
      a.put(new JSONObject().put("name",t.getString("name")).put("description",Recall.cut(t.optString("description"),240)).put("inputSchema",t.getJSONObject("inputSchema")));
      if(a.length()>16)break;
     }
     return Recall.cut(a.toString(),6400);
    }
    if(!"call".equals(arg.optString("action"))||!Arrays.asList(index.getString(name,"").split("、")).contains(tool))throw new Deep.Failure("工具清单发生变化，请刷新 MCP。");
    JSONObject params=arg.optJSONObject("arguments");if(params==null)params=new JSONObject();
    if(!Mcp.grounded(params,q,0))throw new Deep.Failure("外部查询只接受你这次提供的参数。");
    return remote.call(tool,params);
   }finally{d.external.remove(remote);}
  };
 }
}
