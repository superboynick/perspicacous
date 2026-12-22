(() => {
'use strict';
const $ = id => document.getElementById(id);
const data = window.RACES, tips = window.TIPS, bounds = window.BOUNDS;
const clip = $('clip'), canvas = $('map'), slider = $('scrub'), manual = $('manual');
const text = {
 title:['挑战录像','Rival tapes'], bell:['终钟','Last Bell'], snow:['雪盲','Whiteout'], port:['断层','Breakline'],
 mouse:['键鼠','Mouse'], arrows:['纯键盘','Keys only'], world:['世界','World'], course:['关卡','Course'],
 help:['操作说明  ?','Controls  ?'], guide:['挑战录像怎么用','Using the tapes'], close:['关闭','Close'],
 save:['保存幽灵','Save ghost'], follow:['跟随','Follow'], goal:['封印','Seals'], gate:['计时门','Gates'], drone:['无人机','Drones'],
 map:['关卡地形与实时路线，点击路线定位','Course and position. Click the route to seek.'],
 footage:['游戏内录制，中文界面','Game footage with Chinese HUD'], inputs:['按住的按键和鼠标增量','Held keys and mouse movement'],
 play:['播放  Space','Play  Space'], pause:['暂停  Space','Pause  Space'], restart:['重播  Space','Replay  Space'],
 prev:['上一次按下  [','Previous key press  ['],next:['下一次按下  ]','Next key press  ]'],
 seek:['按物理步定位','Seek by physics tick'],rate:['播放速度','Playback speed'],sound:['打开声音  M','Unmute  M'],muted:['静音  M','Mute  M'],
 expand:['全屏  F','Full screen  F'],minimize:['退出全屏  F','Exit full screen  F'],
 legs:['分段','Splits'], loop:['循环本段','Loop leg'],exit:['出口','Exit'], leg:['第','Leg '], tip:['练习点','Drill'],study:['慢看动作','Slow replay'],
 drag:['把','Drop'],import:['拖进游戏主菜单。回放按 I 看操作、B 接手，或按 V 从头竞速。','onto the game menu. In replay use I for inputs, B to take over or V to race from the start.'],
 pilot:['自动操作 · 60 Hz 输入 · 120 Hz 物理','Simulated inputs · 60 Hz controls · 120 Hz physics'],
 getGame:['下载游戏 · Windows x64','Download game · Windows x64'],
 unsupported:['未能读取影片。请完整解压，用 Chrome 或 Edge 打开。地图和按键可以单独播放。',
 'Video unavailable. Extract the whole folder and use Chrome or Edge. You can still play the map and key data.'],
 start:['起点','Start'],running:['移动','Moving'],done:['冲线','Finish'],shot:['开火','Fire'],dash:['冲刺','Dash'],jump:['跳跃','Jump'],slide:['滑铲','Slide'],
 hook:['牵引','Tether'],throw:['投掷','Throw'],demon:['化魔','Transform'],magnet:['磁吸','Magnet'],run:['奔跑','Run'],
 lo:['左转','Turn left'],ro:['右转','Turn right'],latch:['换向','Strafe'],lift:['借树弹跃','Tree kick'],boost:['加速','Boost'],
 catch:['接枪','Catch'],ride:['上轨','Rail'],wall:['跑墙','Wall run'],fan:['风口','Fan'],error:['无法进入全屏','Full screen unavailable'],
};
const prompts = [
 ['这 24 条 S 级路线由程序输入，每个世界 6 关。断层还能切换纯键盘路线。影片始终显示游戏的中文界面。',
  'These 24 S runs use simulated inputs. Choose any of six courses per world. Breakline also has a keyboard-only route. The footage uses a Chinese HUD.'],
 ['地图上，箭头指向视线方向，实线表示已经跑过的路线。点路线可以定位。下方波形表示水平速度，竖线标记分段，菱形标记练习点。点「慢看动作」从练习点前 0.8 秒开始半速播放。',
  'The arrow shows aim and the solid line marks distance covered. Click a path to seek. The graph shows horizontal speed, split lines and a diamond for the drill. Slow replay begins 0.8 seconds before the action at half speed.'],
 ['按键亮起表示按住。鼠标图中的点表示当前帧的移动量。影片每秒 60 帧，每帧涵盖两个物理步，最后一帧可能只有一步。停在奇数步时显示包含这个动作的第一幅画面。短于半秒的分段循环会带上前后的动作。',
  'Lit keys are held. The dot shows mouse motion. Each video frame covers two ticks, except a possible last half-frame. Pausing on an odd tick shows the first frame containing that action. Loops shorter than half a second include context.'],
 ['把保存的 .ctape 文件或 ghosts 文件夹里的原件拖进 CUTLINE 主菜单，按 V 竞速。按 B 可以从当前录像接手练习。重按 R 回到同一练习点。',
  'Drag a saved .ctape file or its original from ghosts onto the CUTLINE menu. Press V to race it, B to take over in a replay and R to retry the same practice point.']
];
const shortcuts = [
 ['Space','播放或暂停','Play or pause'],['[  ]','上一次或下一次按下','Previous or next key press'],
 [',  .','后退或前进一个物理步','Step one physics tick'],['←  →','后退或前进一秒','Back or forward one second'],
 ['A  D','上一段或下一段','Previous or next leg'],['Home  End','起点或终点','Start or finish'],
 ['M  F  L','声音、全屏、语言','Audio, full screen, language']
];
let lang = 'zh', world = 2, course = 1, keys = false, id, base, race, tip, colour;
let tick = 0, allDowns = [], downIndex = [], seenLeg = -1, lastKeys = -1, follow = false;
let playing = false, failed = false, raf = 0, resumeAt = 0, resumeTick = 0, serial = 0;
let frameRequest = null, lastPicture = 0;
let loopLeg = -1, lesson = null, viewport, shown = 0, displayedRate = 1;
const t = k => text[k][lang === 'zh' ? 0 : 1];
const tr = (cn,en) => lang === 'zh' ? cn : en;
const pad = n => String(n).padStart(2,'0');
const clamp = (v,a,b) => Math.max(a,Math.min(b,v));
const rgb = () => getComputedStyle(document.body).getPropertyValue('--accent').trim();
function stamp(n) {
 const ms = Math.round(n * 1000 / 120);
 return pad(Math.floor(ms/60000))+':'+pad(Math.floor(ms/1000)%60)+'.'+String(ms%1000).padStart(3,'0');
}
function label(node,value) {
 node.title = value;
 node.setAttribute('aria-label',value);
}
function active(node,value) { node.setAttribute('aria-pressed',String(value)); }
function icon(node,name) {
 const use = node.querySelector('use');
 if (use.getAttribute('href') !== '#'+name) use.setAttribute('href','#'+name);
 label(node,t(name));
}
function addButton(parent,body,action) {
 const button = document.createElement('button');
 button.textContent = body;
 button.onclick = action;
 parent.append(button);
 return button;
}
function makeGuide() {
 const wrap = $('instructions');
 wrap.replaceChildren();
 for (const [i,row] of prompts.entries()) {
   const p = document.createElement('p');
   p.textContent = tr(...row);
   wrap.append(p);
   if (i === 1) {
     const table = document.createElement('table');
     for (const [key,cn,en] of shortcuts) {
       const line = table.insertRow();
       line.insertCell().textContent = key;
       line.insertCell().textContent = tr(cn,en);
     }
     wrap.append(table);
   }
 }
}
function translate() {
 document.documentElement.lang = lang === 'zh' ? 'zh-CN' : 'en';
 document.querySelectorAll('[data-text]').forEach(n => n.textContent=t(n.dataset.text));
 document.querySelectorAll('[data-label]').forEach(n => label(n,t(n.dataset.label)));
 $('lang').textContent = tr('EN','中');
 label($('lang'),tr('English  L','切换中文  L'));
 makeGuide();
 titles();
 paint(true);
}
function startOf(i) { return i === 0 ? 0 : race.legs[i-1][0]; }
function legAt(q) {
 const index = race.legs.findIndex(([s]) => s>q);
 return index < 0 ? race.legs.length-1 : index;
}
function legName(leg) {
 const [,first,n,what] = leg;
 if (!n) return t('exit');
 return (n===first ? pad(n) : first+'–'+n) + (what==='EXIT' ? '✓' : '');
}
function titles() {
 const cn = lang === 'zh';
 $('menuPath').textContent = 'CUTLINE.exe · '+tr('同关 ','This course ')+world+' → '+course;
 document.title = 'CUTLINE • '+race[lang]+' • '+t('title');
 $('course').textContent = race[lang];
 $('alt').textContent = race[cn?'en':'zh'];
 $('scheme').hidden = world!==3;
 $('pointer').hidden = keys;
 $('turn').hidden = !keys;
 for (const n of $('worlds').children) active(n,Number(n.dataset.group)===world);
 for (let i=1; i<=6; i++) {
   const node = $('levels').children[i-1];
   active(node,i===course);
   label(node,pad(i)+' '+data[world+'-'+i][lang]);
 }
 active($('mouse'),!keys);
 active($('arrows'),keys);
 active($('follow'),follow);
 active($('repeat'),loopLeg>=0);
 $('legs').replaceChildren();
 const count=race.legs.length;
 $('legs').style.setProperty('--columns',count>12 ? Math.ceil(count/3) : count>6 ? Math.ceil(count/2) : count);
 race.legs.forEach((leg,index) => {
   const node = addButton($('legs'),legName(leg),()=>chooseLeg(index));
   const duration = stamp(leg[0]-startOf(index)).slice(3);
   label(node,tr('分段 ','Leg ')+legName(leg)+'   '+stamp(startOf(index))+' → '+stamp(leg[0])+'   ('+duration+' s)');
 });
 seenLeg = -1;
 $('final').textContent = stamp(race.ticks);
 $('target').textContent = '/ '+stamp(race.target*120);
 $('length').textContent = stamp(race.ticks);
 $('at').textContent = stamp(tip.tick);
 $('tip').textContent = tip[lang];
 $('file').textContent = id + '.ctape';
 for (const link of [$('file'),$('save')]) {
   link.href = 'ghosts/'+id+'.ctape';
   link.download = id+'.ctape';
 }
 $('csv').href = 'frames/'+id+'.csv';
 $('csv').download = id+'.csv';
 label($('csv'),id+'.csv');
 setIcons();
}
function setIcons() {
 const name = playing ? 'pause' : tick>=race.ticks ? 'restart':'play';
 icon($('go'),name);
 label($('cover'),t(name));
 icon($('speaker'),clip.muted ? 'sound':'muted');
 icon($('bigger'),document.fullscreenElement ? 'minimize':'expand');
 $('speaker').disabled = failed;
 $('previous').disabled = tick<=0;
 $('next').disabled = tick>=race.ticks;
}
function enter(m,n,k=false,at=0) {
 stop();
 lesson = null;
 world=m; course=n; keys=m===3 && k;
 base = m+'-'+n;
 id = base+(keys?'-keys':'');
 race = data[id]; tip = tips[id]; loopLeg = -1;
 document.body.dataset.world = m;
 colour = rgb();
 $('ground').src = 'maps/'+base+'.svg';
 slider.max = race.ticks;
 tick = clamp(at,0,race.ticks);
 failed = false;
 $('noVideo').hidden = true;
 allDowns = [];
 downIndex = [];
 let held = 0;
 for (const [index,input] of race.input.entries()) {
   const downs = input[2] & ~held;
   if (downs) allDowns.push(index*2+1);
   held=input[2];
   downIndex.push(downs);
 }
 clip.src = 'video/'+id+'.mp4';
 clip.load();
 titles();
 paint(true);
}
function buttonName(mask) {
 if (mask&128) return t(world===1?'demon':'magnet');
 if (mask&1024) return t(world===1?'hook':'throw');
 if (mask&512) return t('shot');
 if (mask&32) return t('dash');
 if (mask&16) return t('jump');
 if (mask&64) return t('slide');
 if (mask&2048) return t('lo');
 if (mask&4096) return t('ro');
 return t('running');
}
function describe() {
 if (tick===0 || tick===race.ticks) return t(tick===0?'start':'done');
 const initial = Math.floor((tick-1)/2);
 const down = downIndex[initial];
 if (down & ~15 && !(world===2 && down&16 && race.events.some(e=>e[0]===tick && e[1]==='CHARGED'))) return buttonName(down);
 const cue = race.events.findLast(e=>e[0]<=tick && tick-e[0]<30 && ['CHARGED','JUMP','BOOST','DEMON','PARRY','GRAPPLE','HUNT','FIRE','DASH','SLIDE'].includes(e[1]));
 if (cue) {
   const kind = cue[1];
   const pulling = downIndex[Math.floor((cue[0]-1)/2)]&128;
   const move = {DASH:'dash',GRAPPLE:['hook',pulling?'magnet':'throw','ride'][world-1],FIRE:'shot',
     JUMP:'jump',BOOST:['boost','catch','fan'][world-1],DEMON:'demon',SLIDE:'slide',
     CHARGED:world===2?'lift':null,PARRY:world===3?'wall':null,HUNT:null}[kind];
   if (move) return t(move);
 }
 return buttonName(race.input[initial][2] & (2048|4096|64));
}
function keyDisplay(row,force) {
 const [x,y,mask]=row;
 if (mask!==lastKeys || force) {
   const names = [];
   document.querySelectorAll('[data-bit]').forEach(key=>{
     const on=Boolean(mask & (1<<Number(key.dataset.bit)));
     key.classList.toggle('down',on);
     if (on) names.push(key.textContent);
   });
   $('board').setAttribute('aria-label',t('inputs')+' '+names.join(' + '));
   lastKeys=mask;
 }
 $('delta').textContent = 'X'+String(x).padStart(4)+'\nY'+String(y).padStart(4);
 $('dot').style.transform = 'translate('+clamp(x*1.25,-17,17)+'px,'+clamp(y*1.25,-17,17)+'px)';
}
function paint(force=false) {
 const n=tick, pos=race.pos[n], current=legAt(n);
 slider.value=n;
 slider.setAttribute('aria-valuetext',stamp(n)+' · '+n);
 $('wave').style.setProperty('--progress',100*n/race.ticks+'%');
 $('elapsed').textContent=stamp(n);
 $('tick').textContent=tr('步 ','TICK ')+n+' / '+race.ticks;
 $('height').textContent='Y '+(pos[1]/100).toFixed(1)+' m';
 $('speed').textContent=(pos[5]/100).toFixed(1);
 $('move').textContent=describe();
 keyDisplay(n===0?[0,0,0]:race.input[Math.floor((n-1)/2)],force);
 if (force || current!==seenLeg || n===race.ticks || shown===race.ticks) {
   const legs=race.legs;
   Array.from($('legs').children).forEach((button,index)=>{
     button.classList.toggle('done',legs[index][0]<=n);
     button.classList.toggle('here',index===current);
     if (index===current) button.setAttribute('aria-current','step');
     else button.removeAttribute('aria-current');
   });
   const done = legs.filter(leg=>leg[0]<=n && leg[2]).at(-1)?.[2] || 0;
   const total = legs.filter(leg=>leg[2]).at(-1)[2];
   $('goal').textContent = t(['goal','drone','gate'][world-1])+'   '+pad(done)+' / '+pad(total);
   seenLeg=current;
 }
 if (force || n===0 || shown===0 || n===race.ticks || shown===race.ticks) setIcons();
 shown=n;
 mapFrame();
 if (force) chart();
}

function fit(el) {
 const dpr = Math.min(3,window.devicePixelRatio||1), w=el.clientWidth, h=el.clientHeight;
 if (!w || !h) return null;
 const width = Math.round(w*dpr), height=Math.round(h*dpr);
 if (el.width!==width || el.height!==height) { el.width=width; el.height=height; }
 const ctx=el.getContext('2d');
 ctx.setTransform(width/w,0,0,height/h,0,0);
 ctx.clearRect(0,0,w,h);
 return {ctx,w,h};
}
function chart() {
 const panel = fit($('chart'));
 if (!panel) return;
 const {ctx:c,w,h}=panel, scale=w/race.ticks;
 c.beginPath();
 c.moveTo(0,h);
 for (let i=0; i<=race.ticks; i++) c.lineTo(i*scale,h-2-(h-8)*race.pos[i][5]/3400);
 const grad=c.createLinearGradient(0,1,0,h);
 grad.addColorStop(0,colour+'b0');
 grad.addColorStop(1,colour+'30');
 c.lineWidth=1.1; c.strokeStyle=colour; c.stroke();
 c.lineTo(w,h); c.closePath(); c.fillStyle=grad; c.fill();
 for (let i=0; i<race.legs.length; i++) {
   const n=race.legs[i][0];
   if (i===loopLeg) {
     c.fillStyle='#fffffc32'; c.fillRect(startOf(i)*scale,0,(n-startOf(i))*scale,h);
   }
   c.fillStyle='#d5dbe3aa'; c.fillRect(Math.round(n*scale),0,1,h);
   c.fillStyle='#f2f5f8'; c.fillRect(Math.round(n*scale)-1.5,h-5,4,5);
 }
 c.translate(tip.tick*scale,6); c.rotate(Math.PI/4);
 c.fillStyle=world===3?'#61eaff':'#ffce39';c.fillRect(-4,-4,8,8);
 c.strokeStyle='#111522';c.strokeRect(-4,-4,8,8);
}
function mapFrame() {
 const panel=fit(canvas);
 if (!panel) return;
 const {ctx:c,w,h}=panel;
 const [xmin,zmin,dx,dz] = bounds[base], points=race.pos, here=points[tick];
 const zoom = follow ? Math.max(1.85,Math.min(3.8,Math.max(dx,dz)/54)) : 1;
 const s=Math.min((w-16)/dx,(h-8)/dz)*zoom;
 const x0=w/2-s*(follow?here[0]/100:xmin+dx*.5);
 const y0=h/2-s*(follow?here[2]/100:zmin+dz*.5);
 viewport = {s,x0,y0};
 const vec = p=>[x0+s*p[0]/100,y0+s*p[2]/100];
 const image=$('ground').style;
 image.width=(dx*s)+'px';
 image.height=(dz*s)+'px';
 image.transform='translate('+(x0+xmin*s)+'px,'+(y0+zmin*s)+'px)';
 c.lineCap='round'; c.lineJoin='round';
 const factor=clamp(Math.min(w,h)/340,.68,1.24);
 function stroke(a,b,ink,width,dash) {
   if (a>=b) return;
   c.beginPath(); c.moveTo(...vec(points[a]));
   for(let i=a+4;i<b;i+=4) c.lineTo(...vec(points[i]));
   c.lineTo(...vec(points[b]));
   c.strokeStyle=ink; c.lineWidth=width*factor;
   if (dash) c.setLineDash([4*factor,5*factor]);
   c.stroke(); if (dash) c.setLineDash([]);
 }
 const dot=(x,y,r,fill,border='#0b0f16')=>{
   c.beginPath(); c.arc(x,y,r*factor,0,2*Math.PI); c.fillStyle=fill; c.fill();
   c.strokeStyle=border; c.lineWidth=1.6*factor; c.stroke();
 };
 stroke(0,race.ticks,'#080915cb',5.6);
 stroke(tick,race.ticks,'#f9f7e6d6',2.3,true);
 stroke(0,tick,colour,2.9);
 if (loopLeg>=0) stroke(startOf(loopLeg),race.legs[loopLeg][0],'#ffffff8c',4.5);
 // Objective positions are measured where the contact occurred. These
 // points can be away from the runner when a target was hit at range.
 const markers = world===3 ? race.legs.map(([n])=>[n,'',points[n][0],points[n][2]])
                         : race.events.filter(e=>e[1]===(world===2?'BREAK':'SEAL'));
 for (const [n,,x,z] of markers) {
   const a=x0+s*x/100, b=y0+s*z/100;
   if(n<=tick && tick-n<44 && world!==3) {
     c.beginPath(); c.moveTo(...vec(points[n])); c.lineTo(a,b);
     c.strokeStyle='#fff4b8'; c.lineWidth=1.3*factor; c.stroke();
   }
   dot(a,b,world===3?3.8:4.6,n<=tick?'#252a32':world===2?'#ff694f':world===1?'#48eafa':'#f0cb35',n<=tick?'#bfc8cb':'#0a0d12');
 }
 const [sx,sy]=vec(points[0]), [ex,ey]=vec(points.at(-1));
 dot(sx,sy,4.5,'#f1fbff');
 c.save(); c.translate(ex,ey); c.scale(factor,factor);
 c.rotate(Math.PI/4);c.fillStyle='#caff7f';c.strokeStyle='#0a0d12';c.lineWidth=2;
 c.fillRect(-5,-5,10,10);c.strokeRect(-5,-5,10,10);c.restore();
 const [px,py]=vec(here);
 c.translate(px,py); c.rotate(here[3]/10000); c.scale(factor,factor);
 c.beginPath(); c.moveTo(0,0); c.arc(0,0,47,-Math.PI*.5-.78,-Math.PI*.5+.78);
 c.closePath();
 const cone=c.createRadialGradient(0,0,2,0,0,47);
 cone.addColorStop(0,colour+'ac'); cone.addColorStop(1,colour+'00');
 c.fillStyle=cone;c.fill();
 c.beginPath();c.moveTo(0,-13);c.lineTo(8.6,9);c.lineTo(0,5.4);c.lineTo(-8.6,9);c.closePath();
 c.lineWidth=4.8;c.strokeStyle='#090d14';c.stroke();
 c.fillStyle=colour;c.fill();c.strokeStyle='#fff';c.lineWidth=1.2;c.stroke();
}
function pickMap(event) {
 if (!viewport) return;
 const box=canvas.getBoundingClientRect(),{s,x0,y0}=viewport;
 const x=event.clientX-box.left,y=event.clientY-box.top;
 let q=-1, dist=28**2;
 const mark = world===3 ? 'none':world===2?'BREAK':'SEAL';
 for (const [n,name,px,pz] of race.events) {
   if (name!==mark) continue;
   const d=(x0+px*s/100-x)**2+(y0+pz*s/100-y)**2;
   if (d<dist && d<12**2) {dist=d;q=n;}
 }
 if (q<0) for (const [index,p] of race.pos.entries()) {
   const d=(x0+p[0]*s/100-x)**2+(y0+p[2]*s/100-y)**2;
   if (d<dist) {dist=d;q=index;}
 }
 if (q>=0) seek(q);
}

function frameAt(q) {
 // Tick zero is a real frame. An odd final tick gets a dedicated final frame.
 return Math.ceil(q/2);
}
function sync() {
 if (!failed && clip.readyState>=1) clip.currentTime=(frameAt(tick)+.04)/60;
}
function speed(value) {
 displayedRate=value;
 clip.playbackRate=value;
 $('rate').value=String(value);
 resumeAt=performance.now();
 resumeTick=tick;
}
function restore() {
 if (lesson) {
   const userRate=lesson.rate;
   lesson=null;
   speed(userRate);
 }
}
function cancelPicture() {
 cancelAnimationFrame(raf);
 if (frameRequest!==null) {
   clip.cancelVideoFrameCallback(frameRequest);
   frameRequest=null;
 }
}
function nextPicture() {
 const turn=serial;
 if (!failed && typeof clip.requestVideoFrameCallback==='function') {
   frameRequest=clip.requestVideoFrameCallback((now,meta)=>{
     if (turn!==serial) return;
     frameRequest=null;
     lastPicture=now;
     track(now,Math.round(meta.mediaTime*120));
   });
 } else raf=requestAnimationFrame(track);
}
function stop() {
 serial++;
 playing=false;
 cancelPicture();
 clip.pause();
 restore();
 if (race) setIcons();
}
function loopBounds() {
 const a=startOf(loopLeg), b=race.legs[loopLeg][0];
 // A first shot can score on tick 1. Include context for very short legs.
 return b-a>=60 ? [a,b] : [Math.max(0,a-48),Math.min(race.ticks,b+72)];
}
function track(time,pictureTick) {
 if (!playing) return;
 const source=failed ? resumeTick+Math.max(0,time-resumeAt)*.12*displayedRate : (pictureTick??clip.currentTime*120+.01);
 const q=clamp(Math.floor(source),0,race.ticks);
 if (loopLeg>=0) {
   const [from,to]=loopBounds();
   if (q>=to || clip.ended && !failed) {
     tick=from;
     paint();
     begin();
     return;
   }
 }
 if (lesson && q>=lesson.end) {
   tick=lesson.end; stop(); sync(); paint(); return;
 }
 if (q>tick) { tick=q; paint(); }
 if (tick>=race.ticks || clip.ended && !failed) {
   tick=race.ticks; stop(); sync(); paint(); return;
 }
 nextPicture();
}
async function begin() {
 cancelPicture();
 const turn=++serial;
 playing=true;
 if (loopLeg>=0) {
   const [a,b]=loopBounds();
   if (tick<a || tick>=b) tick=a;
 } else if (tick===race.ticks) tick=0;
 setIcons(); paint(); sync();
 resumeAt=lastPicture=performance.now();resumeTick=tick;
 if (!failed) {
   clip.playbackRate=displayedRate;
   try { await clip.play(); }
   catch (error) {
     if (turn!==serial) return;
     if (clip.error && !failed) { noFilm();return; }
     if (!failed) {stop();return;}
   }
 }
 if (turn===serial && playing) nextPicture();
}
function playPause() {
 if (playing) stop();
 else begin();
}
function setLoop(value) {
 loopLeg=value;
 active($('repeat'),value>=0);
 chart();
}
function seek(n,keep=false) {
 stop();
 tick=clamp(Math.round(n),0,race.ticks);
 if (loopLeg>=0 && !keep) setLoop(-1);
 sync();paint();
}
function chooseLeg(index) {
 index=clamp(index,0,race.legs.length-1);
 if(loopLeg>=0) setLoop(index);
 seek(startOf(index),true);
}
function press(direction) {
 const next=direction<0 ? allDowns.findLast(n=>n<tick)??0 : allDowns.find(n=>n>tick)??race.ticks;
 seek(next);
}
function study() {
 seek(tip.tick-96);
 lesson={end:Math.min(tip.tick+144,race.ticks),rate:displayedRate};
 speed(.5);
 begin();
}
function noFilm() {
 failed=true;
 $('noVideo').hidden=false;
 const active=playing;
 stop(); setIcons();
 if (active) begin();
}
function switchLang() {
 lang=lang==='zh'?'en':'zh';
 translate();
}
function sound() { if (!failed) {clip.muted=!clip.muted;setIcons();} }
async function bigger() {
 try {
   if (document.fullscreenElement) await document.exitFullscreen();
   else await $('desk').requestFullscreen();
 } catch { label($('bigger'),t('error')); }
}
function setup() {
 for (const node of $('worlds').children) node.onclick=()=>enter(Number(node.dataset.group),course);
 for (let i=1; i<=6; i++) addButton($('levels'),pad(i),()=>enter(world,i,keys));
 $('mouse').onclick=()=>enter(3,course);
 $('arrows').onclick=()=>enter(3,course,true);
 $('lang').onclick=switchLang;
 $('close').onclick=()=>manual.close();
 $('help').onclick=()=>{stop();manual.showModal();};
 manual.onclick=e=>{if(e.target===manual) {
   const b=manual.getBoundingClientRect();
   if(e.clientX<b.left || e.clientX>b.right || e.clientY<b.top || e.clientY>b.bottom) manual.close();
 }};
 $('go').onclick=playPause;
 $('cover').onclick=playPause;
 $('bigger').onclick=bigger;
 $('speaker').onclick=sound;
 $('study').onclick=study;
 $('previous').onclick=()=>press(-1);
 $('next').onclick=()=>press(1);
 $('field').onclick=pickMap;
 $('repeat').onclick=()=>{
   if (loopLeg>=0) { setLoop(-1);mapFrame();return; }
   const leg=legAt(tick);
   stop(); setLoop(leg);tick=loopBounds()[0];begin();
 };
 $('follow').onclick=()=>{
   follow=!follow;
   active($('follow'),follow);
   mapFrame();
 };
 $('rate').onchange=e=>{
   const value=Number(e.target.value);
   lesson=null;
   speed(value);
 };
 slider.oninput=()=>seek(Number(slider.value));
 slider.onpointermove=e=>{
   if (e.pointerType==='touch') return;
   const b=slider.getBoundingClientRect(),x=clamp(e.clientX-b.left,0,b.width);
   $('probe').hidden=false;
   $('probe').textContent=stamp(Math.round(x/b.width*race.ticks));
   $('probe').style.left=clamp(x,38,b.width-38)+'px';
 };
 slider.onpointerleave=()=>{$('probe').hidden=true;};
 clip.addEventListener('loadedmetadata',()=>{
   if (clip.error || clip.readyState===0) return;
   clip.playbackRate=displayedRate;
   sync();
 });
 clip.addEventListener('error',()=>{if(clip.error) noFilm();});
 // When the player is visible, currentTime can lead the frame actually being
 // presented by hundreds of ms during a decode stall. Keep the map and keys
 // with the visible frame. Only fall back to the clock offscreen, where some
 // browsers stop scheduling video callbacks entirely.
 clip.addEventListener('timeupdate',()=>{
   if (playing && !failed && frameRequest!==null && !clip.seeking && performance.now()-lastPicture>350) {
     const rect=clip.getBoundingClientRect();
     if (rect.width>0 && rect.height>0 && rect.bottom>0 && rect.right>0 &&
         rect.top<innerHeight && rect.left<innerWidth) return;
     cancelPicture();
     track(performance.now());
   }
 });
 clip.addEventListener('ended',()=>{
   if (playing && !failed && clip.ended) {
     cancelPicture();
     track(performance.now(),race.ticks);
   }
 });
 document.addEventListener('visibilitychange',()=>{if(document.hidden) stop();});
 document.addEventListener('fullscreenchange',()=>{setIcons();mapFrame();chart();});
 document.addEventListener('keydown',e=>{
   if (manual.open || e.altKey || e.metaKey || e.ctrlKey || e.target.tagName==='SELECT') return;
   if (e.key===' ' && e.target.matches('button:focus-visible,a:focus-visible')) return;
   const key=e.key.toLowerCase();
   const actions = {
     ' ':playPause,'m':sound,'l':switchLang,'f':bigger,'?':()=>$('help').click(),
     'arrowleft':()=>seek(tick-120),'arrowright':()=>seek(tick+120),'home':()=>seek(0),'end':()=>seek(race.ticks),
     '.':()=>seek(tick+1),',':()=>seek(tick-1),'[':()=>press(-1),']':()=>press(1),
     'a':()=>chooseLeg(legAt(tick)-1),'d':()=>chooseLeg(legAt(tick)+1),
   };
   if (Object.hasOwn(actions,key)) {
     e.preventDefault();
     if (!e.repeat || ['arrowleft','arrowright','.',',','[',']','a','d'].includes(key)) actions[key]();
   }
 });
 const hash=location.hash.slice(1).split('@');
 const route=Object.hasOwn(data,hash[0]) ? hash[0] : '2-1';
 const start=/^\d+$/.test(hash[1]) ? Number(hash[1]) : 0;
 enter(Number(route[0]),Number(route[2]),route.endsWith('-keys'),start);
 translate();
 const resize=new ResizeObserver(()=>{mapFrame();chart();});
 resize.observe($('field'));resize.observe($('wave'));
}
setup();
})();
