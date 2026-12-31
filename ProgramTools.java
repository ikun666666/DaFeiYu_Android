package studio.rice.whale;
import org.json.*;
import java.util.*;
import java.util.regex.*;

// The phone owns the allowlist. Ordinary JS works/attachments are not granted
// this port. Only a fresh, owner-initiated model turn can request one.
final class ProgramTools {
 static void prepare(Talk c,Deep d,String q,int epoch,int skip,boolean auto)throws Exception{
  int width=c.controls.get(Knobs.Key.ptc);
  if(width==0||c.hands.guest||c.hands.locked())return;
  final Deep.External remote=d.extension;
  final boolean recent=q.matches("(?is).*(?:最近|最新|上几|上次|前几|刚才|所有|全部|各个|这些|我的|现有).{0,9}(?:作品|草稿|脚本|文件|文档|表格|笔记|网页).*");
  final Set<Integer> allowed=new HashSet<>();
  boolean references=q.matches("(?s).*(?:#|作品|脚本|文档|文件|表格|网页).*");
  Matcher ids=Pattern.compile("(?:#|作品|脚本|文档|文件|表格|网页|、|，|,|和|与)\\s*#?([0-9]{1,9})(?![0-9])").matcher(q);
  while(references&&ids.find())allowed.add(Integer.parseInt(ids.group(1)));
  final boolean library=recent||!allowed.isEmpty()||q.contains("作品");
  Ptc.Alive active=()->!c.dead&&c.serial==epoch&&!d.stopped&&!c.hands.guest&&!c.hands.locked();
  Ptc.Source source=(tool,a)->{
   if(!active.ok())throw new InterruptedException();
   switch(tool){
   case "titles":
    if(library)return c.diary.indexOfWorks(12);break;
   case "work":{
    int id=a.getInt("id");
    if(id<1||!library)break;
    if(!allowed.contains(id)){
     if(!recent)break;
     JSONArray recentWorks=c.diary.indexOfWorks(12);
     boolean found=false;
     for(int i=0;i<recentWorks.length();i++)if(recentWorks.getJSONObject(i).getInt("id")==id){found=true;break;}
     if(!found)break;
    }
    Workspace.Work work=c.diary.work(id,"");
    if(work==null||work.body.length()>40000)break;
    return work.body;
   }
   case "recall":{
    String word=a.getString("keyword").trim();
    if(!auto||word.isEmpty()||word.length()>48)break;
    return new JSONArray(c.diary.recall(word,8,skip));
   }
   case "mcp":
    if(remote!=null&&a.has("server")&&a.has("tool")&&a.optJSONObject("arguments")!=null)
     return remote.query(a.put("action","call"));
    break;
   }
   throw new IllegalArgumentException();
  };
  d.ptc=new Ptc((code,port)->ScriptService.execute(c.pet,code,port),source,active,width);
  d.saveResult=(format,body)->{
   if(!format.matches("docx|xlsx")||!format.equals(Workspace.outputType(q))||!active.ok())
    throw new Deep.Failure("请明确指定要保存的 Word 或 Excel 文件。");
   long id=c.diary.publish("组合查询 · "+q,format,Office.checked(body));
   return "已把组合查询结果保存为 "+format+" 作品 #"+id+"。说“导出作品 "+id+"”可另存。";
  };
 }
}
