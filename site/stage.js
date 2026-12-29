/*
 * The stage: one pair of earbuds, one shape and one line that travel through the whole page.
 *   #back   2D canvas behind the text: the shape and the line
 *   #front  WebGL canvas above everything: the earbuds and the head (they end up inside the menu bar's icon)
 * Everything moves on the springs the app uses, so any move can be interrupted by the next one.
 */
const Stage = (() => {
  const TAU = Math.PI * 2, clamp = (v, a, b) => Math.min(b, Math.max(a, v)), mix = (a, b, t) => a + (b - a) * t;
  const still = matchMedia('(prefers-reduced-motion: reduce)');

  let gl = null;

  /* ---------- springs: damping ratio and stiffness, as in Compose ---------- */
  const live = new Set();
  let rested = false;
  class Spring {
    constructor(value, damping = .8, stiffness = 200) { this.v = this.t = value; this.vel = 0; this.z = damping; this.k = stiffness; }
    to(target, velocity) { this.t = target; if (velocity !== undefined) this.vel = velocity; if (still.matches) return this.set(target); live.add(this); wake(); return this; }
    set(value) { this.v = this.t = value; this.vel = 0; live.delete(this); rested = false; wake(); return this; }
    kick(velocity) { if (!still.matches) { this.vel += velocity; live.add(this); wake(); } }
    step(dt) {
      const c = 2 * this.z * Math.sqrt(this.k), n = Math.ceil(dt / .004), h = dt / n;
      for (let i = 0; i < n; i++) { this.vel += (-this.k * (this.v - this.t) - c * this.vel) * h; this.v += this.vel * h; }
      if (Math.abs(this.v - this.t) < .0008 && Math.abs(this.vel) < .01) { this.v = this.t; this.vel = 0; live.delete(this); }
    }
  }

  /* ---------- shapes: a radius for every angle, so any two can blend ---------- */
  const N = 216, ANG = Array.from({ length: N }, (_, i) => i / N * TAU), petals = (n, a) => ANG.map(t => 1 + a * Math.cos(n * t));
  const SHAPES = { circle: petals(1, 0), cookie9: petals(9, .052), bloom: petals(8, .125), cookie4: petals(4, .09), cookie6: petals(6, .075), cookie12: petals(12, .04),
    burst: ANG.map(t => { const b = TAU / 24, m = t % (2 * b), f = Math.min(m, 2 * b - m), tip = 1.09, dip = .9; return tip * dip * Math.sin(b) / (tip * Math.sin(f) + dip * Math.sin(b - f)); }) };
  /** SVG path of a shape, for the small ones that live in the page. */
  const pathOf = (name, r = 46, turn = 0) => 'M' + ANG.map((a, i) => `${(Math.cos(a + turn) * SHAPES[name][i] * r).toFixed(2)} ${(Math.sin(a + turn) * SHAPES[name][i] * r).toFixed(2)}`).join('L') + 'Z';

  /* ---------- state ---------- */
  const MODES = { off: { shape: 'circle', fill: '--high', line: '--outline', gain: .5 }, anc: { shape: 'cookie9', fill: '--accent', line: '--on-accent', gain: .02 }, open: { shape: 'bloom', fill: '--cyan', line: '--on-cyan', gain: 1 } };
  /* Where everything sits in each part of the page. Bud places are in shape radii: [left x, left y, right x, right y, size]. */
  const PAIR = [-.51, .17, .51, -.18, 1];
  const SCENES = {
    hero: { buds: PAIR, line: 'wave' }, noise: { buds: PAIR, line: 'wave' },
    rules: { buds: [-.4, .52, .4, .44, .56], line: 'eq', shape: 'cookie6', fill: '--sky', ink: '--on-sky' },
    gestures: { buds: PAIR, line: 'trace', shape: 'burst', fill: '--cyan', ink: '--on-cyan', head: true },
    pairs: { buds: [-.66, .12, .66, -.12, 1.16], line: 'none', shape: 'bloom', fill: '--accent', ink: '--on-accent', turn: true },
    dock: { buds: PAIR, line: 'none', shape: 'cookie9', fill: '--cyan', ink: '--on-cyan', turn: true },
    end: { buds: PAIR, line: 'wave', shape: 'cookie9', fill: '--accent', ink: '--on-accent', gain: .02, turn: true },
  };
  let scene = 'hero', mode = 'anc', w = 1, h = 1, dpr = 1, colors = {}, ready = false;
  const X = new Spring(0, .78, 70), Y = new Spring(0, .78, 80), R = new Spring(1, .72, 80);
  const buds = [0, 1].map(i => ({ x: new Spring(PAIR[i * 2], .68, 110 - i * 30), y: new Spring(PAIR[i * 2 + 1], .68, 110 - i * 30), s: new Spring(1, .62, 130 - i * 30), dock: new Spring(0, .8, 95 - i * 25) }));
  const yaw = new Spring(0, .62, 55), pitch = new Spring(0, .6, 80), pop = new Spring(1, .5, 260), spin = new Spring(0, .7, 120), morph = new Spring(1, .6, 180), tint = new Spring(1, 1, 70);
  const lookX = new Spring(0, .8, 60), lookY = new Spring(0, .8, 60), gain = new Spring(.02, .8, 90), reach = new Spring(1.9, .8, 80), lineOn = new Spring(1, 1, 60);
  const kinds = { wave: new Spring(1, .9, 90), eq: new Spring(0, .9, 90), trace: new Spring(0, .9, 90) }, eq = Array.from({ length: 9 }, () => new Spring(0, .55, 170));
  const head = { up: new Spring(0, .78, 75), yaw: new Spring(0, .55, 150), pitch: new Spring(0, .55, 170), roll: new Spring(0, .55, 150) };
  let from = SHAPES.cookie9, goal = SHAPES.cookie9, radii = SHAPES.cookie9.slice(), fillFrom = [0, 0, 0], fillTo = [0, 0, 0], inkFrom = [0, 0, 0], inkTo = [0, 0, 0], fill = [0, 0, 0], ink = [0, 0, 0];
  const trace = new Array(140).fill(0);

  const rgb = hex => [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16)), css = (c, a = 1) => `rgba(${c.map(Math.round)},${a})`;
  function readColors() {
    const s = getComputedStyle(document.documentElement);
    colors = Object.fromEntries(['--accent', '--on-accent', '--cyan', '--on-cyan', '--sky', '--on-sky', '--high', '--outline', '--line', '--head'].map(k => [k, rgb(s.getPropertyValue(k).trim())]));
    fillFrom = fillTo = fill = colors[look().fill]; inkFrom = inkTo = ink = colors[look().ink]; if (gl) gl.skin.color.setRGB(...colors['--head'].map(v => v / 255)).convertSRGBToLinear(); rested = false; wake();
  }
  const look = () => { const s = SCENES[scene], m = MODES[mode]; return { shape: s.shape || m.shape, fill: s.fill || m.fill, ink: s.ink || m.line, gain: s.gain ?? m.gain }; };
  function restyle() {
    const l = look();
    if (SHAPES[l.shape] !== goal) { from = radii.slice(); goal = SHAPES[l.shape]; morph.v = 0; morph.vel = 0; morph.to(1); spin.to(spin.t + TAU / 9); }
    fillFrom = fill.slice(); fillTo = colors[l.fill]; inkFrom = ink.slice(); inkTo = colors[l.ink]; tint.v = 0; tint.vel = 0; tint.to(1); gain.to(l.gain);
  }

  /* ---------- where the stage stands ---------- */
  // X and Y are measured inside the part of the page being told, so the earbuds always scroll together with their text. In the menu bar they stand still.
  const pin = document.querySelector('.pin'), finale = document.querySelector('.finale');
  const host = name => name === 'dock' ? null : name === 'end' ? finale : pin, topOf = name => { const el = host(name); return el ? el.getBoundingClientRect().top : 0; };
  let lift = 0;
  const isWide = () => w >= 900 || w / h > 1.25;
  function place(name) {
    const h = pin.offsetHeight; // the part of the screen that is always free, also while the browser's own bar shows
    const big = Math.min(w * .21, h * .34);
    if (name === 'dock') { const b = document.getElementById('mark').getBoundingClientRect(); return [b.left + b.width / 2, b.top + b.height / 2, b.width * .385, 0]; }
    if (!isWide()) { const short = h <= 720, r = Math.min(w * .35, h * (short ? .162 : .185));
      if (name === 'end') { // right above the closing text, as big as the space it leaves
        const pad = parseFloat(getComputedStyle(finale).paddingTop), free = h - (finale.offsetHeight - pad) - 84, e = clamp(free / 2.2, 50, w * .38); return [w * .5, pad - e * 1.08 - 14, e, 1.9]; }
      return [w * .5, h * (short ? .285 : .305), name === 'pairs' ? r * .86 : r, name === 'rules' ? 1.12 : 1.9]; }
    const mid = w / 2, wide = Math.min(w, 1500);
    return { hero: [mid + wide * .235, h * .53, big, 1.42], noise: [mid, h * .4, Math.min(h * .265, w * .2), w / 2 / Math.min(h * .265, w * .2)], rules: [mid - wide * .21, h * .53, big * 1.02, 1.12],
      gestures: [mid + wide * .025, h * .53, big * .86, 1.2], pairs: [mid, h * .34, Math.min(h * .215, (h - 380) * .46 + Math.max(0, 480 - h), w * .2), 1.5], end: [mid + wide * .235, h * .47, Math.min(h * .37, w * .235), 1.36] }[name];
  }
  function stand(jump) { const [x, y, r, l] = place(scene); if (jump) { X.set(x); Y.set(y); R.set(r); reach.set(l); } else { X.to(x); Y.to(y); R.to(r); reach.to(l); } }

  function go(name) {
    if (name === scene) return;
    const before = scene, s = SCENES[name], l = SCENES[before]; Y.v += topOf(before) - topOf(name); scene = name; stand(); restyle();
    document.getElementById('front').style.zIndex = name === 'dock' ? 3 : 1; // only on their way into the menu bar do the earbuds pass over it
    buds.forEach((b, i) => { b.x.to(s.buds[i * 2]); b.y.to(s.buds[i * 2 + 1]); b.s.to(s.buds[4]); b.dock.to(s.head ? 1 : 0); });
    head.up.to(s.head ? 1 : 0); if (!s.head) { head.yaw.to(0); head.pitch.to(0); head.roll.to(0); }
    lineOn.to(s.line === 'none' ? 0 : 1); if (s.line !== 'none') for (const k in kinds) kinds[k].to(k === s.line ? 1 : 0);
    if (s.turn || l.turn) yaw.to(Math.round(yaw.t / TAU) * TAU + TAU * (X.t >= X.v ? 1 : -1)); else yaw.kick(X.t >= X.v ? 5 : -5);
  }

  /* ---------- the back canvas ---------- */
  const back = document.getElementById('back'), c = back.getContext('2d');
  function wavy(u, t) { // u: distance from the middle in radii
    const inside = clamp((1.04 - Math.abs(u)) / .3, 0, 1), k = inside * inside * (3 - 2 * inside);
    return Math.sin(u * 4.6 - t * 1.5) * .15 * mix(1, gain.v, k);
  }
  function curve(u) { const f = clamp((u + .82) / 1.64, 0, 1) * 8, i = Math.min(7, Math.floor(f)), t = f - i, p = j => eq[clamp(i + j, 0, 8)].v;
    return .5 * (2 * p(0) + (p(1) - p(-1)) * t + (2 * p(-1) - 5 * p(0) + 4 * p(1) - p(2)) * t * t + (3 * p(0) - p(-1) - 3 * p(1) + p(2)) * t ** 3); }
  function lineAt(u, t, span) {
    let y = 0; const { wave, eq: e, trace: m } = kinds;
    if (wave.v) y += wave.v * wavy(u, t);
    if (e.v) y += e.v * (.42 - curve(u) * .105);
    if (m.v) { const f = clamp((u / span + 1) / 2, 0, 1) * (trace.length - 1), i = Math.floor(f); y += m.v * mix(trace[i], trace[Math.min(i + 1, trace.length - 1)], f - i) * .5; }
    return y;
  }
  function drawBack(t) {
    c.setTransform(dpr, 0, 0, dpr, 0, 0); c.clearRect(0, 0, w, h);
    const x = X.v, y = Y.v + lift, r = Math.max(1, R.v), p = morph.v, turn = spin.v + t * .05, stretch = clamp(Math.abs(X.vel) / r * .02 + Math.abs(morph.vel) * .006, 0, .1), k = clamp(tint.v, 0, 1);
    fill = fillFrom.map((v, i) => mix(v, fillTo[i], k)); ink = inkFrom.map((v, i) => mix(v, inkTo[i], k));
    const blob = new Path2D(), body = new Path2D(), cos = Math.cos(turn), sin = Math.sin(turn);
    for (let i = 0; i < N; i++) { radii[i] = mix(from[i], goal[i], p); const a = Math.cos(ANG[i]) * radii[i] * r, b = Math.sin(ANG[i]) * radii[i] * r, px = (a * cos - b * sin) * (1 + stretch), py = (a * sin + b * cos) * (1 - stretch); blob[i ? 'lineTo' : 'moveTo'](x + px, y + py); body[i ? 'lineTo' : 'moveTo'](x + px * .97, y + py * .97); }
    blob.closePath(); body.closePath();
    const span = reach.v, on = clamp(lineOn.v, 0, 1), line = new Path2D(), under = new Path2D(), STEPS = 150;
    if (on > .01) for (let i = 0; i <= STEPS; i++) { const u = (i / STEPS * 2 - 1) * span, py = y + lineAt(u, t, span) * r; line[i ? 'lineTo' : 'moveTo'](x + u * r, py); under[i ? 'lineTo' : 'moveTo'](x + u * r, py); }
    c.lineWidth = clamp(r * .058, 3, 14); c.lineCap = c.lineJoin = 'round';
    if (on > .01) { const g = c.createLinearGradient(x - span * r, 0, x + span * r, 0), o = colors['--line'], edge = clamp((span - .95) / span, .02, .3); g.addColorStop(0, css(o, 0)); g.addColorStop(edge, css(o, on)); g.addColorStop(1 - edge, css(o, on)); g.addColorStop(1, css(o, 0)); c.strokeStyle = g; c.stroke(line); }
    c.fillStyle = c.strokeStyle = css(fill); c.fill(body); c.save(); c.lineWidth = r * .06; c.stroke(body); c.restore(); // the stroke rounds the corners
    if (on > .01) { c.save(); c.clip(blob);
      if (kinds.eq.v > .02) { under.lineTo(x + span * r, y + r * 1.3); under.lineTo(x - span * r, y + r * 1.3); under.closePath(); c.fillStyle = css(ink, .16 * clamp(kinds.eq.v, 0, 1) * on); c.fill(under); }
      c.strokeStyle = css(ink, on); c.stroke(line); c.restore(); }
  }

  /* ---------- the front canvas ---------- */
  let pair = null, wanted = 'buds_2_pro_violet'; const shelf = new Map(), front = document.getElementById('front'), still2 = document.getElementById('poster');
  function studio(r) {
    const sc = new THREE.Scene(), add = (col, i, x, y, z, pw, ph) => { const m = new THREE.Mesh(new THREE.PlaneGeometry(pw, ph), new THREE.MeshBasicMaterial({ color: new THREE.Color(col).multiplyScalar(i), side: 2 })); m.position.set(x, y, z); m.lookAt(0, 0, 0); sc.add(m); };
    sc.background = new THREE.Color(.2, .2, .22); add('#fff', 5, -3, 5, 4, 5, 3); add('#fff', 3.5, 6, 1, 2, 2, 6); add('#dfe8ff', 2.2, -6, -1, 1, 2, 6); add('#fff', 1.5, 0, -6, 2, 8, 3);
    const g = new THREE.PMREMGenerator(r), t = g.fromScene(sc, .03).texture; g.dispose(); return t;
  }
  /** The head from the app's Gestures screen: a ball pushed into a face, two ears and a neck. */
  function buildHead(skin) {
    const bump = (v, s) => Math.exp(-(v / s) * (v / s));
    const grid = (rows, cols, at) => { const pos = [], idx = []; for (let r = 0; r < rows; r++) for (let k = 0; k < cols; k++) pos.push(...at(k / cols, r / (rows - 1)));
      for (let r = 0; r < rows - 1; r++) for (let k = 0; k < cols; k++) { const a = r * cols + k, b = r * cols + (k + 1) % cols; idx.push(a, a + cols, b, b, a + cols, b + cols); }
      const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setIndex(idx); g.computeVertexNormals(); return new THREE.Mesh(g, skin); };
    const ball = (rows, cols, f) => grid(rows, cols, (u, v) => { const a = u * TAU, b = v * Math.PI; return f(Math.sin(b) * Math.sin(a), Math.cos(b), Math.sin(b) * Math.cos(a)); });
    const face = ball(64, 80, (x0, y0, z0) => { let x = x0, y = y0, z = z0; const f = Math.max(0, z), low = Math.max(0, -y); x *= .8 * (1 - .3 * low * low); z = z * .94 + low * low * .1 * (z > 0 ? 1 : -1.2); y *= 1.12;
      z += f * (.22 * bump(x0, .13) * bump(y0 + .12, .2) + .07 * bump(x0, .1) * bump(y0 - .12, .22) - .09 * (bump(x0 - .32, .17) + bump(x0 + .32, .17)) * bump(y0 - .1, .13) + .05 * bump(x0, .24) * bump(y0 + .44, .1) + .07 * bump(x0, .26) * bump(y0 + .78, .16)); return [x, y, z]; });
    const top = new THREE.Group(); top.add(face);
    for (const s of [-1, 1]) top.add(ball(16, 20, (x, y, z) => { const ez = z * .18, ex = x * .1, a = s * .45; return [s * .8 + ex * Math.cos(a) + ez * Math.sin(a), -.04 + y * .27, -.06 - ex * Math.sin(a) + ez * Math.cos(a)]; }));
    const prof = [[.4, .1], [.405, -.2], [.41, -.5], [.5, -.85], [.95, -1.12], [1.24, -1.45], [1.27, -1.58], [1.1, -1.68], [0, -1.7]], cat = (k, i, t) => { const p = j => prof[clamp(i + j, 0, prof.length - 1)][k]; return .5 * (2 * p(0) + (p(1) - p(-1)) * t + (2 * p(-1) - 5 * p(0) + 4 * p(1) - p(2)) * t * t + (3 * p(0) - p(-1) - 3 * p(1) + p(2)) * t ** 3); };
    const neck = grid(73, 64, (u, v) => { const f = v * 8, i = Math.min(7, Math.floor(f)), r = Math.max(0, cat(0, i, f - i)), y = cat(1, i, f - i), a = u * TAU; return [Math.sin(a) * r, y - .72, Math.cos(a) * r * .8 - .12]; });
    const all = new THREE.Group(); all.add(top, neck); all.visible = false; return { all, top };
  }
  const split = name => { const model = Object.keys(FINISHES).filter(m => name.startsWith(m + '_')).sort((a, b) => b.length - a.length)[0]; return [model, name.slice(model.length + 1)]; };
  function make(name) {
    if (shelf.has(name)) { const p = shelf.get(name); shelf.delete(name); shelf.set(name, p); return p; }
    const spec = MODELS[name], [model, finish] = split(name), left = spec.build('L'), right = FINISHES[model][1][finish].striped ? spec.build('R') : left.clone();
    const p = { sides: [left, right].map((g, i) => { g.updateMatrixWorld(true); g.position.sub(new THREE.Box3().setFromObject(g).getCenter(new THREE.Vector3())); const b = new THREE.Group(); b.add(g); b.visible = false; gl.scene.add(b); return b; }), pose: [spec.pose.L, spec.pose.R], size: spec.size };
    shelf.set(name, p);
    if (shelf.size > 16) { const [old, q] = shelf.entries().next().value; if (q !== pair) { shelf.delete(old); q.sides.forEach(b => { gl.scene.remove(b); b.traverse(m => m.geometry && m.geometry.dispose()); }); } }
    return p;
  }
  function start() {
    try {
      const r = new THREE.WebGLRenderer({ canvas: front, alpha: true, antialias: true, powerPreference: 'high-performance' });
      r.outputEncoding = THREE.sRGBEncoding; r.toneMapping = THREE.ACESFilmicToneMapping; r.toneMappingExposure = .82;
      const sc = new THREE.Scene(), cam = new THREE.PerspectiveCamera(30, 1, 10, 9000); sc.environment = studio(r);
      const key = new THREE.DirectionalLight(0xffffff, .55); key.position.set(-2.5, 4, 4); sc.add(key);
      const skin = new THREE.MeshPhysicalMaterial({ roughness: .42, clearcoat: .25, clearcoatRoughness: .4, side: 2 });
      gl = { r, scene: sc, cam, skin, head: buildHead(skin) }; sc.add(gl.head.all);
      front.addEventListener('webglcontextlost', e => { e.preventDefault(); ready = false; document.documentElement.classList.remove('gl'); wake(); });
      front.addEventListener('webglcontextrestored', () => location.reload());
      pair = make(wanted); size(); readColors(); ready = true; draw(); document.documentElement.classList.add('gl'); pop.v = .94; pop.to(1); yaw.kick(3); dispatchEvent(new Event('stage-ready'));
    } catch (e) { gl = null; console.warn('No 3D here, showing a picture instead:', e.message); }
  }
  const e1 = () => new THREE.Euler(), q1 = () => new THREE.Quaternion(), v1 = () => new THREE.Vector3(); let tmp;
  function drawFront(t) {
    if (!ready) { if (still2) { const r = R.v; still2.style.transform = `translate(${X.v}px,${Y.v + lift - (buds[0].y.v + buds[1].y.v) / 2 * r}px) translate(-50%,-50%) scale(${r / 214 * buds[0].s.v})`; } return; }
    tmp = tmp || { e: e1(), q: q1(), hq: q1(), dq: q1(), v: v1(), base: [new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 1, 0), -Math.PI / 2), new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 1, 0), Math.PI / 2)] };
    const r = Math.max(1, R.v), cx = X.v - w / 2, cy = h / 2 - Y.v - lift, unit = r * .555, up = head.up.v, hs = r * .56, hy = cy + r * mix(-.5, .3, up);
    tmp.hq.setFromEuler(tmp.e.set(head.pitch.v + lookY.v * .25, head.yaw.v + lookX.v * .5 + (yaw.v - yaw.t) * .5, head.roll.v));
    const H = gl.head; H.all.visible = up > .02; H.all.position.set(cx, hy, -r * .1); H.all.scale.setScalar(hs * mix(.8, 1, up)); gl.skin.transparent = up < .98; gl.skin.opacity = clamp(up * 1.3 - .1, 0, 1);
    tmp.v.set(0, .5, 0).applyQuaternion(tmp.hq); H.top.quaternion.copy(tmp.hq); H.top.position.set(tmp.v.x, tmp.v.y - .5, tmp.v.z);
    pair.sides.forEach((b, i) => {
      const B = buds[i], d = B.dock.v, pose = pair.pose[i], bob = Math.sin(t * 1.1 + i * 1.3) * .019 * (1 - clamp(d, 0, 1));
      tmp.q.setFromEuler(tmp.e.set(pose[0] + pitch.v + lookY.v * .22, pose[1] + yaw.v + lookX.v * .4, pose[2]));
      const fx = cx + B.x.v * r, fy = cy + (B.y.v + bob) * r, fs = unit * pair.size * B.s.v * pop.v;
      tmp.v.set((i ? 1 : -1) * .93, .42, .06).applyQuaternion(tmp.hq); const ex = cx + tmp.v.x * hs, ey = hy + (tmp.v.y - .5) * hs, ez = tmp.v.z * hs - r * .1, lift = Math.sin(clamp(d, 0, 1) * Math.PI) * r * .5;
      tmp.dq.copy(tmp.hq).multiply(tmp.base[i]); tmp.q.slerp(tmp.dq, clamp(d, 0, 1));
      b.visible = true; b.position.set(mix(fx, ex, d), mix(fy, ey, d), mix(0, ez, d) + lift); b.quaternion.copy(tmp.q); const s = Math.max(.01, mix(fs, hs * .235 * pop.v, d)); b.scale.set(i ? -s : s, s, s);
    });
    gl.r.render(gl.scene, gl.cam);
  }

  /* ---------- the clock: runs while something moves, then rests ---------- */
  const own = [X, Y, R, yaw, pop, morph, spin, tint, lineOn, lookX, lookY, head.up, ...buds.flatMap(b => [b.x, b.y, b.s, b.dock])];
  let time = 0, last = 0, pace = 0, until = 0, follow = 0, raf = 0; const everyFrame = new Set();
  function wake() { if (!raf) { last = performance.now(); raf = requestAnimationFrame(frame); } }
  /** Lets the wave drift for a while. The app also stops drifting when nothing happens. */
  function drift(seconds = 14) { if (still.matches) return; until = performance.now() + seconds * 1000; wake(); }
  function draw() { lift = topOf(scene); drawBack(time); drawFront(time); }
  function frame(now) {
    raf = -1; /* busy: anything that wakes the clock from inside a frame must not ask for a second one */ const dt = clamp((now - last) / 1000, .001, .05); last = now;
    pace += ((now < until && scene !== 'dock' ? 1 : 0) - pace) * Math.min(1, dt * 3); if (pace < .004) pace = 0; time += dt * pace;
    for (const s of [...live]) s.step(dt);
    for (const f of everyFrame) f(dt);
    if (scene === 'gestures') { trace.push(head.pitch.v * 1.1 + head.yaw.v * .8 + head.roll.v * .9 + lookX.v * .12); trace.shift(); }
    const at = topOf(scene); if (at !== lift) follow = now + 250;
    if (scene !== 'dock' || own.some(s => live.has(s)) || !rested) { draw(); rested = scene === 'dock' && !own.some(s => live.has(s)); }
    raf = (live.size || pace || now < until || now < follow) && !document.hidden ? requestAnimationFrame(frame) : 0;
  }
  function size() {
    w = document.documentElement.clientWidth; h = innerHeight; dpr = Math.min(devicePixelRatio || 1, w < 900 ? 2 : 1.75);
    back.width = w * dpr; back.height = h * dpr; back.style.width = w + 'px'; back.style.height = h + 'px';
    if (gl) { gl.r.setPixelRatio(dpr); gl.r.setSize(w, h); const D = Math.max(2400, h * 3); gl.cam.fov = 2 * Math.atan(h / 2 / D) * 180 / Math.PI; gl.cam.aspect = w / h; gl.cam.position.z = D; gl.cam.updateProjectionMatrix(); }
    stand(true); rested = false; wake();
  }

  /* ---------- what the page can ask for ---------- */
  let swap = 0;
  function wear(name) {
    wanted = name; if (!ready) return; clearTimeout(swap);
    swap = setTimeout(() => { const next = make(name); if (next === pair) return; yaw.to(yaw.t + TAU); pop.to(.7);
      swap = setTimeout(() => { pair.sides.forEach(b => { b.visible = false; }); pair = next; pop.to(1, 3); }, still.matches ? 0 : 130); }, 16);
  }
  const GESTURES = { nod: ['pitch', [.5, -.08, .5, 0]], shake: ['yaw', [.55, -.55, .4, 0]], tilt: ['roll', [-.42, -.42, 0]] }; let moves = [];
  function gesture(name) { moves.forEach(clearTimeout); const [axis, steps] = GESTURES[name]; drift(8); moves = steps.map((v, i) => setTimeout(() => head[axis].to(v), i * 190)); }
  /** One full turn, also while the pair sits in the menu bar. */
  function twirl() { if (still.matches) return; yaw.to(yaw.t + TAU); pop.v = .8; pop.to(1, 4); wake(); }
  function tune(values) { values.forEach((v, i) => setTimeout(() => eq[i].to(v), still.matches ? 0 : i * 22)); }
  function setMode(m) { if (m === mode) return; const names = Object.keys(MODES); yaw.kick(names.indexOf(m) > names.indexOf(mode) ? -6 : 6); mode = m; restyle(); drift(); }
  function hold(el) { // drag the pair around; it keeps the speed of the finger and lands facing you
    let id = null, x0 = 0, v = 0, at = 0;
    el.addEventListener('pointerdown', e => { if (id !== null || e.button) return; id = e.pointerId; x0 = e.clientX; v = 0; at = e.timeStamp; el.setPointerCapture(id); el.classList.add('held'); pop.to(.95); drift(); });
    el.addEventListener('pointermove', e => { if (e.pointerId !== id) return; const d = (e.clientX - x0) / R.v * 1.5, dt = Math.max(1, e.timeStamp - at) / 1000; x0 = e.clientX; at = e.timeStamp; v = mix(v, d / dt, .5); yaw.set(yaw.v + d); });
    const drop = e => { if (e.pointerId !== id) return; id = null; el.classList.remove('held'); pop.to(1); if (e.timeStamp - at > 90) v = 0; v = clamp(v, -22, 22); yaw.to(Math.round((yaw.v + v * .28) / TAU) * TAU, v); };
    el.addEventListener('pointerup', drop); el.addEventListener('pointercancel', drop);
  }
  const theme = matchMedia('(prefers-color-scheme: dark)'); theme.addEventListener('change', readColors); new MutationObserver(readColors).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
  let lastW = 0, lastH = 0; addEventListener('resize', () => { const nw = document.documentElement.clientWidth, nh = innerHeight; if (nw === lastW && Math.abs(nh - lastH) < 120 && nw < 900) return; lastW = nw; lastH = nh; size(); });
  document.addEventListener('visibilitychange', () => { if (!document.hidden) wake(); });
  if (matchMedia('(hover: hover) and (pointer: fine)').matches) addEventListener('pointermove', e => { if (scene === 'dock') return; lookX.to((e.clientX / w - .5) * 1.4); lookY.to((e.clientY / h - .5) * 1.2); }, { passive: true });

  // The clock may be resting when the page moves: every bit of scrolling here wakes it, and it stays up until the page stops.
  const moved = new IntersectionObserver(() => { rested = false; follow = performance.now() + 250; wake(); }, { threshold: Array.from({ length: 101 }, (_, i) => i / 100) }); moved.observe(pin); moved.observe(finale);

  readColors(); size(); drift(20);
  return { Spring, go, setMode, wear, gesture, twirl, tune, hold, start, drift, pathOf, everyFrame, still, make: n => gl && make(n), get scene() { return scene; }, get mode() { return mode; } };
})();
