/* The review around the screens: overview, one open screen, approvals. */
const KEY='budzy-review-1';
let R={ok:{},note:{},seed:'lagoon',theme:'auto'};
try{R={...R,...JSON.parse(localStorage.getItem(KEY)||'{}')};}catch{}
const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(R));}catch{}};
const sysDark=matchMedia('(prefers-color-scheme: dark)');
function applyTheme(){const h=document.documentElement,host=h.dataset.theme,dark=R.theme==='auto'?(host?host==='dark':sysDark.matches):R.theme==='dark';
  PAL[R.seed][dark?2:1].split(' ').forEach((x,i)=>{C[ROLES[i]]='#'+x;h.style.setProperty('--'+ROLES[i],'#'+x);});
  h.style.setProperty('--error',dark?'#ffb4ab':'#ba1a1a');h.style.setProperty('--bg',dark?C.surface:C.surfaceContainer);h.style.setProperty('--card',dark?C.surfaceContainer:`color-mix(in srgb,${C.surface} 45%,#fff)`);h.style.setProperty('--cardhi',dark?C.surfaceContainerHigh:`color-mix(in srgb,${C.surface} 30%,#fff)`);
  h.dataset.mode=dark?'dark':'light';h.style.colorScheme=dark?'dark':'light';
  $$('[data-seed]').forEach(b=>b.setAttribute('aria-checked',b.dataset.seed===R.seed));$$('[data-theme-t]').forEach(b=>{b.setAttribute('aria-label',dark?'Use light theme':'Use dark theme');$('.i',b).textContent=dark?'light_mode':'dark_mode';});
  $$('[data-seed]').forEach(b=>{const on=b.dataset.seed===R.seed;b.innerHTML=`<svg viewBox="-100 -100 200 200" aria-hidden="true"><path d="${path(on?SH.cookie9:SH.circle,on?94:76)}" fill="#${PAL[b.dataset.seed][dark?2:1].split(' ')[0]}"/></svg>`;});
  if(headR){headR.tint();drawHeads(document);}}
sysDark.addEventListener('change',applyTheme);
new MutationObserver(applyTheme).observe(document.documentElement,{attributes:true,attributeFilter:['data-theme']});
const tools=()=>`<div class="swatches" role="radiogroup" aria-label="Wallpaper color">${Object.entries(PAL).map(([k,p])=>`<button role="radio" data-seed="${k}" aria-label="${p[0]}"></button>`).join('')}</div>${ib('dark_mode','Use dark theme','data-theme-t','on')}`;
document.addEventListener('click',e=>{const s=e.target.closest('[data-seed]'),t=e.target.closest('[data-theme-t]');if(s)R.seed=s.dataset.seed;else if(t)R.theme=document.documentElement.dataset.mode==='dark'?'light':'dark';else return;save();applyTheme();});

/* press feedback on everything you can tap */
const press=new WeakMap();
document.addEventListener('pointerdown',e=>{const b=e.target.closest('button,.th');if(!b||b.disabled||b.classList.contains('grip'))return;let s=press.get(b);if(!s){s=new Spring(1,'fast',v=>b.style.scale=v===1?'':v.toFixed(4));press.set(b,s);}s.to(b.offsetWidth>240?.975:.94);const up=()=>{s.to(1);removeEventListener('pointerup',up);removeEventListener('pointercancel',up);};addEventListener('pointerup',up);addEventListener('pointercancel',up);});

/* overview */
const views=SC.reduce((n,s)=>n+(s.states||[1]).length,0);
$('#lead').textContent=`${SC.length} screens and dialogs, ${views} states. Open one, play with it, then approve it or write what you want changed.`;
$('#tools').innerHTML=tools();
$('#heroart').innerHTML=shape('cookie9')+pair(1.25);
turn($('.top'),{});
$('#groups').innerHTML=GROUPS.map(([g,t,p])=>`<section class="grp"><h2 class="wide">${t}</h2><p>${p}</p><div class="grid">${SC.filter(s=>s.g===g).map(s=>`<div class="th" data-th="${s.id}"><div class="box" inert><div></div></div><b>${s.t}</b><small></small><a href="#${s.id}" aria-label="Open ${s.t}"></a></div>`).join('')}</div></section>`).join('');
const strip=h=>h.replace(/ id="[^"]*"/g,'');
const io=new IntersectionObserver(es=>es.forEach(e=>{if(!e.isIntersecting)return;io.unobserve(e.target);const s=by(e.target.dataset.th),d=$('.box>div',e.target);d.innerHTML=s.html((s.states||[''])[0]);s.draw&&s.draw(d);$$('[id]',d).forEach(n=>n.removeAttribute('id'));$$('.bud',d).forEach(b=>frameTo(b,7));drawHeads(d);}),{rootMargin:'500px'});
const ro=new ResizeObserver(es=>es.forEach(e=>{$('div',e.target).style.transform=`scale(${e.contentRect.width/390})`;}));
$$('.th').forEach(t=>{io.observe(t);ro.observe($('.box',t));});
function paint(){let n=0,c=0;$$('.th').forEach(t=>{const id=t.dataset.th,s=by(id),ok=R.ok[id],nt=(R.note[id]||'').trim();n+=!!ok;c+=!!nt;t.classList.toggle('ok',!!ok&&!nt);t.classList.toggle('chg',!!nt);$('small',t).textContent=nt?'Change asked for':ok?'Approved':s.done?'In the app':(s.states?`${s.states.length} states`:'');});
  $('#count').textContent=`${n} of ${SC.length} approved`;$('#copy').hidden=!(n||c);}
const summary=()=>{const ok=SC.filter(s=>R.ok[s.id]&&!(R.note[s.id]||'').trim()).map(s=>s.t),ch=SC.filter(s=>(R.note[s.id]||'').trim());return `Budzy screens review\n${ok.length===SC.length?'Approved: all of them':'Approved: '+(ok.join(', ')||'none yet')}${ch.length?'\nChanges:\n'+ch.map(s=>`- ${s.t}: ${R.note[s.id].trim()}`).join('\n'):''}`;};
$('#copy').onclick=async()=>{const l=$('#copy span:last-child');try{await navigator.clipboard.writeText(summary());l.textContent='Copied, paste it in the chat';}catch{$('#out').hidden=false;$('#out textarea').value=summary();$('#out textarea').select();}setTimeout(()=>l.textContent='Copy review',2600);};
$('#out button').onclick=()=>$('#out').hidden=true;

/* one open screen */
const phone=$('#phone'),panel=$('#panel');let cur=null,st='',timers=[],back=0;
const tt=new Spring(0,'fast',v=>{const t=$('.toast',phone);if(!t)return;t.style.visibility=v>.01?'visible':'hidden';t.style.opacity=clamp(v*1.4,0,1);t.style.transform=`translate(-50%,${(1-v)*28}px) scale(${.92+.08*v})`;});let th;
const X={tick:f=>ticks.add(f),later:(f,ms)=>timers.push(setTimeout(f,reduce.matches?0:ms)),set:s=>show(cur.id,s),hook,sorts:()=>$$('[data-sort]',phone).forEach(sorts),
  toast(m,undo){const t=$('.toast',phone);$('span',t).textContent=m;const b=$('button',t);b.hidden=!undo;b.onclick=()=>{typeof undo==='function'&&undo();tt.to(0);};tt.to(1);clearTimeout(th);th=setTimeout(()=>tt.to(0),undo?4500:2600);}};
const on=(b,f)=>b.addEventListener('click',f);
function hook(r){
  $$('[data-go]',r).forEach(b=>{if(!b.closest('.under'))on(b,()=>{if(b.closest('.sheet,.dlg,.menu')||b.classList.contains('scrim'))leave(()=>location.hash=b.dataset.go);else location.hash=b.dataset.go;});});
  $$('[data-st]',r).forEach(b=>on(b,()=>show(cur.id,b.dataset.st)));
  $$('[data-toast]',r).forEach(b=>on(b,()=>X.toast(b.dataset.toast,'undo' in b.dataset)));
  $$('[data-refresh]',r).forEach(b=>{const s=new Spring(0,[.55,140],v=>$('.i',b).style.rotate=v+'deg',.1);on(b,()=>{s.to(s.t+360);$$('.sheet .row',phone).forEach((q,i)=>{const z=new Spring(0,'std',v=>{q.style.opacity=clamp(v,0,1);q.style.translate=`0 ${(1-v)*14}px`;});if(!reduce.matches)X.later(()=>z.to(1),i*60);else z.set(1);});});});
  $$('[data-sw]',r).forEach(b=>{if(b._w)return;b._w=1;const s=new Spring(b.getAttribute('aria-checked')==='true'?1:0,'fast',v=>b.style.setProperty('--v',v));on(b,()=>{const v=b.getAttribute('aria-checked')!=='true';b.setAttribute('aria-checked',v);s.to(v?1:0);const c=b.closest('[data-item],.card');});});
  $$('[data-pick]',r).forEach(b=>on(b,()=>{const g=b.closest('[role=radiogroup]')||b.parentNode;$$('[data-pick]',g).forEach(c=>{c.classList.toggle('sel',c===b);c.setAttribute('aria-checked',c===b);});new Spring(.7,'fast',v=>$('.radio',b).style.scale=v).to(1);}));
  $$('[data-seg]',r).forEach(g=>{const B=$$('button',g),G=B.map((b,i)=>new Spring(b.getAttribute('aria-checked')==='true'?1.3:1,'fast',v=>b.style.flexGrow=v)),Q=B.map(b=>new Spring(b.getAttribute('aria-checked')==='true'?28:14,'fast',v=>b.style.borderRadius=Math.max(6,v)+'px',.05));
    B.forEach((b,i)=>on(b,()=>B.forEach((c,j)=>{c.setAttribute('aria-checked',i===j);G[j].to(i===j?1.3:1);Q[j].to(i===j?28:14);const ic=$('.i',c);ic&&ic.classList.toggle('f',i===j);})));});
  $$('[data-seg2]',r).forEach(g=>{const B=$$('button',g),Q=B.map(b=>new Spring(b.getAttribute('aria-checked')==='true'?30:14,'fast',v=>b.style.borderRadius=Math.max(6,v)+'px',.05));B.forEach((b,i)=>on(b,()=>B.forEach((c,j)=>{c.setAttribute('aria-checked',i===j);Q[j].to(i===j?30:14);})));});
  $$('.sl',r).forEach(s=>{const i=$('input',s),p=()=>(i.value-i.min)/(i.max-i.min),z=new Spring(p(),'fast',v=>s.style.setProperty('--p',clamp(v,0,1)));i.addEventListener('input',()=>{z.to(p());const o=s.parentNode.querySelector('[data-o]');if(o)o.textContent=i.dataset.f==='ms'?i.value+' ms':`By ${i.value}%`;});});
}
/* drag to reorder: the finger owns the held item, springs move the rest */
function sorts(box){const items=()=>$$(':scope>[data-item]',box);items().forEach(el=>{if(el._s)return;el._s=new Spring(0,'std',v=>el.style.translate=`0 ${v}px`,.05);const l=new Spring(1,'fast',v=>el.style.scale=v),g=$('.grip',el);let id=null,y0;
  const swap=(a,after)=>{const old=new Map(items().map(e=>[e,e.offsetTop]));after?a.after(el):a.before(el);items().forEach(e=>{const d=old.get(e)-e.offsetTop;if(!d)return;if(e===el){y0-=d;}else{e._s.v+=d;e._s.to(0);}});};
  g.onpointerdown=e=>{if(id!==null)return;id=e.pointerId;g.setPointerCapture(id);y0=e.clientY;el.classList.add('held');l.to(1.035);};
  g.onpointermove=e=>{if(e.pointerId!==id)return;const y=e.clientY-y0;const p=el.previousElementSibling,n=el.nextElementSibling;if(n&&y>n.offsetHeight*.6)swap(n,1);else if(p&&y<-p.offsetHeight*.6)swap(p,0);live.delete(el._s);el._s.v=e.clientY-y0;el._s.t=el._s.v;el._s.fn(el._s.v);};
  g.onpointerup=g.onpointercancel=()=>{if(id===null)return;id=null;el._s.to(0,0);l.to(1);setTimeout(()=>el.classList.remove('held'),250);};
  g.onkeydown=e=>{const d={ArrowUp:-1,ArrowDown:1}[e.key];if(!d)return;e.preventDefault();const s=d<0?el.previousElementSibling:el.nextElementSibling;if(s){d<0?s.before(el):s.after(el);g.focus();}};});}
function leave(then){const s=$('.sheet,.dlg,.menu',phone),c=$('.scrim',phone);if(!s||reduce.matches)return then();let done=0;const sh=s.classList.contains('sheet'),z=new Spring(1,sh?[1,420]:[1,900],v=>{sheetAt(s,v);c.style.opacity=.42*clamp(v,0,1);if(v<.03)end();}),end=()=>{if(done)return;done=1;live.delete(z);then();};z.to(0);timers.push(setTimeout(end,320));}
const sheetAt=(s,v)=>{if(s.classList.contains('sheet'))s.style.transform=`translateY(${(1-v)*100}%)`;else if(s.classList.contains('menu')){s.style.transform=`scale(${.82+.18*v})`;s.style.opacity=clamp(v*1.3,0,1);}else{s.style.transform=`scale(${.86+.14*v})`;s.style.opacity=clamp(v*1.3,0,1);}};
function enter(fresh){const s=$('.sheet,.dlg,.menu',phone);if(reduce.matches)return;
  if(s&&fresh){const c=$('.scrim',phone);sheetAt(s,0);c.style.opacity=0;new Spring(0,s.classList.contains('sheet')?'std':[.72,480],v=>{sheetAt(s,v);c.style.opacity=.42*clamp(v,0,1);}).to(1);}
  else{const L=s?[...$('.scroll',s)?.children||[]]:$$('.scr>*',phone);L.slice(0,9).forEach((e,i)=>{if(e.classList.contains('bar'))return;const z=new Spring(0,'std',v=>{e.style.translate=v===1?'':`0 ${(1-v)*30}px`;e.style.opacity=v===1?'':clamp(v,0,1);});z.set(0);timers.push(setTimeout(()=>z.to(1),i*32));});}}
function grab(){const s=$('.sheet',phone),g=s&&$('.grab',s);if(!g)return;let id=null,y0,v=0,ly,lt;const h=()=>s.offsetHeight-60,z=new Spring(0,'std',v=>s.style.transform=`translateY(${v}px)`,.1);
  g.onpointerdown=e=>{id=e.pointerId;g.setPointerCapture(id);y0=ly=e.clientY;lt=e.timeStamp;v=0;};g.onpointermove=e=>{if(e.pointerId!==id)return;const d=e.clientY-y0;z.set(d<0?d*.2:d);v=lerp(v,(e.clientY-ly)/Math.max(1,e.timeStamp-lt),.5);ly=e.clientY;lt=e.timeStamp;};
  g.onpointerup=g.onpointercancel=()=>{if(id===null)return;id=null;if(z.v>h()*.35||v>.6){new Spring(z.v,[1,420],q=>{s.style.transform=`translateY(${q}px)`;}).to(h()+60,v*1000);timers.push(setTimeout(()=>location.hash=s.dataset.back,190));}else z.to(0,v*1000);};}
function clear(){ticks.clear();timers.forEach(clearTimeout);timers=[];tt.set(0);}
function show(id,state){const s=by(id),fresh=!cur||cur.id!==id;clear();cur=s;st=state&&s.states?.includes(state)?state:(s.states||[''])[0];
  phone.innerHTML=s.html(st)+'<div class="toast" role="status"><span></span><button>Undo</button></div>';
  $$('.under [id]',phone).forEach(n=>n.removeAttribute('id'));
  $$('.bud',phone).forEach(b=>frameTo(b,7));drawHeads(phone);s.draw&&s.draw(phone);hook(phone);X.sorts();s.wire&&s.wire.call(s,phone,X,st);enter(fresh);grab();
  if(fresh)side();else $$('[data-s]',panel).forEach(b=>b.setAttribute('aria-pressed',b.dataset.s===st));}
function side(){const i=SC.indexOf(cur),ok=R.ok[cur.id];
  panel.innerHTML=`<h2 class="wide">${cur.t}</h2>${cur.states?`<div class="states" aria-label="States">${cur.states.map(s=>`<button data-s="${s}" aria-pressed="${s===st}">${s}</button>`).join('')}</div>`:''}<div class="more"><p class="what">${cur.what}</p><label for="note">What should change?<textarea id="note" placeholder="Leave empty if it is good"></textarea></label><div class="tools">${tools()}</div></div><div class="nav2">${ib('grid_view','All screens','data-all2','on')}${ib('chevron_left','Previous screen','data-prev','on')}${btn(ok?'Approved':'Approve','data-ok',(ok?'t':'')+' g',ok?'done':'thumb_up')}${ib('chevron_right','Next screen','data-next','on')}${ib('edit_note','Notes and colors','data-info','on info')}</div>`;
  const n=$('#note',panel);n.value=R.note[cur.id]||'';n.oninput=()=>{R.note[cur.id]=n.value;save();};
  $$('[data-s]',panel).forEach(b=>on(b,()=>show(cur.id,b.dataset.s)));
  on($('[data-all2]',panel),()=>location.hash='all');
  const step=d=>location.hash=SC[(i+d+SC.length)%SC.length].id;on($('[data-prev]',panel),()=>step(-1));on($('[data-next]',panel),()=>step(1));
  on($('[data-info]',panel),()=>panel.classList.toggle('shut'));
  on($('[data-ok]',panel),()=>{R.ok[cur.id]=!R.ok[cur.id];save();const was=R.ok[cur.id],b=$('[data-ok]',panel);b.innerHTML=I(was?'done':'thumb_up')+(was?'Approved':'Approve');b.classList.toggle('t',!!was);});
  applyTheme();}
function route(){const id=location.hash.slice(1);if(by(id)){if(!cur){back=scrollY;$('#stage').hidden=false;$('#atlas').inert=true;document.body.style.overflow='hidden';panel.classList.add('shut');}show(id);phone.focus({preventScroll:true});}
  else if(cur){const t=$(`[data-th="${cur.id}"]`);clear();cur=null;phone.innerHTML='';$('#stage').hidden=true;$('#atlas').inert=false;document.body.style.overflow='';paint();scrollTo(0,back);const b=t.getBoundingClientRect();if(b.top<0||b.bottom>innerHeight)t.scrollIntoView({block:'center'});$('a',t).focus({preventScroll:true});}}
addEventListener('hashchange',route);
addEventListener('keydown',e=>{if(!cur)return;if(e.target.matches('input,textarea,[role=radio],.grip,[data-hold]'))return;if(e.key==='Escape')location.hash='all';if(e.key==='ArrowRight'||e.key==='ArrowLeft')$(e.key==='ArrowRight'?'[data-next]':'[data-prev]',panel).click();});
applyTheme();paint();route();
/* the 3D head comes last, so the page never waits for it */
{const s=document.createElement('script');s.src='https://cdn.jsdelivr.net/npm/three@0.128.0/build/three.min.js';s.onload=()=>{try{initHead();drawHeads(document);}catch(e){console.warn('3D is off:',e);}};document.body.append(s);}
