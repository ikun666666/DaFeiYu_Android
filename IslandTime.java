package studio.rice.whale;
import java.util.regex.*;

final class IslandTime {
 static final Pattern REQUEST=Pattern.compile("(?:请)?(?:上岛|去岛上|去浮动岛|上系统岛|上灵动岛|灵动岛|去灵动岛|进灵动岛|上岛倒计时|看视频)([0-9一二三四五六七八九十两]{1,6})(秒钟?|分钟|小时)(?:后回来)?");
 static int seconds(String q){
  Matcher m=REQUEST.matcher(q.replaceAll("[，,。！!\\s]",""));
  if(!m.matches())return 0;
  long n=Plan.number(m.group(1));
  n*=m.group(2).equals("小时")?3600:m.group(2).equals("分钟")?60:1;
  return n<1||n>86400?-1:(int)n;
 }
 static long pick(long now,long current,long due){
  return due>now&&(current==0||due<current)?due:current;
 }
 static boolean eligible(int sdk,boolean enabled,boolean allowed,long remaining){
  return sdk>=36&&enabled&&allowed&&remaining>0;
 }
}
