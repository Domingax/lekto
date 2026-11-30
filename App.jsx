/* Lekto — maquette de la vue Catalogue (issue #357).
   Une seule encre, un papier chaud, trois papiers, aucune couleur d'accent.
   La couleur des couvertures est l'exception documentée du §2.4. */

const TWEAK_DEFAULTS = /*EDITMODE-BEGIN*/{
  "canvasTone": "studio",
  "density": 1,
  "notes": true,
  "coverTone": "hue",
  "synopsisLead": "dropcap"
}/*EDITMODE-END*/;

/* -------------------------------- tokens --------------------------------- */

const SERIF = 'ui-serif, "Iowan Old Style", "Palatino Linotype", Palatino, "Book Antiqua", Georgia, serif';
const SANS = 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif';

const THEMES = {
  light: {
    id: "light",
    name: "Clair",
    paper: "#FAF7F2",
    surface: "#F3EEE6",
    ink: "#1C1A17",
    muted: "#6B6357",
    sep: "#D6CCBC",
    hairline: "rgba(28, 26, 23, 0.10)",
    hairlineStrong: "rgba(28, 26, 23, 0.13)",
    wash: "rgba(28, 26, 23, 0.055)",
    hoverWash: "rgba(28, 26, 23, 0.055)",
    selectedWash: "rgba(28, 26, 23, 0.12)",
    red: "#B3261E",
    coverMix: 24,
    spineMix: 80,
    canvas: "#EDE9E2",
  },
  sepia: {
    id: "sepia",
    name: "Sépia",
    paper: "#F6ECD8",
    surface: "#EFE3C9",
    ink: "#3B2F1E",
    muted: "#6B5B41",
    sep: "#D8C7A6",
    hairline: "rgba(59, 47, 30, 0.13)",
    hairlineStrong: "rgba(59, 47, 30, 0.16)",
    wash: "rgba(59, 47, 30, 0.06)",
    hoverWash: "rgba(59, 47, 30, 0.07)",
    selectedWash: "rgba(59, 47, 30, 0.14)",
    red: "#8C2F22",
    coverMix: 27,
    spineMix: 80,
    canvas: "#E7DCC4",
  },
  dark: {
    id: "dark",
    name: "Nuit",
    paper: "#15130F",
    surface: "#1F1C17",
    ink: "#E8E2D8",
    muted: "#9A9083",
    sep: "#3A342B",
    hairline: "rgba(232, 226, 216, 0.13)",
    hairlineStrong: "rgba(232, 226, 216, 0.16)",
    wash: "rgba(232, 226, 216, 0.055)",
    hoverWash: "rgba(232, 226, 216, 0.07)",
    selectedWash: "rgba(232, 226, 216, 0.16)",
    red: "#F2B8B5",
    coverMix: 34,
    spineMix: 62,
    canvas: "#0E0D0B",
  },
};

const LANGS = [
  { code: "en", name: "English", hue: "#4C6B8A" },
  { code: "it", name: "Italiano", hue: "#7A5F7A" },
  { code: "fr", name: "Français", hue: "#8A5A44" },
  { code: "es", name: "Español", hue: "#9A7B33" },
  { code: "de", name: "Deutsch", hue: "#5F7A5A" },
];

const LANG = Object.fromEntries(LANGS.map((lang) => [lang.code, lang]));

/* `catalogue.json` porte un champ `author`, mais toutes les entrées n'en ont pas
   (Beowulf est anonyme). La maquette nomme l'absence au lieu de laisser un blanc. */
function authorOf(book) {
  return book.author || "Author unknown";
}

function hexToRgb(hex) {
  const value = hex.replace("#", "");
  return [
    parseInt(value.slice(0, 2), 16),
    parseInt(value.slice(2, 4), 16),
    parseInt(value.slice(4, 6), 16),
  ];
}

/* Compose the language tint over the paper, as §2.4 describes. */
function tint(hue, paper, weight) {
  const [r1, g1, b1] = hexToRgb(hue);
  const [r2, g2, b2] = hexToRgb(paper);
  const k = weight / 100;
  const channel = (a, b) => Math.round(a * k + b * (1 - k));
  return "rgb(" + channel(r1, r2) + ", " + channel(g1, g2) + ", " + channel(b1, b2) + ")";
}

function tokensFor(theme) {
  return {
    "--paper": theme.paper,
    "--surface": theme.surface,
    "--ink": theme.ink,
    "--muted": theme.muted,
    "--sep": theme.sep,
    "--hairline": theme.hairline,
    "--hairline-strong": theme.hairlineStrong,
    "--wash": theme.wash,
    "--hover-wash": theme.hoverWash,
    "--selected-wash": theme.selectedWash,
    "--red": theme.red,
    "--serif": SERIF,
    "--sans": SANS,
    "--density": "var(--ocd-tweak-density, 1)",
  };
}

/* ------------------------------ le catalogue ------------------------------ */

/* `synopsis` est la quatrième de couverture : le paragraphe qu'un lecteur
   s'attend à trouver au dos du livre, pas une promesse produit. Il est écrit
   ici parce que le `catalogue.json` embarqué ne transporte que langue, titre,
   auteur, attribution, texte et difficulté — pas encore de description. Ces
   résumés décrivent l'œuvre ; aucun ne la cite ni ne la juge. */
const BOOKS = [
  {
    id: "beowulf",
    title: "Beowulf",
    author: null,
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A hall stands new in the land of the Danes, and for twelve winters something has come to it at night. A young warrior crosses the sea with fourteen companions to keep watch. What he meets in the dark, and what follows him into it, outlasts every feast.",
  },
  {
    id: "cuore",
    title: "Cuore",
    author: "Edmondo De Amicis",
    lang: "it",
    source: "Liber Liber",
    licence: "CC BY-NC-SA",
    synopsis:
      "Turin, 1886. Enrico writes down his school year: a new master, the Calabrian boy in the back row, the comrades he fights with and forgives. Each month the master reads the class a tale, and Enrico's father adds his own note in the margin.",
  },
  {
    id: "frankenstein",
    title: "Frankenstein; or, The Modern Prometheus",
    author: "Mary Shelley",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A student of natural philosophy finds the principle of life and cannot leave it alone. He makes a man, and cannot bear to look at him. The creature goes into the world by himself, learns to read, and comes back to ask for what was never given.",
  },
  {
    id: "promessi",
    title: "I promessi sposi",
    author: "Alessandro Manzoni",
    lang: "it",
    source: "Liber Liber",
    licence: "CC BY-NC-SA",
    synopsis:
      "Lombardy, 1628. Two villagers are to be married on Saturday, and a man with soldiers has decided otherwise. Renzo and Lucia spend the year that follows on the roads, through famine, a priest's wavering conscience and a plague, with one promise still standing.",
  },
  {
    id: "piacere",
    title: "Il piacere",
    author: "Gabriele D'Annunzio",
    lang: "it",
    source: "Liber Liber",
    licence: "CC BY-NC-SA",
    synopsis:
      "Andrea Sperelli comes back to Rome to be cured of one woman and fixes on another. He is a man of taste in everything, and taste has no room in it for a person: a novel of drawing rooms, appetite, and the cost of being admired.",
  },
  {
    id: "commedia",
    title: "La divina commedia",
    author: "Dante Alighieri",
    lang: "it",
    source: "Liber Liber",
    licence: "CC BY-NC-SA",
    synopsis:
      "A man loses the right road in a dark wood at the middle of his life, and is met by a poet dead a thousand years. The journey runs down through the circles of Hell, up the terraces of Purgatory, and into a light he has no words for.",
  },
  {
    id: "pinocchio",
    title: "Le avventure di Pinocchio",
    author: "Carlo Collodi",
    lang: "it",
    source: "Liber Liber",
    licence: "CC BY-NC-SA",
    synopsis:
      "A talking piece of wood is carved into a puppet who runs off before the glue is dry. A cricket offers advice, a fox offers a fortune, and a child with blue hair keeps having to rescue him. His nose lengthens whenever he lies.",
  },
  {
    id: "meditations",
    title: "Meditations",
    author: "Marcus Aurelius",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "Notes a Roman emperor wrote to himself in the last decade of his life, much of it on campaign: on getting up in the morning, on what is and is not in his power, on the people he has to live with. He never expected anyone else to read them.",
  },
  {
    id: "pride",
    title: "Pride and Prejudice",
    author: "Jane Austen",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "Netherfield Park is let at last, and Mrs Bennet has five daughters and no intention of wasting the news. Elizabeth decides quickly what Mr Darcy is. He is slow to admit what she is. Two of the most stubborn people in England take their time.",
  },
  {
    id: "gatsby",
    title: "The Great Gatsby",
    author: "F. Scott Fitzgerald",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "Nick Carraway takes a small house on Long Island beside a man who gives parties nobody is invited to. Across the bay a green light burns at the end of a dock. Gatsby has been arranging something for five years, and this is the summer it comes due.",
  },
  {
    id: "timemachine",
    title: "The Time Machine",
    author: "H. G. Wells",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A dinner-party inventor arrives late, dishevelled, with a story his guests will not believe and a machine to prove it. He has been to the year 802,701 and found two peoples, one above ground and one below — and he has gone further than that.",
  },
  {
    id: "screw",
    title: "The Turn of the Screw",
    author: "Henry James",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A young woman takes a post in a country house, to look after two children whose guardian in London asks only that he never be troubled. The boy comes home dismissed from school for something no one will name, and the two servants who had the children before her are dead.",
  },
  {
    id: "oz",
    title: "The Wonderful Wizard of Oz",
    author: "L. Frank Baum",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A cyclone sets a grey house down in a country of bright fields, on top of someone. To get home, Dorothy has to walk to the Emerald City with three companions, each of them wanting one thing from a wizard nobody has ever seen.",
  },
  {
    id: "yellow",
    title: "The Yellow Wallpaper",
    author: "Charlotte Perkins Gilman",
    lang: "en",
    source: "Standard Ebooks",
    licence: "CC0",
    synopsis:
      "A doctor prescribes his wife three months of nothing: no writing, no visitors, no work. She is given the room at the top of the house, and the wallpaper in it — yellow, torn along the base — begins to move. She keeps writing anyway.",
  },
];

/* États amorcés pour la revue : un fichier déjà dans la bibliothèque, un échec,
   un téléchargement en cours. Le vrai client part de `catalogue.json`. */
const INITIAL_DOWNLOADS = {
  cuore: { status: "done", progress: 1 },
  frankenstein: { status: "failed", progress: 0 },
  pride: { status: "downloading", progress: 0.34 },
};

const SECTIONS = [
  { id: "catalogue", label: "Catalogue", icon: "book" },
  { id: "library", label: "Library", icon: "shelf" },
  { id: "vocabulary", label: "Vocabulary", icon: "card" },
  { id: "settings", label: "Settings", icon: "sliders" },
];

const NOTES = [
  {
    text: "Couverture dérivée du titre et de la langue : champ teinté, titre serif, code à deux lettres. Le code reste le signal — la couleur ne porte jamais d'information seule.",
    ref: "§2.4 · exception couleur",
  },
  {
    text: "La ligne entière est la cible : un tap ouvre la quatrième de couverture. Pas d'action concurrente sur le bord droit.",
    ref: "§7.9 · navigation",
  },
  {
    text: "Aucune icône de téléchargement sur la ligne. Le bord droit ne montre que le statut : pourcentage, coche, point d'échec.",
    ref: "§7.9 · révision",
  },
  {
    text: "Sur Android, la couverture partage sa bande avec le titre, l'auteur et la langue : trois lignes de métadonnées suffisent, la fiche se lit sans défiler, le synopsis prend ensuite toute la largeur.",
    ref: "§7.9 · fiche téléphone",
  },
  {
    text: "L'auteur est toujours nommé. Beowulf n'a pas d'auteur au catalogue : la fiche écrit « Author unknown » plutôt que de laisser un blanc sous le titre.",
    ref: "en attente · notices sans auteur",
  },
  {
    text: "La fiche porte un synopsis, pas une promesse produit. Il se lit comme une quatrième de couverture : serif, mesure de 46 caractères, lettrine, encre pleine. Les faits du catalogue passent après, le crédit de source ferme la page.",
    ref: "§7.9 · quatrième de couverture",
  },
  {
    text: "`catalogue.json` ne transporte pas encore de description : ces synopsis sont des résumés d'œuvres du domaine public, écrits pour la démonstration. Ils attendent un champ `description` produit par le pipeline.",
    ref: "en attente · pipeline",
  },
  {
    text: "Le téléchargement vit dans la barre d'action : plein encre au repos, progression chiffrée avec règle de 3 dp, « In your library », bloc d'échec bordé avec Retry et fermeture.",
    ref: "§7.9 · barre d'action",
    },
    {
      text: "Le bouton est seul dans la barre : aucune phrase d’accompagnement sous l'action. Une promesse produit n’a rien à faire sur une fiche de livre.",
      ref: "§7.9 · barre d'action",
    },
    { text: "Une seule action pleine encre par écran : dans la fiche le téléchargement la porte. Cancel, Back to the catalogue et Dismiss restent en texte souligné.", ref: "§7.9 · hiérarchie"
      },
      {
        text: "Toute la barre tient sur un seul axe centré : le bouton de téléchargement, l'en-tête et la piste de progression, Cancel, puis Retry et Dismiss. L'échec forme un bloc de 340 px centré, texte à gauche, actions au centre — aucun rattrapage de marge par état.",
        ref: "§7.9 · axe de la barre d'action"
  },
  {
    text: "Les chips de langue reprennent celles de la vue vocabulaire ; l'absence de résultat nomme la requête et propose de l'effacer.",
    ref: "§7.9 · filtres",
    },
    {
      text: "Chip de langue = chip de niveau : rayon 8 dp, pastille de la langue devant le nom, encre pleine derrière la chip active. Sur Android la rangée tient sur une ligne et défile ; à la souris, les chips passent à la ligne.",
      ref: "§7.4 · parité des chips",
    },
    {
      text: "Les filets se règlent sur le contenu : ils courent du bord de la couverture au bord du statut et ne ferment pas la dernière ligne. Le lavis de survol, lui, déborde de 10 dp le contenu, coins de 8 dp.",
      ref: "§8 · lignes et lavis",
    },
    { text: "Le synopsis reste une seule chaîne de texte : la lettrine est posée en CSS, donc le paragraphe se lit et se copie comme au dos du livre.", ref: "§7.9 · quatrième de couverture"
  },
  {
    text: "Échap ferme la fiche et rend le focus à la ligne d'origine ; la progression continue après le retour au catalogue.",
    ref: "accessibilité",
  },
  {
    text: "Licence par œuvre (CC0 / CC BY-NC-SA) affichée sur la fiche : le catalogue mêle deux licences.",
    ref: "docs/dependencies.md",
  },
];

/* -------------------------------- icônes --------------------------------- */

const ICON_PATHS = {
  book: "M4 4.5h5.2a2.8 2.8 0 0 1 2.8 2.8V20a2.4 2.4 0 0 0-2.4-2.4H4zM20 4.5h-5.2A2.8 2.8 0 0 0 12 7.3V20a2.4 2.4 0 0 1 2.4-2.4H20z",
  shelf: "M4 5h6v14H4zM14 5h6v14h-6zM4 12h16",
  card: "M4 7h16v10H4zM8 11h8M8 14h5",
  sliders: "M5 8h14M5 16h14M9 5.5v5M15 13.5v5",
  back: "M14.5 5 8 12l6.5 7",
  check: "M4.5 12.5 9 17 19.5 6.5",
  close: "M6 6l12 12M18 6 6 18",
  search: "M10.5 4.5a6 6 0 1 1 0 12 6 6 0 0 1 0-12zM15 15l4.5 4.5",
  download: "M12 4v10m0 0 4-4m-4 4-4-4M5 19h14",
};

function Icon({ name, size }) {
  const px = size || 16;
  return (
    <svg
      className="icon"
      width={px}
      height={px}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  );
}

/* -------------------------------- couverture ------------------------------ */

function Cover({ book, theme, tone, width }) {
  const lang = LANG[book.lang];
  const inkField = tone === "ink";
  const field = inkField ? theme.wash : tint(lang.hue, theme.paper, theme.coverMix);
  const spine = inkField ? theme.hairlineStrong : tint(lang.hue, theme.paper, theme.spineMix);
  const height = Math.round(width * 1.5);
  const title = book.title.replace("; or,", ",").split(";")[0];

  return (
    <span
      className="cover"
      data-cover={book.id}
      data-tone={tone}
      aria-hidden="true"
      style={{
        width: width + "px",
        height: height + "px",
        background: field,
        borderColor: theme.hairlineStrong,
      }}
    >
      <span className="cover-spine" style={{ background: spine }} />
      <span
        className="cover-title"
        style={{ fontSize: Math.max(8.5, width * 0.105) + "px", lineHeight: 1.22 }}
      >
        {title}
      </span>
      <span className="cover-code" style={{ fontSize: Math.max(9, width * 0.115) + "px" }}>
        {book.lang.toUpperCase()}
      </span>
    </span>
  );
}

/* -------------------------------- la ligne -------------------------------- */

function Row({ book, theme, tone, state, onOpen, width }) {
  const lang = LANG[book.lang];
  const pct = Math.round((state.progress || 0) * 100);
  const status =
    state.status === "done" ? "In your library" : state.status === "downloading" ? pct + " % downloaded" : state.status === "failed" ? "Download failed" : "Not downloaded";

  return (
    <li className="row" data-row={book.id} data-status={state.status}>
      <button
        type="button"
        className="row-hit"
        onClick={(event) => onOpen(book.id, event)}
        aria-label={book.title + ". " + authorOf(book) + ". " + lang.name + ". " + status}
      >
        <Cover book={book} theme={theme} tone={tone} width={width} />
        <span className="row-text">
          <span className="row-title">{book.title}</span>
          <span className="row-author">{authorOf(book)}</span>
          <span className="row-meta">
            {lang.name}
            <span className="dot" aria-hidden="true">
              ·
            </span>
            {state.status === "done" ? "Downloaded" : state.status === "downloading" ? "Downloading" : state.status === "failed" ? "Failed" : "Not downloaded"}
          </span>
        </span>
        <span className="row-status" aria-hidden="true">
          {state.status === "done" ? (
            <span className="status-check">
              <Icon name="check" size={15} />
            </span>
          ) : null}
          {state.status === "downloading" ? <span className="status-pct">{pct}%</span> : null}
          {state.status === "failed" ? <span className="status-fail" /> : null}
        </span>
      </button>
      {state.status === "downloading" ? (
        <span className="row-rule" aria-hidden="true">
          <span className="row-rule-fill" style={{ width: pct + "%" }} />
        </span>
      ) : null}
    </li>
  );
}

/* ------------------------- la quatrième de couverture --------------------- */

/* Le synopsis est composé comme du texte de livre, pas comme de l'interface :
   serif, mesure courte, lettrine. `lead` permet de montrer le paragraphe nu. */
function Synopsis({ text, lead }) {
  if (!text) return null;
  return (
    <p className="synopsis" data-lead={lead === "dropcap" ? "dropcap" : "plain"} data-synopsis>
      {text}
    </p>
  );
}

function ActionBar({ book, state, onDownload, onCancel, onDismiss, onBack }) {
  const pct = Math.round((state.progress || 0) * 100);

  return (
    <div className="action" data-action-bar data-status={state.status}>
      {state.status === "idle" ? (
        <div className="action-row">
          <button type="button" className="filled" onClick={() => onDownload(book.id)} data-download>
            Download
          </button>
          
        </div>
      ) : null}

      {state.status === "downloading" ? (
        <div className="action-col">
          <div className="action-head">
            <span className="action-label">Downloading</span>
            <span className="action-pct" data-progress>
              {pct} %
            </span>
          </div>
          <div
            className="progress-track"
            role="progressbar"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={pct}
            aria-label={"Download progress for " + book.title}
          >
            <span className="progress-fill" style={{ width: pct + "%" }} />
          </div>
          <button type="button" className="quiet" onClick={onCancel}>
            Cancel
          </button>
        </div>
      ) : null}

      {state.status === "done" ? (
        <div className="action-row">
          <span className="action-done">
            <span className="done-mark" aria-hidden="true">
              <Icon name="check" size={13} />
            </span>
            In your library
          </span>
          <button type="button" className="quiet" onClick={onBack}>
            Back to the catalogue
          </button>
          
        </div>
      ) : null}

      {state.status === "failed" ? (
        <div className="fail">
          <p className="fail-text">Download failed. Check the connection and try again.</p>
          <div className="fail-actions">
            <button type="button" className="filled small" onClick={() => onDownload(book.id)}>
              Retry
            </button>
            <button type="button" className="quiet" onClick={() => onDismiss(book.id)}>
              Dismiss
            </button>
          </div>
        </div>
      ) : null}
    </div>
  );
}

function DetailView({ book, state, theme, tone, variant, synopsisLead, onBack, onDownload, onCancel, onDismiss }) {
  const lang = LANG[book.lang];
  const backRef = React.useRef(null);

  React.useEffect(() => {
    if (backRef.current) backRef.current.focus();
  }, [book.id]);

  return (
    <div className="detail" data-detail={book.id}>
      <div className="detail-bar">
        <button type="button" className="back" onClick={onBack} ref={backRef} data-back>
          <Icon name="back" size={16} />
          <span>Catalogue</span>
        </button>
      </div>

      <div className="detail-scroll">
        <div className="detail-sheet">
          <span className="shelf">
            <span className="shelf-rule" aria-hidden="true" />
            <Cover book={book} theme={theme} tone={tone} width={variant === "desktop" ? 180 : 104} />
          </span>

          {/* Titre, auteur et langue tiennent dans la bande de la couverture :
              la fiche se lit sans défiler sur un téléphone. */}
          <div className="detail-meta">
            <h3 className="detail-title">{book.title}</h3>
            <p className="detail-author">{authorOf(book)}</p>
            <p className="detail-langline">
              {lang.name}
              <span className="detail-lang-code">{book.lang.toUpperCase()}</span>
            </p>
          </div>

          <div className="detail-text">
            <Synopsis text={book.synopsis} lead={synopsisLead} />

            <dl className="facts">
              <div>
                <dt>Source</dt>
                <dd>{book.source}</dd>
              </div>
              <div>
                <dt>Licence</dt>
                <dd>{book.licence}</dd>
              </div>
            </dl>

            <p className="detail-credit">
              {book.author ? "Text by " + book.author + ". " : ""}
              Public domain edition; meanings from Wiktionary under CC BY-SA 4.0.
            </p>
          </div>
        </div>
      </div>

      <ActionBar
        book={book}
        state={state}
        onDownload={onDownload}
        onCancel={onCancel}
        onDismiss={onDismiss}
        onBack={onBack}
      />
    </div>
  );
}

/* ------------------------------ le corps d'écran -------------------------- */

function CatalogueBody({ variant, theme, tone, synopsisLead, query, onQuery, langs, onToggleLang, downloads, onOpen, onClose, onDownload, onCancel, onDismiss, openId }) {
  const inputRef = React.useRef(null);
  const rowsRef = React.useRef({});
  const openBook = BOOKS.find((book) => book.id === openId) || null;
  const state = (id) => downloads[id] || { status: "idle", progress: 0 };

  const visible = BOOKS.filter((book) => {
    if (!langs.includes(book.lang)) return false;
    if (!query.trim()) return true;
    const haystack = (book.title + " " + authorOf(book)).toLowerCase();
    return haystack.includes(query.trim().toLowerCase());
  });

  React.useEffect(() => {
    if (!openBook) return undefined;
    const onKey = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
      }
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [openBook, onClose]);

  const closeDetail = () => {
    const id = openId;
    onClose();
    window.setTimeout(() => {
      const row = rowsRef.current[id];
      if (row) row.focus();
    }, 0);
  };

  return (
    <div className="body" data-lane={variant}>
      {openBook ? (
        <DetailView
          book={openBook}
          state={state(openBook.id)}
          theme={theme}
          tone={tone}
          variant={variant}
          synopsisLead={synopsisLead}
          onBack={closeDetail}
          onDownload={onDownload}
          onCancel={() => onCancel(openBook.id)}
          onDismiss={onDismiss}
        />
      ) : (
        <div className="catalogue">
          <div className="appbar">
            <div className="appbar-head">
              <h2 className="screen-title">Catalogue</h2>
              <span className="screen-count">
                {visible.length} / {BOOKS.length}
              </span>
            </div>

            <div className="search">
              <Icon name="search" size={15} />
              <input
                id={"search-" + variant}
                ref={inputRef}
                value={query}
                aria-label="Search titles and authors"
                placeholder="Search titles and authors"
                autoComplete="off"
                onChange={(event) => onQuery(event.target.value)}
              />
              {query ? (
                <button
                  type="button"
                  className="search-clear"
                  onClick={() => {
                    onQuery("");
                    if (inputRef.current) inputRef.current.focus();
                  }}
                  aria-label="Clear search"
                >
                  <Icon name="close" size={13} />
                </button>
              ) : null}
            </div>

            <div className="chips" role="group" aria-label="Languages">
              {LANGS.filter((lang) => lang.code === "en" || lang.code === "it").map((lang) => {
                const on = langs.includes(lang.code);
                return (
                  <button
                    key={lang.code}
                    type="button"
                    className="chip"
                    data-chip={lang.code}
                    aria-pressed={on}
                    onClick={() => onToggleLang(lang.code)}
                  >
                    {lang.name}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="list-scroll">
            <ul className="shelf-list" aria-label="Catalogue">
              {visible.map((book) => (
                <Row
                  key={book.id}
                  book={book}
                  theme={theme}
                  tone={tone}
                  state={state(book.id)}
                  width={variant === "desktop" ? 52 : 48}
                  onOpen={(id, event) => {
                    rowsRef.current[id] = event && event.currentTarget ? event.currentTarget : null;
                    onOpen(id);
                  }}
                />
              ))}
            </ul>

            {visible.length === 0 ? (
              <div className="empty">
                <p className="empty-title">No book matches “{query.trim()}”.</p>
                <p className="empty-body">
                  The catalogue holds {BOOKS.length} books; search looks at titles and authors.
                </p>
                <button
                  type="button"
                  className="link"
                  onClick={() => {
                    onQuery("");
                    if (inputRef.current) inputRef.current.focus();
                  }}
                >
                  Clear search
                </button>
              </div>
            ) : null}
          </div>
        </div>
      )}
    </div>
  );
}

/* -------------------------------- les coques ------------------------------ */

function Phone({ theme, ...rest }) {
  return (
    <div className="device" data-lane="phone" data-screen="catalogue" style={tokensFor(theme)}>
      <div className="statusbar" aria-hidden="true">
        <span>9:41</span>
        <span className="status-icons">
          <span className="bar" />
          <span className="bar" />
          <span className="battery" />
        </span>
      </div>
      <CatalogueBody variant="phone" theme={theme} {...rest} />
      <span className="device-bar" aria-hidden="true" />
    </div>
  );
}

function Desktop({ theme, ...rest }) {
  return (
    <div className="window" data-lane="desktop" data-screen="catalogue" style={tokensFor(theme)}>
      <aside className="rail">
        <div className="rail-brand">Lekto</div>
        <nav aria-label="Sections" className="rail-nav">
          {SECTIONS.map((section) => (
            <button
              key={section.id}
              type="button"
              className="rail-item"
              aria-current={section.id === "catalogue" ? "page" : undefined}
              onClick={() => rest.onSection(section)}
            >
              <Icon name={section.icon} size={18} />
              <span>{section.label}</span>
            </button>
          ))}
        </nav>
        <p className="rail-foot">Local-first library</p>
      </aside>
      <div className="win-main">
        <CatalogueBody variant="desktop" theme={theme} {...rest} />
      </div>
    </div>
  );
}

/* -------------------------------- la planche ------------------------------ */

function Segmented({ label, options, value, onChange, dataKey }) {
  return (
    <div className="control-group">
      <span className="control-label">{label}</span>
      <div className="seg" role="group" aria-label={label}>
        {options.map((option) => (
          <button
            key={option.value}
            type="button"
            data-control={dataKey + "-" + option.value}
            aria-pressed={value === option.value}
            onClick={() => onChange(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>
    </div>
  );
}

function App() {
  const tweak = TWEAK_DEFAULTS;
  const [themeId, setThemeId] = React.useState("light");
  const [lane, setLane] = React.useState("both");
  const [query, setQuery] = React.useState("");
  const [langs, setLangs] = React.useState(["en", "it"]);
  const [downloads, setDownloads] = React.useState(INITIAL_DOWNLOADS);
  const [openId, setOpenId] = React.useState(null);
  const [tone, setTone] = React.useState(tweak.coverTone);
  const [synopsisLead, setSynopsisLead] = React.useState(tweak.synopsisLead);
  const [notesOn, setNotesOn] = React.useState(tweak.notes);
  const [notice, setNotice] = React.useState("");
  const [announcement, setAnnouncement] = React.useState("");
  const timers = React.useRef({});

  React.useEffect(() => {
    const running = timers.current;
    return () => {
      Object.keys(running).forEach((key) => window.clearInterval(running[key]));
    };
  }, []);

  const announce = React.useCallback((message) => {
    setAnnouncement("");
    window.setTimeout(() => setAnnouncement(message), 40);
  }, []);

  const startDownload = React.useCallback(
    (id, from, silent) => {
      const book = BOOKS.find((item) => item.id === id);
      const start = typeof from === "number" ? from : 0.02;
      if (timers.current[id]) window.clearInterval(timers.current[id]);
      setDownloads((prev) => ({ ...prev, [id]: { status: "downloading", progress: start } }));
      if (!silent) announce("Download started.");

      timers.current[id] = window.setInterval(() => {
        setDownloads((prev) => {
          const current = prev[id] || { status: "idle", progress: 0 };
          const next = current.progress + 0.11;
          if (next >= 1) {
            window.clearInterval(timers.current[id]);
            delete timers.current[id];
            announce((book ? book.title : "The book") + " is in your library.");
            return { ...prev, [id]: { status: "done", progress: 1 } };
          }
          return { ...prev, [id]: { status: "downloading", progress: next } };
        });
      }, 280);
    },
    [announce]
  );

  /* Un téléchargement amorcé pour la revue doit vraiment progresser. */
  React.useEffect(() => {
    Object.keys(INITIAL_DOWNLOADS).forEach((id) => {
      if (INITIAL_DOWNLOADS[id].status === "downloading") {
        startDownload(id, INITIAL_DOWNLOADS[id].progress, true);
      }
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const cancelDownload = React.useCallback(
    (id) => {
      if (timers.current[id]) {
        window.clearInterval(timers.current[id]);
        delete timers.current[id];
      }
      setDownloads((prev) => ({ ...prev, [id]: { status: "idle", progress: 0 } }));
      announce("Download cancelled.");
    },
    [announce]
  );

  const dismissFailure = React.useCallback(
    (id) => {
      setDownloads((prev) => ({ ...prev, [id]: { status: "idle", progress: 0 } }));
      announce("Failure dismissed.");
    },
    [announce]
  );

  const toggleLang = React.useCallback((code) => {
    setLangs((prev) => {
      if (prev.includes(code)) {
        if (prev.length === 1) return prev;
        return prev.filter((item) => item !== code);
      }
      return prev.concat(code);
    });
  }, []);

  const selectSection = React.useCallback((section) => {
    if (section.id === "catalogue") {
      setNotice("");
      return;
    }
    setNotice(
      section.label + " n'est pas dessinée ici : cette maquette couvre la vue Catalogue (issue #357)."
    );
  }, []);

  const reset = () => {
    Object.keys(timers.current).forEach((key) => window.clearInterval(timers.current[key]));
    timers.current = {};
    setThemeId("light");
    setLane("both");
    setQuery("");
    setLangs(["en", "it"]);
    setDownloads(INITIAL_DOWNLOADS);
    setOpenId(null);
    setTone(tweak.coverTone);
    setSynopsisLead(tweak.synopsisLead);
    setNotesOn(tweak.notes);
    setNotice("");
    setAnnouncement("");
    Object.keys(INITIAL_DOWNLOADS).forEach((id) => {
      if (INITIAL_DOWNLOADS[id].status === "downloading") {
        startDownload(id, INITIAL_DOWNLOADS[id].progress, true);
      }
    });
  };

  const theme = THEMES[themeId];
  const shared = {
    theme: theme,
    tone: tone,
    synopsisLead: synopsisLead,
    query: query,
    onQuery: setQuery,
    langs: langs,
    onToggleLang: toggleLang,
    downloads: downloads,
    onOpen: setOpenId,
    onClose: () => setOpenId(null),
    onDownload: startDownload,
    onCancel: cancelDownload,
    onDismiss: dismissFailure,
    onSection: selectSection,
    openId: openId,
  };

  return (
    <div className={"board canvas-" + tweak.canvasTone}>
      <style>{CSS}</style>

      <header className="board-head">
        <div className="board-id">
          <span className="eyebrow">Lekto · maquette issue #357</span>
          <h1 className="board-title">Maquette Catalogue</h1>
          <p className="board-sub">
            Des couvertures sur l'étagère, une ligne qui est la cible, et une quatrième de couverture
            qui porte le synopsis et le téléchargement. Contenu de démonstration : œuvres du domaine
            public.
          </p>
        </div>
        <div className="board-controls">
          <Segmented
            label="Papier"
            dataKey="ctrl-theme"
            value={themeId}
            onChange={setThemeId}
            options={[
              { value: "light", label: "Clair" },
              { value: "sepia", label: "Sépia" },
              { value: "dark", label: "Nuit" },
            ]}
          />
          <Segmented
            label="Format"
            dataKey="ctrl-lane"
            value={lane}
            onChange={setLane}
            options={[
              { value: "both", label: "Les deux" },
              { value: "phone", label: "Téléphone" },
              { value: "desktop", label: "Bureau" },
            ]}
          />
          <Segmented
            label="Couvertures"
            dataKey="ctrl-tone"
            value={tone}
            onChange={setTone}
            options={[
              { value: "hue", label: "Teinte" },
              { value: "ink", label: "Encre" },
            ]}
          />
          <Segmented
            label="Synopsis"
            dataKey="ctrl-synopsis"
            value={synopsisLead}
            onChange={setSynopsisLead}
            options={[
              { value: "dropcap", label: "Lettrine" },
              { value: "plain", label: "Plein" },
            ]}
          />
          <Segmented
            label="Notes"
            dataKey="ctrl-notes"
            value={notesOn ? "on" : "off"}
            onChange={(value) => setNotesOn(value === "on")}
            options={[
              { value: "on", label: "Visibles" },
              { value: "off", label: "Masquées" },
            ]}
          />
          <div className="control-group">
            <span className="control-label">État de la maquette</span>
            <button type="button" className="reset" onClick={reset}>
              Réinitialiser
            </button>
          </div>
        </div>
      </header>

      {notice ? (
        <p className="notice" role="status">
          {notice}
        </p>
      ) : null}

      <div className={"work" + (notesOn ? "" : " no-notes")}>
        <div className="lanes" data-lane-filter={lane}>
          {lane !== "desktop" ? <Phone {...shared} /> : null}
          {lane !== "phone" ? <Desktop {...shared} /> : null}
        </div>

        {notesOn ? (
          <aside className="notes" aria-label="Lecture de la spec">
            <h2 className="notes-title">Lecture de la spec</h2>
            <ol className="notes-list">
              {NOTES.map((note) => (
                <li key={note.ref + note.text.slice(0, 12)}>
                  <p className="notes-text">{note.text}</p>
                  <p className="notes-ref">{note.ref}</p>
                </li>
              ))}
            </ol>
            <p className="notes-foot">
              Synopses de démonstration : résumés d'œuvres du domaine public, à remplacer par le champ
              <code> description </code> du catalogue. Téléchargements simulés en mémoire — rien n'est
              envoyé ni conservé.
            </p>
          </aside>
        ) : null}
      </div>

      <p className="caption-hint">
        Un tap sur une ligne ouvre la quatrième de couverture : le titre, l'auteur et la langue tiennent
        à droite de la couverture, puis le synopsis et les faits du catalogue, avant le téléchargement
        depuis la barre d'action. Cuore est déjà dans la bibliothèque, Frankenstein en échec, Pride and
        Prejudice en cours.
      </p>

      <p className="sr-only" role="status" aria-live="polite" data-live>
        {announcement}
      </p>
    </div>
  );
}

/* --------------------------------- styles --------------------------------- */

const CSS = `
  *, *::before, *::after { box-sizing: border-box; }
  html, body { margin: 0; }
  body { background: #EDE9E2; }

  .board {
    min-height: 100vh;
    padding: 40px 40px 56px;
    background: var(--canvas);
    color: #1C1A17;
    font-family: ${SANS};
    -webkit-font-smoothing: antialiased;
  }
  .canvas-studio { --canvas: #EDE9E2; }
  .canvas-paper { --canvas: #FAF7F2; }

  .sr-only {
    position: absolute;
    width: 1px; height: 1px;
    padding: 0; margin: -1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    white-space: nowrap;
    border: 0;
  }

  /* -------------------------------- entête -------------------------------- */
  .board-head {
    display: flex;
    flex-wrap: wrap;
    gap: 24px 40px;
    align-items: flex-end;
    justify-content: space-between;
    max-width: 1480px;
    margin: 0 auto 28px;
  }
  .board-id { max-width: 620px; }
  .eyebrow {
    display: block;
    font-size: 10.5px;
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: #6B6357;
  }
  .board-title {
    margin: 8px 0 0;
    font-family: ${SERIF};
    font-size: 42px;
    line-height: 1.02;
    font-weight: 700;
    letter-spacing: -0.015em;
  }
  .board-sub {
    margin: 12px 0 0;
    max-width: 56ch;
    font-size: 13.5px;
    line-height: 1.6;
    color: #4A443B;
    text-wrap: pretty;
  }

  .board-controls {
    display: flex;
    flex-wrap: wrap;
    gap: 14px 22px;
    align-items: flex-end;
    justify-content: flex-end;
  }
  .control-group { display: flex; flex-direction: column; gap: 6px; }
  .control-label {
    font-size: 9.5px;
    letter-spacing: 0.13em;
    text-transform: uppercase;
    color: #6B6357;
  }
  .seg {
    display: inline-flex;
    border: 1px solid #CFC6B7;
    border-radius: 7px;
    overflow: hidden;
    background: #F7F4EE;
  }
  .seg button {
    border: 0;
    border-right: 1px solid #DED6C8;
    background: transparent;
    color: #3B362E;
    font: inherit;
    font-size: 12px;
    padding: 7px 11px;
    cursor: pointer;
  }
  .seg button:last-child { border-right: 0; }
  .seg button[aria-pressed="true"] { background: #1C1A17; color: #FAF7F2; }
  .seg button:focus-visible { outline: 2px solid #1C1A17; outline-offset: -3px; }
  .seg button:hover:not([aria-pressed="true"]) { background: rgba(28, 26, 23, 0.06); }
  .reset {
    border: 1px solid #CFC6B7;
    border-radius: 7px;
    background: #F7F4EE;
    color: #1C1A17;
    font: inherit;
    font-size: 12px;
    padding: 7px 12px;
    cursor: pointer;
  }
  .reset:focus-visible { outline: 2px solid #1C1A17; outline-offset: 2px; }

  .notice {
    max-width: 1480px;
    margin: 0 auto 18px;
    padding: 10px 14px;
    border: 1px solid #CFC6B7;
    border-radius: 8px;
    background: #F7F4EE;
    font-size: 12.5px;
    color: #3B362E;
  }

  /* -------------------------------- planche ------------------------------- */
  .work {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 320px;
    gap: 40px;
    align-items: start;
    max-width: 1480px;
    margin: 0 auto;
  }
  .work.no-notes { grid-template-columns: minmax(0, 1fr); }
  .lanes {
    display: flex;
    flex-wrap: wrap;
    gap: 40px;
    align-items: flex-start;
    justify-content: center;
  }
  .lanes[data-lane-filter="phone"] { justify-content: center; }
  .lanes[data-lane-filter="desktop"] { justify-content: center; }

  /* -------------------------------- téléphone ----------------------------- */
  .device {
    position: relative;
    width: 360px;
    height: 784px;
    flex: 0 0 auto;
    border-radius: 32px;
    border: 1px solid #CFC6B7;
    background: var(--paper);
    color: var(--ink);
    box-shadow: 0 24px 50px -30px rgba(0, 0, 0, 0.5);
    overflow: hidden;
    display: flex;
    flex-direction: column;
    font-family: var(--sans);
  }
  .statusbar {
    position: relative;
    z-index: 2;
    height: 34px;
    flex: 0 0 34px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 22px;
    font-size: 11.5px;
    font-variant-numeric: tabular-nums;
    color: var(--ink);
    opacity: 0.82;
  }
  .status-icons { display: inline-flex; align-items: flex-end; gap: 4px; }
  .bar { width: 3px; height: 7px; background: currentColor; border-radius: 1px; }
  .bar + .bar { height: 10px; }
  .battery {
    width: 18px; height: 9px;
    border: 1px solid currentColor;
    border-radius: 2px;
    position: relative;
    margin-left: 3px;
  }
  .battery::after {
    content: "";
    position: absolute;
    inset: 2px 6px 2px 2px;
    background: currentColor;
    border-radius: 1px;
  }
  .device-bar {
    position: absolute;
    bottom: 8px;
    left: 50%;
    transform: translateX(-50%);
    width: 112px;
    height: 4px;
    border-radius: 2px;
    background: var(--ink);
    opacity: 0.22;
  }

  /* -------------------------------- bureau -------------------------------- */
  .window {
    display: flex;
    width: 1040px;
    height: 660px;
    flex: 0 0 auto;
    border-radius: 16px;
    overflow: hidden;
    background: var(--paper);
    color: var(--ink);
    border: 1px solid var(--sep);
    box-shadow: 0 26px 60px -34px rgba(0, 0, 0, 0.45);
    font-family: var(--sans);
  }
  .rail {
    width: 232px;
    flex: 0 0 auto;
    border-right: 1px solid var(--hairline);
    padding: calc(26px * var(--density)) 18px 22px;
    display: flex;
    flex-direction: column;
    gap: 24px;
  }
  .rail-brand { font-family: var(--serif); font-size: 19px; font-weight: 700; letter-spacing: -0.01em; }
  .rail-nav { display: flex; flex-direction: column; gap: 2px; }
  .rail-item {
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    padding: 9px 12px;
    border: 0;
    border-radius: 8px;
    background: transparent;
    color: var(--muted);
    font: inherit;
    font-size: 13.5px;
    text-align: left;
    cursor: pointer;
  }
  .rail-item:hover { background: var(--hover-wash); color: var(--ink); }
  .rail-item[aria-current="page"] { background: var(--wash); color: var(--ink); font-weight: 600; }
  .rail-item:focus-visible { outline: 2px solid var(--ink); outline-offset: -2px; }
  .rail-foot {
    margin: auto 0 0;
    font-size: 10.5px;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--muted);
  }
  .win-main { flex: 1 1 auto; min-width: 0; display: flex; }

  /* -------------------------------- le corps ------------------------------ */
  .body {
    flex: 1 1 auto;
    min-width: 0;
    min-height: 0;
    display: flex;
    flex-direction: column;
    position: relative;
  }
  .body[data-lane="desktop"] { background: var(--paper); }
  .catalogue { display: flex; flex-direction: column; min-height: 0; flex: 1 1 auto; }

  .appbar {
    flex: 0 0 auto;
    padding: calc(16px * var(--density)) 20px 12px;
    border-bottom: 1px solid var(--hairline);
  }
  .body[data-lane="desktop"] .appbar { padding: calc(24px * var(--density)) 32px 14px; }
  .appbar-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
  .screen-title {
    margin: 0;
    font-family: var(--serif);
    font-size: 27px;
    line-height: 1.1;
    font-weight: 700;
    letter-spacing: -0.012em;
  }
  .body[data-lane="desktop"] .screen-title { font-size: 30px; }
  .screen-count {
    font-size: 11px;
    letter-spacing: 0.04em;
    color: var(--muted);
    font-variant-numeric: tabular-nums;
  }

  .search {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 12px;
    padding: 0 10px;
    height: 36px;
    border-radius: 8px;
    background: var(--surface);
    color: var(--muted);
  }
  .search input {
    flex: 1 1 auto;
    height: 100%;
    min-width: 0;
    border: 0;
    background: transparent;
    color: var(--ink);
    font: inherit;
    font-size: 13px;
    padding: 0;
  }
  .search input::placeholder { color: var(--muted); opacity: 0.85; }
  .search input:focus { outline: none; }
  .search:focus-within { outline: 2px solid var(--ink); outline-offset: 1px; }
  .search-clear {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 22px; height: 22px;
    border: 0;
    border-radius: 50%;
    background: transparent;
    color: var(--muted);
    cursor: pointer;
  }
  .search-clear:hover { background: var(--hover-wash); color: var(--ink); }
  .search-clear:focus-visible { outline: 2px solid var(--ink); outline-offset: 1px; }

  .chips { display: flex; align-items: center; gap: 6px; margin-top: 10px; flex-wrap: wrap; }
  .chip {
    border: 1px solid var(--sep);
    border-radius: 8px;
    background: transparent;
    color: var(--ink);
    font: inherit;
    font-size: 11.5px;
    padding: 5px 11px;
    cursor: pointer;
  }
  .chip[aria-pressed="true"] { background: var(--ink); border-color: var(--ink); color: var(--paper); }
  .chip:hover:not([aria-pressed="true"]) { background: var(--hover-wash); }
  .chip:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
    /* Parité avec les chips de niveau de la vue vocabulaire : rayon 8 dp, pastille
       de la langue devant le nom, encre pleine derrière la chip active. */
    .chip {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      flex: 0 0 auto;
      min-height: 32px;
      padding: 0 12px;
      font-size: 12px;
    }
    .chip::before {
      content: "";
      width: 7px; height: 7px;
      flex: 0 0 auto;
      border-radius: 50%;
    }
    .chip[aria-pressed="true"]::before { box-shadow: 0 0 0 1.5px var(--paper); }
    ${LANGS.map((lang) => ".chip[data-chip=\"" + lang.code + "\"]::before { background: " + lang.hue + "; }").join("\n    ")}
    /* Android : une seule ligne qui défile ; la chip coupée dit qu'elle défile (§7.4). */
    .body[data-lane="phone"] .chips {
      flex-wrap: nowrap;
      overflow-x: auto;
      overflow-y: hidden;
      margin-inline: -20px;
      padding: 4px 20px 3px;
      scrollbar-width: none;
    }
    .body[data-lane="phone"] .chips::-webkit-scrollbar { display: none; }

  .list-scroll { flex: 1 1 auto; min-height: 0; overflow-y: auto; overscroll-behavior: contain; }
  .shelf-list { list-style: none; margin: 0; padding: 0 20px; }
    .body[data-lane="desktop"] .shelf-list { padding: 0 32px; }

  .row { position: relative; }
    /* Le filet se règle sur le contenu, pas sur l'écran : il part du bord de la
       couverture et s'arrête au bord du statut. Il sépare deux lignes et n'en
       ferme pas la dernière. */
    .row:not(:last-child)::after {
      content: "";
      position: absolute;
      left: 0; right: 0; bottom: 0;
      height: 1px;
      background: var(--hairline);
    }
    /* Le filet ne sépare que deux lignes : la dernière ne ferme pas la liste. */
  .row-hit {
    display: flex;
    align-items: center;
    gap: 12px;
    width: 100%;
    /* Le lavis de survol déborde de 10 dp le contenu, coins de 8 dp (§8). */
    width: calc(100% + 20px);
    margin: 0 -10px;
    padding: calc(11px * var(--density)) 10px;
    border-radius: 8px;
    border: 0;
    background: transparent;
    color: var(--ink);
    font: inherit;
    text-align: left;
    cursor: pointer;
  }
  .body[data-lane="desktop"] .row-hit { gap: 14px; }
  .row-hit:hover { background: var(--hover-wash); }
  .row-hit:focus-visible { outline: 2px solid var(--ink); outline-offset: -2px; }

  .row-text { display: flex; flex-direction: column; gap: 3px; min-width: 0; flex: 1 1 auto; }
  .row-title {
    font-family: var(--serif);
    font-size: 15.5px;
    line-height: 1.25;
    font-weight: 600;
    letter-spacing: -0.005em;
    text-wrap: balance;
  }
  .body[data-lane="desktop"] .row-title { font-size: 16.5px; }
  .row-author { font-size: 11.5px; color: var(--muted); }
  .row-meta { font-size: 10.5px; letter-spacing: 0.04em; color: var(--muted); display: flex; gap: 6px; }
  .dot { opacity: 0.6; }

  .row-status {
    flex: 0 0 auto;
    display: inline-flex;
    align-items: center;
    justify-content: flex-end;
    min-width: 34px;
    color: var(--muted);
  }
  .status-check { display: inline-flex; color: var(--ink); }
  .status-pct { font-size: 11.5px; font-variant-numeric: tabular-nums; color: var(--ink); }
  .status-fail {
    width: 7px; height: 7px;
    border-radius: 50%;
    background: var(--red);
    display: inline-block;
  }
  .row-rule {
    position: absolute;
    left: 0; right: 0; bottom: 0;
    height: 3px;
    background: var(--hairline);
    display: block;
  }
  .body[data-lane="desktop"] .row-rule { left: 0; right: 0; }
  .row-rule-fill { display: block; height: 3px; background: var(--ink); transition: width 220ms linear; }

  /* -------------------------------- couverture ---------------------------- */
  .cover {
    position: relative;
    flex: 0 0 auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: space-between;
    padding: 10px 8px 8px 14px;
    border: 1px solid var(--hairline-strong);
    border-radius: 2px;
    overflow: hidden;
    color: var(--ink);
  }
  .cover-spine { position: absolute; left: 0; top: 0; bottom: 0; width: 5px; opacity: 0.9; }
  .cover-title {
    font-family: var(--serif);
    font-weight: 700;
    text-align: center;
    letter-spacing: -0.005em;
    overflow: hidden;
    display: -webkit-box;
    -webkit-line-clamp: 4;
    -webkit-box-orient: vertical;
    text-wrap: balance;
  }
  .cover-code { letter-spacing: 0.14em; font-weight: 600; opacity: 0.72; }

  .shelf { position: relative; display: block; flex: 0 0 auto; padding-bottom: 8px; }
  .shelf-rule {
    position: absolute;
    left: -6px; right: -6px; bottom: 0;
    height: 1px;
    background: var(--sep);
  }

  /* ------------------------------- la fiche ------------------------------- */
  .detail { display: flex; flex-direction: column; flex: 1 1 auto; min-height: 0; animation: fade 180ms ease-out; }
  @keyframes fade { from { opacity: 0; transform: translateY(4px); } to { opacity: 1; transform: none; } }
  .detail-bar {
    flex: 0 0 auto;
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 20px 8px;
    border-bottom: 1px solid var(--hairline);
  }
  .body[data-lane="desktop"] .detail-bar { padding: 20px 32px 14px; }
  .back {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    border: 0;
    border-radius: 7px;
    background: transparent;
    color: var(--ink);
    font: inherit;
    font-size: 12.5px;
    padding: 6px 8px 6px 4px;
    cursor: pointer;
  }
  .back:hover { background: var(--hover-wash); }
  .back:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }

  .detail-scroll { flex: 1 1 auto; min-height: 0; overflow-y: auto; padding: 16px 20px 20px; }
  .body[data-lane="desktop"] .detail-scroll { padding: 22px 32px 24px; }

  /* Téléphone : la couverture partage sa bande avec titre, auteur et langue.
     Bureau : la couverture reste en colonne, le texte à sa droite. */
  .detail-sheet {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    column-gap: 15px;
    row-gap: 18px;
    align-items: start;
  }
  .detail-sheet > .shelf { grid-column: 1; grid-row: 1; justify-self: start; }
  .detail-meta { grid-column: 2; grid-row: 1; min-width: 0; }
  .detail-text { grid-column: 1 / -1; grid-row: 2; min-width: 0; width: 100%; }
  .body[data-lane="desktop"] .detail-sheet {
    grid-template-columns: 180px minmax(0, 1fr);
    column-gap: 32px;
  }
  .body[data-lane="desktop"] .detail-sheet > .shelf { grid-row: 1 / span 2; }
  .body[data-lane="desktop"] .detail-meta { grid-column: 2; grid-row: 1; }
  .body[data-lane="desktop"] .detail-text { grid-column: 2; grid-row: 2; }

  .detail-title {
    margin: 0;
    font-family: var(--serif);
    font-size: 20px;
    line-height: 1.16;
    font-weight: 700;
    letter-spacing: -0.015em;
    text-wrap: balance;
  }
  .body[data-lane="desktop"] .detail-title { font-size: 27px; }
  .detail-author {
    margin: 6px 0 0;
    font-size: 12.5px;
    line-height: 1.4;
    color: var(--ink);
    opacity: 0.78;
  }
  .detail-langline {
    display: flex;
    align-items: baseline;
    gap: 7px;
    margin: 10px 0 0;
    font-size: 9.5px;
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--muted);
  }
  .detail-lang-code { font-weight: 700; color: var(--ink); letter-spacing: 0.14em; }

  /* Le synopsis : composition de livre — serif, mesure courte, lettrine. */
  .synopsis {
    margin: 0;
    max-width: 46ch;
    font-family: var(--serif);
    font-size: 15px;
    line-height: 1.62;
    color: var(--ink);
    text-wrap: pretty;
  }
  .body[data-lane="desktop"] .synopsis { font-size: 15.5px; max-width: 54ch; }
  /* Lettrine posée en CSS : le texte reste une seule chaîne lisible. */
  .synopsis[data-lead="dropcap"]::first-letter {
    float: left;
    margin: 3px 7px 0 0;
    font-size: 2.7em;
    line-height: 0.76;
    font-weight: 700;
  }

  .facts {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(104px, 1fr));
    gap: 14px 20px;
    margin: 18px 0 0;
    padding-top: 14px;
    border-top: 1px solid var(--hairline);
  }
  .facts dt {
    font-size: 9.5px;
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--muted);
  }
  .facts dd { margin: 3px 0 0; font-size: 12.5px; color: var(--ink); }
  .detail-credit {
    margin: 14px 0 0;
    font-size: 11px;
    line-height: 1.55;
    color: var(--muted);
    max-width: 52ch;
  }

  /* ------------------------------ barre d'action -------------------------- */
  /* Une seule règle de centrage pour la barre : le bouton plein, la piste, la
     paire d'échec et la rangée de fin partagent le même axe. Toute action ajoutée
     à un état hérite de cet axe — pas de marge de rattrapage par état. */
  .action {
    flex: 0 0 auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    border-top: 1px solid var(--hairline);
    background: var(--paper);
    padding: 12px 20px 16px;
  }
  .body[data-lane="desktop"] .action { padding: 16px 32px 22px; }
  .body[data-lane="phone"] .action { padding-bottom: 24px; }
  /* Le bloc de contenu est centré, son texte reste aligné à gauche. */
  .action-row {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: center;
    gap: 12px;
    width: 100%;
  }
  .action-col {
    display: flex;
    flex-direction: column;
    gap: 8px;
    align-items: center;
    width: 100%;
    max-width: 340px;
  }
      /* Aucune note sous l'action : le bouton porte seul la barre. */
    .body[data-lane="phone"] .action-row .filled { min-width: 176px; }

  .filled {
    border: 0;
    border-radius: 8px;
    background: var(--ink);
    color: var(--paper);
    font: inherit;
    font-size: 13px;
    font-weight: 600;
    letter-spacing: 0.01em;
    padding: 11px 22px;
    cursor: pointer;
    min-width: 148px;
  }
  .filled.small { min-width: 0; padding: 8px 16px; font-size: 12.5px; }
  .filled:hover { opacity: 0.9; }
  .filled:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }
  .body[data-lane="desktop"] .filled { max-width: 320px; }

  .quiet {
    border: 0;
    border-radius: 6px;
    background: transparent;
    color: var(--ink);
    font: inherit;
    font-size: 12px;
    text-decoration: underline;
    text-underline-offset: 3px;
    padding: 4px 6px;
    cursor: pointer;
  }
  .quiet:hover { background: var(--hover-wash); }
  .quiet:focus-visible { outline: 2px solid var(--ink); outline-offset: 2px; }

  .action-head {
    display: flex;
    align-items: baseline;
    gap: 10px;
    width: 100%;
    max-width: 340px;
    margin-inline: auto;
  }
  .action-label { font-size: 12.5px; font-weight: 600; }
  .action-pct { font-size: 12.5px; font-variant-numeric: tabular-nums; margin-left: auto; }
  .progress-track {
    width: 100%;
    max-width: 340px;
    height: 3px;
    border-radius: 2px;
    background: var(--hairline-strong);
    overflow: hidden;
  }
  .progress-fill { display: block; height: 3px; background: var(--ink); transition: width 240ms linear; }

  .action-done { display: inline-flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 600; }
  .done-mark {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 18px; height: 18px;
    border-radius: 50%;
    background: var(--ink);
    color: var(--paper);
  }

  .fail {
    border: 1px solid var(--red);
    border-radius: 8px;
    padding: 14px 16px;
    display: flex;
    flex-direction: column;
    gap: 12px;
    align-items: center;
    width: 100%;
    max-width: 340px;
    margin-inline: auto;
  }
  .fail-text {
    margin: 0;
    align-self: stretch;
    text-align: left;
    font-size: 12.5px;
    line-height: 1.5;
    color: var(--ink);
  }
  .fail-actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: center;
    gap: 12px;
    width: 100%;
  }
  .fail .filled { background: var(--red); color: var(--paper); }

  /* -------------------------------- vide ---------------------------------- */
  .empty { padding: 32px 20px; display: flex; flex-direction: column; gap: 8px; align-items: flex-start; }
  .empty-title { margin: 0; font-family: var(--serif); font-size: 17px; font-weight: 600; }
  .empty-body { margin: 0; font-size: 12.5px; color: var(--muted); max-width: 42ch; line-height: 1.55; }
  .link {
    margin-top: 4px;
    border: 0;
    background: transparent;
    color: var(--ink);
    font: inherit;
    font-size: 12.5px;
    padding: 4px 0;
    text-decoration: underline;
    text-underline-offset: 3px;
    cursor: pointer;
  }
  .link:focus-visible { outline: 2px solid var(--ink); outline-offset: 3px; }

  /* -------------------------------- notes --------------------------------- */
  .notes { padding-top: 4px; }
  .notes-title {
    margin: 0 0 14px;
    font-family: ${SERIF};
    font-size: 13px;
    letter-spacing: 0.12em;
    text-transform: uppercase;
    font-weight: 600;
    color: #6B6357;
  }
  .notes-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 16px; }
  .notes-list li { padding-left: 12px; border-left: 1px solid #D6CCBC; }
  .notes-text { margin: 0; font-size: 12px; line-height: 1.6; color: #3B362E; text-wrap: pretty; max-width: 62ch; }
  .notes-ref {
    margin: 4px 0 0;
    font-size: 10px;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: #5F5749;
  }
  .notes-foot {
    margin: 22px 0 0;
    padding-top: 14px;
    border-top: 1px solid #D6CCBC;
    font-size: 11px;
    line-height: 1.6;
    color: #6B6357;
    max-width: 62ch;
  }
  .notes-foot code { font-size: 10.5px; }

  .caption-hint {
    margin: 26px auto 0;
    font-size: 11.5px;
    line-height: 1.6;
    color: #6B6357;
    max-width: 92ch;
  }

  @media (prefers-reduced-motion: reduce) {
    .detail { animation: none; }
    .progress-fill, .row-rule-fill { transition: none; }
  }

  @media (max-width: 1180px) {
    .work { grid-template-columns: minmax(0, 1fr); }
    .notes { max-width: 720px; }
  }
  @media (max-width: 760px) {
    .board { padding: 24px 16px 40px; }
    .board-title { font-size: 32px; }
    .window { width: 100%; height: auto; min-height: 620px; }
    .rail { display: none; }
  }
`;

ReactDOM.createRoot(document.getElementById("root")).render(<App />);
