# Stitch prompts — Yoshin clinician web dashboard

For: mim_dev (Prompt 9, web part — issue #4).

These prompts describe **only what the dashboard already does**. Stitch tends to add features we
don't have (sidebars, analytics, messaging, calendars, avatars…). Anything not listed here must
not appear in the designs, because it has no backend behind it.

## How to use

1. In Stitch, choose **Web** and start a new project called "Yoshin dashboard".
2. Paste **Part A (shared brief)** together with **one** screen from Part B. Do one screen at a
   time, in order: B1 sign-in → B2 patient list → B3 patient detail → B4 alerts → B5 tasks.
3. For each later screen, start with "Same design system as the previous screens" plus Part A
   again, so Stitch keeps the same header, colours and type.
4. If Stitch adds something from the "Do not add" list, reply: "Remove <thing>. Only include the
   elements listed in the brief."
5. When all five look right, use Prompt 9 in Claude Code with the Stitch MCP. Only colours,
   spacing, typography and layout are taken from Stitch; the code, text and behaviour stay ours.

---

## Part A — Shared brief (paste with every screen)

```
Design a desktop web dashboard for "Yoshin", a cardiac home-rehabilitation system. Users are
clinicians (doctors and nurses) who monitor patients recovering at home after heart surgery.
Patients do a 1-minute daily check-in on a phone app; a rule engine raises alerts; clinicians
use this dashboard to see who needs attention, review trends, write notes and plan follow-ups.

STYLE
- Calm, clinical, trustworthy, information-dense but uncluttered. A work tool used many times a
  day, not a marketing site. Light theme only.
- Primary colour: deep teal (around #0F766E). Neutral greys for text, borders and table headers.
  White content surfaces on a very light grey page background.
- Status colours, always paired with a text label (never colour alone):
  - High risk / High severity / Overdue: red text on light red background
  - Watch: amber/brown text on light amber background
  - Stable: green text on light green background
- Font: Inter (it must also look right with Bangla and Japanese text, which use Noto Sans
  Bengali and Noto Sans JP). Bangla labels are about 30% longer than English, so leave room in
  buttons, table headers and filters; no fixed-width text boxes.
- Contrast at least WCAG AA. Visible keyboard focus rings. Minimum 14px body text.
- Rounded corners small (6–8px), thin 1px borders, very subtle shadows at most.
- Layout width: content centred, max about 1150px. Design at 1280px wide; it must still work
  at 1024px (tables scroll horizontally rather than squeezing).

APP FRAME (every screen except sign-in)
- A single top header bar, white, with a bottom border. No sidebar.
- Left: the word "Yoshin" in teal, semibold.
- Next to it, three text navigation tabs: "Patients", "Alerts", "Tasks". The active tab is a
  filled teal pill with white text; inactive tabs are grey text.
- Right side, in this order: a small language dropdown showing "English" (options: English,
  বাংলা, 日本語), the signed-in clinician's name as plain text (e.g. "Dr. Amina Rahman"), and a
  "Sign out" text button in teal.
- Nothing else in the header: no search bar, no bell, no avatar, no settings icon.

SHARED PATTERNS
- Page title (24px semibold) on the left; that page's filters on the right of the same row.
- Filters are plain labelled dropdowns (label above, small) or one search box.
- Lists are simple bordered tables with a light grey header row; rows highlight lightly on hover.
  Patient names in tables are teal links.
- Below each table: "Previous" and "Next" buttons with "Page 1 of 3" between them.
- States to show where relevant: loading ("Loading…"), empty (a short grey sentence, e.g.
  "No alerts."), and error ("Something went wrong." with a "Try again" button).
- Primary button: filled teal, white text. Secondary button: white with grey border.
- Dates like "Dec 12, 2026, 9:30 AM" (date only: "Dec 12, 2026"). Use these fictional sample patients only: Rahim Uddin,
  Fatema Begum, Karim Hossain, Nasrin Akter, Jamal Ahmed, Salma Chowdhury. Surgery types:
  CABG, PCI, Valve repair, Valve replacement. Phone numbers like +8801700000001.

DO NOT ADD (these features do not exist)
- Sidebar navigation, dashboard/home page with KPI tiles or analytics charts, reports, exports,
  print, bulk actions or row checkboxes.
- Messaging, chat, video calls, appointments, calendars, scheduling, billing, insurance.
- Patient photos or avatars, user profile pages, settings pages, notification bell or inbox.
- Adding/editing/deleting patients, editing medications or exercise plans, uploading files.
- AI insights, recommendations, risk scores as numbers or percentages (risk is only
  High risk / Watch / Stable).
- Sign up, "forgot password", "remember me", social or SSO login, dark-mode toggle.
- Any text, buttons, columns, filters or tabs not named in this brief.
Use exactly the labels given in quotes.
```

---

## Part B — Screens (paste one at a time, after Part A)

### B1. Sign-in

```
SCREEN: Clinician sign-in. No app header on this screen.
- Centred card on the light grey page, about 380px wide, white, bordered.
- Inside the card, top to bottom:
  - Small grey line: "Yoshin · Cardiac home rehabilitation"
  - Heading: "Clinician sign in"
  - Field "Email" (email input)
  - Field "Password" (password input)
  - Error message area in red, shown in one variant as: "Email or password is incorrect."
  - Full-width primary button "Sign in" (busy state text: "Signing in…")
- Show the field error style once: "Enter a valid email address." under Email.
- Nothing else: no logo illustration, no sign-up link, no forgot password, no language picker,
  no marketing text or images.
```

### B2. Patient list ("My patients")

```
SCREEN: Patient list. Uses the app frame with the "Patients" tab active.
- Title row: "My patients" on the left. On the right: a search box with placeholder
  "Search name, phone or ID", and a dropdown labelled "Risk" with options All, High risk,
  Watch, Stable.
- Table with exactly 5 columns:
  1. "Name" — patient name as a teal link, phone number in small grey text underneath
  2. "Risk" — a pill: High risk (red), Watch (amber) or Stable (green)
  3. "Last check-in" — date and time, or "Never"
  4. "Open alerts" — a plain number
  5. "Surgery" — surgery type, with the surgery date in small grey text underneath
- Show 8 rows mixing all three risk levels; one patient with "Never" as last check-in.
- Under the table: small grey text "24 patients", then the Previous / "Page 1 of 3" / Next row.
- Clicking a row's name opens the patient detail screen. No row actions, no checkboxes,
  no add-patient button, no column for age, gender, photo or progress bars.
```

### B3. Patient detail

```
SCREEN: Patient detail for "Rahim Uddin". Uses the app frame with "Patients" tab active.
Top to bottom:
1. Small teal link "← Back to patients".
2. Header card (white, bordered): name "Rahim Uddin" as the heading with a "High risk" pill
   beside it. Below, a grid of 6 label/value pairs (grey label above, value below), 3 per row:
   "Phone" +8801700000001, "Surgery" CABG, "Surgery date" Nov 1, 2026, "Discharge date"
   Nov 10, 2026, "Clinician" Dr. Amina Rahman, "Emergency contact" +8801700000099.
   No photo, no edit button, no age/blood group/allergies.
3. Section label "Last 7 days", then a row of 5 small equal stat cards (label, big value,
   optional small detail):
   - "Last check-in" — Dec 12, 2026, 9:30 AM
   - "Check-ins" — 6
   - "Medication adherence" — 86%, detail "12 of 14 doses" (alternative value when none:
     "No doses due")
   - "Exercise sessions" — 3, detail "3 of 5 planned"
   - "Open alerts" — 2, detail "1 high, 1 watch"
   No trend arrows, sparklines or icons in these cards.
4. "Trends" card: heading "Trends" on the left; on the right two dropdowns: "Measure" (Pain,
   Breathlessness, Fatigue, Heart rate, Blood pressure) and "Period" (7 days, 30 days, 90 days).
   Below, one line chart about 260px tall with dots on each point, light dashed grid, dates on
   the x-axis and a legend. Show Pain (0–10) over 30 days. For blood pressure the chart has two
   lines: "Systolic (mmHg)" and "Diastolic (mmHg)". For Breathlessness and Fatigue a small
   caption under the chart: "0 = none, 1 = mild, 2 = severe". Only one chart, no other graphs.
5. Two cards side by side (stacked on narrow screens):
   - Left, "Clinical notes": a textarea labelled "New note", a primary button "Add note", then a
     list of notes. Each note: the text, and under it small grey "Dr. Amina Rahman · Dec 11, 2026,
     2:05 PM", with a thin teal bar on the note's left edge. Pagination under the list.
     No editing, deleting, tagging or attachments on notes.
   - Right, "New follow-up task": field "Task" (text), field "Due date" (date picker), primary
     button "Add task", and a green success line "Task added." shown in one variant.
- No tabs on this page, no medication list, no exercise plan editor, no timeline, no chat.
```

### B4. Alerts

```
SCREEN: Alerts. Uses the app frame with "Alerts" tab active.
- Title row: "Alerts" on the left. On the right two dropdowns: "Status" (Open, Acknowledged,
  Resolved, All — Open selected by default) and "Severity" (All, High, Watch).
- Table with exactly 6 columns:
  1. "Patient" — teal link to the patient
  2. "Alert" — one of: "Emergency answer in check-in", "Vital sign out of range",
     "Symptoms getting worse", "Missed check-in", "Missed medication doses". For resolved
     alerts, the resolution note appears underneath in small grey text.
  3. "Severity" — pill: "High" (red) or "Watch" (amber)
  4. "Status" — plain text: Open, Acknowledged or Resolved
  5. "Raised" — date and time
  6. "Actions" — small secondary buttons: "Acknowledge" (only when Open) and "Resolve…"
     (when not Resolved). Resolved rows have no buttons.
- Show one row in its "resolving" state: the Actions cell shows a small input labelled
  "Note (optional)" with a "Resolve" button and a "Cancel" text link under it (inline, no modal).
- Show about 7 rows, mixing High and Watch. Pagination below.
- No assign-to-colleague, no comments thread, no escalation, no snooze, no alert detail page,
  no counters or charts above the table.
```

### B5. Follow-up tasks

```
SCREEN: Follow-up tasks. Uses the app frame with "Tasks" tab active.
- Title row: "Follow-up tasks" on the left. On the right one dropdown "Status" with options
  Open, Done, All (Open selected by default).
- Table with exactly 5 columns:
  1. "Task" — the task title, e.g. "Call about missed doses", "Review blood pressure log"
  2. "Patient" — teal link to the patient
  3. "Due" — date, followed by a small red "Overdue" pill when past due
  4. "Status" — plain text: Open or Done
  5. "Actions" — one small secondary button: "Mark done" (for open tasks) or "Reopen"
     (for done tasks)
- Show 6 rows, two of them overdue. Pagination below.
- Tasks are created only from the patient detail page, so there is no "New task" button here.
  No priorities, assignees, tags, kanban board, calendar view or due-time.
```

---

## After Stitch: what to bring into the code

Only these, through Prompt 9 in Claude Code:
- Colours, font sizes and weights, spacing, radius and border styles → `web-dashboard/src/styles/tokens.css`
- Restyled shared components: `Layout` (header), `Pill`, `Field` (inputs and buttons),
  `Pagination`, `QueryStates` (loading, empty, error)
- Layout of each of the five screens

Never copy from Stitch: its HTML/JS code, text, sample data, icons or images we don't use, or
any element from the "Do not add" list. All text stays in `src/i18n/locales/{en,bn,ja}.json`.
