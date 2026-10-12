export type Locale = "en" | "vi";

export const landingCopy = {
  en: {
    nav: {
      how: "How it works",
      cases: "Use cases",
      privacy: "Privacy",
      waitlist: "Waitlist",
    },
    hero: {
      eyebrow: "Your screenshots, finally useful.",
      title: "Turn screenshots into actions, not clutter.",
      body: "Share any screenshot with Remnas. AI finds the event, word, place, contact, task, reminder or note inside, and sends it to an app you already use.",
      kinds: "What Remnas finds in a screenshot",
      watch: "Watch how it works",
      early: "Want early access?",
      join: "Join the waitlist",
    },
    // One entry per kind in kinds.ts. `app` is where the result goes. `action` is the button of
    // the draft. The labels and the apps are the ones of the Android intro.
    kinds: {
      event: { label: "Event", app: "Calendar", action: "Add to Calendar" },
      word: { label: "Word", app: "Anki", action: "Add to Vocabulary" },
      place: { label: "Place", app: "Maps", action: "Open in Maps" },
      contact: {
        label: "Contact",
        app: "Contacts",
        action: "Add to Contacts",
      },
      task: {
        label: "Task",
        app: "To-do app",
        action: "Send to a to-do app",
      },
      reminder: {
        label: "Reminder",
        app: "Reminder app",
        action: "Send to a reminder app",
      },
      note: {
        label: "Note",
        app: "Notes app",
        action: "Send to a notes app",
      },
    },
    // The made-up screenshot of each kind, and what Remnas reads from it. Every name, number and
    // address here is invented.
    demo: {
      ready: "Ready to save",
      added: "Added to your calendar",
      event: {
        source: "Photos · Screenshot",
        invite: "YOU'RE INVITED",
        title: "Northside Design Meetup",
        date: "Fri, Sep 12 · 6:30 – 9:00 PM",
        location: "The Foundry, 44 Bridge St",
        details: "Talks · Drinks · Portfolio night",
      },
      word: {
        source: "Reader · Article",
        sentenceBefore: "The proposal was met with considerable ",
        sentenceAfter: " from the board.",
        label: "Word",
        definition:
          "An attitude of doubting whether something is true or useful.",
        noun: "noun",
        anki: "Also save to Anki",
      },
      place: {
        source: "Social · Post",
        author: "northside.eats",
        caption: "New favorite for slow mornings. Flat white, window seat.",
        name: "Tiny Roast",
        address: "12 Lake Street, Northside",
      },
      contact: {
        source: "Mail · Signature",
        subject: "Re: Portfolio night",
        message: "Thanks for today. I attached the files.",
        closing: "Talk soon,",
        name: "Mai Tran",
        role: "Product Designer · Northside Studio",
        phone: "+1 555 0142",
        email: "mai.tran@example.com",
      },
      task: {
        source: "Messages · Chat",
        sender: "Linh",
        thanks: "Thanks for the draft!",
        ask: "Can you send the report before Friday?",
        reply: "Sure, will do.",
        title: "Send the report to Linh",
        due: "Friday",
      },
      reminder: {
        source: "Notes · Note",
        line: "Remind me to call mom at 6 pm.",
        title: "Call mom",
        date: "Today",
        time: "6:00 PM",
      },
      note: {
        source: "Browser · Page",
        title: "Overnight oats",
        lines: ["½ cup oats", "½ cup milk", "1 tbsp chia seeds"],
        method: "Mix, then chill overnight.",
        link: "example.com/overnight-oats",
      },
    },
    // The pinned story after the hero. One screenshot, from the picture to the app it goes to.
    // Each entry is one step of the scroll: a title and one sentence.
    story: {
      title: "Follow one screenshot",
      steps: [
        [
          "You share a screenshot",
          "Tap Share on any screenshot and pick Remnas, in the same menu you use to send a photo. Here it is a note you wrote to yourself.",
        ],
        [
          "Remnas reads it",
          "It reads the text in the picture, the way you would.",
        ],
        [
          "It finds what matters",
          "A time and the words “remind me” make this a reminder. Picked the wrong kind? You can switch.",
        ],
        [
          "It fills in the draft",
          "The title, the date and the time are ready. You check them, and you can change any of them.",
        ],
        [
          "It goes to your app",
          "One tap sends it to an app you already use. Nothing to type again.",
        ],
      ],
      // The other apps in the drawn Share menu of the first step. The Android share guide shows
      // the same three.
      shareApps: ["Messages", "Mail", "Notes"],
      added: "Added",
    },
    problem: {
      title: "You saw it. You saved it. Then it slipped away.",
      body: "It happens a hundred times a week. A poster on a wall, a word you didn't know, a date you meant to remember — you tap the shutter and promise yourself you'll come back to it. You almost never do.",
      items: [
        [
          "It disappears into the pile",
          "That one screenshot settles in among thousands of others, and scrolling back to find it feels like more trouble than it's worth.",
        ],
        [
          "The meaning fades",
          "A few days later the image is still there, but the reason you took it has quietly slipped your mind.",
        ],
        [
          "So it never becomes anything",
          "Typing that date into your calendar or that word into your notes takes effort — so, more often than not, it simply doesn't happen.",
        ],
      ],
      roll: "Camera roll",
      count: "1,248 screenshots",
      unopened: "Most never opened again",
    },
    cases: {
      title: "Once you see it work, you start seeing it everywhere.",
      body: "One screenshot goes in. Remnas finds one of seven things in it, you check the draft, and it goes to an app you already use.",
      source: "Screenshot of",
      makes: "Remnas makes",
      goesTo: "Goes to",
      rows: {
        event: {
          source: "An event poster",
          also: "Also a concert ticket or a booking confirmation",
          title: "Northside Design Meetup",
          detail: "Fri, Sep 12 · 6:30 PM · The Foundry",
        },
        word: {
          source: "A word in an article",
          also: "Also a subtitle in a video or a flashcard",
          title: "skepticism",
          detail: "/ˈskɛp.tɪ.sɪ.zəm/ · noun",
        },
        place: {
          source: "A cafe in a social post",
          also: "Also an address in a chat",
          title: "Tiny Roast",
          detail: "12 Lake Street, Northside",
        },
        contact: {
          source: "An email signature",
          also: "Also a business card",
          title: "Mai Tran",
          detail: "+1 555 0142 · mai.tran@example.com",
        },
        task: {
          source: "A message that asks for something",
          also: "Also a to-do in an email",
          title: "Send the report to Linh",
          detail: "Due Friday",
        },
        reminder: {
          source: "A note that says remind me",
          also: "Also a message with a time",
          title: "Call mom",
          detail: "Today · 6:00 PM",
        },
        note: {
          source: "A recipe on a web page",
          also: "Also any useful text, link or code",
          title: "Overnight oats",
          detail: "3 ingredients · example.com/overnight-oats",
        },
      },
    },
    privacy: {
      eyebrow: "Privacy",
      title: "Privacy details are being finalized.",
      body: "Before launch, Remnas will publish clear details about how screenshots and analysis results are handled.",
      points: [
        [
          "Treated as private data",
          "Screenshots and analysis results are treated as private user data.",
        ],
        [
          "Access will be protected",
          "If storage is implemented, data will use signed access rather than public links.",
        ],
        [
          "Lifecycle before launch",
          "Retention and deletion rules will be defined before screenshot storage ships.",
        ],
      ],
      disclaimer:
        "These are current product principles, not a final privacy policy.",
      faqTitle: "A few questions",
      faq: [
        [
          "Do I need to change how I take screenshots?",
          "No. Take them exactly as you do now, then share the ones you want to turn into an action.",
        ],
        [
          "Which actions are supported?",
          "Remnas is built for seven kinds: events, words, places, contacts, tasks, reminders and notes. Events, words, places, contacts, tasks and reminders work in the current build. Notes are in development.",
        ],
        [
          "What if a screenshot has more than one thing in it?",
          "Remnas picks one and shows that draft. You can switch to another kind before you save.",
        ],
        [
          "Does it read my whole photo library?",
          "The MVP is designed around screenshots you deliberately share through the Android Share Sheet or select in the app. Final permission wording will be confirmed when screenshot ingestion is implemented.",
        ],
        [
          "Which languages does it understand?",
          "The MVP is English-first. Additional language support has not been finalized.",
        ],
        [
          "When can I use it?",
          "Remnas is in active development. Launch timing has not been finalized.",
        ],
      ],
    },
    final: {
      eyebrow: "Early access",
      title: "Stop losing your screenshots.",
      body: "Join the waitlist and be first to turn forgotten screenshots into things you actually use.",
      footer:
        "Screenshots should become useful actions, not forgotten clutter.",
    },
    waitlist: {
      eyebrow: "Early access",
      title: "Join the waitlist",
      body: "Be first to turn your screenshots into actions. No spam — one launch email.",
      placeholder: "you@email.com",
      submit: "Request early access",
      sending: "Sending…",
      invalid: "Please enter a valid email address.",
      failed: "We could not save your email. Please try again.",
      success: "You're on the list.",
      successBody: "We'll email you when Remnas opens up.",
    },
    modal: {
      close: "Close",
      title: "How Remnas works",
      steps: ["Screenshot", "AI analysis", "Ready to save"],
      wordSteps: [
        "Screenshot",
        "AI analysis",
        "Choose your word",
        "Ready to save",
      ],
      progress: "Demo progress",
      detected: "What Remnas found",
      // The labels of the values in the analysis step. The note fields are a proposal: that kind
      // has no screen in the app yet. The other kinds use the fields of the app.
      fields: {
        event: ["Event title", "Date and time", "Location"],
        word: ["Text detected", "Possible words", "Selection status"],
        place: ["Place name", "Address"],
        contact: ["Name", "Phone", "Email"],
        task: ["Task", "Due date"],
        reminder: ["Title", "Date", "Time"],
        note: ["Title", "Text", "Link"],
      },
      vocabularyAnalysis: [
        "Sentence found",
        "4 words highlighted",
        "Nothing chosen yet",
      ],
      sourceExcerpt: "Saved sentence",
      sourceHint: "Original screenshot — no word selected yet",
      scanningText: "Scanning text",
      wordsFound: "4 possible words found — none selected",
      chooseTitle: "Tap the word you meant",
      chooseBody:
        "Remnas highlights the words it found. You choose which one becomes a vocabulary card.",
      selected: "Selected",
      missingWord: "Don't see your word?",
      retryWord: "Enter it and Remnas will look again",
      wordPlaceholder: "Type another word",
      play: "Play",
      pause: "Pause",
      replay: "Play again",
      step: "Step",
    },
  },
  vi: {
    nav: {
      how: "Cách hoạt động",
      cases: "Ví dụ",
      privacy: "Bảo mật",
      waitlist: "Danh sách chờ",
    },
    hero: {
      eyebrow: "Screenshot của bạn, giờ đã thực sự hữu ích.",
      title:
        "Biến screenshot thành hành động, không còn nằm quên trong thư viện.",
      body: "Chia sẻ bất kỳ screenshot nào với Remnas. AI tìm ra sự kiện, từ vựng, địa điểm, liên hệ, việc cần làm, nhắc nhở hoặc ghi chú trong đó, rồi gửi sang ứng dụng bạn vẫn dùng.",
      kinds: "Những thứ Remnas tìm thấy trong screenshot",
      watch: "Xem cách hoạt động",
      early: "Muốn trải nghiệm sớm?",
      join: "Tham gia danh sách chờ",
    },
    kinds: {
      event: { label: "Sự kiện", app: "Lịch", action: "Thêm vào Lịch" },
      word: { label: "Từ vựng", app: "Anki", action: "Thêm vào Từ vựng" },
      place: { label: "Địa điểm", app: "Bản đồ", action: "Mở trong Bản đồ" },
      contact: {
        label: "Liên hệ",
        app: "Danh bạ",
        action: "Thêm vào Danh bạ",
      },
      task: {
        label: "Việc cần làm",
        app: "App to-do",
        action: "Gửi sang app to-do",
      },
      reminder: {
        label: "Nhắc nhở",
        app: "App nhắc nhở",
        action: "Gửi sang app nhắc nhở",
      },
      note: {
        label: "Ghi chú",
        app: "App ghi chú",
        action: "Gửi sang app ghi chú",
      },
    },
    // The text inside the four new screenshots stays in English, like the article sentence,
    // because the app reads English first.
    demo: {
      ready: "Sẵn sàng lưu",
      added: "Đã thêm vào lịch",
      event: {
        source: "Ảnh · Screenshot",
        invite: "THƯ MỜI",
        title: "Northside Design Meetup",
        date: "Thứ 6, 12 thg 9 · 18:30 – 21:00",
        location: "The Foundry, 44 Bridge St",
        details: "Chia sẻ · Đồ uống · Đêm portfolio",
      },
      word: {
        source: "Trình đọc · Bài viết",
        sentenceBefore: "The proposal was met with considerable ",
        sentenceAfter: " from the board.",
        label: "Từ",
        definition:
          "Thái độ nghi ngờ liệu một điều có đúng hoặc hữu ích hay không.",
        noun: "danh từ",
        anki: "Lưu cả vào Anki",
      },
      place: {
        source: "Mạng xã hội · Bài đăng",
        author: "northside.eats",
        caption: "New favorite for slow mornings. Flat white, window seat.",
        name: "Tiny Roast",
        address: "12 Lake Street, Northside",
      },
      contact: {
        source: "Mail · Chữ ký",
        subject: "Re: Portfolio night",
        message: "Thanks for today. I attached the files.",
        closing: "Talk soon,",
        name: "Mai Tran",
        role: "Product Designer · Northside Studio",
        phone: "+1 555 0142",
        email: "mai.tran@example.com",
      },
      task: {
        source: "Tin nhắn · Chat",
        sender: "Linh",
        thanks: "Thanks for the draft!",
        ask: "Can you send the report before Friday?",
        reply: "Sure, will do.",
        title: "Send the report to Linh",
        due: "Thứ 6",
      },
      reminder: {
        source: "Ghi chú · Nhắc nhở",
        line: "Remind me to call mom at 6 pm.",
        title: "Call mom",
        date: "Hôm nay",
        time: "18:00",
      },
      note: {
        source: "Trình duyệt · Trang web",
        title: "Overnight oats",
        lines: ["½ cup oats", "½ cup milk", "1 tbsp chia seeds"],
        method: "Mix, then chill overnight.",
        link: "example.com/overnight-oats",
      },
    },
    story: {
      title: "Theo chân một screenshot",
      steps: [
        [
          "Bạn chia sẻ một screenshot",
          "Chạm Chia sẻ trên bất kỳ screenshot nào rồi chọn Remnas, ngay trong bảng chọn bạn dùng để gửi ảnh. Ở đây là ghi chú bạn tự viết cho mình.",
        ],
        [
          "Remnas đọc nó",
          "Remnas đọc chữ trong ảnh, giống như cách bạn đọc.",
        ],
        [
          "Nó tìm ra điều quan trọng",
          "Có giờ và có chữ “remind me”, nên đây là một nhắc nhở. Chọn sai loại? Bạn đổi được.",
        ],
        [
          "Nó điền sẵn bản nháp",
          "Tiêu đề, ngày và giờ đã sẵn sàng. Bạn xem lại, và sửa được bất kỳ mục nào.",
        ],
        [
          "Nó đi tới app của bạn",
          "Một chạm là nó được gửi sang app bạn vẫn dùng. Không phải gõ lại gì cả.",
        ],
      ],
      shareApps: ["Tin nhắn", "Mail", "Ghi chú"],
      added: "Đã thêm",
    },
    problem: {
      title: "Bạn đã thấy nó. Đã lưu lại. Rồi để nó trôi đi.",
      body: "Chuyện này xảy ra cả trăm lần mỗi tuần. Một tấm poster trên tường, một từ bạn chưa biết, một ngày bạn định nhớ — bạn bấm chụp và tự hứa sẽ quay lại xem. Nhưng gần như chẳng bao giờ.",
      items: [
        [
          "Nó lẫn vào đống ảnh",
          "Tấm screenshot ấy chìm giữa hàng nghìn tấm khác, và lướt tìm lại thấy phiền hơn là đáng công.",
        ],
        [
          "Ý nghĩa phai đi",
          "Vài ngày sau tấm ảnh vẫn còn đó, nhưng lý do bạn chụp nó đã lặng lẽ rời khỏi tâm trí.",
        ],
        [
          "Thế là chẳng thành gì cả",
          "Gõ ngày đó vào lịch hay từ đó vào ghi chú tốn công — nên phần lớn là điều đó không xảy ra.",
        ],
      ],
      roll: "Thư viện ảnh",
      count: "1.248 screenshot",
      unopened: "Hầu hết không bao giờ mở lại",
    },
    cases: {
      title: "Một khi thấy nó hoạt động, bạn sẽ thấy nó ở khắp nơi.",
      body: "Một screenshot đi vào. Remnas tìm ra một trong bảy thứ, bạn xem lại bản nháp, rồi nó đi tới ứng dụng bạn vẫn dùng.",
      source: "Screenshot về",
      makes: "Remnas tạo ra",
      goesTo: "Chuyển tới",
      rows: {
        event: {
          source: "Poster sự kiện",
          also: "Cả vé concert hay xác nhận đặt lịch",
          title: "Northside Design Meetup",
          detail: "Thứ 6, 12/9 · 18:30 · The Foundry",
        },
        word: {
          source: "Một từ trong bài viết",
          also: "Cả phụ đề video hay flashcard",
          title: "skepticism",
          detail: "/ˈskɛp.tɪ.sɪ.zəm/ · danh từ",
        },
        place: {
          source: "Quán cà phê trong bài đăng",
          also: "Cả địa chỉ trong đoạn chat",
          title: "Tiny Roast",
          detail: "12 Lake Street, Northside",
        },
        contact: {
          source: "Chữ ký email",
          also: "Cả danh thiếp",
          title: "Mai Tran",
          detail: "+1 555 0142 · mai.tran@example.com",
        },
        task: {
          source: "Tin nhắn nhờ làm một việc",
          also: "Cả việc cần làm trong email",
          title: "Send the report to Linh",
          detail: "Hạn: Thứ 6",
        },
        reminder: {
          source: "Ghi chú nhắc một việc",
          also: "Cả tin nhắn có giờ",
          title: "Call mom",
          detail: "Hôm nay · 18:00",
        },
        note: {
          source: "Công thức trên trang web",
          also: "Cả đoạn văn bản, đường link hay code hữu ích",
          title: "Overnight oats",
          detail: "3 nguyên liệu · example.com/overnight-oats",
        },
      },
    },
    privacy: {
      eyebrow: "Bảo mật",
      title: "Chi tiết quyền riêng tư đang được hoàn thiện.",
      body: "Trước khi ra mắt, Remnas sẽ công bố rõ cách screenshot và kết quả phân tích được xử lý.",
      points: [
        [
          "Được xem là dữ liệu riêng tư",
          "Screenshot và kết quả phân tích được xem là dữ liệu riêng tư của người dùng.",
        ],
        [
          "Quyền truy cập sẽ được bảo vệ",
          "Nếu lưu trữ được triển khai, dữ liệu sẽ dùng quyền truy cập có chữ ký thay vì liên kết công khai.",
        ],
        [
          "Vòng đời dữ liệu trước khi ra mắt",
          "Quy tắc lưu giữ và xoá sẽ được xác định trước khi tính năng lưu trữ screenshot được phát hành.",
        ],
      ],
      disclaimer:
        "Đây là nguyên tắc sản phẩm hiện tại, chưa phải chính sách quyền riêng tư cuối cùng.",
      faqTitle: "Một vài câu hỏi",
      faq: [
        [
          "Tôi có phải thay đổi cách chụp screenshot không?",
          "Không. Cứ chụp như bây giờ, rồi chia sẻ những tấm bạn muốn biến thành hành động.",
        ],
        [
          "App hỗ trợ những hành động nào?",
          "Remnas được xây cho bảy loại: sự kiện, từ vựng, địa điểm, liên hệ, việc cần làm, nhắc nhở và ghi chú. Bản hiện tại đã chạy được sự kiện, từ vựng, địa điểm, liên hệ, việc cần làm và nhắc nhở. Ghi chú đang được phát triển.",
        ],
        [
          "Nếu một screenshot có nhiều thứ thì sao?",
          "Remnas chọn một thứ và đưa ra bản nháp đó. Bạn có thể đổi sang loại khác trước khi lưu.",
        ],
        [
          "App có đọc toàn bộ thư viện ảnh của tôi không?",
          "MVP được thiết kế quanh những screenshot bạn chủ động chia sẻ qua Android Share Sheet hoặc chọn trong app. Nội dung quyền truy cập cuối cùng sẽ được xác nhận khi tính năng nhận screenshot được triển khai.",
        ],
        [
          "App hiểu những ngôn ngữ nào?",
          "MVP ưu tiên tiếng Anh. Hỗ trợ thêm ngôn ngữ chưa được chốt.",
        ],
        [
          "Khi nào tôi dùng được?",
          "Remnas đang được phát triển. Thời điểm ra mắt chưa được chốt.",
        ],
      ],
    },
    final: {
      eyebrow: "Trải nghiệm sớm",
      title: "Đừng để lạc mất screenshot của bạn nữa.",
      body: "Tham gia danh sách chờ để là người đầu tiên biến những screenshot bị lãng quên thành thứ bạn thực sự dùng.",
      footer:
        "Screenshot nên trở thành hành động hữu ích, không phải mớ lộn xộn bị lãng quên.",
    },
    waitlist: {
      eyebrow: "Early access",
      title: "Tham gia danh sách chờ",
      body: "Là người đầu tiên biến screenshot thành hành động. Không spam — chỉ một email khi ra mắt.",
      placeholder: "ban@email.com",
      submit: "Đăng ký trải nghiệm sớm",
      sending: "Đang gửi…",
      invalid: "Vui lòng nhập địa chỉ email hợp lệ.",
      failed: "Chưa lưu được email của bạn. Vui lòng thử lại.",
      success: "Bạn đã có trong danh sách.",
      successBody: "Chúng tôi sẽ gửi email khi Remnas mở cửa.",
    },
    modal: {
      close: "Đóng",
      title: "Remnas hoạt động thế nào",
      steps: ["Screenshot", "AI phân tích", "Sẵn sàng lưu"],
      wordSteps: [
        "Screenshot",
        "AI phân tích",
        "Chọn từ của bạn",
        "Sẵn sàng lưu",
      ],
      progress: "Tiến trình demo",
      detected: "Thông tin Remnas tìm thấy",
      fields: {
        event: ["Tên sự kiện", "Ngày và giờ", "Địa điểm"],
        word: [
          "Văn bản được nhận diện",
          "Các từ có thể chọn",
          "Trạng thái lựa chọn",
        ],
        place: ["Tên địa điểm", "Địa chỉ"],
        contact: ["Tên", "Số điện thoại", "Email"],
        task: ["Việc cần làm", "Hạn"],
        reminder: ["Tiêu đề", "Ngày", "Giờ"],
        note: ["Tiêu đề", "Nội dung", "Đường link"],
      },
      vocabularyAnalysis: [
        "Đã tìm thấy câu",
        "4 từ được tô sáng",
        "Chưa chọn từ nào",
      ],
      sourceExcerpt: "Câu đã lưu",
      sourceHint: "Screenshot gốc — chưa chọn từ nào",
      scanningText: "Đang quét văn bản",
      wordsFound: "Tìm thấy 4 từ có thể chọn — chưa chọn từ nào",
      chooseTitle: "Chạm vào từ bạn muốn",
      chooseBody:
        "Remnas tô sáng những từ tìm thấy. Bạn chọn từ nào sẽ trở thành thẻ từ vựng.",
      selected: "Đã chọn",
      missingWord: "Không thấy từ bạn muốn?",
      retryWord: "Nhập từ đó để Remnas tìm lại",
      wordPlaceholder: "Nhập một từ khác",
      play: "Phát",
      pause: "Tạm dừng",
      replay: "Phát lại",
      step: "Bước",
    },
  },
} as const;

export type LandingCopy = (typeof landingCopy)[Locale];
