import {
  AnimatePresence,
  MotionConfig,
  motion,
  useReducedMotion,
} from "motion/react";
import { FormEvent, ReactNode, useEffect, useId, useState } from "react";

import { PeekIcon, Wordmark } from "./brand";
import {
  advanceDemoPlayback,
  createDemoPlayback,
  type DemoPhase,
  type DemoPlayback,
  replayDemoPlayback,
  selectDemoPhase,
  startDemoPlayback,
  toggleDemoPlayback,
} from "./demo-flow";
import { landingCopy, type LandingCopy, type Locale } from "./landing-copy";
import { contactEmail } from "./site";
import {
  isValidWaitlistEmail,
  submitWaitlistEmail,
  waitlistVariantFrom,
} from "./waitlist";

import "./landing-page.css";

type ModalName = "demo" | "waitlist" | null;
type DemoKind = 0 | 1;
type DemoPlaybackSet = [DemoPlayback, DemoPlayback];

const iconNames = ["arrow", "clock", "check"] as const;
// The animation library needs colour values, not CSS variables. These two are --lime and
// --cobalt-selected in landing-page.css; the rgba() values near them are --lime and --cobalt.
const highlightColor = "#c8f23a";
const selectedColor = "#cfd8ff";
const calendarPhaseDurations: readonly number[] = [1900, 2300];
const vocabularyPhaseDurations: readonly number[] = [1900, 1800, 3000];

function getFinalDemoPhase(active: DemoKind): DemoPhase {
  return active === 0 ? 2 : 3;
}

function asset(name: string) {
  // Was `process.env.EXPO_BASE_URL`. Vite always defines BASE_URL and defaults it to "/", so the
  // page still works when it is served from a sub-path.
  const baseUrl = import.meta.env.BASE_URL.replace(/\/?$/, "/");
  return `${baseUrl}landing/${name}.svg`;
}

function Icon({ name, size = 20 }: { name: string; size?: number }) {
  return (
    <img
      alt=""
      aria-hidden="true"
      height={size}
      src={asset(name)}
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
    <a className="brand" href="#top" aria-label="Remnas">
      <PeekIcon />
      <Wordmark />
    </a>
  );
}

function Header({
  copy,
  locale,
  onLocale,
  onWaitlist,
}: {
  copy: LandingCopy;
  locale: Locale;
  onLocale: (locale: Locale) => void;
  onWaitlist: () => void;
}) {
  return (
    <header className="site-header">
      <div className="header-inner">
        <Brand />
        <nav className="desktop-nav" aria-label="Primary navigation">
          <a href="#how">{copy.nav.how}</a>
          <a href="#use-cases">{copy.nav.cases}</a>
          <a href="#privacy">{copy.nav.privacy}</a>
        </nav>
        <div className="header-actions">
          <button
            className="button button-small button-dark header-waitlist"
            type="button"
            onClick={onWaitlist}
          >
            {copy.nav.waitlist}
          </button>
          <div className="language-switch" role="group" aria-label="Language">
            {(["en", "vi"] as const).map((language) => (
              <button
                aria-pressed={locale === language}
                className={locale === language ? "active" : ""}
                key={language}
                onClick={() => onLocale(language)}
                type="button"
              >
                {language}
              </button>
            ))}
          </div>
        </div>
      </div>
    </header>
  );
}

function CalendarCard({
  copy,
  compact = false,
}: {
  copy: LandingCopy;
  compact?: boolean;
}) {
  return (
    <div className={`calendar-card ${compact ? "compact" : ""}`}>
      <span className="poster-kicker">{copy.demo.invite}</span>
      <h4>{copy.demo.event}</h4>
      <p>
        <Icon name="clock" size={15} />
        {copy.demo.date}
      </p>
      <p>
        <Icon name="pin" size={15} />
        {copy.demo.place}
      </p>
      {!compact && <span className="poster-detail">{copy.demo.details}</span>}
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
  return (
    <div className={`vocabulary-card ${compact ? "compact" : ""}`}>
      {!compact && (
        <p className="sentence">
          {copy.demo.sentenceBefore}
          <mark>skepticism</mark>
          {copy.demo.sentenceAfter}
        </p>
      )}
      <span className="vocabulary-kicker">{copy.demo.wordLabel}</span>
      <h4>skepticism</h4>
      <span className="pronunciation">
        /ˈskɛp.tɪ.sɪ.zəm/ · {copy.demo.noun}
      </span>
      {!compact && <p className="definition">{copy.demo.definition}</p>}
    </div>
  );
}

function DemoStage({ copy, active }: { copy: LandingCopy; active: number }) {
  const reduceMotion = useReducedMotion();

  return (
    <div className="demo-stage">
      <div className="demo-status">
        <span className="status-dot" />
        {active === 0 ? copy.demo.ready : copy.demo.extracting}
        <span className="cycle-label">cycle {active === 0 ? "a" : "b"}</span>
      </div>
      <AnimatePresence mode="wait" initial={false}>
        <motion.div
          animate={{ opacity: 1, rotate: 0, scale: 1, y: 0 }}
          className="screenshot-shell"
          exit={
            reduceMotion
              ? undefined
              : {
                  opacity: 0,
                  rotate: active === 0 ? -2 : 2,
                  scale: 0.96,
                  y: -16,
                }
          }
          initial={
            reduceMotion
              ? false
              : {
                  opacity: 0,
                  rotate: active === 0 ? 2 : -2,
                  scale: 0.96,
                  y: 20,
                }
          }
          key={active}
          transition={{ duration: 0.55, ease: [0.22, 1, 0.36, 1] }}
        >
          <div className="screenshot-topbar">
            <span>{active === 0 ? copy.demo.photo : copy.demo.note}</span>
            <span>•••</span>
          </div>
          {active === 0 ? (
            <CalendarCard copy={copy} />
          ) : (
            <VocabularyCard copy={copy} />
          )}
        </motion.div>
      </AnimatePresence>
      <div className="demo-orbit orbit-one" />
      <div className="demo-orbit orbit-two" />
    </div>
  );
}

function updateDemoPlayback(
  playbacks: DemoPlaybackSet,
  index: DemoKind,
  update: (playback: DemoPlayback) => DemoPlayback,
): DemoPlaybackSet {
  return index === 0
    ? [update(playbacks[0]), playbacks[1]]
    : [playbacks[0], update(playbacks[1])];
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

function DemoSourceScene({
  active,
  copy,
}: {
  active: DemoKind;
  copy: LandingCopy;
}) {
  return (
    <div className="screenshot-shell flow-source-phone">
      <div className="screenshot-topbar">
        <span>{active === 0 ? copy.demo.photo : copy.demo.note}</span>
        <span>•••</span>
      </div>
      {active === 0 ? (
        <CalendarCard copy={copy} />
      ) : (
        <VocabularySourceCard copy={copy} />
      )}
    </div>
  );
}

function DemoAnalysisScene({
  active,
  copy,
  reduceMotion,
}: {
  active: DemoKind;
  copy: LandingCopy;
  reduceMotion: boolean;
}) {
  const fields =
    active === 0 ? copy.modal.calendarFields : copy.modal.vocabularyFields;
  const values =
    active === 0
      ? [copy.demo.event, copy.demo.date, copy.demo.place]
      : copy.modal.vocabularyAnalysis;

  return (
    <div className="analysis-preview">
      <div className="analysis-thumbnail" aria-hidden="true">
        {active === 0 ? (
          <>
            <span className="analysis-thumbnail-kicker">
              {copy.demo.invite}
            </span>
            <strong>{copy.demo.event}</strong>
            <small>{copy.demo.date}</small>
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
        <p>{copy.modal.detected}</p>
        <h4>{copy.demo.extracting}</h4>
        <div>
          {fields.map((field, index) => (
            <motion.span
              animate={{ opacity: 1, x: 0 }}
              initial={reduceMotion ? false : { opacity: 0, x: 12 }}
              key={field}
              transition={{ delay: reduceMotion ? 0 : 0.14 * index }}
            >
              <i>
                <Icon name="check" size={12} />
              </i>
              <span>
                <small>{field}</small>
                <b>{values[index]}</b>
              </span>
            </motion.span>
          ))}
        </div>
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
        <span className="mini-tag">
          <Icon name="book" size={14} />
          {copy.hero.vocabulary}
        </span>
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

function DemoReadyScene({
  active,
  copy,
}: {
  active: DemoKind;
  copy: LandingCopy;
}) {
  return (
    <div className="flow-ready-card">
      <div className="flow-ready-heading">
        <span className="mini-tag">
          <Icon name={active === 0 ? "calendar" : "book"} size={14} />
          {active === 0 ? copy.hero.calendar : copy.hero.vocabulary}
        </span>
        <span className="flow-ready-state">
          <span className="status-dot" />
          {copy.demo.ready}
        </span>
      </div>
      {active === 0 ? (
        <>
          <h4>{copy.demo.event}</h4>
          <p>
            <Icon name="clock" size={15} />
            {copy.demo.date}
          </p>
          <p>
            <Icon name="pin" size={15} />
            {copy.demo.place}
          </p>
        </>
      ) : (
        <>
          <h4>skepticism</h4>
          <p className="flow-ready-pronunciation">
            /ˈskɛp.tɪ.sɪ.zəm/ · {copy.demo.noun}
          </p>
          <p>{copy.demo.definition}</p>
        </>
      )}
      <button aria-disabled="true" tabIndex={-1} type="button">
        {active === 0 ? copy.demo.addCalendar : copy.demo.addVocabulary}
        <Icon name="arrow" size={14} />
      </button>
    </div>
  );
}

function GuidedDemoStage({
  active,
  copy,
  phase,
}: {
  active: DemoKind;
  copy: LandingCopy;
  phase: DemoPhase;
}) {
  const reduceMotion = useReducedMotion() === true;
  const steps =
    active === 0 ? copy.modal.calendarSteps : copy.modal.vocabularySteps;
  const finalPhase = getFinalDemoPhase(active);

  return (
    <div className="guided-demo-stage">
      <div aria-live="polite" className="guided-demo-status" role="status">
        <span className="status-dot" />
        <span>{steps[phase]}</span>
        <b>
          {copy.modal.step} {phase + 1}/{steps.length}
        </b>
      </div>
      <div className="guided-demo-progress" aria-hidden="true">
        <motion.span
          animate={{ scaleX: (phase + 1) / steps.length }}
          transition={{ duration: reduceMotion ? 0 : 0.45 }}
        />
      </div>
      <AnimatePresence initial={false} mode="wait">
        <motion.div
          animate={{ opacity: 1, scale: 1, y: 0 }}
          className="guided-demo-scene"
          exit={reduceMotion ? undefined : { opacity: 0, scale: 0.985, y: -12 }}
          initial={reduceMotion ? false : { opacity: 0, scale: 0.985, y: 16 }}
          key={`${active}-${phase}`}
          transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
        >
          {phase === 0 && <DemoSourceScene active={active} copy={copy} />}
          {phase === 1 && (
            <DemoAnalysisScene
              active={active}
              copy={copy}
              reduceMotion={reduceMotion}
            />
          )}
          {active === 1 && phase === 2 && (
            <VocabularyChoiceScene copy={copy} reduceMotion={reduceMotion} />
          )}
          {phase === finalPhase && (
            <DemoReadyScene active={active} copy={copy} />
          )}
        </motion.div>
      </AnimatePresence>
      <div className="demo-orbit orbit-one" />
      <div className="demo-orbit orbit-two" />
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
  const [active, setActive] = useState(0);

  useEffect(() => {
    const interval = window.setInterval(
      () => setActive((current) => (current + 1) % 2),
      4200,
    );
    return () => window.clearInterval(interval);
  }, []);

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
          <div className="capability-row">
            <span>
              <Icon name="calendar" size={17} />
              {copy.hero.calendar}
            </span>
            <span>
              <Icon name="book" size={17} />
              {copy.hero.vocabulary}
            </span>
          </div>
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
          <DemoStage active={active} copy={copy} />
          <div className="hero-doodle doodle-one">⌁</div>
          <div className="hero-doodle doodle-two">✦</div>
        </motion.div>
      </section>
    </main>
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

function StepVisual({ index, copy }: { index: number; copy: LandingCopy }) {
  if (index === 0)
    return (
      <div className="step-visual">
        <CalendarCard compact copy={copy} />
      </div>
    );
  if (index === 1)
    return (
      <div className="step-visual share-sheet">
        <div className="share-app featured">
          <PeekIcon />
          Remnas
        </div>
        {copy.how.shareApps.map((app) => (
          <div className="share-app" key={app}>
            <span>{app.slice(0, 1)}</span>
            {app}
          </div>
        ))}
      </div>
    );
  return (
    <div className="step-visual result-card">
      <span className="mini-tag">
        <Icon name="calendar" size={14} />
        {copy.hero.calendar}
      </span>
      <h5>{copy.demo.event}</h5>
      <p>{copy.demo.date}</p>
      <button type="button" tabIndex={-1}>
        {copy.demo.addCalendar}
      </button>
    </div>
  );
}

function HowSection({ copy }: { copy: LandingCopy }) {
  return (
    <Reveal className="how-section section-pad" id="how">
      <div className="section-shell">
        <div className="section-heading light">
          <h2>{copy.how.title}</h2>
          <p>{copy.how.body}</p>
        </div>
        <div className="steps-grid">
          {copy.how.steps.map(([tag, title, body], index) => (
            <motion.article
              className="step-card"
              key={title}
              whileHover={{ y: -6 }}
              transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
            >
              <StepVisual copy={copy} index={index} />
              <div className="step-meta">
                <span>{String(index + 1).padStart(2, "0")}</span>
                <b>{tag}</b>
              </div>
              <h3>{title}</h3>
              <p>{body}</p>
            </motion.article>
          ))}
        </div>
      </div>
    </Reveal>
  );
}

function ExampleCard({
  icon,
  label,
  items,
  source,
}: {
  icon: string;
  label: string;
  items: readonly (readonly [string, string])[];
  source: string;
}) {
  return (
    <motion.article
      className="case-card"
      whileHover={{ y: -9 }}
      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
    >
      <div className="case-heading">
        <span>
          <Icon name={icon} size={20} />
        </span>
        <b>{label}</b>
      </div>
      <div className="case-items">
        {items.map(([title, result]) => (
          <div className="case-item" key={title}>
            <small>{source}</small>
            <h4>{title}</h4>
            <p>{result}</p>
          </div>
        ))}
      </div>
    </motion.article>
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
        <div className="cases-grid">
          <ExampleCard
            icon="calendar"
            items={copy.cases.calendarItems}
            label={copy.cases.calendar}
            source={copy.cases.source}
          />
          <ExampleCard
            icon="book"
            items={copy.cases.vocabularyItems}
            label={copy.cases.vocabulary}
            source={copy.cases.source}
          />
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
  const [active, setActive] = useState<DemoKind>(0);
  const [playbacks, setPlaybacks] = useState<DemoPlaybackSet>(() => [
    createDemoPlayback(!reduceMotion),
    createDemoPlayback(),
  ]);
  const playback = playbacks[active];
  const finalPhase = getFinalDemoPhase(active);
  const steps =
    active === 0 ? copy.modal.calendarSteps : copy.modal.vocabularySteps;

  useEffect(() => {
    if (!playback.playing) return;

    const durations =
      active === 0 ? calendarPhaseDurations : vocabularyPhaseDurations;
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

  function chooseDemo(next: DemoKind) {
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

  function replay() {
    setPlaybacks((current) =>
      updateDemoPlayback(current, active, () =>
        replayDemoPlayback(!reduceMotion),
      ),
    );
  }

  return (
    <ModalShell closeLabel={copy.modal.close} onClose={onClose}>
      <div className="demo-modal">
        <p className="modal-eyebrow">{copy.modal.eyebrow}</p>
        <h2>{copy.modal.title}</h2>
        <p>{copy.modal.body}</p>
        <div aria-label={copy.modal.title} className="demo-tabs" role="tablist">
          <button
            aria-controls="demo-tab-panel"
            aria-selected={active === 0}
            className={active === 0 ? "active" : ""}
            id="demo-tab-calendar"
            onClick={() => chooseDemo(0)}
            role="tab"
            type="button"
          >
            <span>1</span>
            {copy.hero.calendar}
          </button>
          <button
            aria-controls="demo-tab-panel"
            aria-selected={active === 1}
            className={active === 1 ? "active" : ""}
            id="demo-tab-vocabulary"
            onClick={() => chooseDemo(1)}
            role="tab"
            type="button"
          >
            <span>2</span>
            {copy.hero.vocabulary}
          </button>
        </div>
        <div
          aria-labelledby={
            active === 0 ? "demo-tab-calendar" : "demo-tab-vocabulary"
          }
          id="demo-tab-panel"
          role="tabpanel"
        >
          <div
            aria-label={copy.modal.progress}
            className={`demo-flow-steps ${active === 1 ? "four-steps" : ""}`}
            role="group"
          >
            {steps.map((label, index) => {
              const phase = index as DemoPhase;
              const selected = playback.phase === phase;
              const complete = playback.phase > phase;

              return (
                <button
                  aria-current={selected ? "step" : undefined}
                  className={`${selected ? "active" : ""} ${complete ? "complete" : ""}`}
                  key={label}
                  onClick={() => choosePhase(phase)}
                  type="button"
                >
                  <span>{complete ? "✓" : index + 1}</span>
                  <b>{label}</b>
                </button>
              );
            })}
          </div>
          <GuidedDemoStage active={active} copy={copy} phase={playback.phase} />
          <div className="demo-playback-controls">
            <button
              className="playback-button primary"
              onClick={togglePlayback}
              type="button"
            >
              <span aria-hidden="true">{playback.playing ? "Ⅱ" : "▶"}</span>
              {playback.playing ? copy.modal.pause : copy.modal.play}
            </button>
            <button className="playback-button" onClick={replay} type="button">
              <span aria-hidden="true">↻</span>
              {copy.modal.replay}
            </button>
          </div>
        </div>
      </div>
    </ModalShell>
  );
}

export function LandingPage() {
  const [locale, setLocale] = useState<Locale>("en");
  const [modal, setModal] = useState<ModalName>(null);
  const copy = landingCopy[locale];

  useEffect(() => {
    document.documentElement.lang = locale;
  }, [locale]);

  return (
    <MotionConfig reducedMotion="user">
      <div className="landing-page">
        <Header
          copy={copy}
          locale={locale}
          onLocale={setLocale}
          onWaitlist={() => setModal("waitlist")}
        />
        <Hero
          copy={copy}
          onDemo={() => setModal("demo")}
          onWaitlist={() => setModal("waitlist")}
        />
        <ProblemSection copy={copy} />
        <HowSection copy={copy} />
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
