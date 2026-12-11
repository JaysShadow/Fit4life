# Fit & Focus — 30-day challenge

A private 30-day fitness challenge app for Sushy, with Jay cheering her on.

- Daily checklist: 10,000 steps, 300 squats, gym (Mon–Sat)
- Rewards: ₹600 per full day, bonuses at 15/20/25/30 days, ₹100 hat-tricks (max ₹31,000), paid only after 15 full days
- Grand prize: iPhone for 28 full days including a 21-day streak
- Brand rewards: Nykaa ₹5,000 voucher (5,00,000 steps), la Vie en Rose $200 gift (11,000 squats)
- Swipeable charts, calendar, celebrations, and a cheer wall with reactions and messages

## Layout

| Path | What it is |
|---|---|
| `web/` | The app itself (HTML/CSS/JS, fonts, iPhone photo). Opens in any browser too. |
| `web/config.js` | Sync settings. Empty = saved on the phone only. |
| `android/` | Android wrapper that turns `web/` into an APK. |
| `supabase/schema.sql` | Database setup for shared sync. |

## On iPhone (Jay)

The APK is Android-only. On iPhone, use the same app as a web app:

1. Pages serves the `gh-pages` branch (Settings → Pages → Deploy from a branch → gh-pages / root).
2. Every push to `main` publishes `web/` to `https://jaysshadow.github.io/fit4life/`.
3. Open that link in **Safari → Share → Add to Home Screen**. It opens full-screen with its own icon.

Turn on shared sync (below) so the iPhone and her Android phone see the same progress and cheer wall.

## Turn on shared sync (Sushy ↔ Jay)

1. Create a free project at supabase.com.
2. Open **SQL Editor**, paste `supabase/schema.sql`, run it.
3. In **Project Settings → API**, copy the Project URL and the anon / publishable key.
4. Paste them into `web/config.js`, commit, and rebuild the APK (below). Install the new APK over the old one on both phones; progress already saved on a phone is uploaded on first sync.

The anon key ships inside the app, so anyone with the APK can read and write this one table. Don't share the APK beyond the two of you.

## Build the APK

**GitHub (no setup):** every push to `main` runs *Actions → Build APK*; download the APK from the run's artifacts.
For updates that install over the existing app, add two repository secrets once:
`FF_KEYSTORE_BASE64` (`base64 -w0 fitfocus-release.jks`) and `FF_KEYSTORE_PASSWORD`.
Without them the build is signed with a throwaway debug key, and Android will refuse to install it over a build signed with the release key.

**Locally:** Android SDK + JDK 17, then
```bash
cd android
FF_KEYSTORE=/path/fitfocus-release.jks FF_KEYSTORE_PASSWORD=... FF_KEY_PASSWORD=... ./gradlew assembleRelease
```

## Credits

iPhone photo: Padgriffin, CC BY 4.0, via Wikimedia Commons.

## Alerts

- iPhone (web app, iOS 16.4+): open the app from the Home Screen, tap the bell, allow notifications.
  Alerts are sent by the `notify` Supabase Edge Function (`supabase/functions/notify`), which a
  database trigger (`supabase/alerts.sql`) calls whenever a win, message or reaction is added.
- Rules: full day = 10K steps + 300 squats; gym is logged in 0.5-hour steps; iPhone = 21-day streak + 50 gym hours.
- Android (APK): the app asks for notification permission after unlocking, then checks for new
  updates in the background about every 15 minutes (Android may delay this to save battery).
- Setup: run `supabase/lock.sql`, then deploy `notify` with secrets `VAPID_PUBLIC`, `VAPID_PRIVATE`,
  `VAPID_SUBJECT`, `HOOK_SECRET` (verify JWT off), then run `alerts.sql` with the same hook secret.
  Put the VAPID public key in `web/config.js` as `vapidPublic`. Never commit the private key.
