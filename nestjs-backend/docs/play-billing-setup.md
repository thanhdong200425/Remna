# Google Play Billing setup

What you set up in Google Play Console and Google Cloud for Remnas Pro. The code expects exactly these names.

| Name                      | Value                                                    |
| ------------------------- | -------------------------------------------------------- |
| App                       | `com.dong.remnas`                                        |
| Subscription (product id) | `remnas_pro`                                             |
| Base plans                | `monthly` ($4.99, 1 month) and `yearly` ($29.99, 1 year) |
| Offer on `yearly`         | `trial-7d`: 7 days free, for new customers               |

## 1. Upload key and the first upload

Play Console creates subscriptions only after it has seen a build with the billing library. So upload a build first.

On your Mac, once. Keep the file and the passwords safe: you need them for every upload.

```sh
keytool -genkeypair -v -keystore ~/keys/remnas-upload.keystore -alias remnas-upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Write `android/keystore.properties` (git ignores it):

```properties
storeFile=/Users/<you>/keys/remnas-upload.keystore
storePassword=<password>
keyAlias=remnas-upload
keyPassword=<password>
```

Add to `android/local.properties`:

```properties
release.apiBaseUrl=https://staging.remnas.app/api/
release.versionCode=1
release.versionName=1.0
```

Build and upload:

```sh
cd android && ./gradlew bundleRelease
# file: app/build/outputs/bundle/release/app-release.aab
```

- Play Console → Test and release → Testing → Internal testing → Create new release → upload the `.aab` file.
- Accept "Play App Signing". Google keeps the app signing key; your key is only the upload key.
- Every next upload needs a higher `release.versionCode`.

## 2. Testers

- Internal testing → Testers: add a Google group or a list of emails. Open the "Copy link" page on the test phone and accept.
- Settings → License testing: add the same emails. "License testers" pay with test cards, so no real money moves.
- Test subscriptions renew fast: a monthly plan every 5 minutes, a yearly plan every 30 minutes. A free trial lasts 3 minutes. Use this to check renewals and the end of a plan.

## 3. The subscription

Monetize with Play → Products → Subscriptions → Create subscription:

1. Product id `remnas_pro`, name "Remnas Pro".
2. Add base plan `monthly`: auto-renewing, billing period 1 month, price $4.99 (let Play convert it for other countries). Activate.
3. Add base plan `yearly`: auto-renewing, billing period 1 year, price $29.99. Activate.
4. On `yearly`, add offer `trial-7d`: eligibility "New customer acquisition" → "Never had this subscription". Phase: free trial, 7 days. Activate.

## 4. Service account for the server

The server reads purchases with the Google Play Developer API.

1. Google Cloud Console: pick (or create) the project that you link to Play Console.
2. APIs and services → Library → enable "Google Play Android Developer API" and "Cloud Pub/Sub API".
3. IAM and admin → Service accounts → Create: name `remnas-play`. No project role is needed here.
4. Open the account → Keys → Add key → JSON. A file downloads. This file is a secret.
5. Play Console → Users and permissions → Invite new users → the email of the service account. App permissions for `com.dong.remnas`:
   - "View financial data, orders and cancellation survey responses"
   - "Manage orders and subscriptions"
6. Permissions can take up to 24 hours to work. Until then the server answers `503 BILLING_UNAVAILABLE`.

## 5. Notifications (Pub/Sub)

1. Google Cloud → Pub/Sub → Topics → Create topic `play-billing`.
2. On the topic → Permissions → Add principal `google-play-developer-notifications@system.gserviceaccount.com` with role "Pub/Sub Publisher".
3. Create a subscription on the topic: name `play-billing-api`, delivery type **Pull**, acknowledgement deadline 60 s, message retention 7 days.
4. On the subscription → Permissions → add the `remnas-play` service account with role "Pub/Sub Subscriber".
5. Play Console → Monetize with Play → Monetization setup → Real-time developer notifications: topic `projects/<project id>/topics/play-billing`. Notification content: "Subscriptions, voided purchases and all one-time products". Save, then "Send test notification".
6. The server value is the subscription, not the topic: `GOOGLE_PLAY_PUBSUB_SUBSCRIPTION=projects/<project id>/subscriptions/play-billing-api`.

## 6. Google sign-in in the Play build

Google signs the Play build with its own key, so Google sign-in needs that key's SHA-1.

1. Play Console → Test and release → App integrity → App signing: copy the "SHA-1 certificate fingerprint" of the app signing key.
2. Google Cloud → APIs and services → Credentials → Create credentials → OAuth client id → Android. Package `com.dong.remnas`, the SHA-1 from step 1. Use the same project as the web client id of the server.
3. Without this, email sign-in still works, and Google sign-in fails in the Play build.

## 7. Test a purchase

1. Install the app from the internal testing link on a phone signed in with a license tester.
2. Sign in, open Profile → See plans, buy the yearly plan.
3. Profile shows "Pro" and 30 scans. On the server: `pm2 logs remnas-api` shows `Play purchase of user … ACTIVE`.
4. Play Store → Payments and subscriptions → cancel. After the test period ends (minutes), Profile shows "Free" again.
