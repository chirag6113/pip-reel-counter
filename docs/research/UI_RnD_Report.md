# R&D Report — SocialLite vs BrainPal (Brainrot)

Date: 2026-12-08 · Device: Vivo V2152, Android 13, 720×1600
Method: APKs pulled from the phone with adb, static analysis (manifest, DEX strings,
assets, shader source), plus a live walkthrough of each onboarding on the phone
(188 screenshots in `screenshots/`). Tool: REA "reverse-engineer-anything" skill
(installed globally at `~/.claude/skills/reverse-engineer-anything`) + `rea` CLI 6.7.0.

| | SocialLite | BrainPal (com.brainrot.android) |
|---|---|---|
| Version | 3.0.9 (code 267) | 25.0.714 |
| Min / target SDK | 32 / 36 | 32 / 36 |
| APK size | 65 MB | 45 MB + 4.5 MB native |
| UI toolkit | Kotlin + Jetpack Compose (Material3) | Kotlin + Jetpack Compose + Navigation3 + Glance widgets |
| DI / data | Room, WorkManager | Hilt, Room, DataStore, Couchbase Lite, Retrofit, Gson |
| Payments | RevenueCat + Play Billing | RevenueCat + Play Billing + Razorpay |
| Analytics | Firebase, Facebook SDK, Appstack | Firebase (+Perf, Remote Config, FCM), Segment, Facebook |
| Fonts | DM Sans (4 weights) | Cabinet Grotesk, Potato Sans, Anton, Caveat, Instrument Sans, Archivo, Oswald |
| Visual effects | 1 AGSL shader, animated WebP, Compose animations | AGSL shaders, custom particle engine, 4 dotLottie, three.js 3D scene, 59 sound effects, 62 mascot images |

Neither app uses Flutter or React Native. Both are native Compose apps, so the effects
are reproducible in Compose.

---

## 1. SocialLite — what it is and how it works

**Product:** a "cleaner" wrapper around Instagram, YouTube, TikTok, X, Facebook, Snapchat,
LinkedIn and Reddit. You use the social sites *inside* SocialLite, and it hides Reels and
Shorts while keeping your normal feed and DMs.

**Mechanics (from manifest and assets):**
- **WebView wrappers with injected JavaScript.** `assets/instagram/*.js` filter feed API
  responses (ports of the authors' iOS injectors), hide Reels, add swipe page motion, post
  zoom, comments panel and story replies. `kid_*.js` adds a parental "kid mode".
- **Blocking stack:** `AppBlockerService` and `NativeReelsBlockerService` (Accessibility),
  `NotificationBlockerService` (notification listener), `WebBlockerVpnService` (local VPN),
  `BlockedAppActivity`, `TimerFocusLockActivity`, and uninstall protection.
- **Sleep mode:** wake alarms, boot receiver, full-screen intent, exact alarms.
- **Home-screen widgets** per platform (Instagram, YouTube, TikTok and others) + quick launch.
- `YouTubePlaybackService` gives background media playback.

**Onboarding flow (seen on the phone):** Splash with a phone mockup → "Where did you hear
about us" → "Who is this for" (myself / kids / kid code) → age → pick the apps → slider for
doomscroll hours (sketched clock hands follow the slider) → **"Your life in weeks" grid** →
red full-screen "44% of every waking hour" → "Here's the damage" count-up + tilted red
sticker → quotes from tech insiders → pain-point checklist → feature demo in a phone
mockup → goals (photo cards) → typewriter copy + shard animation → daily-limit sliders →
"Reduce scrolling by 100%" crossing-curves chart → sleep-mode time (sketched lamp) → pace
chart → "Starting today" badge modal → "Setting you up" progress ring with checklist →
summary card → **press-and-hold "Lock it in"** → social proof → Google / email sign-up wall.

**SocialLite UI language:** near-black background, cream (#F2EEE6-ish) primary pills, DM
Sans, generous whitespace, hand-drawn crosshatched illustrations, green brand "S" coin.
It is calm and premium, with few effects.

**SocialLite effects worth copying:**
1. **Life-in-weeks grid (AGSL shader).** Thousands of rounded cells drawn in one pass, with a
   bevel, a top light and a slowly moving glossy reflection (`sin(time*0.35)`). Regions
   (already lived / asleep / scrolling) get tinted in sequence. Full source:
   `analysis/sociallite_dex.txt`.
2. **Hold-to-commit.** A circular reveal grows from the button until it floods the screen
   and inverts it (black → cream). Text changes "Press and hold" → "Keep holding" → "Locked in".
3. **Count-up numbers and a "slap" sticker:** a tilted red label scales in with overshoot.
4. **Selection pop:** a selected icon scales to about 1.08×, unselected icons dim to about 35%.
5. Typewriter text reveal, exploding triangle shards, Bezier crossing curves drawn on screen,
   a fake "analysing" progress ring with checks ticking off.

---

## 2. BrainPal (Brainrot) — your target look

**Product:** counts how many Reels, Shorts and TikToks you watch (through Accessibility),
shows the count on a floating bubble and widgets, and locks Reels after a limit. It adds
gamification on top: streaks, duels with friends, "sealed guess", "reel recall" quiz,
weekly story share cards, NFC tag to unlock, and pace nudges.

**Feature modules (Kotlin packages):** `feature_reels_counter`, `floating_bubble`,
`feature_block_reels` (+`nfc`, `turnoff_gate`), `feature_d1_lock`, `feature_limit_streak`
(milestone, moment, reaction), `feature_duel` (battle stats), `feature_invite`,
`feature_sealed_guess`, `feature_reel_recall`, `feature_weekly_story`, `feature_nudges`,
`feature_pace_nudge`, `feature_widget` (Glance: counter, expanded, buddy), `feature_stats`,
`feature_home_v2`, `feature_onboarding/entry` + `money_story`, `feature_subscription`
(cancel survey, gift_v2, back-press offer, checkout-abandon reminder), and
`feature_permission_health`. The architecture is clean: data/domain/presentation layers,
Hilt, and use-cases.

**Onboarding flow (seen on the phone):** brain-mascot splash → "See your reels count" (phone
with a marquee-bulb border, dust halo, live counter, and a mascot that gets more "rotted") →
notification request → **phone explodes into particles → vortex → mascot rebuilt from hex
dots → de-pixelates to the full-colour mascot** inside orbiting dot rings ("Hi, I'm
BrainPal") → the mascot flies into the chat avatar → ~14 chat-bubble quiz questions →
**the dot ring grows with a count-up (139/day → 2,068/week → 1,09,500/year, amber turning
red)** → ring collapses to a ball → 300 dots rain into a grid vs. one grey "You" dot →
particles form the text **"1 month"** → **human head** → "you sleep less" (zzz in dots) →
the head crumbles → 10-year month-dot grid → crowd of dot-people → phone → reels icon →
**trophy assembles, cracks in two** → **₹ symbol** ("every scroll makes them money") →
… → paywall (dotLottie background + three.js "hammer" 3D offer scene in a WebView).

**BrainPal design system:**
- Background #0B0A09 (warm near-black). Primary accent: amber/peach gradient pill
  (#FFE3A8 → #FFB766), dark-brown label. Danger: coral red (#F0545A). Muted text in warm grey.
- Type: Cabinet Grotesk for display and buttons, Potato Sans for the wordmark, plus Anton,
  Oswald and Archivo for share posters and Caveat for handwritten notes.
- Mascot: a pink 3D-ish brain sticker with 62 WebP poses/states (standing 1–5, popup 0–4, onboarding steps).
- Chat UI: a round mascot avatar and a speech bubble with key words highlighted in amber.
- Options: dark rounded cards that stagger in. A selected card fills amber-brown with a check.
- **Sound design:** 59 OGG cues (tap, option_pick, countup_1..4, cost_tick, toll_crack,
  shatter, lock_shing, cheer_arrive/chime/resolve, paywall_unlock, hum_bed, cell_breath),
  each in normal and `_h` variants, played through SoundPool. Paired with haptics (`VibrationEffect`).

**BrainPal effects and how they are built:**

| Effect | How it's built (evidence) | How to rebuild it in Compose |
|---|---|---|
| Particle morph engine (phone → vortex → mascot / text / head / trophy / ₹) | One persistent particle field across screens. Each scene gives target points sampled from a shape. | `Canvas` + `withFrameNanos` loop; N particles with pos/vel; targets sampled from a `Path`, text (`TextMeasurer` → bitmap → alpha sampling) or image alpha; spring/ease toward target with per-particle delay and noise; `drawPoints` or `drawCircle` batches |
| Hex halftone dots (lock, mascot in dots) | **AGSL shader** `uniform shader content; cell; rad` samples content on a hex lattice and draws dots sized by alpha (source in `analysis/brainrot_dex.txt`) | `RuntimeShader` + `RenderEffect.createRuntimeShaderEffect` on `graphicsLayer`. Animate `cell` toward 0 to "de-pixelate" |
| Orbit dot rings | Concentric rings of dots, rotating at different speeds, that collapse into tight rings | Canvas, polar coordinates, `rememberInfiniteTransition` |
| Count-up with an accumulating ring | Number ticks up, each tick adds dots, colour lerps amber→red, tick sound per step | `Animatable` + `SoundPool` + `lerp(Color)` |
| Starfield twinkle background | Random small dots with sine alpha | Canvas, seeded random |
| Marquee-bulb phone border | Dotted rounded rect with a chasing brightness phase | `PathMeasure` sampling + phase offset |
| Typewriter with per-letter drop | Each char fades in and drops slightly; previous line dims and moves up | `AnnotatedString` per char + `animateFloatAsState`, or a custom `TextMeasurer` draw |
| Shared-element mascot → avatar | Mascot shrinks and flies to the chat avatar | `SharedTransitionLayout` / `Modifier.sharedElement` (Compose 1.7+) |
| Staggered option cards | Delay per index, fade and slide up | `AnimatedVisibility` + index × 40–60 ms delay |
| Confetti, paywall bg, sparkle | dotLottie files | `lottie-compose` (or dotLottie Android) |
| 3D hammer offer scene | three.js r128 scene with lights, inlined into an HTML asset in a WebView | WebView + local HTML, or Filament / SceneView natively |
| Blur / glow | `RenderEffect.createBlurEffect` present | `Modifier.blur()` / graphicsLayer renderEffect |

---

## 3. Skills you need for this kind of UI

There is **no ready-made Claude skill** for "Compose particle/AGSL UI" in your catalog (I
searched). What covers it:

1. **reverse-engineer-anything (REA)** — installed. Use it to keep digging: decompile
   specific screens (`inspect_android_method`) once JADX is set up (see "Next steps").
2. **frontend-design** — for the aesthetic direction (typography, palette, motion
   personality). It targets the web, but the design thinking carries over.
3. **design:design-system** — to turn the tokens above into a proper Compose theme.
4. **skill-creator** — recommended. Build your own `compose-particle-ui` skill from this
   report (particle engine recipe, AGSL hex shader, sound/haptic map, stagger timings), so
   every future screen keeps the same look.

**Engineering skill set (people and tech):** Kotlin + Jetpack Compose (Canvas,
graphicsLayer, Animatable, SharedTransitionLayout), **AGSL shaders** (Android 13+), a
custom particle system, Lottie/dotLottie, SoundPool + haptics, motion design (Figma/After
Effects → Lottie), and a 2D/3D mascot illustrator.

Recommended stack for your new app: Kotlin, Compose (BOM 2025+), Hilt, Room/DataStore,
Navigation3, Coil, lottie-compose, Glance widgets, RevenueCat, Firebase. Set minSdk 33 if
you want AGSL everywhere; otherwise use a Canvas fallback on API 32 and below.

---

## 4. Notes and limits
- Static analysis only covers strings and assets. Class names in SocialLite are obfuscated,
  so the screen-level code was not decompiled. JADX/apktool are not installed yet.
- I did not create accounts, grant notification permission or make purchases. SocialLite
  stopped at its sign-up wall, and BrainPal was explored up to just before its paywall.
- Both apps call sensitive APIs (Accessibility, VPN, usage stats, overlay). Your app will
  need the Play Store Accessibility and Prominent Disclosure declarations for the same features.
- Copy ideas and techniques, not assets. The mascot art, sounds, fonts you don't hold a
  licence for, and the copy belong to their owners.

## Files
- `apks/` — pulled APKs (base + splits) for both apps
- `screenshots/sociallite`, `screenshots/brainrot` — step-by-step frames (`*_sheet.jpg` = contact sheets)
- `analysis/*_dex.txt` — extracted AGSL shader sources + feature package maps
