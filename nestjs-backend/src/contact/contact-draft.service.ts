import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import {
  type ContactCard,
  type ContactDraft,
  type ContactItemPayload,
  MAX_CONTACTS,
  MAX_CONTACT_VALUES,
  contactCardSchema,
  contactDraftSchema,
  isEmail,
  isPhone,
} from './contact.schemas';

@Injectable()
export class ContactDraftService {
  fromExtraction(extraction: AgentExtraction): ContactDraft {
    const candidates = this.usableContacts(extraction);
    this.assertAny(candidates);
    return contactDraftSchema.parse({ candidates });
  }

  /**
   * The same check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so alone it would turn
   * an extraction the agent could repeat into a failed analysis.
   */
  assertUsable(extraction: AgentExtraction): void {
    this.assertAny(this.usableContacts(extraction));
  }

  /**
   * The values of `finalize`. They come from the user, who can change every
   * field, so a bad phone or email is an error here and is not dropped: the
   * user must see which row is wrong.
   */
  validateItem(input: unknown): ContactItemPayload {
    const parsed = contactCardSchema.safeParse(input);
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
    const name = this.nullWhenBlank(parsed.data.name);
    if (!name) fieldErrors.name = 'Name is required.';

    // The key names the row of the request, so the app can mark that field.
    const phones: string[] = [];
    parsed.data.phones.forEach((value, index) => {
      const phone = value.trim();
      if (!phone) return;
      if (isPhone(phone)) phones.push(phone);
      else fieldErrors[`phones.${index}`] = 'This is not a phone number.';
    });
    const emails: string[] = [];
    parsed.data.emails.forEach((value, index) => {
      const email = value.trim();
      if (!email) return;
      if (isEmail(email)) emails.push(email);
      else fieldErrors[`emails.${index}`] = 'This is not an email address.';
    });

    const noRowFailed = Object.keys(fieldErrors).every((key) => key === 'name');
    if (noRowFailed && phones.length === 0 && emails.length === 0) {
      fieldErrors.phones = 'Add a phone number or an email.';
    }
    if (!name || Object.keys(fieldErrors).length > 0) {
      throw this.invalid(fieldErrors);
    }

    return {
      name,
      company: this.nullWhenBlank(parsed.data.company),
      jobTitle: this.nullWhenBlank(parsed.data.jobTitle),
      phones: this.unique(phones),
      emails: this.unique(emails),
    };
  }

  /** Every contact with a name and a phone or an email, each one once, at most five. */
  private usableContacts(extraction: AgentExtraction): ContactCard[] {
    const contacts: ContactCard[] = [];
    const seen = new Set<string>();

    for (const candidate of extraction.contacts) {
      const contact = this.clean(candidate);
      if (!contact) continue;
      const key = JSON.stringify([
        contact.name?.toLocaleLowerCase(),
        contact.phones,
        contact.emails,
      ]);
      if (seen.has(key)) continue;
      seen.add(key);
      contacts.push(contact);
    }

    return contacts.slice(0, MAX_CONTACTS);
  }

  private assertAny(contacts: ContactCard[]): void {
    // The agent can repeat this: it said "contact" but gave nothing to show.
    if (contacts.length === 0) {
      throw new InvalidAgentOutputError('Gemini returned no usable contact');
    }
  }

  /**
   * What the agent read, made safe to show. A value that is no phone or no
   * email is dropped here: the user never saw it, so there is no row to mark.
   * Null for a contact with no name, or with no phone and no email.
   */
  private clean(contact: ContactCard): ContactCard | null {
    const name = this.nullWhenBlank(contact.name);
    const phones = this.unique(
      contact.phones.map((value) => value.trim()).filter(isPhone),
    ).slice(0, MAX_CONTACT_VALUES);
    const emails = this.unique(
      contact.emails.map((value) => value.trim()).filter(isEmail),
    ).slice(0, MAX_CONTACT_VALUES);
    if (!name || (phones.length === 0 && emails.length === 0)) return null;

    return {
      name,
      company: this.nullWhenBlank(contact.company),
      jobTitle: this.nullWhenBlank(contact.jobTitle),
      phones,
      emails,
    };
  }

  private invalid(fieldErrors: Record<string, string>): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'INVALID_CONTACT_DRAFT',
      'Review the highlighted contact fields.',
      fieldErrors,
    );
  }

  private unique(values: string[]): string[] {
    return [...new Set(values)];
  }

  private nullWhenBlank(value: string | null | undefined): string | null {
    const trimmed = value?.trim();
    return trimmed ? trimmed : null;
  }
}
