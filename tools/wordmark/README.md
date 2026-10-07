# Wordmark generator

`make_wordmark.py` turns a word into the vector path that the app and the landing page use as
the logo text. Use it when the app name changes.

## Why a script

- The wordmark is Bricolage Grotesque ExtraBold, but the app does not ship the font file.
- Three files must hold the same shape:
  - `android/app/src/main/res/drawable/ic_wordmark_remna.xml`
  - `android/app/src/main/java/com/dong/remna/feature/splash/ui/SplashScreen.kt` (`WORDMARK_WIDTH`)
  - `landing/src/brand-shapes.ts`
- The script writes all three, so they cannot differ by a copy mistake.

## Setup (one time)

Run these commands in `tools/wordmark/`. The font and the Python folder are ignored by git.

```sh
python3 -m venv .venv
.venv/bin/pip install fonttools
curl -L -o BricolageGrotesque.ttf \
  "https://raw.githubusercontent.com/google/fonts/main/ofl/bricolagegrotesque/BricolageGrotesque%5Bopsz%2Cwdth%2Cwght%5D.ttf"
```

The font has the SIL Open Font License. It comes from the `google/fonts` repository.

## Use

Print the numbers and the path, and change nothing:

```sh
.venv/bin/python make_wordmark.py remnas --font BricolageGrotesque.ttf
```

Update the three files:

```sh
.venv/bin/python make_wordmark.py remnas --font BricolageGrotesque.ttf --write
```

- Running `--write` again with the same word changes nothing.
- After a change, run `yarn --cwd landing brand:images`. The link preview picture
  (`landing/public/og.png`) shows the wordmark, so it must be made again.
- Then run `yarn --cwd landing verify`. `brand-test.ts` fails if the landing page and the Android
  file do not have the same path.
- Then run the Android checks and look at the splash screen on a device.

## Settings

The settings are constants at the top of the script. They are the approved design:

| Setting        | Value                         |
| -------------- | ----------------------------- |
| Weight         | 800                           |
| Optical size   | 62                            |
| Width          | 100 (normal)                  |
| Letter spacing | -0.045 em                     |
| Kerning        | on (the font's `kern` pairs)  |
| Units          | 1000 per em, one decimal place |

With these settings the script reproduced the earlier "remna" path character for character.
