import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { nullWhenBlank } from '../analysis/local-date-time';
import {
  MAX_NOTE_LINKS,
  NOTE_TEXT_LIMIT,
  NOTE_TITLE_LIMIT,
  type NoteCard,
  type NoteItemPayload,
  isLink,
  noteCardSchema,
  withScheme,
} from './note.schemas';

@Injectable()
export class NoteDraftService {
  fromExtraction(extraction: AgentExtraction): NoteCard {
    return noteCardSchema.parse(this.usableNote(extraction));
  }

  /**
   * The same check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so alone it would turn
   * an extraction the agent could repeat into a failed analysis.
   */
  assertUsable(extraction: AgentExtraction): void {
    this.usableNote(extraction);
  }

  /**
   * The values of `finalize`. They come from the user, who can change every
   * field, so a bad link is an error here and is not dropped: the user must
   * see which row is wrong.
   */
  validateItem(input: unknown): NoteItemPayload {
    const parsed = noteCardSchema.safeParse(input);
    if (!parsed.success) {
      throw this.invalid(
        Object.fromEntries(
          parsed.error.issues.map((issue) => [
            issue.path.join('.'),
            issue.message,
          ]),
        ),
      );
    }

    const fieldErrors: Record<string, string> = {};
    const text = nullWhenBlank(parsed.data.text);

    // The key names the row of the request, so the app can mark that field.
    const links: string[] = [];
    parsed.data.links.forEach((value, index) => {
      const link = value.trim();
      if (!link) return;
      if (!isLink(link)) {
        fieldErrors[`links.${index}`] = 'This is not a web link.';
        return;
      }
      const full = withScheme(link);
      if (!links.includes(full)) links.push(full);
    });

    // A wrong row already tells the user what to fix.
    if (Object.keys(fieldErrors).length === 0 && !text && links.length === 0) {
      fieldErrors.text = 'Add text or a link.';
    }
    if (Object.keys(fieldErrors).length > 0) throw this.invalid(fieldErrors);

    return { title: nullWhenBlank(parsed.data.title), text, links };
  }

  /**
   * The note of the agent, cut down to the limits of a note. A long text is
   * cut and not refused: the screenshot holds what the agent saw, and a
   * refused analysis gives the user nothing.
   */
  private usableNote(extraction: AgentExtraction): NoteCard {
    const text = this.cut(extraction.noteText, NOTE_TEXT_LIMIT);
    const links = this.usableLinks(extraction.noteLinks);

    // The agent can repeat this: it said "note" but gave nothing to show.
    if (!text && links.length === 0) {
      throw new InvalidAgentOutputError('Gemini returned no usable note');
    }

    return {
      title: this.cut(extraction.noteTitle, NOTE_TITLE_LIMIT),
      text,
      links,
    };
  }

  /** Every web link, each one once and with its scheme, at most five. */
  private usableLinks(values: string[]): string[] {
    const links: string[] = [];

    for (const value of values) {
      const link = this.withoutSentenceEnd(value.trim());
      if (!isLink(link)) continue;
      const full = withScheme(link);
      if (!links.includes(full)) links.push(full);
    }

    return links.slice(0, MAX_NOTE_LINKS);
  }

  /**
   * A link at the end of a sentence comes with the mark of the sentence. A
   * closing bracket stays when the link has an opening one, as in
   * `en.wikipedia.org/wiki/Mercury_(planet)`.
   */
  private withoutSentenceEnd(link: string): string {
    const trimmed = link.replace(/[.,;:!?]+$/u, '');
    return trimmed.endsWith(')') && !trimmed.includes('(')
      ? trimmed.slice(0, -1).replace(/[.,;:!?]+$/u, '')
      : trimmed;
  }

  /** The trimmed value, at most `limit` long, or null when it is blank. */
  private cut(value: string | null, limit: number): string | null {
    const trimmed = nullWhenBlank(value);
    if (!trimmed || trimmed.length <= limit) return trimmed;

    // `slice` counts UTF-16 units. A cut in the middle of a character such as
    // an emoji leaves half of it, and PostgreSQL refuses that in a JSON value.
    const last = trimmed.charCodeAt(limit - 1);
    const end = last >= 0xd800 && last <= 0xdbff ? limit - 1 : limit;
    return trimmed.slice(0, end).trimEnd();
  }

  private invalid(fieldErrors: Record<string, string>): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'INVALID_NOTE_DRAFT',
      'Review the highlighted note fields.',
      fieldErrors,
    );
  }
}
