'use strict';
const gl=stage.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:true}),pen=fx.getContext('2d');
const clamp=(x,a=-1,b=1)=>Math.max(a,Math.min(b,x)),sin=Math.sin,exp=Math.exp;
const state={mode:'wave',time:0,angle:0,v:0,hair:0,hv:0,tilt:0,tv:0,lift:0,lv:0,
 stretch:0,energy:0,px:0,py:0,stamp:0,arousal:0,drop:0,landing:false};
const s=state;
let active=false,weights=Array(11).fill(0),last=0;
weights[3]=1;
function action(kind,x,y,stamp){
 if(kind==='pull'){
  if(s.mode!=='held')return;
  let dt=clamp((stamp-s.stamp)/1000,.008,.08),dx=x-s.px,dy=y-s.py;
  s.px=x;s.py=y;s.stamp=stamp;
  s.v=clamp(s.v+dx*.043,-5.5,5.5);
  s.energy=clamp(s.energy+Math.hypot(dx,dy)*.006,0,1);
  s.stretch=clamp(s.stretch-dy*.0018,-.075,.075);
  s.arousal=clamp(dx/dt/900);
  return;
 }
 if(kind==='pastime')s.play=x;
 if(kind==='held'){s.px=x;s.py=y;s.stamp=stamp;s.energy=.28;s.kick=0;}
 if(kind==='land'){s.landing=true;s.lv=Math.min(s.lv,-1.8);s.drop=Math.abs(s.angle);}
 if(kind==='tap')kind=s.mode==='nap'?'wave':x?'pat':'food';
 s.mode=kind;s.time=0;
}
window.action=action;
const eye=[.395,.420,.407,.403,.409,.408,.494,.417,.415,.421,.524];
const foot=[.954,.989,.989,.988,.988,.988,.984,.989,.989,.989,.987];
const h=[1.87,1.8,1.79,1.8,1.8,1.8,1.49,1.67,1.67,1.67,1.51];
function tick(dt){
 s.time+=dt;
 const end={wave:1.52,food:3.92,pat:2.1,land:1.45,idle:Infinity}[s.mode];
 if(s.time>end)action('idle');
 let t=s.time,held=s.mode==='held',landing=s.mode==='land',nap=s.mode==='nap';
 const game=s.mode==='pastime'?s.play:0;
 const period=[0,3.65,3.2,4,4.45,5.6,3.55][game];
 const strength=game?clamp(Math.min(t/.45,(period-t)/.5),0,1):0;
 const k=t*.96%1;
 const look=game===1?Math.tanh(3*sin(t*1.86)):game===2?.62*sin(t*2):game===3?.72*(1-4*k*(1-k)):
  game===4?.92*Math.cos(t*2.18):game===5?-.44+.15*sin(3*t):game===6?.87*sin(t*9.42):0;
 for(let z=dt;z>0;z-=.008){
  const d=Math.min(.008,z);
  s.energy*=exp(-3*d);s.arousal*=exp(-7*d);s.stretch*=exp(-10*d);
  s.v+=(-96*s.angle-(held?8:12)*s.v)*d;
  s.angle=clamp(s.angle+s.v*d,-.43,.43);
  s.hv+=(143*(clamp(3*s.angle+.27*s.v)-s.hair)-12*s.hv)*d;
  s.hair+=s.hv*d;
  let head=held?clamp(-1.7*s.angle-.5*s.arousal):s.mode==='pat'?.75*sin(t*5.2):nap?.5:.26*sin(t*1.9);
  if(game)head=look*strength;
  s.tv+=(110*(head-s.tilt)-14*s.tv)*d;s.tilt+=s.tv*d;
  s.lv+=((held?1:0)-s.lift)*132*d-(held?20:11)*s.lv*d;
  s.lift+=s.lv*d;
  if(landing&&s.landing&&s.lift<=0){s.landing=false;s.lift=0;s.lv=Math.abs(s.lv)*.29;}
 }
 const run=s.mode==='food'&&t<3.02;
 const beat=t%1.01;
 let id=0;
 switch(s.mode){
 case 'pastime':
  if(game===1)id=t>1.48&&t<1.67?1:0;
  if(game===2)id=t<.55?1:t<2.3?3:2;
  if(game===3)id=t<.35?0:t<3.2?3:2;
  if(game===4)id=t<2.55?0:t<3.55?3:1;
  if(game===5)id=t>2.25&&t<2.5?1:0;
  if(game===6)id=t<.38?1:t<2.86?(Math.floor(t*3)%2===0?3:2):0;
  break;
 case 'idle':if(t%4.35>2.36&&t%4.35<2.53)id=1;break;
 case 'wave':id=3;break;
 case 'pat':id=2;break;
 case 'food':id=run?(beat<.45?4:5):2;break;
 case 'nap':id=6;break;
 case 'held':id=7;if(s.energy>.70&&t>.22&&!s.kick){s.kick=s.angle>0?8:9;}if(s.energy<.22)s.kick=0;if(s.kick)id=s.kick;break;
 case 'land':id=s.landing&&t<.2?7:t<.83?10:3;break;
 }
 // Retain all visible poses on interruption so the current silhouette is continuous.
 let rate=id===1||weights[1]>.02?37:id===6||weights[6]>.05?8:held?22:16;
 let sum=0,H=0,E=0,B=0;
 for(let j=0;j<11;j++){
  weights[j]*=exp(-rate*dt);
  if(j===id)weights[j]+=1-exp(-rate*dt);
  if(weights[j]<.003)weights[j]=0;
  sum+=weights[j];
 }
 for(let j=0;j<11;j++){let w=weights[j]/=sum;H+=w*h[j];E+=w*eye[j];B+=w*foot[j];}
 const q=Math.max(0,t-.13),bounce=landing?.114*exp(-6*q)*sin(20*q):0;
 const breath=sin(performance.now()*.0025);
 let hop=(weights[3]*.072+weights[2]*.036)*Math.max(0,sin(t*8));
 if(game)hop=strength*(game===6?.12*Math.abs(sin(t*9.42)):game===2?.06*Math.max(0,sin((t-.45)*1.6)):0);
 let p=model.parameters.values;
 p[0]=clamp(s.tilt);p[1]=clamp(s.hair+.19*sin(performance.now()*.003));
 p[2]=held?sin(t*14)*(.72+.28*s.energy):run?-Math.cos(beat*6.22):sin(t*12);
 if(game)p[2]=game===3?1-2*k:game===2?sin(t*1.6):game===6?sin(t*9.42):sin(t*4);
 p[3]=breath;
 model.update();
 gl.clear(gl.COLOR_BUFFER_BIT);
 gl.uniform4f(body,H,B,E,s.angle*.82+.018*breath+(game?.09*s.tilt:0));
 gl.uniform4f(offset,.94-.23*s.lift-hop,s.stretch-bounce,s.lift,.2*bounce);
 let d=model.drawables;
 for(let j=0;j<11;j++)if(weights[j]){
  gl.uniform3f(frame,eye[j],foot[j],weights[j]);
  gl.bindTexture(gl.TEXTURE_2D,textures[d.textureIndices[j]]);
  gl.bindBuffer(gl.ARRAY_BUFFER,positions);
  gl.bufferData(gl.ARRAY_BUFFER,d.vertexPositions[j],gl.DYNAMIC_DRAW);
  gl.vertexAttribPointer(xy,2,gl.FLOAT,false,0,0);
  gl.bindBuffer(gl.ARRAY_BUFFER,uvs[j]);gl.vertexAttribPointer(uv,2,gl.FLOAT,false,0,0);
  gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,indices[j]);gl.drawElements(gl.TRIANGLES,d.indices[j].length,gl.UNSIGNED_SHORT,0);
 }
 pen.clearRect(0,0,200,200);
 if(nap||s.mode==='pat'||(s.mode==='food'&&!run)){
  for(let i=0;i<4;i++){
   let u=nap?(t*.46+i*.33)%1:(t-(run?0:s.mode==='food'?3:0)-i*.2)/1.1;
   if(u<0||u>1)continue;
   pen.globalAlpha=sin(u*Math.PI);pen.font='bold '+(12+9*u)+'px sans-serif';
   pen.fillStyle=nap?'#6675cc':'#ff6393';pen.strokeStyle='white';pen.lineWidth=2.5;
   let x=nap?149+u*23:(i%2?151:28)+sin(u*5)*7,y=nap?68-u*49:115-76*u;
   pen.strokeText(nap?'Z':'♥',x,y);pen.fillText(nap?'Z':'♥',x,y);
  }
 }
}
let model,moc,xy,uv,body,offset,frame,positions,uvs=[],indices=[],textures=[];
function buffer(type,data){let b=gl.createBuffer();gl.bindBuffer(type,b);gl.bufferData(type,data,gl.STATIC_DRAW);return b;}
function resize(){
 let n=Math.max(2,Math.min(1080,Math.round(innerWidth*devicePixelRatio)));
 stage.width=stage.height=fx.width=fx.height=n;gl.viewport(0,0,n,n);pen.setTransform(n/200,0,0,n/200,0,0);
}
async function init(){
 const conf=await (await fetch('Whale.model3.json')).json(),files=conf.FileReferences;
 const C=Live2DCubismCore;
 moc=C.Moc.fromArrayBuffer(await (await fetch(files.Moc)).arrayBuffer());
 model=C.Model.fromMoc(moc);model.update();
 const prog=gl.createProgram();
 function shader(type,code){let sh=gl.createShader(type);gl.shaderSource(sh,code);gl.compileShader(sh);
 if(!gl.getShaderParameter(sh,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(sh));gl.attachShader(prog,sh);}
 shader(gl.VERTEX_SHADER,`attribute vec2 xy,uv;varying mediump vec2 v;uniform vec4 body,offset;uniform mediump vec3 frame;
 void main(){
 v=vec2(uv.x,1.-uv.y);
 float f=.5+.5*xy.y;
 float y=f<frame.x?f*body.z/frame.x:body.z+(f-frame.x)*(body.y-body.z)/(frame.y-frame.x);
 vec2 a=vec2(xy.x*.5*body.x*(1.+offset.w),(y-body.y)*body.x*(1.+offset.y));
 float pivot=offset.z*1.23; a.y+=pivot;
 float c=cos(body.w),s=sin(body.w);
 a=mat2(c,s,-s,c)*a;
 gl_Position=vec4(a.x,-(a.y+offset.x-pivot),0.,1.);}`);
 shader(gl.FRAGMENT_SHADER,`precision mediump float;uniform sampler2D img;varying mediump vec2 v;uniform mediump vec3 frame;
 void main(){gl_FragColor=texture2D(img,v)*frame.z;}`);
 gl.linkProgram(prog);if(!gl.getProgramParameter(prog,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(prog));
 gl.useProgram(prog);
 xy=gl.getAttribLocation(prog,'xy');uv=gl.getAttribLocation(prog,'uv');
 gl.enableVertexAttribArray(xy);gl.enableVertexAttribArray(uv);
 body=gl.getUniformLocation(prog,'body');offset=gl.getUniformLocation(prog,'offset');frame=gl.getUniformLocation(prog,'frame');
 gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,true);
 textures=await Promise.all(files.Textures.map(async name=>{
  let im=new Image();await new Promise((ok,err)=>{im.onload=ok;im.onerror=err;im.src=name;});
  let b=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,b);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,im);
  gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR);
  for(let k of [gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T])gl.texParameteri(gl.TEXTURE_2D,k,gl.CLAMP_TO_EDGE);return b;}));
 positions=gl.createBuffer();
 for(let j=0;j<11;j++){uvs.push(buffer(gl.ARRAY_BUFFER,model.drawables.vertexUvs[j]));indices.push(buffer(gl.ELEMENT_ARRAY_BUFFER,model.drawables.indices[j]));}
 gl.enable(gl.BLEND);gl.blendFunc(gl.ONE,gl.ONE);
 resize();onresize=resize;active=true;
 function render(now){
  if(!active)return;
  if(now-last>=(s.mode==='nap'?66:s.mode==='idle'?30:0)){tick(clamp((now-last)*.001,.001,.066));last=now;}
  requestAnimationFrame(render);
 }
 render(performance.now());
 document.title='READY';
}
window.addEventListener('error',()=>document.title='FAILED');
stage.addEventListener('webglcontextlost',()=>document.title='FAILED');
init().catch(e=>{console.error(e);document.title='FAILED';});
