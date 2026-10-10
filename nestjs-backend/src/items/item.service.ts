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
  async list(): Promise<unknown[]> {
    const items = await this.repository.listItems();
    return items.map((item) => this.envelope(item));
  }

  async get(id: string): Promise<unknown> {
    return this.envelopeWithFreshToken(await this.requireItem(id));
  }

  async getScreenshot(
    id: string,
    token: string | undefined,
  ): Promise<{ bytes: Buffer; mimeType: string }> {
    const item = await this.requireItem(id);
    return this.screenshots.read(item.screenshot, token);
  }

  /** Returns the storage key of the screenshot to remove, or null when the item is gone. */
  delete(id: string): Promise<string | null> {
    return this.repository.deleteItem(id);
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

  private async requireItem(id: string): Promise<ItemRecord> {
    const item = await this.repository.findItem(id);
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
