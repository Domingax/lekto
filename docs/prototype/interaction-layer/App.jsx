// Lekto — Android client, interaction rework.
// Visual language: docs/design.md (ink on paper, three themes, mastery colour).
// Motion + feedback layer: DESIGN.md (press wash, sheets, screen push, stagger).
// The stage around the phone is prototype chrome, not product UI.

const { useState, useEffect, useRef, useMemo, useCallback } = React;

const TWEAK_DEFAULTS = /*EDITMODE-BEGIN*/{
  "theme": "light",
  "motion": "full",
  "shelf": "cards",
  "density": 1
}/*EDITMODE-END*/;

/* ------------------------------------------------------------------ tokens */

const THEMES = {
  light: {
    paper: "#FAF7F2", surface: "#F3EEE6", ink: "#1C1A17", muted: "#6B6357",
    rule: "#D6CCBC", red: "#B3261E",
    levels: ["#09347C", "#8A6D00", "#941818", "#006B3C"],
    hues: { en: "#4C6B8A", fr: "#8A5A44", es: "#86692A", de: "#56704F", it: "#7A5F7A" },
    code: "#FFFFFF",
    wash: "rgba(28, 26, 23, 0.10)",
    washSoft: "rgba(28, 26, 23, 0.055)",
    sel: "rgba(28, 26, 23, 0.14)",
  },
  dark: {
    paper: "#15130F", surface: "#1F1C17", ink: "#E8E2D8", muted: "#9A9083",
    rule: "#3A342B", red: "#F2B8B5",
    levels: ["#2B7FFF", "#E0AB00", "#FF6D60", "#73E19A"],
    hues: { en: "#7B96B0", fr: "#B4856E", es: "#C7A85E", de: "#8FA98A", it: "#A98CA9" },
    code: "#171410",
    wash: "rgba(232, 226, 216, 0.14)",
    washSoft: "rgba(232, 226, 216, 0.07)",
    sel: "rgba(232, 226, 216, 0.18)",
  },
  sepia: {
    paper: "#F6ECD8", surface: "#EFE3C9", ink: "#3B2F1E", muted: "#6B5B41",
    rule: "#D8C7A6", red: "#B3261E",
    levels: ["#092D6B", "#826600", "#871616", "#006538"],
    hues: { en: "#5A7896", fr: "#96674F", es: "#8A6D28", de: "#5C7757", it: "#886B88" },
    code: "#FFFFFF",
    wash: "rgba(59, 47, 30, 0.12)",
    washSoft: "rgba(59, 47, 30, 0.06)",
    sel: "rgba(59, 47, 30, 0.15)",
  },
};

const LEVELS = [
  { key: "unknown", label: "Unknown", color: "var(--lv0)" },
  { key: "recognized", label: "Recognized", color: "var(--lv1)" },
  { key: "familiar", label: "Familiar", color: "var(--lv2)" },
  { key: "learned", label: "Learned", color: "var(--lv3)" },
  { key: "known", label: "Known", color: "var(--ink)" },
];

/* ------------------------------------------------------------ sample records */

const BOOKS = [
  {
    id: "mousquetaires", title: "Les Trois Mousquetaires", author: "Alexandre Dumas",
    lang: "fr", status: "progress", percent: 4, chapter: "I",
    snippet: "Le premier lundi du mois d’avril 1625, le bourg de Meung, où naquit l’auteur du Roman de la Rose, semblait être dans une révolution aussi entière que si les huguenots en fussent venus faire une seconde Rochelle.",
  },
  {
    id: "sherlock", title: "The Adventures of Sherlock Holmes", author: "Arthur Conan Doyle",
    lang: "en", status: "progress", percent: 62, chapter: "III",
  },
  {
    id: "quijote", title: "Don Quijote de la Mancha", author: "Miguel de Cervantes",
    lang: "es", status: "finished", percent: 100,
  },
  {
    id: "pinocchio", title: "Le avventure di Pinocchio", author: "Carlo Collodi",
    lang: "it", status: "unread", percent: 0,
  },
  {
    id: "mann", title: "Der Mann am Fluss", author: "Lekto", lang: "de",
    status: "unread", percent: 0, sample: true,
  },
];

const PAGE_TEXT = [
  "Le premier lundi du mois d’avril 1625, le bourg de Meung, où naquit l’auteur du Roman de la Rose, semblait être dans une révolution aussi entière que si les huguenots en fussent venus faire une seconde Rochelle.",
  "Plusieurs bourgeois, en voyant les femmes se sauver du côté de la Grand-Rue, et les enfants crier sur le seuil des portes, s’empressaient de revêtir leur cuirasse et, après avoir assuré leur mousquet, se dirigeaient vers l’auberge du Franc-Meunier, devant laquelle s’amoncelait déjà une foule bruyante et curieuse.",
];

const WORDS = {
  bourg: {
    word: "bourg", level: 0, pos: "noun", ipa: "[buʁ]",
    senses: [{ definition: "A small town, especially one of the older market towns of France.", translation: "small town" }],
  },
  bourgeois: {
    word: "bourgeois", level: 1, pos: "noun", ipa: "[buʁ.ʒwa]",
    senses: [{ definition: "A member of the town middle class; a townsman.", translation: "burgher, townsman" }],
  },
  semblait: {
    word: "semblait", lemma: "sembler", level: 2, pos: "verb", ipa: "[sɑ̃.ble]",
    senses: [{ definition: "To appear, to give the impression of being.", translation: "to seem, to appear" }],
  },
  révolution: {
    word: "révolution", level: 0, pos: "noun", ipa: "[ʁe.vɔ.ly.sjɔ̃]",
    senses: [
      { definition: "A profound change in a political or social order.", translation: "revolution" },
      { definition: "Astronomy: the movement of a body around another.", translation: "orbit, revolution" },
    ],
  },
  huguenots: {
    word: "huguenots", lemma: "huguenot", level: 0, pos: "noun", ipa: "[yɡ.no]",
    senses: [{ definition: "A French Protestant of the 16th and 17th centuries.", translation: "Huguenot" }],
  },
  seconde: {
    word: "seconde", level: 3, pos: "adjective · feminine", ipa: "[sə.ɡɔ̃d]",
    senses: [{ definition: "That which comes after the first.", translation: "second" }],
  },
  Rochelle: {
    word: "Rochelle", level: 3, pos: "proper noun", ipa: "[ʁɔ.ʃɛl]",
    senses: [{ definition: "A port city on the Atlantic coast of France, capital of the Huguenots in 1625.", translation: "La Rochelle" }],
  },
  seuil: {
    word: "seuil", level: 2, pos: "noun", ipa: "[sœj]",
    senses: [{ definition: "The strip of floor at the bottom of a doorway; a threshold.", translation: "threshold, doorstep" }],
  },
  "s’empressaient": {
    word: "s’empressaient", lemma: "s’empresser", level: 0, pos: "verb · reflexive", ipa: "[sɑ̃.pʁɛ.se]",
    senses: [{ definition: "To hurry eagerly to do something; to be zealous about it.", translation: "to rush, to hurry" }],
  },
  cuirasse: {
    word: "cuirasse", level: 1, pos: "noun", ipa: "[kɥi.ʁas]",
    senses: [{ definition: "Armour covering the chest and the back.", translation: "cuirass, breastplate" }],
  },
  mousquet: {
    word: "mousquet", level: 0, pos: "noun", ipa: "[mus.kɛ]",
    senses: [{ definition: "A heavy matchlock gun carried by infantry in the 16th and 17th centuries.", translation: "musket" }],
  },
  auberge: {
    word: "auberge", level: 2, pos: "noun", ipa: "[o.bɛʁʒ]",
    senses: [{ definition: "A country inn where travellers eat and sleep.", translation: "inn" }],
  },
  "s’amoncelait": {
    word: "s’amoncelait", lemma: "s’amonceler", level: 1, pos: "verb · reflexive", ipa: "[sa.mɔ̃.sle]",
    senses: [{ definition: "To gather into a heap; to pile up.", translation: "to pile up, to crowd" }],
  },
  foule: {
    word: "foule", level: 3, pos: "noun", ipa: "[ful]",
    senses: [{ definition: "A great number of people in one place.", translation: "crowd, throng" }],
  },
  curieuse: {
    word: "curieuse", level: 4, pos: "adjective · feminine", ipa: "[ky.ʁjøz]",
    senses: [{ definition: "Eager to know things; also, odd, worth noticing.", translation: "curious" }],
  },
  woman: {
    word: "woman", level: 1, pos: "noun", ipa: "[ˈwʊmən]",
    senses: [{ definition: "An adult female human being.", translation: "a female adult" }],
  },
  seldom: {
    word: "seldom", level: 3, pos: "adverb", ipa: "[ˈsɛldəm]",
    senses: [{ definition: "On few occasions; rarely.", translation: "rarely, not often" }],
  },
  mention: {
    word: "mention", level: 2, pos: "verb", ipa: "[ˈmɛnʃən]",
    senses: [{ definition: "To refer to something briefly in speech or writing.", translation: "to refer to" }],
  },
  akin: {
    word: "akin", level: 0, pos: "adjective", ipa: "[əˈkɪn]",
    senses: [{ definition: "Of the same kind; similar in nature.", translation: "similar, of the same kind" }],
  },
  lugar: {
    word: "lugar", level: 2, pos: "noun · masculine", ipa: "[luˈɣaɾ]",
    senses: [{ definition: "A place, a spot, a location.", translation: "place" }],
  },
  hidalgo: {
    word: "hidalgo", level: 0, pos: "noun · masculine", ipa: "[iˈðalɣo]",
    senses: [{ definition: "A minor Spanish nobleman, a gentleman by birth.", translation: "hidalgo, minor noble" }],
  },
  adarga: {
    word: "adarga", level: 0, pos: "noun · feminine", ipa: "[aˈðaɾɣa]",
    senses: [{ definition: "A heart-shaped shield covered in leather, carried on the arm.", translation: "leather shield" }],
  },
  rocín: {
    word: "rocín", level: 1, pos: "noun · masculine", ipa: "[roˈθin]",
    senses: [{ definition: "A thin, worn-out horse.", translation: "nag, old horse" }],
  },
  volta: {
    word: "volta", level: 3, pos: "noun · feminine", ipa: "[ˈvɔlta]",
    senses: [
      { definition: "A time, an occasion, as in “one day”.", translation: "time, occasion" },
      { definition: "A turn, a rotation.", translation: "turn" },
    ],
  },
  diranno: {
    word: "diranno", lemma: "dire", level: 1, pos: "verb · third person plural", ipa: "[diˈranno]",
    senses: [{ definition: "They will say: future of “dire”, to say.", translation: "they will say" }],
  },
  lettori: {
    word: "lettori", lemma: "lettore", level: 2, pos: "noun · masculine plural", ipa: "[letˈtoːri]",
    senses: [{ definition: "Readers, people who read.", translation: "readers" }],
  },
  legno: {
    word: "legno", level: 1, pos: "noun · masculine", ipa: "[ˈleɲɲo]",
    senses: [{ definition: "Wood, timber, the material from trees.", translation: "wood" }],
  },
  Fluss: {
    word: "Fluss", level: 1, pos: "noun · masculine", ipa: "[flʊs]",
    senses: [{ definition: "A river: a large natural stream of water flowing to the sea.", translation: "river" }],
  },
  Himmel: {
    word: "Himmel", level: 2, pos: "noun · masculine", ipa: "[ˈhɪml̩]",
    senses: [{ definition: "The sky above; also, in religious use, heaven.", translation: "sky, heaven" }],
  },
  Katze: {
    word: "Katze", level: 3, pos: "noun · feminine", ipa: "[ˈkatsə]",
    senses: [{ definition: "A small domesticated feline.", translation: "cat" }],
  },
  Stuhl: {
    word: "Stuhl", level: 0, pos: "noun · masculine", ipa: "[ʃtuːl]",
    senses: [{ definition: "A seat for one person, with a back and no arms.", translation: "chair" }],
  },
};

const VOCAB_SEED = [
  { id: "bourg", level: 0, translation: "small town", sentence: "le bourg de Meung…" },
  { id: "mousquet", level: 0, translation: "musket", sentence: "après avoir assuré leur mousquet" },
  { id: "cuirasse", level: 1, translation: "cuirass, breastplate", sentence: "de revêtir leur cuirasse" },
  { id: "auberge", level: 2, translation: "inn", sentence: "vers l’auberge du Franc-Meunier" },
  { id: "foule", level: 3, translation: "crowd, throng", sentence: "une foule bruyante et curieuse" },
].map((v) => ({ ...v, book: "Les Trois Mousquetaires", seen: "today" }));

const CHAPTERS = ["I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"];

const EXCERPTS = {
  mousquetaires: PAGE_TEXT,
  sherlock: [
    "To Sherlock Holmes she is always the woman. I have seldom heard him mention her under any other name. In his eyes she eclipses and predominates the whole of her sex. It was not that he felt any emotion akin to love for Irene Adler.",
    "He was, I take it, the most perfect reasoning and observing machine that the world has seen; but, as a lover, he would have placed himself in a false position.",
  ],
  quijote: [
    "En un lugar de la Mancha, de cuyo nombre no quiero acordarme, no ha mucho tiempo que vivía un hidalgo de los de lanza en astillero, adarga antigua, rocín flaco y galgo corredor.",
  ],
  pinocchio: [
    "C’era una volta… — Un re! — diranno subito i miei piccoli lettori. No, ragazzi, avete sbagliato. C’era una volta un pezzo di legno.",
  ],
  mann: [
    "Der Mann wohnt in einem kleinen Haus am Fluss. Am Morgen ist der Himmel blau und der Fluss kalt. Der Mond ist noch groß über dem Tal, und auf dem Stuhl sitzt eine Katze.",
    "Im Keller ist eine Tasche mit Kartoffeln, Butter und Reis. Auf dem Balkon liegt eine warme Decke. Im Garten schläft eine Schlange.",
  ],
};
/* --------------------------------------------------------------- primitives */

const REDUCED_BY_OS = typeof window !== "undefined"
  && window.matchMedia
  && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

function haptic(ms = 8) {
  try {
    if (navigator.vibrate) navigator.vibrate(ms);
  } catch (error) {
    /* no haptics on this device */
  }
}

const ICONS = {
  "book-open": (<><path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z" /><path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z" /></>),
  bookmark: <path d="m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2Z" />,
  settings: (<><path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z" /><circle cx="12" cy="12" r="3" /></>),
  search: (<><circle cx="11" cy="11" r="8" /><path d="m21 21-4.3-4.3" /></>),
  "arrow-left": (<><path d="m12 19-7-7 7-7" /><path d="M19 12H5" /></>),
  "volume-2": (<><path d="M11 5 6 9H2v6h4l5 4V5Z" /><path d="M15.54 8.46a5 5 0 0 1 0 7.07" /><path d="M19.07 4.93a10 10 0 0 1 0 14.14" /></>),
  x: (<><path d="M18 6 6 18" /><path d="m6 6 12 12" /></>),
  trash: (<><path d="M3 6h18" /><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" /><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" /></>),
  "chevron-left": <path d="m15 18-6-6 6-6" />,
  "chevron-right": <path d="m9 18 6-6-6-6" />,
  check: <path d="M20 6 9 17l-5-5" />,
  info: (<><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></>),
};

function Icon({ name, size = 24, className = "", style }) {
  return (
    <svg
      className={"icon " + className}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      style={style}
    >
      {ICONS[name]}
    </svg>
  );
}

/** One pressable primitive: ink wash from the finger, press-in, spring release. */
function Pressable({
  as: Tag = "button", className = "", style, children, onClick,
  ripple = true, lift = false, onInk = false, hapticMs = 0, disabled = false,
  label, ...rest
}) {
  const ref = useRef(null);
  const seq = useRef(0);
  const timers = useRef([]);
  const [ripples, setRipples] = useState([]);
  const [pressed, setPressed] = useState(false);

  useEffect(() => () => timers.current.forEach(clearTimeout), []);

  const spawn = useCallback((clientX, clientY) => {
    const node = ref.current;
    if (!node || !ripple) return;
    const rect = node.getBoundingClientRect();
    const x = clientX - rect.left;
    const y = clientY - rect.top;
    const radius = Math.hypot(Math.max(x, rect.width - x), Math.max(y, rect.height - y));
    const id = ++seq.current;
    setRipples((current) => [...current, { id, x, y, radius }]);
    const timer = setTimeout(() => {
      setRipples((current) => current.filter((item) => item.id !== id));
    }, 560);
    timers.current.push(timer);
  }, [ripple]);

  const props = {
    ref,
    type: Tag === "button" ? "button" : undefined,
    className: "pressable" + (lift ? " liftable" : "") + (onInk ? " on-ink" : "")
      + (pressed ? " is-pressed" : "") + (className ? " " + className : ""),
    style,
    disabled: Tag === "button" ? disabled : undefined,
    "aria-disabled": Tag !== "button" && disabled ? true : undefined,
    "aria-label": label,
    tabIndex: Tag === "button" && disabled ? -1 : rest.tabIndex,
    onPointerDown: (event) => {
      if (disabled) return;
      setPressed(true);
      spawn(event.clientX, event.clientY);
      if (hapticMs) haptic(hapticMs);
    },
    onPointerUp: () => setPressed(false),
    onPointerLeave: () => setPressed(false),
    onPointerCancel: () => setPressed(false),
    onClick: (event) => {
      if (disabled) return;
      if (event.detail === 0 && ref.current) {
        const rect = ref.current.getBoundingClientRect();
        spawn(rect.left + rect.width / 2, rect.top + rect.height / 2);
      }
      if (onClick) onClick(event);
    },
    ...rest,
  };

  return (
    <Tag {...props}>
      <span className="ink-layer" aria-hidden="true">
        {ripples.map((item) => (
          <span
            key={item.id}
            className="ink"
            style={{
              left: item.x - item.radius,
              top: item.y - item.radius,
              width: item.radius * 2,
              height: item.radius * 2,
            }}
          />
        ))}
      </span>
      {children}
    </Tag>
  );
}

function useSheetTransition(open, exitMs = 240) {
  const [mounted, setMounted] = useState(open);
  const [active, setActive] = useState(false);

  useEffect(() => {
    let frame = 0;
    let timer = 0;
    if (open) {
      setMounted(true);
      frame = requestAnimationFrame(() => {
        frame = requestAnimationFrame(() => setActive(true));
      });
    } else {
      setActive(false);
      timer = setTimeout(() => setMounted(false), exitMs);
    }
    return () => {
      cancelAnimationFrame(frame);
      clearTimeout(timer);
    };
  }, [open, exitMs]);

  return { mounted, active };
}

/**
 * Android scroll code: the header rule lifts the moment content moves under it.
 * One capture listener covers every screen, so the rule cannot drift screen by screen.
 */
const SCROLLERS = ".section-scroll, .reader-page";

function useScrollEdge(threshold = 2) {
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = (event) => {
      const node = event.target;
      if (!node || node.nodeType !== 1 || !node.matches || !node.matches(SCROLLERS)) return;
      const next = node.scrollTop > threshold;
      setScrolled((current) => (current === next ? current : next));
    };
    document.addEventListener("scroll", onScroll, true);
    return () => document.removeEventListener("scroll", onScroll, true);
  }, [threshold]);

  // A screen change can land on content already scrolled, or back at rest.
  const sync = useCallback((root) => {
    if (!root) return;
    const active = root.querySelector(".section-slot.is-active " + SCROLLERS) || root.querySelector(SCROLLERS);
    setScrolled(Boolean(active && active.scrollTop > threshold));
  }, [threshold]);

  return [scrolled, sync];
}

/** Keeps a layer that is only visually behind something out of the tab order. */
function useInert(ref, active) {
  useEffect(() => {
    const node = ref.current;
    if (!node) return;
    if (active) node.setAttribute("inert", "");
    else node.removeAttribute("inert");
  }, [active]);
}

function Sheet({ open, onClose, label, children, maxHeight = 516, footer = null }) {
  const { mounted, active } = useSheetTransition(open);
  const panelRef = useRef(null);
  const restoreTo = useRef(null);
  const [dragY, setDragY] = useState(0);
  const [dragging, setDragging] = useState(false);
  const drag = useRef({ active: false, startY: 0, lastY: 0, time: 0, velocity: 0 });

  useEffect(() => {
    if (!open) return undefined;
    restoreTo.current = document.activeElement;
    const timer = setTimeout(() => panelRef.current && panelRef.current.focus(), 60);
    const onKey = (event) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        onClose();
      }
      if (event.key !== "Tab" || !panelRef.current) return;
      const nodes = panelRef.current.querySelectorAll(
        'button:not([disabled]), [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
      );
      if (!nodes.length) return;
      const first = nodes[0];
      const last = nodes[nodes.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };
    document.addEventListener("keydown", onKey);
    return () => {
      clearTimeout(timer);
      document.removeEventListener("keydown", onKey);
      if (restoreTo.current && restoreTo.current.focus) restoreTo.current.focus();
    };
  }, [open, onClose]);

  if (!mounted) return null;

  const onPointerDown = (event) => {
    drag.current = { active: true, startY: event.clientY, lastY: event.clientY, time: Date.now(), velocity: 0 };
    setDragging(true);
    event.currentTarget.setPointerCapture(event.pointerId);
  };
  const onPointerMove = (event) => {
    if (!drag.current.active) return;
    const delta = Math.max(0, event.clientY - drag.current.startY);
    const now = Date.now();
    const elapsed = Math.max(1, now - drag.current.time);
    drag.current.velocity = (event.clientY - drag.current.lastY) / elapsed;
    drag.current.lastY = event.clientY;
    drag.current.time = now;
    setDragY(delta);
  };
  const onPointerUp = () => {
    if (!drag.current.active) return;
    const fast = drag.current.velocity > 0.65;
    drag.current.active = false;
    setDragging(false);
    if (dragY > 92 || (fast && dragY > 24)) {
      setDragY(0);
      onClose();
    } else {
      setDragY(0);
    }
  };

  return (
    <div className="sheet-root">
      <button
        type="button"
        className={"scrim" + (active ? " is-on" : "")}
        aria-label={"Close " + label}
        tabIndex={-1}
        onClick={onClose}
      />
      <div
        className={"sheet" + (active ? " is-on" : "") + (dragging ? " is-dragging" : "")}
        style={{
          maxHeight,
          transform: active ? "translateY(" + dragY + "px)" : undefined,
          transition: drag.current.active ? "none" : undefined,
        }}
        role="dialog"
        aria-modal="true"
        aria-label={label}
        ref={panelRef}
        tabIndex={-1}
      >
        <div
          className="sheet-grip"
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={onPointerUp}
          onPointerCancel={onPointerUp}
        >
          <span className="grip-bar" aria-hidden="true" />
        </div>
        <div className="sheet-body">{children}</div>
        {footer ? <div className="sheet-footer">{footer}</div> : null}
      </div>
    </div>
  );
}

/* --------------------------------------------------------------- app pieces */

function themeStyle(theme) {
  const style = {
    "--paper": theme.paper,
    "--surface": theme.surface,
    "--ink": theme.ink,
    "--muted": theme.muted,
    "--rule": theme.rule,
    "--red": theme.red,
    "--wash": theme.wash,
    "--wash-soft": theme.washSoft,
    "--sel": theme.sel,
    "--vignette-code": theme.code,
    "--hue-en": theme.hues.en,
    "--hue-fr": theme.hues.fr,
    "--hue-es": theme.hues.es,
    "--hue-de": theme.hues.de,
    "--hue-it": theme.hues.it,
    "--lv0": theme.levels[0],
    "--lv1": theme.levels[1],
    "--lv2": theme.levels[2],
    "--lv3": theme.levels[3],
  };
  return style;
}

function StatusBar() {
  return (
    <div className="status-bar" aria-hidden="true">
      <span className="status-time">9:41</span>
      <span className="status-icons">
        <svg width="14" height="12" viewBox="0 0 14 12" fill="none" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round">
          <path d="M1 9v2M5 6v5M9 3.5v7.5M13 1v10" />
        </svg>
        <svg width="15" height="12" viewBox="0 0 16 12" fill="none" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round">
          <path d="M1.5 4.5a10 10 0 0 1 13 0M4 7a6.5 6.5 0 0 1 8 0" />
          <circle cx="8" cy="10" r="0.9" fill="currentColor" stroke="none" />
        </svg>
        <svg width="22" height="12" viewBox="0 0 24 12" fill="none">
          <rect x="0.7" y="0.7" width="19" height="10.6" rx="3" stroke="currentColor" strokeWidth="1.4" opacity="0.6" />
          <rect x="2.4" y="2.4" width="13" height="7.2" rx="1.6" fill="currentColor" />
          <path d="M22 4.2v3.6" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" opacity="0.6" />
        </svg>
      </span>
    </div>
  );
}

function GestureBar() {
  return (
    <div className="gesture-bar" aria-hidden="true">
      <span />
    </div>
  );
}

function Plate({ book, size = "card" }) {
  return (
    <span className={"plate plate-" + size} style={{ background: "var(--hue-" + book.lang + ")" }}>
      <span className="plate-code">{book.lang}</span>
    </span>
  );
}

function statusLine(book) {
  if (book.status === "finished") return "Finished";
  if (book.status === "unread") return book.sample ? "Sample · not started" : "Not started";
  return book.percent + " %";
}

function ProgressRule({ percent }) {
  return (
    <span className="rule" aria-hidden="true">
      <span className="rule-fill" style={{ width: percent + "%" }} />
    </span>
  );
}

/* ------------------------------------------------------------------ library */

function BookCard({ book, index, onOpen }) {
  const meta = [book.author, statusLine(book)].filter(Boolean).join(" · ");
  return (
    <Pressable
      className="book-card"
      lift
      onClick={() => onOpen(book)}
      label={"Open " + book.title + ", " + meta}
      style={{ animationDelay: Math.min(index, 9) * 45 + "ms" }}
    >
      <Plate book={book} />
      <span className="book-card-body">
        <span className="book-card-title">
          {book.title}
          {book.sample ? <span className="sample-mark">Sample</span> : null}
        </span>
        <span className="book-card-meta">
          {meta}
          {book.status === "finished" ? <Icon name="check" size={14} className="meta-check" /> : null}
        </span>
        {book.status === "progress" ? <ProgressRule percent={book.percent} /> : null}
      </span>
      <Icon name="chevron-right" size={18} className="row-chevron" />
    </Pressable>
  );
}

function BookRow({ book, index, onOpen }) {
  const meta = [book.author, statusLine(book)].filter(Boolean).join(" · ");
  return (
    <Pressable
      className="book-row"
      onClick={() => onOpen(book)}
      label={"Open " + book.title + ", " + meta}
      style={{ animationDelay: Math.min(index, 9) * 45 + "ms" }}
    >
      <Plate book={book} size="row" />
      <span className="book-card-body">
        <span className="book-card-title">
          {book.title}
          {book.sample ? <span className="sample-mark">Sample</span> : null}
        </span>
        <span className="book-card-meta">
          {meta}
          {book.status === "finished" ? <Icon name="check" size={14} className="meta-check" /> : null}
        </span>
        {book.status === "progress" ? <ProgressRule percent={book.percent} /> : null}
      </span>
    </Pressable>
  );
}

function ResumeCard({ book, onOpen }) {
  return (
    <section className="resume-card" aria-label="Resume reading">
      <div className="resume-top">
        <Pressable className="resume-cover" onClick={() => onOpen(book)} label={"Open " + book.title}>
          <Plate book={book} size="hero" />
        </Pressable>
        <div className="resume-col">
          <Pressable className="resume-open" onClick={() => onOpen(book)} label={"Open " + book.title}>
            <span className="resume-title">{book.title}</span>
            <span className="resume-author">{book.author}</span>
            <span className="resume-position">Chapter {book.chapter} · {book.percent} %</span>
            <ProgressRule percent={book.percent} />
          </Pressable>
          <Pressable className="btn-filled resume-btn" onClick={() => onOpen(book)} onInk hapticMs={10}>
            Resume
          </Pressable>
        </div>
      </div>
      <span className="resume-rule" aria-hidden="true" />
      <p className="resume-snippet">{book.snippet}</p>
    </section>
  );
}

function FilterChip({ label, selected, disabled, onClick, dot }) {
  return (
    <span className="chip-slot">
      <Pressable
        className={"chip" + (selected ? " is-on" : "")}
        onClick={onClick}
        disabled={disabled}
        role="checkbox"
        aria-checked={selected}
        onInk={selected}
      >
        {dot ? <span className="chip-dot" style={{ background: dot }} aria-hidden="true" /> : null}
        {label}
      </Pressable>
    </span>
  );
}

function SearchField({ value, onChange, placeholder = "Search" }) {
  const inputRef = useRef(null);
  return (
    <div className="search-field">
      <Icon name="search" size={18} className="search-icon" />
      <input
        ref={inputRef}
        className="search-input"
        type="text"
        value={value}
        placeholder={placeholder}
        aria-label={placeholder}
        onChange={(event) => onChange(event.target.value)}
      />
      {value ? (
        <Pressable className="search-clear" onClick={() => { onChange(""); if (inputRef.current) inputRef.current.focus(); }} label="Clear search">
          <Icon name="x" size={16} />
        </Pressable>
      ) : null}
    </div>
  );
}

const FILTERS = [
  { key: "unread", label: "Unread" },
  { key: "progress", label: "In progress" },
  { key: "finished", label: "Finished" },
];

function LibraryScreen({ state, actions }) {
  const { query, filters, shelf, books } = state;
  const [importOpen, setImportOpen] = useState(false);

  const visible = books.filter((book) => {
    if (filters.indexOf(book.status) === -1) return false;
    if (!query.trim()) return true;
    return book.title.toLowerCase().indexOf(query.trim().toLowerCase()) !== -1;
  });

  const resume = !query.trim() && filters.indexOf("progress") !== -1
    ? books.find((book) => book.id === "mousquetaires" && book.status === "progress")
    : null;
  const leading = visible.filter((book) => book.status === "progress" && (!resume || book.id !== resume.id));
  const rest = visible.filter((book) => book.status !== "progress");
  const showHeadings = Boolean(resume || leading.length) && rest.length > 0;

  const toggleFilter = (key) => {
    const isOn = filters.indexOf(key) !== -1;
    const next = isOn ? filters.filter((item) => item !== key) : [...filters, key];
    if (next.length === 0) return;
    actions.setFilters(next);
  };

  return (
    <div className="section">
      <header className="screen-head">
        <div className="screen-head-row">
          <h1 className="screen-title" tabIndex={-1}>Library</h1>
          <Pressable className="text-action" onClick={() => setImportOpen(true)}>Import</Pressable>
        </div>
        <SearchField value={query} onChange={actions.setQuery} />
        <div className="chip-row" role="group" aria-label="Filter the shelf">
          {FILTERS.map((filter) => (
            <FilterChip
              key={filter.key}
              label={filter.label}
              selected={filters.indexOf(filter.key) !== -1}
              disabled={filters.length === 1 && filters.indexOf(filter.key) !== -1}
              onClick={() => toggleFilter(filter.key)}
            />
          ))}
        </div>
      </header>

      <div className="section-scroll">
        {resume ? <ResumeCard book={resume} onOpen={actions.openBook} /> : null}

        {leading.length ? <h2 className="group-title">In progress</h2> : null}
        {leading.map((book, index) => (
          <ShelfItem key={book.id} book={book} index={index} shelf={shelf} onOpen={actions.openBook} />
        ))}

        {showHeadings ? <h2 className="group-title">Other books</h2> : null}
        {rest.map((book, index) => (
          <ShelfItem key={book.id} book={book} index={index + leading.length} shelf={shelf} onOpen={actions.openBook} />
        ))}

        {visible.length === 0 ? (
          <div className="empty-block">
            <p className="empty-title">No books match “{query.trim()}”.</p>
            <p className="empty-body">The search covers titles only, inside the books your filters keep.</p>
            <Pressable className="text-action" onClick={() => actions.setQuery("")}>Clear search</Pressable>
          </div>
        ) : null}

        <p className="shelf-footnote">
          Sample library · texts in the public domain · vocabulary and dictionary entries are illustrative.
        </p>
      </div>

      <Sheet open={importOpen} onClose={() => setImportOpen(false)} label="Import a book" maxHeight={340}>
        <h2 className="sheet-title">Import</h2>
        <p className="sheet-text">
          EPUB and TXT are read on the device. The system file picker belongs to Android, so this
          preview has no file to hand it.
        </p>
        <div className="sheet-actions">
          <Pressable className="btn-filled" onClick={() => setImportOpen(false)} onInk hapticMs={10}>Close</Pressable>
        </div>
      </Sheet>
    </div>
  );
}

function ShelfItem({ book, index, shelf, onOpen }) {
  return shelf === "rows"
    ? <BookRow book={book} index={index} onOpen={onOpen} />
    : <BookCard book={book} index={index} onOpen={onOpen} />;
}

/* ---------------------------------------------------------------------- nav */

const SECTIONS = [
  { key: "library", label: "Library", icon: "book-open" },
  { key: "vocabulary", label: "Vocabulary", icon: "bookmark" },
  { key: "settings", label: "Settings", icon: "settings" },
];

function BottomNav({ current, onSelect }) {
  const index = SECTIONS.findIndex((section) => section.key === current);
  return (
    <nav className="bottom-nav" aria-label="Sections">
      <span className="nav-track" aria-hidden="true">
        <span className="nav-pill" style={{ transform: "translateX(" + index * 100 + "%)" }}>
          <i />
        </span>
      </span>
      {SECTIONS.map((section) => {
        const isCurrent = section.key === current;
        return (
          <Pressable
            key={section.key}
            className={"nav-item" + (isCurrent ? " is-current" : "")}
            onClick={() => onSelect(section.key)}
            hapticMs={6}
            label={section.label}
            aria-current={isCurrent ? "page" : undefined}
          >
            <Icon name={section.icon} size={22} className="nav-icon" />
            <span className="nav-label">{section.label}</span>
          </Pressable>
        );
      })}
    </nav>
  );
}

/* -------------------------------------------------------------------- stage */

const THEME_OPTIONS = [
  { key: "light", label: "Light" },
  { key: "dark", label: "Dark" },
  { key: "sepia", label: "Sepia" },
  { key: "system", label: "System" },
];

function StageChip({ label, active, onClick }) {
  return (
    <Pressable className={"stage-chip" + (active ? " is-on" : "")} onClick={onClick} aria-pressed={active}>
      {label}
    </Pressable>
  );
}

function Stage({ children, controls, fit }) {
  return (
    <div className="stage">
      <div className="stage-controls">{controls}</div>
      <div className="device-slot" style={{ width: 436 * fit, height: 916 * fit }}>
        <div className="device" style={{ transform: "scale(" + fit + ")" }}>
          <div className="device-body">{children}</div>
        </div>
      </div>
      <MotionLedger />
    </div>
  );
}

/* ------------------------------------------------------------------- shell */

const SECTION_LABELS = { library: "Library", vocabulary: "Vocabulary", settings: "Settings" };

function App() {
  const [themeKey, setThemeKey] = useState(TWEAK_DEFAULTS.theme);
  const [motion, setMotion] = useState(REDUCED_BY_OS ? "reduced" : TWEAK_DEFAULTS.motion);
  const [shelf, setShelf] = useState(TWEAK_DEFAULTS.shelf);
  const [section, setSection] = useState("library");
  const [query, setQuery] = useState("");
  const [filters, setFilters] = useState(["unread", "progress", "finished"]);
  const [books, setBooks] = useState(BOOKS);
  const [words, setWords] = useState(WORDS);
  const [vocab, setVocab] = useState(VOCAB_SEED);
  const [pushed, setPushed] = useState(null);
  const [pushActive, setPushActive] = useState(false);
  const [announcement, setAnnouncement] = useState({ text: "", nonce: 0 });
  const [systemDark, setSystemDark] = useState(false);
  const [fit, setFit] = useState(0.9);
  const baseRef = useRef(null);
  const pushRef = useRef(null);
  const returnFocus = useRef(null);
  const pressedEl = useRef(null);

  // Touch does not always leave focus on the row: remember what the finger went down on,
  // so a pushed screen can hand focus back to it.
  useEffect(() => {
    const onDown = (event) => {
      pressedEl.current = event.target instanceof Element ? event.target.closest(".pressable") : null;
    };
    document.addEventListener("pointerdown", onDown, true);
    return () => document.removeEventListener("pointerdown", onDown, true);
  }, []);

  // Screen readers get one polite message at a time; the nonce re-announces repeated text.
  const announce = useCallback((text) => {
    if (!text) return;
    setAnnouncement((current) => ({ text, nonce: current.nonce + 1 }));
  }, []);

  useInert(baseRef, Boolean(pushed));

  const [scrollEdge, syncScrollEdge] = useScrollEdge();

  // The header rule re-reads the edge whenever the visible screen changes.
  useEffect(() => {
    syncScrollEdge(pushed ? pushRef.current : baseRef.current);
  }, [section, pushed, syncScrollEdge]);

  useEffect(() => {
    const media = window.matchMedia("(prefers-color-scheme: dark)");
    setSystemDark(media.matches);
    const listener = (event) => setSystemDark(event.matches);
    if (media.addEventListener) media.addEventListener("change", listener);
    return () => {
      if (media.removeEventListener) media.removeEventListener("change", listener);
    };
  }, []);

  useEffect(() => {
    const calc = () => {
      const heightFit = (window.innerHeight - 72) / 916;
      const widthFit = (window.innerWidth - 96) / 436;
      setFit(Math.max(0.52, Math.min(1, heightFit, widthFit)));
    };
    calc();
    window.addEventListener("resize", calc);
    return () => window.removeEventListener("resize", calc);
  }, []);

  const resolved = themeKey === "system" ? (systemDark ? "dark" : "light") : themeKey;
  const theme = THEMES[resolved];
  const themeLabel = themeKey === "system" ? "System" : themeKey.charAt(0).toUpperCase() + themeKey.slice(1);

  const push = useCallback((screen) => {
    const active = document.activeElement;
    returnFocus.current = active && active !== document.body ? active : pressedEl.current;
    setPushed(screen);
    requestAnimationFrame(() => requestAnimationFrame(() => setPushActive(true)));
  }, []);

  const pop = useCallback(() => {
    setPushActive(false);
    setTimeout(() => setPushed(null), 300);
  }, []);

  // A pushed screen takes the focus with it; closing hands it back to the row that opened it.
  const hadPush = useRef(false);
  useEffect(() => {
    if (pushed) {
      hadPush.current = true;
      announce(pushed.label);
      const target = pushRef.current && (
        pushRef.current.querySelector("[data-autofocus]") ||
        pushRef.current.querySelector("button:not([disabled]), [href], input, select, textarea, [tabindex]:not([tabindex='-1'])")
      );
      if (target) target.focus({ preventScroll: true });
      return;
    }
    // First paint is not a return: leave focus at the start of the document.
    if (!hadPush.current) return;
    hadPush.current = false;
    const node = returnFocus.current;
    returnFocus.current = null;
    if (node && document.contains(node) && node.focus) {
      node.focus({ preventScroll: true });
      return;
    }
    // The row that opened the screen may be gone (a book just marked finished):
    // land on the active section's title instead of stranding focus.
    const title = baseRef.current && baseRef.current.querySelector(".section-slot.is-active .screen-title");
    if (title) title.focus({ preventScroll: true });
  }, [pushed, announce]);

  const openBook = useCallback((book) => {
    push({ name: "reader", bookId: book.id, label: "Reading " + book.title });
  }, [push]);

  const selectSection = useCallback((key) => {
    if (key === section && pushed) {
      pop();
      return;
    }
    setSection(key);
    announce(SECTION_LABELS[key]);
  }, [section, pushed, pop, announce]);

  const saveLevel = useCallback((wordId, level, bookTitle) => {
    setWords((current) => ({ ...current, [wordId]: { ...current[wordId], level } }));
    setVocab((current) => {
      const entry = current.find((item) => item.id === wordId);
      if (entry) {
        return current.map((item) => (item.id === wordId ? { ...item, level, seen: "just now" } : item));
      }
      const source = WORDS[wordId];
      return [{
        id: wordId,
        level,
        translation: source.senses[0].translation,
        sentence: "",
        book: bookTitle || "Les Trois Mousquetaires",
        seen: "just now",
      }, ...current];
    });
  }, []);

  const finishBook = useCallback((id) => {
    setBooks((current) => current.map((book) => (
      book.id === id ? { ...book, status: "finished", percent: 100, chapter: "II" } : book
    )));
    pop();
  }, [pop]);

  const screenFor = (name, params = {}) => {
    if (name === "reader") {
      const book = books.find((item) => item.id === params.bookId) || books[0];
      return (
        <ReaderScreen
          book={book}
          words={words}
          actions={{ back: pop, saveLevel, finish: finishBook }}
        />
      );
    }
    if (name === "vocabulary") return <div className="section" />;
    if (name === "appearance") {
      return <AppearanceScreen actions={stageActions} themeKey={themeKey} setThemeKey={setThemeKey} />;
    }
    if (name === "vault") return <VaultScreen actions={stageActions} />;
    return <div className="section" />;
  };

  const controls = (
    <>
      <div className="control-group">
        <span className="control-label">App theme</span>
        <div className="control-row">
          {THEME_OPTIONS.map((option) => (
            <StageChip
              key={option.key}
              label={option.label}
              active={themeKey === option.key}
              onClick={() => setThemeKey(option.key)}
            />
          ))}
        </div>
      </div>
      <div className="control-group">
        <span className="control-label">Shelf</span>
        <div className="control-row">
          <StageChip label="Cards" active={shelf === "cards"} onClick={() => setShelf("cards")} />
          <StageChip label="Rows" active={shelf === "rows"} onClick={() => setShelf("rows")} />
        </div>
      </div>
      <div className="control-group">
        <span className="control-label">Motion</span>
        <div className="control-row">
          <StageChip label="Full" active={motion === "full"} onClick={() => setMotion("full")} />
          <StageChip label="Reduced" active={motion === "reduced"} onClick={() => setMotion("reduced")} />
        </div>
      </div>
      <p className="stage-note">
        Tap the word “bourg” in the reader to raise the lookup sheet.
      </p>
    </>
  );

  const stageState = {
    query,
    filters,
    shelf,
    words,
    vocab,
    books,
  };

  const stageActions = {
    setQuery,
    setFilters,
    openBook,
    back: pop,
    saveLevel,
    push,
    pop,
    setSection,
    announce,
  };

  return (
    <div className={"lk" + (motion === "reduced" ? " reduce-motion" : "")} data-motion={motion}>
      <StyleSheet />
      <Stage fit={fit} controls={controls}>
        <div className={"screen" + (scrollEdge ? " is-scrolled" : "")} style={themeStyle(theme)} data-theme={resolved}>
          <StatusBar />
          <div className="sr-only" role="status" aria-live="polite" aria-atomic="true">
            {announcement.text ? <span key={announcement.nonce}>{announcement.text}</span> : null}
          </div>
          <div className="app-area">
            <div ref={baseRef} className={"base-layer" + (pushActive ? " is-pushed" : "")} aria-hidden={pushed ? "true" : undefined}>
              <div className={"section-slot" + (section === "library" ? " is-active" : "")} aria-hidden={section !== "library"}>
                <LibraryScreen state={stageState} actions={stageActions} />
              </div>
              <div className={"section-slot" + (section === "vocabulary" ? " is-active" : "")} aria-hidden={section !== "vocabulary"}>
                <VocabularyScreen state={stageState} actions={stageActions} />
              </div>
              <div className={"section-slot" + (section === "settings" ? " is-active" : "")} aria-hidden={section !== "settings"}>
                <SettingsScreen actions={stageActions} themeLabel={themeLabel} />
              </div>
              <BottomNav current={section} onSelect={selectSection} />
            </div>

            {pushed ? (
              <div ref={pushRef} className={"push-layer" + (pushActive ? " is-open" : "")}>
                {screenFor(pushed.name, pushed)}
              </div>
            ) : null}
          </div>
          <GestureBar />
        </div>
      </Stage>
    </div>
  );
}

/* -------------------------------------------------------------- vocabulary */

const LEVEL_FILTERS = [{ key: "all", label: "All" }].concat(
  LEVELS.map((level, index) => ({ key: String(index), label: level.label }))
);

function LevelDot({ level }) {
  return (
    <span className="level-dot" style={{ background: LEVELS[level].color }} aria-hidden="true" />
  );
}

function VocabularyScreen({ state, actions }) {
  const [query, setQuery] = useState("");
  const [levelFilter, setLevelFilter] = useState("all");
  const [editing, setEditing] = useState(null);
  const [savedAt, setSavedAt] = useState(0);

  const rows = state.vocab.filter((entry) => {
    if (levelFilter !== "all" && Number(levelFilter) !== entry.level) return false;
    const haystack = (entry.id + " " + entry.translation + " " + (WORDS[entry.id] ? WORDS[entry.id].word : "")).toLowerCase();
    return !query.trim() || haystack.indexOf(query.trim().toLowerCase()) !== -1;
  });

  const editor = editing ? state.vocab.find((entry) => entry.id === editing) : null;
  const lastEditor = useRef(null);
  if (editor) lastEditor.current = editor;
  const shown = editor || lastEditor.current;
  const source = shown ? WORDS[shown.id] : null;

  const close = useCallback(() => setEditing(null), []);

  return (
    <div className="section">
      <header className="screen-head">
        <div className="screen-head-row">
          <h1 className="screen-title" tabIndex={-1}>Vocabulary</h1>
          <span className="head-count">{state.vocab.length} words</span>
        </div>
        <SearchField value={query} onChange={setQuery} placeholder="Search your words" />
        <div className="chip-row" role="group" aria-label="Filter by level">
          {LEVEL_FILTERS.map((filter) => (
            <FilterChip
              key={filter.key}
              label={filter.label}
              selected={levelFilter === filter.key}
              onClick={() => setLevelFilter(filter.key)}
              dot={filter.key !== "all" ? LEVELS[Number(filter.key)].color : null}
            />
          ))}
        </div>
      </header>

      <div className="section-scroll">
        {rows.length ? (
          <ul className="vocab-list">
            {rows.map((entry, index) => {
              const entryWord = WORDS[entry.id];
              return (
                <li key={entry.id}>
                  <Pressable
                    className="vocab-row"
                    onClick={() => { setEditing(entry.id); haptic(6); }}
                    label={(entryWord ? entryWord.word : entry.id) + ", " + LEVELS[entry.level].label}
                    style={{ animationDelay: Math.min(index, 9) * 40 + "ms" }}
                  >
                    <span className="vocab-text">
                      <span className="vocab-word">{entryWord ? entryWord.word : entry.id}</span>
                      <span className="vocab-translation">{entry.translation}</span>
                    </span>
                    <span className="vocab-level">
                      <LevelDot level={entry.level} />
                      {LEVELS[entry.level].label}
                    </span>
                  </Pressable>
                </li>
              );
            })}
          </ul>
        ) : (
          <div className="empty-block">
            <p className="empty-title">
              {query.trim() ? "No word matches “" + query.trim() + "”." : "No words at this level yet."}
            </p>
            <p className="empty-body">
              Levels are written from the reader: tap a word, then set its level.
            </p>
            <Pressable
              className="text-action"
              onClick={() => { setQuery(""); setLevelFilter("all"); }}
            >
              Show all words
            </Pressable>
          </div>
        )}
        <p className="shelf-footnote">
          Words arrive here the first time you set a level in the reader, and both screens read
          the same record. Swipe-to-delete is not part of this preview.
        </p>
      </div>

      <Sheet
        open={Boolean(editor)}
        onClose={close}
        label={source ? source.word : "Word"}
        maxHeight={430}
        footer={shown ? (
          <LevelPicker
            level={shown.level}
            savedAt={savedAt}
            onPick={(level) => {
              actions.saveLevel(shown.id, level);
              setSavedAt((value) => value + 1);
              actions.announce(shown.word + ", saved as " + LEVELS[level].label);
              haptic(10);
            }}
          />
        ) : null}
      >
        {source ? (
          <>
            <div className="lookup-head">
              <div>
                <h2 className="lookup-word">
                  {source.word}
                  {source.lemma ? <span className="lookup-lemma">{source.lemma}</span> : null}
                </h2>
                <p className="lookup-pos">{source.pos} · {source.ipa}</p>
              </div>
              <Pressable className="icon-btn" onClick={close} label="Close">
                <Icon name="x" size={20} />
              </Pressable>
            </div>
            <div className="senses">
              <div className="sense">
                <span className="sense-num">1</span>
                <span>
                  <p className="sense-def">{source.senses[0].definition}</p>
                  <p className="sense-tr">→ {source.senses[0].translation}</p>
                </span>
              </div>
            </div>
            <p className="lookup-refs">
              From {shown.book} · seen {shown.seen}. Dictionary data shown here is illustrative.
            </p>
          </>
        ) : null}
      </Sheet>
    </div>
  );
}

/* ------------------------------------------------------------------ settings */

function SettingsRow({ label, value, onClick, disabled, note }) {
  return (
    <Pressable
      className={"settings-row" + (disabled ? " is-disabled" : "")}
      onClick={onClick}
      disabled={disabled}
      label={label + (value ? ", " + value : "")}
    >
      <span className="settings-label">{label}</span>
      <span className="settings-value">
        {value}
        {note ? <span className="preview-tag">{note}</span> : null}
        {disabled ? null : <Icon name="chevron-right" size={16} className="settings-chevron" />}
      </span>
    </Pressable>
  );
}

function SettingsScreen({ actions, themeLabel }) {
  return (
    <div className="section">
      <header className="screen-head">
        <div className="screen-head-row">
          <h1 className="screen-title" tabIndex={-1}>Settings</h1>
        </div>
      </header>
      <div className="section-scroll">
        <h2 className="group-title">Reading</h2>
        <div className="settings-group">
          <SettingsRow label="Appearance" value={themeLabel} onClick={() => actions.push({ name: "appearance", label: "Appearance" })} />
          <SettingsRow label="Reading languages" value="French, English" disabled note="Preview" />
          <SettingsRow label="Dictionary packs" value="French" disabled note="Preview" />
        </div>

        <h2 className="group-title">Data</h2>
        <div className="settings-group">
          <SettingsRow label="Vault and sync" value="Local only" onClick={() => actions.push({ name: "vault", label: "Vault" })} />
          <SettingsRow label="Import history" value="Empty" disabled note="Preview" />
        </div>

        <h2 className="group-title">Application</h2>
        <div className="settings-group">
          <SettingsRow label="About" value="Sample build" disabled note="Preview" />
        </div>

        <p className="shelf-footnote">
          Rows marked Preview exist in the design document but are not wired in this interaction
          prototype.
        </p>
      </div>
    </div>
  );
}

const APPEARANCES = [
  { key: "light", label: "Light", note: "Paper and ink" },
  { key: "dark", label: "Dark", note: "Night reading" },
  { key: "sepia", label: "Sepia", note: "Warm paper" },
  { key: "system", label: "System", note: "Follows Android" },
];

function ThemePreview({ option }) {
  if (option === "system") {
    return <span className="theme-preview" style={{ background: "linear-gradient(120deg, #FAF7F2 0 50%, #15130F 50% 100%)" }} />;
  }
  const theme = THEMES[option];
  return (
    <span className="theme-preview" style={{ background: theme.paper, borderColor: theme.rule }}>
      <i style={{ background: theme.ink }} />
      <i style={{ background: theme.ink, width: "58%" }} />
      <i style={{ background: theme.levels[1] }} />
    </span>
  );
}

function AppearanceScreen({ actions, themeKey, setThemeKey }) {
  return (
    <div className="reader">
      <header className="reader-top">
        <Pressable className="icon-btn" onClick={actions.back} label="Back to settings">
          <Icon name="arrow-left" size={22} />
        </Pressable>
        <span className="reader-book-title">Appearance</span>
        <span className="icon-btn is-ghost" aria-hidden="true" />
      </header>
      <div className="section-scroll">
        <div className="theme-list">
          {APPEARANCES.map((option) => (
            <Pressable
              key={option.key}
              className="theme-row"
              onClick={() => { setThemeKey(option.key); actions.announce("Theme: " + option.label); haptic(8); }}
              aria-pressed={themeKey === option.key}
              label={option.label + ", " + option.note}
            >
              <ThemePreview option={option.key} />
              <span className="theme-text">
                <span className="theme-label">{option.label}</span>
                <span className="theme-note">{option.note}</span>
              </span>
              {themeKey === option.key ? (
                <span className="theme-check"><Icon name="check" size={16} /></span>
              ) : null}
            </Pressable>
          ))}
        </div>
        <p className="shelf-footnote">
          The theme recolours every surface in one transition. System follows the phone's night
          setting.
        </p>
      </div>
    </div>
  );
}

function VaultScreen({ actions }) {
  return (
    <div className="reader">
      <header className="reader-top">
        <Pressable className="icon-btn" onClick={actions.back} label="Back to settings">
          <Icon name="arrow-left" size={22} />
        </Pressable>
        <span className="reader-book-title">Vault</span>
        <span className="icon-btn is-ghost" aria-hidden="true" />
      </header>
      <div className="section-scroll">
        <h2 className="sheet-title">Local only</h2>
        <p className="sheet-text">
          Books, reading positions and vocabulary live in a vault on this device. There is no
          account and no server, so nothing is sent anywhere.
        </p>
        <div className="vault-fact">
          <span className="vault-key">Books</span>
          <span className="vault-value">5 in the sample library</span>
        </div>
        <div className="vault-fact">
          <span className="vault-key">Words</span>
          <span className="vault-value">Kept with their levels and the sentence they came from</span>
        </div>
        <div className="vault-fact">
          <span className="vault-key">Sync</span>
          <span className="vault-value">Not available: no backend, nothing to sync with</span>
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------ motion ledger */

const LEDGER = [
  ["Tap", "460 ms ink wash from the finger, 10 % ink"],
  ["Press", "90 ms scale to 0.972, spring out on release"],
  ["Card lift", "shadow only while the finger is down"],
  ["Sheet raise", "380 ms cubic-bezier(.22, 1, .36, 1)"],
  ["Sheet dismiss", "240 ms out, drag past 30 %"],
  ["Screen push", "300 ms, shelf parallax 8 %"],
  ["Page turn", "300 ms, 22 px slide, swipe past 56 px"],
  ["Save a level", "320 ms chip pop, colour eases 200 ms"],
  ["Navigation", "320 ms indicator, follows the section only"],
  ["Haptic", "8 ms on primary taps, 10 ms on a write"],
  ["Scroll edge", "1 px rule fades in under the bar, past 2 px of scroll"],
  ["Reduced motion", "no slide, no scale, a still wash; focus and labels unchanged"],
];

function MotionLedger() {
  return (
    <aside className="stage-ledger" aria-label="Motion ledger">
      <h2 className="ledger-title">Motion ledger</h2>
      <p className="ledger-lede">
        Every primitive answers a touch. Nothing moves at rest.
      </p>
      <ul className="ledger-list">
        {LEDGER.map(([action, spec]) => (
          <li key={action}>
            <span className="ledger-action">{action}</span>
            <span className="ledger-spec">{spec}</span>
          </li>
        ))}
      </ul>
      <p className="ledger-foot">
        Reduced motion collapses every duration to 1 ms; the sheet still appears and every
        control keeps its focus ring.
      </p>
    </aside>
  );
}

function ReaderScreen({ book, words, actions }) {
  const [page, setPage] = useState(0);
  const [turnSeq, setTurnSeq] = useState(0);
  const [direction, setDirection] = useState(1);
  const [selected, setSelected] = useState(null);
  const [aaOpen, setAaOpen] = useState(false);
  const [chaptersOpen, setChaptersOpen] = useState(false);
  const [reading, setReading] = useState({ face: "serif", size: 18, margin: 24 });
  const [savedAt, setSavedAt] = useState(0);
  const swipe = useRef({ x: 0, suppressUntil: 0 });
  const pageRef = useRef(null);

  const paragraphs = EXCERPTS[book.id] || PAGE_TEXT;
  const atEnd = page >= 1;
  const lookup = selected ? words[selected] : null;
  const lastLookup = useRef(null);
  if (lookup) lastLookup.current = lookup;
  const shown = lookup || lastLookup.current;

  const goTo = (next) => {
    const clamped = Math.max(0, Math.min(1, next));
    if (clamped === page) return;
    setDirection(clamped > page ? 1 : -1);
    setPage(clamped);
    setTurnSeq((value) => value + 1);
    setAaOpen(false);
    if (pageRef.current) pageRef.current.scrollTop = 0;
    actions.announce(clamped === 0 ? "Page 1 of 2" : "Page 2 of 2, end of the chapter");
    haptic(6);
  };

  const pick = (wordId) => {
    if (Date.now() < swipe.current.suppressUntil) return;
    setAaOpen(false);
    setSelected(wordId);
    haptic(6);
  };

  const closeLookup = useCallback(() => setSelected(null), []);

  const writeLevel = (level) => {
    if (!selected) return;
    actions.saveLevel(selected, level, book.title);
    setSavedAt((value) => value + 1);
    if (shown) actions.announce(shown.word + ", saved as " + LEVELS[level].label);
    haptic(10);
  };

  const percent = page === 0 ? book.percent : 6;

  return (
    <div className="reader">
      <header className="reader-top">
        <Pressable className="icon-btn" onClick={actions.back} label="Back to the shelf">
          <Icon name="arrow-left" size={22} />
        </Pressable>
        <span className="reader-book-title">{book.title}</span>
        <Pressable
          className={"icon-btn aa-toggle" + (aaOpen ? " is-on" : "")}
          onClick={() => { setAaOpen((open) => !open); setSelected(null); haptic(6); }}
          label="Text settings"
          aria-expanded={aaOpen}
        >
          Aa
        </Pressable>
      </header>

      <div className={"reader-body" + (lookup ? " is-lifted" : "")}>
        <div
          ref={pageRef} className="reader-page"
          style={{ padding: (reading.margin + 4) + "px " + reading.margin + "px " + (aaOpen ? 190 : 28) + "px" }}
          onPointerDown={(event) => {
            swipe.current.x = event.clientX;
            swipe.current.suppressUntil = 0;
          }}
          onPointerUp={(event) => {
            const delta = event.clientX - swipe.current.x;
            if (Math.abs(delta) > 56) {
              swipe.current.suppressUntil = Date.now() + 400;
              goTo(page + (delta < 0 ? 1 : -1));
            }
          }}
        >
          {atEnd ? (
            <div className="end-panel">
              <p className="end-mark">The end</p>
              <p className="end-note">
                That is the end of the first chapter in this preview. Vocabulary you set here
                stays in the vault.
              </p>
              <div className="end-actions">
                {book.status === "finished" ? (
                  <span className="finished-mark"><Icon name="check" size={16} /> Finished</span>
                ) : (
                  <Pressable className="btn-filled" onInk hapticMs={12} onClick={() => { actions.finish(book.id); actions.announce(book.title + ", marked as finished"); }}>
                    Mark as finished
                  </Pressable>
                )}
                <Pressable className="text-action" onClick={actions.back}>Back to the shelf</Pressable>
              </div>
            </div>
          ) : (
            <div
              key={page + "-" + turnSeq}
              className={"page-inner" + (turnSeq === 0 ? " no-anim" : direction < 0 ? " is-prev" : " is-next")}
            >
              {paragraphs.map((paragraph, index) => (
                <p
                  className="page-text"
                  key={index}
                  style={{
                    fontSize: reading.size + "px",
                    fontFamily: reading.face === "serif" ? "var(--serif)" : "var(--sans)",
                  }}
                >
                  <PageWords
                    text={paragraph}
                    words={words}
                    selected={selected}
                    onPick={pick}
                  />
                </p>
              ))}
            </div>
          )}
        </div>

        <AaPanel
          open={aaOpen}
          reading={reading}
          onChange={setReading}
        />

        <footer className="reader-bottom">
          <Pressable className="band-btn" onClick={() => goTo(page - 1)} disabled={page === 0} label="Previous page">
            <Icon name="chevron-left" size={26} />
          </Pressable>
          <Pressable
            className="band-position"
            onClick={() => { setChaptersOpen(true); setAaOpen(false); }}
            label="Chapters"
          >
            <span className="band-chapter">{atEnd ? "—" : CHAPTERS[page]}</span>
            <span className="band-percent">{atEnd ? "End" : percent + " %"}</span>
          </Pressable>
          <Pressable className="band-btn" onClick={() => goTo(page + 1)} disabled={atEnd} label="Next page">
            <Icon name="chevron-right" size={26} />
          </Pressable>
        </footer>
      </div>

      <Sheet
        open={Boolean(lookup)}
        onClose={closeLookup}
        label={shown ? "Look up " + shown.word : "Look up"}
        maxHeight={520}
        footer={shown ? (
          <LevelPicker level={shown.level} savedAt={savedAt} onPick={writeLevel} />
        ) : null}
      >
        {shown ? (
          <>
            <div className="lookup-head">
              <div>
                <h2 className="lookup-word">
                  {shown.word}
                  {shown.lemma ? <span className="lookup-lemma">{shown.lemma}</span> : null}
                </h2>
                <p className="lookup-pos">{shown.pos} · {shown.ipa}</p>
              </div>
              <Pressable className="icon-btn" onClick={closeLookup} label="Close lookup">
                <Icon name="x" size={20} />
              </Pressable>
            </div>
            <Pressable className="lookup-listen" onClick={() => haptic(4)}>
              <Icon name="volume-2" size={16} />
              Listen
            </Pressable>
            <ol className="senses">
              {shown.senses.map((sense, index) => (
                <li className="sense" key={index}>
                  <span className="sense-num">{index + 1}</span>
                  <span>
                    <p className="sense-def">{sense.definition}</p>
                    <p className="sense-tr">→ {sense.translation}</p>
                  </span>
                </li>
              ))}
            </ol>
            <p className="lookup-refs">
              Dictionary data shown here is illustrative sample content.
            </p>
          </>
        ) : null}
      </Sheet>

      <Sheet
        open={chaptersOpen}
        onClose={() => setChaptersOpen(false)}
        label="Chapters"
        maxHeight={420}
      >
        <h2 className="sheet-title">Chapters</h2>
        <ul className="chapter-list">
          {CHAPTERS.slice(0, 1).map((chapter, index) => (
            <li key={chapter}>
              <Pressable
                className={"chapter-item" + (page === index && !atEnd ? " is-current" : "")}
                onClick={() => { setChaptersOpen(false); goTo(index); }}
                aria-current={page === index && !atEnd ? "true" : undefined}
              >
                <span>Chapter {chapter}</span>
                <span className="chapter-meta">{index === 0 ? "Open" : "6 %"}</span>
              </Pressable>
            </li>
          ))}
        </ul>
        <p className="lookup-refs">This preview holds the first chapter of the book.</p>
      </Sheet>
    </div>
  );
}

const WORD_CHAR = /[A-Za-zÀ-ÖØ-öø-ÿŒœ’]/;

function splitToken(token) {
  let start = 0;
  while (start < token.length && !WORD_CHAR.test(token[start])) start += 1;
  let end = token.length;
  while (end > start && !WORD_CHAR.test(token[end - 1])) end -= 1;
  return [token.slice(0, start), token.slice(start, end), token.slice(end)];
}

function PageWords({ text, words, selected, onPick }) {
  const tokens = text.split(" ");
  return tokens.map((token, index) => {
    const [before, core, after] = splitToken(token);
    const entry = core ? words[core] : null;
    const space = index < tokens.length - 1 ? " " : "";
    if (!entry) return before + core + after + space;
    return (
      <React.Fragment key={index}>
        {before}
        <button
          type="button"
          className={"w" + (selected === core ? " is-selected" : "")}
          data-lv={entry.level}
          aria-label={core + ", " + LEVELS[entry.level].label}
          onClick={() => onPick(core)}
        >
          {core}
        </button>
        {after + space}
      </React.Fragment>
    );
  });
}

function LevelPicker({ level, savedAt, onPick }) {
  return (
    <div className="level-picker">
      <span className="level-caption">
        Level ·
        <strong className="level-name" style={{ color: LEVELS[level].color }}>{LEVELS[level].label}</strong>
        {savedAt ? <span className="saved-flag" key={savedAt}>saved to vocabulary</span> : null}
      </span>
      <div className="level-chips" role="group" aria-label="Set the mastery level">
        {LEVELS.map((item, index) => (
          <Pressable
            key={item.key}
            className={"level-chip" + (index === level ? " is-on" : "")}
            onClick={() => onPick(index)}
            label={item.label}
            aria-pressed={index === level}
            hapticMs={8}
          >
            {index}
          </Pressable>
        ))}
      </div>
    </div>
  );
}

function AaPanel({ open, reading, onChange }) {
  const sizes = [16, 18, 21, 24];
  return (
    <div className={"aa-panel" + (open ? " is-on" : "")} aria-hidden={!open}>
      <div className="aa-row">
        <span className="aa-label" id="aa-face">Text face</span>
        <div className="seg" role="group" aria-labelledby="aa-face">
          <Pressable
            className={"seg-item" + (reading.face === "serif" ? " is-on" : "")}
            onClick={() => onChange({ ...reading, face: "serif" })}
            aria-pressed={reading.face === "serif"}
            onInk={reading.face === "serif"}
            hapticMs={5}
          >
            Serif
          </Pressable>
          <Pressable
            className={"seg-item" + (reading.face === "sans" ? " is-on" : "")}
            onClick={() => onChange({ ...reading, face: "sans" })}
            aria-pressed={reading.face === "sans"}
            onInk={reading.face === "sans"}
            hapticMs={5}
          >
            Sans
          </Pressable>
        </div>
      </div>
      <div className="aa-row">
        <span className="aa-label" id="aa-size">Text size</span>
        <div className="seg" role="group" aria-labelledby="aa-size">
          {sizes.map((size) => (
            <Pressable
              key={size}
              className={"seg-item" + (reading.size === size ? " is-on" : "")}
              onClick={() => onChange({ ...reading, size })}
              aria-pressed={reading.size === size}
              onInk={reading.size === size}
              label={size + " points"}
              hapticMs={5}
            >
              <span style={{ fontFamily: "var(--serif)", fontSize: Math.max(11, size - 4) }}>A</span>
            </Pressable>
          ))}
        </div>
      </div>
      <div className="aa-row">
        <span className="aa-label" id="aa-margin">Margins</span>
        <div className="seg" role="group" aria-labelledby="aa-margin">
          {[["Narrow", 18], ["Comfortable", 24], ["Wide", 32]].map(([label, value]) => (
            <Pressable
              key={label}
              className={"seg-item" + (reading.margin === value ? " is-on" : "")}
              onClick={() => onChange({ ...reading, margin: value })}
              aria-pressed={reading.margin === value}
              onInk={reading.margin === value}
              hapticMs={5}
            >
              {label}
            </Pressable>
          ))}
        </div>
      </div>
    </div>
  );
}

/* ---------------------------------------------------------------- the styles */

function StyleSheet() {
  return (
    <style>{`
      .lk {
        --serif: "Noto Serif", "Iowan Old Style", "Palatino Linotype", Palatino, Georgia, serif;
        --sans: Roboto, "Helvetica Neue", system-ui, -apple-system, "Segoe UI", sans-serif;
        --press-in: 90ms;
        --press-out: 260ms;
        --nav: 320ms;
        --haptic: 8ms;
        --sheet-in: 380ms;
        --sheet-out: 240ms;
        --push: 300ms;
        --page: 300ms;
        min-height: 100vh;
        background: radial-gradient(120% 120% at 50% 0%, #f3ece2 0%, #e7dfd3 55%, #ded5c7 100%);
        font-family: var(--sans);
        color: #2b2620;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 24px;
      }
      .lk *, .lk *::before, .lk *::after { box-sizing: border-box; }

      .stage {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 44px;
        width: 100%;
        max-width: 1180px;
      }
      .stage-controls {
        width: 210px;
        flex: 0 0 auto;
        display: flex;
        flex-direction: column;
        gap: 18px;
      }
      .control-group { display: flex; flex-direction: column; gap: 8px; }
      .control-label {
        font-size: 10px;
        letter-spacing: 0.09em;
        text-transform: uppercase;
        color: #7b7164;
        font-weight: 500;
      }
      .control-row { display: flex; flex-wrap: wrap; gap: 6px; }
      .stage-chip {
        font-family: var(--sans);
        font-size: 12px;
        font-weight: 500;
        color: #4b433a;
        background: rgba(255, 255, 255, 0.5);
        border: 1px solid #cdc2b2;
        border-radius: 999px;
        padding: 7px 12px;
        min-height: 32px;
        cursor: pointer;
        transition: background-color 160ms ease, color 160ms ease, border-color 160ms ease;
      }
      .stage-chip.is-on { background: #2b2620; color: #f7f1e7; border-color: #2b2620; }
      .stage-chip:hover { border-color: #9d9284; }
      .stage-note {
        font-size: 11px;
        line-height: 1.5;
        color: #7b7164;
        margin: 4px 0 0;
        max-width: 200px;
      }

      .device-slot { position: relative; flex: 0 0 auto; }
      .device {
        width: 436px;
        height: 916px;
        transform-origin: top left;
      }
      .device-body {
        width: 436px;
        height: 916px;
        padding: 12px;
        border-radius: 52px;
        background: linear-gradient(160deg, #413b34 0%, #23201c 42%, #17150f 100%);
        box-shadow:
          0 2px 3px rgba(255, 255, 255, 0.14) inset,
          0 40px 70px -30px rgba(38, 30, 20, 0.6),
          0 12px 24px -12px rgba(38, 30, 20, 0.4);
      }

      .screen {
        position: relative;
        width: 412px;
        height: 892px;
        border-radius: 42px;
        overflow: hidden;
        background: var(--paper);
        color: var(--ink);
        display: flex;
        flex-direction: column;
        font-family: var(--sans);
        transition: background-color 300ms ease, color 300ms ease;
        isolation: isolate;
      }
      .screen button { font-family: inherit; }

      .sr-only {
        position: absolute;
        width: 1px;
        height: 1px;
        margin: -1px;
        padding: 0;
        overflow: hidden;
        clip: rect(0 0 0 0);
        clip-path: inset(50%);
        white-space: nowrap;
        border: 0;
      }

      .status-bar {
        height: 30px;
        flex: 0 0 auto;
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding: 6px 24px 0;
        font-size: 12px;
        font-weight: 500;
        color: var(--ink);
        letter-spacing: 0.01em;
      }
      .status-icons { display: flex; align-items: center; gap: 5px; }
      .gesture-bar {
        height: 18px;
        flex: 0 0 auto;
        display: flex;
        align-items: center;
        justify-content: center;
        background: var(--paper);
        transition: background-color 300ms ease;
      }
      .gesture-bar span {
        width: 108px;
        height: 4px;
        border-radius: 2px;
        background: var(--ink);
        opacity: 0.32;
      }

      .app-area { position: relative; flex: 1 1 auto; overflow: hidden; }

      .base-layer { position: absolute; inset: 0; display: flex; flex-direction: column; transition: transform var(--push) cubic-bezier(.2,0,0,1), filter var(--push) ease; }
      .base-layer.is-pushed { transform: translateX(-8%); filter: brightness(0.94) saturate(0.9); }
      .section-slot { position: absolute; inset: 0 0 72px 0; opacity: 0; visibility: hidden; transition: opacity 180ms ease; }
      .section-slot.is-active { opacity: 1; visibility: visible; }

      .push-layer {
        position: absolute;
        inset: 0;
        z-index: 6;
        background: var(--paper);
        transform: translateX(100%);
        transition: transform var(--push) cubic-bezier(.2,0,0,1);
        display: flex;
        flex-direction: column;
      }
      .push-layer.is-open { transform: translateX(0); }

      .section { position: absolute; inset: 0; display: flex; flex-direction: column; }
      .screen-head { position: relative; padding: 4px 20px 0; flex: 0 0 auto; }

      /* Android scroll code: the app bar grows a rule once content passes under it. */
      .screen-head::after,
      .reader-top::after {
        content: "";
        position: absolute;
        left: 0;
        right: 0;
        bottom: 0;
        height: 1px;
        background: var(--rule);
        opacity: 0;
        transform: scaleX(0.9);
        transition: opacity var(--press-out) ease, transform var(--press-out) cubic-bezier(.2, 0, 0, 1);
        pointer-events: none;
      }
      .screen.is-scrolled .screen-head::after,
      .screen.is-scrolled .reader-top::after { opacity: 1; transform: scaleX(1); }
      .screen-head-row { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
      .screen-title {
        font-family: var(--serif);
        font-size: 26px;
        font-weight: 700;
        margin: 0;
        letter-spacing: -0.01em;
      }
      .text-action {
        font-size: 13px;
        font-weight: 500;
        color: var(--ink);
        background: none;
        border: 0;
        padding: 10px 8px;
        min-height: 44px;
        cursor: pointer;
        border-radius: 8px;
        margin-right: -8px;
      }

      .search-field {
        margin-top: 12px;
        display: flex;
        align-items: center;
        gap: 8px;
        height: 44px;
        padding: 0 12px;
        background: var(--surface);
        border: 1px solid var(--rule);
        border-radius: 8px;
        color: var(--muted);
        transition: border-color 160ms ease, background-color 300ms ease;
      }
      .search-field:focus-within { border-color: var(--ink); }
      .search-input {
        flex: 1 1 auto;
        min-width: 0;
        height: 100%;
        border: 0;
        outline: none;
        background: none;
        color: var(--ink);
        font-family: var(--sans);
        font-size: 14px;
      }
      .search-input::placeholder { color: var(--muted); }
      .search-clear {
        display: grid;
        place-items: center;
        width: 28px;
        height: 28px;
        margin-right: -6px;
        border-radius: 999px;
        color: var(--muted);
        background: none;
        border: 0;
        cursor: pointer;
      }

      .chip-row {
        display: flex;
        gap: 8px;
        margin: 8px -20px 0;
        padding: 0 20px 8px;
        overflow-x: auto;
        scrollbar-width: none;
      }
      .chip-row::-webkit-scrollbar { display: none; }
      .chip-slot { display: flex; align-items: center; min-height: 48px; flex: 0 0 auto; }
      .chip {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        height: 32px;
        padding: 0 12px;
        border-radius: 8px;
        border: 1px solid var(--rule);
        background: var(--paper);
        color: var(--ink);
        font-size: 12px;
        font-weight: 500;
        white-space: nowrap;
        cursor: pointer;
        transition: background-color 180ms ease, color 180ms ease, border-color 180ms ease;
      }
      .chip.is-on { background: var(--ink); color: var(--paper); border-color: var(--ink); }
      .chip:disabled { opacity: 0.55; }
      .chip-dot { width: 8px; height: 8px; border-radius: 50%; }

      .section-scroll {
        flex: 1 1 auto;
        overflow-y: auto;
        overscroll-behavior: contain;
        padding: 8px 20px 28px;
        scrollbar-width: none;
      }
      .section-scroll::-webkit-scrollbar { display: none; }

      .group-title {
        font-family: var(--serif);
        font-size: 19px;
        font-weight: 700;
        margin: 26px 0 10px;
        letter-spacing: -0.01em;
      }

      .book-card {
        display: flex;
        align-items: center;
        gap: 14px;
        width: 100%;
        text-align: left;
        margin-bottom: 10px;
        padding: calc(12px * var(--ocd-tweak-density, 1));
        background: var(--surface);
        border: 1px solid var(--rule);
        border-radius: 12px;
        animation: lk-rise 340ms cubic-bezier(.2,0,0,1) both;
        transition: background-color 300ms ease, border-color 300ms ease;
      }
      .book-row {
        display: flex;
        align-items: center;
        gap: 14px;
        width: 100%;
        text-align: left;
        margin-bottom: 4px;
        padding: 10px 2px;
        background: none;
        border: 0;
        border-radius: 8px;
        animation: lk-rise 340ms cubic-bezier(.2,0,0,1) both;
      }
      .book-card-body { display: flex; flex-direction: column; gap: 5px; min-width: 0; flex: 1 1 auto; }
      .book-card-title {
        font-size: 15px;
        font-weight: 500;
        line-height: 1.3;
        display: flex;
        align-items: center;
        gap: 8px;
      }
      .book-card-meta {
        font-size: 12px;
        color: var(--muted);
        display: flex;
        align-items: center;
        gap: 4px;
      }
      .meta-check { color: var(--muted); }
      .sample-mark {
        font-size: 10px;
        font-weight: 500;
        letter-spacing: 0.04em;
        text-transform: uppercase;
        color: var(--muted);
        border: 1px solid var(--rule);
        border-radius: 4px;
        padding: 1px 5px;
        flex: 0 0 auto;
      }
      .row-chevron { color: var(--muted); opacity: 0.7; flex: 0 0 auto; }

      .plate {
        display: grid;
        place-items: center;
        flex: 0 0 auto;
        border-radius: 8px;
        position: relative;
        overflow: hidden;
      }
      .plate::after {
        content: "";
        position: absolute;
        inset: 0;
        border-radius: inherit;
        box-shadow: inset 0 0 0 1px rgba(0, 0, 0, 0.08);
      }
      .plate-card { width: 56px; height: 76px; }
      .plate-row { width: 44px; height: 60px; }
      .plate-hero { width: 72px; height: 96px; }
      .plate-code {
        font-family: var(--serif);
        font-size: 15px;
        font-weight: 700;
        letter-spacing: 0.06em;
        color: var(--vignette-code);
        text-transform: uppercase;
      }
      .plate-row .plate-code { font-size: 13px; }
      .plate-hero .plate-code { font-size: 18px; }

      .rule {
        display: block;
        height: 3px;
        border-radius: 2px;
        background: var(--rule);
        overflow: hidden;
        margin-top: 2px;
      }
      .rule-fill { display: block; height: 100%; background: var(--ink); border-radius: 2px; transition: width 400ms cubic-bezier(.2,0,0,1); }

      .resume-card {
        background: var(--surface);
        border: 1px solid var(--rule);
        border-radius: 12px;
        padding: 14px;
        margin-top: 6px;
        animation: lk-rise 360ms cubic-bezier(.2,0,0,1) both;
        transition: background-color 300ms ease, border-color 300ms ease;
      }
      .resume-top { display: flex; gap: 14px; align-items: flex-start; }
      .resume-cover {
        flex: 0 0 auto;
        padding: 0;
        border: 0;
        background: none;
        border-radius: 8px;
        cursor: pointer;
      }
      .resume-col { display: flex; flex-direction: column; gap: 10px; flex: 1 1 auto; min-width: 0; }
      .resume-open {
        display: flex;
        flex-direction: column;
        gap: 4px;
        width: 100%;
        text-align: left;
        background: none;
        border: 0;
        padding: 0;
        border-radius: 8px;
        cursor: pointer;
      }
      .resume-btn { align-self: stretch; }
      .btn-filled.resume-btn { align-self: stretch; width: 100%; }
      .resume-title { font-size: 16px; font-weight: 500; line-height: 1.3; }
      .resume-author { font-size: 12px; color: var(--muted); }
      .resume-position { font-size: 12px; color: var(--muted); margin-top: 2px; }
      .resume-rule { display: block; height: 1px; background: var(--rule); margin: 14px 0 12px; }
      .resume-snippet {
        font-family: var(--serif);
        font-size: 15px;
        line-height: 1.6;
        margin: 0;
        color: var(--ink);
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
        overflow: hidden;
      }
      .btn-filled {
        align-self: flex-start;
        height: 44px;
        padding: 0 22px;
        border: 0;
        border-radius: 8px;
        background: var(--ink);
        color: var(--paper);
        font-size: 14px;
        font-weight: 500;
        cursor: pointer;
        transition: background-color 300ms ease, color 300ms ease;
      }

      .empty-block { padding: 28px 0; }
      .empty-title { font-family: var(--serif); font-size: 17px; font-weight: 700; margin: 0 0 6px; }
      .empty-body { font-size: 13px; color: var(--muted); margin: 0 0 12px; line-height: 1.5; }
      .shelf-footnote { font-size: 11px; line-height: 1.5; color: var(--muted); margin: 24px 0 0; opacity: 0.85; }

      .bottom-nav {
        position: absolute;
        left: 0;
        right: 0;
        bottom: 0;
        z-index: 2;
        height: 72px;
        display: flex;
        border-top: 1px solid var(--rule);
        background: var(--paper);
        transition: background-color 300ms ease, border-color 300ms ease;
      }
      .nav-track { position: absolute; inset: 0; display: flex; pointer-events: none; }
      .nav-pill { width: calc(100% / 3); display: flex; justify-content: center; transition: transform var(--nav) cubic-bezier(.2,.9,.2,1); }
      .nav-pill i {
        display: block;
        width: 64px;
        height: 32px;
        margin-top: 8px;
        border-radius: 16px;
        background: var(--wash);
      }
      .nav-item {
        flex: 1 1 0;
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: 3px;
        padding: 8px 0 10px;
        background: none;
        border: 0;
        color: var(--muted);
        cursor: pointer;
        transition: color 200ms ease;
      }
      .nav-item.is-current { color: var(--ink); }
      .nav-icon { position: relative; z-index: 1; transition: transform 260ms cubic-bezier(.34,1.4,.5,1); }
      .nav-item.is-current .nav-icon { transform: translateY(-1px) scale(1.04); }
      .nav-label { font-size: 11px; font-weight: 500; position: relative; z-index: 1; }

      .icon-btn {
        display: grid;
        place-items: center;
        width: 44px;
        height: 44px;
        border-radius: 999px;
        background: none;
        border: 0;
        color: var(--ink);
        cursor: pointer;
        font-family: var(--serif);
        font-size: 15px;
        font-weight: 700;
      }
      .icon-btn.is-ghost { opacity: 0.55; }
      .icon-btn.is-on { background: var(--wash); }
      .finished-mark { display: inline-flex; align-items: center; gap: 6px; height: 44px; font-size: 14px; font-weight: 500; color: var(--ink); }

      .reader { position: absolute; inset: 0; display: flex; flex-direction: column; background: var(--paper); }
      .reader-top {
        position: relative;
        height: 48px;
        flex: 0 0 auto;
        display: flex;
        align-items: center;
        gap: 4px;
        padding: 0 4px;
        border-bottom: 1px solid transparent;
      }
      .reader-book-title {
        flex: 1 1 auto;
        text-align: center;
        font-size: 13px;
        font-weight: 500;
        color: var(--ink);
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .reader-body { flex: 1 1 auto; position: relative; display: flex; flex-direction: column; overflow: hidden; }
      .reader-page {
        flex: 1 1 auto;
        overflow-y: auto;
        overscroll-behavior: contain;
        scrollbar-width: none;
        transition: padding-bottom 380ms cubic-bezier(.22,1,.36,1), transform 320ms cubic-bezier(.22,1,.36,1);
      }
      .reader-body.is-lifted .reader-page { transform: translateY(-24px); }
      .reader-page::-webkit-scrollbar { display: none; }
      .page-inner { animation: lk-page-next 300ms cubic-bezier(.2,0,0,1) both; }
      .page-inner.is-prev { animation-name: lk-page-prev; }
      .page-inner.no-anim { animation: none; }
      .page-text {
        font-family: var(--serif);
        font-size: 18px;
        line-height: 1.72;
        text-align: justify;
        margin: 0;
        text-indent: 1.1em;
        hyphens: auto;
      }
      .page-text + .page-text { margin-top: 0.85em; }

      .w {
        font: inherit;
        color: inherit;
        background: none;
        border: 0;
        padding: 0 1px;
        margin: 0;
        border-radius: 3px;
        cursor: pointer;
        transition: color 200ms ease, background-color 140ms ease, box-shadow 140ms ease;
      }
      .w[data-lv="0"], .w[data-lv="1"], .w[data-lv="2"], .w[data-lv="3"] {
        text-decoration: underline;
        text-decoration-thickness: 1px;
        text-underline-offset: 3px;
        text-decoration-color: currentColor;
      }
      .w[data-lv="0"] { color: var(--lv0); }
      .w[data-lv="1"] { color: var(--lv1); }
      .w[data-lv="2"] { color: var(--lv2); }
      .w[data-lv="3"] { color: var(--lv3); }
      .w:active { background: var(--wash); box-shadow: 0 0 0 2px var(--wash); }
        .w.is-selected { background: var(--sel); box-shadow: 0 0 0 2px var(--sel); }
      .w:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }

      .reader-bottom {
        height: 64px;
        flex: 0 0 auto;
        display: flex;
        align-items: center;
        border-top: 1px solid var(--rule);
        background: var(--paper);
        transition: background-color 300ms ease, border-color 300ms ease;
      }
      .band-btn {
        width: 56px;
        height: 64px;
        display: grid;
        place-items: center;
        background: none;
        border: 0;
        color: var(--ink);
        cursor: pointer;
        border-radius: 8px;
      }
      .band-btn:disabled { opacity: 0.28; }
      .band-position {
        flex: 1 1 auto;
        height: 64px;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 1px;
        background: none;
        border: 0;
        color: var(--ink);
        cursor: pointer;
        border-radius: 8px;
      }
      .band-chapter { font-family: var(--serif); font-size: 14px; font-weight: 700; letter-spacing: 0.02em; }
      .band-percent { font-size: 11px; color: var(--muted); }

      .lookup-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
      .lookup-word {
        font-family: var(--serif);
        font-size: 24px;
        font-weight: 700;
        margin: 0;
        display: flex;
        align-items: baseline;
        gap: 8px;
        flex-wrap: wrap;
        line-height: 1.2;
      }
      .lookup-lemma { font-size: 15px; font-weight: 400; color: var(--muted); }
      .lookup-pos { font-size: 12px; color: var(--muted); margin: 5px 0 0; }
      .lookup-listen {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        height: 44px;
        padding: 0 14px;
        margin: 12px 0 2px;
        border: 1px solid var(--rule);
        border-radius: 8px;
        background: var(--paper);
        color: var(--ink);
        font-size: 13px;
        font-weight: 500;
        cursor: pointer;
      }
      .senses { list-style: none; margin: 14px 0 0; padding: 0; display: flex; flex-direction: column; gap: 13px; }
      .sense { display: grid; grid-template-columns: 18px 1fr; gap: 8px; }
      .sense-num { font-size: 11px; color: var(--muted); padding-top: 3px; font-variant-numeric: tabular-nums; }
      .sense-def { font-size: 14px; line-height: 1.5; margin: 0; }
      .sense-tr { font-size: 13px; color: var(--muted); margin: 3px 0 0; }
      .lookup-refs { font-size: 11px; line-height: 1.5; color: var(--muted); margin: 18px 0 2px; opacity: 0.9; }

      .level-picker { display: flex; flex-direction: column; gap: 9px; }
      .level-caption { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--muted); }
      .level-name { font-weight: 500; }
      .saved-flag {
        font-size: 10px;
        font-weight: 500;
        letter-spacing: 0.07em;
        text-transform: uppercase;
        color: var(--ink);
        opacity: 0;
        animation: lk-saved 1500ms ease forwards;
      }
      .level-chips { display: flex; gap: 6px; }
      .level-chip {
        flex: 1 1 0;
        height: 44px;
        border: 1px solid var(--rule);
        border-radius: 8px;
        background: var(--paper);
        color: var(--ink);
        font-size: 13px;
        font-weight: 500;
        cursor: pointer;
        display: grid;
        place-items: center;
        transition: background-color 180ms ease, color 180ms ease, border-color 180ms ease;
      }
      .level-chip.is-on { background: var(--ink); color: var(--paper); border-color: var(--ink); animation: lk-pop 320ms cubic-bezier(.34,1.4,.5,1); }

      .aa-panel {
        position: absolute;
        left: 0;
        right: 0;
        bottom: 64px;
        z-index: 12;
        padding: 14px 20px 16px;
        background: var(--surface);
        border-top: 1px solid var(--rule);
        visibility: hidden;
        transform: translateY(calc(100% + 64px));
        transition: transform var(--sheet-out) cubic-bezier(.4,0,.2,1), visibility 0s linear var(--sheet-out);
        box-shadow: 0 -10px 30px rgba(0, 0, 0, 0.1);
      }
      .aa-panel.is-on {
        visibility: visible;
        transform: translateY(0);
        transition: transform var(--sheet-in) cubic-bezier(.22,1,.36,1), visibility 0s linear 0s;
      }
      .aa-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 10px; }
      .aa-row:last-child { margin-bottom: 0; }
      .aa-label {
        font-size: 11px;
        letter-spacing: 0.06em;
        text-transform: uppercase;
        color: var(--muted);
        font-weight: 500;
      }
      .seg { display: inline-flex; border: 1px solid var(--rule); border-radius: 8px; overflow: hidden; background: var(--paper); }
      .seg-item {
        height: 44px;
        min-width: 44px;
        padding: 0 12px;
        border: 0;
        background: none;
        color: var(--ink);
        font-size: 13px;
        font-weight: 500;
        cursor: pointer;
        transition: background-color 180ms ease, color 180ms ease;
      }
      .seg-item.is-on { background: var(--ink); color: var(--paper); }
      .aa-row .seg { margin-left: auto; }

      .end-panel { padding: 40px 0 24px; display: flex; flex-direction: column; align-items: center; gap: 10px; text-align: center; }
      .end-mark { font-family: var(--serif); font-size: 26px; font-weight: 700; margin: 0; }
      .end-note { font-size: 13px; line-height: 1.55; color: var(--muted); margin: 0 0 10px; max-width: 290px; }
      .end-actions { display: flex; flex-direction: column; align-items: center; gap: 6px; }

      .chapter-list { list-style: none; margin: 8px 0 0; padding: 0; display: flex; flex-direction: column; gap: 2px; }
      .chapter-item {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        width: 100%;
        height: 48px;
        padding: 0 12px;
        border: 0;
        border-radius: 8px;
        background: none;
        color: var(--ink);
        font-size: 14px;
        text-align: left;
        cursor: pointer;
      }
      .chapter-item.is-current { background: var(--wash-soft); }
      .chapter-item:disabled { opacity: 0.4; }
      .chapter-meta { font-size: 11px; color: var(--muted); }

      .head-count { font-size: 12px; color: var(--muted); }

      .vocab-list { list-style: none; margin: 4px 0 0; padding: 0; }
      .vocab-list li + li { border-top: 1px solid var(--rule); }
      .vocab-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 14px;
        width: 100%;
        min-height: 64px;
        padding: 10px 2px;
        background: none;
        border: 0;
        border-radius: 8px;
        text-align: left;
        cursor: pointer;
        animation: lk-rise 340ms cubic-bezier(.2,0,0,1) both;
      }
      .vocab-text { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
      .vocab-word { font-family: var(--serif); font-size: 18px; font-weight: 700; line-height: 1.3; }
      .vocab-translation { font-size: 13px; color: var(--muted); }
      .vocab-level { display: inline-flex; align-items: center; gap: 6px; font-size: 11px; color: var(--muted); flex: 0 0 auto; }
      .level-dot { width: 8px; height: 8px; border-radius: 50%; flex: 0 0 auto; }

      .settings-group { border-top: 1px solid var(--rule); }
      .settings-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        width: 100%;
        min-height: 52px;
        padding: 0 2px;
        background: none;
        border: 0;
        border-bottom: 1px solid var(--rule);
        border-radius: 4px;
        text-align: left;
        cursor: pointer;
        color: var(--ink);
      }
      .settings-row.is-disabled { cursor: default; }
      .settings-label { font-size: 15px; font-weight: 400; }
      .settings-row.is-disabled .settings-label { color: var(--muted); }
      .settings-value { display: inline-flex; align-items: center; gap: 8px; font-size: 13px; color: var(--muted); }
      .settings-chevron { color: var(--muted); }
      .preview-tag {
        font-size: 10px;
        font-weight: 500;
        letter-spacing: 0.05em;
        text-transform: uppercase;
        border: 1px solid var(--rule);
        border-radius: 4px;
        padding: 1px 5px;
        color: var(--muted);
      }

      .theme-list { display: flex; flex-direction: column; gap: 4px; margin-top: 6px; }
      .theme-row {
        display: flex;
        align-items: center;
        gap: 14px;
        min-height: 64px;
        padding: 10px 8px 10px 4px;
        background: none;
        border: 0;
        border-radius: 10px;
        text-align: left;
        cursor: pointer;
        color: var(--ink);
      }
      .theme-preview {
        width: 44px;
        height: 32px;
        border-radius: 6px;
        border: 1px solid var(--rule);
        display: flex;
        flex-direction: column;
        justify-content: center;
        gap: 3px;
        padding: 0 6px;
        flex: 0 0 auto;
        overflow: hidden;
      }
      .theme-preview i { display: block; height: 3px; width: 80%; border-radius: 2px; opacity: 0.85; }
      .theme-text { display: flex; flex-direction: column; gap: 2px; flex: 1 1 auto; min-width: 0; }
      .theme-label { font-size: 15px; font-weight: 500; }
      .theme-note { font-size: 12px; color: var(--muted); }
      .theme-check {
        display: grid;
        place-items: center;
        width: 26px;
        height: 26px;
        border-radius: 50%;
        background: var(--ink);
        color: var(--paper);
        flex: 0 0 auto;
      }

      .vault-fact {
        display: flex;
        flex-direction: column;
        gap: 2px;
        padding: 12px 0;
        border-bottom: 1px solid var(--rule);
      }
      .vault-key { font-size: 11px; letter-spacing: 0.06em; text-transform: uppercase; color: var(--muted); font-weight: 500; }
      .vault-value { font-size: 14px; line-height: 1.45; }

      .stage-ledger {
        width: 268px;
        flex: 0 0 auto;
        color: #4b433a;
      }
      .ledger-title {
        font-family: var(--serif);
        font-size: 17px;
        font-weight: 700;
        margin: 0 0 6px;
        color: #2b2620;
      }
      .ledger-lede { font-size: 12px; line-height: 1.5; color: #6d6355; margin: 0 0 14px; }
      .ledger-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; }
      .ledger-list li {
        display: flex;
        flex-direction: column;
        gap: 1px;
        padding: 7px 0;
        border-top: 1px solid #cec3b3;
      }
      .ledger-action { font-size: 12px; font-weight: 500; }
      .ledger-spec { font-size: 11px; line-height: 1.45; color: #6d6355; }
      .ledger-foot { font-size: 10.5px; line-height: 1.5; color: #7b7164; margin: 14px 0 0; }

      /* press primitive */
      .pressable {
        position: relative;
        isolation: isolate;
        overflow: hidden;
        -webkit-tap-highlight-color: transparent;
        touch-action: manipulation;
        transition: transform var(--press-out) cubic-bezier(.34,1.4,.5,1),
                    box-shadow var(--press-out) ease,
                    background-color 300ms ease,
                    color 300ms ease,
                    border-color 300ms ease;
      }
      .pressable.is-pressed { transform: scale(0.972); transition-duration: var(--press-in), 120ms, 300ms, 300ms, 300ms; }
      .pressable.liftable.is-pressed { box-shadow: 0 6px 16px rgba(0, 0, 0, 0.12); }
      .pressable:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
      .ink-layer { position: absolute; inset: 0; overflow: hidden; border-radius: inherit; pointer-events: none; z-index: 0; }
      .ink {
        position: absolute;
        border-radius: 50%;
        background: var(--wash);
        transform: scale(0);
        animation: lk-ink 460ms cubic-bezier(.2,.6,.2,1) forwards;
      }
      .pressable.on-ink .ink { background: rgba(255, 255, 255, 0.28); }
      .pressable > *:not(.ink-layer) { position: relative; z-index: 1; }

      /* sheets */
      .sheet-root { position: absolute; inset: 0; z-index: 20; }
      .scrim {
        position: absolute;
        inset: 0;
        border: 0;
        padding: 0;
        background: var(--ink);
        opacity: 0;
        transition: opacity var(--sheet-out) ease;
        cursor: pointer;
        z-index: 0;
      }
      .scrim.is-on { opacity: 0.28; }
      .sheet {
        position: absolute;
        left: 0;
        right: 0;
        bottom: 0;
        z-index: 1;
        background: var(--surface);
        border-top: 1px solid var(--rule);
        border-radius: 16px 16px 0 0;
        display: flex;
        flex-direction: column;
        transform: translateY(100%);
        transition: transform var(--sheet-out) cubic-bezier(.4,0,.2,1);
        padding-bottom: 12px;
        outline: none;
      }
      .sheet.is-dragging {
        box-shadow: 0 -10px 30px rgba(0, 0, 0, 0.14);
        transition: none;
      }
      .sheet.is-on {
        transform: translateY(0);
        transition: transform var(--sheet-in) cubic-bezier(.22,1,.36,1);
      }
      .sheet-grip { padding: 10px 0 4px; display: flex; justify-content: center; touch-action: none; cursor: grab; }
      .grip-bar { width: 36px; height: 4px; border-radius: 2px; background: var(--muted); opacity: 0.4; }
      .sheet-body { overflow-y: auto; overscroll-behavior: contain; padding: 4px 20px 16px; scrollbar-width: none; }
      .sheet-body::-webkit-scrollbar { display: none; }
      .sheet-footer { padding: 12px 20px 4px; border-top: 1px solid var(--rule); }
      .sheet-title { font-family: var(--serif); font-size: 22px; font-weight: 700; margin: 0 0 6px; }
      .sheet-text { font-size: 13px; line-height: 1.55; color: var(--muted); margin: 0; }
      .sheet-actions { margin-top: 16px; display: flex; gap: 12px; }

      @keyframes lk-ink { from { transform: scale(0); } to { transform: scale(1); opacity: 0; } }
      @keyframes lk-rise { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: none; } }
      @keyframes lk-page-next { from { opacity: 0; transform: translateX(22px); } to { opacity: 1; transform: none; } }
      @keyframes lk-page-prev { from { opacity: 0; transform: translateX(-22px); } to { opacity: 1; transform: none; } }
      @keyframes lk-pop { 0% { transform: scale(1); } 40% { transform: scale(0.88); } 100% { transform: scale(1); } }
      @keyframes lk-saved { 0% { opacity: 0; transform: translateY(2px); } 15% { opacity: 1; transform: none; } 70% { opacity: 1; } 100% { opacity: 0; } }

      /*
       * Reduced motion keeps the answer, drops the travel: no slides, no scale,
       * no page turns. The ink wash stays as a still tint under the finger,
       * because it is feedback rather than movement.
       */
      .lk.reduce-motion *,
      .lk.reduce-motion *::before,
      .lk.reduce-motion *::after {
        animation-duration: 1ms !important;
        animation-delay: 0ms !important;
        animation-iteration-count: 1 !important;
        transition-duration: 1ms !important;
        transition-delay: 0ms !important;
        scroll-behavior: auto !important;
      }
      .lk.reduce-motion .pressable,
      .lk.reduce-motion .pressable.is-pressed { transform: none !important; }
      .lk.reduce-motion .ink {
        animation: none !important;
        transform: scale(1) !important;
        opacity: 1;
      }
      .lk.reduce-motion .page-inner,
      .lk.reduce-motion .book-card,
      .lk.reduce-motion .book-row,
      .lk.reduce-motion .resume-card { animation: none !important; transform: none !important; }
      .lk.reduce-motion .reader-body.is-lifted .reader-page { transform: none !important; }
      .lk.reduce-motion .nav-item.is-current .nav-icon { transform: none !important; }

      @media (max-width: 1399px) {
        .stage-ledger { display: none; }
      }
      @media (max-width: 1080px) {
        .stage { flex-direction: column-reverse; gap: 18px; }
        .stage-controls { width: auto; flex-direction: row; flex-wrap: wrap; align-items: center; gap: 12px; }
        .control-group { flex-direction: row; align-items: center; gap: 8px; }
        .stage-note { display: none; }
      }
      /* The phone's own setting counts, unless a reviewer forces Full on the stage. */
      @media (prefers-reduced-motion: reduce) {
        .lk:not([data-motion="full"]) *,
        .lk:not([data-motion="full"]) *::before,
        .lk:not([data-motion="full"]) *::after {
          animation-duration: 1ms !important;
          animation-delay: 0ms !important;
          transition-duration: 1ms !important;
          transition-delay: 0ms !important;
        }
        .lk:not([data-motion="full"]) .pressable,
        .lk:not([data-motion="full"]) .pressable.is-pressed { transform: none !important; }
        .lk:not([data-motion="full"]) .ink {
          animation: none !important;
          transform: scale(1) !important;
          opacity: 1;
        }
      }
    `}</style>
  );
}

ReactDOM.createRoot(document.getElementById("root")).render(<App />);
