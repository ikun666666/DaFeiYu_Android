package studio.rice.whale;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.media.AudioManager;
import android.net.*;
import android.os.*;
import android.provider.*;
import java.util.*;

final class Handset {
 final Pet pet;
 Handset(Pet p){pet=p;}
 String launched;
 String open(Intent intent){return open(intent,"已向系统请求打开");}
 String open(Intent intent,String requested){
  if(pet.getSystemService(KeyguardManager.class).isKeyguardLocked())return "请解锁后再打开。";
  pet.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  if(intent.getComponent()!=null)launched=intent.getComponent().getPackageName();
  return requested+"。若没弹出，请检查后台弹窗权限。";
 }
 private Intent systemApp(String name){
  switch(name.toLowerCase(Locale.ROOT)){
   case "设置":case "系统设置":return new Intent(Settings.ACTION_SETTINGS);
   case "无线网络":case "无线设置":case "wifi":case "wi-fi":case "wifi设置":return new Intent(Settings.ACTION_WIFI_SETTINGS);
   case "蓝牙":case "蓝牙设置":return new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
   case "声音设置":return new Intent(Settings.ACTION_SOUND_SETTINGS);
   case "显示设置":return new Intent(Settings.ACTION_DISPLAY_SETTINGS);
   case "电池设置":return new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS);
   case "无障碍设置":return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
   case "悬浮通知设置":return new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,"android").putExtra(Settings.EXTRA_CHANNEL_ID,"com.android.server.wm.AlertWindowNotification - "+pet.getPackageName());
   case "系统通知设置":return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,"android");
   case "通知设置":return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,pet.getPackageName());
   case "相机":return new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
   case "日历":return new Intent(Intent.ACTION_VIEW,ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(),System.currentTimeMillis()));
   default:return null;
  }
 }
 private List<ResolveInfo> matches(String name,boolean systemClock){
  PackageManager pm=pet.getPackageManager();
  Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  List<ResolveInfo> found=new ArrayList<>();
  for(ResolveInfo r:pm.queryIntentActivities(launcher,0)){
   if(systemClock&&(r.activityInfo.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0)continue;
   String label=r.loadLabel(pm).toString().trim();
   if(systemClock?Plan.clockName(label):name.equalsIgnoreCase(label))found.add(r);
  }
  return found;
 }
 boolean canOpen(String name){
  try{return Plan.clockName(name)||systemApp(name)!=null||!matches(name,false).isEmpty();}
  catch(RuntimeException unavailable){return false;}
 }
 private String launch(String name,boolean systemClock,String requested){
  List<ResolveInfo> found=matches(name,systemClock);
  if(found.size()>1)return "有多个匹配的应用，请在桌面上选择。";
  if(found.isEmpty())return systemClock?"系统没有可用的闹钟入口，请在手机上手动打开时钟。":"没找到“"+name+"”，请用桌面上的完整应用名。";
  ActivityInfo item=found.get(0).activityInfo;
  return open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(item.packageName,item.name),requested);
 }
 private String clock(boolean edit){
  if(edit){
   // Without EXTRA_HOUR, Android must prompt for the time. Never pre-set or enable an alarm.
   try{
    return open(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI,false),
     "已请求打开新建闹钟界面，请选择时间并保存");
   }catch(ActivityNotFoundException|SecurityException unsupported){/* Try the alarm list below. */}
  }
  String requested=edit?"没有可用的新建闹钟入口，已请求打开时钟，请手动添加闹钟":"已请求打开闹钟列表";
  try{return open(new Intent(AlarmClock.ACTION_SHOW_ALARMS),requested);}
  catch(ActivityNotFoundException|SecurityException unsupported){
   return launch("时钟",true,edit?requested:"已请求打开系统时钟");
  }
 }
 String app(String name){
  if(Plan.clockName(name))return clock(false);
  Intent intent=systemApp(name);
  return intent!=null?open(intent):launch(name,false,"已向系统请求打开");
 }
 String run(Plan p){
  try{
   String k=p.kind;
   AudioManager am=pet.getSystemService(AudioManager.class);
   int stream=AudioManager.STREAM_MUSIC;
   switch(k){
    case "app":return app(p.text);
    case "alarm":return clock(true);
    case "timer":return open(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,p.seconds).putExtra(AlarmClock.EXTRA_SKIP_UI,false));
    case "map":return open(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(p.text))));
    case "setVolume":
     if(p.seconds>100||am.isVolumeFixed())return "媒体音量需要可调且在0到100之间。";
     am.setStreamVolume(stream,Math.round(am.getStreamMaxVolume(stream)*p.seconds/100f),AudioManager.FLAG_SHOW_UI);k="volume";break;
   }
   boolean all=k.equals("status");ArrayList<String> lines=new ArrayList<>();
   if(all)lines.add(Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE);
   if(all||k.equals("time"))lines.add(new java.text.SimpleDateFormat("M月d日 E HH:mm",Locale.CHINA).format(new Date()));
   if(all||k.equals("battery")){
    BatteryManager b=pet.getSystemService(BatteryManager.class);int percent=b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    lines.add("电量 "+(percent<0?"未知":percent+"%")+(b.isCharging()?"，已接电":"")+(pet.getSystemService(PowerManager.class).isPowerSaveMode()?"，省电模式":""));
   }
   if(all||k.equals("network")){
    ConnectivityManager cm=pet.getSystemService(ConnectivityManager.class);
    NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
    lines.add(n==null?"没有活动网络":(n.hasTransport(4)?"VPN":n.hasTransport(1)?"Wi-Fi":n.hasTransport(0)?"移动网络":"其他网络")+(n.hasCapability(16)?"，网络已验证":"，联网未验证"));
   }
   if(all||k.equals("storage"))lines.add("存储可用 "+gb(pet.getFilesDir().getUsableSpace()));
   if(all||k.equals("memory")){
    ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();pet.getSystemService(ActivityManager.class).getMemoryInfo(m);
    lines.add("运行内存可用 "+gb(m.availMem)+" / "+gb(m.totalMem));
   }
   if(all||k.equals("volume"))lines.add("媒体音量 "+am.getStreamVolume(stream)+"/"+am.getStreamMaxVolume(stream));
   return String.join("\n",lines);
  }catch(RuntimeException e){return "系统未允许这项操作，或手机上没有对应应用。";}
 }
 String gb(long n){return String.format(Locale.CHINA,"%.1f GB",n/1e9);}
}
