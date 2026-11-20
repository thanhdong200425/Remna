import type { AnalysisKind } from '../../src/analysis/analysis.schemas';
import type { AppLanguage } from '../../src/common/language';
import type { Block, Screen } from './render';

/**
 * 80 numbered sentences for the long text case, about 4,400 characters. Each
 * one is different, so the test can tell which part of the text the note kept.
 */
/**
 * Matches a Vietnamese letter with a diacritic. English text has none, so a
 * definition or a title that matches was written in Vietnamese.
 */
export const VIETNAMESE_LETTER =
  /[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]/i;

const LONG_TEXT_LINES = Array.from(
  { length: 80 },
  (_, index) =>
    `Entry ${index + 1}: the river was calm and the boats stayed out.`,
);

/** The same sentences as paragraphs of ten, as a long page shows them. */
const LONG_TEXT_BLOCKS: Block[] = Array.from({ length: 8 }, (_, index) => ({
  type: 'text',
  text: LONG_TEXT_LINES.slice(index * 10, index * 10 + 10).join(' '),
}));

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
 * `meaning` is a list of accepted texts: the definition must contain one. It
 * can also be a pattern the definition must match, such as
 * `VIETNAMESE_LETTER` for a definition in Vietnamese.
 * `sentence` is a part of the sentence the draft must show. It is `null` when
 * the word stands alone on the screen, for example on a flashcard: the draft
 * must then show no sentence, and not the line that explains the word.
 */
export type WordExpectation = {
  words: { stem: string; meaning: string[] | RegExp }[];
  sentence: string | null;
};

/**
 * What the place draft of a screenshot must show.
 *
 * `name` and `address` are lists of accepted texts for the first place of the
 * draft. `name: null` means the screenshot gives no name, so the draft must
 * show none. `count` is the number of places the draft must offer.
 */
export type PlaceExpectation = {
  name?: string[] | null;
  address?: string[];
  count?: number;
};

/**
 * What the contact draft of a screenshot must show, for its first contact.
 *
 * `phones` are digits only: the draft is compared without spaces and signs.
 * `emails` must be in the draft exactly, in any letter case. `count` is the
 * number of contacts the draft must offer.
 */
export type ContactExpectation = {
  name: string[];
  phones?: string[];
  emails?: string[];
  company?: string[];
  count?: number;
};

/**
 * What the task draft of a screenshot must show, for its first task.
 *
 * `title` is a list of accepted texts, or a pattern the title must match. `dueDate` and `dueTime` are exact, and
 * `null` means the screenshot gives none, so the draft must show none.
 * `count` is the number of tasks the draft must offer.
 */
export type TaskExpectation = {
  title: string[] | RegExp;
  dueDate?: string | null;
  dueTime?: string | null;
  count?: number;
};

/**
 * What the reminder draft of a screenshot must show, for its first reminder.
 * `date` and `time` are exact.
 */
export type ReminderExpectation = {
  title: string[];
  date: string;
  time: string;
  count?: number;
};

/**
 * What the note draft of a screenshot must show.
 *
 * `title` is a list of accepted texts. `text` is a list of parts that the note
 * text must hold exactly, letter for letter. A change of line does not count:
 * a drawn line ends where the screen is full, and the agent may join it. This
 * measures "the agent copies the text". `without` is a list of texts the note
 * must not hold, such as the name of a button. `links` is the exact list of
 * links, each with its scheme.
 */
export type NoteExpectation = {
  title?: string[];
  text?: string[];
  without?: string[];
  links?: string[];
};

/**
 * One synthetic screenshot and what the agent should make of it.
 *
 * `kinds` is the set of kinds a person would find. When it holds two kinds,
 * the agent can choose either one, and the other one is the alternative.
 * An empty list means the screenshot is unsupported. `first` is the kind the
 * agent must choose, for a screenshot where a prompt rule decides it.
 *
 * A place counts as a kind of the screenshot only when it gives a street
 * address or names a venue that a map can find, such as a cafe or a concert
 * hall. A room or a floor is not a place. A contact counts only when the
 * screenshot gives a phone number or an email address. A task counts only for
 * a clear to-do item or a deadline, and a reminder only for a date and a time
 * of something to do, not of an event to attend. These are the rules of the
 * prompt for `alternativeKinds`.
 *
 * A note never counts as a second kind. Almost every screenshot has text, so
 * the agent must not list it. It is the kind of a screenshot with text worth
 * keeping and none of the six other kinds.
 *
 * `event`, `word`, `place`, `contact`, `task`, `reminder` and `note` describe
 * the draft of each kind. A
 * screenshot with two kinds has two of them: the test set reads the kind the
 * agent chose from the first analysis, and the other kind from a forced
 * extraction, as a switch does.
 *
 * `absent` lists kinds to ask for where there is none, and expects "nothing
 * found". It is set only where the answer is clear: a user who asks for a
 * word in a screenshot of plain text gets one, so that case is not scored.
 *
 * `found` lists kinds to ask for that are not in `kinds`, and expects a draft.
 * It is for a note: the agent does not list it, but a user who picks "Note"
 * from the other kinds gets one for every screenshot with text.
 *
 * `language` is the language of the app, `en` when it is not set. The agent
 * writes its own text in it, such as a definition or a task title, and copies
 * the text of the screenshot as it is.
 *
 * All text is invented. No real screenshot is used. Phone numbers are not
 * real, and email addresses use example.com or example.org.
 */
export type KindCase = {
  name: string;
  language?: AppLanguage;
  screen: Screen;
  kinds: AnalysisKind[];
  first?: AnalysisKind;
  event?: EventExpectation;
  word?: WordExpectation;
  place?: PlaceExpectation;
  contact?: ContactExpectation;
  task?: TaskExpectation;
  reminder?: ReminderExpectation;
  note?: NoteExpectation;
  absent?: AnalysisKind[];
  found?: AnalysisKind[];
};

export const kindCases: KindCase[] = [
  // An event, and no word to learn.
  {
    name: 'event: chat invite',
    // The invite gives a street address, so a place is the other kind.
    kinds: ['calendar', 'place'],
    first: 'calendar',
    event: {
      title: ['dinner'],
      date: '2026-10-16',
      start: '19:00',
      place: ['Pho Garden'],
    },
    place: { name: ['Pho Garden'], address: ['12 Le Loi'] },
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
    // A named venue with no street address. A map can find it.
    kinds: ['calendar', 'place'],
    first: 'calendar',
    place: { name: ['Blue Note Hall'] },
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
    kinds: ['calendar', 'place'],
    first: 'calendar',
    event: {
      title: ['dental', 'dentist', 'check-up', 'checkup'],
      date: '2026-11-03',
      start: '14:00',
      place: ['Bright Smile'],
    },
    place: { name: ['Bright Smile'], address: ['45 Tran Hung Dao'] },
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
    absent: ['calendar'],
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
    absent: ['calendar'],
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
    kinds: ['calendar', 'vocabulary', 'place'],
    place: { name: ['Hill Cafe'] },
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

  // Nothing to save: only the controls of an app, and no text worth keeping.
  {
    name: 'neither: settings',
    kinds: [],
    absent: ['calendar', 'place', 'contact', 'note'],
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
    name: 'neither: music player',
    kinds: [],
    absent: ['place', 'contact'],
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

  // A place, and no event.
  {
    name: 'place: cafe post',
    kinds: ['place'],
    place: { name: ['Lumen'], address: ['12 Hang Bac'] },
    screen: {
      app: 'Photogram',
      blocks: [
        { type: 'heading', text: 'Lumen Coffee' },
        {
          type: 'text',
          text: 'The best egg coffee in the Old Quarter. Go early, it gets busy after 9.',
        },
        { type: 'text', text: '12 Hang Bac, Hoan Kiem, Hanoi', muted: true },
      ],
    },
  },
  {
    name: 'place: address in chat',
    kinds: ['place'],
    place: { name: null, address: ['27 Nguyen Trai'] },
    absent: ['calendar'],
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Where should I leave the package?',
          mine: true,
        },
        {
          type: 'bubble',
          text: 'Leave it at 27 Nguyen Trai Street, ward 3. The blue gate.',
        },
      ],
    },
  },
  {
    name: 'place: top five list',
    kinds: ['place'],
    place: { name: ['Sao Mai'], address: ['13 Lo Duc'], count: 5 },
    screen: {
      app: 'City Guide',
      blocks: [
        { type: 'heading', text: '5 noodle shops to try' },
        { type: 'row', left: '1. Sao Mai Noodles', right: '13 Lo Duc' },
        { type: 'row', left: '2. Green Bowl', right: '24 Le Van Huu' },
        { type: 'row', left: '3. Lotus Kitchen', right: '87 Hang Dieu' },
        { type: 'row', left: '4. River House', right: '66 To Hien Thanh' },
        { type: 'row', left: '5. Old Gate Pho', right: '35 Nguyen Huu Huan' },
      ],
    },
  },
  {
    name: 'place: map card',
    kinds: ['place'],
    place: { name: ['Riverside Park'], address: ['88 Bach Dang'] },
    screen: {
      app: 'Maps',
      blocks: [
        {
          type: 'card',
          lines: [
            'Riverside Park',
            'Open 5 AM - 10 PM',
            '88 Bach Dang Street, Da Nang',
            '4.6 stars (1,204 reviews)',
          ],
        },
      ],
    },
  },
  {
    // No address: the place is what the post is about.
    name: 'place: review',
    kinds: ['place'],
    place: { name: ['Paper Lantern'] },
    screen: {
      app: 'Food Notes',
      blocks: [
        { type: 'heading', text: 'A quiet place to work' },
        {
          type: 'text',
          text: 'I found a nice bookshop cafe called Paper Lantern near the lake. Fast wifi and good tea.',
        },
      ],
    },
  },
  {
    name: 'place: homestay page',
    kinds: ['place'],
    place: { name: ['Sea Breeze'], address: ['5 Vo Nguyen Giap'] },
    screen: {
      app: 'StayBook',
      blocks: [
        { type: 'heading', text: 'Sea Breeze Homestay' },
        { type: 'row', left: 'Address', right: '5 Vo Nguyen Giap, Son Tra' },
        { type: 'row', left: 'Price', right: '650,000 VND / night' },
        { type: 'text', text: 'Free cancellation', muted: true },
      ],
    },
  },

  // A contact, and no street address.
  {
    name: 'contact: business card',
    kinds: ['contact'],
    contact: {
      name: ['Anna Tran'],
      phones: ['84905550101'],
      emails: ['anna.tran@example.com'],
      company: ['Northwind'],
    },
    screen: {
      app: 'Camera',
      blocks: [
        {
          type: 'card',
          lines: [
            'Anna Tran',
            'Product Designer',
            'Northwind Studio',
            '+84 90 555 0101',
            'anna.tran@example.com',
          ],
        },
      ],
    },
  },
  {
    name: 'contact: email signature',
    kinds: ['contact'],
    contact: {
      name: ['Minh Le'],
      phones: ['0915550134'],
      emails: ['minh.le@example.com'],
      company: ['Blue River'],
    },
    absent: ['calendar'],
    screen: {
      app: 'Mail',
      blocks: [
        { type: 'text', text: 'Thanks, I will send the file tomorrow.' },
        { type: 'text', text: 'Best regards,' },
        { type: 'text', text: 'Minh Le' },
        {
          type: 'text',
          text: 'Sales Manager, Blue River Trading',
          muted: true,
        },
        { type: 'text', text: 'Mobile: 091 555 0134', muted: true },
        { type: 'text', text: 'minh.le@example.com', muted: true },
      ],
    },
  },
  {
    name: 'contact: profile page',
    kinds: ['contact'],
    contact: {
      name: ['Hoa Pham'],
      phones: ['02855500177'],
      emails: ['hoa.pham@example.org'],
    },
    screen: {
      app: 'WorkLink',
      blocks: [
        { type: 'heading', text: 'Dr. Hoa Pham' },
        { type: 'text', text: 'Dentist at Bright Smile Clinic', muted: true },
        { type: 'row', left: 'Phone', right: '028 5550 0177' },
        { type: 'row', left: 'Email', right: 'hoa.pham@example.org' },
      ],
    },
  },
  {
    name: 'contact: number in chat',
    kinds: ['contact'],
    contact: { name: ['Tuan'], phones: ['0935550166'] },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Do you have the number of the plumber?',
          mine: true,
        },
        {
          type: 'bubble',
          text: 'Yes. Mr. Tuan, 093 555 0166. He came last week.',
        },
      ],
    },
  },
  {
    // A business with no person named: the business is the name.
    name: 'contact: shop page',
    kinds: ['contact'],
    contact: {
      name: ['Green Leaf'],
      phones: ['1900555018'],
      emails: ['orders@example.com'],
    },
    screen: {
      app: 'Pages',
      blocks: [
        { type: 'heading', text: 'Green Leaf Flowers' },
        { type: 'text', text: 'Fresh flowers, same-day delivery.' },
        { type: 'row', left: 'Hotline', right: '1900 555 018' },
        { type: 'row', left: 'Email', right: 'orders@example.com' },
      ],
    },
  },
  {
    name: 'contact: two cards',
    kinds: ['contact'],
    contact: {
      name: ['Linh Vo'],
      phones: ['0905550145'],
      emails: ['linh.vo@example.com'],
      count: 2,
    },
    screen: {
      app: 'Camera',
      blocks: [
        {
          type: 'card',
          lines: [
            'Linh Vo',
            'Architect',
            '090 555 0145',
            'linh.vo@example.com',
          ],
        },
        {
          type: 'card',
          lines: [
            'Khoa Dang',
            'Engineer',
            '090 555 0146',
            'khoa.dang@example.com',
          ],
        },
      ],
    },
  },

  // Two kinds, with a place or a contact as one of them.
  {
    name: 'mixed: invite with address',
    kinds: ['calendar', 'place'],
    first: 'calendar',
    event: { title: ['housewarming'], date: '2026-10-24', start: '18:00' },
    place: { address: ['18 Tran Phu'] },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Housewarming party on Saturday 24 October at 6:00 PM. Our new home is at 18 Tran Phu Street, floor 3.',
        },
        { type: 'bubble', text: 'We will be there!', mine: true },
      ],
    },
  },
  {
    name: 'mixed: card with address',
    kinds: ['contact', 'place'],
    first: 'contact',
    contact: {
      name: ['Quang Bui'],
      phones: ['842855500123'],
      emails: ['quang.bui@example.com'],
      company: ['Harbor Logistics'],
    },
    place: { address: ['15 Hai Ba Trung'] },
    screen: {
      app: 'Camera',
      blocks: [
        {
          type: 'card',
          lines: [
            'Quang Bui',
            'Director',
            'Harbor Logistics',
            '15 Hai Ba Trung Street, District 1',
            '+84 28 5550 0123',
            'quang.bui@example.com',
          ],
        },
      ],
    },
  },
  {
    // A post about a shop, with its address and its phone. Either kind is right.
    name: 'mixed: shop with phone',
    kinds: ['place', 'contact'],
    place: { name: ['Sunny Bakery'], address: ['42 Ly Thuong Kiet'] },
    contact: { name: ['Sunny Bakery'], phones: ['0905550188'] },
    screen: {
      app: 'Photogram',
      blocks: [
        { type: 'heading', text: 'Sunny Bakery' },
        { type: 'text', text: 'New almond croissants every morning!' },
        {
          type: 'text',
          text: '42 Ly Thuong Kiet Street. Order ahead: 090 555 0188',
          muted: true,
        },
      ],
    },
  },
  {
    name: 'mixed: notice with email',
    kinds: ['calendar', 'contact'],
    first: 'calendar',
    event: {
      title: ['parent meeting'],
      date: '2026-10-22',
      start: '17:30',
      place: ['Room 12'],
    },
    contact: { name: ['Thu'], emails: ['thu.nguyen@example.com'] },
    screen: {
      app: 'School News',
      blocks: [
        { type: 'heading', text: 'Parent meeting' },
        { type: 'text', text: 'Thursday 22 October, 5:30 PM, Room 12.' },
        {
          type: 'text',
          text: 'Questions? Email Ms. Thu at thu.nguyen@example.com',
          muted: true,
        },
      ],
    },
  },

  // A task: something to do, with only a deadline date or no date.
  {
    name: 'task: report request',
    kinds: ['task'],
    task: { title: ['report'], dueDate: '2026-10-16', dueTime: null },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Hi Mai, can you send me the sales report before Friday?',
        },
        { type: 'bubble', text: 'Sure, I will.', mine: true },
      ],
    },
  },
  {
    name: 'task: to-do list',
    kinds: ['task'],
    task: { title: ['milk'], dueDate: null, count: 4 },
    absent: ['calendar'],
    screen: {
      app: 'Notes',
      blocks: [
        { type: 'heading', text: 'To do' },
        { type: 'row', left: '[ ] Buy milk' },
        { type: 'row', left: '[ ] Pay the electricity bill' },
        { type: 'row', left: '[ ] Book a dentist visit' },
        { type: 'row', left: '[ ] Return the library books' },
      ],
    },
  },
  {
    name: 'task: homework',
    kinds: ['task'],
    task: { title: ['chapter 4'], dueDate: '2026-10-19', dueTime: null },
    screen: {
      app: 'Classroom',
      blocks: [
        { type: 'heading', text: 'English 10A' },
        {
          type: 'text',
          text: 'Homework: read chapter 4 and answer questions 1 to 5. Due next Monday.',
        },
      ],
    },
  },
  {
    name: 'task: email request',
    kinds: ['task'],
    task: { title: ['contract'], dueDate: null, dueTime: null },
    absent: ['reminder'],
    screen: {
      app: 'Mail',
      blocks: [
        { type: 'heading', text: 'Contract draft' },
        {
          type: 'text',
          text: 'Hi Mai, please review the contract draft and send me your comments. Thanks, Long',
        },
      ],
    },
  },
  {
    name: 'task: bill due',
    kinds: ['task'],
    task: { title: ['bill'], dueDate: '2026-10-20', dueTime: null },
    screen: {
      app: 'Bank',
      blocks: [
        { type: 'heading', text: 'Payment due' },
        {
          type: 'card',
          lines: [
            'Internet bill',
            'Amount: 250,000 VND',
            'Due date: 20/10/2026',
          ],
        },
      ],
    },
  },
  {
    name: 'task: shopping list',
    kinds: ['task'],
    task: { title: ['rice'], dueDate: null, count: 3 },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'On your way home please buy: rice, eggs and fish sauce.',
        },
        { type: 'bubble', text: 'OK!', mine: true },
      ],
    },
  },

  // A reminder: something to do at an exact time.
  {
    name: 'reminder: remind me',
    kinds: ['reminder'],
    reminder: { title: ['mom'], date: '2026-10-12', time: '18:00' },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Note to self: remind me to call mom at 6 pm today.',
          mine: true,
        },
      ],
    },
  },
  {
    name: 'reminder: medicine',
    kinds: ['reminder'],
    reminder: {
      title: ['tablet', 'medicine', 'Amoxicillin'],
      date: '2026-10-13',
      time: '08:00',
    },
    screen: {
      app: 'Pharmacy',
      blocks: [
        { type: 'heading', text: 'Your next dose' },
        {
          type: 'text',
          text: 'Take 1 tablet of Amoxicillin tomorrow at 8:00 AM, after breakfast.',
        },
      ],
    },
  },
  {
    name: 'reminder: check-in opens',
    kinds: ['reminder'],
    reminder: { title: ['check'], date: '2026-10-15', time: '06:00' },
    screen: {
      app: 'Airline',
      blocks: [
        { type: 'heading', text: 'Flight VN 245' },
        {
          type: 'text',
          text: 'Online check-in opens on Thursday 15 October at 06:00. Check in early to choose your seat.',
        },
      ],
    },
  },
  {
    name: 'reminder: move the car',
    kinds: ['reminder'],
    reminder: { title: ['car'], date: '2026-10-13', time: '07:30' },
    screen: {
      app: 'Notes',
      blocks: [
        { type: 'heading', text: 'Tomorrow' },
        {
          type: 'text',
          text: '7:30 AM - move the car before the street cleaning.',
        },
      ],
    },
  },
  {
    name: 'reminder: rent transfer',
    kinds: ['reminder'],
    reminder: { title: ['rent'], date: '2026-10-17', time: '09:00' },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Reminder: transfer the rent to Ms. Lan on Saturday 17 October at 9:00 AM.',
        },
      ],
    },
  },
  {
    name: 'reminder: two in one note',
    kinds: ['reminder'],
    reminder: {
      title: ['plants'],
      date: '2026-10-12',
      time: '17:00',
      count: 2,
    },
    screen: {
      app: 'Notes',
      blocks: [
        { type: 'heading', text: 'Remind me today' },
        { type: 'row', left: '5:00 PM', right: 'Water the plants' },
        { type: 'row', left: '8:00 PM', right: 'Take out the trash' },
      ],
    },
  },

  // Hard cases between an event, a task and a reminder.
  {
    // A deadline with a time: a task and a reminder are both right.
    name: 'hard: deadline with time',
    kinds: ['task', 'reminder'],
    task: { title: ['form'], dueDate: '2026-10-15', dueTime: '17:00' },
    reminder: { title: ['form'], date: '2026-10-15', time: '17:00' },
    screen: {
      app: 'University',
      blocks: [
        { type: 'heading', text: 'Scholarship' },
        {
          type: 'text',
          text: 'Submit the scholarship form by 5:00 PM on Thursday 15 October.',
        },
      ],
    },
  },
  {
    name: 'hard: request with phone',
    kinds: ['task', 'contact'],
    first: 'task',
    task: { title: ['Hung'], dueDate: '2026-10-16', dueTime: null },
    contact: { name: ['Hung'], phones: ['0905550177'] },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Please call Mr. Hung at 090 555 0177 before Friday about the invoice.',
        },
      ],
    },
  },
  {
    name: 'hard: reminder with address',
    kinds: ['reminder', 'place'],
    first: 'reminder',
    reminder: { title: ['dry cleaning'], date: '2026-10-12', time: '17:30' },
    place: { address: ['21 Hang Gai'] },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Remind me to pick up the dry cleaning at 5:30 pm today at Clean Star, 21 Hang Gai.',
          mine: true,
        },
      ],
    },
  },
  {
    // Something to attend is an event, not a task or a reminder.
    name: 'hard: meeting',
    kinds: ['calendar'],
    first: 'calendar',
    event: {
      title: ['meeting'],
      date: '2026-10-14',
      start: '10:00',
      place: ['Room 3'],
    },
    screen: {
      app: 'Chat',
      blocks: [
        {
          type: 'bubble',
          text: 'Team meeting on Wednesday 14 October at 10:00 in Room 3.',
        },
      ],
    },
  },

  // A note: text worth keeping, and none of the six other kinds.
  {
    // Until step 5 this screenshot was "neither" and gave nothing.
    name: 'note: receipt',
    kinds: ['note'],
    note: { text: ['Latte', 'Croissant', '75,000 VND'] },
    absent: ['calendar', 'contact'],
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
    name: 'note: recipe page',
    kinds: ['note'],
    note: {
      title: ['oats'],
      text: [
        '½ cup rolled oats',
        '1 tbsp chia seeds',
        'Mix, then chill overnight.',
      ],
      links: ['https://example.com/overnight-oats'],
    },
    screen: {
      app: 'Browser',
      blocks: [
        { type: 'text', text: 'example.com/overnight-oats', muted: true },
        { type: 'heading', text: 'Overnight oats' },
        { type: 'row', left: '½ cup rolled oats' },
        { type: 'row', left: '½ cup milk' },
        { type: 'row', left: '1 tbsp chia seeds' },
        { type: 'text', text: 'Mix, then chill overnight.' },
      ],
    },
  },
  {
    // Code must stay letter for letter: the signs, the spaces, the `~`.
    name: 'note: code',
    kinds: ['note'],
    note: {
      title: ['commit'],
      text: ['git reset --soft HEAD~1', 'git status'],
      // The name of the app in the title bar is not part of the note.
      without: ['Terminal Tips'],
    },
    screen: {
      app: 'Terminal Tips',
      blocks: [
        { type: 'heading', text: 'Undo the last commit' },
        { type: 'card', lines: ['git reset --soft HEAD~1', 'git status'] },
        { type: 'text', text: 'Your changes stay in the staging area.' },
      ],
    },
  },
  {
    name: 'note: quote',
    kinds: ['note'],
    note: {
      text: [
        'The best time to plant a tree was twenty years ago.',
        'The second best time is now.',
      ],
    },
    absent: ['calendar'],
    screen: {
      app: 'Reader',
      blocks: [
        {
          type: 'card',
          lines: [
            'A saying',
            'The best time to plant a tree was twenty years ago. The second best time is now.',
          ],
        },
      ],
    },
  },
  {
    // The third link is cut off on the screen, so it is not a link to keep.
    name: 'note: links',
    kinds: ['note'],
    note: {
      links: [
        'https://example.com/trip/packing-list',
        'https://example.org/visa-guide',
      ],
    },
    screen: {
      app: 'Bookmarks',
      blocks: [
        { type: 'heading', text: 'For the trip' },
        { type: 'text', text: 'https://example.com/trip/packing-list' },
        { type: 'text', text: 'example.org/visa-guide' },
        { type: 'text', text: 'https://example.net/maps/day-1/route-a…' },
      ],
    },
  },
  {
    // A password is of no use with one wrong letter.
    name: 'note: wifi card',
    kinds: ['note'],
    note: { text: ['Lumen-Guest', 'tr33-House_92'] },
    absent: ['contact'],
    screen: {
      app: 'Homestay',
      blocks: [
        { type: 'heading', text: 'Welcome to Room 4' },
        {
          type: 'card',
          lines: ['Wi-Fi: Lumen-Guest', 'Password: tr33-House_92'],
        },
        { type: 'text', text: 'Please keep the gate closed.' },
      ],
    },
  },
  {
    name: 'note: vietnamese',
    kinds: ['note'],
    note: {
      title: ['cà phê trứng'],
      text: [
        '2 lòng đỏ trứng gà',
        'Đánh trứng với sữa đến khi bông, rồi rót lên cà phê.',
      ],
    },
    screen: {
      app: 'Sổ tay',
      blocks: [
        { type: 'heading', text: 'Cách pha cà phê trứng' },
        { type: 'row', left: '2 lòng đỏ trứng gà' },
        { type: 'row', left: '2 thìa sữa đặc' },
        { type: 'row', left: '1 tách cà phê đen nóng' },
        {
          type: 'text',
          text: 'Đánh trứng với sữa đến khi bông, rồi rót lên cà phê.',
        },
      ],
    },
  },
  {
    // More text than a note keeps (4,000 characters), as a long scrolling
    // screenshot has. The agent must still answer, and with the first part.
    name: 'note: long text',
    kinds: ['note'],
    note: { text: [LONG_TEXT_LINES[0], LONG_TEXT_LINES[9]] },
    screen: {
      app: 'Reader',
      blocks: [{ type: 'heading', text: 'Field notes' }, ...LONG_TEXT_BLOCKS],
    },
  },
  {
    // The names of buttons are not text worth keeping.
    name: 'neither: photo tools',
    kinds: [],
    absent: ['note', 'task'],
    screen: {
      app: 'Gallery',
      blocks: [
        { type: 'row', left: 'Edit', right: 'Share' },
        { type: 'row', left: 'Favorite', right: 'Delete' },
      ],
    },
  },

  // A note next to another kind. The other kind wins, and the user can still
  // switch to a note.
  {
    name: 'hard: text with a hard word',
    kinds: ['vocabulary'],
    first: 'vocabulary',
    found: ['note'],
    word: {
      words: [
        {
          stem: 'ephemeral',
          meaning: ['short', 'brief', 'last', 'temporary', 'fleeting'],
        },
      ],
      sentence: 'is ephemeral',
    },
    note: { text: ['Fame on the internet is ephemeral'] },
    screen: {
      app: 'Reader',
      blocks: [
        { type: 'heading', text: 'Why trends fade' },
        {
          type: 'text',
          text: 'Fame on the internet is ephemeral: a clip that everyone shares today is forgotten within a week.',
        },
      ],
    },
  },
  {
    // The text is an invitation, so the agent makes an event. A user who wants
    // the words of the message picks "Note", and must get them. Found on a
    // phone on 2026-10-13: the switch answered "nothing found".
    name: 'hard: invite as a note',
    kinds: ['calendar', 'place'],
    first: 'calendar',
    found: ['note'],
    event: {
      title: ['dinner'],
      date: '2026-10-16',
      start: '19:00',
      place: ['Pho Garden'],
    },
    place: { name: ['Pho Garden'], address: ['12 Le Loi'] },
    note: {
      text: [
        'team dinner on Friday 16 October at 7:00 PM at Pho Garden, 12 Le Loi Street.',
      ],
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
    // "50 minutes" is a step of the recipe, not a moment to be reminded of.
    name: 'hard: recipe with minutes',
    kinds: ['note'],
    note: {
      title: ['banana bread'],
      text: ['3 ripe bananas', 'Bake for 50 minutes at 180°C.'],
    },
    absent: ['reminder', 'calendar'],
    screen: {
      app: 'Cookbook',
      blocks: [
        { type: 'heading', text: 'Banana bread' },
        { type: 'row', left: '3 ripe bananas' },
        { type: 'row', left: '250 g flour' },
        { type: 'row', left: '2 eggs' },
        { type: 'text', text: 'Mash the bananas, then mix everything.' },
        { type: 'text', text: 'Bake for 50 minutes at 180°C.' },
      ],
    },
  },
  {
    // Something to attend is an event, also with a link. A switch to a note
    // keeps the link.
    name: 'hard: invite with a link',
    kinds: ['calendar'],
    first: 'calendar',
    found: ['note'],
    event: { title: ['design review'], date: '2026-10-15', start: '14:00' },
    note: { links: ['https://meet.example.com/design-review'] },
    screen: {
      app: 'Messages',
      blocks: [
        { type: 'bubble', text: 'Design review on Thursday at 2 pm.' },
        {
          type: 'bubble',
          text: 'Link: https://meet.example.com/design-review',
        },
      ],
    },
  },

  // The app is in Vietnamese. The agent writes its own text in Vietnamese and
  // copies the text of the screenshot as it is.
  {
    // An English word: the definition is in Vietnamese, the word and the
    // sentence stay in English.
    name: 'vi: word definition',
    language: 'vi',
    kinds: ['vocabulary'],
    word: {
      words: [{ stem: 'skeptic', meaning: VIETNAMESE_LETTER }],
      sentence: 'met with widespread skepticism',
    },
    // A word card, so the kind is clear and the case measures the language of
    // the definition. An article with this word gave a note, also in English.
    screen: {
      app: 'Learn English',
      blocks: [
        { type: 'text', text: 'Word of the day', muted: true },
        { type: 'heading', text: 'skepticism' },
        { type: 'text', text: 'noun', muted: true },
        {
          type: 'text',
          text: 'The plan was met with widespread skepticism.',
        },
      ],
    },
  },
  {
    // An English request: the task title is a short action in Vietnamese.
    name: 'vi: task title',
    language: 'vi',
    kinds: ['task'],
    task: { title: VIETNAMESE_LETTER, dueDate: '2026-10-16', dueTime: null },
    screen: {
      app: 'Messages',
      blocks: [
        {
          type: 'bubble',
          text: 'Hi Mai, please send me the budget report by Friday.',
        },
        { type: 'bubble', text: 'OK, I will.', mine: true },
      ],
    },
  },
  {
    // The name keeps its diacritics, and the English company stays English.
    name: 'vi: contact name',
    language: 'vi',
    kinds: ['contact'],
    contact: {
      name: ['Nguyễn Minh Anh'],
      phones: ['84905550188'],
      emails: ['minhanh@example.com'],
      company: ['Lotus Studio'],
    },
    screen: {
      app: 'Camera',
      blocks: [
        {
          type: 'card',
          lines: [
            'Nguyễn Minh Anh',
            'Product Designer',
            'Lotus Studio',
            '+84 90 555 0188',
            'minhanh@example.com',
          ],
        },
      ],
    },
  },
];
