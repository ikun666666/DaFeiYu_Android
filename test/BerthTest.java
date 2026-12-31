package studio.rice.whale;
public class BerthTest {
 public static void main(String[] args){
  assert IslandTime.seconds("上岛十分钟")==600;
  assert IslandTime.seconds("上岛 2 小时")==7200;
  assert IslandTime.seconds("上岛")==0;
  assert IslandTime.seconds("上岛25小时")==-1;
  assert IslandTime.pick(2,7,4)==4&&IslandTime.pick(2,7,1)==7;
  for(int sdk=26;sdk<=37;sdk++)for(int bits=0;bits<8;bits++)
   assert IslandTime.eligible(sdk,(bits&1)!=0,(bits&2)!=0,bits&4)==(sdk>=36&&bits==7);
  assert Berth.command("上岛",30,140,420)==3;
  assert Berth.command("别挡我",30,140,420)==1;
  assert Berth.command("暂时收起",280,140,420)==2;
  assert Berth.command("暂时隐藏",0,140,420)==4;
  assert Berth.command("退出",0,140,420)==0;
  assert Berth.drag(0,0,0,110,140,420,14)==0;
  assert Berth.drag(0,0,-14,0,140,420,14)==1;
  assert Berth.drag(280,0,14,0,140,420,14)==2;
  assert Berth.drag(140,250,0,-270,140,420,14)==3;
  int count=0;
  for(int w:new int[]{12,320,420,880})for(int h:new int[]{18,360,790})for(int y=-10;y<960;y++)for(int m=1;m<=4;m++){
   Berth b=new Berth(m,w,h,y,21,28,58);
   assert b.x>=0&&b.y>=0&&b.x+b.w<=w&&b.y+b.h<=h;
   if(m==2)assert b.x+b.w==w;
   if(m==3)assert b.y==0&&Math.abs(2*b.x+b.w-w)<=1;
   count++;
  }
  System.out.println("Dock commands, drag thresholds and "+count+" layouts OK");
 }
}
