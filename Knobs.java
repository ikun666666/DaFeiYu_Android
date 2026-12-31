package studio.rice.whale;
import java.util.*;
import org.json.*;

// One description drives validation, introspection and model routing.
final class Knobs {
 enum Key{
  size("桌宠大小",88,320,142,"dp"),
  nap("闲置睡眠",0,86400,0,"秒，0表示按身体作息"),
  interval("待机动作间隔",3,180,9,"秒，随机上下浮动"),
  previewMs("落点预览",90,800,115,"毫秒"),
  planTimeout("看图超时",3,25,10,"秒"),
  reroute("重定位次数",0,4,2,"次"),
  ptc("PTC并发",0,4,3,"路，0表示关闭"),
  repair("修正代码次数",0,3,2,"次");
  final String label,unit;final int min,max,initial;
  Key(String l,int a,int b,int i,String u){label=l;min=a;max=b;initial=i;unit=u;}
  boolean allows(int n){return min<=n&&n<=max&&(this!=nap||n==0||n>=5);}
 }
 static JSONObject schema()throws JSONException{
  JSONArray ids=new JSONArray();StringBuilder info=new StringBuilder();
  for(Key k:Key.values()){ids.put(k.name());info.append(k.name()).append("=").append(k.label).append(k.min).append("-").append(k.max).append(k.unit).append("，");}
  JSONObject fields=new JSONObject().put("key",new JSONObject().put("type","string").put("enum",ids))
    .put("value",new JSONObject().put("type","integer"));
  return Intentions.actionSchema("self","了解设计、能力边界、权限和实际配置用 inspect。主人要求调整时 set 单项，undo 撤销上次配置，reset 恢复参数默认值。"+info+"升级请主人发检查更新包，系统安装需主人确认。","inspect|set|undo|reset",fields);
 }
}
