# Ripple Garden — Production Launch Checklist

Everything needed in the repository for Google Play production is already created. Follow this exact map to fill in your personal details and publish.

---

## 1. Replace These Placeholders (Only 4 Values)

Search and replace these placeholders before pushing to GitHub:

| Placeholder | What to put | Files to update |
|---|---|---|
| `[YOUR_NAME_OR_STUDIO_NAME]` | Your developer/studio name shown on Google Play | `docs/privacy-policy.html` |
| `[YOUR_SUPPORT_EMAIL]` | Your support email address | `docs/privacy-policy.html`, `docs/index.html`, `play-store/store-listing.md`, `play-store/play-console-forms.md` |
| `[YOUR_GITHUB_USERNAME]` | Your GitHub username or org | `play-store/store-listing.md`, `play-store/play-console-forms.md` |
| `[YOUR_REPO_NAME]` | Your GitHub repository name | `play-store/store-listing.md`, `play-store/play-console-forms.md` |

---

## 2. Keep Source Private & Publish Your Privacy Policy URL

1. Keep this game repository **Private** on GitHub so your source code and build scripts are never exposed publicly.
2. Create a separate small **Public** repository containing only `docs/index.html` and `docs/privacy-policy.html` (or enable GitHub Pages on a private repo if you have GitHub Pro/Team).
3. Open **Pages Repo → Settings → Pages → Build and deployment → Source** and select **GitHub Actions** (or deploy from `/docs`) to publish:
   - **Landing Page:** `https://<username>.github.io/<pages-repo>/`
   - **Privacy Policy URL:** `https://<username>.github.io/<pages-repo>/privacy-policy.html`

---

## 3. Generate Signing Key & Configure GitHub Secrets

1. On your computer, run:
   ```bash
   bash scripts/generate-upload-keystore.sh
   ```
   *(Creates `my-upload-key.jks` with alias `upload` and `my-upload-key.jks.b64`; both are automatically ignored by `.gitignore`.)*
2. Go to **GitHub Repo → Settings → Secrets and variables → Actions → New repository secret** and add:
   - `KEYSTORE_BASE64` — paste the single-line contents of `my-upload-key.jks.b64`
   - `STORE_PASSWORD` — your keystore password
   - `KEY_PASSWORD` — your key password
   - `RELEASE_CERT_SHA256` *(recommended after first Play Console upload)* — paste the **SHA-256 certificate fingerprint** from **Play Console → Setup → App integrity → App signing key certificate** to pin release builds against re-signed clones.
3. Back up `my-upload-key.jks` safely (password manager / encrypted backup), then delete `my-upload-key.jks.b64`.
4. Run **GitHub Actions → Build Signed Play Store Bundle (AAB) → Run workflow** (or push a tag like `v1.0.0`) and download **RippleGarden-PlayStore-Bundle** (`RippleGarden-release.aab` + `mapping.txt`).

---

## 4. Upload to Google Play Console

Use the pre-built files in `play-store/`:

| Play Console Section | File to Use |
|---|---|
| **App Icon (512×512 PNG)** | `play-store/assets/icon-512x512.png` |
| **Feature Graphic (1024×500 PNG)** | `play-store/assets/feature-graphic-1024x500.png` |
| **Main Store Listing & Release Notes** | `play-store/store-listing.md` |
| **One-Time In-App Products (5 SKUs)** | `play-store/in-app-products.csv` |
| **Data Safety, IARC, Ads, App Access** | `play-store/play-console-forms.md` |
| **Release Bundle & Deobfuscation** | `RippleGarden-release.aab` + `mapping.txt` (from GitHub Actions) |
| **Phone & Tablet Screenshots** | Capture 4–8 screenshots from your phone/emulator showing Home, Puzzle Pond, Chapter Map, Free Pond, and Sound Sanctuary |

---

## 5. Final Verification Before Submitting Production

1. Upload `RippleGarden-release.aab` + `mapping.txt` to **Internal testing**.
2. Import or create all 5 products from `play-store/in-app-products.csv` and set each to **Active**.
3. Add your email under **Play Console → Settings → License testing**, install from the Internal Testing link, and verify live localized pricing, purchase unlock, and **Restore Purchases**.
4. Promote to **Closed testing** (12 testers for 14 days if required for personal accounts) or directly to **Production**.
