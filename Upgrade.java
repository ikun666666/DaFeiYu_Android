package studio.rice.whale;
import android.app.*;
import android.os.Build;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import java.io.*;
import java.util.*;

// Only the APK picked by the owner is considered. PackageInstaller receives
// the same private snapshot that we validate, with mandatory system consent.
final class Upgrade {
 static String validate(PackageInfo me,PackageInfo next){
  if(next==null||!me.packageName.equals(next.packageName))return "这不是大肥鱼的安装包。";
  if(me.signatures==null||me.signatures.length==0||!Arrays.equals(me.signatures,next.signatures))return "安装包签名与当前版本不一致，已停止。";
  long now=Build.VERSION.SDK_INT>=28?me.getLongVersionCode():me.versionCode;
  long then=Build.VERSION.SDK_INT>=28?next.getLongVersionCode():next.versionCode;
  if(then<=now)return "安装包版本不高于当前版本，未安装。";
  return null;
 }
 static void check(Access a,Uri source){
  Pet p=Pet.active;if(p==null){a.finish();return;}
  p.chat.net.execute(()->{
   File copy=null;String msg;
   try{
    copy=File.createTempFile("owner-",".apk",a.getCacheDir());
    byte[] buffer=new byte[65536];int n,total=0;
    try(InputStream in=a.getContentResolver().openInputStream(source);FileOutputStream out=new FileOutputStream(copy)){
     while((n=in.read(buffer))>=0){if((total+=n)>250*1024*1024)throw new IOException();out.write(buffer,0,n);}
    }
    PackageManager pm=a.getPackageManager();
    PackageInfo info=pm.getPackageArchiveInfo(copy.getAbsolutePath(),PackageManager.GET_SIGNATURES);
    msg=validate(pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES),info);
    if(msg==null){
     if(!pm.canRequestPackageInstalls()){
      msg="包名、版本与签名核对通过。请在文件管理器打开刚选的新版 APK，或在系统设置中允许大肥鱼安装应用后再试。";
     }else{
      PackageInstaller installer=pm.getPackageInstaller();
      PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
      params.setAppPackageName(a.getPackageName());params.setSize(copy.length());
      if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
      int id=installer.createSession(params);
      try(PackageInstaller.Session session=installer.openSession(id)){
       try(FileInputStream in=new FileInputStream(copy);OutputStream out=session.openWrite("base.apk",0,copy.length())){
        while((n=in.read(buffer))>=0)out.write(buffer,0,n);
        session.fsync(out);
       }
       Intent cb=new Intent(a,Access.class).setAction("upgradeResult").putExtra("session",id);
       int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
       session.commit(PendingIntent.getActivity(a,id,cb,flags).getIntentSender());
      }catch(Exception failure){installer.abandonSession(id);throw failure;}
      msg="已验证同签名新版，请在系统安装器里核对和确认。";
     }
    }
   }catch(Exception e){msg="更新包未能核实。可以通过系统文件管理器安装同签名新版。";}
   finally{if(copy!=null)copy.delete();}
   String notice=msg;
   a.runOnUiThread(()->{if(!p.chat.dead)p.chat.say(notice);a.finish();});
  });
 }
 static void reply(Access a){
  int state=a.getIntent().getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
  if(state==PackageInstaller.STATUS_PENDING_USER_ACTION){
   Intent prompt=a.getIntent().getParcelableExtra(Intent.EXTRA_INTENT);
   if(prompt!=null)try{a.startActivity(prompt);}catch(RuntimeException ignored){}
  }else if(Pet.active!=null)Pet.active.chat.say(state==PackageInstaller.STATUS_SUCCESS?"安装成功。":"系统未确认安装。");
  a.finish();
 }
}
