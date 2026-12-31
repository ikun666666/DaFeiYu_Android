package studio.rice.whale;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
public class ToolsTest {
 static String read(String name)throws Exception{
  return Office.read(new MediaApi.FileData(name,Files.readAllBytes(Path.of("build/samples19/"+name))));
 }
 static void reject(String xml)throws Exception{
  ByteArrayOutputStream b=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(b)){z.putNextEntry(new ZipEntry("word/document.xml"));z.write(xml.getBytes("UTF-8"));z.closeEntry();}
  try{Office.read(new MediaApi.FileData("doc.docx",b.toByteArray()));throw new AssertionError();}
  catch(Deep.Failure ok){}
 }
 public static void main(String[] args)throws Exception{
  if(Files.exists(Path.of("build/samples19/old.pptx"))){
   String word=read("old.docx"),table=read("old.xlsx"),slides=read("old.pptx");
   System.out.println(word+"\n"+table);
   assert word.contains("中文 & <2026> 🐳")&&word.contains("早餐\t米饭");
   assert table.contains("【计划】")&&table.contains("1 | \t金额")&&table.contains("3 | \t\t\t123.5")&&table.contains("样本\tTRUE\t00016");
   assert slides.contains("页码 12。")&&slides.indexOf("页码 10。")>slides.indexOf("页码 9。");
   Files.write(Path.of("build/samples19/new.docx"),Office.export("docx","# 鱼食计划\n一碗饭 & 一杯水 <3"));
   Files.write(Path.of("build/samples19/new.xlsx"),Office.export("xlsx","餐点\t份量\t批号\n白米饭\t2\t00123\n茶\t1.25\t=3+5"));
  }
  reject("<!DOCTYPE a [<!ENTITY a SYSTEM 'file:///no'>]><a>&a;</a>");
  reject("<x><t>sk-"+"X".repeat(18)+"</t></x>");
  String s=JavaScript.run("var list=[12,19,22]; var sum=list.reduce(function(a,b){return a+b},0); assert(sum===53);console.log(sum);");
  assert s.equals("完成：53"):s;
  for(String code:List.of("java.lang.System.currentTimeMillis()","while(true){}","assert(false,'failed')","const x = ;","load('a')","fetch('x')")){
   String line=JavaScript.run(code);assert line.startsWith("错误："):line;
  }
  Pastime p=new Pastime(new Random(1));int last=0;
  for(int k=0;k<100;k++){
   Set<Integer> bag=new HashSet<>();for(int i=0;i<6;i++){int n=p.next(false);assert n!=last;last=n;bag.add(n);}
   assert bag.size()==6;
  }
  for(String question:List.of("关闭微信","把微信关掉","关闭当前应用","查看应用列表","我手机上有哪些软件","帮我看看手机里有哪些应用","手机上装了哪些应用","搜索应用 Edge","打开微信的应用信息")){
   assert Apps.local(question)!=null:question;
  }
  for(String q:List.of("关闭所有应用","关闭语音","关闭自动避让","你能不能关闭微信","我没说关闭微信","你关闭微信了吗","关闭桌宠","不要关闭微信","退出"))assert Apps.local(q)==null:q;
  assert WorkOrder.local("导出作品 2").id==2;
  assert Sight.direct("放大坐标 500 500").op.equals("zoom_in");
  Sight.Action a=Sight.direct("点击坐标 500 500");
  int[] old=new int[Sight.W*Sight.H],changed=old.clone();
  Arrays.fill(changed,0,96,0xffffff);assert !Sight.changed(old,changed,a);
  Arrays.fill(changed,1850,1990,0xffffff);assert Sight.changed(old,changed,a);
  assert Sight.sensitive("确认付款")&&Sight.protectedApp("com.android.systemui");
  for(String invalid:List.of("{op:'tap',x:10,y:990}","{op:'tap',x:300,y:500,label:'支付'}","{op:'type',x:50,y:222,text:'extra'}")){
   try{new Sight.Action(new JSONObject(invalid),"打开一个新标签");throw new AssertionError();}catch(IllegalArgumentException good){}
  }
  System.out.println("Office, JS execution, CPU limits, idle variety, application routing and screen safeguards OK");
 }
}
