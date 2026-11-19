import type { AppLanguage } from '../common/language';
import type { CodePurpose } from './auth.schemas';

export const SITE_URL = 'https://remnas.app';

/**
 * Files of the landing page (`landing/public/email/`), made by
 * `yarn brand:images` in `landing/`. Email apps do not show SVG.
 */
export const EMAIL_IMAGES = {
  wordmark: `${SITE_URL}/email/wordmark-white.png`,
  peek: `${SITE_URL}/email/peek.png`,
};

/**
 * The brand colours, with the names of the variables in
 * `landing/src/landing-page.css`. A test compares them. The email has no
 * dark version.
 */
export const EMAIL_COLORS = {
  cobalt: '#2B4BFF',
  'cobalt-soft': '#E3E8FF',
  ink: '#0B1340',
  muted: '#555C7C',
  page: '#F3F5F8',
  tonal: '#E3E8F0',
};

type EmailText = {
  purpose: Record<CodePurpose, { title: string; line: string }>;
  subject: (code: string) => string;
  validity: (minutes: number) => string;
  ignore: string;
  /** The hero title of the landing page in the same language. */
  tagline: string;
};

/** The text of the email in each app language. */
const TEXT: Record<AppLanguage, EmailText> = {
  en: {
    purpose: {
      signup: {
        title: 'Confirm your email',
        line: 'Enter this code in the Remnas app to create your account.',
      },
      login: {
        title: 'Your sign-in code',
        line: 'Enter this code in the Remnas app to sign in.',
      },
      password_reset: {
        title: 'Reset your password',
        line: 'Enter this code in the Remnas app to set a new password.',
      },
    },
    subject: (code) => `Your Remnas code: ${code}`,
    validity: (minutes) =>
      `Works for ${minutes} minutes. Do not share it with anyone.`,
    ignore: 'If you did not ask for this code, you can ignore this email.',
    tagline: 'Remnas · Turn screenshots into actions, not clutter.',
  },
  vi: {
    purpose: {
      signup: {
        title: 'Xác nhận email của bạn',
        line: 'Nhập mã này trong app Remnas để tạo tài khoản.',
      },
      login: {
        title: 'Mã đăng nhập của bạn',
        line: 'Nhập mã này trong app Remnas để đăng nhập.',
      },
      password_reset: {
        title: 'Đặt lại mật khẩu',
        line: 'Nhập mã này trong app Remnas để đặt mật khẩu mới.',
      },
    },
    subject: (code) => `Mã Remnas của bạn: ${code}`,
    validity: (minutes) =>
      `Mã dùng được trong ${minutes} phút. Đừng chia sẻ mã này với ai.`,
    ignore: 'Nếu bạn không yêu cầu mã này, hãy bỏ qua email này.',
    tagline:
      'Remnas · Biến screenshot thành hành động, không còn nằm quên trong thư viện.',
  },
};

// Gmail does not load web fonts, so the email uses the font of the phone.
const FONT =
  "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif";

// Space after the preview text, so the inbox list does not show the code
// line or the alt text of the images after it.
const PREVIEW_FILLER = '&#847;&zwnj;&nbsp;'.repeat(40);

const HTML_ESCAPES: Record<string, string> = {
  '&': '&amp;',
  '<': '&lt;',
  '>': '&gt;',
  '"': '&quot;',
  "'": '&#39;',
};

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (char) => HTML_ESCAPES[char]);
}

export type CodeEmailContent = { subject: string; text: string; html: string };

/**
 * The subject, the plain-text part and the HTML part of a code email. Every
 * email has both parts: some apps and spam filters read only the text.
 *
 * The HTML uses tables and inline styles, because Gmail drops most of a
 * `<style>` block and Outlook has no flexbox.
 */
export function codeEmailContent(
  purpose: CodePurpose,
  code: string,
  minutes: number,
  language: AppLanguage,
): CodeEmailContent {
  const words = TEXT[language];
  const { title, line } = words.purpose[purpose];
  const validity = words.validity(minutes);
  const subject = words.subject(code);
  const ignoreLine = words.ignore;
  const tagline = words.tagline;

  const text = [
    title,
    line,
    code,
    validity,
    ignoreLine,
    `${tagline}\n${SITE_URL}`,
  ].join('\n\n');

  // The code is 6 digits from `AuthCodeService`. It is the one value from
  // outside this file, so it is escaped anyway.
  const safeCode = escapeHtml(code);
  const c = EMAIL_COLORS;
  const html = `<!doctype html>
<html lang="${language}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light only">
<meta name="supported-color-schemes" content="light only">
<title>${escapeHtml(words.subject(code))}</title>
</head>
<body style="margin:0; padding:0; background-color:${c.page};">
<div style="display:none; max-height:0; overflow:hidden; mso-hide:all;">${line}${PREVIEW_FILLER}</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:${c.page};">
<tr><td align="center" style="padding:24px 12px 32px;">
<!--[if mso]><table role="presentation" width="480" cellpadding="0" cellspacing="0" border="0"><tr><td><![endif]-->
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:480px;">
<tr><td align="center" style="background-color:${c.cobalt}; border-radius:16px 16px 0 0; padding:28px 24px 0; font-family:${FONT};">
<img src="${EMAIL_IMAGES.wordmark}" width="100" height="17" alt="Remnas" style="display:block; margin:0 auto; border:0; color:#FFFFFF; font-family:${FONT}; font-size:18px; font-weight:700; line-height:17px;">
<h1 style="margin:24px 0 6px; font-family:${FONT}; font-size:24px; line-height:30px; text-wrap:balance; font-weight:700; color:#FFFFFF;">${title}</h1>
<p style="margin:0 0 20px; font-family:${FONT}; font-size:15px; line-height:22px; text-wrap:balance; color:${c['cobalt-soft']};">${line}</p>
<img src="${EMAIL_IMAGES.peek}" width="119" height="98" alt="" style="display:block; margin:0 auto; border:0;">
</td></tr>
<tr><td align="center" style="background-color:#FFFFFF; border-radius:0 0 16px 16px; padding:8px 24px 26px; font-family:${FONT};">
<p style="margin:0; padding-left:10px; font-family:${FONT}; font-size:40px; line-height:48px; font-weight:700; letter-spacing:10px; color:${c.ink};">${safeCode}</p>
<p style="margin:8px 0 0; font-family:${FONT}; font-size:14px; line-height:21px; text-wrap:balance; color:${c.muted};">${validity}</p>
<p style="margin:20px 0 0; padding-top:16px; border-top:1px solid ${c.tonal}; font-family:${FONT}; font-size:14px; line-height:21px; text-wrap:balance; color:${c.muted};">${ignoreLine}</p>
</td></tr>
<tr><td align="center" style="padding:20px 12px 0; font-family:${FONT}; font-size:13px; line-height:20px; text-wrap:balance; color:${c.muted};">
${tagline}<br>
<a href="${SITE_URL}" style="color:${c.cobalt}; font-weight:600; text-decoration:none;">remnas.app</a>
</td></tr>
</table>
<!--[if mso]></td></tr></table><![endif]-->
</td></tr>
</table>
</body>
</html>
`;

  return { subject, text, html };
}
