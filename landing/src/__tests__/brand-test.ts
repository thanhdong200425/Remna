// The landing page copies the brand from the Android app. These tests read the Android resource
// files, so a change on one side fails here until the other side has the same change.
// `?raw` makes Vite give the file content as a string, so the tests need no Node file API.
import androidIcon from "../../../android/app/src/main/res/drawable/ic_launcher_foreground.xml?raw";
import androidWordmark from "../../../android/app/src/main/res/drawable/ic_wordmark_remna.xml?raw";
import androidColors from "../../../android/app/src/main/res/values/colors.xml?raw";
import favicon from "../../public/favicon.svg?raw";
import {
  peekBodyPath,
  peekSparklePath,
  wordmarkPath,
  wordmarkViewBox,
} from "../brand-shapes";
import css from "../landing-page.css?raw";

function androidColor(name: string) {
  const match = androidColors.match(
    new RegExp(`<color name="${name}">(#[0-9A-Fa-f]{6})</color>`),
  );
  if (!match) {
    throw new Error(`colors.xml has no colour named ${name}`);
  }
  return match[1].toLowerCase();
}

function cssVariable(name: string) {
  const match = css.match(new RegExp(`--${name}:\\s*([^;]+);`));
  if (!match) {
    throw new Error(`landing-page.css has no variable --${name}`);
  }
  return match[1].trim().toLowerCase();
}

function rgbTriplet(hex: string) {
  return [1, 3, 5]
    .map((start) => parseInt(hex.slice(start, start + 2), 16))
    .join(", ");
}

describe("brand colours", () => {
  it.each([
    ["cobalt", "brand_cobalt"],
    ["ink", "brand_ink"],
    ["lime", "brand_lime"],
  ])("--%s is the Android colour %s", (variable, androidName) => {
    const hex = androidColor(androidName);

    expect(cssVariable(variable)).toBe(hex);
    expect(cssVariable(`${variable}-rgb`)).toBe(rgbTriplet(hex));
    expect(favicon.toLowerCase()).toContain(hex);
  });

  it("uses no colour in the favicon outside the brand colours and white", () => {
    const used = new Set(
      [...favicon.matchAll(/#[0-9A-Fa-f]{6}/g)].map(([hex]) =>
        hex.toLowerCase(),
      ),
    );

    expect([...used].sort()).toEqual(
      [
        androidColor("brand_cobalt"),
        androidColor("brand_ink"),
        androidColor("brand_lime"),
        "#ffffff",
      ].sort(),
    );
  });
});

describe("brand shapes", () => {
  it.each([
    ["the body", peekBodyPath],
    ["the sparkle", peekSparklePath],
  ])("draws %s of Peek with the Android path", (_name, path) => {
    expect(androidIcon).toContain(`android:pathData="${path}"`);
    expect(favicon).toContain(`d="${path}"`);
  });

  it("uses the Android wordmark path and canvas size", () => {
    expect(androidWordmark).toContain(`android:pathData="${wordmarkPath}"`);

    const [, , width, height] = wordmarkViewBox.split(" ");
    expect(androidWordmark).toContain(`android:viewportWidth="${width}"`);
    expect(androidWordmark).toContain(`android:viewportHeight="${height}"`);
  });
});
