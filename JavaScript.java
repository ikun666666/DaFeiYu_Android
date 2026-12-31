package studio.rice.whale;
import org.mozilla.javascript.*;

// No JNI, Java bindings, host objects, package loading, browser or network.
// Android also confines every run to an unprivileged isolated service.
final class JavaScript extends ContextFactory {
 private static final class Limit extends Error {}
 int remaining=2800000;
 @Override protected Context makeContext(){
  Context cx=super.makeContext();
  cx.setOptimizationLevel(-1);
  cx.setLanguageVersion(Context.VERSION_ES6);
  cx.setClassShutter(name->false);
  cx.setMaximumInterpreterStackDepth(160);
  cx.setInstructionObserverThreshold(5000);
  return cx;
 }
 @Override protected void observeInstructionCount(Context cx,int count){
  remaining-=count;
  if(remaining<0||Thread.currentThread().isInterrupted())throw new Limit();
 }
 static final String PRELUDE=
  "var __out = ''; function __line(){for(var i=0;i<arguments.length;i++){"+
  "var v=arguments[i]; __out+=(i?' ':'')+(typeof v==='object'?JSON.stringify(v):String(v));"+
  "if(__out.length>8000)throw new Error('输出超过 8000 字');}__out+='\\n';}"+
  "var console={log:__line,info:__line,warn:__line,error:__line,assert:assert};var print=__line;"+
  "function assert(x,m){if(!x)throw new Error(m||'断言失败');}";
 static String run(String program){return run(program,null);}
 static String run(String program,Ptc.Port port){
  if(program==null||program.trim().isEmpty()||program.length()>48000)return "错误：程序为空或超过 48000 字。";
  try{
   return new JavaScript().call(cx->{
    Scriptable scope=cx.initSafeStandardObjects();
    cx.evaluateString(scope,PRELUDE,"init",1,null);
    if(port!=null){
     BaseFunction read=new BaseFunction(scope,ScriptableObject.getFunctionPrototype(scope)){
      @Override public Object call(Context context,Scriptable parent,Scriptable self,Object[] args){
       if(args.length!=1||!(args[0] instanceof CharSequence))return "null";
       String request=Context.toString(args[0]);
       return request.length()>5600?"null":port.exchange(request);
      }
     };
     ScriptableObject.defineProperty(scope,"__read",read,ScriptableObject.READONLY|ScriptableObject.PERMANENT);
     cx.evaluateString(scope,Ptc.LIB,"helpers",1,null);
    }
    Object result=cx.evaluateString(scope,program,"main.js",1,null);
    String output=Context.toString(scope.get("__out",scope)).trim();
    if(output.isEmpty()&&result!=Undefined.instance)output=Context.toString(result);
    return "完成："+(output.isEmpty()?"未输出内容":Recall.cut(output,8000));
   });
  }catch(Limit|StackOverflowError e){return "错误：程序超过计算或递归限制。";}
  catch(RhinoException e){return "错误：第 "+e.lineNumber()+" 行 "+Recall.cut(e.details(),400);}
  catch(RuntimeException ex){return "错误：脚本运行失败。";}
 }
}
