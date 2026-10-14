import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { PlaceDraftService } from './place-draft.service';

const place = {
  name: 'Cafe Lumen',
  address: '12 Hang Bac, Hanoi',
  note: 'Egg coffee',
};

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'place',
  alternativeKinds: [],
  unsupportedReason: null,
  unsupportedMessage: null,
  title: null,
  startDate: null,
  startTime: null,
  endDate: null,
  endTime: null,
  durationMinutes: null,
  timeZone: null,
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  needsReviewFields: [],
  multipleEventsDetected: false,
  allDayDetected: false,
  recurrenceDetected: false,
  sourceSentence: null,
  candidates: [],
  places: [place],
  contacts: [],
  tasks: [],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
  ...overrides,
});

describe(PlaceDraftService.name, () => {
  const service = new PlaceDraftService();

  it('keeps every place the agent found, the main one first', () => {
    const second = { name: 'Giang Cafe', address: null, note: null };

    expect(
      service.fromExtraction(extraction({ places: [place, second] })),
    ).toEqual({ candidates: [place, second] });
  });

  // "Meet me at 12 Hang Bac" in a chat is a place with no name.
  it('keeps a place with only an address', () => {
    const draft = service.fromExtraction(
      extraction({
        places: [{ name: null, address: '12 Hang Bac', note: null }],
      }),
    );

    expect(draft.candidates).toEqual([
      { name: null, address: '12 Hang Bac', note: null },
    ]);
  });

  it('drops a place with no name and no address', () => {
    const draft = service.fromExtraction(
      extraction({
        places: [{ name: ' ', address: null, note: 'Good coffee' }, place],
      }),
    );

    expect(draft.candidates).toEqual([place]);
  });

  it('trims the values and turns a blank value into null', () => {
    const draft = service.fromExtraction(
      extraction({
        places: [{ name: '  Cafe Lumen ', address: '   ', note: '' }],
      }),
    );

    expect(draft.candidates).toEqual([
      { name: 'Cafe Lumen', address: null, note: null },
    ]);
  });

  // A list can name one place two times. Letter case does not make it new.
  it('drops a place seen before', () => {
    const draft = service.fromExtraction(
      extraction({
        places: [place, { ...place, name: 'CAFE LUMEN', note: null }],
      }),
    );

    expect(draft.candidates).toEqual([place]);
  });

  // The agent schema allows five. The service has its own limit, so a draft
  // stays valid when that schema changes.
  it('keeps at most five places', () => {
    const places = Array.from({ length: 6 }, (_, index) => ({
      name: `Cafe ${index}`,
      address: null,
      note: null,
    }));

    const draft = service.fromExtraction(extraction({ places }));

    expect(draft.candidates).toEqual(places.slice(0, 5));
  });

  // The agent runs again for this error, so the user does not see an empty draft.
  it('throws when no place is usable', () => {
    const empty = extraction({
      places: [{ name: null, address: ' ', note: 'Good coffee' }],
    });

    expect(() => service.fromExtraction(empty)).toThrow(
      InvalidAgentOutputError,
    );
    expect(() => service.assertUsable(empty)).toThrow(InvalidAgentOutputError);
    expect(() => service.assertUsable(extraction())).not.toThrow();
  });

  it('returns the values of a valid body, trimmed', () => {
    expect(
      service.validateItem({ name: ' Cafe Lumen ', address: null, note: ' ' }),
    ).toEqual({ name: 'Cafe Lumen', address: null, note: null });
  });

  it('rejects a body with no name and no address', () => {
    expect.assertions(1);
    try {
      service.validateItem({ name: ' ', address: null, note: 'Egg coffee' });
    } catch (error) {
      expect(error).toMatchObject({
        status: 422,
        response: {
          code: 'INVALID_PLACE_DRAFT',
          fieldErrors: { name: 'Add a name or an address.' },
        },
      });
    }
  });

  it('rejects a body with a missing key or a value that is too long', () => {
    expect.assertions(2);
    for (const body of [
      { name: 'Cafe Lumen', address: null },
      { name: 'x'.repeat(201), address: null, note: null },
    ]) {
      try {
        service.validateItem(body);
      } catch (error) {
        expect(error).toMatchObject({
          status: 422,
          response: { code: 'INVALID_PLACE_DRAFT' },
        });
      }
    }
  });
});
