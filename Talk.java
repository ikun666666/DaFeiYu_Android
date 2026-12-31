package studio.rice.whale;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.concurrent.*;
import org.json.JSONArray;

final class Talk {
 final Pet pet;
 final Voice voice;
 final Diagnostics logs;
 final MoveIntent moves=new MoveIntent();
 final Choices choices;
 final Controls controls;final Extensions extensions;final PhoneApps apps;final ScreenPilot screen;
 final Tasks tasks;final Hands hands;
 String draft="",lastReply="";
 MediaApi.FileData attached;
 TextView chip;
 Output preferences(){return new Output(settings.getString("output","auto"),settings.getString("voice","stella"));}
 void respond(String result,Output prefs,boolean spoken){
  if(prefs.changed&&prefs.persist)settings.edit().putString("output",prefs.mode).putString("voice",prefs.voice).apply();
  displayed=lastReply=result;
  if(pet.dock.parked())return;
  if(prefs.bubble()||!prefs.read(spoken))render(false);
  else {speech.dismiss();button();}
  if(prefs.read(spoken))voice.read(result,prefs.voice);
 }
 void transcribed(String words){
  String q=words.replaceFirst("[。！？!，,？.]+$","").trim();
  if(q.isEmpty()){say("没听清，请再说一次。");return;}
  if(q.matches("移除密钥|确认清空聊天记录|忘记.*")){say("删除操作请用文字确认。");return;}
  submit(q,true,null);
 }
 void pick(){
  draft=input.getText().toString();hide();
  try{Access.launch(pet,true);}catch(RuntimeException e){picked(null,"系统文件选择器不可用。");}
 }
 void picked(MediaApi.FileData file,String error){
  if(dead)return;
  if(file!=null)attached=file;
  if(error!=null)Toast.makeText(pet,error,Toast.LENGTH_LONG).show();
  if(root==null)open();
  if(root!=null){input.setText(draft);input.setSelection(input.length());refreshChip();}
  draft="";
 }
 void refreshChip(){
  if(chip==null)return;
  chip.setVisibility(attached==null?View.GONE:View.VISIBLE);
  chip.setText(attached==null?"":"发送至 DeepSeek · "+Recall.cut(attached.name,17)+"  ×");
  input.setHint(attached==null?"和大肥鱼说话…":"想问什么？");
 }

 final Speech speech;
 boolean compact,pending;
 final Diary diary;
 final Vault vault;
 final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService local=Executors.newSingleThreadExecutor(),net=Executors.newFixedThreadPool(2);
 LinearLayout root,bottom,keyRow;
 EditText input;
 TextView answer,send,link;
 ScrollView scroll;
 boolean secret,choosing,dead,waiting;
 String displayed="",query="";
 int page;
 volatile int serial;
 volatile Deep call;
 final String help="长按说话，松开发送，上滑取消。说“文字模式”“只朗读”“打开气泡”“换个声音”“自动输出”。双击输入文字，点＋选附件，轻点收起气泡，发“再说一遍”重看。\n发“记住 我喜欢喝茶”“我的记忆”“忘记 1”管理记忆。\n“查记录 茶”“聊天记录”“下一页”翻对话。\n“变大”“变小”“睡觉”“退出”在本机执行。\n“获取密钥”“查询余额”“移除密钥”“清空聊天记录”管理数据。\n“上下文状态”“缓存命中率”“上下文自动”“上下文 10 轮”“省钱模式”“详细模式”“闲置 3 分钟后睡觉”“大小 128”。";
 final android.content.SharedPreferences settings;
 boolean resumeSetup;
 String report="暂时没有完成的对话。";
 String day(){return new java.text.SimpleDateFormat("yyyyMMdd",java.util.Locale.ROOT).format(new java.util.Date());}
 long used(){return day().equals(settings.getString("date",""))?settings.getLong("tokens",0):0;}
 // Persist counts only, never prompts or cached model answers. Called on
 // the main thread for both foreground and background jobs. Missing usage
 // is excluded from the denominator, not misreported as zero cache hits.
 String lastCache="";
 enum Source {INTERACTIVE,WORK,AUTONOMOUS}
 void countUsage(Deep client){countUsage(client,Source.INTERACTIVE);}
 void countUsage(Deep client,Source source){
  Deep.Usage u=client.usage;
  if(client.tokens<=0&&u.calls==0)return;
  String today=day();
  boolean same=today.equals(settings.getString("date",""));
  long amount=same?settings.getLong("tokens",0):0;
  long hit=same?settings.getLong("cacheHit",0):0,miss=same?settings.getLong("cacheMiss",0):0;
  long work=same?settings.getLong("cacheWork",0):0,own=same?settings.getLong("cacheOwn",0):0;
  long output=same?settings.getLong("cacheOutput",0):0;
  if(source==Source.WORK)work+=u.miss;
  if(source==Source.AUTONOMOUS)own+=u.miss;
  int calls=same?settings.getInt("cacheCalls",0):0,measured=same?settings.getInt("cacheMeasured",0):0;
  settings.edit().putString("date",today).putLong("tokens",amount+client.tokens)
   .putLong("cacheHit",hit+u.hit).putLong("cacheMiss",miss+u.miss)
   .putLong("cacheWork",work).putLong("cacheOwn",own).putLong("cacheOutput",output+u.output)
   .putInt("cacheCalls",calls+u.calls).putInt("cacheMeasured",measured+u.measured).apply();
 }
 String cacheToday(){
  if(!day().equals(settings.getString("date",""))||settings.getInt("cacheCalls",0)==0)return "今日暂无缓存统计。";
  long h=settings.getLong("cacheHit",0),m=settings.getLong("cacheMiss",0);
  int known=settings.getInt("cacheMeasured",0),calls=settings.getInt("cacheCalls",0);
  return (known>0?"今日输入命中率 "+Deep.Usage.rate(h,m)+"，命中 "+h+"，未命中 "+m+" tokens，平均每次请求未命中 "+Math.round((double)m/known)+"。":"今日接口未返回缓存明细。")+
   (known<calls?"已返回明细 "+known+"/"+calls+" 次。":"");
 }
 String cacheBreakdown(){
  if(!day().equals(settings.getString("date",""))||settings.getInt("cacheMeasured",0)==0)return "";
  long work=settings.getLong("cacheWork",0),own=settings.getLong("cacheOwn",0);
  long directly=settings.getLong("cacheMiss",0)-work-own;
  return "\n其中对话和设置未命中 "+directly+"，交办任务 "+work+"，自主生活 "+own+"。今日记录输出 "+settings.getLong("cacheOutput",0)+" tokens。";
 }
 String cacheStatus(){
  return cacheToday()+cacheBreakdown()+(lastCache.isEmpty()?"":"\n"+lastCache)+"\n命中率只计算已收到缓存明细的输入。中断和语音等用量以平台账单为准。";
 }
 void setup(){
  if(root==null||compact){hide();resumeSetup=true;open();return;}
  attached=null;refreshChip();choosing=true;secret=false;
  input.setText("");input.clearFocus();
  bottom.setVisibility(View.GONE);keyRow.setVisibility(View.VISIBLE);
  keyRow.requestFocus();
  if(root.isAttachedToWindow())pet.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
  say("复制官网的完整密钥，点下方按钮验证并加密保存。仅点击时读取剪贴板。聊天和自主生活会按需把近期对话、经历与记忆发送给 DeepSeek，按官方 API 计费。发“暂停自主生活”可停止后台模型调用。");
 }
 void pasteKey(){
  if(!choosing||root==null||!root.hasWindowFocus()){say("请先点一下气泡，再点粘贴并验证。");return;}
  CharSequence raw=null;
  try{
   android.content.ClipData clip=pet.getSystemService(android.content.ClipboardManager.class).getPrimaryClip();
   if(clip!=null&&clip.getItemCount()==1)raw=clip.getItemAt(0).getText();
  }catch(SecurityException ignored){}
  if(raw==null){say("没有读到剪贴板文本。请在官网复制完整密钥，再点一次粘贴并验证。");return;}
  String key=KeyInput.parse(raw);
  if(key==null){say("请只复制一条 sk- 开头的完整密钥。剪贴板内容没有发送。");return;}
  setSecret(false);balance(key);
 }
 void keyboard(){
  final EditText field=input;
  field.requestFocus();field.postDelayed(()->{
   if(root!=null&&input==field&&!choosing&&field.hasFocus())
    pet.getSystemService(InputMethodManager.class).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
  },170);
 }
 void website(boolean keys){
  halt();hide();resumeSetup=keys;
  String url=keys?"https://platform.deepseek.com/api_keys":"https://platform.deepseek.com/";
  android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url))
   .addCategory(android.content.Intent.CATEGORY_BROWSABLE).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
  try{pet.startActivity(i);displayed="在官网管理账户。需要更换密钥时发“设置密钥”。";}
  catch(RuntimeException e){resumeSetup=false;displayed="无法打开浏览器，请访问 "+url;open();}
 }
 void balance(String fresh){
  halt();
  if(fresh==null&&!vault.configured()){say("还没有密钥，点上方“获取密钥”即可打开官网。");return;}
  int n=serial;Deep d=new Deep();call=d;waiting=true;
  say(fresh==null?"正在查询官方余额…":"正在验证新密钥，旧密钥暂时保留…");
  net.execute(()->{
   try{
    String text=d.balance(fresh==null?vault.read():fresh);
    main.post(()->{
     if(serial!=n)return;
     call=null;waiting=false;button();
     if(fresh==null){say(text);return;}
     task(()->{vault.save(fresh);diary.resetContext();main.post(()->pet.home.mind.resetAccount());settings.edit().remove("checked").remove("model").remove("effort").apply();choices.check();main.post(()->{if(n==serial)hide();});return "验证成功！双击我就能说话。"+text;});
    });
   }catch(Exception e){
    String reason=e instanceof Deep.Failure?e.getMessage():"未能连接余额接口，请稍后重试。";
    main.post(()->{
     if(serial!=n)return;
     waiting=false;call=null;
     if(fresh!=null&&root!=null)setup();
     say(reason+(fresh==null?"":"\n新密钥未保存，原配置不变。"));
    });
   }
  });
 }
 String status(){
  int count=settings.getInt("limit",-1);
  return choices.status()+"\n当前偏好 · "+settings.getString("mode","自动")+"\n上下文 · "+(count<0?"自动选择":"最多 "+count+" 轮")
   +"\n今日已记录 "+used()+" tokens（含完成的聊天和后台任务）。\n"+cacheToday()+"\n"+report+"\n发“上下文自动”恢复默认。";
 }
 boolean tune(String q){
  String t=q.replaceAll("[，。！ ]","");
  int n=Recall.number(t);
  if(n>=0){
   if(n>60){say("可以设为 0 到 60 轮，长对话还受字数预算限制。");return true;}
   settings.edit().putInt("limit",n).apply();
   say("已设为最多 "+n+" 轮，关闭额外的历史检索。长期记忆仍按相关性载入。");return true;
  }
  if(t.matches("上下文自动|自动上下文|你自己决定上下文|恢复自动|自动模式|省电模式|省钱模式|省[Tt]oken模式|简短模式|详细模式|详尽模式")){
   String mode=t.startsWith("省")||t.startsWith("简短")?"省电":t.startsWith("详")?"详尽":"自动";
   settings.edit().putString("mode",mode).remove("limit").apply();say(status());return true;
  }
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:闲置|睡眠时间|发呆)([0-9]{1,5})(秒|分钟)(?:后)?(?:睡觉|睡)?").matcher(t);
  if(m.matches()||t.equals("不自动睡觉")){
   int sec=t.equals("不自动睡觉")?0:Integer.parseInt(m.group(1))*(m.group(2).equals("分钟")?60:1);
   if(sec>86400||sec>0&&sec<5){say("请设置 5 秒到 24 小时之间的闲置时间。");return true;}
   settings.edit().putInt("nap",sec).apply();pet.view.delay(sec);
   say(sec==0?"我会保持清醒。":"闲置 "+sec+" 秒后我就睡觉。");return true;
  }
  m=java.util.regex.Pattern.compile("(?:大小|尺寸|身高)(?:调到|设为)?([0-9]{1,3})(?:dp)?").matcher(t);
  if(m.matches()){
   int size=Integer.parseInt(m.group(1));
   if(size<88||size>320){say("大小可以设为 88 到 320。");return true;}
   pet.change(size);say("现在大小是 "+size+" dp。");return true;
  }
  return false;
 }
 Talk(Pet p){pet=p;voice=new Voice(this);speech=new Speech(p);settings=p.getSharedPreferences("tuning",0);diary=new Diary(p);vault=new Vault(p);tasks=new Tasks(this);apps=new PhoneApps(this);screen=new ScreenPilot(this);extensions=new Extensions(this);controls=new Controls(this);hands=new Hands(this);choices=new Choices(this);logs=new Diagnostics(this);}
 int dp(int n){return pet.dp(n);}
 GradientDrawable shape(int color,int r){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(pet);v.setTextSize(size);v.setTextColor(color);v.setText(s);v.setGravity(Gravity.CENTER);return v;
 }
 void open(){
  if(hands.call)halt();
  hands.endCall();
  if(root!=null){hide();return;}
  compact=vault.configured()&&!resumeSetup;
  speech.dismiss();
  root=new LinearLayout(pet){
   public boolean dispatchKeyEventPreIme(KeyEvent e){
    if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)hide();return true;}
    return super.dispatchKeyEventPreIme(e);
   }
  };
  root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(6),dp(12),dp(10));
  root.setBackground(shape(0xfff5faff,20));
  LinearLayout top=new LinearLayout(pet);
  TextView title=label("大肥鱼",15,0xff284477);title.setGravity(Gravity.CENTER_VERTICAL);
  title.setTypeface(Typeface.DEFAULT_BOLD);
  top.addView(title,new LinearLayout.LayoutParams(0,dp(36),1));
  TextView tips=label("帮助",14,0xff315fba),close=label("×",24,0xff345789);
  link=label(vault.configured()?"开放平台":"获取密钥",14,0xff315fba);
  link.setOnClickListener(v->website(!vault.configured()||secret||choosing));
  top.addView(link,dp(76),dp(36));
  top.addView(tips,dp(56),dp(36));top.addView(close,dp(38),dp(36));root.addView(top);
  close.setOnClickListener(v->hide());tips.setOnClickListener(v->submit("帮助"));
  answer=label("",16,0xff1e3458);answer.setGravity(Gravity.START);answer.setTextIsSelectable(true);
  answer.setLineSpacing(dp(3),1);answer.setPadding(dp(3),0,dp(5),dp(8));
  scroll=new ScrollView(pet);scroll.addView(answer);
  root.addView(scroll,-1,Math.min(dp(133),Math.max(dp(62),pet.h/6)));
  bottom=new LinearLayout(pet);bottom.setGravity(Gravity.CENTER_VERTICAL);
  input=new EditText(pet);input.setTextSize(15);input.setTextColor(0xff163259);
  input.setHintTextColor(0xff58718e);input.setBackground(shape(0xffe3efff,17));input.setPadding(dp(11),0,dp(8),0);
  input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
  input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1800)});
  {
   TextView add=label("＋",23,0xff315fba);add.setContentDescription("添加附件");add.setOnClickListener(v->pick());
   bottom.addView(add,dp(39),dp(44));
   chip=label("",13,0xff284477);chip.setSingleLine();chip.setOnClickListener(v->{attached=null;refreshChip();});
   root.addView(chip,-1,dp(34));
  }
  bottom.addView(input,new LinearLayout.LayoutParams(0,dp(44),1));
  send=label("发送",15,Color.WHITE);send.setBackground(shape(0xff3564bb,17));
  LinearLayout.LayoutParams button=new LinearLayout.LayoutParams(dp(60),dp(44));button.leftMargin=dp(6);
  bottom.addView(send,button);root.addView(bottom);
  keyRow=new LinearLayout(pet);keyRow.setFocusableInTouchMode(true);
  TextView paste=label("粘贴并验证",16,Color.WHITE),manual=label("手动输入",14,0xff315fba);
  paste.setBackground(shape(0xff3564bb,17));
  paste.setOnClickListener(v->pasteKey());
  manual.setOnClickListener(v->{setSecret(true);say("手动输入完整密钥，点保存完成验证。");keyboard();});
  keyRow.addView(paste,new LinearLayout.LayoutParams(0,dp(46),1));
  keyRow.addView(manual,dp(94),dp(46));root.addView(keyRow);
  send.setOnClickListener(v->enter());
  input.setOnEditorActionListener((v,id,e)->{
   if(id==EditorInfo.IME_ACTION_SEND||(e!=null&&e.getKeyCode()==KeyEvent.KEYCODE_ENTER&&e.getAction()==KeyEvent.ACTION_DOWN)){enter();return true;}return false;});
  input.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){button();}
   public void afterTextChanged(Editable e){}
  });
  setSecret(false);refreshChip();
  if(compact){
   top.setVisibility(View.GONE);scroll.setVisibility(View.GONE);
   root.setPadding(dp(5),dp(4),dp(5),dp(4));
   root.setBackground(shape(0xfff6fbff,26));
   refreshChip();
   root.setOnTouchListener((v,e)->{
    if(e.getActionMasked()==MotionEvent.ACTION_OUTSIDE&&v==root){hide();return true;}
    return false;
   });
  }
  if(displayed.isEmpty()){
   if(vault.configured())displayed="我在呢，今天想聊什么？";
   else displayed="点上方“获取密钥”打开官网。创建并复制密钥后，回来双击我。已有密钥就发“设置密钥”。";
  }
  if(resumeSetup){resumeSetup=false;setup();}else if(!compact)render(false);
  WindowManager.LayoutParams q=new WindowManager.LayoutParams(Math.min(pet.w-dp(16),dp(compact?322:354)),-2,2038,
   WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|(compact?WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH:0),PixelFormat.TRANSLUCENT);
  q.gravity=Gravity.TOP|Gravity.LEFT;q.y=Math.max(dp(8),Math.min(pet.h/6,pet.p.y-dp(240)));
  q.x=Math.max(0,Math.min(pet.w-q.width,pet.p.x+pet.p.width/2-q.width/2));
  if(compact){
   Anchor a=new Anchor(pet.w,pet.h,pet.p.x,pet.p.y,pet.p.width,q.width,dp(attached==null?52:86),dp(6));
   q.x=a.x;q.y=Math.min(a.y,Math.max(dp(6),pet.h/2-dp(attached==null?74:108)));
  }
  q.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|(choosing?WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN:WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  try{pet.wm.addView(root,q);}catch(RuntimeException e){root=null;Toast.makeText(pet,"请检查悬浮窗权限",Toast.LENGTH_SHORT).show();return;}
  if(choosing)keyRow.requestFocus();else keyboard();
 }
 void button(){if(root!=null)send.setText(secret?"保存":waiting&&input.length()==0?"停止":"发送");}
 void setSecret(boolean yes){
  choosing=false;keyRow.setVisibility(View.GONE);bottom.setVisibility(View.VISIBLE);
  secret=yes;input.setText("");input.setSingleLine(true);
  input.setInputType(InputType.TYPE_CLASS_TEXT|(yes?InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS:0));
  input.setImeOptions(EditorInfo.IME_ACTION_SEND|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
  input.setHint(yes?"手动输入 API Key":"和我说说话…");button();
 }
 void hide(){
  if(root==null)return;
  if(secret||choosing){input.setText("");displayed="密钥没有更改。发“设置密钥”可重新输入。";}
  pet.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
  pet.wm.removeViewImmediate(root);root=null;secret=choosing=compact=false;
  if(pending&&!dead){pending=false;speech.display(displayed,waiting);}
 }
 void render(boolean end){
  if(dead)return;
  if(compact){button();pending=true;return;}
  if(root==null){speech.display(displayed,waiting);return;}
  button();answer.setText(displayed);
  scroll.post(()->{if(root!=null)scroll.scrollTo(0,end?answer.getHeight():0);});
 }
 void say(String text){displayed=text;render(false);}
 void halt(){
  screen.stop();
  hands.pause();
  voice.stop();
  if(waiting)logs.event("上次请求被中止");
  ++serial;waiting=false;
  Deep d=call;call=null;if(d!=null)d.stop();button();
 }
 void enter(){
  String q=input.getText().toString().trim();
  if(!secret&&!choosing&&attached!=null&&(!waiting||!q.isEmpty())){
   if(q.matches("(?s).*sk-[a-zA-Z0-9_-]{8,}.*")){Toast.makeText(pet,"请先移除密钥",Toast.LENGTH_SHORT).show();return;}
   MediaApi.FileData file=attached;attached=null;input.setText("");pending=false;hide();
   submit(q.isEmpty()?"请解读这个附件，概括重点。":q,false,file);return;
  }
  if(q.isEmpty()){if(waiting){if(compact)hide();halt();say("停下来了。");}return;}
  input.setText("");
  if(secret){
   if(KeyInput.parse(q)==null){say("请只粘贴以 sk- 开头的 DeepSeek API Key，点 × 取消。");return;}
   setSecret(false);balance(q);return;
  }
  if(compact){pending=false;hide();}
  submit(q);
 }
 interface Work{String get()throws Exception;}
 void task(Work work){
  int n=serial;local.execute(()->{
   try{String result=work.get();main.post(()->{if(serial==n)say(result);});}
   catch(Exception e){main.post(()->{if(serial==n)say("本地操作失败，请检查设备存储或重新设置密钥。");});}
  });
 }
 void localReply(Work work,Output prefs,boolean spoken){
  int n=serial;
  local.execute(()->{
   try{String text=work.get();main.post(()->{if(serial==n)respond(text,prefs,spoken);});}
   catch(Exception e){main.post(()->{if(serial==n)say("本地操作失败。");});}
  });
 }
 void action(String q,String outcome){
  if(q==null||hands.guest||dead)return;
  String prompt=Report.safe(q),reply="【设备回执】"+Report.safe(outcome);
  local.execute(()->{try{diary.log(prompt,reply);}catch(RuntimeException e){logs.event("未能写入操作结果");}});
 }
 void receipt(String q,String outcome,Output prefs,boolean spoken){
  action(q,outcome);respond(outcome,prefs,spoken);
 }
 void submit(String q){submit(q,false,null);}
 void submit(String q,boolean spoken,MediaApi.FileData file){
  if(pet.home!=null){
   pet.home.entered();
   if(pet.home.body.gone()){pet.home.reveal();return;}
  }
  halt();speech.dismiss();if(secret||choosing)setSecret(false);
  Output prefs=preferences();
  if(file!=null&&(hands.guest||hands.locked())){say("请主人解锁后再处理附件。");return;}
  if(file!=null&&q.matches("(?s).*(私密唤醒词|暗号|声纹).*")){say("请单独设置，不要附带文件。");return;}
  if(file==null){
  if(extensions.command(q,spoken))return;
  if(q.matches("(?s).*sk-[a-zA-Z0-9_-]{8,}.*")){say("疑似密钥，请发设置密钥。");return;}
  int reportType=Report.request(q);
  if(reportType!=0){
   if(hands.guest){say("访客模式不提供日志。");return;}
   logs.offer(reportType==2);return;
  }
  if(!hands.guest&&q.equals("清除日志")){if(spoken){say("请打字清除日志。");return;}logs.clear();say("已清除操作日志，聊天记录保留。");return;}
  if(!hands.guest)logs.event((spoken?(hands.call?"连续语音":"长按语音"):"文字")+" 输入 "+q.length()+" 字");
  if(hands.guest){if(!hands.command(q,spoken))visitor(q);return;}
  if(controls.command(q))return;
  if(screen.command(q))return;
  if(pet.foreground.command(q))return;
  if(pet.dock.island.waiting)pet.dock.island.stop();
  int duration=pet.dock.island.followUp(q,spoken);
  if(duration<0){say("可以设为1秒到24小时。");return;}
  if(duration>0){pet.dock.island.request(duration,q,spoken);return;}
  if(Berth.normalize(q,spoken).matches("开启系统岛|开启灵动岛|打开系统岛设置|打开灵动岛设置|打开实时活动设置|打开流体云设置")){pet.dock.island.settings();return;}
  int berth=moves.resolve(q,spoken,SystemClock.elapsedRealtime(),pet.p.x,pet.p.width,pet.w);
  if(berth==MoveIntent.STATUS){
   logs.event("状态查询 · "+pet.dock.island.permissions());
   receipt(q,pet.dock.island.status(),prefs,spoken);return;
  }
  if(berth==MoveIntent.RESULT){receipt(q,pet.dock.result(),prefs,spoken);return;}
  if(moves.seconds<0){say("上岛时间可以设为 1 秒到 24 小时。");return;}
  if(berth>0){
   logs.event("直接移动 · "+Berth.label(berth)+(moves.seconds>0?" "+moves.seconds+"秒":""));
   pet.dock.request(berth,moves.seconds,q,spoken);
   return;
  }
  if(hands.command(q,spoken))return;
  if(pet.home.mind.setting(q))return;
  if(q.equals("开启提醒通知")){Access.notifications(pet);return;}
  if(choices.command(q,spoken))return;
  if(prefs.local(q)){choices.setVoice(prefs,(prefs.persist?"记住啦！":"这次")+prefs.describe(),spoken);return;}
  if(q.equals("输出设置")||q.equals("输出状态")){respond(prefs.describe(),prefs,spoken);return;}
  if(q.equals("停止朗读")||q.equals("停一下")){say("已停止。");return;}
  if(q.equals("再说一遍")||q.equals("上一条回复")){respond(lastReply.isEmpty()?"还没有回复。":lastReply,prefs,spoken);return;}

  if(tune(q))return;
  switch(q){
   case "申请密钥":case "获取密钥":case "获取API":website(true);return;
   case "打开官网":case "开放平台":case "充值":website(false);return;
   case "查余额":case "余额":case "查询余额":balance(null);return;
   case "缓存命中率":case "缓存用量":case "缓存状态":case "查看缓存命中率":respond(cacheStatus(),prefs,spoken);return;
   case "上下文状态":case "上下文":case "用量":respond(status(),prefs,spoken);return;
   case "帮助":respond(Plan.HELP+"\n发“唤醒状态”“开启语音唤醒”“开始通话”“挂断”。\n"+help,prefs,spoken);return;
   case "设置密钥":case "设置API":case "设置 API":
    setup();return;
   case "移除密钥":pet.home.mind.resetAccount();hands.wake=false;hands.enroll=false;hands.endCall();tasks.command("停止所有任务",false);task(()->{vault.clear();diary.resetContext();main.post(()->{if(root!=null)link.setText("获取密钥");});return "密钥已移除。";});return;
   case "变大":case "放大":case "变小":case "缩小":
    pet.resize(q.endsWith("大"));respond(pet.large?"我变大啦！":"我缩小啦！",prefs,spoken);return;
   case "睡觉":case "睡觉吧":hide();pet.home.interact(Life.Care.SLEEP,true);return;
   case "退出":case "退出桌宠":hide();pet.stopSelf();return;
   case "清空聊天记录":say("将删除本机保存的全部对话，保留单独的记忆。发送“确认清空聊天记录”执行。");return;
   case "确认清空聊天记录":pet.home.mind.forget();lastReply="";report="聊天记录已清空。";task(()->{diary.clear();return "聊天记录已清空。";});return;
   case "我的记忆":case "你记得什么":task(diary::notes);return;
   case "运行状态":say("我是大肥鱼 v0.19，性格"+diary.trait+"。"+(vault.configured()?"已连接 DeepSeek。":"本地模式。")+"\n"+status());return;
  }
  if(apps.command(q,spoken))return;
  WorkOrder fileCmd=WorkOrder.local(q.trim().replaceFirst("[。！!]+$",""));
  if(fileCmd!=null){if(hands.locked()){say("请先解锁。");return;}respond(tasks.file(fileCmd,null,spoken),prefs,spoken);return;}
  String direct=tasks.command(q,spoken);
  if(direct!=null){if(q.startsWith("查看来源")||q.matches("查看页面|页面控件|看看当前页面|当前页面"))say(direct);else receipt(q,direct,prefs,spoken);return;}
  if(q.startsWith("记住")){String text=q.substring(2).replaceFirst("^[ ：:，,]+","");localReply(()->diary.remember(text),prefs,spoken);return;}
  if(q.matches("忘记\\s*#?[0-9]+")){task(()->diary.forget(q.replaceAll("[^0-9]","")));return;}
  if(q.startsWith("查记录")||q.equals("聊天记录")||q.equals("下一页")){
   if(q.equals("下一页"))page+=5;else{page=0;query=q.equals("聊天记录")?"":q.substring(3).trim();}
   String term=query;int off=page;task(()->diary.find(term,off));return;
  }
  }
  if(file!=null){
   WorkOrder task=Workspace.attached(q,file);
   if(task!=null){respond(tasks.file(task,file,spoken),prefs,spoken);return;}
  }
  if(!vault.configured()){say("还没有接通 DeepSeek。发“设置密钥”连接，或者点帮助试试本地功能。");return;}
  int limit=settings.getInt("limit",-1);String mode=settings.getString("mode","自动");
  boolean auto=file==null&&limit<0&&!mode.equals("省电");
  Deep d=choices.client(q,file!=null&&file.image());
  Catalog.Model info=choices.models.get(d.model);
  if(file!=null&&file.image()&&info!=null&&!info.image){say("当前模型未声明图片能力，请换用支持图片的模型。");return;}
  Recall plan=new Recall(q,limit,mode);
  plan.configure(d,info);
  int n=serial;call=d;waiting=true;
  logs.event("请求模型 "+d.model+" · 思考 "+d.effort);
  final boolean moving=file==null&&Report.canDock(q);
  final String episodes=pet.home.journal.recall(q,10);
  final String life=pet.home.context(q),activeTasks=tasks.activeTasks();
  final String actual=controls.summary()+"。"+pet.dock.result()+" "+pet.dock.island.permissions();
  final java.util.Set<String> models=new java.util.LinkedHashSet<>(choices.models.keySet());
  if(prefs.bubble())say(file==null?"我在想…":"正在处理附件…");else speech.dismiss();
  local.execute(()->{
   try{
    String token=vault.read();
    plan.live=new String[]{life,activeTasks,"最新作品（最多五件）"+diary.titles(5),"设备现状 "+actual,
     "输出 "+prefs.mode+" / "+prefs.voice+(prefs.read(spoken)?"。本次直接朗读，口语表达，除非用户要求详细，优先简短，不要表格。":"。本次不朗读。")};
    JSONArray messages=diary.context(q,plan,auto);
    if(file==null){extensions.prepare(d,q);ProgramTools.prepare(this,d,q,n,plan.turns,auto);}
    if(file==null)d.agent(q,plan.turns>0?diary.recentUser():null,prefs,models);
    if(d.stopped)return;
    net.execute(()->{
     MediaApi media=new MediaApi(d,token);
     try{
      if(file!=null)Workspace.attach(pet,media,messages,file,messages.getJSONObject(messages.length()-1).getString("content"));
      if(d.stopped)return;
      String result=d.answer(token,messages,plan,auto?(word,rows)->{
       JSONArray matched=new JSONArray(diary.recall(word,rows,plan.turns));
       return matched.put(episodes).toString();
      }:null,partial->main.post(()->{
       if(serial==n&&prefs.bubble()&&!moving&&d.rejected==null){displayed=partial;render(true);}
      }));
      main.post(()->{
       if(serial!=n)return;
       waiting=false;call=null;
       countUsage(d);
       lastCache=d.usage.measured>0?"上次聊天输入命中率 "+Deep.Usage.rate(d.usage.hit,d.usage.miss)+"，未命中 "+d.usage.miss+" tokens。":"上次聊天没有返回缓存明细。";
       report="上一轮 · "+plan.report()+(d.tokens>0?"\n接口用量 "+d.tokens+" tokens。":"");
       if(d.ptcReceipt!=null){logs.event(d.ptcReceipt);settings.edit().putString("lastPtc",d.ptcReceipt).apply();}
       if(d.rejected!=null)logs.event("工具校验失败，自动修正一次 · "+d.rejected);
       if(d.clarification!=null)logs.event("修正后仍未执行 · "+d.clarification);
       if(d.dockPosition!=null){
        int dest=Report.mode(d.dockPosition,pet.p.x,pet.p.width,pet.w);
        logs.event("模型调用移动工具 · "+Berth.label(dest));
        if(dest==0){say("没有识别出目标位置。");return;}
        pet.dock.request(dest,d.dockSeconds,q,spoken);return;
       }
       logs.event(d.intention!=null?"模型调用生活或作品工具":d.config!=null?"模型调用配置工具":d.jobs!=null?"模型分派任务":prefs.changed?"模型调整输出":"模型返回文字 · 未移动桌宠");
       if(d.self!=null){receipt(q,controls.apply(d.self,q),prefs,spoken);return;}
       if(d.screenAction!=null){screen.start(q,d.screenAction.equals("preview"));return;}
       if(d.apps!=null){apps.execute(d.apps,spoken);return;}
       if(d.work!=null){
        if(hands.guest||hands.locked()){say("请主人解锁后再处理文件。");return;}
        receipt(q,tasks.file(d.work,null,spoken),prefs,spoken);return;
       }
       if(d.intention!=null){
        perform(d.intention,q,prefs,spoken);return;
       }
       if(d.config!=null){
        String cmd=Catalog.instruction(d.config,q);
        if(cmd==null||!tune(cmd)&&!choices.command(cmd,spoken))say("暂未更改，发“模型列表”或“上下文状态”查看。");
        return;
       }
       if(d.validated!=null){
        for(Plan job:d.validated)logs.event("已校验任务 · "+job.kind);
        receipt(q,tasks.start(d.validated,spoken),prefs,spoken);return;
       }
       if((moving||d.rejected!=null)&&MoveIntent.claim(result)){
        logs.event("未调用工具，拦截未验证的完成回复");
        receipt(q,"这次没有执行操作。"+pet.dock.result(),prefs,spoken);return;
       }
       if(prefs.changed)choices.setVoice(prefs,result,spoken);else respond(result,prefs,spoken);
       local.execute(()->{try{diary.log(file==null?q:"[附件] "+q,result,plan);}catch(Exception e){main.post(()->{if(serial==n)say(result+"\n（本轮未能保存）");});}});
       if(root==null)pet.view.wave();
      });
     }catch(Exception e){fail(n,e instanceof Deep.Failure?e.getMessage():file==null?"这次连接中断了，检查网络后再试。":"附件处理失败，请检查格式、大小和网络。");}
     finally{if(!media.cleanup())main.post(()->{if(!dead)Toast.makeText(pet,"云端附件清理未确认，请检查开放平台文件。",Toast.LENGTH_LONG).show();});}
    });
   }catch(Exception e){fail(n,"无法读取密钥或记忆，请重新设置密钥后再试。");}
  });
 }
 void perform(Intentions intent,String q,Output prefs,boolean spoken){
  if(intent.kind.matches("cancel|progress")){
   receipt(q,tasks.manage(intent,q),prefs,spoken);return;
  }
  if(intent.kind.matches(Intentions.WORK)){
   receipt(q,tasks.workshop(intent,spoken),prefs,spoken);return;
  }
  if(intent.kind.equals("tray")){pet.home.reveal();return;}
  String event=pet.home.interact(Life.Care.valueOf(intent.kind.toUpperCase(java.util.Locale.ROOT)),true);
  action(q,event);
  if(!intent.words.isEmpty())respond(intent.words,prefs,spoken);
  else{speech.dismiss();displayed=lastReply=event;}
 }
 void fail(int n,String reason){main.post(()->{if(serial==n){logs.event("请求失败 · "+Report.safe(reason));waiting=false;call=null;say(reason);}});}
 void visitor(String q){
  int n=serial;Deep d=choices.client("",false);call=d;waiting=true;
  final java.util.List<String[]> recent=new java.util.ArrayList<>(hands.history);
  say("访客聊天 · 我在想…");
  net.execute(()->{
   try{
    JSONArray msgs=new JSONArray().put(Deep.message("system","你是安卓桌宠大肥鱼，当前是访客聊天。简短回答，无私人记忆和手机操作权限。"));
    for(String[] pair:recent)msgs.put(Deep.message("user",pair[0])).put(Deep.message("assistant",pair[1]));
    String result=d.stream(vault.read(),msgs.put(Deep.message("user",q)),450,false,t->{});
    main.post(()->{
     if(n!=serial)return;waiting=false;call=null;countUsage(d);
     hands.history.add(new String[]{q,result});if(hands.history.size()>4)hands.history.removeFirst();
     respond(result,preferences(),true);
    });
   }catch(Exception e){fail(n,"访客聊天连接中断。");}
  });
 }
 void destroy(){dead=true;controls.close();choices.close();tasks.close();hands.close();voice.close();speech.dismiss();halt();hide();net.shutdownNow();local.execute(diary::close);local.shutdown();}
}
