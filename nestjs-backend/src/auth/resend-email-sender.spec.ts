import type { ConfigService } from '@nestjs/config';
import { ResendEmailSender } from './resend-email-sender';

describe(ResendEmailSender.name, () => {
  const settings: Record<string, string> = {
    RESEND_API_KEY: 're_test_key',
    EMAIL_FROM: 'Remnas <login@remnas.app>',
  };
  const config = { getOrThrow: (key: string) => settings[key] };

  it('sends the code with the key, the sender, the address and both parts', async () => {
    const send = jest.fn().mockResolvedValue({ ok: true, status: 200 });
    const sender = new ResendEmailSender(
      config as unknown as ConfigService,
      send,
    );

    await sender.sendCode({
      to: 'an@example.com',
      purpose: 'login',
      code: '123456',
      language: 'en',
    });

    const [url, init] = send.mock.calls[0] as [string, RequestInit];
    expect(url).toBe('https://api.resend.com/emails');
    expect(init.headers).toMatchObject({ Authorization: 'Bearer re_test_key' });
    const body = JSON.parse(init.body as string) as Record<string, unknown>;
    expect(body).toMatchObject({
      from: 'Remnas <login@remnas.app>',
      to: ['an@example.com'],
      subject: 'Your Remnas code: 123456',
    });
    expect(body.text).toContain(
      'Enter this code in the Remnas app to sign in.',
    );
    expect(body.text).toContain('Works for 10 minutes.');
    expect(body.html).toEqual(expect.stringContaining('>123456</p>'));
  });

  it('sends the email in the language of the request', async () => {
    const send = jest.fn().mockResolvedValue({ ok: true, status: 200 });
    const sender = new ResendEmailSender(
      config as unknown as ConfigService,
      send,
    );

    await sender.sendCode({
      to: 'an@example.com',
      purpose: 'login',
      code: '123456',
      language: 'vi',
    });

    const [, init] = send.mock.calls[0] as [string, RequestInit];
    const body = JSON.parse(init.body as string) as Record<string, unknown>;
    expect(body.subject).toBe('Mã Remnas của bạn: 123456');
    expect(body.text).toContain('Nhập mã này trong app Remnas để đăng nhập.');
    expect(body.html).toEqual(expect.stringContaining('<html lang="vi">'));
  });

  it('throws when Resend refuses the email', async () => {
    const send = jest.fn().mockResolvedValue({ ok: false, status: 422 });
    const sender = new ResendEmailSender(
      config as unknown as ConfigService,
      send,
    );

    await expect(
      sender.sendCode({
        to: 'an@example.com',
        purpose: 'signup',
        code: '123456',
        language: 'en',
      }),
    ).rejects.toThrow('Resend answered 422');
  });
});
