import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import {
  codeEmailContent,
  EMAIL_COLORS,
  EMAIL_IMAGES,
  SITE_URL,
} from './code-email';

const landingDir = join(__dirname, '../../../landing');

describe(codeEmailContent.name, () => {
  it.each([
    [
      'signup',
      'Confirm your email',
      'Enter this code in the Remnas app to create your account.',
    ],
    [
      'login',
      'Your sign-in code',
      'Enter this code in the Remnas app to sign in.',
    ],
    [
      'password_reset',
      'Reset your password',
      'Enter this code in the Remnas app to set a new password.',
    ],
  ] as const)(
    'writes the %s title and line in both parts',
    (purpose, title, line) => {
      const email = codeEmailContent(purpose, '048213', 10);

      expect(email.subject).toBe('Your Remnas code: 048213');
      for (const part of [email.text, email.html]) {
        expect(part).toContain(title);
        expect(part).toContain(line);
        expect(part).toContain('048213');
        expect(part).toContain(
          'Works for 10 minutes. Do not share it with anyone.',
        );
        expect(part).toContain(
          'If you did not ask for this code, you can ignore this email.',
        );
      }
    },
  );

  it('ends the text part with the tagline and the site', () => {
    const { text } = codeEmailContent('login', '123456', 10);

    expect(text).toMatch(
      /Remnas · Turn screenshots into actions, not clutter\.\nhttps:\/\/remnas\.app$/,
    );
  });

  it('escapes the code in the HTML part', () => {
    const { html } = codeEmailContent('login', '<b>&', 10);

    expect(html).toContain('&lt;b&gt;&amp;');
    expect(html).not.toContain('<b>&');
  });

  it('links images that the landing page serves', () => {
    const { html } = codeEmailContent('login', '123456', 10);

    for (const url of Object.values(EMAIL_IMAGES)) {
      expect(html).toContain(`src="${url}"`);
      expect(url.startsWith(`${SITE_URL}/email/`)).toBe(true);
      const file = url.slice(SITE_URL.length + 1);
      expect(existsSync(join(landingDir, 'public', file))).toBe(true);
    }
  });

  it('uses the brand colours of the landing page', () => {
    const css = readFileSync(join(landingDir, 'src/landing-page.css'), 'utf8');

    for (const [name, color] of Object.entries(EMAIL_COLORS)) {
      const match = css.match(new RegExp(`--${name}:\\s*(#[0-9a-fA-F]{6});`));
      expect(match?.[1].toUpperCase()).toBe(color);
    }
  });
});
