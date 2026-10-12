import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind } from '../generated/prisma/client';
import { ContactDraftService } from './contact-draft.service';
import { ContactHandler } from './contact.handler';

// Invented values. The phone numbers are not real, and the domain is example.com.
const anna = {
  name: 'Anna Tran',
  company: 'Northwind Studio',
  jobTitle: 'Product designer',
  phones: ['+84 90 555 0101', '+84 24 555 0102'],
  emails: ['anna@example.com'],
};

const draft = {
  candidates: [anna, { ...anna, name: 'Minh Le', jobTitle: null, emails: [] }],
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

describe(ContactHandler.name, () => {
  const handler = new ContactHandler(new ContactDraftService());

  it('is the handler of the contact kind', () => {
    expect(handler.kind).toBe(AnalysisKind.CONTACT);
    expect(handler.wireKind).toBe('contact');
  });

  // The user can edit every field and can choose the second contact of the
  // draft, so the stored draft is not read.
  it('builds the payload from the request body', () => {
    const built = handler.buildItem(analysis, {
      name: ' Minh Le ',
      company: 'Northwind Studio',
      jobTitle: null,
      phones: ['+84 24 555 0199', ''],
      emails: [],
    });

    expect(built.payload).toEqual({
      name: 'Minh Le',
      company: 'Northwind Studio',
      jobTitle: null,
      phones: ['+84 24 555 0199'],
      emails: [],
    });
  });

  it('sets no external id', () => {
    expect(handler.buildItem(analysis, anna).externalId).toBeNull();
  });

  it('rejects a body with a bad email', () => {
    expect.assertions(1);
    try {
      handler.buildItem(analysis, { ...anna, emails: ['anna at example.com'] });
    } catch (error) {
      expect(error).toMatchObject({
        response: { code: 'INVALID_CONTACT_DRAFT' },
      });
    }
  });

  it('returns the payload as the item fields', () => {
    const built = handler.buildItem(analysis, anna);
    const stored = { ...built } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toStrictEqual(anna);
  });

  it('reads a stored draft, and refuses one with no contact', () => {
    expect(handler.parseDraft(draft)).toEqual(draft);
    expect(() => handler.parseDraft({ candidates: [] })).toThrow();
  });
});
