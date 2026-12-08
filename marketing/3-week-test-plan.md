# Remnas — Kế hoạch test 3 tuần (25/11 → 15/12/2026)

- Ngày viết: 2026-11-24. Dựa trên báo cáo `remna_marketing_report_2026-11-24.md`.
- Mục tiêu của owner: kiếm tiền (side business).
- Ngày quyết định: **thứ Ba 2026-12-15**. Sau ngày này, Remnas chỉ có hai hướng: làm tiếp, hoặc dừng hẳn.
- Cập nhật 2026-11-28: không đăng nhóm Facebook/Zalo, không nhắn tin 1:1, không phỏng vấn user. Mục tiêu ngày 15/12 giảm từ 40 xuống 20 user. Xem `docs/decisions/three-week-test.md`.

## Goal

- Kiểm tra một câu hỏi: nếu user thấy giá trị trước khi Sign in, họ có lưu kết quả thật và có bắt đầu trả tiền không?
- Sửa activation: user xem sample demo có kết quả viết sẵn, không cần Sign in. User chỉ Sign in khi phân tích screenshot của mình.
- Mang user mới đến bằng ASO, Product Hunt, Show HN, video ngắn và các launch directory.
- Ngoài phạm vi: video giải trí (What if, A/B), tính năng mới, guest account trên backend, ads trả tiền, thay đổi giá.

## Decisions

| Câu hỏi | Quyết định | Lý do |
| --- | --- | --- |
| Cho user thấy giá trị trước Sign in bằng cách nào | Sample demo có kết quả viết sẵn trong app | Owner chọn 2026-11-24. Chỉ sửa Android, không đổi API |
| Sample demo có lưu vào calendar không | Không. Demo chỉ hiện kết quả, có nhãn "Ví dụ" | Lưu cần backend và access token. Đây là lựa chọn của mình, owner có thể đổi |
| Kênh marketing | ASO, Product Hunt + Show HN, video ngắn, Indie Hackers, launch directory | Owner chọn 2026-11-24, đổi 2026-11-28: bỏ phỏng vấn, nhóm và tin nhắn 1:1. Không làm Reddit/Quora |
| Video | Dừng video giải trí | ~2,000 view mang về 0 lượt cài truy được |
| Điều kiện làm tiếp | ≥20% user mới lưu được 1 kết quả thật **và** ≥1 trial hoặc mua Pro | Owner chọn 2026-11-24 |
| Cỡ mẫu tối thiểu | Cần ≥20 user mới thật trong 3 tuần. Ít hơn 20 cũng là "không đạt" | Owner đổi từ 40 xuống 20 ngày 2026-11-28, vì còn ít kênh hơn. Ít hơn 20 user nghĩa là kênh không mang đủ người |
| Loại Test Lab khỏi GA4 | Làm trước khi phát hành | Robot pre-launch của Play đang làm sai số first_open |

## Files

| Path | Thay đổi |
| --- | --- |
| `android/app/src/main/AndroidManifest.xml` | Analytics tắt mặc định, app tự bật khi chạy |
| `android/app/src/main/java/com/dong/remna/RemnaApplication.kt` | Bật Analytics, trừ khi đang chạy trên Firebase Test Lab |
| `android/app/src/main/java/com/dong/remna/core/data/analytics/TestLab.kt` | Mới: kiểm tra Test Lab |
| `android/app/src/main/java/com/dong/remna/core/common/SampleDemoResult.kt` | Mới: kết quả viết sẵn cho 2 sample |
| `android/app/src/main/java/com/dong/remna/feature/onboarding/ui/demo/SampleDemoScreen.kt` | Mới: màn hình demo khi chưa Sign in |
| `android/app/src/main/java/com/dong/remna/feature/onboarding/ui/demo/SampleDemoViewModel.kt` | Mới: vẽ sample, ghi milestone |
| `android/app/src/main/java/com/dong/remna/navigation/RemnaSessionGate.kt` | Thứ tự mới: intro → demo → Sign in |
| `android/app/src/main/java/com/dong/remna/core/domain/onboarding/Onboarding.kt` | Sửa KDoc của `SampleTried` |
| `android/app/src/main/java/com/dong/remna/core/domain/analytics/AnalyticsScreen.kt` | Thêm `SampleDemo` |
| `android/app/src/main/res/values/strings.xml`, `values-vi/strings.xml` | Chữ cho màn hình demo (en, vi) |
| `android/PLAN.md` | Ghi lại thứ tự onboarding mới |
| `marketing/3-week-test-plan.md` | File này. Điền kết quả ngày 15/12 |

## Steps

### Bước 1 — Loại Firebase Test Lab khỏi Analytics (ngày 25/11)

`android/app/src/main/AndroidManifest.xml:58`, đổi giá trị mặc định thành tắt:

```diff
- <meta-data android:name="firebase_analytics_collection_enabled" android:value="${analyticsCollectionEnabled}" />
+ <meta-data android:name="firebase_analytics_collection_enabled" android:value="false" />
```

`android/app/src/main/java/com/dong/remna/core/data/analytics/TestLab.kt` (mới):

```kotlin
/** Play pre-launch robots run on Firebase Test Lab and set this system value. */
internal fun isTestLabValue(value: String?): Boolean = value == "true"

fun isFirebaseTestLab(context: Context): Boolean =
    isTestLabValue(Settings.System.getString(context.contentResolver, "firebase.test.lab"))
```

`android/app/src/main/java/com/dong/remna/RemnaApplication.kt`, trong `onCreate()`:

```kotlin
override fun onCreate() {
    super.onCreate()
    val enabled = BuildConfig.ANALYTICS_ENABLED && !isFirebaseTestLab(this)
    FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(enabled)
    authRepository.restoreSession()
}
```

- Why: `first_open` là event tự động của SDK. Nếu chỉ chặn trong `FirebaseAnalyticsTracker.log()`, SDK vẫn ghi `first_open` của robot.
- Why tắt trong manifest: khi manifest tắt, SDK không ghi gì trước khi app quyết định.
- Bỏ placeholder `analyticsCollectionEnabled` trong `build.gradle.kts` nếu không còn chỗ nào dùng. `BuildConfig.ANALYTICS_ENABLED` vẫn giữ công tắc cho debug.
- Kiểm tra `FirebaseApp.getApps(this)` không rỗng trước khi gọi, giống `FirebaseAnalyticsTracker`.

### Bước 2 — Đăng ký custom dimension trong GA4 (ngày 25/11, làm tay)

- Owner vào GA4 → Admin → Custom definitions. Tạo 3 dimension, scope Event: `milestone`, `source`, `kind`.
- Why: báo cáo 24/11 ghi các tham số này "(not set)". GA4 chỉ hiện tham số đã đăng ký. Đăng ký không áp dụng cho dữ liệu cũ, nên phải làm trước khi bản mới lên Play.

### Bước 3 — Kết quả viết sẵn cho sample (ngày 25–26/11)

`android/app/src/main/java/com/dong/remna/core/common/SampleDemoResult.kt` (mới):

```kotlin
/** What the demo shows after "reading" a sample. Written by hand, no AI call, no network. */
sealed interface SampleDemoResult {
    data class Event(val title: String, val date: LocalDate, val time: String, val place: String) : SampleDemoResult
    data class Word(val word: String, val meaningRes: Int, val sentence: String) : SampleDemoResult
}

fun sampleDemoResult(kind: SampleKind, today: LocalDate, vietnamese: Boolean): SampleDemoResult = when (kind) {
    SampleKind.Event -> if (vietnamese) {
        SampleDemoResult.Event(/* SampleChat values */ ...)
    } else {
        SampleDemoResult.Event(
            title = SampleContent.EVENT_TITLE_LINES.joinToString(" "),
            date = SampleContent.eventDate(today),
            time = SampleContent.EVENT_TIME,
            place = SampleContent.EVENT_PLACE,
        )
    }
    SampleKind.Word -> SampleDemoResult.Word(
        word = SampleContent.ARTICLE_HIGHLIGHT,
        meaningRes = R.string.sample_demo_word_meaning,
        sentence = SampleContent.ARTICLE_PARAGRAPHS[1],
    )
}
```

- Lấy mọi giá trị từ `SampleContent` và `SampleChat`. Kết quả phải khớp với hình sample.
- Why: hình và kết quả dùng chung một nguồn, nên không thể lệch nhau.
- Nghĩa của từ "skepticism" viết trong `strings.xml` (en) và `values-vi/strings.xml` (vi). Cách này giống AI: kết quả theo ngôn ngữ của app.

### Bước 4 — Màn hình demo khi chưa Sign in (ngày 26–28/11)

`android/app/src/main/java/com/dong/remna/feature/onboarding/ui/demo/SampleDemoViewModel.kt` (mới):

```kotlin
sealed interface SampleDemoUiState {
    data object Picking : SampleDemoUiState
    data class Reading(val kind: SampleKind, val screenshot: ScreenshotSource) : SampleDemoUiState
    data class Result(val screenshot: ScreenshotSource, val result: SampleDemoResult) : SampleDemoUiState
}

@HiltViewModel
class SampleDemoViewModel @Inject constructor(
    private val samples: SampleScreenshots,
    private val onboarding: OnboardingRepository,
    private val clock: Clock,
) : ViewModel() {
    fun onSampleChosen(kind: SampleKind)   // draws the PNG, waits ~1.5 s, then shows Result
    fun onTryOwnScreenshot()               // marks SamplePickerDone + SampleTried, then Sign in
    fun onSkip()                           // marks SamplePickerDone only, then Sign in
}
```

`SampleDemoScreen.kt` (mới), 3 trạng thái:

- `Picking`: 2 ô sample, giống `SamplePickerScreen`. Có nút Skip.
- `Reading`: hình sample và chữ "Reading your screenshot…" trong khoảng 1.5 giây.
- `Result`: thẻ kết quả (event hoặc word) có nhãn "Example". Nút chính: "Try it with your screenshot". Nút này mở Sign in.
- Dùng component có sẵn (`RemnaCard`, `RemnaButton`, `ScreenshotImage`). Không làm thêm design mới.
- Why 1.5 giây: user cần thấy app "đọc" screenshot, nếu không thì kết quả trông như hình tĩnh.
- Why nhãn "Example": kết quả viết sẵn, không phải AI đọc. Phải nói thật với user.
- Ghi `TrackScreen(AnalyticsScreen.SampleDemo)` cho màn hình này.

### Bước 5 — Thứ tự mới trong `RemnaSessionGate` (ngày 28/11)

`android/app/src/main/java/com/dong/remna/navigation/RemnaSessionGate.kt:109`:

```diff
 @Composable
-internal fun SignedOutContent(showIntro: Boolean?, onIntroDone: () -> Unit) {
-    when (showIntro) {
-        null -> Unit
-        true -> IntroScreen(onDone = onIntroDone, modifier = Modifier.fillMaxSize())
-        false -> AuthNavDisplay(modifier = Modifier.fillMaxSize())
-    }
+internal fun SignedOutContent(step: SignedOutStep?, onIntroDone: () -> Unit) {
+    when (step) {
+        null -> Unit
+        SignedOutStep.Intro -> IntroScreen(onDone = onIntroDone, modifier = Modifier.fillMaxSize())
+        SignedOutStep.Demo -> SampleDemoScreen(modifier = Modifier.fillMaxSize())
+        SignedOutStep.SignIn -> AuthNavDisplay(modifier = Modifier.fillMaxSize())
+    }
 }
```

```kotlin
internal enum class SignedOutStep { Intro, Demo, SignIn }

internal fun signedOutStep(progress: OnboardingProgress?, hasSharedScreenshot: Boolean): SignedOutStep? = when {
    hasSharedScreenshot -> SignedOutStep.SignIn
    progress == null -> null
    !progress.introSeen -> SignedOutStep.Intro
    !progress.samplePickerDone -> SignedOutStep.Demo
    else -> SignedOutStep.SignIn
}
```

- `signedOutStep()` thay `showsIntro()`.
- Mở từ Share Sheet: đi thẳng tới Sign in, giống hiện tại. Why: user đó đã có screenshot của mình.
- Sau Sign in: `RemnaNavDisplay` không hiện sample picker nữa, vì `SamplePickerDone` đã có. Không cần sửa `RemnaNavDisplay`.
- Checklist trên Home: dòng "Try a sample" đã xong nếu user xem hết demo (`SampleTried`).
- User đã cài app trước bản này: `samplePickerDone` đã có, nên họ không thấy demo. Đúng như mong muốn.
- Sửa KDoc của `SampleTried` trong `Onboarding.kt`: "A sample flow ended with Save or Discard, or the signed-out demo showed its result."

### Bước 6 — Phát hành (ngày 29/11)

- Build AAB với `versionCode` tiếp theo trong `local.properties`.
- Upload lên production. Google review mất khoảng 1–7 ngày.
- Why gấp: test cần ít nhất 2 tuần với bản mới. Nếu bản mới lên sau 03/12, lùi ngày quyết định đúng số ngày bị trễ.

### Bước 7 — ASO và Store experiment (ngày 25/11 → 15/12)

- Ngày 25–27/11: chạy skill `aso` để audit listing. Tập trung vào icon, title, short description.
  - Why: impression → xem listing chỉ 0.75%. Ở bước này user chỉ thấy icon, title, rating. Screenshot ít ảnh hưởng.
- Ngày 28/11: sửa listing mặc định theo kết quả audit.
- ~~Ngày 02/12: bắt đầu Store Listing Experiment cho icon hoặc short description.~~ **Dời** (owner chọn 27/11): không đổi listing thêm trước lần check ngày 14 của title mới.
  - Why: nếu đổi listing lần nữa, không biết thay đổi nào có tác dụng.
  - `docs/decisions/three-week-test.md` đã ghi: experiment chỉ xem lại sau 15/12, khi traffic đủ lớn.
- Lưu ý: 44 người xem listing trong 28 ngày là quá ít để có kết quả chắc chắn. Chỉ tin kết quả nếu Product Hunt mang nhiều người hơn.
- **Ghi chú R1 (27/11/2026)**: đã lưu trong Play Console. Owner tự xem lại và **đã gửi review ngày 27/11**.
  - 8 thay đổi: title + short description EN và VI, full description EN, thứ tự ảnh EN và VI (event, share, task, contact, place, word, hero, library), Data safety (13 loại dữ liệu, Shared = No). AI asset declaration = Don't label.
  - Ngày gửi review: 27/11/2026 (owner gửi). Ngày listing mới lên Play: ____ (mốc "trước/sau" cho ngày 15/12).
  - Lịch check, tính từ ngày lên Play (= ngày 0):
    - Ngày 3: chỉ xem title mới đã hiện trên Play chưa. Chưa đọc kết quả.
    - Ngày 14: so 14 ngày trước với 14 ngày sau. Chỉ xem nguồn "Google Play search" và search terms, bỏ từ "remnas".
    - Ngày 28: đọc lại khi thứ hạng search đã ổn định.
    - Why: Product Hunt (03/12) mang traffic từ ngoài, nên chỉ nguồn search mới cho thấy tác dụng của title.
  - GA4 (property `remnas`, đọc ngày 27/11, không đổi gì): Data sharing "Google products & services" = OFF (Modeling contributions, Technical support, Recommendations = ON). Google signals = OFF. Không có Google Ads link. Data retention: event data 2 tháng, user data 14 tháng.
  - Yêu cầu xóa dữ liệu qua email: xử lý trong 30 ngày (owner chọn).
  - Việc riêng, chưa làm: thêm vào trang privacy 3 dòng: email trong 30 ngày, GA4 giữ event data 2 tháng, Crashlytics giữ 90 ngày.

### Bước 8 — Product Hunt và Show HN (tuần 2)

- Ngày 25/11–01/12: owner tạo account Product Hunt (nếu chưa có). Mình viết nháp: tagline, mô tả, comment đầu tiên, 4 hình.
- **Thứ Tư 03/12**: launch trên Product Hunt, lúc 00:01 giờ Pacific (15:01 giờ VN).
  - Chỉ launch khi bản mới đã lên Play. Nếu chưa lên, lùi sang thứ Ba 09/12.
- **Thứ Năm 04/12**: đăng "Show HN". Viết ngắn, nói thật: Android only, AI đọc screenshot, giá Pro.
- Link Play dùng UTM riêng: `utm_source=producthunt`, `utm_source=hn`.
- Owner tự đăng và tự trả lời comment. Mình không đăng thay.

### Bước 9 — Đo và quyết định (ngày 15/12)

Số liệu đọc trong GA4, chỉ tính user có `first_open` từ ngày bản mới lên Play:

| Chỉ số | Cách đo | Đạt |
| --- | --- | --- |
| Số user mới thật | `first_open` (đã loại Test Lab) | ≥20 |
| Activation | user có `onboarding_milestone` với `milestone=saved_own_item` ÷ user mới | ≥20% |
| Trả tiền | `pro_purchase_completed` + Play Console → Subscriptions (gồm trial) | ≥1 |
| Demo → Sign in | user có `sample_tried` rồi `login`/`sign_up` | Chỉ để học, không phải điều kiện |

- Đạt cả 3 điều kiện đầu → làm tiếp. Viết kế hoạch tháng 1.
- Thiếu 1 điều kiện → dừng hẳn:
  - Giữ app trên Play, không sửa thêm.
  - Xem lại chi phí EC2 và AI, cắt bớt nếu được.
  - Viết bài học vào phần "Kết quả" ở cuối file này.

### Lịch theo tuần

| Tuần | Ngày | Việc chính |
| --- | --- | --- |
| 1 | 25/11 → 01/12 | Bước 1–6 (code + phát hành), audit ASO, chuẩn bị Product Hunt |
| 2 | 02/12 → 08/12 | Product Hunt 03/12, Show HN 04/12 (Store experiment: dời) |
| 3 | 09/12 → 15/12 | Đọc số liệu, quyết định 15/12 |

- Mỗi thứ Hai: đọc nhanh funnel GA4 (10 phút). Không đổi kế hoạch giữa chừng, trừ khi app bị lỗi.

## Tests

- `SessionGateIntroTest` → `signedOutStep()`: intro chưa xem → `Intro`; intro xong, picker chưa xong → `Demo`; picker xong → `SignIn`; có shared screenshot → `SignIn`; progress null → null.
- `SampleDemoViewModelTest` → `onTryOwnScreenshot()` ghi `SamplePickerDone` và `SampleTried`; `onSkip()` chỉ ghi `SamplePickerDone`; gọi 2 lần vẫn an toàn (idempotent).
- `SampleDemoViewModelTest` → chọn sample lần 2 khi đang `Reading` thì không vẽ sample thứ hai.
- `SampleDemoResultTest` → ngày của event bằng `SampleContent.eventDate(today)`; bản vi dùng giá trị của `SampleChat`.
- `TestLabTest` → `isTestLabValue("true")` là true; `null`, `"false"`, `""` là false.
- `AnalyticsScreenTrackingTest` → `SampleDemo` có `screen_name = "sample_demo"`.

## Verification

1. `cd android && ./gradlew testDebugUnitTest lintDebug spotlessCheck`
2. Chạy skill `verify-change-android` trên `Pixel_10_Pro_XL`:
   - Cài mới → intro → demo → chọn event sample → thấy kết quả có nhãn "Example" → "Try it with your screenshot" → Sign in.
   - Sau Sign in: Home mở, không có sample picker, dòng "Try a sample" đã xong.
   - Đổi app sang tiếng Việt, cài lại: demo hiện sample chat và nghĩa của từ bằng tiếng Việt.
   - Mở app từ Share Sheet khi chưa Sign in: đi thẳng tới Sign in.
3. Kiểm tra demo chạy khi tắt mạng (không có request nào tới backend).
4. GA4 DebugView: thấy `screen_view` với `sample_demo` và `onboarding_milestone` có `milestone` (không còn "(not set)").
5. Build release, kiểm tra merged manifest có `firebase_analytics_collection_enabled=false`.

## Risks

- Google review chậm. Bản mới lên trễ thì thời gian test ngắn lại. Lùi ngày quyết định nếu trễ hơn 03/12.
- Product Hunt có thể mang rất ít người dùng Android, vì nhiều người dùng iPhone. Show HN cũng vậy.
- 20 user là mẫu rất nhỏ. 20% của 20 là 4 user. Một vài user có thể làm số thay đổi nhiều.
- Demo viết sẵn có thể làm user nghĩ AI luôn đúng. Kết quả thật có thể kém hơn. Theo dõi `analysis_failed` sau Sign in.
- Sign in vẫn là bước bắt buộc trước screenshot đầu tiên. Nếu user vẫn rơi ở Sign in, lựa chọn tiếp theo là guest account. Việc đó cần API mới và nằm ngoài test này.
- `setAnalyticsCollectionEnabled()` lưu giá trị trên máy. Robot Test Lab có thể đã ghi `first_open` ở bản cũ. Chỉ tính user từ ngày bản mới lên.
- Owner đang mệt. Nếu tuần 1 không xong bước 1–6, dừng luôn là lựa chọn hợp lý, không cần chờ 15/12.

## Số tuần

| Ngày đọc | Khoảng | User mới (GA4) | % `saved_own_item` | Trial / Pro | Cài từ UTM |
| --- | --- | --- | --- | --- | --- |
| 30/11 | 25/11 → 30/11 | 8 | 12.5% (1/8) | 0 | 0 |
| 08/12 | 01/12 → 07/12 | 4 (thật: 2) | 0% (0/2 thật) | 0 | 0 |
| 08/12 | 25/11 → 07/12 (cộng dồn) | 12 (thật: 7) | 0% (0/7 thật). Số thô: 1/12 | 0 | 0 |

Ghi chú 30/11:

- User mới: GA4 `first_open` = 8 user, "New users" = 8. Nguồn: 4 direct `(none)`, 4 `google-play / organic`.
- Activation: `onboarding_milestone` → `milestone=saved_own_item` = 1 user. GA4 cũng có `item_saved` = 1 user.
- Funnel khác: `intro_seen` 7, `sample_picker_done` 6, `sample_tried` 4, `sign_up` 4, `login` 2, `analysis_completed` 2, `analysis_failed` 2 user.
- Trial / Pro: GA4 không có `pro_purchase_completed`. Play Console → Order management: đơn mới nhất là 30/10 (đơn test). Không có đơn nào từ 25/11.
- UTM: GA4 không có first user source nào từ UTM. Play Console (25/11 → 29/11) chỉ có "Paid and direct" và "Not attributed". Product Hunt (03/12) và Show HN chưa launch.
- Số user rất nhỏ. 8 user có thể gồm cả máy owner tự test (4 user direct). Chưa kiểm tra, chưa loại.
- Play Console: title mới "Remnas: Screenshot to Calendar" đã hiện. Play Console có dữ liệu đến 29/11.

Ghi chú 08/12 (đọc bằng Chrome trên máy Mac này, tài khoản `thanhdong200425`):

- User mới: GA4 `first_open` = 4 user ở tuần 2, 12 user cộng dồn từ 25/11.
- Loại 5 user không phải user thật (tách bằng Device model và Country):
  - 4 máy OnePlus 8 (`IN2025`), Country `(not set)`, chỉ có `session_start` và `screen_view`, mỗi tuần 2 máy. Có thể là máy test tự động của Google (pre-launch report) sau lần upload vc10 và vc11.
  - 1 user ở VN. Có thể là máy owner tự test.
- User thật (7): GB, ID, IN, LK, US (tuần 1), DE, PT (tuần 2).
  - Cả 7 user đều có `app_remove`.
  - 4 user có `sign_up`. 1 user (GB) có `analysis_completed`. Không user nào lưu item.
- Activation: `saved_own_item` = 1 user cộng dồn, nhưng user đó ở VN (máy owner). User thật: 0/7.
  - Sửa ghi chú 30/11: con số 1/8 của tuần 1 là máy owner, không phải user thật.
- Funnel tuần 2: `intro_seen` 2, `sample_picker_done` 3, `sample_tried` 2, `acquisition_asked` 2, `login` 1.
  - Tuần 1 là 7 → 4 (`intro_seen` → `sample_tried`), tuần 2 là 2 → 2. Quá ít user để so trước và sau vc11.
- vc11 lên production ngày 03/12 (100%).
  - `acquisition_answer` = 2 user (DE, PT), cả 2 chọn `channel=play_store`.
- Trial / Pro:
  - GA4 không có `pro_purchase_completed`.
  - Tuần 2 có `pro_plan_selected`, `pro_purchase_started`, `pro_purchase_cancelled` trên SM-A556E (Samsung A55 của owner). Đây là owner test.
  - Play Console → Order management: đơn Remnas mới nhất vẫn là 30/10 (đơn test).
- UTM: GA4 không có first user source nào từ `producthunt` hay `hn`. Nguồn cộng dồn: 7 `(direct) / (none)`, 5 `google-play / organic`.
  - Product Hunt (03/12) mang về 0 user truy được.
- GA4 insight: traffic từ India tuần này về 0 (tuần trước có 79 event).
- Play Console (28 ngày đến 06/12): 12.8K device impressions, 16 device acquisitions, 3 device first opens, 7 monthly active devices.
- Chưa xem: lượt vào store listing theo nguồn (để biết Product Hunt có mang người tới trang Play mà không cài hay không).
- Kết luận tạm: cả 3 tiêu chí đều chưa đạt. Show HN (09/12) là kênh lớn cuối cùng trước 15/12.

## Kết quả (điền sớm ngày 08/12, test kết thúc sớm)

- Ngày bản mới lên Play: vc10 ngày 25/11, vc11 ngày 03/12.
- Số user mới thật: khoảng 7 (25/11 → 07/12). Cả 7 đã gỡ app.
- Activation (saved_own_item): 0/7 user thật.
- Trial / mua Pro: 0.
- Kênh mang nhiều user nhất: Play Store (`google-play / organic` và direct). Product Hunt: 0. Show HN: không làm.
- Quyết định (08/12): dừng hẳn Remnas. Bỏ Show HN. Dồn thời gian cho Lexio và tìm idea kiếm tiền mới. Chi tiết: `docs/decisions/three-week-test.md` (mục 2026-12-08).
