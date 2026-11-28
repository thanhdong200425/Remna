Archived 2026-11-28: group and 1:1 outreach was dropped. See docs/decisions/three-week-test.md.

# Outreach kit (2026-11)

- Use: send the Play link to friends by direct message. Later, post it in 2 Vietnamese Facebook/Zalo groups.
- Test: the 3-week go/no-go test until 2026-12-15. See `docs/decisions/three-week-test.md`.
- The owner sends every message personally. Nothing here is sent automatically.
- Format of the links: same as `marketing/launch/utm-links.md`. In `referrer`, `=` is `%3D` and `&` is `%26`. Do not decode them.
- Use the full link. Do not use a short link.

## 1. Links

### Direct messages (`utm_medium=dm`)

```text
https://play.google.com/store/apps/details?id=com.dong.remnas&referrer=utm_source%3Doutreach%26utm_medium%3Ddm%26utm_campaign%3Dtest1215
```

### Groups (`utm_medium=group`, for later, R3)

```text
https://play.google.com/store/apps/details?id=com.dong.remnas&referrer=utm_source%3Doutreach%26utm_medium%3Dgroup%26utm_campaign%3Dtest1215
```

### Check

| Link | HTTP | Date |
|---|---|---|
| DM | 200 | 2026-11-28 |
| Group | 200 | 2026-11-28 |

- Checked with `curl -sS -o /dev/null -w '%{http_code}' -A 'Mozilla/5.0' '<link>'`.
- `curl` only proves that the page opens. It does not prove that Play passes the `referrer` to the app.
  - Check this once on a test device: install from the link, then look for the campaign on `first_open` in Firebase.
  - Play Console also shows installs by UTM, but only some days later.

## 2. What the app really does (use only these facts in messages)

- Android only. Not on iPhone.
- You share a screenshot to Remnas (Share → Remnas). AI reads it and fills in a draft: event, word, place, contact, task, reminder or note.
- You check the draft, change it if needed, then send it to an app you already use.
- A new user first sees a short example on a screen that needs no sign-in.
  - The example result is written by hand and is labelled "Example". The AI did not read it.
  - Do not say "the AI reads the demo".
- Sign in (Google) is needed only to scan your own screenshot.
- Free to start with a few scans each week. Pro gives more scans each week.
  - Do not say "free forever". Do not state a price or a trial in a message.
- The app is in English and Vietnamese. It follows the phone language.

## 3. Message templates

- Replace `{LINK}` with the DM link (or the group link for the group post).
- Replace `{Name}` with the first name or a nickname you use.
- Send one message per person. Do not copy the same text into a group chat of friends.
- Vietnamese pronouns: the templates use "mình" and "bạn". Change them to "anh", "chị" or "em" if that fits the person.

### Vietnamese (VI)

#### VI-1. Bạn thân

```text
{Name} ơi, mình vừa ra một app Android nhỏ tên Remnas. Nó biến screenshot (poster, tin nhắn, từ mới…) thành sự kiện lịch, việc cần làm hoặc ghi chú.
Bạn thử phần demo giúp mình nhé, không cần đăng nhập. Xong cho mình biết một chỗ bạn thấy khó hiểu.
{LINK}
```

#### VI-2. Đồng nghiệp hoặc người quen

```text
Chào {Name}, mình làm một app Android tên Remnas: chia sẻ một screenshot, AI điền sẵn bản nháp (sự kiện, việc cần làm, liên hệ…), bạn kiểm tra rồi gửi sang app bạn đang dùng.
Nếu bạn rảnh vài phút, bạn mở demo trong app rồi nói giúp mình một điều bạn thấy chưa rõ nhé. Cảm ơn bạn nhiều.
{LINK}
```

#### VI-3. Nhắn lại sau 2–3 ngày (chỉ khi chưa có trả lời)

```text
{Name} ơi, mình nhắn lại một lần thôi nhé. Nếu bạn chưa có thời gian thì không sao.
Khi rảnh, bạn thử demo Remnas và cho mình một góp ý ngắn là mình rất biết ơn rồi.
{LINK}
```

- Send this only once. If there is still no reply, stop.

#### VI-4. Bài ngắn cho nhóm Facebook/Zalo

```text
Mình là dev, vừa làm app Android tên Remnas. App giúp bạn biến screenshot thành sự kiện lịch, việc cần làm, liên hệ, từ vựng hoặc ghi chú: chia sẻ ảnh, AI điền sẵn bản nháp, bạn kiểm tra rồi lưu.
Chỉ có trên Android. Miễn phí để bắt đầu, mỗi tuần có vài lượt quét. Có phần demo xem thử, không cần đăng nhập.
Mình đang cần người dùng thử và nói thẳng chỗ nào khó hiểu. Link: {LINK}
```

- Read the group rules first. Some groups do not allow app posts. Ask an admin if you are not sure.

### English (EN)

#### EN-1. Close friend

```text
Hey {Name}, I just released a small Android app called Remnas. It turns a screenshot (a poster, a chat, a new word) into a calendar event, a task or a note.
Could you try the demo? No sign-in needed. Then tell me one thing that confused you.
{LINK}
```

#### EN-2. Colleague or acquaintance

```text
Hi {Name}, I built an Android app called Remnas. You share a screenshot, AI fills in a draft (event, task, contact and more), you check it, then send it to an app you already use.
If you have a few minutes, could you open the demo and tell me one thing that was not clear? Thank you.
{LINK}
```

#### EN-3. Follow-up after 2–3 days (only if no reply)

```text
Hi {Name}, I will ask just once more. No problem if you are busy.
When you have time, try the Remnas demo and send me one short comment. It helps a lot.
{LINK}
```

- Send this only once. If there is still no reply, stop.

#### EN-4. Short post for a group

```text
I am a developer. I made an Android app called Remnas. It turns a screenshot into a calendar event, task, contact, word or note. You share the image, AI fills in a draft, you check it and save.
Android only. Free to start, with a few scans each week. There is a demo you can try without signing in.
I need people to try it and tell me what is confusing. Link: {LINK}
```

- Read the group rules first. Some groups do not allow app posts. Ask an admin if you are not sure.

## 4. What to ask back

- Paste these after the person has tried the app. Send them one by one, not all at once.
- Keep the same three questions in both languages.

### Vietnamese

1. Bạn mở demo xong thì hiểu app làm gì chưa? Chỗ nào bạn thấy khó hiểu nhất?
2. Bạn có thử với screenshot của chính bạn không? Nếu không, vì sao bạn dừng lại (ví dụ: phải đăng nhập)?
3. Trong tuần qua, có screenshot nào bạn muốn biến thành lịch hoặc việc cần làm không? Bạn đã làm gì với nó?

### English

1. After the demo, did you understand what the app does? What was the most confusing part?
2. Did you try your own screenshot? If not, what made you stop (for example, the sign-in)?
3. Did you take a screenshot this week that you wanted as an event or a task? What did you do with it?

## 5. Tracking

- Keep the list of real names only on the owner's machine. Do not put real names in this file or in git.
- Suggestion: a private note or spreadsheet outside the repo (for example in `~/Documents`).
- In this file, keep only the empty template.
- Use a nickname in the table (for example "friend-A", "colleague-B"). The real name stays in your private list.
- "installed", "saved own item": mark these only from data you can see (Firebase, Play Console) or from what the person told you. Write "told me" in the note if it is not from data.

| # | Nickname (not real name) | Channel | Sent date | Replied | Installed | Saved own item | Note |
|---|---|---|---|---|---|---|---|
| 1 |  |  |  |  |  |  |  |
| 2 |  |  |  |  |  |  |  |
| 3 |  |  |  |  |  |  |  |
| 4 |  |  |  |  |  |  |  |
| 5 |  |  |  |  |  |  |  |
| 6 |  |  |  |  |  |  |  |
| 7 |  |  |  |  |  |  |  |
| 8 |  |  |  |  |  |  |  |
| 9 |  |  |  |  |  |  |  |
| 10 |  |  |  |  |  |  |  |

- Channel values: `dm-zalo`, `dm-messenger`, `dm-sms`, `group-fb`, `group-zalo`.

## 6. Rules

- Do not post on Reddit or Quora.
- On 2026-12-15, count the users from `utm_source=outreach` apart from all other users.
  - Why: friends may be kinder than strangers. The test needs to see both groups.
- Send in batches of 5 people.
  - Wait for the first replies before you send the next 5.
  - Why: if the demo has a problem, you find it with 5 people, not 10.
- One message per person. Send the follow-up only once.
- Do not promise a feature, a price or a date.
- Do not use real user screenshots in any reply or fixture. Use synthetic or sanitized images only.
