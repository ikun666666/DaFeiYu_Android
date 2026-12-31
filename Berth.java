package studio.rice.whale;

// All coordinates are in the overlay's layout frame.
final class Berth {
 static final int NONE=0,LEFT=1,RIGHT=2,TOP=3,HIDDEN=4;
 static String normalize(String q,boolean voice){
  String t=q.replaceAll("[，,。！!？?、：:～~.\\s]","");
  if(t.length()>56)return "";
  if(t.matches("让一下|让开一下"))return "让开";
  t=t.replaceFirst("^(?:你好)?(?:小?大肥鱼|大飞鱼|小肥鱼)?(?:请|麻烦|劳驾)?(?:你能不能|你可以|你能|你|能不能|可以|能)?(?:帮我|给我)?(?:现在|先|马上|赶紧|快点|快)?","")
   .replaceFirst("(?:一下子|一下|一会儿|一会)?(?:好吗|可以吗|行吗|好不好|吧|呀|啊|啦|呗|哦|呢|嘛|吗)?$","");
  if(voice){
   t=t.replace("林中岛","灵动岛").replace("灵动导","灵动岛").replace("灵动到","灵动岛")
    .replaceFirst("^(?:同导|同岛|灵动|林中导)(?=的?状态$)","灵动岛");
   t=t.replaceFirst("^(?:上档|上导|上到|上倒|上道|上刀|上捣|上岛)(?=$|[0-9一二三四五六七八九十两]|去$|灵动岛$)","上岛")
    .replaceFirst("^(?:天边|铁边|贴扁|贴编|贴遍|贴变|贴便|铁鞭|贴鞭|贴边儿)(?=去?$)","贴边");
  }
  return t.replaceFirst("^就是(?:那个)?(?=灵动岛$)","");
 }
 static int command(String q,int x,int side,int width){return command(q,x,side,width,false);}
 static int command(String q,int x,int side,int width,boolean voice){
  String t=normalize(q,voice);
  if(t.matches("(?:去|靠|贴|贴到|靠到|移到|躲到|跑到|往|到)(?:屏幕)?左(?:边|侧)(?:去|贴边|靠|贴)?|向左贴边|左边贴边"))return LEFT;
  if(t.matches("(?:去|靠|贴|贴到|靠到|移到|躲到|跑到|往|到)(?:屏幕)?右(?:边|侧)(?:去|贴边|靠|贴)?|向右贴边|右边贴边"))return RIGHT;
  if(t.matches("上岛(?:去|灵动岛)?|去岛上|去顶部|顶部收起|(?:上|进|进入|去|去到|回到|到|跑到|躲进|藏到|收进|移到|缩到|上到|跳到|跳进|飞到|放到|跑进|躲到)?(?:屏幕)?(?:系统岛|灵动岛|浮动岛|小岛|流体云)(?:上|上面|里|里面)?去?"))return TOP;
  if(t.matches("完全隐藏|暂时隐藏|暂时消失|隐藏|藏起来|躲起来"))return HIDDEN;
  if(t.matches("贴边(?:去|停靠|收起|隐藏|站)?|靠边(?:去|站|停靠|收起)?|(?:贴到|靠到|去|躲到|到|挪到|移到|跑到|贴在|靠在|往)(?:屏幕)?(?:边上|边边|旁边|边缘|一边|侧边|边)(?:去|靠|贴)?|躲一躲|让开|让一让|别挡着|别挡我|别挡屏幕|看视频模式|观影模式|暂时收起|收起|我要看视频|我要刷抖音"))
   return x*2+side<=width?LEFT:RIGHT;
  return NONE;
 }
 static String label(int mode){
  switch(mode){case LEFT:return "左侧";case RIGHT:return "右侧";case TOP:return "顶部";case HIDDEN:return "隐藏";default:return "未匹配";}
 }
 static int drag(int x,int y,int dx,int dy,int size,int width,int depth){
  if(y+dy<=-depth&&dy<0&&Math.abs(x+dx+size/2-width/2)<=Math.max(size/2,width/5))return TOP;
  if(dx<0&&x+dx<=-depth)return LEFT;
  if(dx>0&&x+dx+size>=width+depth)return RIGHT;
  return NONE;
 }
 final int x,y,w,h;
 Berth(int mode,int width,int height,int center,int thin,int wide,int length){
  boolean top=mode==TOP||mode==HIDDEN;
  w=Math.min(width,top?length:thin);h=Math.min(height,top?wide:length);
  x=top?(width-w)/2:mode==RIGHT?width-w:0;
  y=top?0:Math.max(0,Math.min(height-h,center-h/2));
 }
}
