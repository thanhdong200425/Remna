import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { ContactDraftService } from './contact-draft.service';
import { isEmail, isPhone } from './contact.schemas';

// Invented values. The phone numbers are not real, and the domain is example.com.
const contact = {
  name: 'Anna Tran',
  company: 'Northwind Studio',
  jobTitle: 'Product designer',
  phones: ['+84 90 555 0101'],
  emails: ['anna@example.com'],
};

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'contact',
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
  places: [],
  contacts: [contact],
  tasks: [],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
  ...overrides,
});

const invalid = (fieldErrors: Record<string, string>) => ({
  status: 422,
  response: { code: 'INVALID_CONTACT_DRAFT', fieldErrors },
});

describe(ContactDraftService.name, () => {
  const service = new ContactDraftService();

  it('keeps every contact the agent found, the main one first', () => {
    const second = { ...contact, name: 'Minh Le', phones: ['090 555 0102'] };

    expect(
      service.fromExtraction(extraction({ contacts: [contact, second] })),
    ).toEqual({ candidates: [contact, second] });
  });

  it('trims the values and turns a blank value into null', () => {
    const draft = service.fromExtraction(
      extraction({
        contacts: [
          {
            name: ' Anna Tran ',
            company: '  ',
            jobTitle: '',
            phones: [' +84 90 555 0101 '],
            emails: [],
          },
        ],
      }),
    );

    expect(draft.candidates).toEqual([
      {
        name: 'Anna Tran',
        company: null,
        jobTitle: null,
        phones: ['+84 90 555 0101'],
        emails: [],
      },
    ]);
  });

  it('drops a phone with fewer than three digits', () => {
    const draft = service.fromExtraction(
      extraction({
        contacts: [{ ...contact, phones: ['ext. 12', '+84 90 555 0101'] }],
      }),
    );

    expect(draft.candidates[0].phones).toEqual(['+84 90 555 0101']);
  });

  it('drops an email with no @', () => {
    const draft = service.fromExtraction(
      extraction({
        contacts: [
          { ...contact, emails: ['anna.example.com', 'anna@example.com'] },
        ],
      }),
    );

    expect(draft.candidates[0].emails).toEqual(['anna@example.com']);
  });

  it('drops a contact with no phone and no email', () => {
    const draft = service.fromExtraction(
      extraction({
        contacts: [
          { ...contact, name: 'Minh Le', phones: ['12'], emails: [] },
          contact,
        ],
      }),
    );

    expect(draft.candidates).toEqual([contact]);
  });

  it('drops a contact with no name', () => {
    const draft = service.fromExtraction(
      extraction({ contacts: [{ ...contact, name: ' ' }, contact] }),
    );

    expect(draft.candidates).toEqual([contact]);
  });

  it('keeps at most three phones, and each value once', () => {
    const phones = ['090 555 0101', '090 555 0101', '090 555 0102'];
    const many = [...phones, '090 555 0103', '090 555 0104'];

    const draft = service.fromExtraction(
      extraction({
        contacts: [{ ...contact, phones: many }],
      }),
    );

    expect(draft.candidates[0].phones).toEqual([
      '090 555 0101',
      '090 555 0102',
      '090 555 0103',
    ]);
  });

  it('drops a contact seen before', () => {
    const draft = service.fromExtraction(
      extraction({ contacts: [contact, { ...contact, name: 'ANNA TRAN' }] }),
    );

    expect(draft.candidates).toEqual([contact]);
  });

  // The agent runs again for this error, so the user does not see an empty draft.
  it('throws when no contact is usable', () => {
    const empty = extraction({
      contacts: [{ ...contact, phones: [], emails: [] }],
    });

    expect(() => service.fromExtraction(empty)).toThrow(
      InvalidAgentOutputError,
    );
    expect(() => service.assertUsable(empty)).toThrow(InvalidAgentOutputError);
    expect(() => service.assertUsable(extraction())).not.toThrow();
  });

  it('returns the values of a valid body, trimmed, with empty rows dropped', () => {
    expect(
      service.validateItem({
        name: ' Anna Tran ',
        company: ' ',
        jobTitle: 'Product designer',
        phones: ['', ' +84 90 555 0101 '],
        emails: ['anna@example.com', '  '],
      }),
    ).toEqual({
      name: 'Anna Tran',
      company: null,
      jobTitle: 'Product designer',
      phones: ['+84 90 555 0101'],
      emails: ['anna@example.com'],
    });
  });

  it('rejects a body with no name', () => {
    expect.assertions(1);
    try {
      service.validateItem({ ...contact, name: ' ' });
    } catch (error) {
      expect(error).toMatchObject(invalid({ name: 'Name is required.' }));
    }
  });

  it('rejects a body with no phone and no email', () => {
    expect.assertions(1);
    try {
      service.validateItem({ ...contact, phones: [' '], emails: [] });
    } catch (error) {
      expect(error).toMatchObject(
        invalid({ phones: 'Add a phone number or an email.' }),
      );
    }
  });

  // The key is the row of the request, so the app can mark that field.
  it('names the row of a bad phone and of a bad email in fieldErrors', () => {
    expect.assertions(2);
    try {
      service.validateItem({
        ...contact,
        phones: ['+84 90 555 0101', 'call me'],
        emails: ['anna at example.com'],
      });
    } catch (error) {
      expect(error).toMatchObject(
        invalid({
          'phones.1': 'This is not a phone number.',
          'emails.0': 'This is not an email address.',
        }),
      );
      // A row is wrong, so "add a phone or an email" would be the wrong hint.
      expect(
        (error as { response: { fieldErrors: object } }).response.fieldErrors,
      ).not.toHaveProperty('phones');
    }
  });

  it('rejects a body with a missing key or with four phones', () => {
    expect.assertions(2);
    const noEmails = {
      name: contact.name,
      company: contact.company,
      jobTitle: contact.jobTitle,
      phones: contact.phones,
    };
    for (const body of [
      noEmails,
      { ...contact, phones: ['1234', '2345', '3456', '4567'] },
    ]) {
      try {
        service.validateItem(body);
      } catch (error) {
        expect(error).toMatchObject({
          status: 422,
          response: { code: 'INVALID_CONTACT_DRAFT' },
        });
      }
    }
  });
});

describe('isPhone and isEmail', () => {
  it('accepts the usual ways to write a phone number', () => {
    for (const phone of [
      '+84 90 555 0101',
      '(024) 555-0101',
      '113',
      '٠٩٠٥٥٥',
    ]) {
      expect(isPhone(phone)).toBe(true);
    }
    for (const text of ['', 'call me', 'ext. 12']) {
      expect(isPhone(text)).toBe(false);
    }
  });

  it('accepts one @ with text on both sides and no space', () => {
    for (const email of ['anna@example.com', 'a.b+c@mail.example.org']) {
      expect(isEmail(email)).toBe(true);
    }
    for (const text of [
      '',
      'anna.example.com',
      '@example.com',
      'anna@',
      'anna @example.com',
      'anna@@example.com',
    ]) {
      expect(isEmail(text)).toBe(false);
    }
  });
});
