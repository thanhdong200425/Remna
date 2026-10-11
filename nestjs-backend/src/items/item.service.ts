import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import {
  AnalysisRepository,
  type ItemRecord,
} from '../analysis/analysis.repository';
import {
  type ScreenshotAccess,
  ScreenshotAccessService,
} from '../analysis/screenshot-access.service';
import { KindRegistry } from './kind-registry';

/**
 * Confirmed items of every kind: list, read, screenshot, delete. What differs
 * between kinds is only `KindHandler.itemFields`.
 */
@Injectable()
export class ItemService {
  constructor(
    private readonly repository: AnalysisRepository,
    private readonly kinds: KindRegistry,
    private readonly screenshots: ScreenshotAccessService,
  ) {}

  /** Lists never issue a screenshot token, so a list row has no `screenshot`. */
  async list(userId: string): Promise<unknown[]> {
    const items = await this.repository.listItems(userId);
    return items.map((item) => this.envelope(item));
  }

  async get(userId: string, id: string): Promise<unknown> {
    return this.envelopeWithFreshToken(await this.requireItem(userId, id));
  }

  /** Needs the owner and the screenshot token. Either one alone is not enough. */
  async getScreenshot(
    userId: string,
    id: string,
    token: string | undefined,
  ): Promise<{ bytes: Buffer; mimeType: string }> {
    const item = await this.requireItem(userId, id);
    return this.screenshots.read(item.screenshot, token);
  }

  /** Returns the storage key of the screenshot to remove, or null when the item is gone. */
  delete(userId: string, id: string): Promise<string | null> {
    return this.repository.deleteItem(userId, id);
  }

  async envelopeWithFreshToken(item: ItemRecord): Promise<unknown> {
    const access = await this.screenshots.issue(
      item.screenshotId,
      `/api/items/${item.id}/screenshot`,
    );
    return this.envelope(item, access);
  }

  /**
   * A payload that does not match its kind throws here on purpose, also for a
   * list. Leaving the row out would look like a deleted item.
   */
  envelope(item: ItemRecord, screenshot?: ScreenshotAccess): unknown {
    const handler = this.kinds.forKind(item.kind);
    return {
      outcome: 'existing_item',
      kind: handler.wireKind,
      reused: true,
      item: {
        id: item.id,
        ...handler.itemFields(item),
        createdAt: item.createdAt.toISOString(),
        screenshot,
      },
    };
  }

  /** An item of another user answers the same 404 as an item that is gone. */
  private async requireItem(userId: string, id: string): Promise<ItemRecord> {
    const item = await this.repository.findItem(userId, id);
    if (!item) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'ITEM_NOT_FOUND',
        'Saved item was not found.',
      );
    }
    return item;
  }
}
