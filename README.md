# Pip — reel counter & blocker (Android)

Pip counts the Reels / Shorts you watch and helps you take your time back.
Kotlin + Jetpack Compose, min SDK 29, target SDK 36.

## What's built
- **Guilt-story onboarding** (17 beats): a persistent 1,800-dot particle field that morphs between shapes
  (phone, vortex, rings, count burst, "1.3 months" text, head, 10-year grid, ∞), a mascot drawn in code
  (Pip: bob, blink, moods, "rot"), typewriter chat questions, count-up reveals personalised from answers,
  daily-limit stepper and hold-to-commit with circular flood.
- **Feel layer**: 9 original soft sounds (synthesised by `tools/make_sounds.py`) + gentle haptics, throttled.
- **Reel counting**: `AccessibilityService` that detects short-video screens in Instagram, YouTube, TikTok,
  Facebook, Snapchat, Moj, Josh (known view-ids + generic right-rail fingerprint) and counts +1 per *new* short
  (signature = channel + caption + length, must be stable 400 ms). Tested on YouTube Shorts: 13/13 exact.
- **Prominent disclosure + enable flow**, live **Home** (ring, per-app, last reel, 7-day chart).

## Project map
| Path | What |
|---|---|
| `app/src/main/java/com/pip/app/onboarding/` | Story beats + components |
| `app/src/main/java/com/pip/app/particles/` | Particle engine + shape samplers |
| `app/src/main/java/com/pip/app/pip/` | Pip mascot |
| `app/src/main/java/com/pip/app/feel/` | Sound + haptics |
| `app/src/main/java/com/pip/app/counting/` | Reel detection service + local storage |
| `app/src/main/java/com/pip/app/home/` | Disclosure/enable + Home |
| `docs/research/` | Reference-app R&D (UI, code logic, monetisation) + screenshots |
| `docs/figma/` | Figma file notes + pending screen script |
| `tools/make_sounds.py` | Regenerates the sound effects |

## Build & run
```bash
./gradlew assembleDebug          # or assembleRelease (signed with the debug key, local testing only)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Then enable **Settings → Accessibility → Pip — reel counter**.

## Next up (to discuss)
Limit lock screen overlay · floating counter bubble · test Instagram/TikTok detection · paywall (RevenueCat + UPI Autopay) · streaks & widgets.

Figma design file: https://www.figma.com/design/a1YZ3x5R4I2hTJYic0LvaX
