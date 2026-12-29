/*
 * One procedural mesh per Galaxy Buds and Soundcore model, modelled by hand from how each pair looks.
 * Every mesh is a LEFT earbud: touch face towards +z, ear side towards -z, tip towards -x.
 * The right earbud is its mirror image.
 */
const lin = h => new THREE.Color(h).convertSRGBToLinear();
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const sgnPow = (v, e) => Math.sign(v) * Math.abs(v) ** e;

/* ---------- materials ---------- */
const plastic = (color, roughness, clearcoat = 0) => new THREE.MeshPhysicalMaterial({
  color: lin(color), roughness, metalness: 0, clearcoat, clearcoatRoughness: .12, side: 2 });
const metal = (color, roughness, extra = {}) => new THREE.MeshStandardMaterial({
  color: lin(color), roughness, metalness: .92, side: 2, ...extra });
const GOLD = () => metal('#d8b46a', .3);

function canvasTexture(size, draw) {
  const c = document.createElement('canvas'); c.width = c.height = size; draw(c.getContext('2d'), size);
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = 8; return t;
}
/** Perforated metal, for microphone and vent grilles. */
function grille(base = '#5a5d63', hole = '#0c0d0f', repeat = 7) {
  const map = canvasTexture(64, (c, s) => {
    c.fillStyle = base; c.fillRect(0, 0, s, s); c.fillStyle = hole;
    for (const [x, y] of [[.25, .25], [.75, .75]]) { c.beginPath(); c.arc(x * s, y * s, s * .19, 0, 7); c.fill(); }
  });
  map.encoding = THREE.sRGBEncoding; map.repeat.set(repeat, repeat);
  return new THREE.MeshStandardMaterial({ map, roughness: .55, metalness: .35, side: 2 });
}
/** Vertical hairlines, for the Buds4 blade. */
function brushed(color) {
  const bump = canvasTexture(256, (c, s) => {
    for (let x = 0; x < s; x++) { const v = 110 + Math.random() * 90 | 0; c.fillStyle = `rgb(${v},${v},${v})`; c.fillRect(x, 0, 1, s); }
  });
  return metal(color, .36, { bumpMap: bump, bumpScale: .0012 });
}

/** Glossy paint over metal, from plain gloss (0) to near chrome (1). */
const lacquer = (color, metalness, roughness = .2) => new THREE.MeshPhysicalMaterial({
  color: lin(color), roughness, metalness, clearcoat: 1, clearcoatRoughness: .08, side: 2 });
/** The Thom Browne stripe: `width` model units across, centred on a patch. Red stays on the left of the mirrored earbud too. */
function stripes(base, width, side) {
  const map = canvasTexture(512, (c, s) => {
    c.fillStyle = base; c.fillRect(0, 0, s, s);
    for (const [color, from, to] of [['#f6f6f4', .1, .9], ['#c01530', .16, .36], ['#14213f', .64, .84]]) { c.fillStyle = color; c.fillRect(from * s, 0, (to - from) * s, s); }
  });
  map.encoding = THREE.sRGBEncoding; map.wrapS = map.wrapT = THREE.ClampToEdgeWrapping; map.repeat.set((side === 'R' ? -1 : 1) / width, 1 / width); map.offset.set(.5, .5);
  return new THREE.MeshPhysicalMaterial({ map, roughness: .4, clearcoat: .3, side: 2 });
}

/* ---------- geometry ---------- */
/** Detail of the round bodies. The website sets fewer, because it builds the meshes on the visitor's phone. */
const DETAIL = globalThis.BUD_DETAIL || 128;
/** Closed Catmull-Rom through evenly spaced radii: outline radius at an angle, counter-clockwise from +x. */
function outline(radii) {
  const n = radii.length;
  return a => {
    const t = ((a / (2 * Math.PI)) % 1 + 1) % 1 * n, i = Math.floor(t), f = t - i, p = k => radii[(i + k + n) % n];
    return .5 * (2 * p(0) + (p(1) - p(-1)) * f + (2 * p(-1) - 5 * p(0) + 4 * p(1) - p(2)) * f * f + (3 * p(0) - p(-1) - 3 * p(1) + p(2)) * f ** 3);
  };
}
/** A pebble: a sphere pushed out to `radii`, `front` and `back` deep. Faces in front of `seam` use the shell material. */
function pebble({ radii, front, back, seam = -.07, groove = .02, dome = 1, warp }, shell, inner) {
  const R = outline(radii), g = new THREE.SphereGeometry(1, DETAIL, DETAIL).rotateX(Math.PI / 2), p = g.attributes.position;
  for (let i = 0; i < p.count; i++) {
    let x = p.getX(i), y = p.getY(i), z = p.getZ(i);
    const r = R(Math.atan2(y, x)), cut = 1 - groove * Math.exp(-(((z * (z > 0 ? front : back) - seam) / .022) ** 2));
    const v = V(x * r * cut, y * r * cut, z > 0 ? front * z ** dome : back * z);
    if (warp) warp(v);
    p.setXYZ(i, v.x, v.y, v.z);
  }
  g.computeVertexNormals();
  // SphereGeometry duplicates its seam vertices, so average their normals to hide the join.
  const nr = g.attributes.normal, W = DETAIL + 1;
  for (let row = 0; row < W; row++) {
    const a = row * W, b = a + DETAIL, m = V(nr.getX(a) + nr.getX(b), nr.getY(a) + nr.getY(b), nr.getZ(a) + nr.getZ(b)).normalize();
    nr.setXYZ(a, m.x, m.y, m.z); nr.setXYZ(b, m.x, m.y, m.z);
  }
  const ix = g.index.array, o = [], n = [];
  for (let i = 0; i < ix.length; i += 3) {
    const m = (p.getZ(ix[i]) + p.getZ(ix[i + 1]) + p.getZ(ix[i + 2])) / 3;
    (m > seam ? o : n).push(ix[i], ix[i + 1], ix[i + 2]);
  }
  g.setIndex([...o, ...n]); g.clearGroups(); g.addGroup(0, o.length, 0); g.addGroup(o.length, n.length, 1);
  return new THREE.Mesh(g, [shell, inner]);
}
/** Finds the outermost point of a mesh at (x, y), looking along z. Triangles are binned once per mesh, so lookups are quick. */
const BIN = .05;
function surface(on, x, y, back) {
  if (!on.userData.bins) {
    const g = on.geometry, p = g.attributes.position, ix = g.index.array, bins = on.userData.bins = new Map();
    on.userData.at = k => V(p.getX(k) + on.position.x, p.getY(k) + on.position.y, p.getZ(k) + on.position.z);
    for (let i = 0; i < ix.length; i += 3) {
      const t = [0, 1, 2].map(k => on.userData.at(ix[i + k])), lo = f => Math.floor(Math.min(...t.map(f)) / BIN), hi = f => Math.floor(Math.max(...t.map(f)) / BIN);
      for (let a = lo(v => v.x); a <= hi(v => v.x); a++) for (let b = lo(v => v.y); b <= hi(v => v.y); b++) { const k = a + ',' + b; if (!bins.has(k)) bins.set(k, []); bins.get(k).push(t); }
    }
  }
  let best = null;
  for (const [a, b, c] of on.userData.bins.get(Math.floor(x / BIN) + ',' + Math.floor(y / BIN)) || []) {
    const d = (b.y - c.y) * (a.x - c.x) + (c.x - b.x) * (a.y - c.y); if (Math.abs(d) < 1e-12) continue;
    const u = ((b.y - c.y) * (x - c.x) + (c.x - b.x) * (y - c.y)) / d, v = ((c.y - a.y) * (x - c.x) + (a.x - c.x) * (y - c.y)) / d;
    if (u < -1e-6 || v < -1e-6 || u + v > 1 + 1e-6) continue;
    const z = u * a.z + v * b.z + (1 - u - v) * c.z;
    if (!best || (back ? z < best.z : z > best.z)) best = { z, a, b, c };
  }
  if (!best) return { q: V(x, y, 0), n: V(0, 0, 1) };
  return { q: V(x, y, best.z), n: best.b.clone().sub(best.a).cross(best.c.clone().sub(best.a)).normalize() };
}
/** A patch that follows the surface of `on`, raised by `lift` with a rounded edge: plates, grilles, mic holes. */
function patch(on, { x, y, radii, w, h = w, roll = 0, lift = .004, back = false, bend = 0 }, mat) {
  const R = outline(radii || [1, 1, 1, 1, 1, 1, 1, 1]), rings = 22, seg = 72, pos = [], uv = [], idx = [];
  const c = Math.cos(roll), s = Math.sin(roll);
  for (let i = 0; i <= rings; i++) for (let j = 0; j <= seg; j++) {
    const a = j / seg * 2 * Math.PI, t = Math.sin(i / rings * Math.PI / 2), r = R(a) * t;
    let u = Math.cos(a) * r * w, v = Math.sin(a) * r * h; v += bend * u * u;
    const px = x + u * c - v * s, py = y + u * s + v * c;
    const { q, n } = surface(on, px, py, back);
    if ((n.z < 0) !== back) n.negate();
    q.addScaledVector(n, lift * (1 - t ** 14) - (i === rings ? .012 : 0));
    pos.push(q.x, q.y, q.z); uv.push(u, v);
  }
  for (let i = 0; i < rings; i++) for (let j = 0; j < seg; j++) { const a = i * (seg + 1) + j, b = a + seg + 1; idx.push(a, b, a + 1, b, b + 1, a + 1); }
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
  g.setIndex(idx); g.computeVertexNormals(); return new THREE.Mesh(g, mat);
}
/** Nozzle and silicone tip, pointing along `dir`. */
function tip(at, dir, size, neck, silicone) {
  const N = new THREE.Group(), stem = new THREE.Mesh(new THREE.CylinderGeometry(.3, .46, .56, 48), neck); stem.position.y = .16; N.add(stem);
  const prof = [[.17, .34], [.33, .36], [.5, .4], [.56, .5], [.55, .62], [.48, .76], [.37, .87], [.26, .92], [.19, .9], [.17, .78]].map(a => new THREE.Vector2(...a));
  N.add(new THREE.Mesh(new THREE.LatheGeometry(new THREE.SplineCurve(prof).getPoints(48), 72), silicone));
  const mesh = new THREE.Mesh(new THREE.CircleGeometry(.18, 32), grille('#3a3c40', '#0c0d0f', 5)); mesh.rotation.x = -Math.PI / 2; mesh.position.y = .84; N.add(mesh);
  N.quaternion.setFromUnitVectors(V(0, 1, 0), V(...dir).normalize()); N.position.set(...at); N.scale.setScalar(size); return N;
}
/** Sweeps a cross-section down y. `at(t)` returns the section's points as [x, y, z]; `flat` keeps the facets hard. */
function loft(at, rows, flat, mat) {
  const pos = [], uv = [], idx = [], n = at(0).length;
  for (let i = 0; i <= rows; i++) { const pts = at(i / rows); for (let j = 0; j <= n; j++) { const q = pts[j % n]; pos.push(...q); uv.push(q[0] * 1.6, q[1]); } }
  for (let i = 0; i < rows; i++) for (let j = 0; j < n; j++) { const a = i * (n + 1) + j, b = a + n + 1; idx.push(a, b, a + 1, b, b + 1, a + 1); }
  for (const row of [0, rows]) for (let j = 1; j < n - 1; j++) { const a = row * (n + 1); idx.push(a, a + j, a + j + 1); }
  let g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2)); g.setIndex(idx);
  if (flat) g = g.toNonIndexed(); g.computeVertexNormals(); return new THREE.Mesh(g, mat);
}
function contacts(G, on, x, y, dy = .24) { for (const k of [-.5, .5]) G.add(patch(on, { x, y: y + k * dy, w: .055, lift: .02, back: true }, GOLD())); }
const dot = (on, x, y, w = .028) => patch(on, { x, y, w, lift: .003 }, plastic('#08090a', .7));
const ellipse = (a, b, n = 16) => Array.from({ length: n }, (_, i) => { const t = i / n * 2 * Math.PI; return a * b / Math.hypot(b * Math.cos(t), a * Math.sin(t)); });

const superellipse = (a, b, e, n = 24) => Array.from({ length: n }, (_, i) => { const t = i / n * 2 * Math.PI; return (Math.abs(Math.cos(t) / a) ** e + Math.abs(Math.sin(t) / b) ** e) ** (-1 / e); });

/* ---------- models ---------- */
/** Buds and Buds+: a round button with a raised, rounded-triangle touch plate. Buds+ gained a second outer microphone. */
function firstGen({ ring, plate, soft, rim, plus, shine = 0, striped, side }) {
  const G = new THREE.Group(), shell = lacquer(ring, shine, .16), inner = plastic(soft, .5, .1);
  const b = pebble({ radii: [.93, .93, .92, .9, .89, .9, .92, .93, .93, .94, .96, .99, 1, .98, .95, .94], front: .46, back: .56, seam: -.04, dome: .8 }, shell, inner); G.add(b);
  G.add(patch(b, { x: .02, y: .02, w: .765, radii: [.92, .95, .94, .84, .78, .84, .94, .95, .9, .84, .84, .9, .98, .9, .84, .84], lift: .008 }, plastic(rim, .5)));
  G.add(patch(b, { x: .02, y: .02, w: .74, radii: [.92, .95, .94, .84, .78, .84, .94, .95, .9, .84, .84, .9, .98, .9, .84, .84], lift: .06 }, striped ? stripes(plate, .72, side) : (shine ? lacquer(plate, shine, .3) : plastic(plate, .42, .25))));
  G.add(dot(b, .02, -.83)); if (plus) G.add(patch(b, { x: .6, y: .56, w: .06, h: .026, roll: -.8, lift: .003 }, plastic('#08090a', .7)));
  // The silicone wing that locks into the ear.
  const wing = pebble({ radii: [.98, .97, .97, 1.0, 1.08, 1.2, 1.16, 1.0, .96, .96, .96, .96, .97, .98, .98, .98], front: .1, back: .14, groove: 0 }, inner, inner); wing.position.z = -.2; G.add(wing);
  G.add(tip([-.28, -.2, -.36], [-.62, -.3, -.72], .92, inner, plastic(soft, .62))); contacts(G, b, .4, .04); return G;
}
/** Buds Live: the kidney bean. No tip, a glossy shell, two microphones, a side grille and a long vent. */
function live({ color, dark, shine = .55, striped, side }) {
  const G = new THREE.Group(), shell = lacquer(color, shine, .24), b = pebble({
    radii: superellipse(.6, 1, 2.5), front: .46, back: .5, seam: -.12, groove: .012,
    warp: v => { v.x += .06 - .17 * v.y * v.y; if (v.x < .1) v.x += .12 * Math.exp(-((v.y / .3) ** 2)) * Math.min(1, (.1 - v.x) / .4); } }, shell, plastic(dark, .3, .8)); G.add(b);
  G.add(dot(b, 0, .5, .042)); G.add(dot(b, .24, -.36, .042));
  G.add(patch(b, { x: .32, y: -.02, w: .026, h: .24, roll: .06, lift: .012, bend: 0 }, shell));
  if (striped) G.add(patch(b, { x: -.03, y: .84, w: .2, h: .085, lift: .004, radii: [1, 1.05, 1.28, 1.05, 1, 1.05, 1.28, 1.05] }, stripes(color, .4, side)));
  G.add(patch(b, { x: -.32, y: .02, w: .07, h: .17, lift: .006, radii: [1, 1.12, 1.08, 1.02, 1, 1.02, 1.08, 1.12, 1, 1.12, 1.08, 1.02, 1, 1.02, 1.08, 1.12] }, grille('#4a3a34', '#120c0a', 17)));
  G.add(patch(b, { x: -.12, y: .46, w: .24, h: .17, roll: .5, lift: .02, back: true }, grille('#3a3c40', '#0c0d0f', 7)));
  G.add(patch(b, { x: -.02, y: -.46, w: .1, lift: .006, back: true }, plastic('#08090a', .15, 1))); contacts(G, b, .22, 0); return G;
}
/** Buds Pro: a glossy egg over a matte base, with a curved vent, and the tip pointing down. */
function pro({ gloss, matte, shine = 0 }) {
  const G = new THREE.Group(), base = plastic(matte, .55, .05), b = pebble({
    radii: [.84, .87, .9, .92, .92, .9, .86, .8, .76, .76, .8, .84, .86, .86, .84, .83], front: .5, back: .5, seam: .02, groove: .03, dome: .9 }, lacquer(gloss, shine, .12), base); G.add(b);
  G.add(patch(b, { x: .26, y: -.36, w: .29, h: .115, roll: .62, lift: .008, bend: -.7, radii: [1, 1.12, 1.1, 1.02, 1, 1.02, 1.1, 1.12, 1, 1.12, 1.1, 1.02, 1, 1.02, 1.1, 1.12] }, lacquer(gloss, shine, .3)));
  G.add(patch(b, { x: .26, y: -.36, w: .25, h: .08, roll: .62, lift: .014, bend: -.7, radii: [1, 1.12, 1.1, 1.02, 1, 1.02, 1.1, 1.12, 1, 1.12, 1.1, 1.02, 1, 1.02, 1.1, 1.12] }, grille('#6a6d73', '#08090a', 14)));
  G.add(patch(b, { x: -.32, y: .72, w: .09, h: .03, roll: .45, lift: .003 }, plastic('#08090a', .7)));
  const neck = pebble({ radii: ellipse(.6, .66), front: .36, back: .4, groove: 0 }, base, base); neck.position.set(-.16, -.42, -.24); G.add(neck);
  G.add(tip([-.2, -.52, -.3], [-.3, -.8, -.34], .92, base, plastic(matte, .62))); contacts(G, b, .3, .24); return G;
}
/** Buds2: a small glossy pebble, narrower at the top, with a large round tip. */
function buds2({ gloss, soft, striped, side }) {
  const G = new THREE.Group(), inner = plastic(soft, .3, .6);
  const b = pebble({ radii: [.8, .8, .82, .88, .95, .9, .82, .76, .76, .8, .87, .92, .93, .92, .88, .83], front: .5, back: .54, seam: -.08, dome: .92 }, plastic(gloss, .1, 1), inner); G.add(b);
  if (striped) G.add(patch(b, { x: .02, y: .8, w: .15, h: .075, lift: .004, radii: [1, 1.05, 1.28, 1.05, 1, 1.05, 1.28, 1.05] }, stripes(gloss, .3, side)));
  G.add(dot(b, .3, .52, .034)); G.add(dot(b, .16, -.68, .034));
  G.add(tip([-.32, -.24, -.34], [-.72, -.26, -.62], .98, inner, plastic(soft, .58))); contacts(G, b, .34, .06); return G;
}
/** Buds2 Pro: a matte egg with a wide vent across the top. */
function buds2Pro({ shell, soft, silicone }) {
  const G = new THREE.Group(), inner = plastic(soft, .3, .5);
  const b = pebble({ radii: [.83, .81, .81, .87, .93, .87, .81, .79, .81, .86, .89, .88, .87, .88, .89, .86], front: .47, back: .58, seam: -.07 }, plastic(shell, .5, .12), inner); G.add(b);
  G.add(patch(b, { x: .02, y: .69, w: .32, h: .13, lift: .006, bend: -.55, radii: [1, 1.04, 1.02, 1, 1, 1, 1.02, 1.04, 1, .82, .62, .55, .53, .55, .62, .82] }, grille('#4d5056', '#08090a', 13)));
  G.add(dot(b, .06, -.55, .036)); G.add(patch(b, { x: -.07, y: -.565, w: .11, h: .02, roll: -.08, lift: .003 }, plastic(silicone, .7)));
  G.add(tip([-.3, -.16, -.36], [-.72, -.2, -.62], .92, inner, plastic(silicone, .62))); contacts(G, b, .36, 0); return G;
}
/** Buds FE: a flat rounded-square touch plate inside a silicone sleeve with a pointed wing. */
function fe({ shell, plate, soft, rim }) {
  const G = new THREE.Group(), inner = plastic(soft, .5, .1);
  const b = pebble({ radii: [.8, .79, .79, .81, .82, .8, .77, .74, .74, .78, .83, .87, .88, .87, .84, .82], front: .44, back: .54, seam: -.06, dome: .85 }, plastic(shell, .34, .35), inner); G.add(b);
  G.add(patch(b, { x: .02, y: .02, w: .48, h: .59, roll: -.12, lift: .008, radii: [1, 1.03, 1.1, 1.03, 1, 1.03, 1.1, 1.03] }, plastic(rim, .5)));
  G.add(patch(b, { x: .02, y: .02, w: .46, h: .57, roll: -.12, lift: .055, radii: [1, 1.03, 1.1, 1.03, 1, 1.03, 1.1, 1.03] }, plastic(plate, .3, .5)));
  G.add(dot(b, .47, .5, .03)); G.add(dot(b, -.06, -.72, .032));
  const wing = pebble({ radii: [.93, .93, .92, .96, 1.18, .98, .84, .8, .8, .82, .86, .9, .91, .9, .9, .92], front: .13, back: .18, groove: 0 }, inner, inner); wing.position.z = -.16; G.add(wing);
  G.add(tip([-.3, -.24, -.34], [-.7, -.34, -.62], .92, inner, plastic(soft, .62))); contacts(G, b, .32, .02); return G;
}
/** Buds Core: a glossy pebble with a flat oval face, in a soft sleeve whose fin stands tall above it. */
function budsCore({ gloss, face, soft }) {
  const G = new THREE.Group(), inner = plastic(soft, .5, .1), flat = .36;
  // The front is cut nearly flat, which leaves the oval face with a soft edge.
  const b = pebble({ radii: [.8, .8, .81, .83, .85, .84, .82, .8, .8, .82, .86, .89, .9, .88, .84, .81], front: .52, back: .54, seam: -.1, dome: .9,
    warp: v => { if (v.z > flat) v.z = flat + (v.z - flat) * .3; } }, plastic(gloss, .12, 1), inner); G.add(b);
  G.add(patch(b, { x: .02, y: .02, w: .47, h: .56, lift: .01, radii: [1, 1.03, 1.08, 1.03, 1, 1.03, 1.08, 1.03] }, plastic(face, .3, .6)));
  G.add(dot(b, .5, .5, .034)); G.add(dot(b, -.06, -.68, .032));
  const fin = pebble({ radii: [.9, .95, 1.02, 1.13, 1.3, 1.0, .85, .8, .78, .8, .84, .87, .88, .87, .85, .86], front: .13, back: .2, groove: 0 }, inner, inner); fin.position.z = -.15; G.add(fin);
  G.add(tip([-.3, -.26, -.34], [-.7, -.4, -.6], .92, inner, plastic(soft, .6))); contacts(G, b, .32, .02); return G;
}
/**
 * Buds On: a clip instead of a plug. A speaker ball and a battery ball sit side by side, and a flexible band arches from one to the other.
 * The battery ball is cut off flat on its far side; that is the touch face.
 */
function budsOn({ ball, ring, band, sensor }) {
  const G = new THREE.Group(), shell = plastic(ball, .44, .12), matte = plastic(ring, .55, .05), strap = plastic(band, .5, .1), dark = plastic('#060708', .6);
  const speaker = pebble({ radii: superellipse(.48, .49, 2), front: .47, back: .47, groove: 0 }, shell, shell); speaker.position.set(-.47, -.34, 0); G.add(speaker);
  // The battery ball, turned around the axis that runs to the touch face. Rows are [along the axis, radius, squareness].
  const tilt = -.24, at = V(.49, -.31, 0), turned = (rows, mat) => {
    const curve = new THREE.CatmullRomCurve3(rows.map(r => V(...r)), false, 'centripetal'), n = 96;
    const mesh = loft(t => { const { x: along, y: r, z: e } = curve.getPoint(t); return Array.from({ length: n }, (_, j) => {
      const a = -j / n * 2 * Math.PI, u = r * sgnPow(Math.cos(a), 2 / e), v = r * sgnPow(Math.sin(a), 2 / e);
      return [at.x + along * Math.cos(tilt) - u * Math.sin(tilt), at.y + along * Math.sin(tilt) + u * Math.cos(tilt), v]; }); }, 72, false, mat);
    // Each row repeats its first point, so share the normal across that join.
    const nr = mesh.geometry.attributes.normal; for (let i = 0; i <= 72; i++) { const a = i * (n + 1), b = a + n, m = V(nr.getX(a) + nr.getX(b), nr.getY(a) + nr.getY(b), nr.getZ(a) + nr.getZ(b)).normalize(); nr.setXYZ(a, m.x, m.y, m.z); nr.setXYZ(b, m.x, m.y, m.z); }
    G.add(mesh); return mesh; };
  const R = .47, round = Array.from({ length: 10 }, (_, i) => { const a = i / 9 * 1.62; return [-R * Math.cos(a), Math.max(.002, R * Math.sin(a)), 2]; });
  const battery = turned(round, shell), belt = turned([[.02, .468, 2], [.08, .47, 2.04], [.15, .468, 2.1], [.2, .462, 2.16]], matte);
  turned([[.198, .455, 2.16], [.215, .468, 2.2], [.28, .45, 2.3], [.325, .428, 2.36], [.35, .395, 2.4], [.362, .33, 2.4], [.366, .2, 2.3], [.367, .002, 2.2]], shell);
  // The band: a wide flat strap over the speaker ball that narrows into a stalk on the battery ball.
  const path = new THREE.CatmullRomCurve3([[-.9, -.74], [-.955, -.45], [-.93, -.1], [-.77, .27], [-.41, .59], [.08, .74], [.5, .64], [.71, .4], [.7, .1], [.62, -.1]].map(([x, y]) => V(x, y, 0)));
  const rows = 160, strip = loft(t => {
    const c = path.getPointAt(t), d = path.getTangentAt(t), s = THREE.MathUtils.smoothstep(t, .12, .8), foot = THREE.MathUtils.smoothstep(t, .86, 1), near = Math.min(1, t * path.getLength() / .13);
    const wide = (.23 - .1 * s + .07 * foot) * Math.max(.02, (1 - (1 - near) ** 2.6) ** (1 / 2.6)), thick = (.055 + .06 * s + .06 * foot) * Math.max(.1, Math.sqrt(1 - (1 - Math.min(1, near * 2.2)) ** 2));
    return Array.from({ length: 48 }, (_, j) => { const a = -j / 48 * 2 * Math.PI, u = thick * sgnPow(Math.sin(a), .75), w = wide * sgnPow(Math.cos(a), .75); return [c.x - d.y * u, c.y + d.x * u, w]; });
  }, rows, false, strap); G.add(strip);
  // The round vent at the free end of the band.
  const end = path.getPointAt(.115), out = path.getTangentAt(.115), away = V(-out.y, out.x, 0);
  for (const [r, lift, mat] of [[.165, .058, dark], [.145, .062, grille('#6a6d73', '#08090a', 5)]]) { const m = new THREE.Mesh(new THREE.CircleGeometry(r, 48), mat); m.quaternion.setFromUnitVectors(V(0, 0, 1), away); m.position.copy(end).addScaledVector(away, lift); G.add(m); }
  // Vents on the speaker ball, a microphone in the belt, and the metal wear sensor.
  for (const [x, y, roll] of [[-.53, .02, -.05], [-.33, -.01, .3], [-.68, -.68, .4], [-.61, -.715, .3]]) G.add(patch(speaker, { x, y, w: .017, h: .05, roll, lift: .003 }, dark));
  G.add(patch(belt, { x: .585, y: -.34, w: .05, h: .062, lift: .012 }, dark)); G.add(patch(battery, { x: .31, y: -.56, w: .062, h: .07, roll: .3, lift: .01 }, metal(sensor, .35)));
  for (const y of [-.42, -.2]) G.add(patch(battery, { x: .3, y, w: .035, lift: .01, back: true }, GOLD())); return G;
}
/** The head shared by the stemmed pairs: an egg leaning towards the ear. */
const HEAD = [.6, .62, .66, .68, .68, .69, .73, .79, .84, .86, .82, .74, .66, .6, .57, .58];
const HEAD_OPEN = [.6, .62, .66, .68, .68, .69, .73, .8, .87, .92, .9, .8, .68, .6, .57, .58];
/** Buds3 family: a faceted blade stem with a dark light strip on its ridge. */
function blade3({ head, stem, strip, soft, tipped, lights, roughness }) {
  const G = new THREE.Group(), shell = roughness ? plastic(head, roughness, .1) : metal(head, .27), inner = roughness ? plastic(head, .5) : metal(head, .4);
  const b = pebble({ radii: tipped ? HEAD : HEAD_OPEN, front: .42, back: .5, seam: -.2, groove: .012, warp: v => {
    // Pull the front into the soft cone that runs out to the ridge.
    if (v.z > 0) { const d = Math.hypot(v.x - .2, v.y - .12); v.z += .13 * Math.max(0, 1 - d / .75) ** 1.5; } } }, shell, inner);
  b.position.y = .62; b.updateMatrixWorld(); G.add(b);
  const top = .8, end = -1.42, x0 = .2, z0 = .26, facet = roughness ? plastic(stem, roughness, .1) : metal(stem, .3);
  const section = [[-.235, -.02], [-.2, .06], [-.035, .225], [.035, .225], [.2, .06], [.235, -.02], [.15, -.17], [-.15, -.17]];
  G.add(loft(t => section.map(([x, z]) => { const y = top + (end - top) * t, k = Math.min(1, t / .16); return [x0 + x * (.55 + .45 * k), y + (t === 1 ? Math.abs(x) * .32 : 0), z0 + z - .24 * (1 - k) ** 2]; }), 60, true, facet));
  G.add(loft(t => [[-.036, .2], [-.036, .236], [.036, .236], [.036, .2]].map(([x, z]) => { const y = top - .1 + (end + .012 - top + .1) * t; const k = Math.min(1, (top - y) / ((top - end) * .16)); return [x0 + x, y, z0 + z - .24 * (1 - k) ** 2]; }), 60, true, plastic('#050607', .12, 1)));
  G.add(patch(b, { x: .42, y: .92, w: .085, h: .1, roll: -.6, lift: .006, radii: [1, .86, .92, .86, 1, .86, .92, .86] }, grille('#2c2e33', '#08090a', 9)));
  if (!tipped) G.add(patch(b, { x: -.3, y: 1.08, w: .14, h: .035, roll: .75, lift: .005 }, plastic('#101113', .5)));
  if (lights) for (const [s, c] of [[-1, '#e0532f'], [1, '#2f6de0']]) { const m = new THREE.Mesh(new THREE.BoxGeometry(.1, .03, .1), plastic(c, .4)); m.position.set(x0 + s * .16, end + .075, z0 - .02); G.add(m); }
  if (tipped) G.add(tip([-.34, .5, -.2], [-.8, -.26, -.5], .86, inner, plastic(soft, .6)));
  else openEar(G, b, soft);
  for (const k of [-.09, .09]) { const m = new THREE.Mesh(new THREE.SphereGeometry(.035, 16, 12), GOLD()); m.position.set(x0 + k, -1.1, z0 - .17); G.add(m); }
  return G;
}
/** Buds4 family: a flat brushed-metal blade with a round grille, laid over a smooth head. */
function blade4({ head, soft, blade, tipped }) {
  const G = new THREE.Group(), shell = plastic(head, .3, .5), inner = plastic(soft, .45, .2);
  const b = pebble({ radii: tipped ? HEAD : HEAD_OPEN, front: .42, back: .5, seam: -.1, groove: .014, dome: .9 }, shell, inner); b.position.y = .62; b.updateMatrixWorld(); G.add(b);
  const top = 1.16, end = -1.42, w = .245, x0 = .13, mat = brushed(blade);
  // The blade hugs the head, dips at the pinch point, then runs straight down.
  const zAt = y => .4 - .07 * Math.max(0, (y - .62) / .55) ** 2 - .1 / (1 + Math.exp((y - .36) / .045));
  const slab = loft(t => { const e = .5 - .5 * Math.cos(Math.PI * t), y = top + (end - top) * e, c = Math.min(1, Math.max(0, Math.min(top - y, y - end) / w)), ww = Math.max(.004, w * Math.sqrt(1 - (1 - c) ** 2));
    return Array.from({ length: 48 }, (_, j) => { const a = -j / 48 * 2 * Math.PI; return [x0 + ww * sgnPow(Math.cos(a), .34), y, zAt(y) + Math.min(.075, ww) * sgnPow(Math.sin(a), .34)]; }); }, 160, false, mat); G.add(slab);
  const spine = loft(t => { const y = .5 + (end + .2 - .5) * t; return Array.from({ length: 32 }, (_, j) => { const a = -j / 32 * 2 * Math.PI; return [x0 + .19 * Math.cos(a), y, zAt(y) - .06 + (Math.sin(a) < 0 ? .17 : .05) * Math.sin(a)]; }); }, 40, false, inner); G.add(spine);
  G.add(patch(slab, { x: x0, y: .9, w: .172, lift: .006, radii: [1, 1.03, 1.06, 1.03, 1, 1.03, 1.06, 1.03] }, metal('#8d9096', .3)));
  G.add(patch(slab, { x: x0, y: .9, w: .152, lift: .012, radii: [1, 1.03, 1.06, 1.03, 1, 1.03, 1.06, 1.03] }, grille('#8f9298', '#26282b', 17)));
  if (tipped) G.add(tip([-.34, .5, -.2], [-.8, -.26, -.5], .86, inner, plastic(soft, .6))); else openEar(G, b, soft);
  for (const k of [-.09, .09]) { const m = new THREE.Mesh(new THREE.SphereGeometry(.035, 16, 12), GOLD()); m.position.set(x0 + k, -1.05, .1); G.add(m); }
  return G;
}
/**
 * The Soundcore pairs: a round head with a tip, behind a long paddle that is widest at the top and tapers down to the microphone.
 * `ends` and `wide` are the paddle's top and bottom and its half widths there, `ball` sizes the head, `face` lies on the paddle, set in by `inset`.
 */
function paddle({ head, stem, tips, gloss = .14, satin = .3, ends: [top, end], wide: [r0, r1], depth = .15, ball = 1, face, inset = .05, shine = 0, faceGloss = .2, edge, foot, slot }) {
  const G = new THREE.Group(), shell = plastic(head, gloss, .9), body = plastic(stem, satin, .5), x0 = .2;
  const b = pebble({ radii: HEAD.map(v => (v * .72 + .13) * ball), front: .4, back: .52, seam: -.16, groove: .012, dome: .95 }, shell, shell); b.position.set(.04, .6, -.04); b.updateMatrixWorld(); G.add(b);
  // Half the paddle's width at a height, and the same for an outline set in by `e`: two circles joined by straight sides.
  const half = (y, e = 0) => { const a = top - r0, c = end + r1, R = r0 - e, S = r1 - e;
    return y > a ? Math.sqrt(Math.max(0, R * R - (y - a) ** 2)) : y < c ? Math.sqrt(Math.max(0, S * S - (y - c) ** 2)) : S + (R - S) * (y - c) / (a - c); };
  // The front bulges a little around the head and settles as it runs down.
  const mid = y => .3 - .07 * (1 - THREE.MathUtils.smoothstep(y, -.5, .75)), round = y => { const c = Math.min(1, Math.max(0, Math.min(top - y, y - end) / .2)); return Math.max(.02, Math.sqrt(1 - (1 - c) ** 2)); };
  const front = (x, y) => mid(y) + depth * round(y) * (1 - Math.min(1, Math.abs(x) / Math.max(.004, half(y))) ** 2.7) ** (1 / 2.7);
  const sweep = t => top + (end - top) * (.5 - .5 * Math.cos(Math.PI * t));
  const slab = loft(t => { const y = sweep(t), w = Math.max(.004, half(y)), d = round(y);
    return Array.from({ length: 96 }, (_, j) => { const a = -j / 96 * 2 * Math.PI, c = Math.cos(a), z = Math.sin(a);
      return [x0 + w * sgnPow(c, 2 / 2.7), y, mid(y) + (z > 0 ? depth : depth * 1.5) * d * sgnPow(z, 2 / 2.7)]; }); }, 200, false, body);
  // Each row repeats its first point, so share the normal across that join.
  const nr = slab.geometry.attributes.normal; for (let i = 0; i <= 200; i++) { const a = i * 97, c = a + 96, m = V(nr.getX(a) + nr.getX(c), nr.getY(a) + nr.getY(c), nr.getZ(a) + nr.getZ(c)).normalize(); nr.setXYZ(a, m.x, m.y, m.z); nr.setXYZ(c, m.x, m.y, m.z); }
  G.add(slab);
  /** A sheet over the paddle's front, set in by `e` and raised by `lift`, from height `hi` down to `lo`. */
  const sheet = (e, lift, mat, width = y => half(y, e), hi = top - e, lo = end + e) => {
    const rows = 160, cols = 48, pos = [], uv = [], idx = [];
    for (let i = 0; i <= rows; i++) for (let j = 0; j <= cols; j++) {
      const y = hi + (lo - hi) * (.5 - .5 * Math.cos(Math.PI * i / rows)), u = -Math.cos(Math.PI * j / cols), x = u * width(y);
      const rim = Math.min(1, Math.min(hi - y, y - lo, (1 - Math.abs(u)) * width(y)) / .03);
      pos.push(x0 + x, y, front(x, y) + lift * Math.sqrt(1 - (1 - rim) ** 2) - (rim <= 0 ? .012 : 0)); uv.push(x, y);
    }
    for (let i = 0; i < rows; i++) for (let j = 0; j < cols; j++) { const a = i * (cols + 1) + j, c = a + cols + 1; idx.push(a, c, a + 1, c, c + 1, a + 1); }
    const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2)); g.setIndex(idx); g.computeVertexNormals();
    G.add(new THREE.Mesh(g, mat)); };
  if (edge) sheet(inset - .022, .01, metal(edge, .2, { envMapIntensity: 1.6 }));
  if (face) sheet(inset, .018, shine ? metal(face, faceGloss, { envMapIntensity: 1.7 }) : plastic(face, faceGloss, .8));
  const capsule = (r, hi, lo) => y => y > hi - r ? Math.sqrt(Math.max(0, r * r - (y - hi + r) ** 2)) : y < lo + r ? Math.sqrt(Math.max(0, r * r - (y - lo - r) ** 2)) : r;
  if (foot) { const [r, hi, lo] = foot; sheet(0, .036, plastic('#08090a', .18, 1), capsule(r, hi, lo), hi, lo); }
  if (slot) { const [r, hi, lo] = slot; sheet(0, .02, plastic('#0b0c0e', .5), capsule(r, hi, lo), hi, lo); }
  G.add(tip([-.3, .5, -.24], [-.82, -.24, -.5], .9, shell, plastic(tips, .5, .15)));
  G.add(patch(b, { x: .12, y: .86, w: .06, h: .028, roll: -.5, lift: .008, back: true }, plastic('#08090a', .4)));
  for (const y of [end + .62, end + .3]) { const m = new THREE.Mesh(new THREE.SphereGeometry(.05, 20, 14), GOLD()); m.scale.z = .5; m.position.set(x0, y, mid(y) - depth * 1.5); G.add(m); }
  return G;
}
/** Tipless pairs have an open speaker port facing the ear. */
function openEar(G, b, soft) {
  G.add(patch(b, { x: -.4, y: .46, w: .24, h: .16, roll: .5, lift: .012, back: true }, plastic(soft, .5)));
  G.add(patch(b, { x: -.4, y: .46, w: .2, h: .12, roll: .5, lift: .02, back: true }, grille('#54575d', '#08090a', 14)));
  G.add(patch(b, { x: .08, y: .8, w: .1, h: .07, lift: .006, back: true }, plastic('#08090a', .15, 1)));
}

/** Resting pose [pitch, yaw, roll]: left shows its touch face, right turns to show what goes in the ear. */
const PEBBLE_POSE = { L: [-.1, .5, .12], R: [.15, -2.7, .2] };
const LIVE_POSE = { L: [-.08, .4, -.18], R: [.08, -.5, .2] };
const PADDLE_POSE = { L: [-.05, .02, .14], R: [.06, -2.65, .12] };
const CLIP_POSE = { L: [.1, -.5, .04], R: [.12, -.42, -.06] };
const STEM_POSE = { L: [-.06, .3, .1], R: [.06, -2.65, .12] };
/** Every colour each pair was sold in. The first one stands in until the colour is known. */
const FINISHES = {
  buds: [firstGen, {
    white: { ring: '#eceef0', plate: '#f6f7f8', soft: '#e3e5e8', rim: '#9fa3a9' },
    black: { ring: '#1b1c1f', plate: '#2a2c30', soft: '#222327', rim: '#0c0d0f' },
    silver: { ring: '#b9bec6', plate: '#d5d9e0', soft: '#a9adb4', rim: '#7b8088', shine: .7 },
    yellow: { ring: '#f2dc3c', plate: '#f7e65e', soft: '#ead338', rim: '#a8961c' },
  }],
  buds_plus: [firstGen, {
    black: { ring: '#1b1c1f', plate: '#2a2c30', soft: '#222327', rim: '#0c0d0f', plus: true },
    white: { ring: '#eceef0', plate: '#f3f2f7', soft: '#e3e5e8', rim: '#9fa3a9', plus: true },
    light_blue: { ring: '#a9cfe8', plate: '#b9cde4', soft: '#a6cce6', rim: '#6d94b0', plus: true },
    pink: { ring: '#f79db0', plate: '#eda4b8', soft: '#f59bae', rim: '#b8687a', plus: true },
    red: { ring: '#bd1622', plate: '#c81a2a', soft: '#b81a24', rim: '#5e0a10', plus: true },
    deep_blue: { ring: '#262a86', plate: '#2226a0', soft: '#272b80', rim: '#0f1140', plus: true },
    bts: { ring: '#26272b', plate: '#5a249e', soft: '#1b1c1f', rim: '#0c0d0f', plus: true },
    thom_browne: { ring: '#7f8186', plate: '#85878b', soft: '#a3a5a9', rim: '#4e5054', plus: true, shine: .6, striped: true },
  }],
  buds_live: [live, {
    bronze: { color: '#cf7f5e', dark: '#8f5440' },
    black: { color: '#7b828d', dark: '#1d2026', shine: .85 },
    white: { color: '#eff0f2', dark: '#d9dbde', shine: 0 },
    onyx: { color: '#1b1d1f', dark: '#0f1011', shine: .15 },
    red: { color: '#b3141c', dark: '#5e0a10', shine: .4 },
    blue: { color: '#1b2590', dark: '#0d1248', shine: .4 },
    thom_browne: { color: '#85878a', dark: '#5b5d60', shine: .35, striped: true },
  }],
  buds_pro: [pro, {
    black: { gloss: '#1d1e22', matte: '#26272b' },
    silver: { gloss: '#c9cbcf', matte: '#c3c5c9', shine: .9 },
    violet: { gloss: '#a9a4e6', matte: '#a7a3d2', shine: .75 },
    white: { gloss: '#eceef0', matte: '#e3e5e8' },
  }],
  buds_2: [buds2, {
    white: { gloss: '#eceef0', soft: '#e6e8ea' },
    graphite: { gloss: '#3b3c40', soft: '#4a4b50' },
    onyx: { gloss: '#141517', soft: '#1c1d20' },
    olive: { gloss: '#c3c49c', soft: '#c6c8a4' },
    lavender: { gloss: '#cbbcdc', soft: '#cfc2e0' },
    thom_browne: { gloss: '#eeeeec', soft: '#e8e8e6', striped: true },
    maison_kitsune: { gloss: '#ecebd6', soft: '#e9e8d4' },
  }],
  buds_2_pro: [buds2Pro, {
    graphite: { shell: '#3d3f45', soft: '#2b2d32', silicone: '#1f2024' },
    white: { shell: '#eceef0', soft: '#e4e6e9', silicone: '#dcdee2' },
    violet: { shell: '#b3a1cf', soft: '#a693c4', silicone: '#9a88b8' },
  }],
  buds_fe: [fe, {
    white: { shell: '#eceef0', plate: '#f7f8f9', soft: '#e3e5e8', rim: '#9fa3a9' },
    graphite: { shell: '#3e3f42', plate: '#46474a', soft: '#333437', rim: '#18191b' },
  }],
  buds_core: [budsCore, {
    black: { gloss: '#111214', face: '#17181a', soft: '#191a1c' },
    white: { gloss: '#eff0f2', face: '#e9ebed', soft: '#e3e5e8' },
  }],
  buds_3: [blade3, {
    silver: { head: '#c6c7c8', stem: '#b4b5b7', soft: '#6e7076', tipped: false, lights: true },
    white: { head: '#eceef0', stem: '#e9ebed', soft: '#c9ccd1', tipped: false, lights: true, roughness: .25 },
  }],
  buds_3_pro: [blade3, {
    silver: { head: '#c6c7c8', stem: '#b4b5b7', soft: '#3a3b3f', tipped: true, lights: true },
    white: { head: '#eceef0', stem: '#e9ebed', soft: '#dfe1e5', tipped: true, lights: true, roughness: .25 },
  }],
  buds_3_fe: [blade3, {
    black: { head: '#3f434b', stem: '#444850', soft: '#2f3238', tipped: true, roughness: .42 },
    gray: { head: '#d2d3d2', stem: '#cfd0cf', soft: '#3a3c42', tipped: true, roughness: .42 },
  }],
  buds_on: [budsOn, {
    black: { ball: '#17181a', ring: '#101113', band: '#1b1c1e', sensor: '#9a9da2' },
  }],
  buds_4: [blade4, {
    white: { head: '#eceef0', soft: '#e0e2e5', blade: '#c3c5ca', tipped: false },
    black: { head: '#2b2f33', soft: '#26292d', blade: '#8d9097', tipped: false },
  }],
  buds_4_pro: [blade4, {
    black: { head: '#1f2125', soft: '#26282c', blade: '#8d9097', tipped: true },
    white: { head: '#eceef0', soft: '#e0e2e5', blade: '#c3c5ca', tipped: true },
    pink_gold: { head: '#f3ddd6', soft: '#efd8d0', blade: '#e6cabf', tipped: true },
  }],
};
const P20I = { ends: [1.12, -1.2], wide: [.33, .235], depth: .14, inset: .06, faceGloss: .3 };
const P30I = { ends: [1.1, -.92], wide: [.37, .29], depth: .2, satin: .42, ball: 1.02, slot: [.035, -.72, -.82] };
const LIBERTY_4 = { ends: [1.16, -1.34], wide: [.31, .2], depth: .13, inset: .035, shine: 1, faceGloss: .3, foot: [.085, -.92, -1.24] };
const LIBERTY_5 = { ends: [1.14, -1.36], wide: [.3, .2], depth: .14, satin: .12, inset: .06, faceGloss: .08, slot: [.024, -1.0, -1.18] };
/** Made by eye from product photos and without the maker's logo. Black first, since the earbuds do not say their colour. */
Object.assign(FINISHES, {
  soundcore_p20i: [paddle, {
    black: { ...P20I, head: '#17181b', stem: '#1c1d20', face: '#222327', tips: '#18191b' },
    white: { ...P20I, head: '#eef0f2', stem: '#eef0f2', face: '#f5f6f8', tips: '#e6e8eb' },
  }],
  soundcore_p30i: [paddle, {
    black: { ...P30I, head: '#131417', stem: '#26272b', tips: '#1a1b1d' },
    white: { ...P30I, head: '#131417', stem: '#f1f2f4', tips: '#1e1f22' },
  }],
  soundcore_liberty_4_nc: [paddle, {
    black: { ...LIBERTY_4, head: '#0f1013', stem: '#121317', face: '#777a80', tips: '#2f2b29' },
    white: { ...LIBERTY_4, head: '#f1f2f3', stem: '#eef0f1', face: '#d3d4d6', tips: '#e4e5e8' },
  }],
  soundcore_liberty_5: [paddle, {
    black: { ...LIBERTY_5, head: '#121418', stem: '#14161b', face: '#1d2129', edge: '#7e8594', tips: '#33353a' },
    white: { ...LIBERTY_5, head: '#f3f4f5', stem: '#f0f1f3', face: '#f6f7f8', edge: '#a9adb6', tips: '#e0e3e7' },
    blue: { ...LIBERTY_5, head: '#0a2c55', stem: '#0b3868', face: '#08305e', edge: '#7aa3d2', tips: '#33495f' },
    apricot: { ...LIBERTY_5, head: '#f2bd9f', stem: '#efb595', face: '#f3bfa3', edge: '#c08e74', tips: '#efcbb8' },
  }],
});
const SHAPES = {
  buds: { pose: PEBBLE_POSE, size: .84 }, buds_plus: { pose: PEBBLE_POSE, size: .84 }, buds_live: { pose: LIVE_POSE, size: .98 },
  buds_pro: { pose: { L: [-.1, .3, .12], R: PEBBLE_POSE.R }, size: .84 }, buds_2: { pose: PEBBLE_POSE, size: .88 },
  buds_2_pro: { pose: PEBBLE_POSE, size: .9 }, buds_fe: { pose: PEBBLE_POSE, size: .9 }, buds_core: { pose: PEBBLE_POSE, size: .86 }, buds_3: { pose: STEM_POSE, size: .92 },
  buds_3_pro: { pose: STEM_POSE, size: .92 }, buds_3_fe: { pose: STEM_POSE, size: .92 }, buds_on: { pose: CLIP_POSE, size: 1 }, buds_4: { pose: STEM_POSE, size: .93 },
  buds_4_pro: { pose: STEM_POSE, size: .915 },
  soundcore_p20i: { pose: PADDLE_POSE, size: 1 }, soundcore_p30i: { pose: PADDLE_POSE, size: 1.04 }, soundcore_liberty_4_nc: { pose: PADDLE_POSE, size: .95 }, soundcore_liberty_5: { pose: PADDLE_POSE, size: .95 },
};
/** One entry per model and finish, named like the files: buds_2_pro_graphite. */
const MODELS = {};
for (const [model, [shape, finishes]] of Object.entries(FINISHES)) for (const [finish, look] of Object.entries(finishes)) {
  MODELS[`${model}_${finish}`] = { model, ...SHAPES[model], build: side => shape({ ...look, side }) };
}
