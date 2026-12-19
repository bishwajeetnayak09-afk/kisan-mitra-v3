# Kisan Mitra — Google Play Release Checklist

**Package (`applicationId`):** `com.bishwajeetnayak.kisanmitra`  
**Firebase Project:** `gen-lang-client-0673266982`  
**Firestore Database ID:** `ai-studio-android-krishise-148dbac0-7377-4862-8a1b-2b6f9c378239`  
**Storage Bucket:** `gen-lang-client-0673266982.firebasestorage.app`  
**Audience:** Adults **18+ only** — no in-app payments, no subscriptions, off-app orders only.

> Do **not** commit keystore passwords, `.env`, or production secrets. Fill in Play Console / Firebase values directly in those consoles (no invented placeholders).

---

## 1. Play App Signing & `google-services.json`

- [ ] Upload your first signed release AAB (built using `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) to a Google Play Internal Testing track to activate **Play App Signing**.
- [ ] In **Google Play Console → Setup → App Integrity → App signing**, copy:
  - Play App Signing **SHA-1** fingerprint
  - Play App Signing **SHA-256** fingerprint
  - (Also keep your **Upload key** SHA-1 / SHA-256 if testing signed APKs locally.)
- [ ] In **Firebase Console → Project Settings → Your apps → `com.bishwajeetnayak.kisanmitra`**, add both Play App Signing SHA-1 and SHA-256 (required for Google Sign-In via Credential Manager and App Check Play Integrity).
- [ ] Download the refreshed `google-services.json` from Firebase Console and replace `app/google-services.json`.
- [ ] Rebuild and test Google Sign-In on a build installed **from Google Play Internal Testing** (not just debug).

---

## 2. Firebase Project Cleanup, Rules, App Check & API Keys

- [ ] **Remove unrelated apps** from Firebase project `gen-lang-client-0673266982` once verified unused by any other live project:
  - `com.aistudio.kisanmitra.rkmvxp` (Android)
  - `com.aistudio.nemesisarena.vqrtxk` (Android)
  - `ais-applet-c7868cbc-0e1d-42e8-baf9-34aa21285715` (Web)
  - Keep **only** `com.bishwajeetnayak.kisanmitra` for Kisan Mitra production.
- [ ] **Restrict API keys** in Google Cloud Console (`APIs & Services → Credentials`):
  - Restrict the Firebase Android API key to package `com.bishwajeetnayak.kisanmitra` + your Play App Signing and Upload key SHA-1 fingerprints, and limit allowed APIs to only the Firebase services this app uses.
  - Ensure `DATA_GOV_MANDI_API_KEY` (if enabled in `.env` during release build) is a **free, rate-limited, restricted** key — it is embedded in the APK via `BuildConfig`. Leave it blank to keep live mandi prices hidden.
- [x] **Verify Gemini model ID**: confirmed `GEMINI_MODEL_NAME` (`"gemini-3.8-flash"`) in `app/src/main/java/com/example/data/KisanAiRepository.kt` is supported on Firebase AI Logic (`https://firebase.google.com/docs/ai-logic/models`).
- [x] **Deploy updated Firestore rules** to database `ai-studio-android-krishise-148dbac0-7377-4862-8a1b-2b6f9c378239` (deployed via `deploy_firebase` on 2026-12-19):
  ```bash
  firebase deploy --only firestore:rules
  ```
- [ ] **Firebase Storage plan check**: confirm whether your Firebase project plan supports Cloud Storage (`listing_photos/{uid}/` upload & folder deletion). Upgrade to Blaze only if required by Firebase Storage, and verify Storage rules restrict writes/deletes to the owning `uid`.
- [ ] **App Check (Play Integrity)**:
  - In **Firebase Console → App Check → Apps → `com.bishwajeetnayak.kisanmitra`**, register **Play Integrity** and link your Google Cloud project / SHA-256 fingerprint.
  - Verify the release build installs `PlayIntegrityAppCheckProviderFactory` (debug provider is strictly `debugImplementation` under `BuildConfig.DEBUG`).
  - Test AI Advisor and Firestore calls on a Play Internal Testing build **before** flipping App Check enforcement on.

---

## 3. Google Play Data Safety Form Answers (Based on Actual Code)

No third-party analytics SDK, no advertising SDK, no crash-reporting SDK, and no financial/payment processing SDK are included in this app.

| Data Category | Play Data Type | Collected? | Shared with 3rd Parties? | Purpose | Optional / Required | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| **Personal info** | Name | Yes | Only with counterparty on orders | App functionality, Account management | Required | From Google Sign-In / profile; anonymized to `"Deleted user"` on account deletion |
| **Personal info** | Email address | Yes | No | Account management (Firebase Auth) | Required | Used for Google Sign-In and deletion verification |
| **Personal info** | User IDs | Yes | Only on listings/orders/ratings | App functionality, Fraud prevention, Security | Required | Firebase Auth UID |
| **Personal info** | Phone number | Yes (optional) | Counterparty on **accepted** orders only | App functionality | Optional | Stored on profile; never broadcast on public listings |
| **Personal info** | Address / Approximate location | Yes | Listing/demand district & state; buyer delivery location to farmer on order | App functionality | Required (state/district), Optional (delivery location) | No GPS background tracking |
| **Personal info** | Age confirmation (18+) | Yes | No | Compliance / Account management | Required | Stores `ageYears` + `isAdultConfirmed` only — **full date of birth (`dobIso`) is NOT stored** |
| **Photos and videos** | Photos | Yes (optional) | Publicly visible on listings / sent to Gemini for disease scan | App functionality | Optional | Crop listing photos (`listing_photos/{uid}/`) and user-selected disease scan photos |
| **Messages / User content** | Order notes, buyer demands, grievance tickets, AI prompts & AI reports | Yes | Counterparty (order notes/demands); developer (grievance tickets & `ai_reports`) | App functionality, Fraud prevention, Support | Optional / feature-triggered | AI prompts/images processed via Firebase AI Logic (Gemini) |
| **Financial info** | Payment info / Purchase history | **No** | No | — | — | App has **no in-app payments** or subscriptions; off-app orders only |
| **App activity / Analytics** | Analytics / Ad IDs / Diagnostics SDK | **No** | No | — | — | No analytics or ads SDK present |

- [ ] Mark **Data is encrypted in transit** = **Yes** (HTTPS / TLS for Firebase & `data.gov.in`).
- [ ] Mark **Users can request that their data be deleted** = **Yes**, and provide the delete-account URL below.
- [ ] Confirm `users/{uid}/ai_reports`, `consent_records`, `grievances`, `saved_schemes`, `blocked_users`, and `ratings` are accounted for accurately when reviewing your answers in Play Console.

---

## 4. Content Rating, Target Audience & Generative AI Disclosure

- [ ] **Content Rating (IARC questionnaire)**: complete honestly (user-generated marketplace listings, optional off-app farmer-buyer contact, AI crop advice, no gambling/violence/purchases).
- [ ] **Target Audience & Content**: select **18 and over only** (strictly no children/minors). Confirm your store listing copy, screenshots, and icon do not appeal to children.
- [ ] **Generative AI Disclosure / Policy**:
  - Disclose that the **AI Advisor** uses generative AI (Firebase AI Logic / Gemini) for crop chat, disease image screening, and harvest planning.
  - Note built-in safeguards: every AI result (chat, disease, harvest) includes a **"Report this response"** button saving `{userId, feature, reason, timestamp}` to `users/{uid}/ai_reports`.
  - Note safety prompt rules: disease screening never outputs pesticide doses or mixing quantities; chemical mentions name the active-ingredient class only and instruct users to follow the product label and confirm with a local agriculture officer or KVK.
  - Keep the disclaimer banner visible on AI outputs.
- [ ] **Reviewer Access / App Access Instructions** (paste & adapt in Play Console → App content → App access):
  > Kisan Mitra requires **Google Sign-In** (Credential Manager) and a **self-declared 18+ age gate** on first launch. Select a date of birth making the account 18 or older to proceed past onboarding. No special reviewer credentials or paid subscriptions are needed — the app is completely free with **no in-app payments** and **no checkout processing** (farmers and buyers coordinate payment and delivery directly off-app). Users can choose either **Farmer** (creates crop listings) or **Buyer** (posts buyer demands and sends order requests).

---

## 5. Legal URLs, GitHub Pages & Final Content Verification

- [ ] Push the latest `docs/` changes to GitHub (`https://github.com/bishwajeetnayak09-afk/kisan-mitra-v3`) and confirm GitHub Pages is deployed and returning HTTP 200:
  - Privacy Policy: `https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/privacy-policy.html`
  - Account & Data Deletion: `https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/delete-account.html`
- [ ] Open both live URLs on a mobile browser and verify they match the app behavior:
  - Self-declared 18+ (`ageYears` + `isAdultConfirmed`; no `dobIso` stored)
  - No analytics/diagnostic consent toggles or SDKs
  - Grievance tickets reviewed manually (no 24-hour SLA promise), with pre-filled `mailto:bishwajeetnayak09@gmail.com` action
  - Data export JSON includes profile, consent records, saved schemes (title/category), listings, buyer demands, own order fields, grievance tickets, and shareable file export
  - Account deletion removes `listing_photos/{uid}/`, `users/{uid}/ai_reports`, and anonymizes order history
- [ ] Paste the live **Privacy Policy URL** into **Play Console → App content → Privacy policy**.
- [ ] Paste the live **Delete Account URL** into **Play Console → App content → Data safety → Account deletion**.
- [ ] **Government schemes verification**: 9 schemes in `SchemesAndMandiCatalog` remain `isSourceVerified = false` under **"Unverified — check official portal"**. Search check on 2026-12-19: `pm_kisan`, `pmfby`, `kcc_interest_subvention`, and `pmksy_drip` match official `.gov.in` results; `pkvy_organic` lists `₹31,500–₹50,000/ha` but standard PKVY is `₹31,500/ha` over 3 years (confirm before editing); the 4 state schemes (`odisha_cm_kisan`, `punjab_pani_bachao`, `ka_raitha_siri`, `gj_ikhedut`) match secondary summaries but need their official `.gov.in` portals opened directly before marking `isSourceVerified = true`.
- [ ] **Native-speaker translation review**: All `phase4` strings (including report-AI, trust & safety, order alerts/notification permission, blocking/rating, and unverified-scheme labels) are now translated in Hindi, Marathi, Punjabi, Gujarati, Odia, Bengali, Tamil, Telugu, and Kannada with all `TODO(i18n)` markers removed. Have a native speaker for each language review the phrasing before Play Store release (especially legal/DPDP, safety, and notification permission text).
- [ ] **Deterministic order ID trade-off**: `orders/{buyerId}_{listingId}` enforces at most one order document per buyer per listing, which prevents duplicate spam requests but also blocks re-ordering the same listing after `rejected`/`cancelled`/`delivered`. Decide before scaling whether to keep this rule or add a Cloud Function / open-order lock document later.
