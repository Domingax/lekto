const TWEAK_DEFAULTS = /*EDITMODE-BEGIN*/{
  "showNotes": true,
  "specimenWidth": 360,
  "showMastery": true
}/*EDITMODE-END*/;

const { useState, useEffect, useMemo } = React;

const SANS = 'system-ui, -apple-system, "Roboto", "Segoe UI", sans-serif';
const SERIF = '"Noto Serif", ui-serif, Georgia, "Times New Roman", serif';
const MONO = 'ui-monospace, SFMono-Regular, Menlo, Consolas, monospace';

/* ------------------------------------------------------------------ *
 * Palettes — docs/design.md §2: three papers, no accent colour.
 * ------------------------------------------------------------------ */
const PALETTES = {
  light: {
    name: 'Light',
    paper: '#FAF7F2',
    surface: '#F3EEE6',
    ink: '#1C1A17',
    muted: '#6B6357',
    line: '#D6CCBC',
    red: '#B3261E',
    l: ['#09347C', '#8A6D00', '#941818', '#006B3C'],
    wash: 'rgba(28,26,23,0.14)',
    press: 'rgba(28,26,23,0.08)',
    ring: 'rgba(28,26,23,0.34)',
    bezel: '#211D19',
    frameRing: 'rgba(28,26,23,0.16)',
    scrim: 'rgba(28,26,23,0.28)',
  },
  sepia: {
    name: 'Sepia',
    paper: '#F6ECD8',
    surface: '#EFE3C9',
    ink: '#3B2F1E',
    muted: '#6B5B41',
    line: '#D8C7A6',
    red: '#B3261E',
    l: ['#092D6B', '#826600', '#871616', '#006538'],
    wash: 'rgba(59,47,30,0.15)',
    press: 'rgba(59,47,30,0.09)',
    ring: 'rgba(59,47,30,0.34)',
    bezel: '#2E2517',
    frameRing: 'rgba(59,47,30,0.16)',
    scrim: 'rgba(46,37,23,0.3)',
  },
  dark: {
    name: 'Dark',
    paper: '#15130F',
    surface: '#1F1C17',
    ink: '#E8E2D8',
    muted: '#9A9083',
    line: '#3A342B',
    red: '#F2B8B5',
    l: ['#2B7FFF', '#E0AB00', '#FF6D60', '#73E19A'],
    wash: 'rgba(232,226,216,0.18)',
    press: 'rgba(232,226,216,0.10)',
    ring: 'rgba(232,226,216,0.4)',
    bezel: '#070605',
    frameRing: 'rgba(232,226,216,0.14)',
    scrim: 'rgba(0,0,0,0.5)',
  },
};

/* ------------------------------------------------------------------ *
 * Sample content — original prose, not a quotation.
 * ------------------------------------------------------------------ */
const BEFORE = [
  ['Le train du ', -1],
  ['matin', 1],
  [' ', -1],
];
const SELECTED = 'avait encore du retard';
const AFTER = [
  [', alors elle a lu un ', -1],
  ['chapitre', 3],
  [' ', -1],
  ['debout', 0],
  [' dans le ', -1],
  ['couloir', 0],
  [', le front contre la ', -1],
  ['vitre', 2],
  [' froide.', -1],
];
const PARA_2 = [
  ['Elle a refermé le livre quand le train est entré en gare, et le ', -1],
  ['quai', 2],
  [' était ', -1],
  ['noir de monde', 3],
  ['.', -1],
];
const CONTAINING = 'Le train du matin avait encore du retard, alors elle a lu un chapitre debout dans le couloir.';
const TRANSLATION =
  'The morning train was late again, so she read a chapter standing in the corridor.';
const WORDS = TRANSLATION.split(' ');
const PROVIDER_ANSWER = 'was late again';
const PROVIDER_WORDS = PROVIDER_ANSWER.split(' ');

/* ------------------------------------------------------------------ *
 * Icons — Lucide geometry, 24 grid, 2 stroke, round caps (design.md §1)
 * ------------------------------------------------------------------ */
const ICONS = {
  back: 'M19 12H5M12 19l-7-7 7-7',
  chevron: 'm9 18 6-6-6-6',
  close: 'M18 6 6 18M6 6l12 12',
  check: 'M20 6 9 17l-5-5',
  info: 'M12 16v-4M12 8h.01M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0',
  trash: 'M4 7h16M9 7V5h6v2M6 7l1 13h10l1-13',
};

function Icon({ name, size = 24 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      style={{ display: 'block', flex: 'none' }}
    >
      <path d={ICONS[name]} />
    </svg>
  );
}

/* ------------------------------------------------------------------ *
 * Stylesheet
 * ------------------------------------------------------------------ */
const CSS = `
.lk * { box-sizing: border-box; }
.lk {
  min-height: 100vh;
  background: var(--paper);
  color: var(--ink);
  font-family: ${SANS};
  -webkit-font-smoothing: antialiased;
}
.lk-serif { font-family: ${SERIF}; }
.lk-mono { font-family: ${MONO}; font-size: 11px; letter-spacing: .04em; }

.lk-btn { border: 0; background: transparent; font: inherit; color: inherit; cursor: pointer; padding: 0; text-align: left; }
.lk-btn:focus-visible { outline: 2px solid var(--ink); outline-offset: 3px; border-radius: 4px; }

/* ---------- sheet chrome ---------- */
.lk-wrap { max-width: 1360px; margin: 0 auto; padding: 0 48px 120px; }
.lk-top {
  position: sticky; top: 0; z-index: 40;
  display: flex; align-items: center; gap: 24px;
  padding: 14px 48px; background: color-mix(in srgb, var(--paper) 92%, transparent);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--line);
}
.lk-top-name { font-family: ${SERIF}; font-weight: 700; font-size: 15px; letter-spacing: -.01em; }
.lk-nav { display: flex; gap: 4px; flex-wrap: wrap; margin-left: auto; }
.lk-nav a {
  color: var(--muted); text-decoration: none; font-size: 12px; padding: 6px 9px; border-radius: 6px;
}
.lk-nav a:hover { color: var(--ink); background: var(--press); }
.lk-nav a:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
.lk-theme { display: flex; gap: 2px; border: 1px solid var(--line); border-radius: 8px; padding: 2px; }
.lk-theme button {
  border: 0; background: transparent; color: var(--muted); font: inherit; font-size: 11px;
  padding: 5px 9px; border-radius: 6px; cursor: pointer;
}
.lk-theme button[aria-pressed="true"] { background: var(--ink); color: var(--paper); }
.lk-theme button:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }

.lk-hero { padding: 72px 0 56px; border-bottom: 1px solid var(--line); }
.lk-eyebrow { font-family: ${MONO}; font-size: 11px; letter-spacing: .12em; text-transform: uppercase; color: var(--muted); }
.lk-h1 { font-family: ${SERIF}; font-weight: 700; font-size: 52px; line-height: 1.04; letter-spacing: -.02em; margin: 18px 0 0; max-width: 20ch; }
.lk-lede { font-size: 15px; line-height: 1.6; color: var(--muted); max-width: 62ch; margin: 20px 0 0; }
.lk-hero-meta { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 28px; }
.lk-fact {
  border: 1px solid var(--line); border-radius: 8px; padding: 7px 11px;
  font-family: ${MONO}; font-size: 11px; color: var(--muted);
}
.lk-fact b { color: var(--ink); font-weight: 600; }

.sec { padding: 64px 0 8px; border-bottom: 1px solid var(--line); scroll-margin-top: 84px; }
.sec-head { display: grid; grid-template-columns: 56px minmax(0, 1fr); gap: 0 20px; }
.sec-num { font-family: ${MONO}; font-size: 11px; letter-spacing: .1em; color: var(--muted); padding-top: 12px; }
.sec-title { font-family: ${SERIF}; font-weight: 700; font-size: 30px; line-height: 1.15; letter-spacing: -.015em; margin: 0; }
.sec-lede { font-size: 14px; line-height: 1.62; color: var(--muted); max-width: 74ch; margin: 10px 0 0; }
.sec-body { display: grid; grid-template-columns: minmax(0, 1fr) 296px; gap: 56px; padding: 40px 0 64px; align-items: start; }
.sec-body.is-wide { grid-template-columns: minmax(0, 1fr); }
.specs { display: flex; flex-wrap: wrap; gap: 44px 40px; align-items: flex-start; }
.specs.is-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 28px; }

.notes { display: flex; flex-direction: column; gap: 18px; border-left: 1px solid var(--line); padding-left: 24px; }
.note { display: grid; grid-template-columns: 22px minmax(0, 1fr); gap: 10px; }
.note-n { font-family: ${MONO}; font-size: 10px; color: var(--muted); padding-top: 3px; }
.note p { margin: 0; font-size: 12.5px; line-height: 1.6; color: var(--ink); }
.note p em { color: var(--muted); font-style: normal; }

.spec { display: flex; flex-direction: column; gap: 12px; }
.spec-cap { font-family: ${MONO}; font-size: 10.5px; letter-spacing: .05em; color: var(--muted); text-transform: uppercase; }
.spec-note { font-size: 12px; line-height: 1.55; color: var(--muted); max-width: 44ch; }

.statebar { display: flex; align-items: center; gap: 4px; flex-wrap: wrap; padding: 6px 8px; border: 1px solid var(--line); border-radius: 8px; background: var(--surface); }
.statebar-label { font-family: ${MONO}; font-size: 9.5px; letter-spacing: .1em; text-transform: uppercase; color: var(--muted); margin-right: 4px; }
.sb-chip {
  border: 1px solid transparent; background: transparent; color: var(--muted);
  font-family: ${MONO}; font-size: 10.5px; padding: 4px 8px; border-radius: 5px; cursor: pointer;
}
.sb-chip:hover { color: var(--ink); border-color: var(--line); }
.sb-chip[aria-pressed="true"] { background: var(--ink); color: var(--paper); }
.sb-chip:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }

/* ---------- phone frame ---------- */
.phone-fig { margin: 0; display: flex; flex-direction: column; gap: 14px; }
.phone {
  width: var(--phone-w); max-width: 100%; flex: none;
  padding: 9px; border-radius: 40px; background: var(--bezel);
  box-shadow: 0 0 0 1px var(--frame-ring), 0 26px 48px -24px rgba(0,0,0,.35);
}
.phone-screen {
  aspect-ratio: 1 / 2.02; height: auto;
  border-radius: 32px; overflow: hidden; background: var(--paper);
  display: flex; flex-direction: column;
}
.statusbar {
  height: 30px; flex: none; display: flex; align-items: center; justify-content: space-between;
  padding: 0 18px 0 20px; font-size: 11px; font-weight: 500; color: var(--ink); opacity: .78;
}
.sb-right { display: flex; align-items: center; gap: 5px; }
.sb-right svg { display: block; }
.phone-app { flex: 1; min-height: 0; position: relative; display: flex; flex-direction: column; }
.navbar { height: 22px; flex: none; display: flex; align-items: center; justify-content: center; }
.pill { width: 96px; height: 4px; border-radius: 2px; background: var(--ink); opacity: .3; }

/* ---------- app primitives ---------- */
.screen { flex: 1; min-height: 0; overflow-y: auto; overflow-x: hidden; display: flex; flex-direction: column; scrollbar-width: none; }
.screen::-webkit-scrollbar { display: none; }
.screen-head { display: flex; align-items: center; gap: 4px; padding: 8px 12px 8px 8px; }
.screen-title { font-family: ${SERIF}; font-weight: 700; font-size: 26px; letter-spacing: -.015em; margin: 0; line-height: 1.2; }
.icon-btn {
  width: 48px; height: 48px; display: grid; place-items: center;
  border: 0; background: transparent; color: var(--ink); cursor: pointer; border-radius: 24px;
}
.icon-btn:active { background: var(--press); }
.icon-btn:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
.screen-body { padding: 4px 20px 32px; display: flex; flex-direction: column; gap: 12px; }
.group-label {
  font-size: 11px; letter-spacing: .07em; text-transform: uppercase; color: var(--muted);
  margin: 16px 0 2px;
}
.rows { display: flex; flex-direction: column; }
.row {
  display: flex; align-items: center; gap: 12px; width: 100%;
  min-height: 56px; padding: 10px 0; border: 0; background: transparent;
  border-top: 1px solid var(--line); font: inherit; color: var(--ink); cursor: pointer; text-align: left;
}
.row:last-child { border-bottom: 1px solid var(--line); }
.row:active { background: var(--press); }
.row:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
.row-main { display: flex; flex-direction: column; gap: 2px; min-width: 0; flex: 1; }
.row-title { font-size: 15px; font-weight: 500; color: var(--ink); }
.row-sub { font-size: 12px; color: var(--muted); line-height: 1.4; }
.row-value { font-size: 12px; color: var(--muted); text-align: right; }
.row-chevron { color: var(--muted); opacity: .9; }
.row[aria-disabled="true"] { cursor: default; }
.row[aria-disabled="true"] .row-title { color: var(--muted); }

.text-action {
  border: 0; background: transparent; padding: 0; min-height: 48px; display: inline-flex; align-items: center;
  font: inherit; font-size: 14px; font-weight: 500; color: var(--ink); cursor: pointer; text-align: left;
}
.text-action[data-tone="red"] { color: var(--red); }
.text-action[data-tone="muted"] { color: var(--muted); }
.text-action[disabled], .text-action[aria-disabled="true"] { color: var(--muted); opacity: .5; cursor: default; }
.text-action:focus-visible { outline: 2px solid var(--ink); outline-offset: 3px; border-radius: 3px; }

.hint { font-size: 12px; line-height: 1.55; color: var(--muted); margin: 2px 0 0; }
.hint-red { font-size: 12px; line-height: 1.55; color: var(--red); margin: 2px 0 0; }
.answer-label {
  font-size: 11px; letter-spacing: .06em; text-transform: uppercase; color: var(--muted);
}
.sr-only {
  position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden;
  clip: rect(0 0 0 0); white-space: nowrap; border: 0;
}

.model-card {
  border: 1px solid var(--line); border-radius: 12px; background: var(--surface);
  padding: 16px; display: flex; flex-direction: column; gap: 6px;
}
.mc-title { font-family: ${SERIF}; font-weight: 700; font-size: 18px; letter-spacing: -.01em; }
.mc-meta { font-size: 12px; color: var(--muted); line-height: 1.45; }
.mc-state { font-size: 13px; font-weight: 500; margin-top: 6px; }
.mc-state[data-tone="red"] { color: var(--red); }
.mc-state[data-tone="muted"] { color: var(--muted); }
.mc-detail { font-size: 12px; color: var(--muted); line-height: 1.5; }
.mc-actions { display: flex; align-items: center; gap: 18px; margin-top: 2px; flex-wrap: wrap; }

.rule-track { height: 3px; border-radius: 2px; background: var(--line); overflow: hidden; margin: 12px 0 8px; }
.rule-fill { height: 100%; background: var(--ink); border-radius: 2px; transition: width .2s linear; }
.rule-fill.is-indet { width: 34%; animation: lk-indet 1.4s ease-in-out infinite; }
@keyframes lk-indet { 0% { transform: translateX(-100%); } 100% { transform: translateX(320%); } }

/* ---------- reader ---------- */
.reader { flex: 1; min-height: 0; display: flex; flex-direction: column; position: relative; }
.reader-top { display: flex; align-items: center; gap: 8px; padding: 4px 12px 0 8px; }
.reader-meta { margin-left: auto; font-size: 11px; color: var(--muted); font-family: ${MONO}; }
.reader-page { padding: 12px 24px 40px; }
.reader-chapter { font-family: ${MONO}; font-size: 10px; letter-spacing: .12em; text-transform: uppercase; color: var(--muted); margin-bottom: 14px; }
.reader-text { font-family: ${SERIF}; font-size: 17px; line-height: 1.72; color: var(--ink); margin: 0 0 16px; }
.reader-text .lvl { text-decoration-line: underline; text-decoration-thickness: 2px; text-underline-offset: 3px; }
.sel {
  background: var(--wash); box-shadow: 0 0 0 2px var(--ring); border-radius: 3px;
  padding: 0 2px; -webkit-box-decoration-break: clone; box-decoration-break: clone;
}

/* ---------- lookup sheet ---------- */
.scrim { position: absolute; inset: 0; background: var(--scrim); }
.sheet {
  position: absolute; left: 0; right: 0; bottom: 0; background: var(--surface);
  border-top: 1px solid var(--line); border-radius: 16px 16px 0 0;
  max-height: 66%; display: flex; flex-direction: column;
  box-shadow: 0 -18px 40px -28px rgba(0,0,0,.5);
}
.sheet-grab { align-self: center; width: 32px; height: 4px; border-radius: 2px; background: var(--muted); opacity: .4; margin: 8px 0 2px; }
.sheet-head { display: flex; align-items: flex-start; gap: 8px; padding: 4px 8px 6px 20px; }
.sheet-phrase { font-family: ${SERIF}; font-weight: 700; font-size: 19px; line-height: 1.3; letter-spacing: -.01em; margin: 6px 0 0; flex: 1; }
.sheet-body { padding: 4px 20px 16px; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; scrollbar-width: none; }
.sheet-body::-webkit-scrollbar { display: none; }
.answer { font-size: 15px; line-height: 1.55; margin: 2px 0 0; }
.answer.is-serif { font-family: ${SERIF}; font-size: 16px; }
.caret { display: inline-block; width: 2px; height: 15px; background: var(--ink); vertical-align: -2px; animation: lk-blink 1s steps(1) infinite; }
@keyframes lk-blink { 50% { opacity: 0; } }
.engine-line { display: flex; align-items: center; gap: 6px; font-size: 11.5px; color: var(--muted); }
.engine-dot { width: 6px; height: 6px; border-radius: 3px; background: var(--ink); opacity: .45; }
.sent-block {
  background: var(--paper); border: 1px solid var(--line); border-radius: 8px;
  padding: 10px 12px; font-family: ${SERIF}; font-size: 13px; line-height: 1.5; color: var(--ink); margin-top: 2px;
}
.disc-label { font-size: 11px; letter-spacing: .06em; text-transform: uppercase; color: var(--muted); }

/* ---------- dialog ---------- */
.dialog-wrap { position: absolute; inset: 0; background: var(--scrim); display: grid; place-items: center; padding: 20px; }
.dialog { background: var(--surface); border: 1px solid var(--line); border-radius: 16px; padding: 20px; max-width: 300px; }
.dialog-title { font-family: ${SERIF}; font-weight: 700; font-size: 19px; line-height: 1.25; margin: 0 0 8px; letter-spacing: -.01em; }
.dialog-body { font-size: 13px; line-height: 1.55; color: var(--muted); margin: 0; }
.dialog-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; align-items: center; }
.btn-red {
  border: 0; background: var(--red); color: #FFF6F4; font: inherit; font-size: 13px; font-weight: 600;
  padding: 0 16px; min-height: 40px; border-radius: 8px; cursor: pointer;
}
.btn-red:focus-visible { outline: 2px solid var(--ink); outline-offset: 3px; }

/* ---------- inline panel specimen ---------- */
.sheet.is-inline {
  position: static; max-height: none; border: 1px solid var(--line);
  border-radius: 16px; box-shadow: none; width: 100%;
}
.sheet.is-inline .sheet-grab { display: none; }

/* ---------- tables, tokens, inventory ---------- */
.tbl { width: 100%; border-collapse: collapse; font-size: 13px; }
.tbl th {
  text-align: left; font-family: ${MONO}; font-size: 10px; letter-spacing: .08em;
  text-transform: uppercase; color: var(--muted); font-weight: 400;
  padding: 0 16px 9px 0; border-bottom: 1px solid var(--line);
}
.tbl td { padding: 12px 16px 12px 0; border-bottom: 1px solid var(--line); vertical-align: top; line-height: 1.55; color: var(--muted); }
.tbl td:first-child { color: var(--ink); font-weight: 500; width: 30%; }
.tbl code { font-family: ${MONO}; font-size: 11px; color: var(--ink); }

.swatches { display: grid; grid-template-columns: repeat(auto-fill, minmax(146px, 1fr)); gap: 14px; }
.swatch { border: 1px solid var(--line); border-radius: 8px; overflow: hidden; background: var(--paper); }
.swatch-chip { height: 54px; }
.swatch-meta { padding: 8px 10px; font-family: ${MONO}; font-size: 9.5px; color: var(--muted); line-height: 1.5; }
.swatch-meta b { display: block; font-family: ${SANS}; font-size: 12px; font-weight: 500; color: var(--ink); }

.type-rows { display: flex; flex-direction: column; }
.type-row { display: flex; align-items: baseline; gap: 20px; padding: 12px 0; border-bottom: 1px solid var(--line); }
.type-spec { font-family: ${MONO}; font-size: 10px; color: var(--muted); width: 168px; flex: none; }

.inv { display: grid; grid-template-columns: repeat(auto-fill, minmax(236px, 1fr)); gap: 12px; }
.inv-item { border: 1px solid var(--line); border-radius: 8px; padding: 12px 14px; }
.inv-name { font-family: ${MONO}; font-size: 11px; color: var(--ink); }
.inv-desc { font-size: 12px; color: var(--muted); margin-top: 5px; line-height: 1.5; }

.qa { margin: 0; padding: 0; list-style: none; display: flex; flex-direction: column; gap: 14px; }
.qa li { display: grid; grid-template-columns: 18px minmax(0, 1fr); gap: 10px; font-size: 13px; line-height: 1.6; color: var(--muted); }
.qa li::before { content: "—"; color: var(--line); font-family: ${MONO}; }
.qa strong { color: var(--ink); font-weight: 600; }

.block-title { font-family: ${SERIF}; font-weight: 700; font-size: 19px; margin: 0 0 14px; letter-spacing: -.01em; }
.block + .block { margin-top: 40px; }

@media (max-width: 860px) {
  .lk-top { flex-wrap: wrap; gap: 10px 16px; padding-left: 20px; padding-right: 20px; }
  .lk-nav { order: 3; width: 100%; margin-left: 0; flex-wrap: nowrap; overflow-x: auto; scrollbar-width: none; }
  .lk-nav::-webkit-scrollbar { display: none; }
  .lk-nav a { white-space: nowrap; }
  .lk-theme { margin-left: auto; }
  .lk-wrap { padding-left: 20px; padding-right: 20px; }
  .lk-h1 { font-size: 34px; }
  .lk-h1 { max-width: none; }
  .sec-body { padding: 28px 0 44px; }
  .sec-title { font-size: 24px; }
}

@media (prefers-reduced-motion: reduce) {
  .rule-fill.is-indet { animation: none; width: 100%; opacity: .5; }
  .caret { animation: none; }
}
@media (max-width: 1120px) {
  .lk-wrap, .lk-top { padding-left: 28px; padding-right: 28px; }
  .sec-body { grid-template-columns: minmax(0, 1fr); gap: 32px; }
  .notes { border-left: 0; padding-left: 0; border-top: 1px solid var(--line); padding-top: 24px; }
  .lk-h1 { font-size: 40px; }
}
`;

/* ------------------------------------------------------------------ *
 * Documentation chrome (outside the app)
 * ------------------------------------------------------------------ */
function Section({ id, num, title, lede, wide, children }) {
  return (
    <section className="sec" id={id}>
      <div className="sec-head">
        <div className="sec-num">{num}</div>
        <div>
          <h2 className="sec-title">{title}</h2>
          {lede ? <p className="sec-lede">{lede}</p> : null}
        </div>
      </div>
      <div className={'sec-body' + (wide ? ' is-wide' : '')}>{children}</div>
    </section>
  );
}

function Notes({ items, show }) {
  if (!show) {
    return (
      <aside className="notes">
        <div className="note">
          <span className="note-n">—</span>
          <p>
            Annotations masquées. <em>Réactivez-les via les contrôles (showNotes).</em>
          </p>
        </div>
      </aside>
    );
  }
  return (
    <aside className="notes">
      {items.map((it, i) => (
        <div className="note" key={i}>
          <span className="note-n">{String(i + 1).padStart(2, '0')}</span>
          <p>{it}</p>
        </div>
      ))}
    </aside>
  );
}

function Spec({ cap, note, children }) {
  return (
    <figure className="spec" style={{ margin: 0 }}>
      <figcaption className="spec-cap">{cap}</figcaption>
      {children}
      {note ? <div className="spec-note">{note}</div> : null}
    </figure>
  );
}

function StateBar({ label, value, options, onChange }) {
  return (
    <div className="statebar" role="group" aria-label={label}>
      <span className="statebar-label">{label}</span>
      {options.map((o) => (
        <button
          key={o.value}
          type="button"
          className="sb-chip"
          data-state={o.value}
          aria-pressed={value === o.value}
          onClick={() => onChange(o.value)}
        >
          {o.label}
        </button>
      ))}
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * Device frame
 * ------------------------------------------------------------------ */
function StatusBar() {
  return (
    <div className="statusbar">
      <span>8:41</span>
      <span className="sb-right">
        <svg width="14" height="10" viewBox="0 0 14 10" fill="currentColor" aria-hidden="true">
          <rect x="0" y="6.5" width="2.4" height="3.5" rx=".7" />
          <rect x="3.8" y="4.5" width="2.4" height="5.5" rx=".7" />
          <rect x="7.6" y="2.5" width="2.4" height="7.5" rx=".7" />
          <rect x="11.4" y="0.5" width="2.4" height="9.5" rx=".7" opacity=".4" />
        </svg>
        <svg width="15" height="10" viewBox="0 0 15 11" fill="none" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round" aria-hidden="true">
          <path d="M1.2 4.2a9 9 0 0 1 12.6 0" />
          <path d="M3.9 6.9a5.2 5.2 0 0 1 7.2 0" />
          <path d="M7.5 9.4h.01" />
        </svg>
        <svg width="22" height="10" viewBox="0 0 22 11" fill="none" aria-hidden="true">
          <rect x=".5" y=".5" width="17" height="10" rx="3" stroke="currentColor" opacity=".5" />
          <rect x="2.2" y="2.2" width="12" height="6.6" rx="1.8" fill="currentColor" />
          <path d="M19.4 4v3" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" opacity=".5" />
        </svg>
      </span>
    </div>
  );
}

function Phone({ children }) {
  return (
    <div className="phone">
      <div className="phone-screen">
        <StatusBar />
        <div className="phone-app">{children}</div>
        <div className="navbar">
          <span className="pill" />
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * App primitives
 * ------------------------------------------------------------------ */
function GroupLabel({ children }) {
  return <div className="group-label">{children}</div>;
}

function Row({ title, sub, value, chevron, onClick, disabled, checked }) {
  return (
    <button
      type="button"
      className="row"
      onClick={disabled ? undefined : onClick}
      aria-disabled={disabled ? 'true' : undefined}
      aria-pressed={checked === undefined ? undefined : checked}
    >
      <span className="row-main">
        <span className="row-title">{title}</span>
        {sub ? <span className="row-sub">{sub}</span> : null}
      </span>
      {value ? <span className="row-value">{value}</span> : null}
      {checked ? <Icon name="check" size={18} /> : null}
      {chevron ? <span className="row-chevron"><Icon name="chevron" size={18} /></span> : null}
    </button>
  );
}

function TextAction({ children, onClick, tone, disabled }) {
  return (
    <button
      type="button"
      className="text-action"
      data-tone={tone}
      onClick={onClick}
      disabled={disabled}
      aria-disabled={disabled ? 'true' : undefined}
    >
      {children}
    </button>
  );
}

function Rule({ pct, indet }) {
  return (
    <div className="rule-track" aria-hidden="true">
      <div
        className={'rule-fill' + (indet ? ' is-indet' : '')}
        style={indet ? undefined : { width: Math.max(2, Math.min(100, pct)) + '%' }}
      />
    </div>
  );
}

const META = '1.26 GB · 102 languages · Apache-2.0';

function ModelCard({ state, pct = 0, onDownload, onDelete, onRetry }) {
  const downloading = state === 'downloading';
  const verifying = state === 'verifying';

  let headline = null;
  let detail = null;
  let tone;
  let action = null;

  if (state === 'notInstalled') {
    headline = 'Not downloaded';
    tone = 'muted';
    detail = 'Adds translation with no network, once the file is on the phone.';
    action = <TextAction onClick={onDownload}>Download 1.26 GB</TextAction>;
  } else if (downloading) {
    headline = 'Downloading · ' + Math.round(pct) + ' %';
    detail =
      (1.26 * Math.min(100, pct) / 100).toFixed(2) +
      ' GB of 1.26 GB · picks up where it stopped if the connection drops';
  } else if (verifying) {
    headline = 'Checking the file…';
    detail = 'Nothing runs until the file is complete and intact.';
  } else if (state === 'installed') {
    headline = 'Installed';
    action = <TextAction tone="red" onClick={onDelete}>Delete</TextAction>;
  } else if (state === 'failed') {
    headline = 'Download failed.';
    tone = 'red';
    detail = 'The download was interrupted or damaged. Nothing was installed.';
    action = <TextAction onClick={onRetry}>Try again</TextAction>;
  } else if (state === 'noSpace') {
    headline = 'Not enough space.';
    tone = 'red';
    detail = 'This needs 1.26 GB. 0.4 GB is free on this phone.';
    action = <TextAction onClick={onRetry}>Try again</TextAction>;
  } else if (state === 'belowFloor') {
    headline = 'Unavailable on this phone.';
    tone = 'muted';
    detail = 'The offline translator needs a phone with 6 GB of memory.';
  }

  return (
    <div className="model-card">
      <div className="mc-title">Hy-MT3-1.8B</div>
      <div className="mc-meta">{META}</div>
      {downloading || verifying ? <Rule pct={pct} indet={verifying} /> : null}
      <div className="mc-state" data-tone={tone}>
        {headline}
      </div>
      {detail ? <div className="mc-detail">{detail}</div> : null}
      {action ? <div className="mc-actions">{action}</div> : null}
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * Screens — settings
 * ------------------------------------------------------------------ */
function SettingsIndex({ engine, model, onOpen }) {
  const installed = model === 'installed';
  const engineValue =
    engine === 'offline'
      ? model === 'belowFloor'
        ? 'Not available on this phone'
        : installed
          ? 'Offline translator'
          : 'Offline translator, not installed'
      : 'Your provider';
  return (
    <div className="screen">
      <div className="screen-head">
        <button type="button" className="icon-btn" aria-label="Back">
          <Icon name="back" />
        </button>
        <h2 className="screen-title">Settings</h2>
      </div>
      <div className="screen-body">
        <GroupLabel>Reading</GroupLabel>
        <div className="rows">
          <Row title="Languages" value="French → English" chevron />
          <Row title="Text size" value="100 %" chevron />
          <Row
            title="Translation"
            value={engineValue}
            chevron
            onClick={onOpen}
          />
          <Row title="LLM provider" value="Key set" chevron />
        </div>

        <GroupLabel>Vault</GroupLabel>
        <div className="rows">
          <Row title="Reading data" value="12 MB" chevron />
          <Row title="Sync" value="Off" chevron />
        </div>
      </div>
    </div>
  );
}

function TranslationScreen({ engine, model, pct, setEngine, handlers, providerConfigured = true }) {
  const installed = model === 'installed';
  const floor = model === 'belowFloor';
  return (
    <div className="screen">
      <div className="screen-head">
        <button type="button" className="icon-btn" aria-label="Back">
          <Icon name="back" />
        </button>
        <h2 className="screen-title">Translation</h2>
      </div>
      <div className="screen-body">
        <GroupLabel>Engine</GroupLabel>
        <div className="rows">
          <Row
            title="Offline translator"
            sub={
              floor
                ? 'Needs a phone with 6 GB of memory'
                : installed
                  ? 'On this device · no network · Hy-MT3-1.8B'
                  : 'On this device · needs the model file'
            }
            checked={engine === 'offline' && !floor}
            disabled={floor}
            onClick={() => setEngine('offline')}
          />
          <Row
            title="Your provider"
            sub={
              providerConfigured
                ? 'Anthropic · the selection and its sentence leave the phone'
                : 'No key set'
            }
            checked={engine === 'provider'}
            disabled={!providerConfigured}
            onClick={() => setEngine('provider')}
          />
        </div>

        <GroupLabel>Model</GroupLabel>
        <ModelCard state={model} pct={pct} {...handlers} />
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * Download state matrix
 * ------------------------------------------------------------------ */
const DOWNLOAD_STATES = [
  { value: 'notInstalled', label: 'Not downloaded' },
  { value: 'downloading', label: 'Downloading' },
  { value: 'verifying', label: 'Verifying' },
  { value: 'installed', label: 'Installed' },
  { value: 'failed', label: 'Failed' },
  { value: 'noSpace', label: 'No space' },
  { value: 'belowFloor', label: 'Below floor' },
];

const PANEL_STATES = [
  { value: 'loading', label: 'Loading' },
  { value: 'streaming', label: 'Streaming' },
  { value: 'done', label: 'Done' },
  { value: 'stopped', label: 'Stopped' },
  { value: 'closed', label: 'Closed' },
];

const FAILURES = [
  {
    state: 'nomodel',
    engine: 'offline',
    cap: 'Model missing',
    note: 'Le modèle a été supprimé ou n’a jamais été installé : le panneau reste utile.',
  },
  {
    state: 'loadFailed',
    engine: 'offline',
    cap: 'Load failed',
    note: 'Le chargement échoue : une phrase, une relance, un chemin vers les réglages.',
  },
  {
    state: 'oom',
    engine: 'offline',
    cap: 'Out of memory',
    note: 'Mémoire insuffisante : le rouge est réservé aux échecs, jamais à la navigation.',
  },
  {
    state: 'corrupt',
    engine: 'offline',
    cap: 'Corrupt file',
    note: 'Fichier corrompu : re-télécharger est la réparation, pas un écran d’erreur.',
  },
  {
    state: 'belowFloor',
    engine: 'offline',
    cap: 'Below the floor',
    note: 'Sous le plancher mémoire : le dire plutôt que télécharger 1,26 GB pour rien.',
  },
  {
    state: 'providerFailed',
    engine: 'provider',
    cap: 'Provider down',
    note: 'Le fournisseur garde son comportement : sa panne se raconte de la même façon.',
  },
];

/* ------------------------------------------------------------------ *
 * Reader page + lookup panel
 * ------------------------------------------------------------------ */
function Lvl({ t, l, showMastery }) {
  const on = showMastery && l >= 0 && l <= 3;
  return (
    <span className={on ? 'lvl' : undefined} style={on ? { color: 'var(--l' + l + ')' } : undefined}>
      {t}
    </span>
  );
}

function ReaderPage({ showMastery }) {
  return (
    <div className="reader">
      <div className="reader-top">
        <button type="button" className="icon-btn" aria-label="Back to library">
          <Icon name="back" />
        </button>
        <div className="reader-meta">chap. 4 · 62 %</div>
      </div>
      <div className="reader-page">
        <div className="reader-chapter">Quatre · Le quai</div>
        <p className="reader-text">
          {BEFORE.map((tok, i) => (
            <Lvl key={i} t={tok[0]} l={tok[1]} showMastery={showMastery} />
          ))}
          <span className="sel">{SELECTED}</span>
          {AFTER.map((tok, i) => (
            <Lvl key={i} t={tok[0]} l={tok[1]} showMastery={showMastery} />
          ))}
        </p>
        <p className="reader-text">
          {PARA_2.map((tok, i) => (
            <Lvl key={i} t={tok[0]} l={tok[1]} showMastery={showMastery} />
          ))}
        </p>
      </div>
    </div>
  );
}

const ENGINE_LINE = {
  offline: 'Offline translator',
  provider: 'Anthropic',
};

function EngineLine({ engine, note }) {
  return (
    <div className="engine-line">
      <span className="engine-dot" />
      <span>{note || ENGINE_LINE[engine]}</span>
    </div>
  );
}

function LookupPanel({
  engine,
  state,
  reveal,
  providerConfigured,
  inline,
  onClose,
  onCancel,
  onRetry,
  onOpenSettings,
  onUseProvider,
  onShortcut,
}) {
  const offlineNote =
    state === 'nomodel'
      ? 'Offline translator · not installed'
      : state === 'belowFloor'
        ? 'Offline translator · not available on this phone'
        : null;
  const answerWords = engine === 'offline' ? WORDS : PROVIDER_WORDS;
  const fullAnswer = engine === 'offline' ? TRANSLATION : PROVIDER_ANSWER;

  let content = null;

  if (state === 'loading') {
    content = (
      <>
        <Rule indet />
        <p className="answer">
          {engine === 'offline' ? 'Getting the translator ready…' : 'Waiting for Anthropic…'}
        </p>
        <p className="mc-detail">
          {engine === 'offline'
            ? 'The first translation takes a few seconds. Later ones are quicker.'
            : 'The request went to your provider over the network.'}
        </p>
        <div>
          <TextAction tone="muted" onClick={onCancel}>
            Cancel
          </TextAction>
        </div>
      </>
    );
  } else if (state === 'streaming' || state === 'done') {
    content = (
      <>
        <div className="answer-label">
          {engine === 'offline' ? 'The sentence, translated' : 'The phrase, translated'}
        </div>
        <p className="answer is-serif" aria-hidden="true">
          {answerWords.slice(0, reveal).join(' ')}
          {state === 'streaming' ? <span className="caret" /> : null}
        </p>
        <div className="sr-only" aria-live="polite">
          {state === 'done' ? fullAnswer : ''}
        </div>
        {state === 'streaming' ? (
          <div>
            <TextAction tone="muted" onClick={onCancel}>
              Cancel
            </TextAction>
          </div>
        ) : null}
      </>
    );
  } else if (state === 'stopped') {
    content = (
      <>
        <p className="answer" style={{ color: 'var(--muted)' }}>
          Stopped.
        </p>
        <div>
          <TextAction onClick={onRetry}>Try again</TextAction>
        </div>
      </>
    );
  } else if (state === 'nomodel') {
    content = (
      <>
        <p className="answer">The offline translator isn&rsquo;t installed.</p>
        <p className="mc-detail">
          Download the model once — after that the panel answers with no network.
        </p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <TextAction onClick={onOpenSettings}>Open translation settings</TextAction>
          {providerConfigured ? (
            <TextAction tone="muted" onClick={onUseProvider}>
              Use your provider instead
            </TextAction>
          ) : null}
          <TextAction tone="muted" onClick={onShortcut}>
            Translate in the browser
          </TextAction>
        </div>
      </>
    );
  } else if (state === 'belowFloor') {
    content = (
      <>
        <p className="answer">This phone can&rsquo;t run the offline translator.</p>
        <p className="mc-detail">It needs a phone with 6 GB of memory.</p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          {providerConfigured ? (
            <TextAction onClick={onUseProvider}>Use your provider</TextAction>
          ) : null}
          <TextAction tone="muted" onClick={onShortcut}>
            Translate in the browser
          </TextAction>
        </div>
      </>
    );
  } else if (state === 'loadFailed') {
    content = (
      <>
        <p className="answer">The offline translator didn&rsquo;t start.</p>
        <p className="mc-detail">
          Try again. If it keeps failing, download the model again — your reading position is
          kept.
        </p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <TextAction onClick={onRetry}>Try again</TextAction>
          <TextAction tone="muted" onClick={onOpenSettings}>
            Model settings
          </TextAction>
          {providerConfigured ? (
            <TextAction tone="muted" onClick={onUseProvider}>
              Use your provider instead
            </TextAction>
          ) : null}
        </div>
      </>
    );
  } else if (state === 'oom') {
    content = (
      <>
        <p className="answer" style={{ color: 'var(--red)' }}>
          This phone ran out of memory.
        </p>
        <p className="mc-detail">Close a few apps, then try again.</p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <TextAction onClick={onRetry}>Try again</TextAction>
          {providerConfigured ? (
            <TextAction tone="muted" onClick={onUseProvider}>
              Use your provider instead
            </TextAction>
          ) : null}
        </div>
      </>
    );
  } else if (state === 'corrupt') {
    content = (
      <>
        <p className="answer" style={{ color: 'var(--red)' }}>
          The model file is damaged.
        </p>
        <p className="mc-detail">
          Downloading it again replaces the file. Nothing else on the phone is touched.
        </p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <TextAction onClick={onRetry}>Download again</TextAction>
          <TextAction tone="muted" onClick={onOpenSettings}>
            Model settings
          </TextAction>
          {providerConfigured ? (
            <TextAction tone="muted" onClick={onUseProvider}>
              Use your provider instead
            </TextAction>
          ) : null}
        </div>
      </>
    );
  } else if (state === 'providerFailed') {
    content = (
      <>
        <p className="answer">Anthropic didn&rsquo;t answer.</p>
        <p className="mc-detail">
          Check the key, the credit or the connection, then try again.
        </p>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <TextAction onClick={onRetry}>Try again</TextAction>
          <TextAction tone="muted" onClick={onShortcut}>
            Translate in the browser
          </TextAction>
        </div>
      </>
    );
  }

  return (
    <div
      className={'sheet' + (inline ? ' is-inline' : '')}
      role="dialog"
      aria-label={'Translation of ' + SELECTED}
    >
      <div className="sheet-grab" />
      <div className="sheet-head">
        <h3 className="sheet-phrase">{SELECTED}</h3>
        <button type="button" className="icon-btn" aria-label="Close the panel" onClick={onClose}>
          <Icon name="close" />
        </button>
      </div>
      <div className="sheet-body">
        {content}
        <EngineLine engine={engine} note={offlineNote} />
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * Attribution + delete dialog
 * ------------------------------------------------------------------ */
function AttributionScreen() {
  return (
    <div className="screen">
      <div className="screen-head">
        <button type="button" className="icon-btn" aria-label="Back">
          <Icon name="back" />
        </button>
        <h2 className="screen-title">Attribution</h2>
      </div>
      <div className="screen-body">
        <GroupLabel>Offline translator</GroupLabel>
        <div className="rows">
          <Row title="Hy-MT3-1.8B" sub="Apache-2.0 · 1.26 GB" />
        </div>
        <GroupLabel>Dictionary packs</GroupLabel>
        <div className="rows">
          <Row title="French → English" sub="CC BY-SA 4.0" />
          <Row title="German → English" sub="CC BY-SA 4.0" />
        </div>
      </div>
    </div>
  );
}

function DeleteDialog({ open, providerConfigured, onCancel, onConfirm }) {
  if (!open) return null;
  return (
    <div className="dialog-wrap">
      <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="del-title">
        <h3 className="dialog-title" id="del-title">
          Delete Hy-MT3-1.8B?
        </h3>
        <p className="dialog-body">
          The 1.26 GB model is removed from this phone. Your books, vocabulary and reading
          positions are not touched.{' '}
          {providerConfigured
            ? 'Your provider will answer until you download it again.'
            : 'Download it again whenever you want offline translation.'}
        </p>
        <div className="dialog-actions">
          <TextAction tone="muted" onClick={onCancel}>
            Keep
          </TextAction>
          <button type="button" className="btn-red" onClick={onConfirm}>
            Delete
          </button>
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * Token helpers
 * ------------------------------------------------------------------ */
function Swatch({ name, value, label }) {
  return (
    <div className="swatch">
      <div className="swatch-chip" style={{ background: value }} />
      <div className="swatch-meta">
        <b>{name}</b>
        {label ? label + ' · ' : ''}
        {value}
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ *
 * App
 * ------------------------------------------------------------------ */
function App() {
  const [theme, setTheme] = useState('light');
  const [engine, setEngine] = useState('offline');
  const [model, setModel] = useState('installed');
  const [pct, setPct] = useState(62);
  const [panelState, setPanelState] = useState('done');
  const [reveal, setReveal] = useState(WORDS.length);
  const [providerConfigured, setProviderConfigured] = useState(true);
  const [dialog, setDialog] = useState(false);

  const showNotes = TWEAK_DEFAULTS.showNotes;
  const showMastery = TWEAK_DEFAULTS.showMastery;
  const answerWords = engine === 'offline' ? WORDS : PROVIDER_WORDS;

  useEffect(() => {
    if (model !== 'downloading') return;
    const id = setInterval(() => setPct((p) => Math.min(100, p + 1.6)), 90);
    return () => clearInterval(id);
  }, [model]);

  useEffect(() => {
    if (model === 'downloading' && pct >= 100) setModel('verifying');
  }, [model, pct]);

  useEffect(() => {
    if (model !== 'verifying') return;
    const id = setTimeout(() => {
      setModel('installed');
      setEngine('offline');
    }, 1500);
    return () => clearTimeout(id);
  }, [model]);

  useEffect(() => {
    if (panelState !== 'streaming') return;
    if (reveal >= answerWords.length) {
      setPanelState('done');
      return;
    }
    const id = setTimeout(() => setReveal((r) => r + 1), 170);
    return () => clearTimeout(id);
  }, [panelState, reveal, answerWords.length]);

  const handlers = {
    onDownload: () => {
      setPct(0);
      setModel('downloading');
    },
    onRetry: () => {
      setPct(0);
      setModel('downloading');
    },
    onDelete: () => setDialog(true),
  };

  const installed = model === 'installed';
  const effectivePanel =
    engine === 'offline' && !installed
      ? model === 'belowFloor'
        ? 'belowFloor'
        : 'nomodel'
      : panelState;

  const startStreaming = () => {
    setReveal(2);
    setPanelState('streaming');
  };

  const openSettings = () => {
    const el = document.getElementById('settings');
    if (el && el.scrollIntoView) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  const panelHandlers = {
    onClose: () => setPanelState('closed'),
    onCancel: () => setPanelState('stopped'),
    onRetry: startStreaming,
    onOpenSettings: openSettings,
    onUseProvider: () => setEngine('provider'),
    onShortcut: () => {},
  };

  const confirmDelete = () => {
    setDialog(false);
    setModel('notInstalled');
    setEngine(providerConfigured ? 'provider' : 'offline');
    setPanelState('nomodel');
  };

  const p = PALETTES[theme];

  const vars = {
    '--paper': p.paper,
    '--surface': p.surface,
    '--ink': p.ink,
    '--muted': p.muted,
    '--line': p.line,
    '--red': p.red,
    '--wash': p.wash,
    '--press': p.press,
    '--ring': p.ring,
    '--bezel': p.bezel,
    '--frame-ring': p.frameRing,
    '--scrim': p.scrim,
    '--l0': p.l[0],
    '--l1': p.l[1],
    '--l2': p.l[2],
    '--l3': p.l[3],
    '--phone-w': 'calc(var(--ocd-tweak-specimen-width) * 1px)',
  };

  return (
    <div className="lk" style={vars}>
      <style>{CSS}</style>

      <header className="lk-top">
        <span className="lk-top-name">Lekto · Offline translator</span>
        <nav className="lk-nav" aria-label="Sections">
          <a href="#settings">01 Réglages</a>
          <a href="#download">02 Téléchargement</a>
          <a href="#panel">03 Panneau</a>
          <a href="#failures">04 Échecs</a>
          <a href="#memory">05 Mémoire</a>
          <a href="#engine">06 Moteur</a>
          <a href="#attribution">07 Attribution</a>
          <a href="#tokens">08 Tokens</a>
          <a href="#coverage">09 Couverture</a>
        </nav>
        <div className="lk-theme" role="group" aria-label="Paper">
          {['light', 'sepia', 'dark'].map((t) => (
            <button
              key={t}
              type="button"
              aria-pressed={theme === t}
              onClick={() => setTheme(t)}
            >
              {PALETTES[t].name}
            </button>
          ))}
        </div>
      </header>

      <div className="lk-wrap">
        <div className="lk-hero">
          <div className="lk-eyebrow">Maquettes de composants · Compose Multiplatform · Android</div>
          <h1 className="lk-h1">Traducteur hors ligne</h1>
          <p className="lk-lede">
            Les composants à intégrer pour la traduction sur l'appareil : choix du moteur,
            carte du modèle, cycle de téléchargement, panneau de traduction et ses
            défaillances. Tout suit le langage visuel de <em>docs/design.md</em> — papier et
            encre, aucune couleur d'accent, sérif pour les titres.
          </p>
          <div className="lk-hero-meta">
            <span className="lk-fact"><b>Hy-MT3-1.8B</b> · 1.26 GB · 102 langues</span>
            <span className="lk-fact"><b>Apache-2.0</b> · notice dans Attribution</span>
            <span className="lk-fact"><b>5.4 GiB</b> plancher mémoire</span>
            <span className="lk-fact"><b>1.66 GiB</b> pic mesuré · Pixel 6a</span>
            <span className="lk-fact">Copie UI en <b>anglais</b>, annotations en français</span>
          </div>
        </div>

        <Section
          id="settings"
          num="01"
          title="Réglages › Traduction"
          lede="Une seule ligne nouvelle dans l'index des réglages, puis un écran qui porte les deux décisions du lecteur : quel moteur répond, et quel modèle occupe le téléphone. Le fournisseur LLM existant ne change pas."
        >
          <div className="specs">
            <Spec
              cap="S1 · Settings, index"
              note="La ligne nomme la valeur courante, comme Languages et Text size."
            >
              <Phone>
                <SettingsIndex engine={engine} model={model} onOpen={() => {}} />
              </Phone>
            </Spec>
            <Spec
              cap="S2 · Settings › Translation, live"
              note="Carte vivante : appuyez sur Download ou Delete."
            >
              <Phone>
                <TranslationScreen
                  engine={engine}
                  model={model}
                  pct={pct}
                  setEngine={setEngine}
                  handlers={handlers}
                  providerConfigured={providerConfigured}
                />
              </Phone>
            </Spec>
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>Deux moteurs, une seule réponse.</strong> La liste Engine est un choix
                exclusif ; la coche est le seul marqueur, comme partout ailleurs dans les
                réglages.
              </>,
              <>
                <strong>Le modèle est une ressource, pas un réglage.</strong> Sa carte montre
                taille, couverture et licence <em>avant</em> tout téléchargement.
              </>,
              <>
                <strong>Rien n'est nouveau visuellement.</strong> Carte 12 dp sur surface, ligne
                1 px, action texte discrète : les composants de §5 (Languages) réemployés tels
                quels.
              </>,
              <>
                <strong>Hors du Vault.</strong> Stockage app-private, exclu des exports et du
                sync — la ligne de bas de carte le dit au lecteur, pas seulement l'ADR.
              </>,
            ]}
          />
        </Section>

        <Section
          id="download"
          num="02"
          title="Cycle de téléchargement"
          lede="1,26 GB ne peut pas être un point de rupture unique : chaque état a sa phrase et sa prochaine étape. Reprise, vérification d'empreinte et pré-vol d'espace sont ceux du pack downloader existant."
          wide
        >
          <div className="specs is-grid">
            {DOWNLOAD_STATES.map((s) => (
              <div key={s.value} className="spec">
                <div className="spec-cap">{s.label}</div>
                <ModelCard
                  state={s.value}
                  pct={62}
                  {...(s.value === 'installed' ? handlers : {})}
                />
              </div>
            ))}
          </div>
          <Notes
            show={showNotes}
            items={[
              <><strong>Un état = une phrase.</strong> Jamais de spinner nu, jamais de modale.</>,
              <><strong>L'échec nomme la cause et la suite</strong> — empreinte, espace disque, ou mémoire.</>,
              <><strong>La suppression est rouge</strong>, seule couleur d'alarme autorisée avec les échecs.</>,
            ]}
          />
        </Section>

        <Section
          id="panel"
          num="03"
          title="Panneau de traduction"
          lede="La forme du panneau ne change pas : la phrase en sérif, la réponse, puis une ligne qui nomme le moteur. C’est cette ligne qui rend le changement de moteur visible — et qui prouve que rien n’est sorti du téléphone."
        >
          <div className="specs">
            <Spec cap="S3 · reader + phrase panel, live">
              <StateBar
                label="Engine"
                value={engine}
                options={[
                  { value: 'offline', label: 'Offline' },
                  { value: 'provider', label: 'Provider' },
                ]}
                onChange={setEngine}
              />
              <StateBar
                label="State"
                value={effectivePanel}
                options={PANEL_STATES}
                onChange={(v) => {
                  if (v === 'done') setReveal(answerWords.length);
                  if (v === 'streaming') setReveal(2);
                  setPanelState(v);
                }}
              />
              <StateBar
                label="Provider"
                value={providerConfigured ? 'yes' : 'no'}
                options={[
                  { value: 'yes', label: 'Key set' },
                  { value: 'no', label: 'No key' },
                ]}
                onChange={(v) => {
                  const yes = v === 'yes';
                  setProviderConfigured(yes);
                  if (!yes && engine === 'provider') setEngine('offline');
                }}
              />
              <Phone>
                <ReaderPage showMastery={showMastery} />
                {panelState !== 'closed' ? (
                  <>
                    <div className="scrim" />
                    <LookupPanel
                      engine={engine}
                      state={effectivePanel}
                      reveal={reveal}
                      providerConfigured={providerConfigured}
                      {...panelHandlers}
                    />
                  </>
                ) : null}
              </Phone>
              <div className="spec-note">
                {effectivePanel !== panelState
                  ? 'Modèle absent alors qu’Offline est sélectionné : le panneau annonce l’absence et propose les réglages — jamais de bascule silencieuse.'
                  : 'Le pied nomme le moteur. La réponse dit si c’est la phrase ou la sélection.'}
              </div>
            </Spec>
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>Le panneau ne change pas de forme.</strong> Hors ligne, la réponse est
                la phrase traduite et elle le dit ; le fournisseur garde sa réponse de
                sélection.
              </>,
              <>
                <strong>Le chargement s’explique.</strong> Un filet indéterminé et une phrase
                (« Loading the model… ») au lieu d’un gel de 5,3 s.
              </>,
              <>
                <strong>Le flux est visible</strong> et <em>Cancel</em> reste atteignable pendant
                toute la génération.
              </>,
              <>
                <strong>Le pied nomme le moteur.</strong> « Offline translator » ou « Anthropic
                » : jamais d’ambiguïté sur qui a répondu, sans phrase sur ce qui est envoyé.
              </>,
              <>
                <strong>La réponse dit ce qu’elle est.</strong> « The sentence, translated »
                hors ligne ; « The phrase, translated » pour le fournisseur.
              </>,
            ]}
          />
        </Section>

        <Section
          id="failures"
          num="04"
          title="Défaillances et reprise"
          lede="Cinq échecs pour l’offline, un pour le fournisseur. Chacun est un état du panneau — jamais une exception dans la session de lecture, jamais un écran vide."
          wide
        >
          <div className="specs is-grid">
            {FAILURES.map((f) => (
              <div className="spec" key={f.state}>
                <div className="spec-cap">{f.cap}</div>
                <LookupPanel
                  inline
                  engine={f.engine}
                  state={f.state}
                  reveal={WORDS.length}
                  providerConfigured
                  onClose={() => {}}
                  onCancel={() => {}}
                  onRetry={() => {}}
                  onOpenSettings={() => {}}
                  onUseProvider={() => {}}
                  onShortcut={() => {}}
                />
                <div className="spec-note">{f.note}</div>
              </div>
            ))}
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>Une phrase, une suite.</strong> Chaque panne dit ce qui s’est passé puis ce
                que le lecteur peut faire — sans quitter sa page.
              </>,
              <>
                <strong>La position de lecture est intacte.</strong> Aucun échec ne renvoie à la
                bibliothèque.
              </>,
              <>
                <strong>Le plancher mémoire parle vrai.</strong> Il nomme la mémoire requise et
                celle que le téléphone rapporte.
              </>,
            ]}
          />
        </Section>

        <Section
          id="memory"
          num="05"
          title="Plancher mémoire"
          lede="Le plancher est une promesse, pas un argument : mémoire totale rapportée, environ 5,4 GiB. Un 6 GB annonce 5,5 GB et passe ; un 4 GB annonce 3,6 GB et voit l’option désactivée, avec la taille et la raison affichées avant tout téléchargement."
        >
          <div className="specs">
            <Spec
              cap="S5 · below the floor"
              note="Le modèle reste lisible : taille, langues, licence — mais aucun contrôle actif."
            >
              <Phone>
                <TranslationScreen
                  engine="provider"
                  model="belowFloor"
                  pct={0}
                  setEngine={() => {}}
                  handlers={{}}
                />
              </Phone>
            </Spec>
            <Spec
              cap="S6 · 6 GB Pixel 6a, live"
              note="Même écran, même composant : le plancher franchie, la carte redevient active."
            >
              <Phone>
                <TranslationScreen
                  engine={engine}
                  model={model}
                  pct={pct}
                  setEngine={setEngine}
                  handlers={handlers}
                  providerConfigured={providerConfigured}
                />
              </Phone>
            </Spec>
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>Pas de faux bouton.</strong> Sous le plancher, l’action est désactivée et
                éteinte : elle ne réagit pas au toucher.
              </>,
              <>
                <strong>La ligne d’index reste vivante</strong> — l’écran porte aussi le choix du
                fournisseur, qui doit rester accessible.
              </>,
              <>
                <strong>La mesure est celle de l’appareil</strong>, pas une heuristique : c’est
                pour cela qu’un 6 GB passe et qu’un contrôle « ≥ 6 GB » littéral aurait exclu le
                téléphone du prototype.
              </>,
            ]}
          />
        </Section>

        <Section
          id="engine"
          num="06"
          title="Quel moteur répond"
          lede="La règle tient en six lignes et ne dépend d’aucun arbitrage caché : le lecteur choisit, l’app nomme, et rien ne bascule dans son dos."
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: 40 }}>
            <table className="tbl">
              <thead>
                <tr>
                  <th>Situation</th>
                  <th>Comportement</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td>Offline, modèle installé</td>
                  <td>Le modèle répond ; le pied dit « Offline translator ».</td>
                </tr>
                <tr>
                  <td>Offline, modèle absent</td>
                  <td>
                    Le panneau annonce l’absence, propose les réglages et le fournisseur. Aucune
                    bascule silencieuse.
                  </td>
                </tr>
                <tr>
                  <td>Provider sélectionné</td>
                  <td>
                    Le fournisseur répond comme avant, même si le modèle est installé et chargé.
                  </td>
                </tr>
                <tr>
                  <td>Première installation terminée</td>
                  <td>Offline est présélectionné une seule fois ; ensuite le choix du lecteur tient.</td>
                </tr>
                <tr>
                  <td>Modèle supprimé</td>
                  <td>
                    Le moteur retombe sur le fournisseur si Offline était actif, et le dit au
                    prochain panneau.
                  </td>
                </tr>
                <tr>
                  <td>Sous le plancher mémoire</td>
                  <td>Offline reste visible, désactivé, avec la raison et la taille.</td>
                </tr>
              </tbody>
            </table>
            <div className="specs">
              <Spec
                cap="S7 · provider, answer and what was sent"
                note="La réponse nomme le fournisseur ; une ligne dit que la sélection et sa phrase ont quitté l’appareil."
              >
                <LookupPanel
                  inline
                  engine="provider"
                  state="done"
                  reveal={WORDS.length}
                  providerConfigured
                  onClose={() => {}}
                  onCancel={() => {}}
                  onRetry={() => {}}
                  onOpenSettings={() => {}}
                  onUseProvider={() => {}}
                  onShortcut={() => {}}
                />
              </Spec>
            </div>
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>Deux valeurs, un actif.</strong> Le réglage est unique et vit à côté de la
                configuration du fournisseur, hors du Vault.
              </>,
              <>
                <strong>Le fournisseur ne régresse pas.</strong> Même clé, même écran, même
                réponse de sélection ; l’offline est une seconde option, pas un remplacement.
              </>,
              <>
                <strong>Le panneau est le seul arbitre visible.</strong> Il nomme l’auteur de la
                réponse à chaque fois, y compris après un basculement en cours de session.
              </>,
            ]}
          />
        </Section>

        <Section
          id="attribution"
          num="07"
          title="Attribution et suppression"
          lede="Deux gestes irréversibles ou presque : la notice de licence, et la suppression d’un fichier de 1,26 GB. Les deux se font au même endroit, avec le même vocabulaire."
        >
          <div className="specs">
            <Spec
              cap="S8 · Attribution"
              note="La notice voyage avec le modèle : carte et écran d’attribution, même entrée."
            >
              <Phone>
                <AttributionScreen />
              </Phone>
            </Spec>
            <Spec
              cap="S9 · delete confirmation, live"
              note="Appuyez sur Delete dans la carte : le dialogue s’ouvre. « Keep » annule, « Delete » retire le modèle."
            >
              <Phone>
                <TranslationScreen
                  engine={engine}
                  model={model}
                  pct={pct}
                  setEngine={setEngine}
                  handlers={handlers}
                  providerConfigured={providerConfigured}
                />
                <DeleteDialog
                  open={dialog}
                  providerConfigured={providerConfigured}
                  onCancel={() => setDialog(false)}
                  onConfirm={confirmDelete}
                />
              </Phone>
            </Spec>
          </div>
          <Notes
            show={showNotes}
            items={[
              <>
                <strong>La suppression est réversible dans le temps</strong>, pas dans l’instant :
                le dialogue dit qu’il faut re-télécharger, et que livres, vocabulaire et positions
                ne bougent pas.
              </>,
              <>
                <strong>Une seule confirmation rouge</strong> dans tout le produit — ici, comme
                pour supprimer un livre.
              </>,
              <>
                <strong>L’obligation Apache-2.0 est visible deux fois</strong>, sans page de
                crédits séparée.
              </>,
            ]}
          />
        </Section>

        <Section
          id="tokens"
          num="08"
          title="Tokens et inventaire"
          lede="Aucune valeur nouvelle n’est introduite : les composants offline se composent avec les jetons existants de docs/design.md. Les rampes de maîtrise ne servent qu’à la page de lecture."
          wide
        >
          <div className="block">
            <h3 className="block-title">Papiers, encre, maîtrise</h3>
            <div className="swatches">
              <Swatch name="Paper" label="fond" value={p.paper} />
              <Swatch name="Surface" label="cartes, panneau" value={p.surface} />
              <Swatch name="Ink" label="texte, actions" value={p.ink} />
              <Swatch name="Muted" label="méta, états" value={p.muted} />
              <Swatch name="Hairline" label="séparateurs" value={p.line} />
              <Swatch name="Red" label="échec, suppression" value={p.red} />
              <Swatch name="L0 inconnu" label="souligné" value={p.l[0]} />
              <Swatch name="L1 reconnu" label="souligné" value={p.l[1]} />
              <Swatch name="L2 familier" label="souligné" value={p.l[2]} />
              <Swatch name="L3 appris" label="souligné" value={p.l[3]} />
            </div>
          </div>

          <div className="block">
            <h3 className="block-title">Échelle typographique</h3>
            <div className="type-rows">
              <div className="type-row">
                <span className="type-spec">serif 26 · 700</span>
                <span style={{ fontFamily: SERIF, fontWeight: 700, fontSize: 26, letterSpacing: '-0.015em' }}>
                  Translation
                </span>
              </div>
              <div className="type-row">
                <span className="type-spec">serif 19 · 700</span>
                <span style={{ fontFamily: SERIF, fontWeight: 700, fontSize: 19 }}>
                  avait encore du retard
                </span>
              </div>
              <div className="type-row">
                <span className="type-spec">serif 18 · 700</span>
                <span style={{ fontFamily: SERIF, fontWeight: 700, fontSize: 18 }}>Hy-MT3-1.8B</span>
              </div>
              <div className="type-row">
                <span className="type-spec">sans 15 · 500</span>
                <span style={{ fontSize: 15, fontWeight: 500 }}>The morning train was late again…</span>
              </div>
              <div className="type-row">
                <span className="type-spec">sans 13 · 400</span>
                <span style={{ fontSize: 13 }}>Installed</span>
              </div>
              <div className="type-row">
                <span className="type-spec">sans 12 · 400 muted</span>
                <span style={{ fontSize: 12, color: 'var(--muted)' }}>
                  1.26 GB · 102 languages · Apache-2.0
                </span>
              </div>
              <div className="type-row">
                <span className="type-spec">sans 11 · étiquette</span>
                <span style={{ fontSize: 11, letterSpacing: '.07em', textTransform: 'uppercase', color: 'var(--muted)' }}>
                  Engine
                </span>
              </div>
            </div>
          </div>

          <div className="block">
            <h3 className="block-title">Formes et mesures</h3>
            <ul className="qa">
              <li>
                <span>
                  <strong>Rayons</strong> — 8 pour les contrôles, 12 pour les cartes, 16 pour le
                  haut du panneau et les dialogues, 0 pour le bas du panneau ancré au bord.
                </span>
              </li>
              <li>
                <span>
                  <strong>Filet de progression</strong> — 3 dp, remplissage encre, variante
                  indéterminée pour la vérification.
                </span>
              </li>
              <li>
                <span>
                  <strong>Espacements</strong> — 20 dp aux bords, 16 dp dans la carte, 24 à 48 dp
                  entre les blocs ; cibles tactiles à 48 dp.
                </span>
              </li>
              <li>
                <span>
                  <strong>Élévation</strong> — aucune ombre au repos, hairline 1 px ; ombre portée
                  seulement sous le panneau ouvert.
                </span>
              </li>
            </ul>
          </div>

          <div className="block">
            <h3 className="block-title">Composants à créer</h3>
            <div className="inv">
              <div className="inv-item">
                <div className="inv-name">TranslationEngineRow</div>
                <div className="inv-desc">
                  Choix exclusif du moteur, coche unique, désactivation avec raison.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">ModelCard</div>
                <div className="inv-desc">
                  Nom sérif, méta 12, ligne d’état, action texte — huit états.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">DownloadProgress</div>
                <div className="inv-desc">
                  Filet 3 dp réutilisé de l’import, déterminé et indéterminé.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">PhrasePanel</div>
                <div className="inv-desc">
                  En-tête phrase + close, corps, pied moteur : la coquille existante.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">EngineAttributionLine</div>
                <div className="inv-desc">
                  Point + « Offline translator » ou « Anthropic ».
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">FailureNote</div>
                <div className="inv-desc">
                  Phrase d’échec, raison, suite — en rouge seulement pour l’échec.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">DeleteModelDialog</div>
                <div className="inv-desc">
                  Dialogue 16 dp, corps rassurant sur le Vault, confirmation rouge unique.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">AttributionModelRow</div>
                <div className="inv-desc">
                  Ligne de licence partagée entre la carte du modèle et Attribution.
                </div>
              </div>
              <div className="inv-item">
                <div className="inv-name">MemoryFloorNote</div>
                <div className="inv-desc">
                  Mémoire requise et mémoire rapportée, sans contrôle actif.
                </div>
              </div>
            </div>
          </div>

          <div className="block">
            <h3 className="block-title">Décisions ouvertes</h3>
            <ul className="qa">
              <li>
                <span>
                  <strong>Aucune icône nouvelle.</strong> Télécharger, mettre en pause, reprendre
                  sont des actions texte, comme dans Languages. Ajouter un glyphe demanderait de
                  modifier §1 de docs/design.md.
                </span>
              </li>
              <li>
                <span>
                  <strong>Pas de barre Material.</strong> Le filet de 3 dp reprend la progression
                  de l’import : c’est le seul vocabulaire de progression du produit.
                </span>
              </li>
              <li>
                <span>
                  <strong>La présélection après installation se voit dans la coche</strong>, sans
                  bandeau. Question ouverte : faut-il une phrase dans le panneau au premier retour ?
                </span>
              </li>
              <li>
                <span>
                  <strong>La mise à jour s’annonce sur la carte seulement</strong>, dans les
                  réglages. Un lecteur qui ne les rouvre jamais garde un fichier périmé : à
                  trancher avec le re-download prompt.
                </span>
              </li>
              <li>
                <span>
                  <strong>Le pied du panneau reste neutre</strong> — un point, pas de pastille
                  colorée : la couleur est réservée au vocabulaire.
                </span>
              </li>
            </ul>
          </div>
        </Section>

        <Section
          id="coverage"
          num="09"
          title="Couverture de la spec"
          lede="Chaque histoire du lecteur a un composant, ou une phrase. Rien n’est laissé à l’implémentation sans forme."
          wide
        >
          <table className="tbl">
            <thead>
              <tr>
                <th>Composant</th>
                <th>Ce qu’il tient dans la spec</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>Ligne d’index + écran Translation</td>
                <td>
                  Choix explicite du moteur ; taille, langues et licence visibles avant tout
                  téléchargement ; option visible et désactivée sous le plancher.
                </td>
              </tr>
              <tr>
                <td>ModelCard</td>
                <td>
                  Téléchargement, reprise, vérification d’empreinte, mise à jour, suppression et
                  espace récupéré.
                </td>
              </tr>
              <tr>
                <td>Panneau · chargement</td>
                <td>Le premier chargement est expliqué, pas subi : ni gel, ni blocage du lecteur.</td>
              </tr>
              <tr>
                <td>Panneau · streaming + Cancel</td>
                <td>La réponse arrive en flux et le panneau ne piège jamais.</td>
              </tr>
              <tr>
                <td>EngineAttributionLine</td>
                <td>
                  Le moteur qui a répondu est toujours nommé, par son nom, sans commentaire sur
                  ce qui est envoyé.
                </td>
              </tr>
              <tr>
                <td>FailureNote</td>
                <td>Absent, load failed, OOM, corrompu, fournisseur muet : chacun avec une suite.</td>
              </tr>
              <tr>
                <td>AttributionModelRow</td>
                <td>La notice Apache-2.0 voyage avec le modèle, à deux endroits.</td>
              </tr>
              <tr>
                <td>Note « hors Vault »</td>
                <td>Le modèle reste hors du Vault, des exports et du sync — dit au lecteur.</td>
              </tr>
              <tr>
                <td>Table de dispatch</td>
                <td>Comportement stable et documenté quand modèle et fournisseur coexistent.</td>
              </tr>
            </tbody>
          </table>
          <p className="lk-lede" style={{ marginTop: 28 }}>
            Hors périmètre, et les maquettes n’en montrent rien : desktop, second modèle, Bergamot,
            traduction de mots isolés, traduction de chapitre ou de livre entier.
          </p>
        </Section>

        <footer
          style={{
            paddingTop: 40,
            display: 'flex',
            flexWrap: 'wrap',
            gap: 8,
          }}
        >
          <span className="lk-fact">docs/design.md §1–§7 · aucune couleur d’accent</span>
          <span className="lk-fact">Tokens LektoColors · LektoSpacing · LektoTypography</span>
          <span className="lk-fact">Contenu d’exemple — aucune mesure inventée</span>
        </footer>
      </div>
    </div>
  );
}

ReactDOM.createRoot(document.getElementById('root')).render(<App />);
