/* ==========================================================================
   YourHMusician · Quiet Studio — prototype behaviour
   Pure browser JavaScript, no dependencies. Handles:
   - portrait/landscape detection (+ ?orientation=landscape preview override);
   - hash navigation between screens and tabbar state;
   - training demo, song demo, simulated tuner;
   - settings sheet/drawer, switches and focus handling.
   No microphone or audio APIs are used; all feedback/readings are simulated.
   ========================================================================== */
(() => {
  const $ = (s, r=document) => r.querySelector(s);
  const $$ = (s, r=document) => [...r.querySelectorAll(s)];
  const phone = $('#phone');
  const params = new URLSearchParams(location.search);
  const STILL = params.has('still');
  const FORCE_LANDSCAPE = params.get('orientation') === 'landscape';
  const TABS = ['home','lessons','songs','lesson','song','result','progress','tuner'];
  let current = 'home', autoRotate = true;

  /* ---------- orientation: real rotation + preview query for desktop ---------- */
  function syncOrientation(){
    const auto = window.innerWidth > window.innerHeight && window.innerHeight <= 520 && window.innerWidth >= 600;
    phone.classList.toggle('landscape', FORCE_LANDSCAPE || (auto && autoRotate));
  }
  syncOrientation();
  window.addEventListener('resize', syncOrientation);
  window.addEventListener('orientationchange', () => setTimeout(syncOrientation, 80));

  /* ---------- chord definitions & diagram renderer ---------- */
  const CHORDS = {
    Am: {ru:'ля минор', frets:[-1,0,2,2,1,0], fingers:[0,0,2,3,1,0], open:[1,4], mute:[0]},
    C:  {ru:'до мажор', frets:[-1,3,2,0,1,0], fingers:[0,3,2,0,1,0], open:[3,5], mute:[0]},
    G:  {ru:'соль мажор', frets:[3,2,0,0,0,3], fingers:[2,1,0,0,0,3], open:[2,3,4], mute:[]}
  };
  function diagram(name){
    const ch = CHORDS[name], xs = [17,33,49,65,81,97], nutY = 25, gap = 19;
    const dotColor = '#B06C50', markColor = '#827266';
    let s = `<svg viewBox="0 0 118 118" role="img" aria-label="Аппликатура ${name}">`;
    s += `<g stroke="#D8CBBE" stroke-width="1">`;
    for (let i=1;i<=4;i++) s += `<path d="M${xs[0]} ${nutY+i*gap}H${xs[5]}"/>`;
    for (const x of xs) s += `<path d="M${x} ${nutY}V${nutY+4*gap}"/>`;
    s += `</g><path d="M${xs[0]} ${nutY}H${xs[5]}" stroke="#46382F" stroke-width="3" stroke-linecap="round"/>`;
    xs.forEach((x,i) => {
      const f = ch.frets[i];
      if (ch.open.includes(i)) s += `<circle cx="${x}" cy="11" r="4" fill="none" stroke="${markColor}" stroke-width="1.3"/>`;
      if (ch.mute.includes(i)) s += `<g stroke="${markColor}" stroke-width="1.3" stroke-linecap="round"><path d="m${x-3.2} 7.8 6.4 6.4m0-6.4-6.4 6.4"/></g>`;
      if (f > 0) { const y = nutY + (f - .5)*gap; s += `<circle cx="${x}" cy="${y}" r="7" fill="${dotColor}"/><text x="${x}" y="${y+3.05}" text-anchor="middle" font-family="Manrope,Arial,sans-serif" font-size="9" font-weight="800" fill="#FFF8ED">${ch.fingers[i]}</text>`; }
    });
    return s + `</svg>`;
  }
  const LANES = ['e','B','G','D','A','E'];
  function laneMarkup(){ return LANES.map(l => `<div class="pick-lane"><span class="lane-label">${l}</span></div>`).join(''); }

  /* ============================================================
     TRAINING — only the exercise: chord, fingering, pattern, transport
     ============================================================ */
  const SEQ = [
    {ch:'Am', finger:'p', lane:4}, {ch:'Am', finger:'i', lane:2}, {ch:'Am', finger:'m', lane:1}, {ch:'Am', finger:'a', lane:0},
    {ch:'C',  finger:'p', lane:4}, {ch:'C',  finger:'i', lane:2}, {ch:'C',  finger:'m', lane:1}, {ch:'C',  finger:'a', lane:0}
  ];
  const picking = $('#picking'), track = $('.pick-track', picking), LANE_H = 166/6;
  const lanesEl = document.createElement('div'); lanesEl.className = 'pick-lanes'; lanesEl.innerHTML = laneMarkup(); track.appendChild(lanesEl);
  const tokens = SEQ.map((n,i) => {
    const t = document.createElement('span'); t.className = 'token' + (n.ch === 'C' ? ' c-token' : '');
    t.textContent = n.finger; t.style.left = ((i + .5) / SEQ.length * 100) + '%'; t.style.top = ((n.lane + .5) * LANE_H) + 'px'; t.dataset.index = i;
    lanesEl.appendChild(t); return t;
  });
  const state = {step:2, playing:false, bpm:70, timer:null, metro:true};
  function paintChord(name, animate=true){
    const chordEl = $('#lessonChord'), ruEl = $('#lessonChordRu'), diag = $('#lessonDiagram');
    if (chordEl.textContent === name){ diag.innerHTML = diagram(name); return; }
    if (!animate){ chordEl.textContent = name; ruEl.textContent = CHORDS[name].ru; diag.innerHTML = diagram(name); diag.setAttribute('aria-label','Аппликатура '+name); return; }
    chordEl.classList.add('switch');
    setTimeout(() => { chordEl.textContent = name; ruEl.textContent = CHORDS[name].ru; diag.innerHTML = diagram(name); diag.setAttribute('aria-label','Аппликатура '+name); chordEl.classList.remove('switch'); }, 110);
  }
  function paintStep(step){
    state.step = step;
    tokens.forEach((t,i) => { t.classList.toggle('done', i < step); t.classList.toggle('now', i === step); t.classList.toggle('next-up', i === step + 1); });
    const n = SEQ[step];
    paintChord(n.ch, !STILL);
    $('#playhead').style.left = ((n.ch === 'Am' ? 0 : 50) + ((step % 4 + .5) / 4 * 50)) + '%';
    const titles = {p:'Слышу бас', i:'Слышу чисто', m:'Слышу чисто', a:'Слышу чисто'};
    const texts = {Am:['Большой палец ведёт бас. Звук мягкий.','Указательный — по третьей струне.','Средний — по второй. Пусть звучит.','Безымянный — по первой. Ровно!'], C:['Бас на третьем ладу. Слышу тепло.','Указательный — по третьей. Хорошо.','Средний — по второй. Чисто!','Последняя нота. Держите ритм!']};
    $('#coachTitle').textContent = titles[n.finger]; $('#coachText').textContent = texts[n.ch][step % 4];
  }
  function iconFor(playing){
    const icon = $('#playIcon'), use = icon.querySelector('use');
    use.setAttribute('href', playing ? '#i-pause' : '#i-play'); icon.classList.toggle('pause-ico', playing);
    $('#playBtn').setAttribute('aria-label', playing ? 'Поставить демонстрацию на паузу' : 'Запустить демонстрацию');
  }
  function stopPlayback(reset=false){ state.playing = false; clearTimeout(state.timer); clearTimeout(state.autoTimer); iconFor(false); if (reset) paintStep(2); }
  function startPlayback(){
    if (STILL) return;
    state.playing = true; iconFor(true);
    const tick = () => {
      if (!state.playing) return;
      const next = state.step + 1;
      if (next >= SEQ.length){ stopPlayback(); state.autoTimer = setTimeout(() => { if (current === 'lesson') go('result'); }, 550); return; }
      paintStep(next); state.timer = setTimeout(tick, 60000 / state.bpm);
    };
    state.timer = setTimeout(tick, 60000 / state.bpm);
  }
  $('#playBtn').addEventListener('click', () => { if (current !== 'lesson') return; if (state.playing) stopPlayback(); else startPlayback(); });
  $('#tempoUp').addEventListener('click', () => { state.bpm = Math.min(100, state.bpm + 5); $('#tempoValue').textContent = state.bpm + ' BPM'; });
  $('#tempoDown').addEventListener('click', () => { state.bpm = Math.max(40, state.bpm - 5); $('#tempoValue').textContent = state.bpm + ' BPM'; });
  $('#metroBtn').addEventListener('click', () => { state.metro = !state.metro; $('#metroBtn').classList.toggle('on', state.metro); $('#metroBtn').setAttribute('aria-pressed', String(state.metro)); });

  /* ============================================================
     SONG — only the song: current chord, progression, pattern, transport
     ============================================================ */
  const SONG = [{ch:'Am'},{ch:'C'},{ch:'G'},{ch:'Am'}];
  const SONG_PATTERN = ['p','i','m','a','p','i','m','a'];
  const songPicking = $('#songPicking'), songTrack = $('.song-track', songPicking);
  const songGrid = $('.beat-grid', songTrack); songGrid.innerHTML = '<div class="beat-bar"></div>'.repeat(4);
  const songLanesEl = document.createElement('div'); songLanesEl.className = 'pick-lanes'; songLanesEl.innerHTML = laneMarkup(); songTrack.appendChild(songLanesEl);
  const songTokens = SONG_PATTERN.map((finger,i) => {
    const t = document.createElement('span'); t.className = 'token song-token'; t.textContent = finger;
    t.style.left = ((i + .5) / SONG_PATTERN.length * 100) + '%'; songLanesEl.appendChild(t); return t;
  });
  const songRoad = $$('#songRoad .song-chord');
  const songState = {chord:0, pick:2, playing:false, bpm:76, metro:true, timer:null};
  function bassLane(chord){ return chord === 'G' ? 5 : 4; }
  function fingerLane(finger, chord){ return finger === 'p' ? bassLane(chord) : finger === 'i' ? 2 : finger === 'm' ? 1 : 0; }
  function paintSongChord(name, animate=true){
    const el = $('#songChord'), ru = $('#songChordRu'), diag = $('#songDiagram');
    if (el.textContent === name){ diag.innerHTML = diagram(name); return; }
    if (!animate){ el.textContent = name; ru.textContent = CHORDS[name].ru; diag.innerHTML = diagram(name); diag.setAttribute('aria-label','Аппликатура '+name); return; }
    el.classList.add('switch');
    setTimeout(() => { el.textContent = name; ru.textContent = CHORDS[name].ru; diag.innerHTML = diagram(name); diag.setAttribute('aria-label','Аппликатура '+name); el.classList.remove('switch'); }, 110);
  }
  function renderSong(animateChord=false){
    const chord = SONG[songState.chord].ch;
    paintSongChord(chord, animateChord);
    songRoad.forEach((r,i) => { r.classList.toggle('current', i === songState.chord); r.classList.toggle('passed', i < songState.chord); });
    songTokens.forEach((t,i) => {
      const finger = SONG_PATTERN[i]; t.textContent = finger; t.style.top = ((fingerLane(finger, chord) + .5) * 26) + 'px';
      t.classList.toggle('done', i < songState.pick); t.classList.toggle('now', i === songState.pick); t.classList.toggle('next-up', i === songState.pick + 1);
    });
    $('#songPlayhead').style.left = ((songState.pick + .5) / SONG_PATTERN.length * 100) + '%';
  }
  function songIcon(playing){
    const icon = $('#songPlayIcon'), use = icon.querySelector('use');
    use.setAttribute('href', playing ? '#i-pause' : '#i-play'); icon.classList.toggle('pause-ico', playing);
    $('#songPlayBtn').setAttribute('aria-label', playing ? 'Поставить песню на паузу' : 'Запустить демонстрацию песни');
  }
  function resetSong(){
    songState.chord = 0; songState.pick = 2; songState.bpm = 76;
    $('#songTempo').textContent = '76 BPM'; songIcon(false); renderSong(false);
  }
  function stopSong(reset=false){ songState.playing = false; clearTimeout(songState.timer); songIcon(false); if (reset) resetSong(); }
  function startSong(){
    if (STILL) return;
    songState.playing = true; songIcon(true);
    const tick = () => {
      if (!songState.playing) return;
      let nextPick = songState.pick + 1, nextChord = songState.chord;
      if (nextPick >= SONG_PATTERN.length){ nextPick = 0; nextChord++; if (nextChord >= SONG.length) nextChord = 0; }
      const chordChanged = nextChord !== songState.chord;
      songState.pick = nextPick; songState.chord = nextChord; renderSong(chordChanged);
      songState.timer = setTimeout(tick, 60000 / songState.bpm);
    };
    songState.timer = setTimeout(tick, 60000 / songState.bpm);
  }
  $('#songPlayBtn').addEventListener('click', () => { if (current !== 'song') return; if (songState.playing) stopSong(); else startSong(); });
  $('#songTempoUp').addEventListener('click', () => { songState.bpm = Math.min(110, songState.bpm + 2); $('#songTempo').textContent = songState.bpm + ' BPM'; });
  $('#songTempoDown').addEventListener('click', () => { songState.bpm = Math.max(50, songState.bpm - 2); $('#songTempo').textContent = songState.bpm + ' BPM'; });
  $('#songMetroBtn').addEventListener('click', () => { songState.metro = !songState.metro; $('#songMetroBtn').classList.toggle('on', songState.metro); $('#songMetroBtn').setAttribute('aria-pressed', String(songState.metro)); });
  resetSong();

  /* ============================================================
     TUNER — interactive mock; readings are simulated
     ============================================================ */
  const TUNING = [
    {letter:'E', name:'ми · 6-я струна', oct:'E2', hz:'82,41', cents:-3},
    {letter:'A', name:'ля · 5-я струна', oct:'A2', hz:'110,00', cents:2},
    {letter:'D', name:'ре · 4-я струна', oct:'D3', hz:'146,83', cents:0},
    {letter:'G', name:'соль · 3-я струна', oct:'G3', hz:'196,00', cents:0},
    {letter:'B', name:'си · 2-я струна', oct:'B3', hz:'246,94', cents:-4},
    {letter:'E', name:'ми · 1-я струна', oct:'E4', hz:'329,63', cents:1}
  ];
  function drawTunerScale(){
    const ns = 'http://www.w3.org/2000/svg', svg = $('#tunerScale'), cx = 126, half = 108, base = 29;
    const mk = (tag, attrs, parent=svg) => { const el = document.createElementNS(ns, tag); for (const k in attrs) el.setAttribute(k, attrs[k]); parent.appendChild(el); return el; };
    mk('rect', {x: cx - half*9/50, y: 13, width: half*18/50, height: 20, rx: 6, fill: 'rgba(91,112,93,.15)'});
    mk('path', {d:`M${cx-8} 29h16`, stroke:'#5B705D', 'stroke-width':2, 'stroke-linecap':'round', opacity:'.82'});
    for (let c=-50; c<=50; c+=5){
      if (c === 0) continue;
      const x = cx + c/50*half, major = c % 25 === 0, mid = c % 10 === 0, h = major ? 11.5 : mid ? 8.5 : 5.5;
      mk('path', {d:`M${x} ${base}V${base-h}`, stroke: major ? 'rgba(42,36,32,.42)' : 'rgba(42,36,32,.2)', 'stroke-width': major ? 1.4 : 1.05, 'stroke-linecap':'round'});
    }
    [[-50,'−50'],[-25,'−25'],[0,'0'],[25,'+25'],[50,'+50']].forEach(([c,label]) => { const t = mk('text', {x: cx + c/50*half, y: 51, 'text-anchor':'middle', 'font-family':'Manrope,Arial,sans-serif', 'font-size':'8', 'font-weight':'750', fill: c===0 ? '#405644' : '#817569'}); t.textContent = label; });
    const g = mk('g', {id:'tunerNeedle', class:'tuner-needle'});
    mk('path', {d:'M0 12 5.1 3H-5.1L0 12Z', fill:'#97563C'}, g);
    mk('path', {d:'M0 12V37', stroke:'#97563C', 'stroke-width':'2', 'stroke-linecap':'round'}, g);
  }
  function paintTuner(i){
    const t = TUNING[i];
    $$('.tune-string').forEach((b,k) => { b.classList.toggle('active', k===i); b.setAttribute('aria-pressed', String(k===i)); });
    $('#tunerLetter').textContent = t.letter; $('#tunerName').textContent = t.name; $('#tunerFreq').textContent = t.oct + ' · ' + t.hz + ' Гц';
    const needle = $('#tunerNeedle'); if (needle) needle.setAttribute('transform', `translate(${(126 + t.cents/50*108).toFixed(2)} 0)`);
    const verdict = $('#tunerVerdict'), text = $('#tunerVerdictText'); verdict.classList.remove('low','high');
    if (Math.abs(t.cents) <= 2) text.textContent = 'Точно в ноте';
    else if (t.cents < 0){ text.textContent = 'Чуть ниже — подтяните колышек'; verdict.classList.add('low'); }
    else { text.textContent = 'Чуть выше — ослабьте колышек'; verdict.classList.add('high'); }
  }
  drawTunerScale(); paintTuner(3);

  /* ---------- navigation + settings menu ---------- */
  const tabbar = $('.tabbar');
  const settingsLayer = $('#settingsLayer');
  let settingsReturnFocus = null;
  function openSettings(){
    settingsReturnFocus = document.activeElement;
    settingsLayer.classList.add('open');
    settingsLayer.setAttribute('aria-hidden', 'false');
    $('.settings-close', settingsLayer).focus({preventScroll:true});
  }
  function closeSettings(restoreFocus=true){
    if (!settingsLayer.classList.contains('open')) return;
    settingsLayer.classList.remove('open');
    settingsLayer.setAttribute('aria-hidden', 'true');
    if (restoreFocus && settingsReturnFocus && document.contains(settingsReturnFocus)) settingsReturnFocus.focus({preventScroll:true});
  }
  function toggleSwitch(btn){
    const on = btn.getAttribute('aria-checked') !== 'true';
    btn.setAttribute('aria-checked', String(on));
    btn.classList.toggle('on', on);
    if (btn.dataset.toggle === 'rotate'){ autoRotate = on; syncOrientation(); }
  }
  function go(name, push=true){
    if (!TABS.includes(name)) name = 'home';
    if (current === 'lesson' && name !== 'lesson') stopPlayback(true);
    if (current === 'song' && name !== 'song') stopSong(false);
    current = name; phone.dataset.active = name;
    $$('.screen').forEach(s => s.classList.toggle('active', s.dataset.screen === name));
    closeSettings(false);
    tabbar.classList.toggle('hidden', !['home','lessons','songs','progress','tuner'].includes(name));
    $$('.tab').forEach(t => t.classList.toggle('active', t.dataset.go === name));
    if (name === 'lesson' && !STILL && !state.playing) paintStep(2);
    if (name === 'song' && !STILL && !songState.playing) resetSong();
    if (push){ try { history.replaceState(null,'','#'+name); } catch(e){ location.hash = name; } }
  }
  document.addEventListener('click', e => {
    const goEl = e.target.closest('[data-go]');
    if (goEl){ e.preventDefault(); go(goEl.dataset.go); return; }
    const avatar = e.target.closest('.avatar');
    if (avatar){ openSettings(); return; }
    const sw = e.target.closest('.switch');
    if (sw){ toggleSwitch(sw); return; }
    if (e.target.closest('[data-settings-close]')){ closeSettings(); return; }
    const chip = e.target.closest('.chip'); if (chip) $$('.chip', chip.parentElement).forEach(c => c.classList.toggle('active', c === chip));
    const tuneBtn = e.target.closest('.tune-string'); if (tuneBtn) paintTuner(Number(tuneBtn.dataset.index));
  });
  window.addEventListener('keydown', e => { if (e.key === 'Escape') closeSettings(); });
  window.addEventListener('hashchange', () => { const h = location.hash.slice(1); if (TABS.includes(h) && h !== current) go(h,false); });

  paintChord('Am', false); paintStep(2); resetSong();
  const startHash = location.hash.slice(1);
  if (TABS.includes(startHash)) go(startHash,false); else { current=''; go('home',false); }
})();
