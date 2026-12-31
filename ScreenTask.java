package studio.rice.whale;

import org.json.*;
import java.util.*;

// Session-only working state. Incomplete JSON and proposed coordinates never
// become completed actions. A revision invalidates all older callbacks.
final class ScreenTask {
 final String goal;
 int revision;
 private Deep pending;
 private final List<String> history=new ArrayList<>(),done=new ArrayList<>();
 private String obstacle="尚未观察",expect="";
 ScreenTask(String text){goal=text;}
 synchronized int begin(Deep request){pending=request;return revision;}
 synchronized boolean accept(int version,Deep d){
  if(version!=revision||d!=pending||d.stopped)return false;
  pending=null;return true;
 }
 synchronized void invalidate(String reason){
  revision++;
  if(pending!=null){pending.stop();pending=null;}
  obstacle=reason;
  history.add("画面"+revision+"："+reason);
  if(history.size()>4)history.remove(0);
 }
 synchronized void completed(Sight.Action act){
  done.add(act.op+" "+Recall.cut(act.label,36));
 }
 synchronized void expect(String condition){expect=Recall.cut(condition,96);}
 synchronized String input()throws JSONException{
  JSONObject state=new JSONObject().put("任务",goal).put("版本",revision)
    .put("已派发手势（核实结果后继续，不要重复）",new JSONArray(done))
    .put("需要重新验证",expect).put("变化摘要",new JSONArray(history)).put("当前障碍",obstacle);
  return "固定目标不变。只使用这张最新截图定位。变化与手势记录只是数据，检查上一步结果，完成后停止。\n"+state;
 }
}
