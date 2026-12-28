const lin=h=>new THREE.Color(h).convertSRGBToLinear();
function studio(r){const sc=new THREE.Scene(),add=(c,i,x,y,z,w,h)=>{const m=new THREE.Mesh(new THREE.PlaneGeometry(w,h),new THREE.MeshBasicMaterial({color:new THREE.Color(c).multiplyScalar(i),side:2}));m.position.set(x,y,z);m.lookAt(0,0,0);sc.add(m);};
  sc.background=new THREE.Color(.2,.2,.22);add('#fff',5,-3,5,4,5,3);add('#fff',3.5,6,1,2,2,6);add('#dfe8ff',2.2,-6,-1,1,2,6);add('#fff',1.5,0,-6,2,8,3);
  const g=new THREE.PMREMGenerator(r),t=g.fromScene(sc,.03).texture;g.dispose();return t;}
function make3d(cv,fov,z){const r=new THREE.WebGLRenderer({canvas:cv,alpha:true,antialias:true});r.outputEncoding=THREE.sRGBEncoding;r.toneMapping=THREE.ACESFilmicToneMapping;r.toneMappingExposure=.82;
  const s=new THREE.Scene(),c=new THREE.PerspectiveCamera(fov,1,.1,50);c.position.z=z;s.environment=studio(r);const k=new THREE.DirectionalLight(0xffffff,.55);k.position.set(-2.5,4,4);s.add(k);let w=0,h=0;
  return{r,s,c,draw(){const W=cv.clientWidth,H=cv.clientHeight;if(!W)return;if(W!==w||H!==h){w=W;h=H;r.setPixelRatio(Math.min(2,devicePixelRatio||1));r.setSize(W,H,false);c.aspect=W/H;c.updateProjectionMatrix();}r.render(s,c);}};}
/* Buds2 Pro: a stemless bean. One deformed sphere (matte outer shell, glossier inner), a nozzle and a silicone tip. */
function budMesh(mats,side){
  const g=new THREE.SphereGeometry(1,96,120).rotateX(Math.PI/2),p=g.attributes.position;
  for(let i=0;i<p.count;i++){let x=p.getX(i),y=p.getY(i),z=p.getZ(i);const sg=(v,e)=>Math.sign(v)*Math.abs(v)**e;
    x=sg(x,.86);y=sg(y,.86);const t=1-.15*y;x=x*.98*t+.12*y*y-.04;y*=.84;
    if(z>0)z=.46*z;else{const q=-z;x*=1-.12*q*q;y*=1-.12*q*q;x-=.16*q*q;z=-.62*q;}const gr=1-.022*Math.exp(-(((z+.07)/.03)**2));p.setXYZ(i,x*gr,y*gr,z);}
  g.computeVertexNormals();
  const ix=g.index.array,o=[],n=[];for(let i=0;i<ix.length;i+=3){const m=(p.getZ(ix[i])+p.getZ(ix[i+1])+p.getZ(ix[i+2]))/3;(m>-.07?o:n).push(ix[i],ix[i+1],ix[i+2]);}
  g.setIndex([...o,...n]);g.clearGroups();g.addGroup(0,o.length,0);g.addGroup(o.length,n.length,1);
  const G=new THREE.Group();G.add(new THREE.Mesh(g,[mats.shell,mats.inner]));
  const mic=new THREE.Mesh(new THREE.SphereGeometry(1,24,16),mats.dark);mic.scale.set(.2,.05,.04);mic.position.set(.1,.63,.3);mic.rotation.set(-.85,0,.06);G.add(mic);
  const N=new THREE.Group();const noz=new THREE.Mesh(new THREE.CylinderGeometry(.3,.44,.5,40),mats.inner);noz.position.y=.2;N.add(noz);
  const prof=[[.17,.34],[.33,.36],[.5,.4],[.55,.5],[.53,.62],[.46,.76],[.36,.87],[.25,.92],[.18,.9],[.16,.78]].map(a=>new THREE.Vector2(...a));
  N.add(new THREE.Mesh(new THREE.LatheGeometry(new THREE.SplineCurve(prof).getPoints(40),56),mats.tip));const mesh=new THREE.Mesh(new THREE.CircleGeometry(.17,24),mats.dark);mesh.rotation.x=-Math.PI/2;mesh.position.y=.84;N.add(mesh);
  N.position.set(-.3,.06,-.42);N.rotation.set(-1.15,0,.62);G.add(N);
  for(const y of [-.14,.12]){const d=new THREE.Mesh(new THREE.SphereGeometry(.055,16,12),mats.gold);d.position.set(.38,y,-.56);G.add(d);}
  G.scale.x=side;return G;}
/* Resting pose [x, y, pitch, yaw, roll]: left shows its touch face, right turns to show the tip. */
const POSE={L:[-.92,.3,-.1,.6,.15],R:[.92,-.32,.15,-2.7,.2]};
const FIN={graphite:['#3d3f45','#2b2d32','#1f2024'],white:['#ecece9','#dcdcda','#b9bbbf'],bora:['#a596d2','#8f80c0','#6f619f']};
function budMats(){const P=(rg,cc)=>new THREE.MeshPhysicalMaterial({roughness:rg,metalness:0,clearcoat:cc,clearcoatRoughness:.35,side:2});return{shell:P(.52,.12),inner:P(.26,.5),tip:P(.62,.05),dark:P(.6,0),gold:new THREE.MeshStandardMaterial({color:lin('#d8b46a'),metalness:1,roughness:.3})};}
function tintBud(m){const f=FIN.bora;m.shell.color=lin(f[0]);m.inner.color=lin(f[1]);m.tip.color=lin(f[2]);m.dark.color=lin('#17181b');}
/* One hidden 3D head, copied into every .headc canvas at its data-y and data-p angles */
let headR=null;
function initHead(){const cv=document.createElement('canvas');Object.defineProperty(cv,'clientWidth',{value:300});Object.defineProperty(cv,'clientHeight',{value:300});
  const T=make3d(cv,26,8.6),g=new THREE.SphereGeometry(1,96,80),p=g.attributes.position,G=(v,s)=>Math.exp(-((v/s)**2));
  for(let i=0;i<p.count;i++){let x=p.getX(i),y=p.getY(i),z=p.getZ(i);const f=Math.max(0,z),lo=Math.max(0,-y),X=x,Y=y;
    x*=.8*(1-.3*lo*lo);z*=.94;z+=lo*lo*.1*(z>0?1:-1.2);y*=1.12;
    z+=f*(.22*G(X,.13)*G(Y+.12,.2)+.07*G(X,.1)*G(Y-.12,.22)-.09*(G(X-.32,.17)+G(X+.32,.17))*G(Y-.1,.13)+.05*G(X,.24)*G(Y+.44,.1)+.07*G(X,.26)*G(Y+.78,.16));p.setXYZ(i,x,y,z);}
  g.computeVertexNormals();const M=new THREE.MeshPhysicalMaterial({roughness:.5,clearcoat:.15,clearcoatRoughness:.4}),H=new THREE.Group(),bm=budMats();H.add(new THREE.Mesh(g,M));
  for(const s of [-1,1]){const e=new THREE.Mesh(new THREE.SphereGeometry(1,32,24),M);e.scale.set(.1,.27,.18);e.position.set(s*.8,-.04,-.06);e.rotation.set(-.12,s*.45,s*-.1);H.add(e);const b=budMesh(bm,s);b.scale.set(s*.15,.15,.15);b.position.set(s*.9,-.08,.05);b.rotation.y=s*1.25;H.add(b);}
  const nk=new THREE.Mesh(new THREE.LatheGeometry(new THREE.SplineCurve([[.4,.1],[.41,-.5],[.5,-.85],[.95,-1.15],[1.3,-1.6]].map(a=>new THREE.Vector2(...a))).getPoints(30),64),M);nk.position.set(0,-.72,-.12);nk.scale.z=.8;
  const root=new THREE.Group();root.add(H,nk);root.position.y=.12;T.s.add(root);
  headR={cv,tint(){M.color=lin(C.primary).lerp(lin(C.primaryContainer),document.documentElement.dataset.mode==='dark'?0:.45);tintBud(bm);},
    draw(y,p){H.rotation.set(p,y,0,'YXZ');H.position.z=p*.15;nk.rotation.y=y*.25;T.draw();}};headR.tint();}
function drawHead(c,y=+c.dataset.y||0,p=+c.dataset.p||0){if(!headR)return;headR.draw(y,p);const w=c.width=c.height=Math.round((c.clientWidth||200)*Math.min(2,devicePixelRatio||1));c.getContext('2d').drawImage(headR.cv,0,0,w,w);}
const drawHeads=r=>$$('.headc',r).forEach(c=>drawHead(c));
