// Polished card faces for the TV home. Visual only: returns the inside of a .slot, same size as before.
(function () {
  const lum = (hex) => {
    const m = /^#?([0-9a-f]{6})$/i.exec(hex || ''); if (!m) return 1;
    const n = parseInt(m[1], 16), c = [n >> 16, (n >> 8) & 255, n & 255].map((v) => { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); });
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
  };

  // Fine "security print" lines, like the pattern on a real card. One static SVG per card.
  function guilloche(color, op, cx, cy) {
    let d = '';
    for (let r = 0; r < 16; r++) {
      const R = 120 + r * 34;
      for (let t = 0; t <= 360; t += 4) {
        const a = (t * Math.PI) / 180, w = R + Math.sin(a * 9 + r * 0.55) * (10 + r * 0.6);
        d += (t ? 'L' : 'M') + (cx + Math.cos(a) * w * 1.25).toFixed(1) + ' ' + (cy + Math.sin(a) * w * 0.78).toFixed(1);
      }
      d += 'Z';
    }
    return `<svg width="880" height="495" viewBox="0 0 880 495" aria-hidden="true"><path d="${d}" fill="none" stroke="${color}" stroke-opacity="${op}" stroke-width="1"/></svg>`;
  }
  const dots = (color, op) => {
    let c = '';
    for (let y = 0; y < 6; y++) for (let x = 0; x < 9; x++) c += `<circle cx="${x * 22}" cy="${y * 22}" r="3.2"/>`;
    return `<svg width="200" height="120" style="right:54px;bottom:150px" fill="${color}" fill-opacity="${op}" aria-hidden="true">${c}</svg>`;
  };
  const big = (k, fill, size, x, y, rot, op) =>
    `<div style="position:absolute;left:${x}px;top:${y}px;transform:rotate(${rot}deg);opacity:${op}">${window.SERVICE_MARK(k, fill, size)}</div>`;

  // Per-service artwork: an oversized brand mark bleeding off the edge, a colored glow, a few extras.
  const ART = {
    netflix: (s) => `<div style="position:absolute;inset:0;background:radial-gradient(60% 80% at 92% 100%,rgba(229,9,20,.45),transparent 70%)"></div>`
      + big('netflix', '#E50914', 560, 540, -40, 0, .24)
      + `<div style="position:absolute;inset:0;background:repeating-linear-gradient(90deg,transparent 0 46px,rgba(229,9,20,.06) 46px 48px)"></div>`,
    youtube: () => `<div style="position:absolute;inset:0;background:radial-gradient(55% 75% at 100% 100%,rgba(255,0,51,.10),transparent 70%)"></div>`
      + big('youtube', '#FF0033', 640, 470, 10, -10, .07) + dots('#FF0033', .16),
    prime: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 80% at 100% 0%,rgba(26,152,255,.35),transparent 70%)"></div>`
      + `<svg width="880" height="495" aria-hidden="true"><path d="M330 330 Q620 470 900 300" fill="none" stroke="#1A98FF" stroke-width="34" stroke-linecap="round" opacity=".55"/><path d="M820 250 l60 40 -70 18" fill="none" stroke="#1A98FF" stroke-width="30" stroke-linecap="round" stroke-linejoin="round" opacity=".55"/></svg>`,
    disney: () => `<svg width="880" height="495" aria-hidden="true"><defs><linearGradient id="dg" x1="0" x2="1"><stop offset="0" stop-color="#7FD6F5" stop-opacity="0"/><stop offset=".55" stop-color="#BDEBFF"/><stop offset="1" stop-color="#fff"/></linearGradient></defs>
        <path d="M120 470 C260 120 700 60 900 190" fill="none" stroke="url(#dg)" stroke-width="7" stroke-linecap="round" opacity=".9"/>
        <path d="M120 470 C260 120 700 60 900 190" fill="none" stroke="#7FD6F5" stroke-width="40" stroke-linecap="round" opacity=".12"/>
        ${[[700, 120, 3], [770, 92, 2], [610, 160, 2.4], [820, 150, 1.8], [540, 70, 1.6], [740, 210, 1.4]].map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="#fff"/>`).join('')}</svg>`,
    max: () => `<svg width="880" height="495" aria-hidden="true">${[0, 1, 2, 3, 4, 5].map((i) => `<circle cx="760" cy="420" r="${120 + i * 70}" fill="none" stroke="#fff" stroke-opacity="${0.16 - i * 0.02}" stroke-width="18"/>`).join('')}</svg>`,
    applemusic: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 90% at 100% 100%,rgba(255,255,255,.22),transparent 70%)"></div>` + big('applemusic', '#fff', 640, 480, -60, 10, .16),
    spotify: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 90% at 100% 100%,rgba(30,215,96,.30),transparent 70%)"></div>` + big('spotify', '#1ED760', 700, 440, -40, -12, .20),
    chrome: () => big('chrome', '', 640, 470, -80, 0, .10) + dots('#4285F4', .18),
    claude: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 90% at 100% 0%,rgba(255,236,220,.35),transparent 70%)"></div>` + big('claude', '#FAF9F5', 700, 440, -110, 14, .20),
    claudecode: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 90% at 100% 100%,rgba(217,119,87,.30),transparent 70%)"></div>`
      + big('claudecode', '#D97757', 620, 420, -40, 0, .22) + dots('#D97757', .22),
    gdocs: () => big('googledocs', '#4285F4', 600, 520, -40, -10, .10),
    gsheets: () => big('googlesheets', '#34A853', 600, 520, -40, -10, .10),
    learningsuite: () => `<div style="position:absolute;inset:0;background:radial-gradient(60% 90% at 100% 0%,rgba(120,180,255,.35),transparent 70%)"></div>` + big('learningsuite', '#fff', 600, 470, -40, -8, .14),
  };

  // Cards that are just Jared's picture: nothing else on them.
  const PIC = { netflix: 1, youtube: 1, prime: 1, disney: 1, applemusic: 1, spotify: 1 };
  const LIGHT = '<div class="pc-shine"></div>';
  window.TVCard = function (s) {
    if (PIC[s.k]) return `<div class="pc-shadow"></div><div class="card pc pc-pic" style="background:#111 url(${window.TV_ART || "art/"}${s.k}.webp) center/cover no-repeat">${LIGHT}<div class="shade"></div></div>`;
    const dark = lum((s.fg || '').slice(0, 7)) < 0.5 ? false : true;          // light text = dark card
    const l = s.line || {};
    const sub = [l.kind, l.left].filter(Boolean).join(' · ');
    const label = l.title ? (sub || 'Continue') : (s.label || (s.placeholder ? 'Empty space' : 'Ready'));
    const prog = l.progress != null
      ? `<div class="prog" style="background:${dark ? 'rgba(255,255,255,.22)' : '#E4E0D8'}"><i style="width:${l.progress * 100}%;background:${s.k === 'netflix' ? s.accent : s.fg}"></i></div>`
      : '';
    const art = s.art ? '' : (ART[s.k] || (() => ''))(s);
    const pat = s.art ? '' : guilloche(dark ? '#fff' : '#000', dark ? 0.07 : 0.05, 640, 250);
    return `<div class="pc-shadow"></div><div class="card pc${dark ? '' : ' lite'}" style="background:${s.bg};color:${s.fg}">
      <div class="pc-art">${art}</div><div class="pc-pat">${pat}</div><div class="pc-glow"></div>
      <div class="pc-top"><div class="pc-mark" style="zoom:${s.k === 'prime' ? 1.6 : .8}">${s.mark()}</div></div>
      <div class="pc-row">
        <div class="pc-f"><span class="pc-l">${label}</span><span class="pc-v">${l.title || s.tag || ''}</span>${prog}</div>
      </div>
      ${LIGHT}<div class="shade"></div></div>`;
  };
})();
