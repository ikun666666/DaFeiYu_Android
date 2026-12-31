package studio.rice.whale;
import android.media.*;
import android.os.*;
import android.app.*;
import com.k2fsa.sherpa.onnx.OnlineStream;
import java.io.*;
import java.util.*;
import org.json.*;

final class Hands {
 final Talk c;final ListenerModel model;
 boolean wake,call,guest,enroll,running,capturing;
 volatile int generation;
 long after;
 final ArrayDeque<String[]> history=new ArrayDeque<>();
 Hands(Talk chat){c=chat;model=new ListenerModel(chat.pet.getAssets());}
 String name(){return c.settings.getString("wakeName","你好大肥鱼");}
 boolean busy(){return capturing||call&&guest;}
 boolean locked(){return c.pet.getSystemService(KeyguardManager.class).isKeyguardLocked();}
 void pause(){
  generation++;running=capturing=false;
  after=SystemClock.elapsedRealtime()+450;
  c.main.removeCallbacks(tick);
  if(!c.dead&&(wake||call))c.main.postDelayed(tick,500);
 }
 void endCall(){
  call=guest=false;history.clear();pause();
 }
 void close(){
  wake=enroll=false;endCall();c.main.removeCallbacks(timeout);c.voice.recorder.execute(model::release);
 }
 final Runnable tick=this::poll;
 void poll(){
  if(c.dead||(!call&&!wake))return;
  c.main.removeCallbacks(tick);c.main.postDelayed(tick,220);
  if(c.pet.dock.parked()||locked()){
   if(call){c.halt();c.speech.dismiss();}
   if(call||running)endCall();
   return;
  }
  if(running)return;
  if(enroll||c.root!=null||c.voice.current!=null||c.waiting||c.voice.playback!=null){
   after=SystemClock.elapsedRealtime()+400;return;
  }
  if(SystemClock.elapsedRealtime()<after||!call&&!c.tasks.replies.isEmpty())return;
  running=true;capturing=call;int id=++generation;boolean listen=call;
  if(listen){
   if(c.speech.bubble==null||c.displayed.contains("接通啦"))c.speech.display("正在听 · 说“挂断”结束",true);
   else android.widget.Toast.makeText(c.pet,"正在听 · 说“挂断”结束",android.widget.Toast.LENGTH_SHORT).show();
  }
  c.voice.recorder.execute(()->listen(id,listen));
 }
 boolean command(String q,boolean spoken){
  if(q.matches("挂断|结束通话|结束对话|停止连续对话|拜拜|退出通话")){
   endCall();c.say(wake?"聊完啦，随时叫我。":"已结束通话。");return true;
  }
  if(q.matches("关闭语音唤醒|关闭唤醒|停止监听")){
   wake=enroll=false;endCall();c.voice.recorder.execute(model::release);c.say("已停止监听。");return true;
  }
  if(guest)return false;
  if(q.matches("唤醒状态|语音唤醒")){
   c.say((wake?"监听中":"未监听")+"，普通唤醒词是“"+name()+"”。\n"+(c.vault.has("phrase")?"已设置暗号":"未设暗号")+(c.vault.has("speaker")?"，声纹保险开启。":"。")+"\n发“开启语音唤醒”或“开始通话”。设置暗号请打字发“设置私密唤醒词”加4至8个汉字。");return true;
  }
  if(q.matches("开启语音唤醒|打开语音唤醒|开启唤醒|开始通话|打电话聊天|连续对话|开启连续对话|开始连续对话")){
   if(!c.vault.configured()){c.say("请先设置密钥。");return true;}
   if(!c.pet.micReady){
    try{Access.launch(c.pet,false);}catch(RuntimeException ignored){}
    c.say("请授权麦克风后再试一次。");return true;
   }
   if(q.contains("唤醒")){
    wake=true;endCall();c.say("解锁时在本机监听“"+name()+"”。等我显示正在听再说，问话会送到 DeepSeek。说“关闭唤醒”停止。");
   }else{call=true;pause();c.say("接通啦，看到正在听就可以说了。");}
   return true;
  }
  if(q.matches("开启声纹保险|录入声纹|记住我的声音|关闭声纹保险|取消声纹录入|清除私密唤醒词")){
   if(spoken){c.say("请打字管理声纹和私密唤醒词。");return true;}
   endCall();enroll=false;
   if(q.equals("取消声纹录入")){c.say("已取消。");return true;}
   if(q.startsWith("关闭")||q.startsWith("清除")){
    c.vault.remove("speaker");if(q.startsWith("清除"))c.vault.remove("phrase");c.say("已清除相应设置。");return true;
   }
   if(!c.vault.has("phrase")){c.say("请先打字设置私密唤醒词。");return true;}
   enroll=true;c.say("请在一分钟内长按我，自然说一句约 5 秒的话，松开即可。只在本机加密保存声音特征。");
   c.main.removeCallbacks(timeout);c.main.postDelayed(timeout,60000);return true;
  }
  if(q.matches("(?s).*(暗号|私密唤醒词|私人唤醒词|设置暗号|修改暗号|私密暗号|唤醒词改|唤醒词设|设置唤醒词|修改唤醒词|以后叫你).*")){
   boolean secret=q.contains("私")||q.contains("暗号");
   if(secret&&spoken){c.say("暗号请用文字设置。");return true;}
   String word=q.replaceAll("[，,\\s：:。]","").replaceFirst("^(请)?(把|将)?(设置|修改)?(私密|私人)?(唤醒词|暗号|以后叫你)(改成|改为|设为|设置为|是|叫)?","");
   if(word.equals(q)||!word.matches(secret?"[一-龥]{4,8}":"[一-龥]{3,8}")){
    c.say("普通唤醒词用3至8个汉字，私密用4至8个。请尽量避开多音字。");return true;
   }
   endCall();int epoch=c.serial;c.waiting=true;
   c.local.execute(()->{
    try{
     String t=model.tokens(word);
     String other=secret?model.tokens(name()):c.vault.has("phrase")?c.vault.read("phrase"):"";
     if(!other.isEmpty()&&(t.contains(other)||other.contains(t)))throw new IOException();
     if(secret)c.vault.save("phrase",t);else c.settings.edit().putString("wakeName",word).apply();
     c.main.post(()->{if(epoch!=c.serial)return;c.waiting=false;pause();
      if(secret)c.say("暗号已加密保存。普通唤醒进入访客聊天，私密唤醒可带入记忆。可打字发“开启声纹保险”。");
      else c.respond("以后叫我“"+word+"”就好。",c.preferences(),spoken);
     });
    }catch(Exception e){c.fail(epoch,"请换一个发音不同的常用中文短语。");}
   });return true;
  }
  return false;
 }
 final Runnable timeout=()->{if(enroll){enroll=false;}};
 void register(byte[] pcm){
  enroll=false;c.main.removeCallbacks(timeout);int epoch=c.serial;c.waiting=true;
  c.voice.recorder.execute(()->{
   try{
    if(pcm.length<80000||pcm.length>480000)throw new IOException();
    float[] f=new float[pcm.length/2];double energy=0;
    for(int i=0;i<f.length;i++){f[i]=((pcm[2*i]&255)|(pcm[2*i+1]<<8))/32768f;energy+=f[i]*f[i];}
    if(energy/f.length<.00001)throw new IOException();
    float[] vec=model.embed(f);
    if(epoch!=c.serial)return;
    c.vault.save("speaker",new JSONArray(vec).toString());
    c.main.post(()->{if(epoch==c.serial){c.waiting=false;c.say("声纹保险已开启。私密唤醒会同时比对声音，普通唤醒不受影响。");}});
   }catch(Exception|LinkageError e){c.fail(epoch,"未能录入，重新发“录入声纹”后长按说 3 到 10 秒。");}
  });
 }
 void listen(int id,boolean talking){
  AudioRecord mic=null;OnlineStream stream=null;
  try{
   if(id!=generation)return;
   boolean secret=c.vault.has("phrase"),verify=secret&&c.vault.has("speaker");
   if(!talking)stream=model.start(model.tokens(name())+" @public"+(secret?"/"+c.vault.read("phrase")+" @private":""));
   if(id!=generation)return;
   int min=AudioRecord.getMinBufferSize(16000,16,2);
   mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,16,2,Math.max(min*2,12800));
   mic.startRecording();if(mic.getRecordingState()!=3)throw new IOException();
   short[] block=new short[640];float[] audio=new float[640],ring=new float[48000];int cursor=0,used=0;
   Turn turn=new Turn();ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   while(id==generation){
    int n=mic.read(block,0,block.length);
    if(n!=block.length)throw new IOException();
    if(talking){
     for(short v:block){bytes.write(v);bytes.write(v>>8);}
     if(turn.add(block)){
      byte[] pcm=turn.active>=5?bytes.toByteArray():null;
      c.main.post(()->finish(id,pcm));return;
     }
    }else{
     for(int i=0;i<n;i++){
      audio[i]=block[i]/32768f;ring[cursor]=audio[i];cursor=(cursor+1)%ring.length;
     }
     used=Math.min(ring.length,used+n);
     String hit=model.check(stream,audio);
     if(!hit.equals("public")&&!hit.equals("private"))continue;
     if(hit.equals("private")&&verify){
      float[] f=new float[used];for(int i=0;i<used;i++)f[i]=ring[(cursor+ring.length-used+i)%ring.length];
      JSONArray saved=new JSONArray(c.vault.read("speaker"));float[] v=new float[saved.length()];
      for(int i=0;i<v.length;i++)v[i]=(float)saved.getDouble(i);
      if(!(Turn.similarity(model.embed(f),v)>=.45))continue;
     }
     c.main.post(()->{
      if(generation!=id||locked())return;
      call=true;guest=secret&&hit.equals("public");pause();c.pet.view.wave();c.say(guest?"访客聊天，稍等一下…":"我在。");
     });return;
    }
   }
  }catch(Exception|LinkageError e){
   c.main.post(()->{if(id==generation){wake=false;endCall();c.say("监听未能继续，请检查麦克风权限和占用情况。");}});
  }finally{
   if(mic!=null)mic.release();if(stream!=null)stream.release();
  }
 }
 void finish(int id,byte[] pcm){
  if(id!=generation)return;
  if(!guest)c.logs.event(pcm==null?"连续语音未检测到话音":"连续录音 "+pcm.length/32+" ms");
  if(pcm==null||locked()){endCall();c.say("本次通话结束。");return;}
  pause();c.waiting=true;c.speech.display("正在识别…",true);
  Deep d=new Deep();c.call=d;int epoch=c.serial;
  c.net.execute(()->{
   try{
    String words=new MediaApi(d,c.vault.read()).recognize(pcm);
    c.main.post(()->{
     if(epoch!=c.serial)return;c.waiting=false;c.call=null;
     if(locked()||words.isEmpty()){c.logs.event("锁屏或识别结果为空");endCall();c.speech.dismiss();return;}
     c.transcribed(words);
    });
   }catch(Exception e){c.main.post(()->{if(epoch==c.serial){endCall();c.waiting=false;c.call=null;c.logs.event("连续语音识别失败");c.say("语音识别中断，已结束通话。");}});}
  });
 }
}
