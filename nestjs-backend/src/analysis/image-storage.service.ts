import { createHash, randomBytes, randomUUID } from 'node:crypto';
import { mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { extname, resolve, sep } from 'node:path';
import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';

const extensionByMimeType = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
} as const;

export type SupportedImageMimeType = keyof typeof extensionByMimeType;

@Injectable()
export class ImageStorageService {
  private readonly root: string;

  constructor(config: ConfigService) {
    this.root = resolve(
      process.cwd(),
      config.getOrThrow<string>('SCREENSHOT_STORAGE_PATH'),
    );
  }

  async save(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
  ): Promise<{
    storageKey: string;
    accessToken: string;
    accessTokenHash: string;
  }> {
    await mkdir(this.root, { recursive: true });
    const storageKey = `${randomUUID()}${extensionByMimeType[mimeType]}`;
    const accessToken = randomBytes(32).toString('base64url');
    await writeFile(this.pathFor(storageKey), bytes, {
      flag: 'wx',
      mode: 0o600,
    });

    return {
      storageKey,
      accessToken,
      accessTokenHash: this.hashToken(accessToken),
    };
  }

  issueAccessToken(): { accessToken: string; accessTokenHash: string } {
    const accessToken = randomBytes(32).toString('base64url');
    return {
      accessToken,
      accessTokenHash: this.hashToken(accessToken),
    };
  }

  read(storageKey: string): Promise<Buffer> {
    return readFile(this.pathFor(storageKey));
  }

  async delete(storageKey: string): Promise<void> {
    await rm(this.pathFor(storageKey), { force: true });
  }

  tokenMatches(token: string, expectedHash: string): boolean {
    return this.hashToken(token) === expectedHash;
  }

  private hashToken(token: string): string {
    return createHash('sha256').update(token).digest('hex');
  }

  private pathFor(storageKey: string): string {
    if (extname(storageKey).length === 0 || storageKey.includes(sep)) {
      throw new Error('Invalid screenshot storage key');
    }

    const path = resolve(this.root, storageKey);
    if (!path.startsWith(`${this.root}${sep}`)) {
      throw new Error('Screenshot path escaped the storage root');
    }
    return path;
  }
}
