# Google Play Console Policy & Compliance Answers

Use these exact answers under **Monitor and improve → Policy and programmes → App content** in Google Play Console.

---

## 1. Privacy Policy
- **URL:** `https://cymach.github.io/ripple-garden-site/privacy-policy.html`
- *(Published from the public `CyMach/ripple-garden-site` GitHub Pages repository.)*

## 2. App Access
- **Selection:** `All or some functionality in my app is restricted`
- **Instructions for reviewers:** Provide a test Google account sign-in instruction noting that Ripple Garden uses standard Google Sign-In (Firebase Authentication) at launch solely to sync puzzle progress, streaks, preferences, and verified Google Play purchase history across devices.

## 3. Ads
- **Does your app contain ads?** → `No, my app does not contain ads`

## 4. Content Rating (IARC)
- **Email address:** `business.ripplegarden@gmail.com`
- **Category:** `Game`
- **Violence, Fear, Sexuality, Simulated Gambling, Language, Controlled Substances, Crude Humor:** `No` to all
- **Does the app natively allow users to interact or exchange content with other users?** → `No`
- **Does the app share the user's current physical location?** → `No`
- **Does the app allow users to purchase digital goods?** → `Yes` *(optional one-time in-app unlocks via Google Play Billing)*
- **Expected Rating:** Everyone (E / PEGI 3 / USK 0)

## 5. Target Audience & Content
- **Recommended target age groups:** Select `13–15`, `16–17`, `18 and over` *(unless you intentionally want to opt into the Families Policy program; selecting 13+ avoids extra Families self-certification while still being rated Everyone).*
- **Could your store listing unintentionally appeal to children?** → Answer honestly based on your chosen age group (`No` if targeting general puzzle/relaxation audience 13+, or opt into Designed for Families if targeting under-13).

## 6. News Apps / COVID-19 / Government / Financial Features / Health
- Select `No` / `My app does not contain any of these features` for each.

## 7. Data Safety Form
- **Does your app collect or share any of the required user data types?** → `Yes` *(collected for app functionality & account sync only — NOT shared with third parties or advertisers)*
  - **Personal info:** Name, Email address, User IDs (Firebase Auth UID) — *Purpose: App functionality, Account management* (encrypted in transit via HTTPS/TLS; used solely for Google Sign-In identity and cross-device sync).
  - **App activity / Purchase history:** In-app purchase history (verified product ID, order reference, price snapshot, timestamp) and in-game progress/settings — *Purpose: App functionality* (stored in per-user Cloud Firestore rules).
  - **Data deletion:** Explain that players can sign out or request account data deletion via `business.ripplegarden@gmail.com`.
- **Double-check:** Make sure you click **Save** and **Submit** on the Data Safety summary screen.

## 8. Advertising ID
- **Does your app use advertising ID?** → `No`

## 9. Closed Testing (Personal Developer Accounts Created After Nov 2023)
- Invite at least **12 testers** (friends/family/QA emails) to your Closed Testing track.
- Keep at least 12 testers opted in continuously for **14 days**.
- After 14 days, complete the **Apply for Production** questionnaire in Play Console.
