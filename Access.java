package studio.rice.whale;
import android.app.*;
import android.os.*;
import android.content.*;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.net.Uri;
import android.widget.Toast;
import java.io.*;

public class Access extends Activity {
 static void notifications(Pet p){
  try{
   if(Build.VERSION.SDK_INT>=33&&p.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
    p.startActivity(new Intent(p,Access.class).putExtra("notifications",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   }else p.chat.say(p.chat.tasks.phone.app("通知设置"));
  }catch(RuntimeException e){p.chat.say("请在应用通知设置中开启。");}
 }
 static void launch(Pet p,boolean file){
  p.startActivity(new Intent(p,Access.class).putExtra("file",file).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
 }
 void island(int step){
  Pet p=Pet.active;
  if(p==null){finish();return;}
  p.dock.island.permission(this,getIntent().getIntExtra("island",-1),step);
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  if("upgradeResult".equals(getIntent().getAction())){Upgrade.reply(this);return;}
  if(Pet.active==null){finish();return;}
  if(b!=null)return;
  if(getIntent().hasExtra("upgrade")){
   try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/vnd.android.package-archive"),12);}
   catch(RuntimeException ex){Pet.active.chat.say("请通过系统文件管理器安装。");finish();}
   return;
  }
  if(getIntent().hasExtra("work")){
   String ext=getIntent().getStringExtra("ext");
   Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(Office.mime(ext))
    .putExtra(Intent.EXTRA_TITLE,getIntent().getStringExtra("title"));
   try{startActivityForResult(save,11);}catch(RuntimeException e){Pet.active.chat.say("无法打开系统保存器。");finish();}
   return;
  }
  if(getIntent().hasExtra("usage")){
   String settings=android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS;
   try{startActivityForResult(new Intent(settings,Uri.parse("package:"+getPackageName())),2);}
   catch(RuntimeException one){
    try{startActivityForResult(new Intent(settings),2);}
    catch(RuntimeException both){Pet.active.chat.say("请在设置中搜索“使用情况访问权限”。");finish();}
   }
   return;
  }
  if(getIntent().hasExtra("island")){island(0);return;}
  if(getIntent().getBooleanExtra("export",false)){
   boolean history=getIntent().getBooleanExtra("conversations",false);
   Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
    .putExtra(Intent.EXTRA_TITLE,"大肥鱼-"+(history?"日志含对话-":"运行日志-")+new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.ROOT).format(new java.util.Date())+".txt");
   try{startActivityForResult(save,6);}catch(RuntimeException e){Pet.active.chat.say("无法打开文件保存器。");finish();}
   return;
  }
  if(getIntent().getBooleanExtra("notifications",false)){
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},5);return;
  }
  if(getIntent().getBooleanExtra("file",false)){
   Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
   try{startActivityForResult(pick,4);}catch(ActivityNotFoundException e){done("找不到系统文件选择器。",null);}
  }else if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
   requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},3);
  }else getWindow().getDecorView().post(this::enable);
 }
 void enable(){
  Pet p=Pet.active;
  if(p!=null)Toast.makeText(this,p.enableMic()?"现在可以长按说话，松开发送，上滑取消":"请在应用权限中允许使用麦克风",Toast.LENGTH_LONG).show();
  finish();
 }
 public void onRequestPermissionsResult(int code,String[] ps,int[] result){
  super.onRequestPermissionsResult(code,ps,result);
  if(code==7){island(7);return;}
  if(code==5){finish();return;}
  if(code==3)getWindow().getDecorView().post(this::enable);
 }
 void done(String error,MediaApi.FileData file){
  Pet p=Pet.active;finish();
  if(p!=null)p.chat.picked(file,error);
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==2){
   Pet p=Pet.active;if(p==null){finish();return;}
   p.foreground.restart();p.chat.say(p.foreground.status());finish();return;
  }
  if(request>=8&&request<=10){island(request);return;}
  if(request==12){
   if(result==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme()))Upgrade.check(this,data.getData());
   else finish();
   return;
  }
  if(request==11){
   Pet p=Pet.active;if(p==null){finish();return;}
   Talk chat=p.chat;
   if(result!=RESULT_OK||data==null||data.getData()==null||!"content".equals(data.getData().getScheme())){
    finish();chat.say("已取消导出，作品还在手机里。");return;
   }
   Uri uri=data.getData();int id=getIntent().getIntExtra("work",-1);String ext=getIntent().getStringExtra("ext");
   chat.local.execute(()->{
    String message;
    try{
     Workspace.Work work=chat.diary.work(id,"");
     byte[] bytes=Office.export(ext,work.body);
     try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
     message="已导出作品 #"+id+"（"+ext+"）。";
    }catch(Exception e){message="未能保存副本。作品仍可在“我的作品”中找到。";}
    String text=message;runOnUiThread(()->{finish();if(!chat.dead)chat.say(text);});
   });return;
  }
  if(request==6){
   Pet p=Pet.active;if(p==null){finish();return;}
   Talk chat=p.chat;
   if(result!=RESULT_OK||data==null||data.getData()==null||!"content".equals(data.getData().getScheme())){
    finish();chat.say("已取消，未导出日志。");return;
   }
   Uri target=data.getData();boolean history=getIntent().getBooleanExtra("conversations",false);
   chat.local.execute(()->{
    boolean success=false;
    try{
     String report=chat.logs.export(history);
     try(OutputStream out=getContentResolver().openOutputStream(target,"wt")){
      out.write(report.getBytes("UTF-8"));
     }
     success=true;
    }catch(Exception ignored){}
    boolean ok=success;
    runOnUiThread(()->{finish();if(!chat.dead)chat.say(ok?"日志已保存。请先检查内容，再把 TXT 发给开发者。":"保存失败，请换到本机下载目录重试。");});
   });return;
  }
  if(result!=RESULT_OK||data==null||data.getData()==null){done(null,null);return;}
  Uri uri=data.getData();
  if(!"content".equals(uri.getScheme())){done("请选择手机里的文件。",null);return;}
  new Thread(()->{
   try{
    ContentResolver r=getContentResolver();String name=null;
    try(Cursor c=r.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
     if(c!=null&&c.moveToFirst())name=c.getString(0);
    }
    if(name==null)throw new IOException();
    try(InputStream in=r.openInputStream(uri)){
     MediaApi.FileData file=new MediaApi.FileData(name,MediaApi.read(in,MediaApi.MAX));
     runOnUiThread(()->done(null,file));
    }
   }catch(Exception e){runOnUiThread(()->done(e instanceof Deep.Failure?e.getMessage():"读取附件失败，请重新选择。",null));}
  },"read-selection").start();
 }
}
