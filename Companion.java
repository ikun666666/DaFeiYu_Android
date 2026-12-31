package studio.rice.whale;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Canvas;
import android.os.SystemClock;
import static studio.rice.whale.Life.Care;
import static studio.rice.whale.Life.Sign;
import android.net.Uri;
import android.view.MotionEvent;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.io.InputStream;

// Self-contained WebGL surface. No JS bridge, external URLs or storage permissions.
final class Companion extends FrameLayout {
 private static final String ROOT="https://appassets.androidplatform.net/";
 private WebView browser;
 private Feedback fallback;
 private boolean ready,closed;
 private final Runnable timeout=()->{if(!ready)useFallback();};
 Companion(Context c){
  super(c);
  try{
   // On the Android 16 x86 emulator WebView 133 can trap in libwebviewchromium
   // before any Java callback. Keep ARM devices and newer renderers on Live2D.
   if(android.os.Build.VERSION.SDK_INT==36&&"ranchu".equals(android.os.Build.HARDWARE)
     &&android.os.Build.SUPPORTED_ABIS[0].startsWith("x86")){
    android.content.pm.PackageInfo provider=WebView.getCurrentWebViewPackage();
    if(provider!=null&&provider.versionName!=null&&provider.versionName.startsWith("133.")){
     fallback=new Feedback(c);addView(fallback,new LayoutParams(-1,-1));return;
    }
   }
   browser=new WebView(c);
   browser.setBackgroundColor(Color.TRANSPARENT);
   browser.setVerticalScrollBarEnabled(false);browser.setHorizontalScrollBarEnabled(false);
   WebSettings cfg=browser.getSettings();
   cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);cfg.setJavaScriptEnabled(true);
   cfg.setBlockNetworkLoads(true);
   cfg.setCacheMode(WebSettings.LOAD_NO_CACHE);
   browser.setWebViewClient(new WebViewClient(){
    public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
    public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
     Uri url=req.getUrl();String name=url.getLastPathSegment();
     if(name!=null&&url.toString().equals(ROOT+name)&&name.matches("[A-Za-z0-9_]+(\\.[a-z0-9]+)+")){
      try{
       if(name.endsWith(".png")){
        int res=name.equals("rice.png")?R.drawable.rice:name.equals("daily.png")?R.drawable.daily:R.drawable.lift;
        return new WebResourceResponse("image/png",null,c.getResources().openRawResource(res));
       }
       String mime=name.endsWith(".html")?"text/html":name.endsWith(".js")?"application/javascript":name.endsWith(".json")?"application/json":"application/octet-stream";
       InputStream data=c.getAssets().open("live/"+name);
       return new WebResourceResponse(mime,name.endsWith(".moc3")?null:"UTF-8",data);
      }catch(Exception ignored){}
     }
     return new WebResourceResponse("text/plain","UTF-8",null);
    }
    public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){post(()->useFallback());return true;}
   });
   browser.setWebChromeClient(new WebChromeClient(){
    public void onReceivedTitle(WebView v,String title){
     if("READY".equals(title)){ready=true;removeCallbacks(timeout);delay(seconds);sync();}
     if("FAILED".equals(title))post(()->useFallback());
    }
   });
   addView(browser,new LayoutParams(-1,-1));browser.loadUrl(ROOT+"index.html");
   postDelayed(timeout,10000);
  }catch(RuntimeException e){useFallback();}
 }
 @Override public boolean onInterceptTouchEvent(MotionEvent ev){return true;}
 private void dispose(){
  removeCallbacks(timeout);ready=false;
  if(browser!=null){removeView(browser);browser.destroy();browser=null;}
 }
 void close(){closed=true;removeCallbacks(settle);removeCallbacks(play);dispose();}
 void useFallback(){
  if(closed||fallback!=null)return;
  dispose();fallback=new Feedback(getContext());addView(fallback,new LayoutParams(-1,-1));sync();
  Toast.makeText(getContext(),"Live2D 加载失败，已切换到兼容动画",Toast.LENGTH_LONG).show();
 }
 void run(String code){if(ready&&browser!=null)browser.evaluateJavascript("window.action("+code+")",null);}
 final LifeArt art=new LifeArt();
 private boolean held,asleep;
 private final Runnable settle=this::sync;
 void condition(Sign value,boolean sleeping){
  if(art.sign==value&&asleep==sleeping)return;
  art.sign=value;asleep=sleeping;free.move=0;later(5300);
  sync();invalidate();
 }
 final Pastime free=new Pastime();
 private final Runnable play=this::idle;
 private long since;
 private void later(long ms){
  removeCallbacks(play);
  if(!closed)postDelayed(play,Math.max(100,ms));
 }
 void activity(){
  since=SystemClock.uptimeMillis();
  if(free.move!=0){free.move=0;sync();invalidate();}
  later(5300);
 }
 private void idle(){
  if(closed)return;
  Pet p=(Pet)getContext();
  long now=SystemClock.uptimeMillis();
  if(free.move!=0){free.move=0;sync();invalidate();later((long)free.rest()*p.chat.controls.get(Knobs.Key.interval)/9);return;}
  if(p.home==null||held||asleep||p.home.body.ill()||p.home.body.gone()||p.home.touching||!isShown()
      ||p.dock.parked()||p.home.tray!=null||p.chat.root!=null||p.chat.waiting||p.chat.hands.call||
      p.chat.voice.playback!=null||!p.getSystemService(android.os.PowerManager.class).isInteractive()){
   since=now;later(4000);return;
  }
  if(seconds>0){
   long left=seconds*1000L-(now-since);
   if(left<=0){p.home.interact(Care.SLEEP,false);later(6000);return;}
   if(left<6000){later(left);return;}
  }
  if(!ready&&fallback==null){later(1500);return;}
  int i=free.next(art.sign==Sign.TIRED);
  free.began=now;free.move=i;
  if(fallback!=null)fallback.play(i);else run("'pastime',"+i);
  invalidate();later(Math.round(Pastime.LENGTH[i]*1000));
 }
 private void sync(){
  if(held||closed)return;
  if(asleep||art.sign==Sign.GONE||art.sign==Sign.CRITICAL||art.sign==Sign.SICK)nap();
  else if(fallback!=null)fallback.show(Feedback.IDLE);else run("'idle'");
 }
 void reaction(Care kind,boolean declined,boolean bonded){
  removeCallbacks(settle);
  activity();art.start(kind,declined,bonded);invalidate();
  if(held)return;
  if(declined){if(fallback!=null)fallback.show(Feedback.IDLE);else run("'idle'");}
  else if(kind==Care.EAT){if(fallback!=null)fallback.show(Feedback.FOOD);else run("'food'");}
  else if(kind==Care.SLEEP)nap();
  else if(kind==Care.PAT||kind==Care.BATH||kind==Care.DRINK){
   if(fallback!=null)fallback.show(Feedback.PAT);else run("'pat'");
  }else wave();
  if(asleep||art.sign==Sign.SICK||art.sign==Sign.CRITICAL)postDelayed(settle,kind==Care.EAT?3900:2500);
 }
 protected void dispatchDraw(Canvas c){
  int side=getWidth();boolean gone=art.sign==Sign.GONE;
  if(side==0){super.dispatchDraw(c);return;}
  c.save();
  if(gone){
   c.translate(0,(float)Math.sin(SystemClock.uptimeMillis()*.0021)*side*.017f-side*.03f);
   c.saveLayerAlpha(0,0,side,side,132);
  }
  super.dispatchDraw(c);
  if(gone)c.restore();
  c.restore();
  if(!held&&free.move!=0){
   art.pastime(c,side,free.move,(SystemClock.uptimeMillis()-free.began)*.001f);
   if(isShown())postInvalidateDelayed(32);
  }
  boolean active=art.action!=null&&SystemClock.uptimeMillis()-art.began<2700;
  if(!held&&(active||art.sign!=Sign.WELL&&art.sign!=Sign.SLEEPING)){
   art.draw(c,side);
   if(isShown())postInvalidateDelayed(active?32:100);
  }
 }
 void grab(float x,float y,long t){activity();held=true;removeCallbacks(settle);if(fallback!=null)fallback.grab(x,y,t);else run("'held',"+x+","+y+","+t);}
 void pull(float x,float y,long t){if(fallback!=null)fallback.pull(x,y,t);else run("'pull',"+x+","+y+","+t);}
 void release(){held=false;activity();if(fallback!=null)fallback.release();else run("'land'");if(asleep||art.sign!=Sign.WELL)postDelayed(settle,1450);}
 void tap(boolean head){if(fallback!=null)fallback.tap(head);else run("'tap',"+head);}
 int seconds;
 void delay(int n){seconds=n;activity();}
 void nap(){if(fallback!=null)fallback.show(Feedback.SLEEP);else run("'nap'");}
 void wave(){activity();if(held||art.sign==Sign.GONE||asleep)return;if(art.sign==Sign.SICK||art.sign==Sign.CRITICAL)postDelayed(settle,1600);if(fallback!=null)fallback.show(Feedback.WAVE);else run("'wave'");}
}
