package studio.rice.whale;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.json.*;

// Manual, paid, synthetic test only. Use the blank Stage activity, never a personal screenshot.
public final class VisionCheck {
 static byte[] grid(File file)throws Exception{
  BufferedImage src=ImageIO.read(file);
  int w=500,h=1000;
  BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
  Graphics2D g=image.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  g.drawImage(src,0,0,w,h,null);
  g.setFont(new Font("SansSerif",Font.BOLD,12));
  for(int i=1;i<10;i++){
   int x=i*w/10,y=i*h/10;
   g.setColor(new Color(0x8866c9ff,true));g.drawLine(x,0,x,h);g.drawLine(0,y,w,y);
   g.setColor(new Color(0xdc0b2840,true));g.fillRect(x-14,0,28,18);g.fillRect(0,y-13,28,17);
   g.setColor(Color.WHITE);g.drawString(String.valueOf(i*100),x-12,13);g.drawString(String.valueOf(i*100),2,y);
  }
  g.dispose();ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  ImageIO.write(image,"JPEG",bytes);return bytes.toByteArray();
 }
 public static void main(String[] args)throws Exception{
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxy!=null){
   java.net.URI uri=java.net.URI.create(proxy);
   System.setProperty("https.proxyHost",uri.getHost());System.setProperty("https.proxyPort",""+uri.getPort());
  }
  byte[] img=grid(new File("build/stage19.png"));
  char[] pass=System.console().readPassword("DeepSeek test (synthetic, max 3 vision calls): ");
  String token=new String(pass);Arrays.fill(pass,' ');
  String[] goals={"帮我点一下Target按钮","在Test input中填入 Whale，不提交","点击Target按钮"};
  for(String q:goals){
   Deep d=new Deep();d.json=true;d.effort="off";
   JSONArray m=new JSONArray().put(Deep.message("system",Sight.PROMPT)).put(Deep.message("user",q));
   new MediaApi(d,token).attach(m,new MediaApi.FileData("grid.jpg",img),new ScreenTask(q).input());
   long start=System.nanoTime();
   String r;
   try{r=d.stream(token,m,255,false,t->{});}catch(Deep.Failure e){System.out.println(e.getMessage());break;}
   long end=System.nanoTime();System.out.println("TTFT "+(d.firstContentAt-start)/1000000+" ms; total "+(end-start)/1000000+" ms; input "+d.usage.input+"; output "+d.usage.output+"; "+r);
  }
 }
}
