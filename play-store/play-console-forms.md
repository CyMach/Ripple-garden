# Google Play Console Policy & Compliance Answers

Use these exact answers under **Monitor and improve → Policy and programmes → App content** in Google Play Console.

---

## 1. Privacy Policy
- **URL:** `https://[YOUR_GITHUB_USERNAME].github.io/[YOUR_REPO_NAME]/privacy-policy.html`
- *(Auto-published from `/docs/privacy-policy.html` once GitHub Pages is enabled.)*

## 2. App Access
- **Selection:** `All functionality in my app is available without any access restrictions`
- *(No login or special credentials are required to test the app.)*

## 3. Ads
- **Does your app contain ads?** → `No, my app does not contain ads`

## 4. Content Rating (IARC)
- **Email address:** `[YOUR_SUPPORT_EMAIL]`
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
- **Does your app collect or share any of the required user data types?** → `No`
  - *Why:* Ripple Garden stores puzzle progress, streaks, and settings locally on-device via Jetpack DataStore and includes no analytics, crash, or ad SDKs. Payment transactions for optional one-time unlocks are handled exclusively by Google Play Billing (Google's own platform service, which Google excludes from third-party developer data collection declarations when you don't transmit purchase data to your own server).
- **Double-check:** Make sure you click **Save** and **Submit** on the Data Safety summary screen.

## 8. Advertising ID
- **Does your app use advertising ID?** → `No`

## 9. Closed Testing (Personal Developer Accounts Created After Nov 2023)
- Invite at least **12 testers** (friends/family/QA emails) to your Closed Testing track.
- Keep at least 12 testers opted in continuously for **14 days**.
- After 14 days, complete the **Apply for Production** questionnaire in Play Console.
