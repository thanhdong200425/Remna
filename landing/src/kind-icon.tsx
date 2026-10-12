import type { Kind } from "./kinds";

// One line drawing per kind, on a 14-unit canvas. The event and word drawings are the paths of
// the old calendar.svg and book.svg files.
const paths: Record<Kind, readonly string[]> = {
  event: [
    "M10.5 2.917h-7c-.805 0-1.458.653-1.458 1.458v5.833c0 .806.653 1.459 1.458 1.459h7c.805 0 1.458-.653 1.458-1.459V4.375c0-.805-.653-1.458-1.458-1.458Z",
    "M2.042 5.542h9.916M4.667 2.042v1.75M9.333 2.042v1.75",
  ],
  word: [
    "M2.333 3.208c0-.309.123-.606.342-.825.219-.218.516-.341.825-.341h2.917v8.75H3.5c-.309 0-.606.123-.825.341a1.167 1.167 0 0 0-.342.825v-8.75Z",
    "M11.667 3.208c0-.309-.123-.606-.342-.825a1.167 1.167 0 0 0-.825-.341H7.583v8.75H10.5c.309 0 .606.123.825.341.219.219.342.516.342.825v-8.75Z",
  ],
  place: [
    "M7 12.25c2.333-2.625 3.792-4.492 3.792-6.125A3.792 3.792 0 0 0 7 2.333a3.792 3.792 0 0 0-3.792 3.792C3.208 7.758 4.667 9.625 7 12.25Z",
    "M7 7.35a1.342 1.342 0 1 0 0-2.684 1.342 1.342 0 0 0 0 2.684Z",
  ],
  contact: [
    "M7 7a2.1 2.1 0 1 0 0-4.2A2.1 2.1 0 0 0 7 7Z",
    "M2.917 11.667c0-1.933 1.828-3.209 4.083-3.209s4.083 1.276 4.083 3.209",
  ],
  task: [
    "M4.083 2.333h5.834c.966 0 1.75.784 1.75 1.75v5.834c0 .966-.784 1.75-1.75 1.75H4.083c-.966 0-1.75-.784-1.75-1.75V4.083c0-.966.784-1.75 1.75-1.75Z",
    "m4.9 7.15 1.4 1.4 2.8-2.95",
  ],
  reminder: [
    "M7 1.75a.58.58 0 0 1 .583.583v.7a3.2 3.2 0 0 1 2.625 3.15v1.4c0 .4.14.79.39 1.1l.5.6H2.9l.5-.6c.25-.31.4-.7.4-1.1V6.183A3.2 3.2 0 0 1 6.417 3.033v-.7A.58.58 0 0 1 7 1.75Z",
    "M5.542 10.792a1.458 1.458 0 0 0 2.916 0",
  ],
  note: [
    "M8.167 2.042H4.083c-.644 0-1.166.522-1.166 1.166v7.584c0 .644.522 1.166 1.166 1.166h5.834c.644 0 1.166-.522 1.166-1.166V4.958L8.167 2.042Z",
    "M8.167 2.042v2.916h2.916M5.25 7.583h3.5M5.25 9.625h2.333",
  ],
};

// The lines take the text colour of the parent, so a chip can change colour when it is selected.
// An <img> of an SVG file cannot do that.
export function KindIcon({ kind, size = 16 }: { kind: Kind; size?: number }) {
  return (
    <svg
      aria-hidden="true"
      className="kind-icon"
      fill="none"
      height={size}
      viewBox="0 0 14 14"
      width={size}
    >
      {paths[kind].map((d) => (
        <path
          d={d}
          key={d}
          stroke="currentColor"
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeWidth="0.95"
        />
      ))}
    </svg>
  );
}
