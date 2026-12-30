# NiveshPath — Investment Planner for India (v1.0.2)

**Teach first, plan deterministically, never tip securities.** NiveshPath is a local-only Android app for Indian households: cash-flow and emergency-fund planning, goals with honest ranges (three scenarios plus a seeded Monte Carlo fan chart), a manual net-worth tracker that counts EPF/PPF/NPS/gold/property, an FY-aware Indian tax engine, a six-level curriculum (Levels 0–5, 41 lessons with quizzes and spaced review), and compliant reference tools over bundled public data.

Package `com.biofield.investplanner` · minSdk 26 · targetSdk/compileSdk 36 · Kotlin 2.3.20 · Jetpack Compose (BOM 2026.01.01, Material 3) · Room 2.8.5 · Hilt 2.57.2.

## Features (v1.0 scope)

| Area | What ships |
|---|---|
| Onboarding | Language (English/Hindi), one-time disclaimer acceptance, optional app lock (BiometricPrompt with device-credential fallback), quick profile, 8-item Grable–Lytton-style risk questionnaire scored to an educational 1–5 band (capacity-capped). |
| Home / cash flow | Monthly surplus = take-home − fixed − variable − EMIs; emergency-fund gauge (editable 3–12 months, labelled convention); term-cover sizing card (10–20× annual income convention, editable income, "illustrative only"); goal progress ("% funded", "% of required monthly met"); allocation donut incl. gold/property/EPF-PPF-NPS; net worth with change since last quarter; rule-driven "Next useful action" card; learning-progress chip; trust line. |
| Goals | Up to 5 active goals (emergency, education, home, retirement, travel, custom); today-rupee target inflated at an editable rate (CPI defaults, education override); existing savings, planned monthly, step-up %; conservative/base/optimistic scenarios from one editable assumption set; nominal/real toggle; assumptions drawer on every projection; 10,000-path seeded Monte Carlo fan chart (10/25/50/75/90) with a plain-language range sentence; what-if sliders; contribution log. Retirement goals use SWR 3–3.5 % (28–33× expenses), show 30-year survival at 3/3.5/4 %, and carry an EPF projection card (EPFO running-balance method; basic + DA seeded from the profile, rate and growth editable, EPS diversion noted). |
| Portfolio / net worth | Manual holdings by asset class and SEBI category (MF units + user-entered NAV with date, stocks, FD/RD, PPF/EPF/NPS balances, gold grams, property, cash, loans as liabilities); transaction ledger; XIRR per holding and portfolio (Newton + bisection); per-lot FIFO holding periods and tax-if-sold; NAV history; monthly net-worth snapshots and timeline; drift vs an educational template (no buy/sell wording); CSV import via `ACTION_OPEN_DOCUMENT` with duplicate detection and statement-date tagging. |
| Tax | FY2025-26 (ITA 1961 numbering) and FY2026-27 (ITA 2025 numbering) rule packs; old vs new regime with slabs, standard deduction, 87A rebate (eligibility on total income; offsets normal-rate tax only) with new-regime marginal relief, 80C/80CCD(1B)/80D/24(b)/HRA/80CCD(2), surcharge with 15 % LTCG cap, 4 % cess, dropped-deduction list; capital-gains calculator per asset class (12/24-month rules, ₹1.25 lakh exemption, grandfathering, debt-MF date rule, real-estate indexation option with user-entered indexed cost); TDS reference; 1961→2025 section map; "rules last reviewed" stamp. |
| Learn | Levels 0–5, 41 lessons (300–700 words each) with 3–5 quiz items and explanations, glossary, entry diagnostic, soft level gates, teachable-moment suggestions from app actions, paired in-app actions, SM-2-lite spaced-review queue. Levels 0–3 fully bilingual (28 lessons: English + Hindi bodies, quizzes and explanations); Levels 4–5 in English with Hindi titles and an on-screen note. |
| Explore | Market context tiles (repo, CPI, SIP flows, equity flows, demat accounts, small-savings rates, F&O loss data — plus honest "not available in bundled data" tiles for Nifty P/E and 10-yr G-sec yield); allocation templates by horizon × risk band with the stagger-vs-lump-sum evidence; instrument explorer (25 instruments); SEBI-category screener (37 category rows, user-driven filters, alphabetical, no rankings, no named funds, "why this appears"); pre-investment checklist; offline scam check. Every Explore screen carries the educational footer. The instrument explorer states that small-savings rates are reset by the government each quarter, and every data screen shows a gentle banner once the dataset's `validUntil` date (end of the published rate quarter) has passed. |
| Reminders | WorkManager periodic (daily, inexact) worker posting calm local notifications: quarterly goal review (on by default), SIP date, nominee/KYC, emergency top-up, unclaimed assets, custom. |
| Export | Plan summary PDF (`android.graphics.pdf.PdfDocument`) and CSV via `ACTION_CREATE_DOCUMENT`, every page labelled "Illustrative only — not investment advice", with assumptions and data-as-of. |
| Settings | Language, theme (system/light/dark), dynamic colour, lakh/crore vs international grouping, hide balances, app lock, default assumptions editor, risk profile, reminders, export, dataset versions, privacy statement, delete-all-data, about/licences. |

## Permissions and privacy

The app declares two permissions: `android.permission.POST_NOTIFICATIONS` (requested in context when the user enables reminders) and `android.permission.USE_BIOMETRIC`. Two library permissions remain in the merged manifest because the libraries need them at runtime: `WAKE_LOCK` (WorkManager job execution) and `USE_FINGERPRINT` (androidx.biometric fallback on API 26–27). `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `FOREGROUND_SERVICE` and `RECEIVE_BOOT_COMPLETED` are stripped with `tools:node="remove"` (no network, no foreground work; periodic reminders re-sync on the next app launch); a network security config forbids cleartext and trusts no CAs as belt-and-braces. No network library, analytics, crash-reporting or ads SDK is in the dependency graph. `allowBackup="false"` and data-extraction rules exclude everything from cloud backup and device transfer. All user data lives in Room (`niveshpath.db`) and Preferences DataStore on the device; the user's own export is the only way data leaves the app. The app never asks for a password or OTP to any third-party service.

## Compliance posture and disclaimer

Posture 1 (education-only / data tool) under SEBI (Investment Advisers) Regulations 2013, Reg. 4(a) and the Reg. 2(1)(l) proviso: general, category-level content; no named securities or schemes as recommendations; no return claims; no trend predictions from recent data; user-driven unranked screeners; every bundled figure stamped with its as-of date and source. NiveshPath is **not** a SEBI-registered investment adviser, research analyst or execution platform. All outputs are educational illustrations, not investment advice; Mutual Fund investments are subject to market risks; past performance is not indicative of future returns. A one-time disclaimer acceptance gates first use and a persistent footer appears on every Explore, Tax, Goal-detail and Portfolio screen. Counsel sign-off against the SEBI Master Circular for Investment Advisers (Feb 2026) remains a release gate before any commercial distribution.

## Data provenance

All reference data is bundled under `app/src/main/assets/data/` and versioned by `manifest.json` (dataset `2026Q4.1`, as of 2026-10-23). Figures come only from the research notes compiled on 23 Oct 2026; where a figure was not available (Nifty P/E & P/B, 10-year G-sec yield, typical TER by category, CII table, NPS exit rule resolution) the app shows "not available in bundled data" instead of a guess. Full table in [`docs/DATA_PROVENANCE.md`](docs/DATA_PROVENANCE.md).

| Asset | Content | As of | Primary sources |
|---|---|---|---|
| `rulepacks/FY2025-26.json`, `FY2026-27.json` | Slabs, 87A, surcharge, cess, deductions by regime, capital-gains matrix, TDS, section map | 2026-10-23 (reviewed) | ClearTax slabs/LTCG/TDS, Razorpay Budget 2026, Sahi, Tata MF |
| `instruments.json` | 25 instruments: rate, lock-in, limits, tax, who it suits, confidence | 2026-10-01 | Outlook Money, ClearTax, RBI, NPS Trust, RBI Retail Direct FAQ |
| `market_context.json` | Repo, CPI, SIP/equity flows, demat, small savings, F&O losses, household savings | 2026-10-23 | RBI, MoSPI, AMFI, CDSL/NSDL, SEBI study via Moneylife, RBI Bulletin |
| `mf_categories.json` | 37 SEBI Oct-2017 category rows with definitions, indicative risk, style, horizon, tax | 2017-10-06 | SEBI circular (taxguru mirror) |
| `templates.json` | Allocation ranges by horizon × band; retirement buckets; stagger vs lump sum | 2026-10-23 | BasuNivesh, Vanguard 2023 |
| `checklists.json`, `disclaimers.json` | Pre-investment checklist, scam signals, registration lookup, reminder seeds, disclaimer registry | 2026-10-23 | SEBI IA Regs, EOP circular, investor.sebi.gov.in |
| `curriculum/` | 6 level files, 41 English bodies, 28 Hindi bodies (Levels 0–3), glossary, diagnostic | 2026-10-23 (Hindi L2–L3 added 2026-10-30) | Varsity, NISM, SEBI, RBI, MoSPI and per-lesson URLs |

`manifest.json` carries `validUntil` (2026-12-31, the end of the quarter for which the bundled small-savings rates were notified). `DataValidity` compares it with today's date; after it, Home, Explore and the instrument explorer show a banner saying the figures have not been refreshed. No rate is ever changed by the app itself; a new dataset ships only with an app update.

## Build

```
cd "E:/New folder/investment-planner-india"
export JAVA_HOME="C:/Program Files/Microsoft/jdk-17.0.20.8-hotspot"
./gradlew clean assembleDebug testDebugUnitTest lintDebug assembleRelease --console=plain
```

Release signing reads `keystore.properties` (git-ignored) → `keystore/release.jks`, alias `InvestPlanner`. The signed APK is copied to `release/NiveshPath-v1.0.2.apk` with a `.sha256`; verify with `E:\Android\Sdk\build-tools\36.0.0\apksigner.bat verify --print-certs release/NiveshPath-v1.0.2.apk`. Earlier artifacts remain alongside.

Unit tests (JUnit 4, 62 tests): SIP/step-up/goal maths, inflation round-trips, XIRR fixtures, Monte Carlo determinism/ordering/performance and SWR calibration against the practitioner study, tax engine golden cases (₹14 lakh old/new, ₹12 lakh and ₹12.75 lakh zero tax, marginal relief with and without capital gains, 87A total-income eligibility vs 112A, old-regime no marginal relief, senior slabs, surcharge bands and the 15% cap on LTCG and 111A STCG, FY rollover), capital-gains matrix (12/24 months, FIFO, grandfathering, leap day, debt-MF date rule, indexation), TDS thresholds, EPF/PPF/NPS, EMI, emergency fund, SM-2-lite, risk bands, allocation drift, lakh/crore formatter, CSV parser, bundled-asset schema/consistency checks (including Hindi body/quiz parity for Levels 0–3 and the `validUntil` ↔ small-savings rate-period check), and the data-expiry rule.

## Known limitations

- No live data by design: NAVs and prices are user-entered; reference data refreshes only via app updates.
- Monte Carlo volatilities (18 %/3 %) and correlation (−0.2) are fixed practitioner conventions; means follow the editable assumption set.
- Surcharge marginal relief is approximated; 80TTA/80TTB, 80E, 80G limits are user-entered because they were not sourced.
- 87A: eligibility is tested on total income and marginal relief with special-rate income is computed on normal-rate tax only (conservative); let-out home-loan interest is treated as a plain deduction because there is no separate rental-income field; TDS thresholds are treated as inclusive for every section. A chartered accountant should confirm these readings before the figures are relied on (see `docs/REVIEW-v1.0.1.md`).
- CII table is not bundled; the real-estate indexation option takes a user-entered indexed cost.
- NPS exit rule conflict (60/40 vs 80/20) is modelled as 60/40 and flagged.
- Device testing was not performed in this build environment; verification is by compilation, unit tests, lint and code review.
- Levels 4–5 lesson bodies and quizzes are English-only (Hindi titles and the on-screen note remain).
- The EPF card ignores the employer share diverted to EPS and treats the interest rate as provisional; the term-cover card is a convention, not a needs analysis.
- **Review gate:** the tax readings, the Hindi financial terminology and the compliance posture have not been reviewed by a chartered accountant or SEBI counsel; that review remains the owner's gate before any distribution.

See [`CHANGELOG.md`](CHANGELOG.md), [`docs/REVIEW-v1.0.1.md`](docs/REVIEW-v1.0.1.md), [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and [`ROADMAP.md`](ROADMAP.md).

## Licence

Meera Ventures' own code is under the MIT License (see LICENSE). Libraries it uses keep their own licences.
