// All text of the videos is in this file. Edit the text here.

// A caption is a list of parts. A plain string is normal text.
// {mark: "text"} gets the amber marker under it.
export type CaptionPart = string | {mark: string};

// The text that is different for each audience. One audience has one video.
export type VideoCopy = {
  // The event on the poster. All content is synthetic.
  event: {
    kicker: string;
    // The title on the poster: 3 short lines, at most 10 letters each.
    // The result card shows the same lines as one line.
    titleLines: string[];
    // The large pale number behind the poster text.
    day: string;
    date: string;
    place: string;
    details: string;
  };
  captions: {
    hook: CaptionPart[];
    pileCounterLabel: string;
    pileNote: CaptionPart[];
    pain: CaptionPart[];
    fix: CaptionPart[];
  };
  endHeadline: string;
};

export const COPY = {
  // Young working adults. Composition "RemnaPov".
  adults: {
    event: {
      kicker: "YOU'RE INVITED",
      titleLines: ["Northside", "Design", "Meetup"],
      day: "23",
      date: "Fri, Oct 23 · 6:30 – 9:00 PM",
      place: "The Foundry, 44 Bridge St",
      details: "Talks · Drinks · Portfolio night",
    },
    captions: {
      hook: ['POV: you screenshot it so you ', {mark: '"won\'t forget"'}],
      pileCounterLabel: "screenshots",
      pileNote: [{mark: "Most never"}, " opened again"],
      pain: ["The meetup was ", {mark: "last Friday."}],
      fix: ["Next time, share it to ", {mark: "Remnas."}],
    },
    endHeadline: "Stop losing your screenshots.",
  },
  // Parents of school children. Composition "RemnaParents".
  parents: {
    event: {
      kicker: "SAVE THE DATE",
      titleLines: ["Grade 2", "School", "Play"],
      day: "23",
      date: "Fri, Oct 23 · 6:00 – 7:30 PM",
      place: "Oakfield School Auditorium",
      details: "Doors open 5:45 PM · Free entry",
    },
    captions: {
      // \u00A0 is a space that does not break. It keeps the marked words on one line.
      hook: ["POV: the school flyer you saved ", {mark: '"for\u00A0later"'}],
      pileCounterLabel: "screenshots",
      pileNote: [{mark: "Most never"}, " opened again"],
      pain: ["The school play was ", {mark: "last Friday."}],
      fix: ["Next time, share it to ", {mark: "Remnas."}],
    },
    endHeadline: "Stop missing school events.",
  },
} satisfies Record<string, VideoCopy>;

export type Audience = keyof typeof COPY;

// The number that counts up in scene 2.
export const COUNTER = {from: 12, to: 1248} as const;

// UI strings inside the Remnas screens. They come from landing/src/landing-copy.ts.
export const UI = {
  extracting: "Extracting what matters",
  ready: "Ready to save",
  addToCalendar: "Add to Calendar",
  added: "Added to your calendar",
  galleryTitle: "Screenshots",
  shareApps: ["Messages", "Mail", "Notes", "Remnas"],
} as const;

// The end card text that is the same in every video. The headline is in COPY.
export const END_CARD = {
  appName: "Remnas",
  waitlist: "Join the waitlist · link in bio",
  platform: "Android · coming soon",
} as const;
