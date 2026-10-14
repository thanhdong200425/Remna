import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind } from '../generated/prisma/client';
import { NoteDraftService } from './note-draft.service';
import { NoteHandler } from './note.handler';

const draft = {
  title: 'Overnight oats',
  text: '½ cup oats\n½ cup milk',
  links: ['https://example.com/overnight-oats'],
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

describe(NoteHandler.name, () => {
  const handler = new NoteHandler(new NoteDraftService());

  it('is the handler of the note kind', () => {
    expect(handler.kind).toBe(AnalysisKind.NOTE);
    expect(handler.wireKind).toBe('note');
  });

  // The user can edit every field, so the stored draft is not read.
  it('builds the payload from the request body', () => {
    const built = handler.buildItem(analysis, {
      title: ' ',
      text: ' Mix, then chill overnight. ',
      links: ['example.com/oats'],
    });

    expect(built.payload).toEqual({
      title: null,
      text: 'Mix, then chill overnight.',
      links: ['https://example.com/oats'],
    });
  });

  it('sets no external id', () => {
    expect(handler.buildItem(analysis, draft).externalId).toBeNull();
  });

  it('rejects a body with no text and no link', () => {
    expect.assertions(1);
    try {
      handler.buildItem(analysis, { title: 'Oats', text: null, links: [] });
    } catch (error) {
      expect(error).toMatchObject({
        response: { code: 'INVALID_NOTE_DRAFT' },
      });
    }
  });

  it('returns the payload as the item fields', () => {
    const built = handler.buildItem(analysis, draft);
    const stored = { ...built } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toStrictEqual(draft);
  });

  it('reads a stored draft, and refuses one with a missing key', () => {
    expect(handler.parseDraft(draft)).toEqual(draft);
    expect(() => handler.parseDraft({ title: null, text: 'a' })).toThrow();
  });
});
