import sharp from 'sharp';

/**
 * A synthetic screenshot, described as text. The test set keeps no image file:
 * every case is drawn from these blocks when the script runs.
 */
export type Block =
  | { type: 'heading'; text: string }
  | { type: 'text'; text: string; muted?: boolean }
  | { type: 'bubble'; text: string; mine?: boolean }
  | { type: 'card'; lines: string[] }
  | { type: 'row'; left: string; right?: string };

export type Screen = { app: string; blocks: Block[] };

const WIDTH = 540;
const PADDING = 28;
const FONT = 'Helvetica, Arial, sans-serif';
const LINE_HEIGHT = 32;
const GAP = 22;

function escapeXml(value: string): string {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&apos;');
}

/** SVG text does not wrap, so lines are cut by character count. */
function wrap(text: string, maxChars: number): string[] {
  const lines: string[] = [];
  let current = '';
  for (const word of text.split(/\s+/)) {
    const next = current ? `${current} ${word}` : word;
    if (next.length > maxChars && current) {
      lines.push(current);
      current = word;
    } else {
      current = next;
    }
  }
  if (current) lines.push(current);
  return lines;
}

function textLine(
  x: number,
  y: number,
  value: string,
  options: { size?: number; weight?: number; fill?: string; anchor?: string },
): string {
  const {
    size = 22,
    weight = 400,
    fill = '#1c1f24',
    anchor = 'start',
  } = options;
  return `<text x="${x}" y="${y}" font-family="${FONT}" font-size="${size}" font-weight="${weight}" fill="${fill}" text-anchor="${anchor}">${escapeXml(value)}</text>`;
}

export function screenSvg(screen: Screen): string {
  const parts: string[] = [];
  let y = 96;

  for (const block of screen.blocks) {
    if (block.type === 'heading') {
      for (const line of wrap(block.text, 30)) {
        y += 36;
        parts.push(textLine(PADDING, y, line, { size: 28, weight: 700 }));
      }
    } else if (block.type === 'text') {
      for (const line of wrap(block.text, 42)) {
        y += LINE_HEIGHT;
        parts.push(
          textLine(PADDING, y, line, {
            fill: block.muted ? '#6b7280' : '#1c1f24',
          }),
        );
      }
    } else if (block.type === 'bubble') {
      const lines = wrap(block.text, 32);
      const height = lines.length * LINE_HEIGHT + 24;
      const width = 400;
      const x = block.mine ? WIDTH - PADDING - width : PADDING;
      parts.push(
        `<rect x="${x}" y="${y}" width="${width}" height="${height}" rx="18" fill="${block.mine ? '#dbeafe' : '#eef0f3'}"/>`,
      );
      lines.forEach((line, index) => {
        parts.push(
          textLine(x + 18, y + 34 + index * LINE_HEIGHT, line, { size: 21 }),
        );
      });
      y += height;
    } else if (block.type === 'card') {
      const wrapped = block.lines.flatMap((line, index) =>
        wrap(line, 38).map((text) => ({ text, first: index === 0 })),
      );
      const height = wrapped.length * LINE_HEIGHT + 28;
      parts.push(
        `<rect x="${PADDING}" y="${y}" width="${WIDTH - PADDING * 2}" height="${height}" rx="16" fill="#ffffff" stroke="#d5d9e0" stroke-width="2"/>`,
      );
      wrapped.forEach((line, index) => {
        parts.push(
          textLine(PADDING + 18, y + 38 + index * LINE_HEIGHT, line.text, {
            weight: line.first ? 700 : 400,
          }),
        );
      });
      y += height;
    } else {
      y += LINE_HEIGHT;
      parts.push(textLine(PADDING, y, block.left, {}));
      if (block.right) {
        parts.push(
          textLine(WIDTH - PADDING, y, block.right, {
            fill: '#6b7280',
            anchor: 'end',
          }),
        );
      }
      y += 10;
      parts.push(
        `<line x1="${PADDING}" y1="${y}" x2="${WIDTH - PADDING}" y2="${y}" stroke="#e5e7eb" stroke-width="1"/>`,
      );
    }
    y += GAP;
  }

  const height = Math.max(y + 40, 640);
  return [
    `<svg xmlns="http://www.w3.org/2000/svg" width="${WIDTH}" height="${height}" viewBox="0 0 ${WIDTH} ${height}">`,
    `<rect width="${WIDTH}" height="${height}" fill="#f7f8fa"/>`,
    `<rect width="${WIDTH}" height="76" fill="#ffffff"/>`,
    `<line x1="0" y1="76" x2="${WIDTH}" y2="76" stroke="#e5e7eb" stroke-width="1"/>`,
    textLine(PADDING, 48, screen.app, { size: 24, weight: 700 }),
    ...parts,
    '</svg>',
  ].join('');
}

export function renderPng(screen: Screen): Promise<Buffer> {
  return sharp(Buffer.from(screenSvg(screen)))
    .png()
    .toBuffer();
}
