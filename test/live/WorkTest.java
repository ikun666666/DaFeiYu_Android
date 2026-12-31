package studio.rice.whale;

import android.os.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import org.json.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

// Small paid smoke test. The Android isolated service is separately tested
// on device. Here use the identical interpreter behind a local runner.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=36)
public class WorkTest {
 @Test public void live()throws Exception{
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxy!=null){
   java.net.URI uri=java.net.URI.create(proxy);
   System.setProperty("https.proxyHost",uri.getHost());System.setProperty("https.proxyPort",""+uri.getPort());
  }
  String question="帮我写个 JavaScript 小程序并实际运行，计算三笔饭钱 19.9、20.1 和 10 的总数，断言它是 50。";
  char[] pw=System.console().readPassword("DeepSeek test key (synthetic programming request only): ");
  String token=new String(pw);Arrays.fill(pw,' ');
  Deep route=new Deep();
  Recall r=new Recall(question,-1,"自动");
  route.agent(question,null,new Output("auto","stella"),Collections.singleton("deepseek-flash"));
  route.effort="low";
  String result=route.answer(token,r.assemble(question,"随和",true),r,(kw,n)->"[]",x->{});
  System.out.println("Route input="+route.usage.input+" output="+route.usage.output);
  assertNotNull(result,route.work);assertEquals("js",route.work.format);
  System.out.println("Routed to work_file: "+route.work.action+", "+route.work.format);
  Deep synth=new Deep();synth.effort="low";synth.maxOutput=0;
  JSONArray m=new JSONArray().put(Deep.message("system",Workspace.instructions("js"))).put(Deep.message("user",route.work.spec));
  String[] pair=Workspace.generate(synth,token,m,true,JavaScript::run,t->{},1);
  System.out.println("Build input="+synth.usage.input+" output="+synth.usage.output+" "+pair[1]);
  assertTrue(pair[1].contains("50"));
  java.nio.file.Files.writeString(java.nio.file.Path.of("build/generated19.js"),pair[0]);
 }
}
