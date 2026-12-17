# PickTune

A pure-native Android guitar tuner built with **Kotlin**, **Jetpack Compose**, `AudioRecord`, and `MediaPlayer`.

**Package / Application ID:** `com.thawshi.picktune`

---

## Features

- **Pure-Kotlin YIN Pitch Detection** (`44.1 kHz` mono float, `512`-sample hop):
  - Subharmonic / octave verification to prevent 2nd-harmonic octave-up jumps on acoustic bass strings (`E2`, `A2`, `D3`).
  - Missing-fundamental octave folding for mobile microphones with bass roll-off.
  - Two-threshold attack/sustain noise gate (`0.0065` wake / `0.0018` sustain) + confidence hysteresis to reject background speech while tracking quiet guitar sustain as you turn the tuning peg.
- **8 Tuning Presets**:
  - Standard (`E2 A2 D3 G3 B3 E4`)
  - Drop D (`D2 A2 D3 G3 B3 E4`)
  - Half-Step Down (`Eb2 Ab2 Db3 Gb3 Bb3 Eb4`)
  - D Standard (`D2 G2 C3 F3 A3 D4`)
  - Open G (`D2 G2 D3 G3 B3 D4`)
  - DADGAD (`D2 A2 D3 G3 A3 D4`)
  - Drop C (`C2 G2 C3 F3 A3 D4`)
  - Chromatic (`All 12 Notes`)
- **Clean Visual Guidance**:
  - Text-only pitch pointer (`Tune up ›`, `‹ Tune down`, `Hold steady...`, `In tune ✓`) with a vertical pitch ribbon and `950 ms` settled hold-progress ring.
  - Circular rotating peg-direction arrows showing the physical direction to turn each 3+3 tuning key.
  - Realistic 3+3 acoustic mahogany headstock UI with interactive peg buttons.
- **Real Acoustic Reference Audio & Confirmation Chime**:
  - Plays studio-recorded steel-string acoustic guitar samples when tapping any string peg button.
  - Plays a crisp `"Tlick"` confirmation chime once a string settles in tune.

---

## Build & Test

```powershell
# Run JVM unit tests (20 tests covering YIN DSP, speech filter, pitch mapping, smoother, and peg arrows)
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug

# Build signed Play Store App Bundle (requires keystore.properties in project root)
.\gradlew.bat bundleRelease
```

---

## Privacy & Permissions

PickTune requests `android.permission.RECORD_AUDIO` solely to analyze microphone audio locally on your device in real time. Audio is never recorded, stored, or transmitted off the device.

- Privacy Policy: [docs/privacy-policy.html](docs/privacy-policy.html)
- Support: [support@thawshi.com](mailto:support@thawshi.com)

---

## Attribution

- Acoustic steel-string reference samples (`app/src/main/res/raw/guitar_*.mp3`) are sourced from **FluidR3_GM** via `midi-js-soundfonts` (MIT License).
