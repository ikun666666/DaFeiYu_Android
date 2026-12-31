package studio.rice.whale;
public class MoveTest {
 public static void main(String[] args){
  MoveIntent m=new MoveIntent();
  assert m.resolve("你可以跳到林中岛上吗",true,1,15,100,400)==3;
  assert m.resolve("天边",true,2,15,100,400)==1;
  assert m.resolve("天边",false,3,15,100,400)==0;
  assert m.resolve("天边的云真美",true,4,15,100,400)==0;
  assert m.resolve("同导状态",true,5,15,100,400)==MoveIntent.STATUS;
  assert m.resolve("去灵动岛演示一下",true,6,15,100,400)==3&&m.seconds==8;
  assert m.resolve("不用十分钟，直接上去展示一下",true,7,15,100,400)==3&&m.seconds==8;
  assert m.resolve("不要上岛",true,8,15,100,400)==0;
  assert m.resolve("上岛一分钟",true,9,15,100,400)==3&&m.seconds==60;
  m.remember(3,11);
  assert m.resolve("刚才发生了什么",true,12,15,100,400)==MoveIntent.RESULT;
  assert m.resolve("那就再试一次",true,13,15,100,400)==0;
  m.remember(3,14);
  assert m.resolve("再试一次",true,15,15,100,400)==0;
  m.remember(4,15);assert m.resolve("发",true,16,15,100,400)==0;
  m.remember(3,16);
  assert m.resolve("再试一次",true,100000,15,100,400)==0;
  assert MoveIntent.claim("已经上岛啦")&&!MoveIntent.claim("可以说上岛");
  System.out.println("Move intent, voice corrections, state queries, expiry and demo timing passed");
 }
}
