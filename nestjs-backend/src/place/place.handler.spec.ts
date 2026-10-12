import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind } from '../generated/prisma/client';
import { PlaceDraftService } from './place-draft.service';
import { PlaceHandler } from './place.handler';

const draft = {
  candidates: [
    { name: 'Cafe Lumen', address: '12 Hang Bac, Hanoi', note: 'Egg coffee' },
    { name: 'Giang Cafe', address: null, note: null },
  ],
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

describe(PlaceHandler.name, () => {
  const handler = new PlaceHandler(new PlaceDraftService());

  it('is the handler of the place kind', () => {
    expect(handler.kind).toBe(AnalysisKind.PLACE);
    expect(handler.wireKind).toBe('place');
  });

  // The user can edit every field and can choose the second place of the
  // draft, so the stored draft is not read.
  it('builds the payload from the request body', () => {
    const built = handler.buildItem(analysis, {
      name: ' Giang Cafe ',
      address: '39 Nguyen Huu Huan',
      note: ' ',
    });

    expect(built.payload).toEqual({
      name: 'Giang Cafe',
      address: '39 Nguyen Huu Huan',
      note: null,
    });
  });

  it('sets no external id', () => {
    const built = handler.buildItem(analysis, draft.candidates[0]);

    expect(built.externalId).toBeNull();
  });

  it('rejects a body with no name and no address', () => {
    expect.assertions(1);
    try {
      handler.buildItem(analysis, { name: null, address: ' ', note: null });
    } catch (error) {
      expect(error).toMatchObject({
        response: { code: 'INVALID_PLACE_DRAFT' },
      });
    }
  });

  it('returns the payload as the item fields', () => {
    const built = handler.buildItem(analysis, draft.candidates[0]);
    const stored = { ...built } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toStrictEqual({
      name: 'Cafe Lumen',
      address: '12 Hang Bac, Hanoi',
      note: 'Egg coffee',
    });
  });

  it('reads a stored draft, and refuses one with no place', () => {
    expect(handler.parseDraft(draft)).toEqual(draft);
    expect(() => handler.parseDraft({ candidates: [] })).toThrow();
  });
});
