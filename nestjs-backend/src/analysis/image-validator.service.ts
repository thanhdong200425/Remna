import { createHash } from 'node:crypto';
import { HttpStatus, Injectable } from '@nestjs/common';
import sharp from 'sharp';
import { AnalysisApiException } from './analysis-api.exception';
import type { SupportedImageMimeType } from './image-storage.service';

const MAX_BYTES = 10 * 1024 * 1024;
const MAX_PIXELS = 25_000_000;
const mimeByFormat = {
  jpeg: 'image/jpeg',
  png: 'image/png',
  webp: 'image/webp',
} as const;

export type ValidatedImage = {
  bytes: Buffer;
  mimeType: SupportedImageMimeType;
  byteSize: number;
  width: number;
  height: number;
  sha256: string;
};

@Injectable()
export class ImageValidatorService {
  async validate(file: {
    buffer?: Buffer;
    mimetype?: string;
    size?: number;
  }): Promise<ValidatedImage> {
    if (!file.buffer || file.buffer.length === 0) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'SCREENSHOT_REQUIRED',
        'Choose one screenshot to analyze.',
      );
    }
    if (file.buffer.length > MAX_BYTES) {
      throw new AnalysisApiException(
        HttpStatus.PAYLOAD_TOO_LARGE,
        'SCREENSHOT_TOO_LARGE',
        'The screenshot must be 10 MB or smaller.',
      );
    }

    let metadata: Awaited<ReturnType<ReturnType<typeof sharp>['metadata']>>;
    try {
      metadata = await sharp(file.buffer, { failOn: 'error' }).metadata();
    } catch {
      throw new AnalysisApiException(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        'INVALID_SCREENSHOT',
        'The uploaded file is not a readable PNG, JPEG, or WebP image.',
      );
    }

    const mimeType = metadata.format
      ? mimeByFormat[metadata.format as keyof typeof mimeByFormat]
      : undefined;
    const claimedMimeType =
      file.mimetype === 'image/jpg' ? 'image/jpeg' : file.mimetype;
    if (!mimeType || claimedMimeType !== mimeType) {
      throw new AnalysisApiException(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        'SCREENSHOT_TYPE_MISMATCH',
        'The screenshot type does not match its file contents.',
      );
    }
    if (!metadata.width || !metadata.height) {
      throw new AnalysisApiException(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        'INVALID_SCREENSHOT_DIMENSIONS',
        'The screenshot dimensions could not be read.',
      );
    }
    if (metadata.width * metadata.height > MAX_PIXELS) {
      throw new AnalysisApiException(
        HttpStatus.PAYLOAD_TOO_LARGE,
        'SCREENSHOT_TOO_MANY_PIXELS',
        'The screenshot must be 25 megapixels or smaller.',
      );
    }

    return {
      bytes: file.buffer,
      mimeType,
      byteSize: file.buffer.length,
      width: metadata.width,
      height: metadata.height,
      sha256: createHash('sha256').update(file.buffer).digest('hex'),
    };
  }
}
