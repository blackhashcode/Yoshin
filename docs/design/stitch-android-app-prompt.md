# Stitch prompts — Yoshin patient app (Android)

For: Fahim (Prompt 9, mobile part — issue #4).

These prompts describe **only what the patient app already does**. Stitch tends to add features we
don't have (bottom navigation, dashboards, charts, chat, profiles…). Anything not listed here must
not appear in the designs, because the app has no code or backend behind it.

The users are heart patients recovering at home, many of them older and not used to apps. Big
text, big buttons and one question per screen matter more than visual polish.

## How to use

1. In Stitch, choose **Mobile** and start a new project called "Yoshin patient app".
2. Paste **Part A (shared brief)** together with **one** screen from Part B. Do one screen at a
   time, in order: B1 sign-in → B2 home → B3 check-in questions → B4 vitals → B5 review →
   B6 emergency → B7 app icon.
3. For each later screen, start with "Same design system as the previous screens" plus Part A
   again, so Stitch keeps the same colours, type and button style.
4. If Stitch adds something from the "Do not add" list, reply: "Remove <thing>. Only include the
   elements listed in the brief."
5. When all screens look right, use Prompt 9 in Claude Code with the Stitch MCP. Only colours,
   type sizes, spacing, shapes and layout are taken from Stitch, into
   `mobile/app/src/main/java/com/yoshin/app/ui/theme/Theme.kt` and `ui/components/Components.kt`.
   The code, text and behaviour stay ours.

---

## Part A — Shared brief (paste with every screen)

```
Design an Android phone app (Material 3, portrait, 360–412dp wide) for "Yoshin", a cardiac
home-rehabilitation app. Users are heart patients recovering at home after heart surgery; many
are older, have weak eyesight and little experience with apps. Every day they do a 1-minute
check-in: a few simple questions about how they feel. Their care team sees the answers on a
separate web dashboard.

STYLE
- Calm, warm, reassuring and very simple. Light theme only. No decoration that competes with
  the content.
- Primary colour: deep teal (around #0F766E), the same brand colour as the clinicians' web
  dashboard. White cards on a very light grey background (around #F8FAFC).
- Status colours, ALWAYS paired with an icon and words (never colour alone):
  - Good / none / done: green (around #166534)
  - Some / waiting: amber-brown (around #92400E)
  - Severe / emergency: red (around #B91C1C)
- Type is LARGER than Material defaults: screen titles 28sp, questions 28sp, card titles 24sp,
  body 18–20sp, button labels 22sp semibold. Never smaller than 16sp.
- Font must also work for Bangla and Japanese (Noto Sans family). Bangla text is about 30%
  longer than English: buttons and cards grow in height, labels wrap, nothing is cut off.
- Contrast at least WCAG AA, ideally AAA for body text.

BUTTONS (the most important element)
- Every action is a full-width button at least 72dp tall, with an icon on the left AND a word.
  Never an icon on its own.
- Primary button: filled teal, white text. Secondary: white with a 2dp teal outline.
- Emergency buttons are filled red with white text and a hospital or phone icon.
- Answer buttons (in the check-in) look like big outlined choices; the chosen one becomes filled
  in its colour.

LAYOUT
- One simple scrolling column per screen, 24dp side padding, 16dp between items.
- Screen title at the top as plain large text. No top app bar with icons, no bottom navigation
  bar, no navigation drawer, no floating action button.
- Use these fictional sample people only: patient "Rahim Uddin", emergency number 999, personal
  contact +8801710000001.

DO NOT ADD (these features do not exist)
- Bottom navigation, tabs, drawers, top bars with icons, search, settings or profile screens.
- Dashboards, charts, graphs, step counters, streaks, badges, points, progress rings or scores.
- Medication lists or reminders, exercise videos, articles, tips, education content.
- Chat, messaging, video calls, appointments, calendars, doctor profiles or photos.
- Avatars, user photos, illustrations of people, onboarding carousels, splash screens.
- Sign up, "forgot PIN", fingerprint or face login, social login, remember me.
- Notifications screens, dark-mode toggles, language pickers (the phone's language is used).
- Any text, buttons, fields or icons not named in this brief.
Use exactly the labels given in quotes.
```

---

## Part B — Screens (paste one at a time, after Part A)

### B1. Sign-in

```
SCREEN: Patient sign-in.
Top to bottom:
- Title: "Sign in"
- Body text: "Use the phone number and PIN your care team gave you."
- Outlined text field "Phone number" with placeholder "01700000000" (phone keypad).
- Outlined password field "PIN (4 to 6 digits)", digits shown as dots (number keypad). No
  show/hide icon.
- Error text area in red, shown in one variant: "Phone number or PIN is not correct."
- Primary button with a login icon: "Sign in" (busy state text: "Signing in…").
- A gap of about 24dp, then a secondary button with a red-outlined hospital icon: "Emergency"
- Under it, small red text: "Chest pain or cannot breathe? Tap Emergency."
The Emergency button works without signing in, on purpose.
Nothing else: no logo illustration, no sign-up, no forgot PIN, no language picker.
```

### B2. Home

```
SCREEN: Home, after sign-in. Show two variants side by side.
Top to bottom:
1. Title: "Hello, Rahim Uddin"
2. Today status card (white, icon on the left 40dp, title and one line of detail):
   - Variant A (not done): amber heart-outline icon, title "Today's check-in is not done yet".
   - Variant B (done): green check-circle icon, title "Today's check-in is done",
     detail "Done at 9:30 AM".
3. Primary button with a heart icon: "Start today's check-in"
   (variant B label: "Check in again").
4. Red emergency button with a hospital icon: "Emergency"
5. Sending status card, same style as the today card, showing one of these states:
   - Green cloud-done icon: "Everything is sent", detail "Last sent 5 minutes ago"
   - Amber cloud-off icon: "No internet: 1 answer will send later", detail "Not sent yet"
   Under the card, a secondary button with a sync icon: "Send now".
6. Secondary button with a logout icon: "Sign out"
Also show the sign-out confirmation as a simple Material dialog: title "Sign out", text
"Sign out of Yoshin on this phone?", text buttons "Cancel" and "Sign out".
No greeting illustration, no weather, no charts, no streaks, no bottom navigation.
```

### B3. Daily check-in: symptom questions

```
SCREEN: Daily check-in, one question per screen. Show four frames for the four question types.
Same header on every frame:
- A row: text button "Back" on the left, "Question 1 of 7" centred, text button "Close" on the
  right (each at least 72dp tall), then a thin teal linear progress bar under it.
- The question as large text (28sp), then optional hint text.

Frame 1 — "How much pain do you have today?"
  Hint: "0 means no pain, 10 means the worst pain."
  Eleven square-ish answer buttons with the numbers 0 to 10, in rows of four
  (0–3, 4–7, 8–10 with an empty space at the end). Outlined; colour by value:
  0–3 green, 4–6 amber, 7–10 red. Show "3" selected (filled green, white number).
Frame 2 — "Are you short of breath?" ("Question 2 of 7")
  Three full-width answer buttons with face icons:
  "None" (smiling face, green), "A little" (neutral face, amber), "A lot" (sad face, red).
Frame 3 — "Do you feel tired?" ("Question 3 of 7"): same three answers as frame 2.
Frame 4 — "Do you have chest pain right now?" ("Question 4 of 7")
  Two full-width answer buttons: "No" (check icon, green) and "Yes" (warning icon, red).

Choosing an answer moves straight to the next question; there is no Next button on these
frames. No sliders, no emoji keyboards, no free-text questions, no body diagrams.
```

### B4. Daily check-in: vitals (optional)

```
SCREEN: Two frames, same header as the symptom questions.
Frame 1 — "What is your heart rate?" ("Question 5 of 7")
  Hint: "If you have no device to measure it, tap Skip."
  One large outlined number field (28sp digits) labelled "Beats per minute".
  Error text in red, shown in one variant: "Heart rate must be between 20 and 250."
  Primary button with an arrow: "Next". Secondary button with a skip icon: "Skip".
Frame 2 — "What is your blood pressure?" ("Question 6 of 7")
  Same hint. Two large number fields stacked: "Top number (systolic)" and
  "Bottom number (diastolic)". Example error: "The top number must be bigger than the bottom
  number." Buttons "Next" and "Skip" as above.
No Bluetooth device pairing, no camera measurement, no charts of past values.
```

### B5. Daily check-in: review

```
SCREEN: Review before saving ("Question 7 of 7"), same header.
- Large text: "Check your answers"
- Six rows, label on the left (20sp), answer on the right (24sp semibold):
  "Pain" 3 · "Short of breath" None · "Tired" A little · "Chest pain" No ·
  "Heart rate" 76 · "Blood pressure" 128/82  (a skipped value shows "Skipped")
- Primary button with a check icon: "Save check-in" (busy state: "Saving…")
- Secondary button with a back arrow: "Back"
- Small text: "Your answers are saved on this phone first and sent when there is internet."
- Variant with an error: red text "Could not save on this phone. Please try again." and a
  secondary button "Try again".
No edit icons per row, no score or summary graphic, no share button.
```

### B6. Emergency

```
SCREEN: Emergency. Opens when the patient taps Emergency, or automatically when they answer
"A lot" to shortness of breath or "Yes" to chest pain. It must work without internet.
Top to bottom:
- Title: "Emergency"
- Only when opened from the check-in: red 24sp text "Your answers need urgent attention."
- Body: "If you have chest pain or severe shortness of breath, call now. Do not wait."
- THE MAIN ELEMENT: a very large red button, full width, about 96dp tall, phone icon, white
  text "Call 999". It must be the most prominent thing on the screen.
- Secondary button with a person icon: "Call my contact +8801710000001" (only when the patient
  has a personal contact).
- Small text: "Calling works without internet. Your care team will also see your answers when
  your phone is back online."
- Secondary button with a home icon: "Back to home"
Calm but urgent: no flashing, no countdown, no siren graphics, no map, no location sharing,
no "alert sent to doctor" claims.
```

### B7. App icon

```
Design an Android adaptive app icon for "Yoshin": a simple, friendly heart symbol in white on
the teal brand colour (#0F766E), readable at small sizes. Also provide a single-colour
(monochrome) version of the symbol for Android themed icons. No text, no letters, no ECG line
crossing the whole icon, no gradients.
```

---

## After Stitch: what to bring into the code

Only these, through Prompt 9 in Claude Code:
- Colours, type scale, shapes (corner radius) and spacing → `ui/theme/Theme.kt`
- Restyled shared components: `BigButton`, `BigOutlinedButton`, `AnswerButton`, `Page`
  (`ui/components/Components.kt`) and the home screen's status cards
- Layout of the screens above, and the app icon (`res/drawable/ic_launcher_foreground.xml`,
  `res/mipmap-anydpi*`)

Never copy from Stitch: its code, text, sample data, or any element from the "Do not add" list.

Must not change:
- **Text stays in the string files** (`res/values/strings.xml`, `values-bn`, `values-ja`).
- **Touch targets stay at least 72dp** (`BigTouch`), and the emergency call button stays the
  largest, red, and first on its screen.
- **Colour is never the only signal:** answers keep their icons and words, pain keeps its numbers.
- **The flow stays the same:** one question per screen, in this order, with "A lot" shortness of
  breath or chest pain "Yes" going straight to Emergency.
- **Tests:** `./gradlew lint testDebugUnitTest assembleDebug` keeps passing. Test tags such as
  `pain-3`, `level-NONE`, `chest-yes`, `next`, `skip`, `submit`, `call-emergency`, `today` and
  `sync` stay in place.
