import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from './analysis-api.exception';
import { AnalysisRepository } from './analysis.repository';
import { ImageStorageService } from './image-storage.service';

export type ScreenshotRef = {
  id: string;
  storageKey: string;
  mimeType: string;
  accessTokenHash: string;
};

export type ScreenshotAccess = { url: string; accessToken: string };

/**
 * Shared by both item services so `/api/calendar-items/:id/screenshot` and
 * `/api/vocabulary-items/:id/screenshot` behave identically. Tokens rotate on
 * every single-item read and are never issued when listing.
 */
@Injectable()
export class ScreenshotAccessService {
  constructor(
    private readonly repository: AnalysisRepository,
    private readonly storage: ImageStorageService,
  ) {}

  async issue(screenshotId: string, url: string): Promise<ScreenshotAccess> {
    const token = this.storage.issueAccessToken();
    await this.repository.replaceScreenshotToken(
      screenshotId,
      token.accessTokenHash,
    );
    return { url, accessToken: token.accessToken };
  }

  async read(
    screenshot: ScreenshotRef,
    token: string | undefined,
  ): Promise<{ bytes: Buffer; mimeType: string }> {
    if (
      !token ||
      !this.storage.tokenMatches(token, screenshot.accessTokenHash)
    ) {
      throw new AnalysisApiException(
        HttpStatus.FORBIDDEN,
        'INVALID_SCREENSHOT_TOKEN',
        'Screenshot access token is missing or invalid.',
      );
    }
    return {
      bytes: await this.storage.read(screenshot.storageKey),
      mimeType: screenshot.mimeType,
    };
  }
}
