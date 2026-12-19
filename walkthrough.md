# Kisan Mitra — Architecture & Compliance Overview

Kisan Mitra is a **18+ only** farm-to-market Android application (`com.bishwajeetnayak.kisanmitra`) with **no in-app payments, no subscriptions, and no minor/guardian accounts**.

## Core Capabilities

- **Google Sign-In & Role Onboarding:** Users authenticate via Jetpack Credential Manager + Google Sign-In as either a **Farmer** or **Buyer/Wholesaler**.
- **Self-Declared 18+ Gate:** Users enter their date of birth client-side to confirm they are 18+. Full DOB (`dobIso`) is **not** stored in Firestore or exported JSON—only `ageYears`, `isAdultConfirmed = true`, and `consentStatus = "self_declared_adult"`. Users under 18 are blocked from registering.
- **Direct Off-App Marketplace:** Farmers (role-enforced server-side) create crop listings with optional photos in Firebase Storage (`listing_photos/{uid}/`). Buyers (role-enforced server-side) post wholesale demands and send order requests using deterministic order IDs (`{buyerId}_{listingId}`), with server-side `totalAmount == quantityKg * pricePerKg` checks. All payment happens directly outside the app.
- **AI Advisor (Firebase AI Logic):** Crop disease diagnosis, harvest/price planning, and Kisan chat use a centralized Gemini model constant via Firebase AI Logic with App Check. Disease prompts prohibit pesticide doses/mixing quantities (active-ingredient class only, follow product label, confirm with a local agriculture officer/KVK). Every AI response includes a **Report this response** button storing reports in `users/{uid}/ai_reports`.
- **Schemes Directory:** Clearly displays a non-government disclaimer and separates source-verified schemes from unverified schemes (labeled **Unverified — check official portal**).
- **Daily Mandi Prices (Optional):** Uses `data.gov.in` AGMARKNET via OkHttp when `DATA_GOV_MANDI_API_KEY` is provided in `.env`; stays hidden when blank or missing dated quotes.
- **Trust, Safety & DPDP Rights:** Post-delivery farmer ratings, content/user reporting, user blocking, **Export My Personal Data** (shareable JSON covering profile, listings, demands, own order fields, saved schemes, and grievances), **manual-review Grievance tickets** with a pre-filled `mailto:` action, and **full account deletion** (including recursive `listing_photos/{uid}/` Storage cleanup with partial-failure reporting).

## Verification

- **Firestore Security Rules (`firestore.test.js`):** Tested against the local Firestore Emulator (`127.0.0.1:8085`) covering unauthenticated denial, 18+ self-declaration and `dobIso` prohibition, append-only `consent_records` (with documented owner deletion exception), role-gated `listings`/`buyer_demands`/`orders` creation, deterministic `{buyerId}_{listingId}` duplicate order blocking, AI reports, grievances, ratings, and blocks.
- **JVM Unit Tests:** Verify release blockers, App Check / AI error localization, compliance rules, order limits, privacy/export logic, phone sharing gating, and i18n completeness.
- **No Analytics or Ad SDKs:** Zero third-party analytics, crash/session replay, or advertising trackers are bundled.
