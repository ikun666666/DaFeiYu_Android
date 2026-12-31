package studio.rice.whale;

// Keep references to the last requested movement briefly, without storing speech.
final class MoveIntent {
 static final int STATUS=-1,RESULT=-2;
 int previous;
 long expiry;
 int seconds;
 void remember(int mode,long now){
  previous=mode;expiry=now+90000;
 }
 int resolve(String raw,boolean spoken,long now,int x,int size,int width){
  seconds=0;
  String t=Berth.normalize(raw,spoken);
  if(t.isEmpty()){previous=0;return 0;}
  if(now>=expiry)previous=0;
  if(t.matches("(?:查询|看看|查一下|查看|看|检查)?(?:系统岛|灵动岛|上岛|浮动岛|流体云|实时活动)(?:的)?(?:状态|权限|情况)(?:怎么样|如何)?"))return STATUS;
  if(previous!=0&&t.matches("(?:刚刚|刚才)?(?:发生什么了|发生了什么|你在干什么|在干什么|你在哪|你在哪里|你在哪儿|上去了|上岛了|上去了没|成功了|贴边了)"))return RESULT;
  previous=0;
  String target=t.replaceFirst("^(?:我)?(?:不要|不用|不需要)(?:[0-9一二三四五六七八九十两]+(?:分钟|秒钟?|小时)|倒计时|定时)(?:你)?(?:就|直接)?","");
  if(target.matches("(?:你)?(?:就|直接)?(?:上去|上岛|去灵动岛|到灵动岛|灵动岛)(?:给我)?(?:演示|展示|试试|演示给我看|让我看看|给我看看)|(?:演示|展示)(?:一下)?(?:上岛|灵动岛)")){
   seconds=8;return Berth.TOP;
  }
  seconds=IslandTime.seconds(t);
  if(seconds!=0)return Berth.TOP;
  return Berth.command(t,x,size,width,false);
 }
 static boolean claim(String text){
  return text.matches("(?s).*(?:我.{0,9}(?:去申请|就申请|申请了|去上岛|就挪|这就躲|这就藏|躲好|藏好)|(?:申请|挪过去|上岛|贴边|消失|收起来)(?:了|啦)|发了发了|已(?:经)?(?:成功)?(?:发出|发送|执行|上岛|贴边|移到|躲到|跑到)|发了啊|这回真上|我在灵动岛|我就在灵动岛|我已经在|贴到屏幕边上去了|我上去啦|上岛成功|贴边成功|我上去了|已收起).*");
 }
}
