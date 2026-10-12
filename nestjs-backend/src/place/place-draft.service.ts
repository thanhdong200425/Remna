import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import {
  MAX_PLACES,
  type PlaceCard,
  type PlaceDraft,
  placeCardSchema,
  placeDraftSchema,
} from './place.schemas';

@Injectable()
export class PlaceDraftService {
  fromExtraction(extraction: AgentExtraction): PlaceDraft {
    const candidates = this.usablePlaces(extraction);
    this.assertAny(candidates);
    return placeDraftSchema.parse({ candidates });
  }

  /**
   * The same check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so alone it would turn
   * an extraction the agent could repeat into a failed analysis.
   */
  assertUsable(extraction: AgentExtraction): void {
    this.assertAny(this.usablePlaces(extraction));
  }

  /** The values of `finalize`. They come from the user, who can change every field. */
  validateItem(input: unknown): PlaceCard {
    const parsed = placeCardSchema.safeParse(input);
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

    const place = this.clean(parsed.data);
    if (!place) throw this.invalid({ name: 'Add a name or an address.' });
    return place;
  }

  /** Every place with a name or an address, each one once, at most five. */
  private usablePlaces(extraction: AgentExtraction): PlaceCard[] {
    const places: PlaceCard[] = [];
    const seen = new Set<string>();

    for (const candidate of extraction.places) {
      const place = this.clean(candidate);
      if (!place) continue;
      const key =
        `${place.name ?? ''}\n${place.address ?? ''}`.toLocaleLowerCase();
      if (seen.has(key)) continue;
      seen.add(key);
      places.push(place);
    }

    return places.slice(0, MAX_PLACES);
  }

  private assertAny(places: PlaceCard[]): void {
    // The agent can repeat this: it said "place" but gave nothing to show.
    if (places.length === 0) {
      throw new InvalidAgentOutputError('Gemini returned no usable place');
    }
  }

  /** Trimmed values, or null for a place with no name and no address. */
  private clean(place: PlaceCard): PlaceCard | null {
    const name = this.nullWhenBlank(place.name);
    const address = this.nullWhenBlank(place.address);
    if (!name && !address) return null;
    return { name, address, note: this.nullWhenBlank(place.note) };
  }

  private invalid(fieldErrors: Record<string, string>): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'INVALID_PLACE_DRAFT',
      'Review the highlighted place fields.',
      fieldErrors,
    );
  }

  private nullWhenBlank(value: string | null | undefined): string | null {
    const trimmed = value?.trim();
    return trimmed ? trimmed : null;
  }
}
