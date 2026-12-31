package studio.rice.whale;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

// Serve a single immutable snapshot, never a file tree. The random path dies
// with the app, when another preview opens, or after ten minutes.
final class Preview implements Closeable {
 private final ServerSocket server;
 private final String host,path;
 private final byte[] page;
 private final long until;
 final String url;
 Preview(String html)throws IOException{
  page=html.getBytes(StandardCharsets.UTF_8);
  server=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"));
  host="127.0.0.1:"+server.getLocalPort();
  path="/"+UUID.randomUUID()+"/index.html";
  url="http://"+host+path;
  until=System.nanoTime()+TimeUnit.MINUTES.toNanos(10);
  server.setSoTimeout(3000);
  Thread thread=new Thread(this::serve,"whale-local-preview");thread.setDaemon(true);thread.start();
 }
 static String validate(String raw){
  String html=raw.trim().replaceFirst("(?i)^```(?:html)?\\s*","").replaceFirst("\\s*```$","").trim();
  String lower=html.toLowerCase(Locale.ROOT);
  int doc=lower.indexOf("<!doctype html"),start=doc<0?lower.indexOf("<html"):doc,end=lower.lastIndexOf("</html>");
  if(start>=0&&end>start){
   html=html.substring(start,end+7);lower=html.toLowerCase(Locale.ROOT);
  }
  if(html.length()>98000||!(lower.startsWith("<!doctype html")||lower.startsWith("<html"))
    ||!lower.contains("<body")||!lower.endsWith("</html>")||lower.contains("http-equiv")||lower.contains("<iframe"))
   throw new IllegalArgumentException("页面不完整或使用了外部嵌入。");
  return html;
 }
 private void serve(){
  try{
   while(!server.isClosed()&&System.nanoTime()<until){
    try(Socket client=server.accept()){
     client.setSoTimeout(1800);
     BufferedInputStream in=new BufferedInputStream(client.getInputStream());
     ByteArrayOutputStream buf=new ByteArrayOutputStream();
     int end=0;
     while(buf.size()<12288){
      int b=in.read();if(b<0)break;
      buf.write(b);end=(end<<8)|b;
      if(end==0x0d0a0d0a)break;
     }
     String[] lines=buf.toString("ISO-8859-1").split("\r\n");
     boolean rightHost=false;
     for(String line:lines)if(line.equalsIgnoreCase("Host: "+host))rightHost=true;
     boolean ok=end==0x0d0a0d0a&&rightHost&&lines[0].equals("GET "+path+" HTTP/1.1");
     OutputStream out=client.getOutputStream();
     String headers="HTTP/1.1 "+(ok?"200 OK":"404 Not Found")+"\r\nContent-Type: text/html; charset=utf-8\r\n"+
      "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n"+
      "Permissions-Policy: camera=(), microphone=(), geolocation=()\r\n"+
      "Content-Security-Policy: sandbox allow-scripts; default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data:; font-src data:; form-action 'none'; frame-ancestors 'none'; base-uri 'none'\r\n"+
      "Content-Length: "+(ok?page.length:0)+"\r\nConnection: close\r\n\r\n";
     out.write(headers.getBytes(StandardCharsets.US_ASCII));if(ok)out.write(page);out.flush();
    }catch(IOException ignored){}
   }
  }finally{close();}
 }
 public void close(){try{server.close();}catch(IOException ignored){}}
}
