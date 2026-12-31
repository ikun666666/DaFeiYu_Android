package studio.rice.whale;
public class KeyInputTest {
 public static void main(String[] args){
  String fake="sk-"+"a1".repeat(16);
  assert KeyInput.parse((" \r\n"+fake+"\n")).equals(fake);
  assert KeyInput.parse(new StringBuilder(fake)).equals(fake);
  for(String bad:new String[]{null,"","sk-","sk-***","备注 "+fake,fake+"\n"+fake,"https://example.org",fake+" ".repeat(300),fake+"…"})
   assert KeyInput.parse(bad)==null;
  System.out.println("Paste validation OK");
 }
}
