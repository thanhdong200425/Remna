import {
  AnimatePresence,
  MotionConfig,
  motion,
  useReducedMotion,
} from "motion/react";
import { FormEvent, ReactNode, useEffect, useId, useState } from "react";

import { landingCopy, type LandingCopy, type Locale } from "./landing-copy";
import { isValidWaitlistEmail } from "./waitlist";

import "./landing-page.css";

type ModalName = "demo" | "waitlist" | null;

const iconNames = ["arrow", "clock", "check"] as const;

function asset(name: string) {
  const baseUrl = (process.env.EXPO_BASE_URL ?? "/").replace(/\/?$/, "/");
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
    <a className="brand" href="#top" aria-label="Remna">
      <span className="brand-mark">
        <Icon name="scan" size={19} />
      </span>
      <span>Remna</span>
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
            <span className="status-dot amber" />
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
          <span>
            <Icon name="scan" size={19} />
          </span>
          Remna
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
          <motion.article
            className="case-card discovery-card"
            whileHover={{ y: -9 }}
            transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
          >
            <div className="case-heading">
              <span>
                <Icon name="compass" size={22} />
              </span>
              <b>{copy.cases.discoverTag}</b>
            </div>
            <div className="discovery-orbit">
              <span />
              <span />
              <span />
            </div>
            <h3>{copy.cases.discoverTitle}</h3>
            <p>{copy.cases.discoverBody}</p>
            <div className="discovery-note">
              <Icon name="arrow" size={15} />
              {copy.cases.discoverNote}
            </div>
          </motion.article>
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

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!isValidWaitlistEmail(email)) {
      setError(copy.waitlist.invalid);
      return;
    }
    setError("");
    setDone(true);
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
            <button className="button button-primary" type="submit">
              {copy.waitlist.submit}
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
  const [active, setActive] = useState(0);
  return (
    <ModalShell closeLabel={copy.modal.close} onClose={onClose}>
      <div className="demo-modal">
        <p className="modal-eyebrow">{copy.modal.eyebrow}</p>
        <h2>{copy.modal.title}</h2>
        <p>{copy.modal.body}</p>
        <div className="demo-tabs">
          <button
            className={active === 0 ? "active" : ""}
            onClick={() => setActive(0)}
            type="button"
          >
            <span>1</span>
            {copy.hero.calendar}
          </button>
          <button
            className={active === 1 ? "active" : ""}
            onClick={() => setActive(1)}
            type="button"
          >
            <span>2</span>
            {copy.hero.vocabulary}
          </button>
        </div>
        <DemoStage active={active} copy={copy} />
        <button
          className="replay-button"
          onClick={() => setActive((value) => (value + 1) % 2)}
          type="button"
        >
          ↻ {copy.modal.replay}
        </button>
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
          <span>© 2026 Remna</span>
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
