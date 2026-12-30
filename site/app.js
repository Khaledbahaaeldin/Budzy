/* The page around the stage: which part is in view, the controls, and the small animations that share its springs. */
{
  const $ = (s, r = document) => r.querySelector(s), $$ = (s, r = document) => [...r.querySelectorAll(s)], root = document.documentElement;
  const { Spring, still, everyFrame } = Stage;
  const wavyLine = (from, to, amp, phase = 0) => { let d = ''; for (let x = from; x <= to; x += 2) d += (d ? 'L' : 'M') + x.toFixed(1) + ' ' + (8 + Math.sin(x * .16 - phase) * amp * Math.min(1, (to - x) / 14)).toFixed(2); return d || `M${from} 8h.01`; };
  /** Arrow keys and roles for a row of buttons where one is chosen. */
  const choose = (group, onPick) => {
    const items = () => $$('[role=radio]', group), mark = b => items().forEach(x => { x.setAttribute('aria-checked', x === b); x.tabIndex = x === b ? 0 : -1; });
    mark(items().find(x => x.getAttribute('aria-checked') === 'true'));
    group.addEventListener('click', e => { const b = e.target.closest('[role=radio]'); if (b) { mark(b); onPick(b, true); } });
    group.addEventListener('keydown', e => { const step = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 }[e.key]; if (!step) return; e.preventDefault(); const l = items(), b = l[(l.indexOf(document.activeElement) + step + l.length) % l.length]; b.focus(); mark(b); onPick(b, true); });
    return b => { mark(b); onPick(b, false); };
  };
  $$('[data-shape]').forEach(p => p.setAttribute('d', Stage.pathOf(p.dataset.shape, 46)));
  $$('[data-grab]').forEach(Stage.hold);

  /* ---------- the tour ---------- */
  const names = ['hero', 'noise', 'rules', 'gestures', 'pairs'], labels = ['Start', 'Noise control', 'Rules', 'Head gestures', 'Earbuds'], rail = $('.rail');
  rail.innerHTML = names.map((n, i) => `<a href="#${n === 'hero' ? 'top' : n}" data-to="${n}" aria-label="${labels[i]}"><svg viewBox="-54 -54 108 108" aria-hidden="true"><path d="${Stage.pathOf('cookie9', 46)}"/></svg></a>`).join('');
  const arrive = {}; let current = 'hero';
  function show(name) {
    if (name === current) return; current = name; Stage.go(name); Stage.drift();
    const inTour = names.includes(name);
    if (inTour) { $$('.panel').forEach(p => { const on = p.dataset.panel === name; p.classList.toggle('on', on); p.inert = !on; }); $$('a', rail).forEach(a => a.toggleAttribute('aria-current', a.dataset.to === name)); }
    root.classList.toggle('docked', name === 'dock'); (arrive[name] || (() => {}))();
  }
  $$('.panel').forEach(p => { p.inert = !p.classList.contains('on'); }); $('a', rail).setAttribute('aria-current', '');
  // Whatever crosses the middle of the window decides the scene.
  const middle = new IntersectionObserver(list => { for (const e of list) if (e.isIntersecting) show(e.target.dataset.scene || ('end' in e.target.dataset ? 'end' : 'dock')); }, { rootMargin: '-50% 0px -50% 0px' });
  $$('.stop,[data-dock],[data-end]').forEach(el => middle.observe(el));
  const entering = new IntersectionObserver(list => { for (const e of list) if (e.isIntersecting) { e.target.classList.add('seen'); entering.unobserve(e.target); } }, { rootMargin: '0px 0px -12% 0px' });
  $$('[data-in]').forEach((el, i) => { el.style.setProperty('--i', i % 4); entering.observe(el); });

  /* ---------- noise control ---------- */
  const MODES = { off: ['Off', 'No noise control'], anc: ['ANC', 'Outside noise is cancelled'], open: ['Transparent', 'Outside sound comes through'] };
  const swapText = (el, text) => { if (el.textContent === text) return; el.classList.remove('fresh'); void el.offsetWidth; el.textContent = text; el.classList.add('fresh'); };
  const setMode = m => { Stage.setMode(m); swapText($('#mode-title'), MODES[m][0]); swapText($('#mode-text'), MODES[m][1]); };
  const pickMode = choose($('.modes'), b => setMode(b.dataset.mode));

  /* ---------- rules: the song decides, until you do ---------- */
  const SONGS = [[[-2, 0, 2, 3, 2, 0, -1, -2, -3], 'anc'], [[-3, -1, 0, 1, 2, 3, 4, 3, 2], 'open'], [[6, 4, 2, 0, 0, 0, 0, 0, 0], 'anc']]; let song = 0, touched = false, timer = 0;
  const pickSong = choose($('.songs'), (b, byHand) => { song = +b.dataset.song; if (byHand) touched = true; Stage.tune(SONGS[song][0]); pickMode($(`[data-mode=${SONGS[song][1]}]`)); Stage.drift(); });
  arrive.rules = () => { clearInterval(timer); Stage.tune(SONGS[song][0]); if (still.matches || touched) return; timer = setInterval(() => { if (current !== 'rules' || touched || document.hidden) return clearInterval(timer); pickSong($(`[data-song="${(song + 1) % 3}"]`)); }, 3000); };

  /* ---------- gestures ---------- */
  const TRACKS = [['Blue in Green', 'Miles Davis'], ['Tadow', 'Masego, FKJ'], ['Strings of Life', 'Rhythim Is Rhythim']], player = $('.player'), volume = new Spring(.45, .55, 170), volPath = $('.vol .now'); let track = 0, nodded = false, phase = 0;
  const DO = {
    nod: () => player.classList.toggle('paused'), tilt: () => volume.to(volume.t > .9 ? .3 : volume.t + .16),
    shake: () => { track = (track + 1) % 3; swapText($('#track'), TRACKS[track][0]); swapText($('#artist'), TRACKS[track][1]); player.classList.remove('paused'); },
  };
  const move = name => { nodded = true; Stage.gesture(name); const b = $(`[data-gesture=${name}]`); b.classList.add('hit'); setTimeout(() => b.classList.remove('hit'), 900); setTimeout(DO[name], still.matches ? 0 : 620); };
  $$('[data-gesture]').forEach(b => b.addEventListener('click', () => move(b.dataset.gesture)));
  arrive.gestures = () => { if (!nodded) setTimeout(() => { if (current === 'gestures' && !nodded) move('nod'); }, 1300); };

  /* ---------- earbuds ---------- */
  const MODELS_ = [['buds_on', 'Buds On', -1], ['buds_4_pro', 'Buds4 Pro', 2], ['buds_4', 'Buds4', 2], ['buds_3_pro', 'Buds3 Pro', 1], ['buds_3', 'Buds3', 1], ['buds_3_fe', 'Buds3 FE', 0], ['buds_core', 'Buds Core', -1], ['buds_2_pro', 'Buds2 Pro', 3], ['buds_2', 'Buds2', 1], ['buds_fe', 'Buds FE', 0], ['buds_pro', 'Buds Pro', -1], ['buds_live', 'Buds Live', -1], ['buds_plus', 'Buds+', -1], ['buds', 'Buds', -1],
    ['soundcore_liberty_5', 'Liberty 5', -4], ['soundcore_liberty_4_nc', 'Liberty 4 NC', -2], ['soundcore_p30i', 'P30i', -2], ['soundcore_p20i', 'P20i', -3]];
  const SUPPORT = { 3: 'Tested on a real pair. Head gestures are experimental.', 2: 'Supported by BudBuddy, not yet confirmed with Budzy.', 1: 'Supported by BudBuddy, not yet confirmed with Budzy.', 0: 'Supported by BudBuddy, not yet confirmed with Budzy.', [-1]: 'Built, but not confirmed on a real pair yet.', [-2]: 'Noise modes and 22 sound presets. Not tried on a real pair yet.', [-4]: 'Connection and noise modes tested on a real pair. LDAC and 22 sound presets.', [-3]: '22 sound presets. Not tried on a real pair yet.' };
  const COLORS = { graphite: '#3d3f45', white: '#eceef0', violet: '#b3a1cf', black: '#24262a', silver: '#c1c4ca', yellow: '#f4e04c', light_blue: '#b0cde6', pink: '#f29fb4', red: '#c0182a', deep_blue: '#2428a0', bts: '#5a249e', thom_browne: '#85878a', bronze: '#cf7f5e', onyx: '#17181a', blue: '#1b2590', olive: '#c3c49c', lavender: '#cbbcdc', maison_kitsune: '#ecebd6', gray: '#d2d3d2', pink_gold: '#f3ddd6', apricot: '#efc6b2', soundcore_liberty_5_blue: '#1b3f7d' };
  const FIRST = { buds_on: 'black', buds_4_pro: 'pink_gold', buds_4: 'black', buds_3_pro: 'silver', buds_3: 'white', buds_3_fe: 'gray', buds_2_pro: 'violet', buds_2: 'olive', buds_fe: 'graphite', buds_core: 'black', buds_pro: 'violet', buds_live: 'bronze', buds_plus: 'light_blue', buds: 'yellow', soundcore_liberty_5: 'white', soundcore_liberty_4_nc: 'white', soundcore_p30i: 'white', soundcore_p20i: 'white' };
  const ORDER = { buds_on: 'black', buds: 'white black silver yellow', buds_plus: 'black white light_blue pink red deep_blue bts thom_browne', buds_live: 'bronze black white onyx red blue thom_browne', buds_pro: 'black silver violet white', buds_2: 'white graphite onyx olive lavender thom_browne maison_kitsune', buds_2_pro: 'graphite white violet', buds_fe: 'white graphite', buds_core: 'black white', buds_3: 'silver white', buds_3_pro: 'silver white', buds_3_fe: 'black gray', buds_4: 'white black', buds_4_pro: 'black white pink_gold', soundcore_liberty_5: 'black white blue apricot', soundcore_liberty_4_nc: 'black white', soundcore_p30i: 'black white', soundcore_p20i: 'black white' };
  const NAMES = { bts: 'BTS', thom_browne: 'Thom Browne', maison_kitsune: 'Maison Kitsuné' }, nice = f => NAMES[f] || (f[0].toUpperCase() + f.slice(1)).replace('_', ' ');
  const models = $('.models'), swatches = $('.colors'), support = $('#support'), worn = { ...FIRST }, brandOf = id => id.startsWith('soundcore') ? 'soundcore' : 'galaxy', lastOf = { galaxy: 'buds_2_pro', soundcore: 'soundcore_liberty_5' }; let model = 'buds_2_pro';
  const list = () => { models.innerHTML = MODELS_.filter(([id]) => brandOf(id) === brandOf(model)).map(([id, name], i) => `<button role="radio" aria-checked="${id === model}" tabindex="${id === model ? 0 : -1}" data-model="${id}" style="--i:${i}">${name}</button>`).join(''); }; list();
  const tell = () => { const m = MODELS_.find(x => x[0] === model); swapText(support, `${m[1]} in ${nice(worn[model])}. ${SUPPORT[m[2]]}`); };
  const paint = () => { swatches.innerHTML = ORDER[model].split(' ').map((f, i) => `<button role="radio" aria-checked="${f === worn[model]}" tabindex="${f === worn[model] ? 0 : -1}" data-finish="${f}" aria-label="${nice(f)}" style="--c:${COLORS[`${model}_${f}`] || COLORS[f]};--i:${i}"></button>`).join(''); tell(); };
  paint(); Stage.wear(`${model}_${worn[model]}`);
  choose(swatches, b => { worn[model] = b.dataset.finish; tell(); Stage.wear(`${model}_${worn[model]}`); });
  choose(models, b => { model = lastOf[brandOf(b.dataset.model)] = b.dataset.model; paint(); Stage.wear(`${model}_${worn[model]}`); models.scrollTo({ left: b.offsetLeft - (models.clientWidth - b.offsetWidth) / 2, behavior: still.matches ? 'auto' : 'smooth' }); });
  const centre = () => { const b = $('[aria-checked=true]', models); models.scrollLeft = b.offsetLeft - (models.clientWidth - b.offsetWidth) / 2; };
  choose($('.brands'), b => { model = lastOf[b.dataset.brand]; list(); paint(); centre(); Stage.wear(`${model}_${worn[model]}`); });
  arrive.pairs = () => { centre(); // build the other pairs while nothing else is going on, so a tap answers at once
    const queue = MODELS_.map(m => `${m[0]}_${worn[m[0]]}`), next = idle => { while (queue.length && idle.timeRemaining() > 12) Stage.make(queue.shift()); if (queue.length && current === 'pairs') requestIdleCallback(next); };
    if (window.requestIdleCallback && !arrive.done) { arrive.done = true; requestIdleCallback(next); } };

  /* ---------- the film: a silent loop until you ask for the real one ---------- */
  const film = $('.film .screen'), movie = $('.movie'), preview = $('.preview'), roll = $('.roll'), word = $('.word', roll), upright = matchMedia('(max-width:640px) and (orientation:portrait)'); let inView = false, started = false;
  const calm = () => still.matches || navigator.connection?.saveData, idle = () => { if (inView && !started && !calm() && !document.hidden) preview.play().catch(() => {}); else preview.pause(); };
  const cutFilm = () => { if (started) return; const cut = upright.matches ? 'tall' : 'wide'; movie.poster = `assets/film/poster-${cut}.webp`; movie.src = `assets/film/film-${cut}.mp4`; preview.src = `assets/film/loop-${cut}.mp4`; film.classList.remove('rolling'); idle(); };
  const rest = text => { started = false; movie.controls = false; film.classList.remove('playing'); swapText(word, text); cutFilm(); };
  const playFilm = () => { if (started) return; started = true; swapText(word, 'Loading'); movie.play().catch(() => { if (started) rest('Try again'); }); };
  movie.controls = false; cutFilm(); upright.addEventListener('change', cutFilm); still.addEventListener('change', idle); document.addEventListener('visibilitychange', idle);
  preview.addEventListener('playing', () => film.classList.add('rolling'));
  roll.addEventListener('click', playFilm); preview.addEventListener('click', playFilm);
  movie.addEventListener('playing', () => { if (!started || film.classList.contains('playing')) return; preview.pause(); movie.controls = true; if (document.activeElement === roll) movie.focus({ preventScroll: true }); film.classList.add('playing'); });
  movie.addEventListener('ended', () => { if (document.fullscreenElement) document.exitFullscreen(); rest('Play again'); });
  new IntersectionObserver(([e]) => { inView = e.isIntersecting; idle(); if (!inView && !document.fullscreenElement) movie.pause(); }, { threshold: .15 }).observe(film);

  /* ---------- screenshots ---------- */
  const reel = $('.reel'), reelNow = $('.reel-bar .now'), reelAt = new Spring(.08, .7, 160);
  const shots = new IntersectionObserver(list => { for (const e of list) e.target.classList.toggle('near', e.intersectionRatio > .6); const l = $$('figure', reel), last = l.map(x => x.classList.contains('near')).lastIndexOf(true); if (last >= 0) reelAt.to(Math.max(.08, (last + 1) / l.length)); }, { root: reel, threshold: [0, .6, 1] });
  $$('figure', reel).forEach(f => shots.observe(f));
  const step = d => reel.scrollBy({ left: d * ($('figure', reel).offsetWidth + 20) * Math.max(1, Math.floor(reel.clientWidth / 420)), behavior: still.matches ? 'auto' : 'smooth' });
  $$('[data-step]').forEach(b => b.addEventListener('click', () => step(+b.dataset.step)));
  reel.addEventListener('keydown', e => { if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') { e.preventDefault(); step(e.key === 'ArrowRight' ? 1 : -1); } });

  /* ---------- around the phone ---------- */
  choose($('.pick'), b => root.classList.toggle('flat-icon', b.dataset.icon === 'flat'));
  // The notification opens by itself the first time it is seen, then it is yours to tap.
  const note = $('.note'), openNote = on => note.setAttribute('aria-expanded', on); let tapped = false;
  note.addEventListener('click', () => { tapped = true; openNote(note.getAttribute('aria-expanded') !== 'true'); });
  const peek = new IntersectionObserver(([e]) => { if (e.isIntersecting) { peek.disconnect(); setTimeout(() => { if (!tapped) openNote(true); }, still.matches ? 0 : 900); } }, { threshold: .8 }); peek.observe(note);
  const words = $$('.say span'); let spoken = 0; $('.say').addEventListener('click', () => { words[spoken].classList.remove('on'); spoken = (spoken + 1) % words.length; words[spoken].classList.add('on'); });
  const ping = $('.ping'), [ringA, ringB, core] = $$('path', ping), beat = new Spring(0, .7, 120); let ringing = false, ringT = 0;
  const drawPing = () => { const b = beat.v; core.setAttribute('d', Stage.pathOf(ringing ? 'burst' : 'cookie9', 34 + b * 3, ringT * .5)); [ringA, ringB].forEach((p, i) => { const f = (ringT * .55 + i * .5) % 1; p.setAttribute('d', Stage.pathOf('cookie9', 32 + f * 26, -ringT * .3)); p.style.opacity = b * (1 - f) * .7; }); };
  ping.addEventListener('click', () => { ringing = !ringing; ping.setAttribute('aria-pressed', ringing); swapText($('span', ping), ringing ? 'Stop' : 'Start'); beat.to(ringing ? 1 : 0, ringing ? 9 : 0); if (still.matches) drawPing(); });
  new IntersectionObserver(([e]) => { if (!e.isIntersecting && ringing) ping.click(); }).observe(ping); drawPing();

  /* ---------- the maker: says hi, and the earbuds in the menu turn to look ---------- */
  const badge = $('.badge'), faces = $$('path', badge), hello = $('span', badge); let hiT = 0;
  badge.addEventListener('click', () => { clearTimeout(hiT); badge.classList.add('hi'); faces.forEach(p => p.setAttribute('d', Stage.pathOf('burst', 46))); swapText(hello, 'Hi!'); Stage.twirl(); hiT = setTimeout(() => { badge.classList.remove('hi'); faces.forEach(p => p.setAttribute('d', Stage.pathOf('cookie9', 46))); swapText(hello, ''); }, 1700); });
  console.log('%cBudzy', 'font:700 20px system-ui;color:#006972', '\nCurious how it works? It is all here: https://github.com/Khaledbahaaeldin/Budzy');

  /* ---------- the changelog's line ---------- */
  const spine = $('.spine'), svg = $('svg', spine), paths = $$('path', svg);
  const drawSpine = () => { const tall = spine.offsetHeight; svg.setAttribute('viewBox', `0 0 24 ${tall}`); svg.style.height = tall + 'px'; let d = 'M12 0'; for (let y = 2; y <= tall; y += 3) d += `L${(12 + Math.sin(y * .075) * 5).toFixed(2)} ${y}`; paths.forEach(p => p.setAttribute('d', d)); paths[1].setAttribute('pathLength', 1); };
  new ResizeObserver(drawSpine).observe($('ol', spine)); drawSpine();
  $$('.spine svg.knot path').forEach(p => p.setAttribute('d', Stage.pathOf('cookie9', 46)));

  /* ---------- anything small that has to be redrawn while its spring moves ---------- */
  let wasVol = -1, wasReel = -1;
  everyFrame.add(dt => {
    if (current === 'gestures' && !player.classList.contains('paused')) phase += dt * 3;
    if (volume.v !== wasVol || current === 'gestures') { wasVol = volume.v; volPath.setAttribute('d', wavyLine(4, 4 + 192 * Math.min(1, volume.v), player.classList.contains('paused') ? 0 : 3.4, phase)); }
    if (reelAt.v !== wasReel) { wasReel = reelAt.v; reelNow.setAttribute('d', wavyLine(4, 4 + 392 * Math.min(1, reelAt.v), 3.4)); }
    if (ringing || beat.v) { ringT += dt; drawPing(); if (ringing) Stage.drift(1); }
  });
  Stage.drift(20);

  // The 3D parts wait until the page itself is up.
  addEventListener('load', () => setTimeout(() => (window.requestIdleCallback || (f => f()))(() => Stage.start(), { timeout: 600 }), 60));
}
