# PickTune — Google Play Store Listing & CI/CD Setup

## Store Listing Fields

- **App Name:** `PickTune — Guitar Tuner`
- **Package Name:** `com.thawshi.picktune`
- **Default Language:** English (United States)
- **App or Game:** App
- **Free or Paid:** Free
- **Category:** Music & Audio
- **Email:** `support@thawshi.com`
- **Website:** `https://picktune.thawshi.com`
- **Privacy Policy URL:** `https://picktune.thawshi.com/privacy-policy.html` *(or `https://thawshi-srikanth.github.io/Picktune/privacy-policy.html`)*

### Short Description *(76 / 80 characters)*
```text
Fast, accurate acoustic & electric guitar tuner with real string samples.
```

### Full Description
```text
PickTune is a clean, fast, and studio-accurate guitar tuner built for acoustic and electric guitarists.

KEY FEATURES
• Real-Time YIN Pitch Detection: Tuned for guitar acoustics with subharmonic octave verification so bass strings (E2, A2, D3) never jump an octave up, plus quiet sustain tracking as you turn each tuning peg.
• Speech & Room Noise Rejection: Ignores casual talking around your guitar so the pointer stays locked on your strings.
• 8 Built-In Tunings:
  - Standard (E A D G B E)
  - Drop D (D A D G B E)
  - Half-Step Down (Eb Ab Db Gb Bb Eb)
  - D Standard (D G C F A D)
  - Open G (D G D G B D)
  - DADGAD
  - Drop C (C G C F A D)
  - Chromatic (All 12 Notes)
• Rotating Peg Direction Arrows: See at a glance which way to twist left-side or right-side tuning keys, with a smooth settle hold ring and crisp confirmation chime once in tune.
• Real Acoustic Reference Notes: Tap any string on the 3+3 mahogany headstock to hear real steel-string acoustic guitar reference audio.
• 100% Private & Offline: No ads, no analytics, and no internet connection required. Microphone audio is processed solely in memory on your device.
```

### Release Notes (`v1.0.0`)
```text
Initial release of PickTune with real-time guitar pitch detection, 8 tuning presets, rotating peg-turn guides, and real acoustic reference tones.
```

---

## App Content & Policy Declarations

- **App Access:** All functionality is available without special access.
- **Ads:** No, my app does not contain ads.
- **Content Rating (IARC):** Utility / Productivity / Other → No violence, gambling, or user-generated content (`Everyone`).
- **Target Audience:** 13–15, 16–17, and 18+ (Not primarily directed at children).
- **Data Safety:** Does your app collect or share any required user data types? **No**.
- **Microphone Permission (`RECORD_AUDIO`) Rationale (if requested):**
  > PickTune uses the microphone exclusively for real-time local pitch analysis while the user tunes their guitar. Audio is processed in RAM on-device and is never stored or transmitted.

---

## GitHub Actions Automated Play Store Publishing Setup

The workflows in `.github/workflows/` automate testing and Google Play uploads (`v*` tags or manual **Run workflow**).

### Required GitHub Repository Secrets
Add these 5 secrets under **Settings → Secrets and variables → Actions → New repository secret**:

1. `ANDROID_KEYSTORE_BASE64`: Base64-encoded contents of `picktune-upload.jks`
2. `ANDROID_KEYSTORE_PASSWORD`: Your keystore password
3. `ANDROID_KEY_ALIAS`: `picktune`
4. `ANDROID_KEY_PASSWORD`: Your key password
5. `PLAY_STORE_SERVICE_ACCOUNT_JSON`: Full JSON key for your Google Play service account

> **Note:** Google Play requires you to manually upload the **first** `.aab` release (`app/build/outputs/bundle/release/app-release.aab`) in Play Console before the Play Publishing API allows automated uploads from GitHub Actions.
