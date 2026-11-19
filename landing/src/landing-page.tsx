import {
  AnimatePresence,
  MotionConfig,
  motion,
  useMotionValueEvent,
  useReducedMotion,
  useScroll,
  useSpring,
  useTransform,
} from "motion/react";
import {
  FormEvent,
  type MouseEvent,
  ReactNode,
  useEffect,
  useId,
  useRef,
  useState,
} from "react";

import { PeekIcon, Wordmark } from "./brand";
import {
  advanceDemoPlayback,
  createDemoPlayback,
  type DemoPhase,
  type DemoPlayback,
  finalDemoPhase,
  selectDemoPhase,
  startDemoPlayback,
  toggleDemoPlayback,
} from "./demo-flow";
import { KindIcon } from "./kind-icon";
import { KINDS, type Kind, nextKind } from "./kinds";
import { landingCopy, type LandingCopy, type Locale } from "./landing-copy";
import arrowIcon from "./icons/arrow.svg";
import checkIcon from "./icons/check.svg";
import clockIcon from "./icons/clock.svg";
import pinIcon from "./icons/pin.svg";
import playIcon from "./icons/play.svg";
import { contactEmail } from "./site";
import {
  isValidWaitlistEmail,
  submitWaitlistEmail,
  waitlistVariantFrom,
} from "./waitlist";

import "./landing-page.css";

type ModalName = "demo" | "waitlist" | null;
type DemoPlaybacks = Record<Kind, DemoPlayback>;

const iconNames = ["arrow", "clock", "check"] as const;

// The nav links and the wordmark. The story is several screens tall, so a plain jump lands the
// visitor without them seeing the move. This eases the page to the section, and stops if they
// scroll themselves.
let sectionScrollFrame = 0;

function scrollToSection(id: string) {
  const target = document.getElementById(id);
  if (!target) return;

  // The story fills the window, so it starts at the top edge. The other sections sit under the
  // fixed header, the same 92px as scroll-padding-top.
  const offset = id === "top" || id === "how" ? 0 : 92;
  const top = Math.max(
    0,
    target.getBoundingClientRect().top + window.scrollY - offset,
  );
  const start = window.scrollY;
  const distance = top - start;
  const reduceMotion = window.matchMedia(
    "(prefers-reduced-motion: reduce)",
  ).matches;

  window.history.pushState(null, "", `#${id}`);
  if (reduceMotion || Math.abs(distance) < 2) {
    window.scrollTo({ top, behavior: "instant" });
    return;
  }

  const duration = Math.min(1200, Math.max(650, Math.abs(distance) * 0.22));
  const began = performance.now();
  const stop = () => {
    cancelAnimationFrame(sectionScrollFrame);
    window.removeEventListener("wheel", stop);
    window.removeEventListener("touchmove", stop);
  };

  window.addEventListener("wheel", stop, { passive: true });
  window.addEventListener("touchmove", stop, { passive: true });

  const tick = (now: number) => {
    const progress = Math.min(1, (now - began) / duration);
    // Starts quickly and eases into the section.
    const eased = 1 - (1 - progress) ** 3;
    window.scrollTo({ top: start + distance * eased, behavior: "instant" });
    if (progress < 1) sectionScrollFrame = requestAnimationFrame(tick);
    else stop();
  };

  cancelAnimationFrame(sectionScrollFrame);
  sectionScrollFrame = requestAnimationFrame(tick);
}

function onSectionLink(event: MouseEvent<HTMLAnchorElement>) {
  const id = event.currentTarget.getAttribute("href")?.slice(1);
  if (!id) return;
  event.preventDefault();
  scrollToSection(id);
}
// The animation library needs colour values, not CSS variables. These two are --lime and
// --cobalt-selected in landing-page.css; the rgba() values near them are --lime and --cobalt.
const highlightColor = "#c8f23a";
const selectedColor = "#cfd8ff";
// How long a demo stays on each step before the last one, in milliseconds. The word demo has one
// more step than the others.
const phaseDurations: readonly number[] = [1900, 2300];
const wordPhaseDurations: readonly number[] = [1900, 1800, 3000];
// How long the hero shows one kind before it moves to the next one.
const heroCycleMs = 4200;

// The icons are imported, not loaded from public/. Each file is smaller than Vite's inline limit
// (4 KB), so the build puts it into the bundle as a data URI. The page then needs no icon URL,
// and it works the same at /, /vi/ and /Remna/vi/.
const icons = {
  arrow: arrowIcon,
  check: checkIcon,
  clock: clockIcon,
  pin: pinIcon,
  play: playIcon,
} as const;

type IconName = keyof typeof icons;

function Icon({ name, size = 20 }: { name: IconName; size?: number }) {
  return (
    <img
      alt=""
      aria-hidden="true"
      height={size}
      src={icons[name]}
      width={size}
    />
  );
}

function Reveal({
  children,
  className = "",
  id,
}: {
  children: ReactNode;
  className?: string;
  id?: string;
}) {
  const reduceMotion = useReducedMotion();

  return (
    <motion.section
      className={className}
      id={id}
      initial={reduceMotion ? false : { opacity: 0, y: 34 }}
      transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}
      viewport={{ amount: 0.14, once: true }}
      whileInView={reduceMotion ? undefined : { opacity: 1, y: 0 }}
    >
      {children}
    </motion.section>
  );
}

function Brand() {
  return (
    <a className="brand" href="#top" aria-label="Remnas" onClick={onSectionLink}>
      <PeekIcon />
      <Wordmark />
    </a>
  );
}

// Each language has its own page: the English page at the site root and the Vietnamese page in
// vi/. The links are relative, so they work at https://remnas.app/ and at /Remna/ on GitHub Pages.
const languageLinks: Record<Locale, Record<Locale, string>> = {
  en: { en: "./", vi: "vi/" },
  vi: { en: "../", vi: "./" },
};

// The name of each language in that language, so a reader finds their own language.
const languageNames: Record<Locale, string> = {
  en: "English",
  vi: "Tiếng Việt",
};

function Header({
  copy,
  locale,
  onWaitlist,
}: {
  copy: LandingCopy;
  locale: Locale;
  onWaitlist: () => void;
}) {
  return (
    <header className="site-header">
      <div className="header-inner">
        <Brand />
        <nav className="desktop-nav" aria-label={copy.nav.primary}>
          <a href="#how" onClick={onSectionLink}>
            {copy.nav.how}
          </a>
          <a href="#use-cases" onClick={onSectionLink}>
            {copy.nav.cases}
          </a>
          <a href="#privacy" onClick={onSectionLink}>
            {copy.nav.privacy}
          </a>
        </nav>
        <div className="header-actions">
          <button
            className="button button-small button-dark header-waitlist"
            type="button"
            onClick={onWaitlist}
          >
            {copy.nav.waitlist}
          </button>
          <nav className="language-switch" aria-label={copy.nav.language}>
            {(["en", "vi"] as const).map((language) => (
              <a
                aria-current={locale === language ? "page" : undefined}
                aria-label={languageNames[language]}
                className={locale === language ? "active" : ""}
                href={languageLinks[locale][language]}
                hrefLang={language}
                key={language}
                lang={language}
              >
                {language}
              </a>
            ))}
          </nav>
        </div>
      </div>
    </header>
  );
}

function CalendarCard({ copy }: { copy: LandingCopy }) {
  const event = copy.demo.event;

  return (
    <div className="calendar-card">
      <span className="poster-kicker">{event.invite}</span>
      <h4>{event.title}</h4>
      <p>
        <Icon name="clock" size={15} />
        {event.date}
      </p>
      <p>
        <Icon name="pin" size={15} />
        {event.location}
      </p>
      <span className="poster-detail">{event.details}</span>
    </div>
  );
}

function VocabularyCard({
  copy,
  compact = false,
}: {
  copy: LandingCopy;
  compact?: boolean;
}) {
  const word = copy.demo.word;

  return (
    <div className={`vocabulary-card ${compact ? "compact" : ""}`}>
      {!compact && (
        <p className="sentence">
          {word.sentenceBefore}
          <mark>skepticism</mark>
          {word.sentenceAfter}
        </p>
      )}
      <span className="vocabulary-kicker">{word.label}</span>
      <h4>skepticism</h4>
      <span className="pronunciation">/ˈskɛp.tɪ.sɪ.zəm/ · {word.noun}</span>
      {!compact && <p className="definition">{word.definition}</p>}
    </div>
  );
}

// The screenshots below are made up, like the event poster and the article sentence. They show
// what a visitor could share: a post about a cafe, an email, a chat, a reminder and a recipe.
function PlaceShot({ copy }: { copy: LandingCopy }) {
  const place = copy.demo.place;

  return (
    <div className="shot-card place-shot">
      <p className="shot-author">
        <span aria-hidden="true" />
        {place.author}
      </p>
      <div aria-hidden="true" className="place-shot-photo" />
      <p>{place.caption}</p>
      <p className="place-shot-pin">
        <Icon name="pin" size={15} />
        {place.name} · {place.address}
      </p>
    </div>
  );
}

function ContactShot({ copy }: { copy: LandingCopy }) {
  const contact = copy.demo.contact;

  return (
    <div className="shot-card contact-shot">
      <p className="contact-shot-subject">{contact.subject}</p>
      <p>{contact.message}</p>
      <p>{contact.closing}</p>
      <div className="contact-shot-signature">
        <strong>{contact.name}</strong>
        <span>{contact.role}</span>
        <span>{contact.phone}</span>
        <span>{contact.email}</span>
      </div>
    </div>
  );
}

function TaskShot({ copy }: { copy: LandingCopy }) {
  const task = copy.demo.task;

  return (
    <div className="shot-card task-shot">
      <p className="shot-author">
        <span aria-hidden="true">{task.sender.slice(0, 1)}</span>
        {task.sender}
      </p>
      <p className="chat-bubble">{task.thanks}</p>
      <p className="chat-bubble">{task.ask}</p>
      <p className="chat-bubble own">{task.reply}</p>
    </div>
  );
}

function ReminderShot({ copy }: { copy: LandingCopy }) {
  const reminder = copy.demo.reminder;

  return (
    <div className="shot-card reminder-shot">
      <p className="reminder-shot-when">
        <Icon name="clock" size={15} />
        {reminder.date} · {reminder.time}
      </p>
      <h4>{reminder.title}</h4>
      <p>{reminder.line}</p>
    </div>
  );
}

function NoteShot({ copy }: { copy: LandingCopy }) {
  const note = copy.demo.note;

  return (
    <div className="shot-card note-shot">
      <span className="note-shot-address">{note.link}</span>
      <div aria-hidden="true" className="note-shot-photo" />
      <h4>{note.title}</h4>
      <ul>
        {note.lines.map((line) => (
          <li key={line}>{line}</li>
        ))}
      </ul>
      <p>{note.method}</p>
    </div>
  );
}

// The made-up screenshot of one kind, as the hero and the first demo step show it.
function KindShot({ copy, kind }: { copy: LandingCopy; kind: Kind }) {
  switch (kind) {
    case "event":
      return <CalendarCard copy={copy} />;
    case "word":
      return <VocabularyCard copy={copy} />;
    case "place":
      return <PlaceShot copy={copy} />;
    case "contact":
      return <ContactShot copy={copy} />;
    case "task":
      return <TaskShot copy={copy} />;
    case "reminder":
      return <ReminderShot copy={copy} />;
    case "note":
      return <NoteShot copy={copy} />;
  }
}

function DemoStage({ copy, kind }: { copy: LandingCopy; kind: Kind }) {
  const reduceMotion = useReducedMotion();
  // A screenshot comes in from one side and leaves to the other. The side changes with each kind.
  const tilt = KINDS.indexOf(kind) % 2 === 0 ? 2 : -2;

  return (
    <div className="demo-stage">
      <div className="demo-status">
        <span className="status-dot" />
        {copy.demo.ready}
      </div>
      <AnimatePresence mode="wait" initial={false}>
        <motion.div
          animate={{ opacity: 1, rotate: 0, scale: 1, y: 0 }}
          className="screenshot-shell"
          exit={
            reduceMotion
              ? undefined
              : { opacity: 0, rotate: -tilt, scale: 0.96, y: -16 }
          }
          initial={
            reduceMotion
              ? false
              : { opacity: 0, rotate: tilt, scale: 0.96, y: 20 }
          }
          key={kind}
          transition={{ duration: 0.55, ease: [0.22, 1, 0.36, 1] }}
        >
          <div className="screenshot-topbar">
            <span>{copy.demo[kind].source}</span>
            <span>•••</span>
          </div>
          <KindShot copy={copy} kind={kind} />
        </motion.div>
      </AnimatePresence>
      {/* The kind Remnas found and the app it goes to. It comes in after the screenshot. */}
      <AnimatePresence mode="wait" initial={false}>
        <motion.p
          animate={{ opacity: 1, y: 0 }}
          className="route-tag"
          exit={reduceMotion ? undefined : { opacity: 0, y: 8 }}
          initial={reduceMotion ? false : { opacity: 0, y: 12 }}
          key={kind}
          transition={{
            delay: reduceMotion ? 0 : 0.3,
            duration: 0.35,
            ease: [0.22, 1, 0.36, 1],
          }}
        >
          <span className="route-tag-icon">
            <KindIcon kind={kind} size={16} />
          </span>
          {copy.kinds[kind].label}
          <Icon name="arrow" size={14} />
          {/* The arrow is a picture. A screen reader reads these words in its place. */}
          <span className="sr-only">{` ${copy.cases.goesTo} `}</span>
          <b>{copy.kinds[kind].app}</b>
        </motion.p>
      </AnimatePresence>
      <div className="demo-orbit orbit-one" />
      <div className="demo-orbit orbit-two" />
    </div>
  );
}

// One playback per demo tab. Only the first tab starts by itself. Each other tab starts when the
// visitor opens it.
function createDemoPlaybacks(autoplay: boolean): DemoPlaybacks {
  const idle = createDemoPlayback();

  return {
    event: createDemoPlayback(autoplay),
    word: idle,
    place: idle,
    contact: idle,
    task: idle,
    reminder: idle,
    note: idle,
  };
}

function updateDemoPlayback(
  playbacks: DemoPlaybacks,
  kind: Kind,
  update: (playback: DemoPlayback) => DemoPlayback,
): DemoPlaybacks {
  return { ...playbacks, [kind]: update(playbacks[kind]) };
}

function VocabularySourceCard({
  copy,
  scanning = false,
  reduceMotion = false,
}: {
  copy: LandingCopy;
  scanning?: boolean;
  reduceMotion?: boolean;
}) {
  const candidates = ["proposal", "considerable", "skepticism", "board"];

  return (
    <div className={`vocabulary-source-card ${scanning ? "scanning" : ""}`}>
      <span className="vocabulary-source-kicker">
        {scanning ? copy.modal.scanningText : copy.modal.sourceExcerpt}
      </span>
      <p>
        The{" "}
        {candidates.map((word, index) => (
          <span key={word}>
            <motion.span
              animate={
                scanning
                  ? { backgroundColor: highlightColor, opacity: 1 }
                  : undefined
              }
              className={scanning ? "scan-candidate" : undefined}
              initial={
                scanning && !reduceMotion
                  ? { backgroundColor: "rgba(200, 242, 58, 0)", opacity: 0.72 }
                  : false
              }
              transition={{ delay: reduceMotion ? 0 : 0.28 * index }}
            >
              {word}
            </motion.span>
            {index === 0 && " was met with "}
            {index === 1 && " "}
            {index === 2 && " from the "}
          </span>
        ))}
        .
      </p>
      <span className="vocabulary-source-hint">
        {scanning ? copy.modal.wordsFound : copy.modal.sourceHint}
      </span>
      {scanning && (
        <motion.span
          animate={reduceMotion ? undefined : { y: [-12, 150, -12] }}
          aria-hidden="true"
          className="analysis-beam"
          transition={{ duration: 2.2, ease: "easeInOut", repeat: Infinity }}
        />
      )}
    </div>
  );
}

function DemoSourceScene({ copy, kind }: { copy: LandingCopy; kind: Kind }) {
  return (
    <div className="screenshot-shell flow-source-phone">
      <div className="screenshot-topbar">
        <span>{copy.demo[kind].source}</span>
        <span>•••</span>
      </div>
      {kind === "word" ? (
        <VocabularySourceCard copy={copy} />
      ) : (
        <KindShot copy={copy} kind={kind} />
      )}
    </div>
  );
}

// What the analysis step shows of the screenshot: a small label, the main line and one more line.
function scanSummary(kind: Exclude<Kind, "word">, copy: LandingCopy) {
  const demo = copy.demo;

  switch (kind) {
    case "event":
      return {
        kicker: demo.event.invite,
        title: demo.event.title,
        detail: demo.event.date,
      };
    case "place":
      return {
        kicker: demo.place.source,
        title: demo.place.name,
        detail: demo.place.address,
      };
    case "contact":
      return {
        kicker: demo.contact.source,
        title: demo.contact.name,
        detail: demo.contact.role,
      };
    case "task":
      return {
        kicker: demo.task.source,
        title: demo.task.ask,
        detail: demo.task.sender,
      };
    case "reminder":
      return {
        kicker: demo.reminder.source,
        title: demo.reminder.title,
        detail: demo.reminder.line,
      };
    case "note":
      return {
        kicker: demo.note.source,
        title: demo.note.title,
        detail: demo.note.lines.join(" · "),
      };
  }
}

// The values the analysis step lists, in the order of `copy.modal.fields`.
function foundValues(kind: Kind, copy: LandingCopy): readonly string[] {
  const demo = copy.demo;

  switch (kind) {
    case "event":
      return [demo.event.title, demo.event.date, demo.event.location];
    case "word":
      return copy.modal.vocabularyAnalysis;
    case "place":
      return [demo.place.name, demo.place.address];
    case "contact":
      return [demo.contact.name, demo.contact.phone, demo.contact.email];
    case "task":
      return [demo.task.title, demo.task.due];
    case "reminder":
      return [demo.reminder.title, demo.reminder.date, demo.reminder.time];
    case "note":
      return [demo.note.title, demo.note.lines.join(", "), demo.note.link];
  }
}

function DemoAnalysisScene({
  copy,
  kind,
  reduceMotion,
}: {
  copy: LandingCopy;
  kind: Kind;
  reduceMotion: boolean;
}) {
  const fields: readonly string[] = copy.modal.fields[kind];
  const values = foundValues(kind, copy);
  const summary = kind === "word" ? null : scanSummary(kind, copy);

  return (
    <div className="analysis-preview">
      <div className="analysis-thumbnail" aria-hidden="true">
        {summary ? (
          <>
            <span className="analysis-thumbnail-kicker">{summary.kicker}</span>
            <strong>{summary.title}</strong>
            <small>{summary.detail}</small>
            <motion.span
              animate={reduceMotion ? undefined : { y: [-12, 154, -12] }}
              className="analysis-beam"
              transition={{
                duration: 2.2,
                ease: "easeInOut",
                repeat: Infinity,
              }}
            />
          </>
        ) : (
          <VocabularySourceCard
            copy={copy}
            reduceMotion={reduceMotion}
            scanning
          />
        )}
      </div>
      <div className="analysis-results">
        <h4>{copy.modal.detected}</h4>
        <dl>
          {fields.map((field, index) => (
            <motion.div
              animate={{ opacity: 1, x: 0 }}
              initial={reduceMotion ? false : { opacity: 0, x: 12 }}
              key={field}
              transition={{ delay: reduceMotion ? 0 : 0.14 * index }}
            >
              <dt>{field}</dt>
              <dd>{values[index]}</dd>
            </motion.div>
          ))}
        </dl>
      </div>
    </div>
  );
}

function VocabularyChoiceScene({
  copy,
  reduceMotion,
}: {
  copy: LandingCopy;
  reduceMotion: boolean;
}) {
  return (
    <div className="word-choice-card">
      <div className="word-choice-heading">
        <div className="demo-kind">
          <KindIcon kind="word" size={17} />
          {copy.kinds.word.label}
        </div>
        <h4>{copy.modal.chooseTitle}</h4>
        <p>{copy.modal.chooseBody}</p>
      </div>
      <p className="word-choice-sentence">
        The <span className="word-choice-option">proposal</span> was met with{" "}
        <span className="word-choice-option">considerable</span>{" "}
        <motion.span
          animate={
            reduceMotion
              ? undefined
              : {
                  backgroundColor: [
                    highlightColor,
                    highlightColor,
                    selectedColor,
                  ],
                  boxShadow: [
                    "0 0 0 0 rgba(43, 75, 255, 0)",
                    "0 0 0 0 rgba(43, 75, 255, 0)",
                    "0 0 0 4px rgba(43, 75, 255, 0.14)",
                  ],
                }
          }
          className="word-choice-option selected"
          transition={{ duration: 1.8, times: [0, 0.68, 1] }}
        >
          skepticism
          <motion.span
            animate={
              reduceMotion
                ? undefined
                : {
                    opacity: [0, 1, 1],
                    scale: [1, 1, 0.82, 1],
                    x: [34, 34, 0, 0],
                    y: [44, 44, 0, 0],
                  }
            }
            aria-hidden="true"
            className="demo-finger"
            transition={{ duration: 1.65, times: [0, 0.24, 0.72, 1] }}
          >
            👆
          </motion.span>
          <motion.small
            animate={{ opacity: 1, y: 0 }}
            initial={reduceMotion ? false : { opacity: 0, y: 5 }}
            transition={{ delay: reduceMotion ? 0 : 1.25, duration: 0.3 }}
          >
            <Icon name="check" size={10} />
            {copy.modal.selected}
          </motion.small>
        </motion.span>{" "}
        from the <span className="word-choice-option">board</span>.
      </p>
      <div className="word-retry-row">
        <span>
          <b>{copy.modal.missingWord}</b>
          <small>{copy.modal.retryWord}</small>
        </span>
        <span className="word-retry-input">
          {copy.modal.wordPlaceholder}
          <i aria-hidden="true">↻</i>
        </span>
      </div>
    </div>
  );
}

type ReadyLine = { accent?: boolean; icon?: "clock" | "pin"; text: string };

// The draft of the last demo step. Event, word, place, contact, task, reminder and note copy the
// draft of the app.
function readyDraft(
  kind: Kind,
  copy: LandingCopy,
): { title: string; lines: readonly ReadyLine[] } {
  const demo = copy.demo;

  switch (kind) {
    case "event":
      return {
        title: demo.event.title,
        lines: [
          { icon: "clock", text: demo.event.date },
          { icon: "pin", text: demo.event.location },
        ],
      };
    case "word":
      return {
        title: "skepticism",
        lines: [
          { accent: true, text: `/ˈskɛp.tɪ.sɪ.zəm/ · ${demo.word.noun}` },
          { text: demo.word.definition },
        ],
      };
    case "place":
      return {
        title: demo.place.name,
        lines: [{ icon: "pin", text: demo.place.address }],
      };
    case "contact":
      return {
        title: demo.contact.name,
        lines: [
          { text: demo.contact.role },
          { text: demo.contact.phone },
          { text: demo.contact.email },
        ],
      };
    case "task":
      return {
        title: demo.task.title,
        lines: [{ icon: "clock", text: demo.task.due }],
      };
    case "reminder":
      return {
        title: demo.reminder.title,
        lines: [
          { icon: "clock", text: `${demo.reminder.date} · ${demo.reminder.time}` },
        ],
      };
    case "note":
      return {
        title: demo.note.title,
        lines: [
          { text: demo.note.lines.join(", ") },
          { accent: true, text: demo.note.link },
        ],
      };
  }
}

function DemoReadyScene({ copy, kind }: { copy: LandingCopy; kind: Kind }) {
  const draft = readyDraft(kind, copy);

  return (
    <div className="flow-ready-card">
      <div className="demo-kind">
        <KindIcon kind={kind} size={17} />
        {copy.kinds[kind].label}
      </div>
      <h4>{draft.title}</h4>
      {draft.lines.map((line) => (
        <p
          className={line.accent ? "flow-ready-accent" : undefined}
          key={line.text}
        >
          {line.icon && <Icon name={line.icon} size={17} />}
          {line.text}
        </p>
      ))}
      {/* The word review screen of the app has this switch. */}
      {kind === "word" && (
        <p className="flow-ready-switch">
          <span aria-hidden="true" />
          {copy.demo.word.anki}
        </p>
      )}
      <button aria-disabled="true" tabIndex={-1} type="button">
        {copy.kinds[kind].action}
      </button>
    </div>
  );
}

function GuidedDemoStage({
  copy,
  kind,
  phase,
}: {
  copy: LandingCopy;
  kind: Kind;
  phase: DemoPhase;
}) {
  const reduceMotion = useReducedMotion() === true;
  const steps: readonly string[] =
    kind === "word" ? copy.modal.wordSteps : copy.modal.steps;
  const finalPhase = finalDemoPhase(kind);

  return (
    <div className="guided-demo-stage">
      {/* The step row above the stage shows the open step. This line is for a screen reader: it
          says the new step when playback moves on by itself. */}
      <p aria-live="polite" className="sr-only" role="status">
        {copy.modal.step} {phase + 1}/{steps.length}: {steps[phase]}
      </p>
      <AnimatePresence initial={false} mode="wait">
        <motion.div
          animate={{ opacity: 1, scale: 1, y: 0 }}
          className="guided-demo-scene"
          exit={reduceMotion ? undefined : { opacity: 0, scale: 0.985, y: -12 }}
          initial={reduceMotion ? false : { opacity: 0, scale: 0.985, y: 16 }}
          key={`${kind}-${phase}`}
          transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
        >
          {phase === 0 && <DemoSourceScene copy={copy} kind={kind} />}
          {phase === 1 && (
            <DemoAnalysisScene
              copy={copy}
              kind={kind}
              reduceMotion={reduceMotion}
            />
          )}
          {kind === "word" && phase === 2 && (
            <VocabularyChoiceScene copy={copy} reduceMotion={reduceMotion} />
          )}
          {phase === finalPhase && <DemoReadyScene copy={copy} kind={kind} />}
        </motion.div>
      </AnimatePresence>
    </div>
  );
}

// The kinds under the hero text, on one track. A pill slides to the open kind, and only that kind
// shows its name. The user picked this layout from five on 2026-10-12, after Sketch and Intercom.
function KindSlider({
  copy,
  kind,
  cycling,
  reduceMotion,
  onPick,
}: {
  copy: LandingCopy;
  kind: Kind;
  cycling: boolean;
  reduceMotion: boolean;
  onPick: (kind: Kind) => void;
}) {
  const slide = { duration: 0.35, ease: [0.22, 1, 0.36, 1] } as const;

  return (
    <div aria-label={copy.hero.kinds} className="kind-slider" role="group">
      {KINDS.map((item) => {
        const active = item === kind;
        return (
          <motion.button
            aria-label={copy.kinds[item].label}
            aria-pressed={active}
            className={active ? "active" : ""}
            key={item}
            layout={!reduceMotion}
            onClick={() => onPick(item)}
            title={copy.kinds[item].label}
            transition={slide}
            type="button"
          >
            {active && (
              <motion.span
                className="kind-slider-pill"
                layoutId={reduceMotion ? undefined : "kind-slider-pill"}
                transition={slide}
              />
            )}
            <span className="kind-slider-content">
              <KindIcon kind={item} size={18} />
              {active && <span>{copy.kinds[item].label}</span>}
            </span>
            {/* Fills while the hero waits for the next kind. It starts again with each kind. */}
            {active && (
              <span
                aria-hidden="true"
                className={`kind-slider-cycle ${cycling ? "running" : ""}`}
                key={kind}
                style={{ animationDuration: `${heroCycleMs}ms` }}
              />
            )}
          </motion.button>
        );
      })}
    </div>
  );
}

function Hero({
  copy,
  onDemo,
  onWaitlist,
}: {
  copy: LandingCopy;
  onDemo: () => void;
  onWaitlist: () => void;
}) {
  const reduceMotion = useReducedMotion() === true;
  const [kind, setKind] = useState<Kind>(KINDS[0]);
  // The preview moves to the next kind by itself until the visitor picks one. It does not move by
  // itself for a visitor who asked the system for less motion.
  const [picked, setPicked] = useState(false);
  const cycling = !picked && !reduceMotion;

  useEffect(() => {
    if (!cycling) return;

    const interval = window.setInterval(() => setKind(nextKind), heroCycleMs);
    return () => window.clearInterval(interval);
  }, [cycling]);

  function pickKind(next: Kind) {
    setPicked(true);
    setKind(next);
  }

  return (
    <main id="top">
      <section className="hero section-shell">
        <motion.div
          className="hero-copy"
          initial={{ opacity: 0, y: 24 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}
        >
          <p className="eyebrow">
            <span />
            {copy.hero.eyebrow}
          </p>
          <h1>{copy.hero.title}</h1>
          <p className="hero-body">{copy.hero.body}</p>
          <KindSlider
            copy={copy}
            cycling={cycling}
            kind={kind}
            onPick={pickKind}
            reduceMotion={reduceMotion}
          />
          <button
            className="button button-primary"
            type="button"
            onClick={onDemo}
          >
            <span className="button-icon">
              <Icon name="play" size={14} />
            </span>
            {copy.hero.watch}
          </button>
          <p className="hero-waitlist">
            {copy.hero.early}{" "}
            <button type="button" onClick={onWaitlist}>
              {copy.hero.join}
              <Icon name="arrow" size={13} />
            </button>
          </p>
        </motion.div>
        <motion.div
          className="hero-visual"
          initial={{ opacity: 0, scale: 0.94, rotate: 1.5 }}
          animate={{ opacity: 1, scale: 1, rotate: 0 }}
          transition={{ delay: 0.12, duration: 0.85, ease: [0.22, 1, 0.36, 1] }}
        >
          <DemoStage copy={copy} kind={kind} />
          <div className="hero-doodle doodle-one">⌁</div>
          <div className="hero-doodle doodle-two">✦</div>
        </motion.div>
      </section>
    </main>
  );
}

// Where each step of the story starts, as a part of the scroll through the section (0 to 1).
const storyStepStarts = [0, 0.2, 0.4, 0.6, 0.8] as const;
// The kind track of the story runs from the first kind to the reminder in this part of the scroll.
const storyKindScroll = [0.41, 0.58] as const;

// The pinned story after the hero. The section is several screens tall, and its inside stays on
// screen while the visitor scrolls through it. The scroll position moves the story, so it also
// runs back, and it stops at any point between two steps. The user chose this on 2026-10-12, after
// the iPhone pages of Apple on Mobbin.
function StorySection({ copy }: { copy: LandingCopy }) {
  const section = useRef<HTMLElement>(null);
  const { scrollYProgress } = useScroll({
    target: section,
    offset: ["start start", "end end"],
  });
  // The story follows the scroll through a spring, so a fast scroll eases into place instead of
  // jumping. The spring also keeps Motion from handing the fades to the browser's ScrollTimeline,
  // which ignores `offset` and ran them at other points of the scroll than the moves.
  const scroll = useSpring(scrollYProgress, {
    damping: 30,
    mass: 0.8,
    restDelta: 0.0005,
    stiffness: 70,
  });
  const [step, setStep] = useState(0);
  const [kindIndex, setKindIndex] = useState(0);
  const reminderIndex = KINDS.indexOf("reminder");

  // The header slides away while the story fills the window, and comes back before and after it.
  useMotionValueEvent(scrollYProgress, "change", (value) => {
    document.body.classList.toggle("story-immersed", value > 0 && value < 1);
  });
  useEffect(() => () => document.body.classList.remove("story-immersed"), []);

  useMotionValueEvent(scroll, "change", (value) => {
    const reached = storyStepStarts.filter((start) => value >= start).length;
    setStep(Math.max(0, reached - 1));
    const [from, to] = storyKindScroll;
    const share = Math.min(1, Math.max(0, (value - from) / (to - from)));
    setKindIndex(Math.round(share * reminderIndex));
  });

  // 1. The screenshot comes in, and the Share menu opens under it with Remnas picked.
  const phoneTurn = useTransform(scroll, [0, 0.12], [-5, 0]);
  const shareOpacity = useTransform(scroll, [0.03, 0.08, 0.15, 0.2], [0, 1, 1, 0]);
  const shareY = useTransform(scroll, [0.03, 0.08, 0.15, 0.2], [40, 0, 0, 20]);
  const sharePick = useTransform(scroll, [0.09, 0.13], [0, 1]);
  // 2. A line reads it from top to bottom, and the reminder line lights up.
  const beamTop = useTransform(scroll, [0.2, 0.38], ["4%", "92%"]);
  const beamOpacity = useTransform(scroll, [0.18, 0.22, 0.36, 0.4], [0, 1, 1, 0]);
  const mark = useTransform(scroll, [0.28, 0.38], [0, 1]);
  // 3. The kind track comes in and stops on the reminder.
  const kindsOpacity = useTransform(scroll, [0.38, 0.44], [0, 1]);
  const kindsY = useTransform(scroll, [0.38, 0.44], [18, 0]);
  // The pill is one slot wide, so 100% moves it by one kind.
  const kindsPillX = useTransform(scroll, [...storyKindScroll], ["0%", `${reminderIndex * 100}%`]);
  // 4. The screenshot moves aside, and the draft fills in field by field.
  const phoneX = useTransform(scroll, [0.58, 0.68], ["0%", "-24%"]);
  const draftOpacity = useTransform(scroll, [0.6, 0.66, 0.84, 0.92], [0, 1, 1, 0]);
  const draftX = useTransform(scroll, [0.6, 0.66], ["30%", "0%"]);
  const draftY = useTransform(scroll, [0.82, 0.92], [0, 150]);
  const draftScale = useTransform(scroll, [0.82, 0.92], [1, 0.45]);
  const titleField = useTransform(scroll, [0.64, 0.67], [0, 1]);
  const dateField = useTransform(scroll, [0.68, 0.71], [0, 1]);
  const timeField = useTransform(scroll, [0.72, 0.75], [0, 1]);
  // 5. The draft drops into the app, and the app says it was added.
  const phoneFade = useTransform(scroll, [0.8, 0.9], [1, 0.35]);
  const phoneScale = useTransform(scroll, [0.8, 0.9], [1, 0.92]);
  const appOpacity = useTransform(scroll, [0.8, 0.86], [0, 1]);
  const appY = useTransform(scroll, [0.8, 0.86], [24, 0]);
  const added = useTransform(scroll, [0.9, 0.95], [0, 1]);

  const reminder = copy.demo.reminder;
  const fields = copy.modal.fields.reminder;
  const steps = copy.story.steps;
  const count = (value: number) => String(value).padStart(2, "0");

  return (
    <section className="story" id="how" ref={section}>
      {/* A screen reader reads the steps as a list. The moving picture says the same. */}
      <div className="sr-only">
        <h2>{copy.story.title}</h2>
        <ol>
          {steps.map(([title, body]) => (
            <li key={title}>
              <h3>{title}</h3>
              <p>{body}</p>
            </li>
          ))}
        </ol>
      </div>
      <div aria-hidden="true" className="story-pin">
        <div className="story-inner section-shell">
          <div className="story-copy">
            <p className="eyebrow">
              <span />
              {copy.story.title}
            </p>
            <p className="story-count">
              {count(step + 1)} <span>/ {count(steps.length)}</span>
            </p>
            <AnimatePresence initial={false} mode="wait">
              <motion.div
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: -14 }}
                initial={{ opacity: 0, y: 14 }}
                key={step}
                transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
              >
                <h3 className="story-title">{steps[step][0]}</h3>
                <p className="story-body">{steps[step][1]}</p>
              </motion.div>
            </AnimatePresence>
            <div className="story-progress">
              <motion.span style={{ scaleX: scroll }} />
            </div>
          </div>
          <div className="story-stage">
            <motion.div
              className="story-kinds-row"
              style={{ opacity: kindsOpacity, y: kindsY }}
            >
              {/* Every slot has the same width, so the pill can glide with the scroll and the
                  track never changes its size. */}
              <div className="story-kinds">
                <motion.div
                  className="story-kinds-pill"
                  style={{ x: kindsPillX }}
                />
                {KINDS.map((item, index) => (
                  <span
                    className={index === kindIndex ? "active" : ""}
                    key={item}
                  >
                    <KindIcon kind={item} size={16} />
                  </span>
                ))}
              </div>
              <AnimatePresence initial={false} mode="wait">
                <motion.span
                  animate={{ opacity: 1, y: 0 }}
                  className="story-kinds-label"
                  exit={{ opacity: 0, y: -6 }}
                  initial={{ opacity: 0, y: 6 }}
                  key={KINDS[kindIndex]}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                >
                  {copy.kinds[KINDS[kindIndex]].label}
                </motion.span>
              </AnimatePresence>
            </motion.div>
            <motion.div
              className="story-phone screenshot-shell"
              style={{
                opacity: phoneFade,
                rotate: phoneTurn,
                scale: phoneScale,
                x: phoneX,
              }}
            >
              <div className="screenshot-topbar">
                <span>{reminder.source}</span>
                <span>•••</span>
              </div>
              <div className="story-note">
                <span className="story-note-bar wide" />
                <span className="story-note-bar" />
                <p>
                  <motion.span className="story-mark" style={{ opacity: mark }} />
                  <span>{reminder.line}</span>
                </p>
                <span className="story-note-bar" />
                <span className="story-note-bar short" />
                <motion.span
                  className="story-beam"
                  style={{ opacity: beamOpacity, top: beamTop }}
                />
              </div>
            </motion.div>
            <motion.div
              className="story-share"
              style={{ opacity: shareOpacity, y: shareY }}
            >
              <div className="story-share-app remnas">
                <motion.span
                  className="story-share-pick"
                  style={{ opacity: sharePick, scale: sharePick }}
                />
                <PeekIcon />
                <b>Remnas</b>
              </div>
              {copy.story.shareApps.map((app) => (
                <div className="story-share-app" key={app}>
                  <span>{app.slice(0, 1)}</span>
                  {app}
                </div>
              ))}
            </motion.div>
            <motion.div
              className="story-draft"
              style={{
                opacity: draftOpacity,
                scale: draftScale,
                x: draftX,
                y: draftY,
              }}
            >
              <div className="demo-kind">
                <KindIcon kind="reminder" size={15} />
                {copy.kinds.reminder.label}
              </div>
              <dl>
                <motion.div style={{ opacity: titleField }}>
                  <dt>{fields[0]}</dt>
                  <dd>{reminder.title}</dd>
                </motion.div>
                <motion.div style={{ opacity: dateField }}>
                  <dt>{fields[1]}</dt>
                  <dd>{reminder.date}</dd>
                </motion.div>
                <motion.div style={{ opacity: timeField }}>
                  <dt>{fields[2]}</dt>
                  <dd>{reminder.time}</dd>
                </motion.div>
              </dl>
              <span className="story-draft-button">
                {copy.kinds.reminder.action}
              </span>
            </motion.div>
            <motion.div
              className="story-app"
              style={{ opacity: appOpacity, y: appY }}
            >
              <span className="story-app-icon">
                <KindIcon kind="reminder" size={22} />
              </span>
              <span className="story-app-name">
                <small>{copy.cases.goesTo}</small>
                <b>{copy.kinds.reminder.app}</b>
              </span>
              <motion.span
                className="story-app-added"
                style={{ opacity: added, scale: added }}
              >
                <Icon name="check" size={12} />
                {copy.story.added}
              </motion.span>
            </motion.div>
          </div>
        </div>
      </div>
    </section>
  );
}

function ProblemSection({ copy }: { copy: LandingCopy }) {
  return (
    <Reveal className="problem section-pad">
      <div className="section-shell problem-grid">
        <div>
          <h2>{copy.problem.title}</h2>
          <p className="section-intro">{copy.problem.body}</p>
          <ol className="problem-list">
            {copy.problem.items.map(([title, body], index) => (
              <li key={title}>
                <span>{String(index + 1).padStart(2, "0")}</span>
                <div>
                  <h3>{title}</h3>
                  <p>{body}</p>
                </div>
              </li>
            ))}
          </ol>
        </div>
        <div className="camera-roll" aria-hidden="true">
          <div className="roll-heading">
            <span>{copy.problem.roll}</span>
            <b>{copy.problem.count}</b>
          </div>
          <div className="photo-grid">
            {Array.from({ length: 15 }, (_, index) => (
              <span
                className={`photo-tile tile-${(index % 7) + 1}`}
                key={index}
              />
            ))}
          </div>
          <div className="roll-note">
            <span className="status-dot idle" />
            {copy.problem.unopened}
          </div>
        </div>
      </div>
    </Reveal>
  );
}

// One row of the use cases: a kind, an example screenshot, what Remnas makes from it and the app
// the result goes to. Wide screens show the three column names once, above the rows. Narrow
// screens show them inside each row. A screen reader always reads them inside the row.
function RouteRow({ copy, kind }: { copy: LandingCopy; kind: Kind }) {
  const row = copy.cases.rows[kind];

  return (
    <li className="route-row">
      <div className="route-kind">
        <span>
          <KindIcon kind={kind} size={20} />
        </span>
        <h3>{copy.kinds[kind].label}</h3>
      </div>
      <div className="route-cell route-source">
        <small className="route-label">{copy.cases.source}</small>
        <p>{row.source}</p>
        <span>{row.also}</span>
      </div>
      <div className="route-cell route-makes">
        <small className="route-label">{copy.cases.makes}</small>
        <p>{row.title}</p>
        <span>{row.detail}</span>
      </div>
      <div className="route-app">
        <small className="route-label">{copy.cases.goesTo}</small>
        <b>
          <Icon name="arrow" size={14} />
          {copy.kinds[kind].app}
        </b>
      </div>
    </li>
  );
}

function UseCasesSection({ copy }: { copy: LandingCopy }) {
  return (
    <Reveal className="use-cases section-pad" id="use-cases">
      <div className="section-shell">
        <div className="section-heading">
          <h2>{copy.cases.title}</h2>
          <p>{copy.cases.body}</p>
        </div>
        <div className="route-table">
          <div aria-hidden="true" className="route-head">
            <span />
            <span>{copy.cases.source}</span>
            <span>{copy.cases.makes}</span>
            <span>{copy.cases.goesTo}</span>
          </div>
          <ul className="route-list">
            {KINDS.map((kind) => (
              <RouteRow copy={copy} key={kind} kind={kind} />
            ))}
          </ul>
        </div>
      </div>
    </Reveal>
  );
}

function PrivacySection({ copy }: { copy: LandingCopy }) {
  const [openFaq, setOpenFaq] = useState(0);
  return (
    <Reveal className="privacy-section section-pad" id="privacy">
      <div className="section-shell privacy-grid">
        <div>
          <p className="eyebrow">
            <span />
            {copy.privacy.eyebrow}
          </p>
          <h2>{copy.privacy.title}</h2>
          <p className="section-intro">{copy.privacy.body}</p>
          <div className="privacy-points">
            {copy.privacy.points.map(([title, body], index) => (
              <article key={title}>
                <span>
                  <Icon name={iconNames[index]} size={19} />
                </span>
                <div>
                  <h3>{title}</h3>
                  <p>{body}</p>
                </div>
              </article>
            ))}
          </div>
          <p className="privacy-disclaimer">{copy.privacy.disclaimer}</p>
        </div>
        <div className="faq-panel">
          <h3>{copy.privacy.faqTitle}</h3>
          {copy.privacy.faq.map(([question, answer], index) => (
            <div className="faq-item" key={question}>
              <button
                aria-expanded={openFaq === index}
                aria-controls={`faq-${index}`}
                type="button"
                onClick={() => setOpenFaq(openFaq === index ? -1 : index)}
              >
                <span>{question}</span>
                <b>{openFaq === index ? "−" : "+"}</b>
              </button>
              <AnimatePresence initial={false}>
                {openFaq === index && (
                  <motion.div
                    animate={{ height: "auto", opacity: 1 }}
                    className="faq-answer"
                    exit={{ height: 0, opacity: 0 }}
                    id={`faq-${index}`}
                    initial={{ height: 0, opacity: 0 }}
                    transition={{ duration: 0.3 }}
                  >
                    <p>{answer}</p>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          ))}
        </div>
      </div>
    </Reveal>
  );
}

function FinalCta({
  copy,
  onWaitlist,
}: {
  copy: LandingCopy;
  onWaitlist: () => void;
}) {
  return (
    <Reveal className="final-section">
      <div className="final-inner section-shell">
        <div>
          <p className="eyebrow light">
            <span />
            {copy.final.eyebrow}
          </p>
          <h2>{copy.final.title}</h2>
          <p>{copy.final.body}</p>
        </div>
        <button
          className="button button-paper"
          type="button"
          onClick={onWaitlist}
        >
          {copy.hero.join}
          <Icon name="arrow" size={15} />
        </button>
      </div>
    </Reveal>
  );
}

function ModalShell({
  children,
  closeLabel,
  onClose,
}: {
  children: ReactNode;
  closeLabel: string;
  onClose: () => void;
}) {
  useEffect(() => {
    const closeOnEscape = (event: KeyboardEvent) =>
      event.key === "Escape" && onClose();
    document.body.classList.add("modal-open");
    window.addEventListener("keydown", closeOnEscape);
    return () => {
      document.body.classList.remove("modal-open");
      window.removeEventListener("keydown", closeOnEscape);
    };
  }, [onClose]);

  return (
    <motion.div
      animate={{ opacity: 1 }}
      className="modal-backdrop"
      exit={{ opacity: 0 }}
      initial={{ opacity: 0 }}
      onMouseDown={onClose}
    >
      <motion.div
        aria-modal="true"
        className="modal-card"
        initial={{ opacity: 0, scale: 0.96, y: 22 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        exit={{ opacity: 0, scale: 0.97, y: 15 }}
        onMouseDown={(event) => event.stopPropagation()}
        role="dialog"
        transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
      >
        <button
          aria-label={closeLabel}
          className="modal-close"
          onClick={onClose}
          type="button"
        >
          ×
        </button>
        {children}
      </motion.div>
    </motion.div>
  );
}

function WaitlistModal({
  copy,
  onClose,
}: {
  copy: LandingCopy;
  onClose: () => void;
}) {
  const inputId = useId();
  const [email, setEmail] = useState("");
  const [error, setError] = useState("");
  const [done, setDone] = useState(false);
  const [sending, setSending] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sending) {
      return;
    }
    if (!isValidWaitlistEmail(email)) {
      setError(copy.waitlist.invalid);
      return;
    }
    setError("");
    setSending(true);
    const result = await submitWaitlistEmail(
      email,
      waitlistVariantFrom(window.location.search),
    );
    setSending(false);
    // Show success only after the sheet confirms the row. A failed save keeps the form open so
    // the visitor can try again.
    if (result === "saved") {
      setDone(true);
    } else {
      setError(copy.waitlist.failed);
    }
  }

  return (
    <ModalShell closeLabel={copy.modal.close} onClose={onClose}>
      {done ? (
        <div className="modal-success">
          <span>
            <Icon name="check" size={28} />
          </span>
          <h3>{copy.waitlist.success}</h3>
          <p>{copy.waitlist.successBody}</p>
        </div>
      ) : (
        <div className="waitlist-modal">
          <p className="modal-eyebrow">{copy.waitlist.eyebrow}</p>
          <h3>{copy.waitlist.title}</h3>
          <p>{copy.waitlist.body}</p>
          <form noValidate onSubmit={submit}>
            <label className="sr-only" htmlFor={inputId}>
              Email
            </label>
            <input
              autoFocus
              id={inputId}
              inputMode="email"
              onChange={(event) => setEmail(event.target.value)}
              placeholder={copy.waitlist.placeholder}
              type="email"
              value={email}
            />
            {error && (
              <p className="form-error" role="alert">
                {error}
              </p>
            )}
            <button
              className="button button-primary"
              disabled={sending}
              type="submit"
            >
              {sending ? copy.waitlist.sending : copy.waitlist.submit}
              <Icon name="arrow" size={15} />
            </button>
          </form>
        </div>
      )}
    </ModalShell>
  );
}

function DemoModal({
  copy,
  onClose,
}: {
  copy: LandingCopy;
  onClose: () => void;
}) {
  const reduceMotion = useReducedMotion() === true;
  const [active, setActive] = useState<Kind>(KINDS[0]);
  const [playbacks, setPlaybacks] = useState<DemoPlaybacks>(() =>
    createDemoPlaybacks(!reduceMotion),
  );
  const playback = playbacks[active];
  const finalPhase = finalDemoPhase(active);
  const steps: readonly string[] =
    active === "word" ? copy.modal.wordSteps : copy.modal.steps;

  useEffect(() => {
    if (!playback.playing) return;

    const durations = active === "word" ? wordPhaseDurations : phaseDurations;
    const duration = durations[playback.phase] ?? 0;
    const timeout = window.setTimeout(() => {
      setPlaybacks((current) =>
        updateDemoPlayback(current, active, (item) =>
          advanceDemoPlayback(item, finalPhase),
        ),
      );
    }, duration);

    return () => window.clearTimeout(timeout);
  }, [active, finalPhase, playback.phase, playback.playing]);

  function chooseDemo(next: Kind) {
    setActive(next);
    setPlaybacks((current) =>
      updateDemoPlayback(current, next, (item) =>
        startDemoPlayback(item, !reduceMotion),
      ),
    );
  }

  function choosePhase(phase: DemoPhase) {
    setPlaybacks((current) =>
      updateDemoPlayback(current, active, () => selectDemoPhase(phase)),
    );
  }

  function togglePlayback() {
    setPlaybacks((current) =>
      updateDemoPlayback(current, active, (item) =>
        toggleDemoPlayback(item, finalPhase),
      ),
    );
  }

  return (
    <ModalShell closeLabel={copy.modal.close} onClose={onClose}>
      <div className="demo-modal">
        <h2>{copy.modal.title}</h2>
        <div aria-label={copy.modal.title} className="demo-tabs" role="tablist">
          {KINDS.map((kind) => (
            <button
              aria-controls="demo-tab-panel"
              aria-selected={active === kind}
              className={active === kind ? "active" : ""}
              id={`demo-tab-${kind}`}
              key={kind}
              onClick={() => chooseDemo(kind)}
              role="tab"
              type="button"
            >
              <KindIcon kind={kind} size={17} />
              {copy.kinds[kind].label}
            </button>
          ))}
        </div>
        <div
          aria-labelledby={`demo-tab-${active}`}
          id="demo-tab-panel"
          role="tabpanel"
        >
          {/* The steps of the open demo, on one line. A tap on a step opens that step. */}
          <ol aria-label={copy.modal.progress} className="demo-steps">
            {steps.map((label, index) => {
              const phase = index as DemoPhase;
              const selected = playback.phase === phase;
              const complete = playback.phase > phase;

              return (
                <li
                  className={selected ? "now" : complete ? "done" : undefined}
                  key={label}
                >
                  <button
                    aria-current={selected ? "step" : undefined}
                    onClick={() => choosePhase(phase)}
                    type="button"
                  >
                    <i aria-hidden="true">
                      {complete ? <Icon name="check" size={12} /> : index + 1}
                    </i>
                    <span>{label}</span>
                  </button>
                </li>
              );
            })}
          </ol>
          <GuidedDemoStage copy={copy} kind={active} phase={playback.phase} />
          {/* One button for playback. At the last step it starts the demo again. To go back
              to a step in the middle, the visitor taps that step in the row above. */}
          <div className="demo-playback-controls">
            <button
              className="playback-button"
              onClick={togglePlayback}
              type="button"
            >
              {playback.playing
                ? copy.modal.pause
                : playback.phase >= finalPhase
                  ? copy.modal.replay
                  : copy.modal.play}
            </button>
          </div>
        </div>
      </div>
    </ModalShell>
  );
}

// The language comes from the page: index.html is English and vi/index.html is Vietnamese.
// main.tsx reads it from <html lang>, so the HTML and the text always match.
export function LandingPage({ initialLocale }: { initialLocale: Locale }) {
  const locale = initialLocale;
  const [modal, setModal] = useState<ModalName>(null);
  const copy = landingCopy[locale];

  return (
    <MotionConfig reducedMotion="user">
      <div className="landing-page">
        <Header
          copy={copy}
          locale={locale}
          onWaitlist={() => setModal("waitlist")}
        />
        <Hero
          copy={copy}
          onDemo={() => setModal("demo")}
          onWaitlist={() => setModal("waitlist")}
        />
        <ProblemSection copy={copy} />
        <StorySection copy={copy} />
        <UseCasesSection copy={copy} />
        <PrivacySection copy={copy} />
        <FinalCta copy={copy} onWaitlist={() => setModal("waitlist")} />
        <footer className="site-footer section-shell">
          <Brand />
          <p>{copy.final.footer}</p>
          <div className="footer-meta">
            <a href={`mailto:${contactEmail}`}>{contactEmail}</a>
            <span>© 2026 Remnas</span>
          </div>
        </footer>
        <AnimatePresence>
          {modal === "waitlist" && (
            <WaitlistModal
              copy={copy}
              key="waitlist"
              onClose={() => setModal(null)}
            />
          )}
          {modal === "demo" && (
            <DemoModal copy={copy} key="demo" onClose={() => setModal(null)} />
          )}
        </AnimatePresence>
      </div>
    </MotionConfig>
  );
}
