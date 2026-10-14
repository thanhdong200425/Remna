// Makes the PNG brand images in public/ from the brand shapes:
//
//   public/og.png                1200 x 630, the picture a chat app or social site shows for a link
//   public/apple-touch-icon.png  180 x 180, the icon on an iPhone home screen
//   public/favicon-48.png        48 x 48, for browsers and search results that do not use the SVG
//   public/email/wordmark-white.png  the white wordmark at the top of the code email
//   public/email/peek.png            Peek above the code in the code email
//
// Run `yarn brand:images` in landing/ after the wordmark or the mascot changes. It needs
// `rsvg-convert` (macOS: `brew install librsvg`). The images have no text set in a font: the
// wordmark is a path, so the result is the same on every machine.

import { execFileSync } from "node:child_process";
import {
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

import {
  peekBodyPath,
  peekSparklePath,
  wordmarkPath,
  wordmarkViewBox,
} from "../src/brand-shapes.ts";

const publicDir = fileURLToPath(new URL("../public/", import.meta.url));

// The brand colours. They are read from the stylesheet so this script cannot use old values.
const css = readFileSync(
  new URL("../src/landing-page.css", import.meta.url),
  "utf8",
);
function cssColor(name) {
  const match = css.match(new RegExp(`--${name}:\\s*(#[0-9a-fA-F]{6});`));
  if (!match) {
    throw new Error(`landing-page.css has no colour --${name}`);
  }
  return match[1];
}
const cobalt = cssColor("cobalt");
const ink = cssColor("ink");
const lime = cssColor("lime");

// Peek on the 108-unit canvas of the Android icon (ic_launcher_foreground.xml).
const peek = `
  <path d="${peekBodyPath}" fill="#fff"/>
  <circle cx="44" cy="64" r="5" fill="${ink}"/>
  <circle cx="64" cy="64" r="5" fill="${ink}"/>
  <circle cx="45.7" cy="62.2" r="1.7" fill="#fff"/>
  <circle cx="65.7" cy="62.2" r="1.7" fill="#fff"/>
  <circle cx="35.5" cy="74" r="3.2" fill="${lime}"/>
  <circle cx="72.5" cy="74" r="3.2" fill="${lime}"/>
  <path d="${peekSparklePath}" fill="${lime}" stroke="${lime}" stroke-linejoin="round" stroke-width="1.5"/>`;

// The link preview. Like the splash screen: cobalt, the white wordmark, and Peek at the bottom
// edge. The preview already shows the page title next to the picture, so the picture has no text.
const [, , wordmarkWidth, wordmarkHeight] = wordmarkViewBox.split(" ").map(Number);
const ogWordmarkWidth = 520;
const ogWordmarkScale = ogWordmarkWidth / wordmarkWidth;
const ogWordmarkTop = (630 - wordmarkHeight * ogWordmarkScale) / 2;
const ogPeekScale = 6.6;
const ogImage = `<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="630" viewBox="0 0 1200 630">
  <rect width="1200" height="630" fill="${cobalt}"/>
  <g transform="translate(96 ${ogWordmarkTop.toFixed(1)}) scale(${ogWordmarkScale.toFixed(5)})">
    <path d="${wordmarkPath}" fill="#fff"/>
  </g>
  <g transform="translate(${(900 - 54 * ogPeekScale).toFixed(1)} ${(630 - 96 * ogPeekScale).toFixed(1)}) scale(${ogPeekScale})">${peek}
  </g>
</svg>`;

// The iPhone icon. iOS rounds the corners itself, so the square has no rounded corners.
const squareIcon = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72">
  <rect x="18" y="18" width="72" height="72" fill="${cobalt}"/>${peek}
</svg>`;

// The two images of the code email (nestjs-backend/src/auth/code-email.ts). Email apps do not show
// SVG, so they are PNG files with a transparent background, at 3 times the size the email shows.
// The email shows the wordmark 100 px wide and Peek 119 x 98 px.
const emailScale = 3;
const emailWordmark = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${wordmarkViewBox}">
  <path d="${wordmarkPath}" fill="#fff"/>
</svg>`;
// Peek without the square: the view ends at y = 80, so the body has a straight bottom edge. The
// email puts that edge on the top of the white box with the code.
const emailPeek = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="20 24 68 56">${peek}
</svg>`;

const images = [
  { file: "og.png", svg: ogImage, width: 1200, height: 630 },
  { file: "apple-touch-icon.png", svg: squareIcon, width: 180, height: 180 },
  {
    file: "favicon-48.png",
    svg: readFileSync(join(publicDir, "favicon.svg"), "utf8"),
    width: 48,
    height: 48,
  },
  {
    file: "email/wordmark-white.png",
    svg: emailWordmark,
    width: 100 * emailScale,
    height: Math.round(((100 * wordmarkHeight) / wordmarkWidth) * emailScale),
  },
  {
    file: "email/peek.png",
    svg: emailPeek,
    width: 119 * emailScale,
    height: 98 * emailScale,
  },
];

const workDir = mkdtempSync(join(tmpdir(), "remnas-brand-"));
mkdirSync(join(publicDir, "email"), { recursive: true });
try {
  for (const image of images) {
    const source = join(workDir, `${image.file.replace("/", "-")}.svg`);
    writeFileSync(source, image.svg);
    execFileSync("rsvg-convert", [
      "--width",
      String(image.width),
      "--height",
      String(image.height),
      "--output",
      join(publicDir, image.file),
      source,
    ]);
    console.log(`wrote public/${image.file} (${image.width} x ${image.height})`);
  }
} finally {
  rmSync(workDir, { recursive: true, force: true });
}
