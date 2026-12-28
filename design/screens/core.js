const C={};
const ROLES='primary onPrimary primaryContainer onPrimaryContainer secondary secondaryContainer onSecondaryContainer tertiary onTertiary tertiaryContainer onTertiaryContainer surface surfaceContainerLow surfaceContainer surfaceContainerHigh surfaceContainerHighest onSurface onSurfaceVariant outline outlineVariant errorContainer onErrorContainer'.split(' ');
const PAL={
 lagoon:['Lagoon','006972 ffffff 8ff2ff 004f56 3d6473 c1e9fb 244c5a 346384 ffffff cae6ff 174b6b eefcfe e8f6f8 e3f0f2 ddebed d7e5e7 111e1f 394a4c 697a7d b8cacc ffdad6 93000a','00dbee 00363c 004f56 8ff2ff a5ccde 244c5a c1e9fb 9eccf1 00344f 174b6b cae6ff 091517 111e1f 152223 202c2e 2a3739 d7e5e7 b8cacc 839496 394a4c 93000a ffdad6'],
 hibiscus:['Hibiscus','bd004a ffffff ffd9dd 900037 82524b ffdad5 673b35 895033 ffffff ffdbcc 6d391e fff8f7 fff0f1 ffe9ea fde2e4 f7dcdf 26181a 574144 8a7174 debfc2 ffdad6 93000a','ffb2bd 670025 900037 ffd9dd f6b8ae 673b35 ffdad5 ffb694 51230a 6d391e ffdbcc 1d1012 26181a 2b1c1e 362628 413033 f7dcdf debfc2 a58a8d 574144 93000a ffdad6'],
 marigold:['Marigold','885200 ffffff ffddbb 673d00 755a2f ffddaf 5b421a 745b1a ffffff ffdf9a 5a4301 fff8f4 fff1e6 ffead8 fae4d1 f4dfcc 24190e 544433 877460 dac2ac ffdad6 93000a','ffb868 482900 673d00 ffddbb e5c18d 5b421a ffddaf e4c277 3f2e00 5a4301 ffdf9a 1b1107 24190e 291d12 34281b 3f3225 f4dfcc dac2ac a28d79 544433 93000a ffdad6'],
 bora:['Bora','63568f ffffff e8deff 4b3e76 615b71 e7def8 494458 7d5261 ffffff ffd9e4 633b4a fdf7ff f7f2fa f2ecf4 ece6ee e6e1e9 1c1b20 48454e 79757f cac4cf ffdad6 93000a','cdbdff 34275e 4b3e76 e8deff cbc3dc 494458 e7def8 eeb8ca 492533 633b4a ffd9e4 141318 1c1b20 201f24 2b292f 36343a e6e1e9 cac4cf 938f99 48454e 93000a ffdad6']};
/* ---------- Springs. Same units as Compose spring(dampingRatio, stiffness), mass 1. ---------- */
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
const clamp=(v,a,b)=>Math.min(b,Math.max(a,v)),lerp=(a,b,t)=>a+(b-a)*t;
const reduce=matchMedia('(prefers-reduced-motion: reduce)');
const TOK={fast:[.6,800],std:[.8,380],slow:[.8,200]};
const live=new Set();
class Spring{
  constructor(v,tok,fn,eps=.001){this.v=this.t=v;this.vel=0;this.fn=fn;this.eps=eps;[this.z,this.k]=Array.isArray(tok)?tok:TOK[tok];}
  to(t,vel){this.t=t;if(vel!==undefined)this.vel=vel;if(reduce.matches)return this.set(t);live.add(this);return this;}
  set(v){this.v=this.t=v;this.vel=0;live.delete(this);this.fn&&this.fn(v);return this;}
  step(dt){const c=2*this.z*Math.sqrt(this.k),n=Math.ceil(dt/.004),h=dt/n;for(let i=0;i<n;i++){this.vel+=(-this.k*(this.v-this.t)-c*this.vel)*h;this.v+=this.vel*h;}
    if(Math.abs(this.v-this.t)<this.eps&&Math.abs(this.vel)<this.eps*20){this.v=this.t;this.vel=0;live.delete(this);}
    this.fn&&this.fn(this.v);}
}
let clock=0;const ticks=new Set();
{let last=performance.now();const frame=now=>{const dt=Math.min(.05,(now-last)/1000);last=now;
  if(!reduce.matches)clock+=dt;for(const s of [...live])s.step(dt);for(const f of [...ticks])f(dt,clock);requestAnimationFrame(frame);};requestAnimationFrame(frame);}

/* ---------- Shapes: every one is r(angle), so any two can blend ---------- */
const N=120,ANG=Array.from({length:N},(_,i)=>i/N*Math.PI*2);
const petal=(n,a)=>ANG.map(t=>1+a*Math.cos(n*t));
const SH={circle:petal(1,0),cookie9:petal(9,.052),bloom:petal(8,.125),cookie4:petal(4,.09),cookie6:petal(6,.075),cookie12:petal(12,.04),burst:ANG.map(t=>1+.13*(Math.abs(((t*12/Math.PI/2)%1)-.5)*4-1))};
const blend=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
function path(r,R=92,rot=0,sx=1,sy=1){const c=Math.cos(rot),s=Math.sin(rot);let d='';for(let i=0;i<N;i++){const x=Math.cos(ANG[i])*r[i]*R,y=Math.sin(ANG[i])*r[i]*R;d+=(i?'L':'M')+((x*c-y*s)*sx).toFixed(1)+' '+((x*s+y*c)*sy).toFixed(1);}return d+'Z';}
const shape=(n,st='')=>`<svg class="shape" viewBox="-100 -100 200 200" aria-hidden="true" style="${st}"><path d="${path(SH[n])}"/></svg>`;
const blob=(n,s,col,inner)=>`<span class="blob" style="--s:${s}px;color:var(--${col})">${shape(n)}${inner||''}</span>`;
const smooth=p=>{let d=`M${p[0][0].toFixed(1)} ${p[0][1].toFixed(1)}`;for(let i=0;i<p.length-1;i++){const a=p[i-1]||p[i],b=p[i],c=p[i+1],e=p[i+2]||c;d+=`C${(b[0]+(c[0]-a[0])/6).toFixed(1)} ${(b[1]+(c[1]-a[1])/6).toFixed(1)} ${(c[0]-(e[0]-b[0])/6).toFixed(1)} ${(c[1]-(e[1]-b[1])/6).toFixed(1)} ${c[0].toFixed(1)} ${c[1].toFixed(1)}`;}return d;};
/* M3 Expressive loading indicator: walks through the shapes with a spring between each */
const LOAD=['cookie9','burst','cookie4','bloom','cookie6'];
const loadPath=(t,R=80)=>{const f=t*1.5,i=Math.floor(f)%5,u=f%1,e=u<.5?0:1-(1-(u-.5)*2)**4;return path(blend(SH[LOAD[i]],SH[LOAD[(i+1)%5]],e),R,(Math.floor(f)+e)*.9);};
const wave=(pct,ph=0)=>{const end=Math.max(4,pct*.94);let d='';for(let x=2;x<=end;x+=2)d+=(d?'L':'M')+x+' '+(8+3*Math.sin(x*.42-ph)*clamp((end-x)/8,0,1)).toFixed(2);
  return `<svg class="wv" viewBox="0 0 100 16" preserveAspectRatio="none" aria-hidden="true"><path d="${d}" stroke="var(--primary)" vector-effect="non-scaling-stroke"/>${end<90?`<path d="M${end+7} 8L98 8" stroke="var(--outlineVariant)" vector-effect="non-scaling-stroke"/>`:''}</svg>`;};
const frameTo=(el,f)=>{f=clamp(Math.round(f),0,14);el.style.backgroundPosition=`${f%5*25}% ${(f/5|0)*50}%`;};
const pair=(k=1,cls='')=>`<div class="pair ${cls}" style="--k:${k}" role="img" aria-label="Galaxy Buds2 Pro in violet"><i class="bud l"></i><i class="bud r"></i></div>`;
