# Code, Logic and Revenue Teardown: BrainPal and SocialLite

Date: 2026-12-08 · Method: JADX 1.5.7 decompile of the APKs pulled from your phone
(`decompiled/`), plus the REA skill. Both apps are R8-obfuscated, so many classes have
short names (for example `lk/d0.java`). Feature packages, API routes, string keys and
product IDs survive obfuscation, and those are the evidence below.

---

## 1. BrainPal (com.brainrot.android): how it works

### 1.1 Reel counting (the core engine)
- **AccessibilityService** (`services/ReelsAccessibilityService`, logic in `ai/j1.java`,
  `am/d0.java`) gets window and scroll events from Instagram, YouTube, TikTok
  (`com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`, TikTok Go), Snapchat,
  Facebook and Instagram Lite.
- **Layout-fingerprint detection** works like this:
  1. Walk the whole on-screen node tree breadth-first.
  2. Bucket every node by its x-centre and y-centre, recording its bounds, text,
     content-description, view-id, class, and whether it is visible or selected.
  3. Match a "ShortMatch" signature. The main sign is a vertical column of action buttons
     on the right edge (like, comment, share) covering about 75% of the expected slots.
     Hard IDs help too, for example `com.google.android.youtube:id/reel_recycler`.
  4. Ignore false positives such as an open comments sheet (`app_engagement_panel`,
     `design_bottom_sheet`) or the mini-player (`watch_panel_scrim`).
  5. Count +1 when the matched reel's identity changes after a scroll.
- **Fallback counter** (`feature_fallback_counter/FallbackReelsCounterService`): used when
  Accessibility is killed. It estimates from usage stats (`PACKAGE_USAGE_STATS`).
- **Storage and sync:** Room plus Couchbase Lite locally, synced to the backend
  (`/stats/api/v1/user/scroll/update`, `unsynced_reels`). Per-hour and per-app splits are
  stored (`hourly_reels_split`, `daily_reels_app_split`, `reels_in_bed`).
- **Permission health** (`feature_permission_health` + worker + boot receiver): detects when
  the OEM kills the service and pushes `brainrot://missing_permissions`. This matters a lot
  on Xiaomi/Vivo/Oppo, which is why they ship Xiaomi-specific tutorial videos.

### 1.2 Limiting and blocking
- **Daily reel limit** (`plan_reels_per_day`, `br_daily_reel_limit`). When it is reached,
  `BlockReelsOverlayActivity` covers the reel feed (the overlay uses `SYSTEM_ALERT_WINDOW`).
- **Turn-off gate** (`feature_block_reels/turnoff_gate`): adds friction when you try to
  disable blocking. Pause before reels (`pause_before_reels`).
- **NFC unlock** (`feature_block_reels/nfc`): tap a physical NFC tag to unlock. The friction
  is the point.
- **D1 lock** (`feature_d1_lock`): a day-one lock schedule with alarms and its own
  locks screen.
- **Challenge to unlock** (`auto_unlock_reels_after_challenge_override`), temporary
  allowance (`reels_allowed_count`, `reels_allowed_valid_for_millis`).
- **Floating bubble** (`floating_bubble/ReelsCounterFloatingService`): a live counter shown
  over Instagram and the other apps.

### 1.3 Engagement and retention features
| Module | What it does |
|---|---|
| `feature_limit_streak` | Streaks for staying under the limit, with milestone, moment and reaction screens |
| `feature_duel` + `/stats/api/v1/duel/*` | 1-v-1 "who scrolled less" duels with friends, battle stats |
| `feature_invite` + `/invite/*` | Invite links, friends list, votes, friend reactions (`/friend/reaction`) |
| `feature_sealed_guess` | Guess your reel count, then it is revealed later (sparkle Lottie + push) |
| `feature_reel_recall` | Overlay quiz: "what were the last reels you watched?" (shows how little you remember) |
| `feature_weekly_story` | Shareable weekly wrap card (poster fonts Anton/Oswald/Archivo) |
| `feature_nudges` / `feature_pace_nudge` | Push and in-app nudges when you are ahead of your normal pace (`reels_yesterday_same_hour`) |
| `feature_widget` (Glance) | Counter widget, expanded widget, "buddy" mascot widget |
| `RatingPromptOverlayActivity` | In-app rating ask at a happy moment |
| `deeplinks` | `brainrot://daily_wrap`, `/gift`, `/home`, `/trial_ending`, `/subscription_status`, `/finish_setup`, `/missing_permissions` |

### 1.4 Backend
REST API with Retrofit + Gson. Auth is Google sign-in with refresh tokens and an FCM
token. Routes: `/auth/*` (including `/auth/experiment/enroll` for A/B tests),
`/stats/api/v1/*` (user config, scroll update, restore, duel), `/invite/*`, `/payments/*`
and `/send_feedback/logs`. Firebase Remote Config acts as a kill-switch and feature-flag
layer (`*_ENABLED_V1` flags). Analytics go to Segment, Firebase and the Facebook SDK
(ad attribution).

---

## 2. BrainPal: how it makes money

### 2.1 Price catalogue (from `lk/d0.java`)
| Product ID | Plan |
|---|---|
| `monthly-99` | ₹99 / month |
| `monthly-125` | ₹125 / month (price test) |
| `yearly-299` | ₹299 / year ("yearly_offer", discounted) |
| `yearly-999` | ₹999 / year (anchor price) |
| `yearly-999-trial` | ₹999 / year with free trial |
| `yearly-free-trial`, `monthly-free-trial` | trial variants |
| `welcome_offer`, `welcome_offer_349` | ₹349 welcome offer with an expiry timer |
| `gift_offer_10`, `gift_offer_40`, `last_spin_offer` | discount tiers revealed by a **spin-the-wheel / gift** mechanic ("Gift70Offer", up to 70% off) |
| `brainpal_upfront_v1`, `brainpal_upfront_offer_v1` | upfront-pay catalogue (pay now, no trial) |

RevenueCat offerings are picked by placement (`BASE` → `DEFAULT` → current), so they can
change pricing remotely without an app update. The annual package is always the hero.

### 2.2 Two payment rails
- `BrainPalPaymentMethod { PLAY_STORE, RAZORPAY }`: **if the currency is INR, use Razorpay.**
  This avoids Google's 15–30% fee for Indian users and enables **UPI autopay mandates**
  (`mandate_state`, `provider_upi_intent_url`, `verified_trial_amount`). A small
  verification charge sets up the mandate, then auto-debit happens at trial end.
- **Meta web checkout** (`/payments/brainpal/meta-checkout`): users from Facebook/Instagram
  ads can pay on the web. Purchases are then claimed in-app (`/payments/claim`,
  `/payments/restore-device`).
- One-time orders are also supported (`/payments/one_time_orders/*`), probably lifetime
  passes or gifts.

### 2.3 Conversion tactics (in code)
1. **Long emotional onboarding** before the paywall: about 14 questions, then the "cost"
   reveal. A **"money story"** asks your salary bucket (`INR_25K`, `INR_50K`, `INR_1L`,
   `INR_2L_PLUS`) and turns your scroll hours into rupees lost.
2. **Free trial with UPI/Play auto-renew.** `TrialReminderWorker` sends a reminder (about
   3 days in: `259200000` ms) and links to `brainrot://subscription_status`.
3. **Anti-cancel** (`AntiCancelReminderWorker`): before the charge it pushes "you blocked X
   reels this trial" (`reels_this_trial`, `blocks_this_trial`) as a final nudge.
4. **Exit offers:** a back-press offer with an expiry notification
   (`BackPressOfferExpiryNotificationReceiver`), a checkout-abandon reminder
   (`CheckoutAbandonReminderReceiver`), and an offer-expiry push (`OfferExpiryPushReceiver`).
5. **Gift / spin wheel** discount reveal (10% / 40% / 70%) and a time-limited welcome offer.
6. **Cancel survey** (`subscription/presentation/cancel_survey`) to save the user or learn why.
7. **Save-Pro push** (`SaveProPushWorker`): asks free users to sign in so Pro is "saved".
8. Post-setup gift paywall (`post_setup/gift_v2`) right after permissions are granted,
   when motivation is highest.

---

## 3. SocialLite: how it works and makes money

**How it works:** WebView wrappers (`com.sociallite.android.webview`) load the mobile web
versions of Instagram, YouTube (`m.youtube.com`), X, Reddit, Snapchat web and LinkedIn.
Injected JavaScript files filter the feed API responses, hide Reels/Shorts/Explore, and
add native-feeling swipe motion. Blocking uses Accessibility (`AppBlockerService`,
`NativeReelsBlockerService`) to redirect you from the native app into the clean wrapper.
It also has a local VPN web blocker, a notification blocker and a sleep mode with alarms.
A kid mode adds parent schedules (`parent_weekly_schedule`). The backend is **Supabase**
edge functions (`/functions/v1/sync-batch`).

**Money:** freemium with RevenueCat. Free users get the core wrapper. Pro adds limits,
the blocker, kid controls and other extras (`pro_defaults_enforced`, `cta_pro`,
`monthly_upsell`, `paywall_discount`). Early users were given lifetime Pro
(`grant-lifetime-pro`, `lifetimeProGiftAnnouncedUser`) to collect reviews and word of mouth.
It requires an account (Google or email) before the paywall. Attribution comes from the
Facebook SDK and Appstack, which suggests paid Meta ads.

---

## 4. What to build (your app)

**Core (v1):**
1. Accessibility layout-fingerprint counter for IG Reels, YT Shorts, TikTok, FB Reels and
   Snap Spotlight, with a fallback usage-stats estimate.
2. Floating counter bubble + home-screen widgets.
3. Daily limit → full-screen lock overlay with friction (wait timer / breathing / challenge)
   and a strict mode.
4. Permission-health monitor with OEM-specific guides (Vivo, Xiaomi, Oppo, Samsung).
5. Stats: today, hourly, per-app, week, a "cost" in hours and rupees, streaks.
6. Mascot-led onboarding with the cost reveal (particles) and an emotional story.

**Growth (v1.1):** friends + duels, weekly wrap share card, sealed guess, reel recall
quiz, rating prompt.

**Monetisation (recommended to copy):**
- India: Razorpay UPI autopay trial (₹1–₹5 verification) + Play Billing elsewhere.
- Plans: ₹99/mo, **₹999/yr anchor shown as "₹83/mo"**, ₹299–₹349 intro offer; a 3- or
  7-day trial on yearly.
- Trial reminder (required by Play policy for trials), anti-cancel value recap, exit offer
  on back-press, abandoned-checkout push, win-back offer.
- RevenueCat for entitlements and remote paywall experiments, and Remote Config flags for
  every growth lever.

**Policy risks to plan for:** Google Play's Accessibility API policy (you must declare
that the app is not an accessibility tool and show a **prominent disclosure** before
enabling), SYSTEM_ALERT_WINDOW use, and Play's subscription and trial-reminder rules.
Using Razorpay for in-app digital subscriptions is allowed in India only under Play's
User Choice Billing / alternative billing programme. Check current eligibility before
copying that rail.
