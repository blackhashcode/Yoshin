# Stitch web dashboard implementation report

Date: 2026-12-13
Scope: `web-dashboard/` only (Prompt 9, web part — issue #4)
Design source: Stitch project `16519937082843517294` ("Yoshin Cardiac Rehabilitation Dashboard")
Brief: `docs/design/stitch-web-dashboard-prompt.md`

## Summary

The clinician web dashboard has been restyled using the Stitch design. Only layout, colours,
spacing, and typography were taken from the Stitch screens. All existing application text
(English, Bengali, Japanese), routes, data fetching, validation and behaviour are unchanged.
`mobile/` and `backend/` were not touched.

All checks pass except one pre-existing, timing-sensitive lazily-loaded-route test that was already
failing locally before this work. It does not reproduce on the Linux CI runner (see below).

## What was applied

Design tokens live in `web-dashboard/src/styles/tokens.css` as Tailwind v4 `@theme` values.

| Token group | Values |
| --- | --- |
| Primary | `#0F766E`, hover `#0D635C`, subtle `#F0FDFA` |
| Surfaces | `#FFFFFF` surface, `#F7F8F9` muted, `#F3F4F6` hover, `#F3F5F6` table header |
| Text / outlines | on-surface `#181C1C`, muted `#4B5563`, outline `#D1D5DB`, subtle `#E5E7EB` |
| Status | high `#FEE2E2` / `#991B1B`, watch `#FEF3C7` / `#92400E`, stable `#DCFCE7` / `#166534` |
| Type | Inter, Noto Sans Bengali, Noto Sans JP; headline 24/600, title-lg 18/600, title-md 16/600, body 14/400, labels 12–14/500 |
| Spacing / shape | 4/8/16/24/32 px steps, 1152 px page, 24 px gutters, 8 px cards, 6 px controls |

### Shared components

- `Layout` — white header, `max-w-6xl` frame, primary wordmark, rounded-full navigation pills,
  restyled language picker and sign-out.
- `Field` — shared input, primary button, and secondary button classes with consistent focus rings,
  disabled states and validation colours.
- `Pill` — status colours; the text label is always shown, so risk/severity is never colour-only.
- `Pagination` — bordered page controls with a centred "Page x of y" (custom class allowed per usage).
- `QueryStates` — muted loading/empty states and a status-high error banner.

### Screens (in the brief's order)

1. **Sign-in** — centred 380 px card on the muted surface, tagline plus headline, stacked fields,
   full-width submit, inline form errors.
2. **Patient list** — page header with visible search label and risk filter, bordered table with a
   tinted header, row hover, stacked name/phone, count line and pagination underneath.
3. **Patient detail** — back link, profile card, five 7-day stat cards, trend card with Stitch chart
   colours, notes and new-task cards side by side.
4. **Alerts** — header filters, table with severity pills, status emphasis, inline resolve-note row.
5. **Tasks** — header filter, table with due date, overdue pill and secondary toggle action.

## Preserved behaviour

- All existing copy in `src/i18n/locales/{en,bn,ja}.json` is kept. One new key,
  `patients.searchLabel` (`Search` / `খুঁজুন` / `検索`), was added for the now-visible search label;
  the original placeholder text is unchanged.
- Search debounce, URL-synced filters, pagination, optimistic-free mutations, error handling,
  role checks, and route structure are unchanged.
- The lazy-loaded patient detail route still loads on demand (it carries the chart library).
- No backend contract changes; no mobile changes.

## Findings and deviations

- Stitch screens included generated HTML/JS, avatars, sidebars and placeholder data. None of it was
  copied; only the visual language was applied to the existing components.
- The brief's `nav.main` aria-label and all table `scope`/`role` semantics were retained or
  strengthened (`scope="col"`, `role="status"`, `role="alert"`).
- The Statistic cards use the Stitch card treatment, but the metric set is still the five values the
  API returns; no analytics were invented.
- Chart series colours were aligned with the Stitch palette (`#0F766E` and `#4B5563`).

## Errors encountered and resolutions

1. **Stitch MCP authentication failed initially** — the config passed the literal key instead of the
   environment reference. Fixed by using `{env:STITCH_API_KEY}` and restarting the MCP service.
2. **`npm ci` rewrote `package-lock.json`** — npm 11 dropped legacy `libc` fields for optional
   dependencies. This was not a project change, so the lockfile was restored
   (`git checkout -- web-dashboard/package-lock.json`).
3. **Pre-existing local test failure** — `PatientDetailPage.test.tsx` → "shows a loading state
   first" cannot find `role="status"` because the route is lazy and React Router renders nothing
   until the module resolves. This fails identically on the baseline commit and is unrelated to
   styling. It is timing-sensitive: the lazy import resolves within the test timeout on the GitHub
   Actions Linux runner, where the suite passes.
4. **Attempted fix reverted** — adding `HydrateFallback: Loading` to the lazy route made the loading
   assertion pass but left the other eight patient-detail tests stuck on the fallback, so it was
   reverted. `routes.tsx` is unchanged.
5. **Formatting baseline** — repo-wide `prettier --check` reports existing unformatted files (mixed
   line endings). All files changed in this PR were run through Prettier and are clean.

## Verification

| Command | Result |
| --- | --- |
| `npm run lint` | pass |
| `npm run typecheck` | pass |
| `npm run build` | pass (custom tokens confirmed in output CSS) |
| `npm test` | 37/38 pass locally (Windows/OneDrive); GitHub Actions CI passes |

Production build still warns that the chart chunk exceeds 500 kB; this is unchanged from baseline
and is left for a separate code-splitting task.

## Follow-ups (not in this PR)

- Fix the lazy-route loading test (for example, assert the resolved page or provide a working
  hydration fallback that does not block module loading).
- Optionally tune `build.chunkSizeWarningLimit` or split the chart vendor chunk.
- Normalise repository formatting/line endings so `format:check` can be enforced in CI.
