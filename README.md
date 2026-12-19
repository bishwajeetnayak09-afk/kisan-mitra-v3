# Kisan Mitra

Kisan Mitra is a farm-to-market Android app (Kotlin, Jetpack Compose, Material 3) connecting **18+ farmers and wholesale/direct buyers** across India, backed by Firebase Auth (Google Sign-In), Cloud Firestore, Cloud Storage, Firebase App Check, and Firebase AI Logic (Gemini).

- **Package / applicationId:** `com.bishwajeetnayak.kisanmitra`
- **Age requirement:** Strictly **18+ only** (self-declared; full date of birth is **not** stored—only `ageYears` and `isAdultConfirmed`).
- **Payments:** **No in-app payments, checkout, or subscriptions.** Order requests record intent only; payment happens directly between buyer and farmer outside the app.
- **Privacy & deletion pages:** Hosted via `docs/` (`privacy-policy.html`, `delete-account.html`) on GitHub Pages.

## Prerequisites

- Android Studio (with JDK 11+ / SDK 36)
- Node.js + Firebase CLI (`firebase-tools`) for running Firestore rules emulator tests
- A Firebase project configured with:
  - Google Sign-In (Authentication)
  - Cloud Firestore (database ID matching `firebase.json` / `firebase_applet_config.xml`)
  - Cloud Storage (for optional crop photos; note Blaze plan requirement)
  - Firebase AI Logic (Gemini)
  - App Check (Play Integrity for release; debug provider for debug builds)

## Local Setup

1. Clone this repository and open it in Android Studio.
2. Place your Firebase `app/google-services.json` matching `com.bishwajeetnayak.kisanmitra`.
3. Create a `.env` file in the repository root (see `.env.example`):

   ```dotenv
   DATA_GOV_MANDI_API_KEY=your_data_gov_in_key_here
   ```

   > **Important API key note:** `DATA_GOV_MANDI_API_KEY` is compiled into the APK via `BuildConfig`. Use **only** a free, rate-limited, restricted `data.gov.in` AGMARKNET key. Do **not** place paid or unrestricted keys in `.env`. When blank, the Daily Mandi Prices card stays hidden in the app.

4. Add your debug SHA-1 and SHA-256 fingerprints in Firebase Console so Google Sign-In works in debug builds.

## Running Tests

### Android Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

### Firestore Security Rules Emulator Tests

```bash
firebase emulators:exec --only firestore --project demo-no-project \
  "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"
```

## Deploying Firestore Rules

```bash
firebase deploy --only firestore:rules
```

> Make sure `firebase.json` points to the same Firestore database ID as `app/src/main/res/values/firebase_applet_config.xml`.

## Release Build

Signing is configured via environment variables in `app/build.gradle.kts` (do not commit your keystore or passwords):

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

./gradlew :app:bundleRelease
```

For Play Store submission steps (Play App Signing fingerprints, Firebase app cleanup, API key restrictions, Data Safety answers, content rating, Generative AI disclosure, and GitHub Pages verification), see [`docs/PLAY_RELEASE_CHECKLIST.md`](docs/PLAY_RELEASE_CHECKLIST.md).
