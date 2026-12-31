package studio.rice.whale;

import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

// Offline dry run of the same 300 questions. Compare the exact wire messages,
// not token estimates. There is no model, network call or claim of a KV hit.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=36)
public class ProjectionTest {
 @Test public void sameHistoryStaysAtFront()throws Exception{
  int reused=0,refChars=0,tailChars=0,largest=0;
  JSONArray prior=null;
  try(Diary d=new Diary(RuntimeEnvironment.getApplication())){
   for(int i=1;i<=300;i++){
    String q=MemoryTest.line(i);
    Recall plan=new Recall(q,-1,"自动");
    plan.active="deepseek-flash，思考 low，模型上下文上限 1048576 tokens";
    plan.live=new String[]{"身体感受 刚安家，和主人还在互相了解。可自主生活，最近一次查询的余额未知。按先后顺序的经历 []。整理后的自我记忆 无。",
      "当前没有待办任务。","最新作品（最多五件）还没有作品。","设备现状 在桌面，未申请灵动岛。","输出 text / tide。本次不朗读。"};
    JSONArray messages=d.context(q,plan,true);
    assertTrue(plan.turns>=Math.min(i-1,plan.limit));
    if(prior!=null&&messages.length()==prior.length()+2){
     for(int j=0;j<prior.length();j++)assertEquals(prior.get(j).toString(),messages.get(j).toString());
     reused++;
    }
    String tail=messages.getJSONObject(messages.length()-1).getString("content");
    assertTrue(tail.endsWith("\n主人本轮消息\n"+q));
    refChars+=plan.references.length();tailChars+=tail.length();
    largest=Math.max(largest,plan.segment.chars);
    d.log(q,"嗯，好的。",plan);prior=messages;
   }
   assertTrue("exact extensions="+reused,reused>=235);
   assertTrue(d.find("豆沙",0).contains("蒲公英"));
   assertTrue(d.find("改名",0).contains("糯米"));
   assertTrue(d.related("我家兔子叫什么").contains("糯米"));
   System.out.println("PROJECTION turns=300 exactExtensions="+reused+"/299 evidenceChars="+refChars+" tailChars="+tailChars+" maxChars="+largest);
  }
 }
}
