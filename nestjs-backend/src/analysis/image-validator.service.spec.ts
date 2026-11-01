import sharp from 'sharp';
import { AnalysisApiException } from './analysis-api.exception';
import { ImageValidatorService } from './image-validator.service';

describe(ImageValidatorService.name, () => {
  const service = new ImageValidatorService();

  it.each([
    ['png', 'image/png'],
    ['jpeg', 'image/jpeg'],
    ['webp', 'image/webp'],
  ] as const)(
    'accepts %s and records trusted metadata',
    async (format, mimeType) => {
      const buffer = await sharp({
        create: {
          width: 32,
          height: 24,
          channels: 3,
          background: '#ffffff',
        },
      })
        .toFormat(format)
        .toBuffer();

      const result = await service.validate({
        buffer,
        mimetype: mimeType,
        size: buffer.length,
      });

      expect(result).toMatchObject({
        bytes: buffer,
        mimeType,
        byteSize: buffer.length,
        width: 32,
        height: 24,
      });
      expect(result.sha256).toMatch(/^[a-f0-9]{64}$/);
    },
  );

  it('rejects a claimed MIME type that does not match the bytes', async () => {
    const buffer = await sharp({
      create: {
        width: 4,
        height: 4,
        channels: 3,
        background: '#ffffff',
      },
    })
      .jpeg()
      .toBuffer();

    await expect(
      service.validate({ buffer, mimetype: 'image/png' }),
    ).rejects.toThrow(AnalysisApiException);
  });

  it('accepts image/jpg as a JPEG alias', async () => {
    const buffer = await sharp({
      create: {
        width: 4,
        height: 4,
        channels: 3,
        background: '#ffffff',
      },
    })
      .jpeg()
      .toBuffer();

    await expect(
      service.validate({ buffer, mimetype: 'image/jpg' }),
    ).resolves.toMatchObject({ mimeType: 'image/jpeg' });
  });

  it('rejects invalid bytes and files above the byte limit', async () => {
    await expect(
      service.validate({
        buffer: Buffer.from('not an image'),
        mimetype: 'image/png',
      }),
    ).rejects.toThrow(AnalysisApiException);

    await expect(
      service.validate({
        buffer: Buffer.alloc(10 * 1024 * 1024 + 1),
        mimetype: 'image/png',
      }),
    ).rejects.toThrow(AnalysisApiException);
  });
});
