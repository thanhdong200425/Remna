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
import { AnalysisKind } from '../generated/prisma/client';
import { ankiNoteLinkSchema } from '../vocabulary/vocabulary.schemas';
import { calendarEventLinkSchema } from './item.schemas';
import { KindRegistry } from './kind-registry';

/**
 * Confirmed items of every kind: list, read, screenshot, delete. What differs
 * between kinds is only `KindHandler.itemFields`.
 *
 * `linkAnkiNote` and `linkCalendarEvent` are steps only some kinds have, so
 * they are here and not in `KindHandler`, like the calendar reservation.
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

  /**
   * Remembers which Anki note holds a saved word. Idempotent: the same note id
   * again changes nothing. Another note id replaces the old one, for a note
   * the user deleted in Anki and then sent again.
   *
   * It answers nothing, and that is on purpose: an item answer would issue a
   * new screenshot token and end the one the open screen still uses.
   */
  async linkAnkiNote(
    userId: string,
    id: string,
    input: unknown,
  ): Promise<void> {
    const body = ankiNoteLinkSchema.safeParse(input);
    if (!body.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANKI_NOTE',
        'noteId must be the id of an Anki note.',
      );
    }
    const item = await this.requireItem(userId, id);
    if (item.kind !== AnalysisKind.VOCABULARY) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ANKI_LINK_NOT_SUPPORTED',
        'Only a saved word can go to Anki.',
      );
    }
    if (item.externalId === body.data.noteId) return;

    const result = await this.repository.linkExternalId({
      userId,
      id,
      kind: AnalysisKind.VOCABULARY,
      externalId: body.data.noteId,
    });
    if (result === 'missing') throw this.notFound();
    if (result === 'taken') {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ANKI_NOTE_ALREADY_LINKED',
        'Anki already has this word from another saved word.',
      );
    }
  }

  /**
   * Remembers which Android calendar event holds a saved task or reminder.
   * Idempotent like `linkAnkiNote`. Another event id replaces the old one,
   * for an event the user deleted in the calendar and then added again.
   */
  async linkCalendarEvent(
    userId: string,
    id: string,
    input: unknown,
  ): Promise<void> {
    const body = calendarEventLinkSchema.safeParse(input);
    if (!body.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_CALENDAR_EVENT',
        'eventId must be the id of an Android calendar event.',
      );
    }
    const item = await this.requireItem(userId, id);
    if (
      item.kind !== AnalysisKind.TASK &&
      item.kind !== AnalysisKind.REMINDER
    ) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'CALENDAR_LINK_NOT_SUPPORTED',
        'Only a saved task or reminder can be linked to a calendar event.',
      );
    }
    if (item.externalId === body.data.eventId) return;

    const result = await this.repository.linkExternalId({
      userId,
      id,
      kind: item.kind,
      externalId: body.data.eventId,
    });
    if (result === 'missing') throw this.notFound();
    if (result === 'taken') {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'CALENDAR_EVENT_ALREADY_LINKED',
        'Another saved item has this calendar event.',
      );
    }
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
    if (!item) throw this.notFound();
    return item;
  }

  private notFound(): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.NOT_FOUND,
      'ITEM_NOT_FOUND',
      'Saved item was not found.',
    );
  }
}
