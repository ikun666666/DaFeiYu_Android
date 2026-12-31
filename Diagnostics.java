package studio.rice.whale;
import android.content.*;
import android.os.Build;
import android.database.Cursor;
import java.util.*;

final class Diagnostics {
 final Talk chat;
 final SharedPreferences prefs;
 final ArrayDeque<String> events=new ArrayDeque<>();
 Diagnostics(Talk c){
  chat=c;prefs=c.pet.getSharedPreferences("diagnostics",0);
  for(String line:prefs.getString("events","").split("\n"))if(!line.isEmpty())events.add(line);
  event("启动");
 }
 // Only fixed event labels and operational metadata go into this bounded log.
 synchronized void event(String label){
  events.add(Report.time(System.currentTimeMillis())+" #"+chat.serial+" "+label);
  while(events.size()>200)events.removeFirst();
  prefs.edit().putString("events",String.join("\n",events)).apply();
 }
 synchronized void clear(){events.clear();prefs.edit().clear().apply();}
 synchronized String snapshot(boolean conversations){
  Pet p=chat.pet;
  return "大肥鱼 0.19 · "+Report.time(System.currentTimeMillis())+
   "\n设备 "+Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT+
   "\n画面 "+p.w+"×"+p.h+" · 桌宠 "+p.side+"dp · "+p.dock.island.permissions()+
   "\n"+chat.choices.status()+" · 输出 "+chat.preferences().mode+"\n"+chat.cacheToday()+chat.cacheBreakdown()+
   "\n"+(conversations?"包含最近已保存的对话。转发前请检查私人内容。":"仅诊断事件，不含聊天正文。")+
   "\n\n最近操作（本地时间，# 为请求序号）\n"+String.join("\n",events)+"\n";
 }
 String export(boolean conversations){
  StringBuilder b=new StringBuilder(snapshot(conversations));
  if(!conversations)return b.toString();
  b.append("\n最近 30 轮已保存的对话和操作（不含访客聊天和附件原件）\n");
  try(Cursor cur=chat.diary.getReadableDatabase().rawQuery("SELECT stamp,prompt,answer FROM (SELECT * FROM chat ORDER BY id DESC LIMIT 30) ORDER BY id",null)){
   if(cur.getCount()==0)b.append("尚无记录。\n");
   while(cur.moveToNext())b.append("\n").append(Report.time(cur.getLong(0))).append("\n你 · ")
    .append(Report.safe(cur.getString(1))).append("\n大肥鱼 · ").append(Report.safe(cur.getString(2))).append("\n");
  }
  return b.toString();
 }
 void offer(boolean conversations){
  chat.hands.endCall();chat.hide();
  chat.say(conversations?"含最近 30 轮已保存的对话，请检查后再分享。":"仅导出操作日志。需要聊天内容可说“给我日志，带上聊天记录”。");
  try{chat.pet.startActivity(new Intent(chat.pet,Access.class).putExtra("export",true).putExtra("conversations",conversations).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
  catch(RuntimeException e){chat.say("请允许后台弹窗，再说“给我日志”。");}
 }
}
