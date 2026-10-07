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
      body: "Share any screenshot with Remnas. AI extracts what matters and turns it into calendar events or vocabulary you can actually use.",
      calendar: "Calendar event",
      vocabulary: "Vocabulary",
      watch: "Watch how it works",
      early: "Want early access?",
      join: "Join the waitlist",
    },
    demo: {
      photo: "Photos · Screenshot",
      invite: "YOU'RE INVITED",
      event: "Northside Design Meetup",
      date: "Fri, Sep 12 · 6:30 – 9:00 PM",
      place: "The Foundry, 44 Bridge St",
      details: "Talks · Drinks · Portfolio night",
      note: "Notes",
      sentenceBefore: "The proposal was met with considerable ",
      sentenceAfter: " from the board.",
      wordLabel: "Word",
      extracting: "Extracting what matters",
      ready: "Ready to save",
      addCalendar: "Add to Calendar",
      addVocabulary: "Add to Vocabulary",
      added: "Added to your calendar",
      definition:
        "An attitude of doubting whether something is true or useful.",
      noun: "noun",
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
    how: {
      title: "It fits the habit you already have.",
      body: "There's nothing new to learn. The next time a screenshot matters, you simply send it on its way — and a moment later it comes back as something you can actually use.",
      steps: [
        [
          "The screenshot",
          "You take the screenshot",
          "The poster, the message, the sentence you want to keep — the same tap you already make without thinking.",
        ],
        [
          "Share Sheet",
          "You pass it to Remnas",
          "Open the shot, tap share, and choose Remnas from the very menu you'd use to text or email it.",
        ],
        [
          "Ready to save",
          "It hands back something useful",
          "The screenshot returns as a ready calendar event or vocabulary card. One tap, and it's saved for good.",
        ],
      ],
      shareApps: ["Messages", "Mail", "Notes"],
    },
    cases: {
      title: "Once you see it work, you start seeing it everywhere.",
      body: "A poster you'd have forgotten becomes an event on your calendar. A word you didn't know becomes one you'll remember. Here are a few of the everyday moments where a screenshot quietly turns into something useful.",
      source: "Screenshot of",
      calendar: "Calendar event",
      vocabulary: "Vocabulary",
      calendarItems: [
        [
          "An event poster",
          "Northside Design Meetup · Fri Sep 12, 6:30 PM · The Foundry",
        ],
        [
          "A concert ticket",
          "The Paper Kites · Sat Oct 4, 8:00 PM · City Hall",
        ],
        ["A booking confirmation", "Dentist appointment · Tue Sep 23, 9:15 AM"],
      ],
      vocabularyItems: [
        ["A word in an article", "skepticism · /ˈskɛp.tɪ.sɪ.zəm/ · noun"],
        ["A subtitle in a video", "meticulous · /məˈtɪk.jə.ləs/ · adjective"],
        ["A phrase in a post", "for the time being · idiom"],
      ],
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
          "The MVP is focused on calendar events and vocabulary cards.",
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
      eyebrow: "Live demo",
      title: "How Remnas works",
      body: "Screenshot → AI analysis → Useful action",
      calendarSteps: ["Screenshot", "AI analysis", "Ready to save"],
      vocabularySteps: [
        "Screenshot",
        "AI analysis",
        "Choose your word",
        "Ready to save",
      ],
      progress: "Demo progress",
      detected: "What Remnas found",
      calendarFields: ["Event title", "Date and time", "Location"],
      vocabularyFields: ["Text detected", "Possible words", "Selection status"],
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
      play: "Play overview",
      pause: "Pause overview",
      replay: "Replay overview",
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
      body: "Chia sẻ bất kỳ screenshot nào với Remnas. AI sẽ trích xuất thông tin quan trọng và biến chúng thành sự kiện lịch hoặc từ vựng bạn có thể sử dụng.",
      calendar: "Sự kiện lịch",
      vocabulary: "Từ vựng",
      watch: "Xem cách hoạt động",
      early: "Muốn trải nghiệm sớm?",
      join: "Tham gia danh sách chờ",
    },
    demo: {
      photo: "Ảnh · Screenshot",
      invite: "THƯ MỜI",
      event: "Northside Design Meetup",
      date: "Thứ 6, 12 thg 9 · 18:30 – 21:00",
      place: "The Foundry, 44 Bridge St",
      details: "Chia sẻ · Đồ uống · Đêm portfolio",
      note: "Notes",
      sentenceBefore: "The proposal was met with considerable ",
      sentenceAfter: " from the board.",
      wordLabel: "Từ",
      extracting: "Đang trích xuất thông tin",
      ready: "Sẵn sàng lưu",
      addCalendar: "Thêm vào Lịch",
      addVocabulary: "Thêm vào Từ vựng",
      added: "Đã thêm vào lịch",
      definition:
        "Thái độ nghi ngờ liệu một điều có đúng hoặc hữu ích hay không.",
      noun: "danh từ",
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
    how: {
      title: "Nó vừa khít với thói quen bạn đã có.",
      body: "Chẳng có gì mới để học. Lần tới khi một screenshot trở nên quan trọng, bạn chỉ cần gửi nó đi — và một lát sau nó quay lại thành thứ bạn thực sự dùng được.",
      steps: [
        [
          "Screenshot",
          "Bạn chụp screenshot",
          "Tấm poster, tin nhắn, câu chữ bạn muốn giữ — vẫn cú chạm bạn vốn làm mà chẳng cần nghĩ.",
        ],
        [
          "Share Sheet",
          "Bạn chuyển nó cho Remnas",
          "Mở tấm ảnh, chạm chia sẻ, rồi chọn Remnas ngay trong bảng chọn bạn dùng để nhắn tin hay gửi mail.",
        ],
        [
          "Sẵn sàng lưu",
          "Nó trả lại thứ hữu ích",
          "Screenshot quay lại thành sự kiện lịch hoặc thẻ từ vựng sẵn sàng. Một chạm là lưu xong xuôi.",
        ],
      ],
      shareApps: ["Tin nhắn", "Mail", "Ghi chú"],
    },
    cases: {
      title: "Một khi thấy nó hoạt động, bạn sẽ thấy nó ở khắp nơi.",
      body: "Một tấm poster lẽ ra bị quên trở thành sự kiện trên lịch. Một từ bạn chưa biết trở thành từ bạn sẽ nhớ. Dưới đây là vài khoảnh khắc thường ngày khi một screenshot lặng lẽ biến thành thứ hữu ích.",
      source: "Screenshot về",
      calendar: "Sự kiện lịch",
      vocabulary: "Từ vựng",
      calendarItems: [
        [
          "Poster sự kiện",
          "Northside Design Meetup · Thứ 6, 12/9, 18:30 · The Foundry",
        ],
        ["Vé concert", "The Paper Kites · Thứ 7, 4/10, 20:00 · City Hall"],
        ["Xác nhận đặt lịch", "Lịch hẹn nha khoa · Thứ 3, 23/9, 9:15"],
      ],
      vocabularyItems: [
        ["Một từ trong bài viết", "skepticism · /ˈskɛp.tɪ.sɪ.zəm/ · danh từ"],
        ["Phụ đề trong video", "meticulous · /məˈtɪk.jə.ləs/ · tính từ"],
        ["Cụm từ trong bài đăng", "for the time being · thành ngữ"],
      ],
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
          "MVP tập trung vào sự kiện lịch và thẻ từ vựng.",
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
      eyebrow: "Live demo",
      title: "Remnas hoạt động thế nào",
      body: "Screenshot → AI phân tích → Hành động hữu ích",
      calendarSteps: ["Screenshot", "AI phân tích", "Sẵn sàng lưu"],
      vocabularySteps: [
        "Screenshot",
        "AI phân tích",
        "Chọn từ của bạn",
        "Sẵn sàng lưu",
      ],
      progress: "Tiến trình demo",
      detected: "Thông tin Remnas tìm thấy",
      calendarFields: ["Tên sự kiện", "Ngày và giờ", "Địa điểm"],
      vocabularyFields: [
        "Văn bản được nhận diện",
        "Các từ có thể chọn",
        "Trạng thái lựa chọn",
      ],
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
      play: "Phát tổng quan",
      pause: "Tạm dừng tổng quan",
      replay: "Phát lại tổng quan",
      step: "Bước",
    },
  },
} as const;

export type LandingCopy = (typeof landingCopy)[Locale];
