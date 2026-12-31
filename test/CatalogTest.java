package studio.rice.whale;
import java.util.*;
import java.nio.file.*;
import org.json.*;
public class CatalogTest {
 public static void main(String[] args)throws Exception{
  String mock="{\"data\":[{\"id\":\"deepseek-flash\",\"effort\":{\"supported_levels\":[\"low\",\"high\"]},\"context_window\":8192,\"max_output_tokens\":1024},{\"id\":\"deepseek-v4-pro\"}]}";
  Map<String,Catalog.Model> list=Catalog.models(mock);
  assert Catalog.route(list,"auto","详细分析",false,false).equals("deepseek-v4-pro");
  assert Catalog.route(list,"auto","详细分析",true,false).equals("deepseek-flash");
  Catalog.Model m=list.get("deepseek-flash");
  assert Catalog.effort(m,"auto","规划",false).equals("low");
  assert Catalog.effort(m,"auto","今天天气",false).equals("low");
  assert Catalog.effort(m,"auto","今天天气",true).equals("off");
  assert Catalog.effort(null,Catalog.DEFAULT,"auto","你好",false,false).equals("low");
  assert Catalog.effort(null,"unknown","auto","你好",false,false).equals("off");
  assert Catalog.effort(m,m.id,"auto","计数器",false,true).equals("high");
  assert Catalog.effort(m,m.id,"off","计数器",false,true).equals("off");
  assert Catalog.effort(m,m.id,"high","你好",true,false).equals("high");
  assert Catalog.effort(m,"auto","写代码",false).equals("high");
  JSONObject change=new JSONObject().put("action","model").put("value","auto");
  assert Catalog.instruction(change,"今天天气")==null;
  assert Catalog.instruction(change,"请帮我自动选择模型").equals("切换模型自动");
  String doc="## 音色\n| `voice_id` | 音色 |\n| `test_2` | 测试，示例 |\n## 其他\n| `bad` | 错误 |";
  Map<String,String> v=Catalog.voices(doc);assert v.size()==1&&v.get("test_2").equals("测试");
  Output.voices=v;Output o=new Output("auto","test_2");assert o.describe().contains("测试");
  assert o.schema().toString().contains("test_2");
  AgentTest.Connection wire=new AgentTest.Connection(200,AgentTest.delta(new JSONObject().put("content","好"))+"data: [DONE]\n");
  Deep d=new Deep(path->wire);d.model="deepseek-v4-pro";d.effort="high";d.dispatch=true;d.modelIds=list.keySet();d.maxOutput=1024;
  Recall r=new Recall("问题",-1,"自动");r.configure(d,m);assert r.cap<1500;
  d.stream("demo",new JSONArray(),600,false,x->{});
  JSONObject body=wire.body();assert body.getString("model").equals(d.model)&&body.getInt("max_tokens")==1024;
  assert body.getString("reasoning_effort").equals("high")&&body.getJSONObject("thinking").getString("type").equals("enabled");
  assert body.getJSONArray("tools").length()==2;
  if(args.length==2){
   System.out.println(Catalog.models(Files.readString(Paths.get(args[0]))).keySet());
   System.out.println(Catalog.voices(Files.readString(Paths.get(args[1]))));
  }
  System.out.println("Model routing, thinking levels, voice updates, limits and configuration OK");
 }
}
