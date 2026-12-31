package studio.rice.whale;
import android.media.*;
import android.os.*;
import android.widget.Toast;
import java.io.*;
import java.util.concurrent.*;

final class Voice {
 final Talk chat;
 final ExecutorService recorder=Executors.newSingleThreadExecutor();
 final ExecutorService speaker=Executors.newSingleThreadExecutor();
 volatile Deep playback;
 volatile AudioTrack track;
 Session current;
 Voice(Talk c){chat=c;}
 void stop(){
  Deep p=playback;playback=null;if(p!=null){p.stop();chat.speech.finish(p);}
  AudioTrack a=track;
  if(a!=null)try{a.pause();a.flush();}catch(RuntimeException ignored){}
 }
 final ExecutorService synth=Executors.newSingleThreadExecutor();
 static final class Chunk {
  final Cues.Part part;final byte[] bytes;
  Chunk(Cues.Part p,byte[] b){part=p;bytes=b;}
 }
 static final Chunk DONE=new Chunk(null,null),FAILED=new Chunk(null,null);
 void offer(Deep job,BlockingQueue<Chunk> queue,Chunk chunk)throws Exception{
  while(!job.stopped)if(queue.offer(chunk,100,TimeUnit.MILLISECONDS))return;
  throw new InterruptedIOException();
 }
 void produce(Deep job,String text,String voice,BlockingQueue<Chunk> queue,boolean follow){
  try{
   MediaApi api=new MediaApi(job,chat.vault.read());
   for(Cues.Part part:follow?Cues.split(text):java.util.Collections.singletonList(new Cues.Part(text,0,text.length()))){
    if(job.stopped)return;
    api.speak(part.text,voice,in->{
     byte[] b=new byte[8192];int n,carry=0;boolean first=true;
     while(!job.stopped&&(n=in.read(b,carry,b.length-carry))!=-1){
      n+=carry;int size=n&~1;
      if(size>0){
       offer(job,queue,new Chunk(first?part:null,java.util.Arrays.copyOf(b,size)));
       first=false;
      }
      carry=n-size;if(carry!=0)b[0]=b[size];
     }
     if(first||carry!=0)throw new IOException();
    });
   }
   offer(job,queue,DONE);
  }catch(Exception error){
   try{offer(job,queue,FAILED);}catch(Exception ignored){}
  }
 }
 void read(String text,String voice){
  if(chat.dead)return;
  if(text.trim().isEmpty()||!chat.vault.configured()||chat.pet.getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC)==0){chat.say(text);return;}
  chat.hands.pause();stop();Deep job=new Deep();playback=job;
  chat.speech.follow(job,text);
  BlockingQueue<Chunk> queue=new ArrayBlockingQueue<>(36);
  boolean follow=chat.speech.following==job;
  synth.execute(()->produce(job,text,voice,queue,follow));
  speaker.execute(()->{
   boolean success=false;
   try{if(!job.stopped){play(job,queue);success=true;}}
   catch(Exception e){job.stop();}
   final boolean complete=success;
   chat.main.post(()->{
    if(playback!=job||chat.dead)return;
    playback=null;chat.speech.finish(job);
    if(!complete){chat.say(text);Toast.makeText(chat.pet,"朗读中断，已保留文字。",Toast.LENGTH_SHORT).show();}
   });
  });
 }
 void update(Deep job,AudioTrack a,Cues.Clock clock){
  Cues.Part next=clock.advance(a.getPlaybackHeadPosition());
  if(next!=null)chat.main.post(()->chat.speech.highlight(job,next));
 }
 void play(Deep job,BlockingQueue<Chunk> queue)throws Exception{
  int min=AudioTrack.getMinBufferSize(24000,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
  AudioTrack a=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
   .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
   .setBufferSizeInBytes(Math.max(min*2,16384)).setTransferMode(AudioTrack.MODE_STREAM).build();
  track=a;
  Cues.Clock clock=new Cues.Clock();
  try{
   if(job.stopped)return;
   a.play();int total=0;
   while(!job.stopped){
    Chunk ch=queue.poll(30,TimeUnit.MILLISECONDS);
    update(job,a,clock);
    if(ch==null)continue;
    if(ch==FAILED)throw new IOException();
    if(ch==DONE)break;
    if(ch.part!=null)clock.mark(total/2,ch.part);
    for(int used=0;!job.stopped&&used<ch.bytes.length;){
     int w=a.write(ch.bytes,used,ch.bytes.length-used,AudioTrack.WRITE_NON_BLOCKING);
     if(w<0)throw new IOException();
     if(w==0)Thread.sleep(9);
     used+=w;total+=w;update(job,a,clock);
    }
   }
   if(total==0&&!job.stopped)throw new IOException();
   long end=SystemClock.elapsedRealtime()+4000;
   while(!job.stopped&&a.getPlaybackHeadPosition()<total/2&&SystemClock.elapsedRealtime()<end){
    update(job,a,clock);Thread.sleep(20);
   }
   if(!job.stopped&&a.getPlaybackHeadPosition()<total/2)throw new IOException();
  }finally{track=null;a.release();}
 }
 void begin(){
  chat.hands.endCall();chat.halt();chat.hide();chat.speech.dismiss();
  if(!chat.vault.configured()){chat.say("请先双击设置 DeepSeek 密钥。");return;}
  if(!chat.pet.micReady||chat.pet.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
   try{Access.launch(chat.pet,false);}catch(RuntimeException e){chat.say("请在系统设置中允许麦克风，再长按。");}
   return;
  }
  Session s=new Session();current=s;recorder.execute(s);
 }
 void move(boolean cancel){
  if(current!=null&&current.cancel!=cancel){
   current.cancel=cancel;chat.speech.display(cancel?"松手取消":"正在听 · 松开发送 ↑ 取消",true);
  }
 }
 void end(boolean abort){
  Session s=current;if(s==null)return;
  current=null;s.cancel|=abort;s.ended=true;
  chat.speech.dismiss();
  if(!chat.dead)chat.speech.display(s.cancel?"已取消":"正在识别…",!s.cancel);
  if(s.finished)s.deliver();
 }
 final class Session implements Runnable{
  volatile boolean ended,cancel;
  final int serial=chat.serial;
  final boolean enrollment=chat.hands.enroll;
  final ByteArrayOutputStream out=new ByteArrayOutputStream();
  public void run(){
   AudioRecord mic=null;
   boolean failed=false;
   try{
    int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
    mic=new AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(6400,2*min));
    if(!ended){
     mic.startRecording();
     if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
     chat.main.post(()->{if(current==this){chat.pet.view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);chat.speech.display("正在听 · 松开发送 ↑ 取消",true);}});
     byte[] block=new byte[1280];long limit=SystemClock.elapsedRealtime()+60000;
     while(!ended&&SystemClock.elapsedRealtime()<limit&&out.size()<1920000){
      int n=mic.read(block,0,block.length,AudioRecord.READ_NON_BLOCKING);
      if(n<0)throw new IOException();
      if(n==0)Thread.sleep(10);else out.write(block,0,n);
     }
    }
   }catch(Exception e){failed=true;}
   finally{if(mic!=null){try{mic.stop();}catch(Exception ignored){}mic.release();}}
   boolean error=failed;
   chat.main.post(()->{
    finished=true;if(serial!=chat.serial||chat.dead)return;
    if(error){current=null;chat.pet.micReady=false;chat.say("麦克风未就绪，请重新长按授权。");return;}
    if(!ended){chat.speech.display("录音已到 60 秒 · 松开发送 ↑ 取消",true);return;}
    deliver();
   });

  }
  boolean sent,finished;
  void deliver(){
   if(sent||cancel||serial!=chat.serial||chat.dead)return;sent=true;
   if(enrollment){chat.hands.register(out.toByteArray());return;}
   chat.logs.event("长按录音 "+out.size()/32+" ms");
   if(out.size()<8000){chat.say("时间太短，请等震动后再说。");return;}
   Deep d=new Deep();chat.call=d;chat.waiting=true;
   chat.net.execute(()->{
    try{
     String q=new MediaApi(d,chat.vault.read()).recognize(out.toByteArray());
     chat.main.post(()->{
      if(chat.serial!=serial)return;
      chat.waiting=false;chat.call=null;
      if(q.isEmpty()){chat.logs.event("识别结果为空");chat.say("没听清，再说一次吧。");return;}
      chat.transcribed(q);
     });
    }catch(Exception e){chat.fail(serial,e instanceof Deep.Failure?e.getMessage():"语音识别失败，请检查网络后重试。");}
   });
  }
 }
 void close(){stop();end(true);recorder.shutdown();speaker.shutdownNow();synth.shutdownNow();}
}
