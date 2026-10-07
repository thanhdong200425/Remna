import {
  peekBodyPath,
  peekSparklePath,
  wordmarkPath,
  wordmarkViewBox,
} from "./brand-shapes";

// The app icon: Peek on cobalt. The viewBox is the middle 72 units of the 108-unit canvas, which
// is the part an Android launcher shows. The CSS class rounds the corners and cuts the body at the
// bottom edge, like the launcher mask does. The colours come from the CSS variables in :root.
export function PeekIcon() {
  return (
    <svg aria-hidden="true" className="brand-icon" viewBox="18 18 72 72">
      <rect fill="var(--cobalt)" height="72" width="72" x="18" y="18" />
      <path d={peekBodyPath} fill="#fff" />
      <circle cx="44" cy="64" fill="var(--ink)" r="5" />
      <circle cx="64" cy="64" fill="var(--ink)" r="5" />
      <circle cx="45.7" cy="62.2" fill="#fff" r="1.7" />
      <circle cx="65.7" cy="62.2" fill="#fff" r="1.7" />
      <circle cx="35.5" cy="74" fill="var(--lime)" r="3.2" />
      <circle cx="72.5" cy="74" fill="var(--lime)" r="3.2" />
      <path
        d={peekSparklePath}
        fill="var(--lime)"
        stroke="var(--lime)"
        strokeLinejoin="round"
        strokeWidth="1.5"
      />
    </svg>
  );
}

// The word "remnas" as a shape. It takes the text colour of its parent.
export function Wordmark() {
  return (
    <svg aria-hidden="true" className="brand-wordmark" viewBox={wordmarkViewBox}>
      <path d={wordmarkPath} fill="currentColor" />
    </svg>
  );
}
