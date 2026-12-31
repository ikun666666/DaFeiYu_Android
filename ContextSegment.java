package studio.rice.whale;

import java.util.*;
import org.json.*;

// Ephemeral projection of completed owner turns. Never serialize this into
// chat, logs or a database. The database and index remain authoritative.
final class ContextSegment {
 static final int MAX_CHARS=2300, MAX_TURNS=32;
 static final long MAX_AGE=15*60*1000L;
 final ArrayList<String> pairs=new ArrayList<>();
 final Set<Long> cited=new HashSet<>(),answered=new HashSet<>();
 final String route;
 final long generation;
 long end,updated;
 int chars;
 String[] state=new String[0];
 String facts="",day="";
 ContextSegment(Recall plan,long generation){
  this.generation=generation;route=plan.active+"/"+plan.mode;
 }
 // Start each attempt from an independent copy. An aborted stream, tool
 // retry or concurrent local action must not commit any pending context.
 ContextSegment(ContextSegment from){
  route=from.route;generation=from.generation;end=from.end;
  chars=from.chars;pairs.addAll(from.pairs);cited.addAll(from.cited);
  answered.addAll(from.answered);
  state=from.state;facts=from.facts;day=from.day;
 }
 boolean current(long latest,long now){
  return latest==end&&now>=updated&&now-updated<MAX_AGE&&pairs.size()/2<MAX_TURNS;
 }
 boolean fits(Recall plan,long latest,long now){
  return current(latest,now)&&route.equals(plan.active+"/"+plan.mode)&&
    pairs.size()/2>=Math.min(plan.limit,latest)&&chars<=Math.min(MAX_CHARS,plan.cap);
 }
 static String stamp(long stamp,String today){
  String date=Report.time(stamp);
  return date.startsWith(today)?date.substring(11,16):date.substring(0,16);
 }
 void append(String content){
  pairs.add(content);chars+=content.length();
 }
 void replay(JSONArray out)throws JSONException{
  for(int i=0;i<pairs.size();i++)out.put(Deep.message(i%2==0?"user":"assistant",pairs.get(i)));
 }
 String update(Recall plan,String time,String[] status){
  String date=time.substring(0,10);
  StringBuilder delta=new StringBuilder(day.equals(date)?time.substring(11):time);
  day=date;
  for(int i=0;i<status.length;i++)
   if(i>=state.length||!state[i].equals(status[i]))delta.append("。").append(status[i]);
  state=status;
  String notes=plan.facts.toString();
  if(!facts.equals(notes)){facts=notes;delta.append("。记忆").append(facts);}
  return delta.toString();
 }
}
