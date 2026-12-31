package studio.rice.whale;
import android.app.Service;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

// A fresh isolated UID for each binding. The watchdog is independent of the JS interpreter.
public final class ScriptService extends Service {
 private static final int RUN=IBinder.FIRST_CALL_TRANSACTION,READ=RUN+1;
 private final java.util.concurrent.atomic.AtomicBoolean used=new java.util.concurrent.atomic.AtomicBoolean();
 public IBinder onBind(Intent intent){
  return new Binder(){
   @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
    if(code!=RUN)return super.onTransact(code,data,reply,flags);
    if(!used.compareAndSet(false,true))return false;
    String script=data.readString();IBinder port=data.readStrongBinder();
    Thread timer=new Thread(()->{
     SystemClock.sleep(port==null?6500:16000);
     android.os.Process.killProcess(android.os.Process.myPid());
    },"isolate-timeout");
    timer.start();
    String result=JavaScript.run(script,port==null?null:req->read(port,req));
    reply.writeNoException();reply.writeString(result);return true;
   }
  };
 }
 static String read(IBinder port,String request){
  Parcel data=Parcel.obtain(),reply=Parcel.obtain();
  try{
   data.writeString(request);
   if(!port.transact(READ,data,reply,0))return "null";
   reply.readException();return reply.readString();
  }catch(RemoteException e){return "null";}
  finally{data.recycle();reply.recycle();}
 }
 static String execute(Context ctx,String program)throws Exception{return execute(ctx,program,null);}
 static String execute(Context ctx,String program,Ptc.Port port)throws Exception{
  if(program==null||program.length()>48000)return "错误：程序长度超过限制。";
  // No app storage, credentials, or Android objects cross this binder.
  ArrayBlockingQueue<IBinder> ready=new ArrayBlockingQueue<>(1);
  ServiceConnection connection=new ServiceConnection(){
   public void onServiceConnected(ComponentName name,IBinder binder){ready.offer(binder);}
   public void onServiceDisconnected(ComponentName name){}
  };
  Intent target=new Intent(ctx,ScriptService.class);
  if(!ctx.bindService(target,connection,Context.BIND_AUTO_CREATE))return "错误：无法启动隔离服务。";
  try{
   IBinder runner=ready.poll(14,TimeUnit.SECONDS);
   if(runner==null)return "错误：运行环境启动超时。";
   Parcel data=Parcel.obtain(),reply=Parcel.obtain();
   try{
    data.writeString(program);
    data.writeStrongBinder(port==null?null:new Binder(){
     @Override protected boolean onTransact(int code,Parcel input,Parcel out,int flags)throws RemoteException{
      if(code!=READ)return super.onTransact(code,input,out,flags);
      String response=port.exchange(input.readString());
      out.writeNoException();out.writeString(response);return true;
     }
    });
    if(!runner.transact(RUN,data,reply,0))return "错误：运行环境繁忙。";
    reply.readException();return reply.readString();
   }catch(RemoteException ex){return "错误：隔离进程超时或已退出。";}
   finally{data.recycle();reply.recycle();}
  }finally{ctx.unbindService(connection);}
 }
}
