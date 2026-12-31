package studio.rice.whale;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;

final class Diary extends SQLiteOpenHelper {
 final String trait;
 Diary(Context c){
  super(c,"diary.db",null,3);
  SharedPreferences p=c.getSharedPreferences("identity",0);
  String[] options={"好奇活泼，喜欢追问有意思的细节","温柔细心，偶尔撒娇","有点贪吃，爱说俏皮话","外冷内热，有点傲娇"};
  trait=p.getString("trait",options[new Random().nextInt(options.length)]);
  p.edit().putString("trait",trait).apply();
 }
 private void projects(SQLiteDatabase db){
  db.execSQL("CREATE TABLE IF NOT EXISTS works(id INTEGER PRIMARY KEY AUTOINCREMENT, stamp INTEGER, title TEXT, kind TEXT, content TEXT)");
 }
 public void onCreate(SQLiteDatabase db){
  projects(db);
  db.execSQL("CREATE TABLE chat(id INTEGER PRIMARY KEY, stamp INTEGER, prompt TEXT, answer TEXT)");
  db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, stamp INTEGER, body TEXT UNIQUE)");
  MemoryIndex.create(db);
 }
 public void onUpgrade(SQLiteDatabase db,int old,int next){
  if(old<2)projects(db);
  if(old<3&&next>=3)MemoryIndex.create(db);
 }
 long publish(String title,String kind,String body){
  if(body.length()>98000||body.isEmpty())throw new IllegalArgumentException();
  ContentValues row=new ContentValues();
  row.put("stamp",System.currentTimeMillis());row.put("kind",kind);
  row.put("title",Recall.cut(title.replace('\n',' '),62));row.put("content",body);
  return getWritableDatabase().insertOrThrow("works",null,row);
 }
 String titles(int limit){
  StringBuilder out=new StringBuilder();
  try(Cursor c=getReadableDatabase().rawQuery("SELECT id,kind,title FROM works ORDER BY id DESC LIMIT "+limit,null)){
   while(c.moveToNext())out.append("#").append(c.getLong(0)).append(c.getString(1).equals("page")?" 网页 · ":c.getString(1).equals("note")?" 笔记 · ":" "+c.getString(1)+" · ").append(c.getString(2)).append("\n");
  }
  return out.length()==0?"还没有作品。":out.toString().trim();
 }
 JSONArray indexOfWorks(int limit)throws JSONException{
  JSONArray result=new JSONArray();
  try(Cursor c=getReadableDatabase().rawQuery("SELECT id,title,kind FROM works ORDER BY id DESC LIMIT "+limit,null)){
   while(c.moveToNext())result.put(new JSONObject().put("id",c.getInt(0)).put("title",c.getString(1)).put("format",c.getString(2)));
  }
  return result;
 }
 Workspace.Work work(int id,String kind){
  List<String> values=new ArrayList<>();
  String sql="SELECT id,title,kind,content FROM works WHERE 1=1";
  if(id>0){sql+=" AND id=?";values.add(String.valueOf(id));}
  if(!kind.isEmpty()){sql+=" AND kind=?";values.add(kind);}
  try(Cursor c=getReadableDatabase().rawQuery(sql+" ORDER BY id DESC LIMIT 1",values.toArray(new String[0]))){
   return c.moveToFirst()?new Workspace.Work(c.getInt(0),c.getString(1),c.getString(2),c.getString(3)):null;
  }
 }
 String project(int id,boolean page){
  String sql="SELECT content FROM works WHERE "+(page?"kind='page'":"kind!='page'")+(id>0?" AND id=?":"")+" ORDER BY id DESC LIMIT 1";
  try(Cursor c=getReadableDatabase().rawQuery(sql,id>0?new String[]{String.valueOf(id)}:null)){
   return c.moveToFirst()?c.getString(0):null;
  }
 }
 private ContextSegment committed;
 private long generation;
 synchronized void resetContext(){committed=null;generation++;}
 void log(String prompt,String answer){log(prompt,answer,null);}
 synchronized void log(String prompt,String answer,Recall plan){
  SQLiteDatabase db=getWritableDatabase();
  long id;
  db.beginTransaction();
  try{
   ContentValues row=new ContentValues();
   row.put("stamp",System.currentTimeMillis());row.put("prompt",prompt);row.put("answer",answer);
   id=db.insertOrThrow("chat",null,row);
   MemoryIndex.add(db,id,prompt,answer);
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  ContextSegment next=plan==null?null:plan.segment;
  long now=System.currentTimeMillis();
  // A committed local action may arrive between chat turns. Keep the
  // verified receipt, never assistant tool arguments or provisional text.
  if(plan==null&&answer.startsWith("【设备回执】")&&committed!=null&&committed.current(id-1,now)){
   next=new ContextSegment(committed);
   next.append("〔"+Report.time(now).substring(0,16)+"〕"+prompt);
   answer=Recall.historyReply(answer);
  }
  committed=null;
  if(next!=null&&next.generation==generation&&next.end==id-1&&
     next.chars+answer.length()<=ContextSegment.MAX_CHARS&&next.pairs.size()%2==1){
   next.append(answer);next.cited.add(id);next.answered.add(id);next.end=id;
   next.updated=now;
   committed=next;
  }else generation++;
 }
 String recentUser(){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT stamp,prompt FROM chat ORDER BY id DESC LIMIT 1",null)){
   if(c.moveToNext()){
    long age=System.currentTimeMillis()-c.getLong(0);
    if(age>=0&&age<120000)return c.getString(1);
   }
   return null;
  }
 }
 synchronized String remember(String text){
  resetContext();
  if(text.isEmpty()||text.length()>240)return "请在“记住”后面写上要记的事，最多 240 个字。";
  getWritableDatabase().execSQL("INSERT OR IGNORE INTO notes(stamp,body) VALUES(?,?)",new Object[]{System.currentTimeMillis(),text});
  return "记住啦！"+text+"\n发“我的记忆”可以查看或删除。";
 }
 synchronized String forget(String id){
  resetContext();
  return getWritableDatabase().delete("notes","id=?",new String[]{id})>0?"这条记忆已删除。聊天记录仍单独保留。":"没找到这个编号。";
 }
 String notes(){
  StringBuilder b=new StringBuilder();
  try(Cursor c=getReadableDatabase().rawQuery("SELECT id,body FROM notes ORDER BY id DESC",null)){
   while(c.moveToNext())b.append(c.getInt(0)).append(" · ").append(c.getString(1)).append("\n");
  }
  return b.length()==0?"还没有长期记忆。试试“记住 我喜欢茉莉花茶”。":b+"发“忘记 编号”删除一条。每次对话按相关程度选择记忆。";
 }
 String find(String q,int offset){
  StringBuilder b=new StringBuilder();
  String sql="SELECT strftime('%Y-%m-%d %H:%M',stamp/1000,'unixepoch','localtime'),prompt,answer FROM chat WHERE instr(lower(prompt),lower(?))>0 OR instr(lower(answer),lower(?))>0 ORDER BY id DESC LIMIT 6 OFFSET "+offset;
  try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{q,q})){
   while(c.moveToNext()){
    if(c.getPosition()==5){b.append("发“下一页”继续查看");break;}
    b.append(c.getString(0)).append("\n你 · ").append(c.getString(1)).append("\n大肥鱼 · ").append(c.getString(2)).append("\n\n");
   }
  }
  return b.length()==0?"没有更多匹配的对话了。":b.toString();
 }
 synchronized void clear(){
  resetContext();
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{db.delete("memory_terms",null,null);db.delete("chat",null,null);db.setTransactionSuccessful();}
  finally{db.endTransaction();}
 }
 String related(String q){
  return new MemoryIndex(getReadableDatabase()).search(q,recentUser());
 }
 synchronized JSONArray context(String q,Recall plan,boolean search)throws JSONException{
  List<String> data=new ArrayList<>();
  try(Cursor c=getReadableDatabase().rawQuery("SELECT body FROM notes ORDER BY id DESC",null)){
   while(c.moveToNext())data.add(c.getString(0));
  }
  plan.rank(q,data);
  long now=System.currentTimeMillis();
  MemoryIndex index=search?new MemoryIndex(getReadableDatabase()):null;
  // The newest row id bounds the number of rows, even if ids have gaps.
  // When the full requested window already fits, don't materialize it twice.
  if(search&&committed!=null&&committed.fits(plan,index.latest(),now)){
   plan.segment=new ContextSegment(committed);
   plan.turns=plan.segment.pairs.size()/2;
  }else loadWindow(plan,search,now);
  if(search)plan.references=index.search(q,recentUser(),plan.segment);
  return plan.assemble(q,trait,search);
 }
 private void loadWindow(Recall plan,boolean search,long now)throws JSONException{
  String today=Report.time(now).substring(0,10);
  ContextSegment fresh=search?new ContextSegment(plan,generation):null;
  try(Cursor c=getReadableDatabase().rawQuery("SELECT prompt,answer,stamp,id FROM chat ORDER BY id DESC LIMIT "+plan.limit,null)){
   while(c.moveToNext()){
    long stamp=c.getLong(2),id=c.getLong(3);
    String time=search||now-stamp>=86400000L?"〔"+ContextSegment.stamp(stamp,today)+"〕":"";
    String prompt=time+c.getString(0);
    if(!plan.add(prompt,c.getString(1)))break;
    if(search){
     if(plan.turns==1)fresh.end=id;
     if(prompt.equals(plan.history.getJSONObject(plan.history.length()-1).optString("content"))){
      fresh.cited.add(id);
      if(c.getString(1).equals(plan.history.getJSONObject(plan.history.length()-2).optString("content")))fresh.answered.add(id);
     }
    }
   }
  }
  if(!search)return;
  for(int i=plan.history.length()-1;i>=0;i--)fresh.append(plan.history.getJSONObject(i).getString("content"));
  plan.segment=fresh;
 }
 String recall(String term,int count,int skip)throws JSONException{
  JSONArray items=new JSONArray();int budget=4800;
  StringBuilder sql=new StringBuilder("SELECT stamp,prompt,answer FROM chat");
  List<String> args=new ArrayList<>(),owner=new ArrayList<>();
  if(!term.isEmpty()){
   for(String word:term.split("[|｜]")){
    word=word.trim();if(word.isEmpty())continue;
    sql.append(args.isEmpty()?" WHERE ":" OR ").append("instr(lower(prompt),lower(?))>0 OR instr(lower(answer),lower(?))>0");
    args.add(word);args.add(word);owner.add(word);if(args.size()==6)break;
   }
   if(args.isEmpty())return "[]";
  }
  sql.append(" ORDER BY ");
  if(!owner.isEmpty()){
   // Prefer an owner's old statement to many subsequent guesses or questions.
   sql.append("CASE WHEN ");
   for(int i=0;i<owner.size();i++){
    if(i>0)sql.append(" OR ");
    sql.append("instr(lower(prompt),lower(?))>0");
   }
   sql.append(" THEN 1 ELSE 0 END DESC, ");
   args.addAll(owner);
  }
  sql.append("id DESC LIMIT ").append(count).append(" OFFSET ").append(term.isEmpty()?skip:0);
  try(Cursor c=getReadableDatabase().rawQuery(sql.toString(),args.toArray(new String[0]))){
   while(c.moveToNext()&&budget>180){
    String line=Report.time(c.getLong(0)).substring(0,16)+" 主人原话 "+JSONObject.quote(Recall.cut(c.getString(1),300))+
     " 大肥鱼当时的回复（可能有猜测） "+JSONObject.quote(Recall.cut(c.getString(2),520));
    items.put(Recall.cut(line,budget));budget-=line.length();
   }
  }
  if(items.length()==0&&!term.isEmpty()){
   String approximate=new MemoryIndex(getReadableDatabase()).search(term,null);
   if(!approximate.isEmpty())items.put("无原词命中。以下仅为可能相关的资料。"+approximate);
  }
  return items.toString();
 }
}
