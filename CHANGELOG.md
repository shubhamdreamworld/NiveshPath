# Changelog

## 1.0.2 — 2026-10-30

Content and completeness release (versionCode 3). No new permissions, no network code, no dependency changes. The CA /
SEBI-counsel review of tax readings and compliance posture remains the owner's gate before distribution.

- **Hindi lessons, Levels 2 and 3.** All 14 lesson bodies (`curriculum/hi/L2*.md`, `L3*.md`), their 62 quiz items
  (question, options, explanation) and paired-action labels are now in Hindi, in the style of the existing Level 0–1
  translations: plain Devanagari, the English term in brackets on first use, acronyms (NAV, SIP, SEBI, TER, XIRR…) in
  Latin letters, every number, rate, threshold, date and source citation unchanged. `bodyHi` wired in `level2.json`
  and `level3.json`; curriculum `contentVersion` 2026.10.2. The Learn list no longer shows the "English" tag for these
  28 lessons when the app language is Hindi.
- **Term-cover sizing card** on Home (`TermCoverSizer`, previously unit-tested but not on any screen): annual income
  pre-filled from cash flow / profile and editable, 10× and 20× income shown as a range, "illustrative only" footer,
  link to the protection lesson. Shown whenever a profile exists; notes when the profile already records term cover.
- **EPF projection card** on retirement goal detail (`EpfProjection`, previously unit-tested but not on any screen):
  basic + DA from the profile, current balance, rate (default 8.25 %, labelled provisional) and salary growth editable;
  total contributions, interest and balance at retirement (nominal/real follows the screen toggle) and the share of
  the SWR corpus it covers. EPS diversion is stated as not modelled.
- **Data expiry.** `manifest.json` gains `validUntil` (2026-12-31, the end of the quarter for which the bundled
  small-savings rates were notified). `DataValidity` is a pure rule; `DataExpiryBanner` shows "Figures valid until …"
  before the date and a tertiary-container banner after it on Home, Explore and the instrument explorer. The
  instrument explorer also states that small-savings rates are reset by the Ministry of Finance each quarter. No
  rate value was changed.
- Tests: 62 unit tests (was 58): data-expiry rule (boundary, malformed, days left); Levels 0–3 Hindi body length and
  quiz/option/explanation/paired-action parity; `validUntil` equals the small-savings `ratePeriod` end.
- Release: `release/NiveshPath-v1.0.2.apk` + `.sha256`, same `InvestPlanner` key.

## 1.0.1 — 2026-10-23

Independent review release: bug fixes only, no new features, no dependency changes. Details in `docs/REVIEW-v1.0.1.md`.

- Tax: 87A rebate eligibility now tested on total income including capital gains (s.87A), so a ₹10 lakh salary plus ₹3 lakh LTCG no longer gets a rebate; the rebate still never offsets special-rate tax.
- Tax: old-regime ₹12,500 rebate no longer gets marginal relief (new regime only); both rule packs updated.
- Tax: 15% surcharge cap now also applies to 111A short-term equity gains, not only LTCG.
- Tax: marginal relief with special-rate income is computed on normal-rate tax only (conservative reading, flagged for CA review).
- Home: "% of required monthly met" now uses the user's edited return assumptions instead of the defaults, matching the Goals tab and goal detail.
- Portfolio: debt-fund lots bought before 1 Apr 2023 keep the 24-month 12.5% rule in tax-if-sold; only later lots are taxed at slab.
- Goals: editing a retirement goal keeps its saved retirement age instead of silently resetting the target to age 60.
- Goals: the five-active-goals limit now disables Save for a sixth goal instead of only showing a message.
- Export: PDF page breaks are checked per wrapped line so long paragraphs cannot run into the footer; the document is always closed.
- Export/UI: app version in data stamps, PDF and CSV comes from the Gradle versionName; "rules last reviewed" comes from the rule pack.
- Formatting: compact rupees round before choosing the band (₹99,999.7 → ₹1 L, ₹999.6 → ₹1,000, −₹0.3 → ₹0).
- Import: a UTF-8 byte-order mark no longer hides the statement-date line or exact header match.
- Import/Export: document-picker launches survive a device without a documents provider (error message instead of a crash).
- Settings: deleting all data keeps the two language stores in sync so UI and lesson language match afterwards.
- Charts: donut slices smaller than the gap no longer draw a negative arc; gold and property hues get lighter variants on dark surfaces.
- Accessibility: chip rows that cannot wrap (age band, loan type, income stability, reminder interval, theme, template band) scroll horizontally at large font scales.
- Learn: lessons no longer describe features the app does not have (TER bands and direct-plan filter, insurance-adequacy card, factor explorer, daily P&L toggle, retirement withdrawal view, P/E percentile, pre-filled emergency target); the NO_EMERGENCY_FUND, NO_TERM_COVER and HIGH_EMI teachable moments are now actually raised from Home state.
- Hindi: screener intro now carries the 36-slot/37-row note; tax result note updated with the 87A wording.
- Tests: 58 unit tests (5 new golden cases: 87A total-income eligibility, marginal relief with gains, old-regime no relief, 111A surcharge cap, compact rounding + CSV BOM).
- Release: versionCode 2, versionName 1.0.1; `release/NiveshPath-v1.0.1.apk` + `.sha256`; v1.0.0 artifacts left in place.

## 1.0.0 — 2026-10-23

First release (local-only, Posture 1 education-only).

- Onboarding: language, disclaimer acceptance, optional biometric/device-credential app lock, quick profile, 8-item risk questionnaire (educational band 1–5, capacity-capped).
- Home: monthly surplus, emergency-fund gauge, goal progress, allocation donut, net worth with quarter-on-quarter change, rule-driven next action, learning chip.
- Goals: CRUD (max 5 active), inflation-adjusted targets, three scenarios, nominal/real toggle, assumptions drawer, step-up SIP, 10,000-path seeded Monte Carlo fan chart, what-if sliders, contributions; retirement SWR module (3/3.5/4 % survival).
- Portfolio: manual holdings across all asset classes, ledger, XIRR, FIFO lots with tax-if-sold, NAV history, monthly net-worth snapshots, drift education, CSV import.
- Tax: FY2025-26 and FY2026-27 rule packs, regime comparison, capital-gains calculator, TDS reference, section map.
- Learn: Levels 0–5, 41 lessons, quizzes, glossary, diagnostic, soft gates, teachable moments, SM-2-lite review queue; Levels 0–1 in Hindi.
- Explore: market context, allocation templates, instrument explorer, SEBI-category screener, pre-investment checklist, scam check — all with disclaimer footer and data stamps.
- Reminders via WorkManager (inexact, daily), export to PDF/CSV, settings incl. delete-all-data.
- Manifest: only `POST_NOTIFICATIONS` and `USE_BIOMETRIC`; `INTERNET`/`ACCESS_NETWORK_STATE`/`ACCESS_WIFI_STATE` stripped.
- Dataset 2026Q4.1 (as of 2026-10-23).
