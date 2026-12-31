package studio.rice.whale;
import java.nio.file.*;
import java.util.*;

// Offline review of a previously captured synthetic session. No API calls.
public class Transcript {
 static boolean correctBathOrder(String last){
  // “再往前” is a flashback, not a subsequent action.
  String ending=last.split("再往前|在那之前|更早之前|那之前",2)[0];
  return ending.contains("洗")&&!ending.matches("(?s).*洗.*(后来|最后|然后|之后|再).*摸.*");
 }
 public static void main(String[] args)throws Exception{
  assert !correctBathOrder("洗澡，然后被你轻轻摸了摸头。");
  assert correctBathOrder("最后洗了个澡，再往前摸过头。");
  assert !correctBathOrder("我最后是被你摸了头。");
  ArrayList<String> turns=new ArrayList<>();
  for(String line:Files.readAllLines(Paths.get(args[0]))){
   if(!line.matches("T[0-9]+ .*"))continue;
   assert line.startsWith("T"+(turns.size()+1)+" ");
   String answer=line.split(" → ",2)[1];turns.add(answer);
   assert !answer.contains("DSML")&&!answer.contains("连接中断")&&!answer.contains("密钥或权限");
  }
  assert turns.size()==84;
  assert correctBathOrder(turns.get(33));
  assert turns.get(19).contains("芝麻")&&turns.get(19).contains("蓝");
  assert !turns.get(35).contains("芝麻");
  assert turns.get(53).contains("已取消");
  assert turns.get(70).contains("小岛")&&turns.get(70).contains("海盐");
  assert turns.get(79).contains("紫")&&turns.get(79).contains("绿");
  assert turns.get(80).contains("芝麻")&&turns.get(80).contains("蓝");
  System.out.println("Reviewed 84 recorded turns, including final care event, reverse chronology, guest isolation, cancellation, and late corrections.");
 }
}
