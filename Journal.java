package studio.rice.whale;

import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

// Private, bounded autobiographical memory. No entry point from notes(), export
// or the visitor conversation. Entries are observations, never executable jobs.
final class Journal {
 private final SharedPreferences disk;
 private final ArrayDeque<String> events=new ArrayDeque<>();
 private String reflection;
 Journal(SharedPreferences disk){
  this.disk=disk;reflection=disk.getString("reflection","");
  for(String e:disk.getString("events","").split("\n"))if(!e.isEmpty())events.addLast(e);
 }
 void add(String what){
  String line=Report.time(System.currentTimeMillis()).substring(5,16)+" "+Recall.cut(what.replace('\n',' '),120);
  if(!events.isEmpty()&&events.getLast().equals(line))return;
  events.addLast(line);
  while(events.size()>96)events.removeFirst();
  disk.edit().putString("events",String.join("\n",events)).apply();
 }
 void reflect(String notes){
  if(notes.isEmpty())return;
  reflection=Recall.cut(Report.safe(notes),480);
  disk.edit().putString("reflection",reflection).apply();
 }
 void forgetConversation(){
  reflection="";
  disk.edit().remove("reflection").apply();
 }
 String recall(String q,int limit){
  Set<String> terms=Recall.grams(q);
  ArrayList<String> all=new ArrayList<>(events);
  // A few recent observations plus matching older episodes in time order.
  TreeSet<Integer> ids=new TreeSet<>();
  for(int i=all.size()-1;i>=0&&ids.size()<limit;i--)
   if(ids.size()<limit/2||!Collections.disjoint(terms,Recall.grams(all.get(i).substring(11))))ids.add(i);
  JSONArray result=new JSONArray();
  for(int id:ids)result.put(all.get(id));
  return "按先后顺序的经历 "+result+"。整理后的自我记忆 "+JSONObject.quote(reflection)+
    (events.isEmpty()?"":"。截至这一刻最后发生的真实生活事件是「"+events.getLast()+"」。若旧聊天记录和它有出入，以这一条为准。");
 }
}
