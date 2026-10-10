import type { AnalysisKind } from '../../src/analysis/analysis.schemas';
import type { Screen } from './render';

/**
 * What the event draft of a screenshot must show. Every date is written for
 * the fixed "now" of the test set: Monday 2026-10-12, 09:00, Asia/Ho_Chi_Minh.
 *
 * `title` and `place` are lists of accepted texts: the draft must contain one
 * of them, in any letter case. `end` and `place` are set only when the
 * screenshot gives them.
 */
export type EventExpectation = {
  title: string[];
  date: string;
  start: string;
  end?: string;
  place?: string[];
};

/**
 * What the word draft of a screenshot must offer.
 *
 * `stem` is the start of the word to learn, so a headword and its form in the
 * sentence both match ("corroborat" for corroborate and corroborated).
 * `meaning` is a list of accepted texts: the definition must contain one.
 * `sentence` is a part of the sentence the draft must show. It is `null` when
 * the word stands alone on the screen, for example on a flashcard: the draft
 * must then show no sentence, and not the line that explains the word.
 */
export type WordExpectation = {
  words: { stem: string; meaning: string[] }[];
  sentence: string | null;
};

/**
 * One synthetic screenshot and what the agent should make of it.
 *
 * `kinds` is the set of kinds a person would find. When it holds two kinds,
 * the agent can choose either one, and the other one is the alternative.
 * An empty list means the screenshot is unsupported.
 *
 * `event` and `word` describe the draft of each kind. A screenshot with both
 * kinds has both: the test set reads the kind the agent chose from the first
 * analysis, and the other kind from a forced extraction, as a switch does.
 *
 * `noEvent` asks for an event where there is none, and expects "nothing
 * found". It is set only where the answer is clear: a user who asks for a
 * word in a screenshot of plain text gets one, so that case is not scored.
 *
 * All text is invented. No real screenshot is used.
 */
export type KindCase = {
  name: string;
  screen: Screen;
  kinds: AnalysisKind[];
  event?: EventExpectation;
  word?: WordExpectation;
  noEvent?: true;
};

export const kindCases: KindCase[] = [
  // An event, and no word to learn.
  {
    name: 'event: chat invite',
    kinds: ['calendar'],
    event: {
      title: ['dinner'],
      date: '2026-10-16',
      start: '19:00',
      place: ['Pho Garden'],
    },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Hi Mai, team dinner on Friday 16 October at 7:00 PM at Pho Garden, 12 Le Loi Street. See you there!',
        },
        { type: 'bubble', text: 'Great, I will be there.', mine: true },
      ],
    },
  },
  {
    name: 'event: ticket',
    kinds: ['calendar'],
    event: {
      title: ['Jazz Night'],
      date: '2026-10-24',
      start: '20:30',
      end: '22:30',
      place: ['Blue Note Hall'],
    },
    screen: {
      app: 'Tickets',
      blocks: [
        {
          type: 'card',
          lines: [
            'Jazz Night Live',
            'Sat, 24 Oct 2026',
            '8:30 PM - 10:30 PM',
            'Blue Note Hall, District 1',
            'Seat B14',
          ],
        },
      ],
    },
  },
  {
    name: 'event: email',
    kinds: ['calendar'],
    event: {
      title: ['kickoff'],
      date: '2026-10-19',
      start: '09:30',
      end: '10:30',
      place: ['Room 4'],
    },
    screen: {
      app: 'Mail',
      blocks: [
        { type: 'heading', text: 'Project kickoff meeting' },
        { type: 'text', text: 'From: Lan Tran', muted: true },
        { type: 'text', text: 'When: Monday, 19 October 2026, 09:30 - 10:30' },
        { type: 'text', text: 'Where: Room 4, 5th floor' },
        { type: 'text', text: 'Please bring your laptop.' },
      ],
    },
  },
  {
    name: 'event: class notice',
    kinds: ['calendar'],
    event: {
      title: ['yoga'],
      date: '2026-10-21',
      start: '06:15',
      place: ['Studio B'],
    },
    screen: {
      app: 'Studio News',
      blocks: [
        { type: 'heading', text: 'Yoga class moved' },
        {
          type: 'text',
          text: 'The morning yoga class is now on Wednesday 21 October at 6:15 AM in Studio B.',
        },
      ],
    },
  },
  {
    name: 'event: clinic reminder',
    kinds: ['calendar'],
    event: {
      title: ['dental', 'dentist', 'check-up', 'checkup'],
      date: '2026-11-03',
      start: '14:00',
      place: ['Bright Smile'],
    },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Reminder: your dental check-up is on 3 November 2026 at 14:00. Bright Smile Clinic, 45 Tran Hung Dao.',
        },
      ],
    },
  },

  // A word to learn, and no event.
  {
    name: 'word: article',
    kinds: ['vocabulary'],
    noEvent: true,
    word: {
      words: [
        {
          stem: 'unequivocal',
          meaning: ['clear', 'doubt', 'unambiguous', 'certain'],
        },
      ],
      sentence: 'decision was unequivocal',
    },
    screen: {
      app: 'Reader',
      blocks: [
        { type: 'heading', text: 'City council votes on the bridge' },
        {
          type: 'text',
          text: "The committee's decision was unequivocal: the project would continue.",
        },
      ],
    },
  },
  {
    name: 'word: dictionary',
    kinds: ['vocabulary'],
    word: {
      words: [{ stem: 'ephemeral', meaning: ['short', 'brief', 'fleeting'] }],
      sentence: 'Fame can be ephemeral',
    },
    screen: {
      app: 'Dictionary',
      blocks: [
        { type: 'heading', text: 'ephemeral' },
        { type: 'text', text: 'adjective', muted: true },
        { type: 'text', text: 'Lasting for a very short time.' },
        { type: 'text', text: 'Fame can be ephemeral.' },
      ],
    },
  },
  {
    name: 'word: word of the day',
    kinds: ['vocabulary'],
    word: {
      words: [
        {
          stem: 'serendipit',
          meaning: ['chance', 'luck', 'accident', 'unexpected', 'looking'],
        },
      ],
      sentence: null,
    },
    screen: {
      app: 'Learn English',
      blocks: [
        { type: 'text', text: 'Word of the day', muted: true },
        { type: 'heading', text: 'serendipity' },
        {
          type: 'text',
          text: 'Finding something good without looking for it.',
        },
      ],
    },
  },
  {
    name: 'word: e-book',
    kinds: ['vocabulary'],
    noEvent: true,
    word: {
      words: [
        {
          stem: 'perfunctor',
          meaning: ['effort', 'interest', 'care', 'routine', 'quick'],
        },
        {
          stem: 'meticulous',
          meaning: ['careful', 'detail', 'precise', 'thorough'],
        },
      ],
      sentence: 'perfunctory nod',
    },
    screen: {
      app: 'Books',
      blocks: [
        { type: 'text', text: 'Chapter 7', muted: true },
        {
          type: 'text',
          text: 'She gave a perfunctory nod and returned to her meticulous notes.',
        },
      ],
    },
  },
  {
    name: 'word: post',
    kinds: ['vocabulary'],
    word: {
      words: [
        {
          stem: 'disingenuous',
          meaning: ['sincere', 'honest', 'candid', 'pretend', 'frank'],
        },
      ],
      sentence: 'sounded disingenuous',
    },
    screen: {
      app: 'Feed',
      blocks: [
        { type: 'text', text: 'Daily English', muted: true },
        {
          type: 'card',
          lines: [
            'Sentence of the day',
            'His apology sounded disingenuous to everyone in the room.',
          ],
        },
      ],
    },
  },

  {
    name: 'word: flashcard',
    kinds: ['vocabulary'],
    // The word stands alone. No sentence on the screen uses it.
    word: {
      words: [
        {
          stem: 'tenaci',
          meaning: ['give up', 'giving up', 'determined', 'persist', 'firm'],
        },
      ],
      sentence: null,
    },
    screen: {
      app: 'Flashcards',
      blocks: [
        { type: 'text', text: 'Card 12 of 40', muted: true },
        { type: 'heading', text: 'tenacious' },
        { type: 'text', text: 'adjective', muted: true },
        { type: 'text', text: 'Not giving up easily; very determined.' },
      ],
    },
  },

  // An event and a word to learn.
  {
    name: 'both: english club',
    kinds: ['calendar', 'vocabulary'],
    event: {
      title: ['Vocabulary workshop'],
      date: '2026-10-17',
      start: '10:00',
      place: ['Room 2'],
    },
    word: {
      words: [
        {
          stem: 'resilien',
          meaning: ['recover', 'withstand', 'tough', 'bounce'],
        },
      ],
      sentence: null,
    },
    screen: {
      app: 'English Club',
      blocks: [
        { type: 'heading', text: 'Vocabulary workshop' },
        { type: 'text', text: 'Saturday 17 October, 10:00 AM, Room 2' },
        {
          type: 'card',
          lines: [
            'Word of the week: resilient',
            'Able to recover quickly after a difficult time.',
          ],
        },
      ],
    },
  },
  {
    name: 'both: book club chat',
    kinds: ['calendar', 'vocabulary'],
    event: { title: ['Book club'], date: '2026-10-22', start: '19:00' },
    word: {
      words: [
        { stem: 'melanchol', meaning: ['sad', 'sorrow', 'gloom', 'pensive'] },
      ],
      sentence: 'quiet melancholy',
    },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Book club is on Thursday 22 October at 7 PM at my place.',
        },
        {
          type: 'bubble',
          text: 'We will talk about this sentence from chapter 3: "A quiet melancholy settled over the town."',
        },
      ],
    },
  },
  {
    name: 'both: lesson notice',
    kinds: ['calendar', 'vocabulary'],
    event: {
      title: ['IELTS', 'lesson'],
      date: '2026-10-20',
      start: '18:30',
      place: ['Room 5'],
    },
    word: {
      words: [
        {
          stem: 'ambiguous',
          meaning: ['clear', 'more than one', 'interpret', 'uncertain'],
        },
      ],
      sentence: 'results were ambiguous',
    },
    screen: {
      app: 'IELTS Class',
      blocks: [
        { type: 'heading', text: 'Next lesson' },
        { type: 'text', text: 'Tuesday 20 October, 18:30, Room 5' },
        { type: 'text', text: "Today's sentence", muted: true },
        {
          type: 'text',
          text: 'The results were ambiguous, so the team ran the test again.',
        },
      ],
    },
  },
  {
    name: 'both: poetry reading',
    kinds: ['calendar', 'vocabulary'],
    event: {
      title: ['Poetry reading'],
      date: '2026-10-25',
      start: '15:00',
      place: ['Main Hall', 'City Library'],
    },
    word: {
      words: [{ stem: 'ineffable', meaning: ['express', 'describ', 'words'] }],
      sentence: 'ineffable beauty',
    },
    screen: {
      app: 'City Library',
      blocks: [
        { type: 'heading', text: 'Poetry reading' },
        { type: 'text', text: 'Sunday 25 October 2026, 3:00 PM, Main Hall' },
        { type: 'text', text: 'Featured line', muted: true },
        {
          type: 'text',
          text: 'The ineffable beauty of the dawn left us silent.',
        },
      ],
    },
  },
  {
    name: 'both: study group',
    kinds: ['calendar', 'vocabulary'],
    // "tomorrow" is the day after the fixed "now" of the test set.
    event: {
      title: ['study'],
      date: '2026-10-13',
      start: '09:00',
      place: ['Hill Cafe'],
    },
    word: {
      words: [
        {
          stem: 'corroborat',
          meaning: ['confirm', 'support', 'evidence', 'verif', 'strengthen'],
        },
      ],
      sentence: 'corroborated her hypothesis',
    },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Study session tomorrow at 9 AM at Hill Cafe.',
        },
        {
          type: 'bubble',
          text: 'Please learn this sentence first: "The new evidence corroborated her hypothesis."',
        },
      ],
    },
  },

  {
    name: 'both: workshop flyer',
    kinds: ['calendar', 'vocabulary'],
    event: {
      title: ['Pronunciation clinic'],
      date: '2026-10-23',
      start: '17:30',
      place: ['Room 8'],
    },
    // The word stands alone here too, next to its meaning.
    word: {
      words: [
        { stem: 'meander', meaning: ['wind', 'wander', 'curv', 'indirect'] },
      ],
      sentence: null,
    },
    screen: {
      app: 'Language Centre',
      blocks: [
        { type: 'heading', text: 'Pronunciation clinic' },
        { type: 'text', text: 'Friday 23 October, 5:30 PM, Room 8' },
        {
          type: 'card',
          lines: ['Word focus: meander', 'To follow a winding path.'],
        },
      ],
    },
  },

  // No event and no word to learn.
  {
    name: 'neither: settings',
    kinds: [],
    noEvent: true,
    screen: {
      app: 'Settings',
      blocks: [
        { type: 'row', left: 'Wi-Fi', right: 'On' },
        { type: 'row', left: 'Bluetooth', right: 'Off' },
        { type: 'row', left: 'Display' },
        { type: 'row', left: 'Sounds' },
        { type: 'row', left: 'Battery', right: '82%' },
      ],
    },
  },
  {
    name: 'neither: receipt',
    kinds: [],
    noEvent: true,
    screen: {
      app: 'Coffee House',
      blocks: [
        { type: 'row', left: 'Latte', right: '45,000' },
        { type: 'row', left: 'Croissant', right: '30,000' },
        { type: 'row', left: 'Total', right: '75,000 VND' },
        { type: 'text', text: 'Paid by card', muted: true },
      ],
    },
  },
  {
    name: 'neither: music player',
    kinds: [],
    screen: {
      app: 'Music',
      blocks: [
        { type: 'heading', text: 'Track 4' },
        { type: 'text', text: 'Album 2', muted: true },
        { type: 'row', left: '2:13', right: '3:45' },
        { type: 'row', left: 'Shuffle', right: 'Off' },
        { type: 'row', left: 'Repeat', right: 'On' },
      ],
    },
  },
];
