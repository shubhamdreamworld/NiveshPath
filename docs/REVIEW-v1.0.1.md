# NiveshPath v1.0.1 — independent review, fixes and re-release

Scope: every Kotlin source file (56), every JSON/Markdown asset (9 data files, 6 level files, curriculum manifest, 41 English and 14 Hindi lesson bodies), manifest, resources (671 English / 671 Hindi strings), Gradle files and unit tests, read in full and checked against `ROADMAP.md` §3/§6/§7/§9/§16 and `research_notes/Three Android app roadmaps/india_investment_system.md` (plus the two companion notes for figures the lessons cite). No device or emulator was available; verification is compile + 58 unit tests + lint + code reading.

Result: `./gradlew clean assembleDebug testDebugUnitTest lintDebug assembleRelease` — BUILD SUCCESSFUL; 58 tests, 0 failures; lint 0 errors (58 warnings, all pre-existing categories: dependency-update notices, PluralsCandidate, TypographyDashes, ModifierParameter). Release `release/NiveshPath-v1.0.1.apk` (2,997,287 bytes, versionCode 2), SHA-256 `8ca7373e3a1af9aeb38f264bf646156b8e824e507b763b3eb50103a9586fdeb6`, signer `CN=InvestPlanner, O=Biofield Power` (certificate SHA-256 `df88e541…a532db`). `aapt2 dump permissions`: POST_NOTIFICATIONS, USE_BIOMETRIC, USE_FINGERPRINT (library), WAKE_LOCK (library) and the AndroidX `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` self-permission — no INTERNET.

## 1. Findings fixed

Line numbers refer to the v1.0.1 sources. Severity: **High** = wrong rupee figure shown to the user or inconsistent figures across screens; **Medium** = wrong behaviour or misleading content without a direct money error; **Low** = cosmetic, robustness or accessibility.

| # | File:line | Sev. | What was wrong | Fix |
|---|---|---|---|---|
| 1 | `calc/tax/TaxEngine.kt:139-154` | High | 87A eligibility was tested on normal-rate income only. A ₹10 lakh salary plus ₹3 lakh LTCG (total ₹13 lakh) still received the ₹40,000 rebate; s.87A tests *total income* ("where the total income does not exceed…"), so the engine under-stated tax whenever capital gains pushed total income past ₹12 lakh (new) / ₹5 lakh (old). | Eligibility now uses total income (normal + special-rate). The rebate remains capped at slab tax, so it never offsets 112A/111A tax (FA 2025 proviso). Golden tests: ₹12 L + ₹3 L LTCG → ₹85,150; ₹10 L + ₹1 L (exempt) LTCG → ₹0; ₹10 L + ₹3 L → ₹64,350. |
| 2 | `assets/data/rulepacks/FY2025-26.json:105`, `FY2026-27.json:105` | High | Old-regime `rebate87A.marginalRelief` was `true`. The s.87A marginal-relief proviso exists only for the new regime (FA 2023); old-regime incomes between ₹5,00,001 and ≈₹5,13,000 were under-taxed. | Set to `false` in both packs; pack note rewritten. Test `old regime has no 87A marginal relief` (₹5.1 L → ₹15,080). |
| 3 | `ui/home/HomeViewModel.kt:114` | High | Home's "% of required monthly met" used `Assumptions(inflationPct = …)` — i.e. the *default* equity/debt returns — while the Goals tab and goal detail used the user's edited assumptions; the same goal showed two different required-monthly figures. | Home now receives the full `Assumptions` from settings and uses the same `blendedReturnPct` call as the other screens. |
| 4 | `ui/portfolio/PortfolioViewModel.kt:40,159` | High | Tax-if-sold for a debt-fund holding applied the slab-rate rule (`DEBT_MF_POST_20230401`) to every lot, including units bought before 1 Apr 2023 that keep the 24-month 12.5% rule — contradicting the note printed under the same table. | Per-lot asset code: lots acquired before 2023-04-01 use the 24-month rule; later lots stay at slab. |
| 5 | `calc/tax/TaxEngine.kt:135,183` | Medium | The 15% surcharge cap was applied to 112A/112 LTCG only; 111A STCG was surcharged at the full 25%/37% band rate, overstating surcharge above ₹50 lakh total income. | Cap now covers tax on 111A, 112 and 112A gains (dividends are not modelled separately — see §4). Test: ₹2.5 cr STCG → surcharge = 15% of STCG tax. |
| 6 | `calc/tax/TaxEngine.kt:144-152` | Medium | With special-rate income present, marginal relief was computed from normal income only, which could grant relief to someone whose total income is far above ₹12 lakh. | Excess is measured on total income; relief is applied to normal-rate tax only (the conservative reading — a CA should confirm, §4). Test: ₹11.5 L + ₹1 L exempt LTCG → relief ₹5,000, tax ₹52,000. |
| 7 | `ui/goals/GoalEditScreen.kt:70-72` | Medium | Editing an existing retirement goal reset `retireAge` to "60" and recomputed the target date from it, silently moving the goal's horizon. | Retirement age is restored from the saved target date and the profile age on load. |
| 8 | `ui/goals/GoalEditScreen.kt:142` | Medium | The five-active-goal limit (README/roadmap) only showed a message; Save still created a sixth goal. | Save is disabled for a new goal when the limit is hit. |
| 9 | `export/PlanExporter.kt:65-82` | Medium | PDF page-break check ran once per logical line, before wrapping; a long paragraph near the bottom could draw over the footer. `PdfDocument` was not closed on exceptions. | Break check per wrapped chunk; `try/finally { doc.close() }`. |
| 10 | `ui/common/Components.kt:66`, `export/PlanExporter.kt:93,116-117` | Medium | App version hard-coded as "1.0.0" in data stamps, PDF and CSV; "rules last reviewed 2026-10-23" hard-coded in the PDF. Would have been wrong after the bump. | `APP_VERSION = BuildConfig.VERSION_NAME` (buildConfig enabled); PDF reads `rulesLastReviewed` from the rule pack. UI test updated to use the constant. |
| 11 | `assets/data/curriculum/en/*.md` (22 sentences in L0M2L3, L0M3L2, L1M3L2, L2M1L1, L2M1L2, L2M2L1, L2M2L2, L2M2L3, L2M3L1, L2M3L2, L3M1L2, L3M3L2, L4M1L1, L4M2L1, L4M2L3, L4M3L2, L5M1L1, L5M1L2, L5M2L1, L5M3L1) and `hi/L0M2L3.md`, `hi/L0M3L2.md`, `hi/L1M3L2.md` | Medium | Lessons described features the app does not have: TER bands and a "direct plans only" filter in the screener, an insurance-adequacy card/term-cover sizer, a factor explorer, a daily-P&L toggle, a retirement "withdrawal view" with bucket assignment, a Nifty P/E percentile, "tag holdings liquid/locked", a pre-filled emergency target, "link SIP to a goal", a restart date on pause, a hard acknowledgement gate on the derivatives lesson, and "Open Instruments to add holdings". | Sentences rewritten to describe what the app actually does (minimal edits; word counts still 250–900; Hindi bodies updated for Levels 0–1). All 58 tests, including the curriculum consistency test, still pass. |
| 12 | `ui/home/HomeViewModel.kt:123,146-155` | Medium | Curriculum triggers `NO_EMERGENCY_FUND`, `NO_TERM_COVER`, `HIGH_EMI` were referenced by five lessons but never fired anywhere, so those teachable moments could never surface (and lesson L0M2L3 claimed they would). | Derived from Home state and written once each via `markTriggerSeen` (HIGH_EMI uses a labelled 40%-of-take-home convention). |
| 13 | `calc/Money.kt:72-93` | Low | `compact()` chose the band before rounding: ₹99,999.7 → "₹1,00,000" instead of "₹1 L"; ₹999.6 → "₹1000" (ungrouped); −₹0.3 → "-₹0". | Band chosen on the rounded rupee value; sign suppressed when the rounded value is zero. Tested. |
| 14 | `calc/CasCsvParser.kt:42` | Low | A UTF-8 BOM (Excel exports) defeated the "Statement date" line detection and exact header matching. | BOM stripped before parsing. Tested. |
| 15 | `ui/common/Charts.kt:37-38,56` | Low | Donut slices narrower than the 1.5° gap drew a negative sweep (backwards arc); fixed GOLD/REAL_ESTATE hues had ~2.5:1 contrast on the dark surface. | Sweep clamped at 0; lighter variants when `surface.luminance() < 0.5`. |
| 16 | `ui/portfolio/ImportScreen.kt:36-40`, `ui/settings/SettingsScreens.kt:209,213` | Low | `ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT` launches were unguarded; a device without a documents provider would crash with `ActivityNotFoundException`. | `runCatching` around the launch; the import screen shows a new `import_no_picker` string (en + hi), export shows its failure message. |
| 17 | `ui/settings/SettingsViewModel.kt:62-65` | Low | "Delete all data" cleared DataStore (language → "en") but not the SharedPreferences read in `attachBaseContext`, leaving UI chrome in Hindi while lesson bodies and the Settings language chip said English. | Language re-written to DataStore from `LanguageStore` after the wipe. |
| 18 | `ui/tax/TaxScreen.kt:77`, `ui/home/CashFlowScreen.kt:134`, `ui/onboarding/OnboardingScreen.kt:181`, `ui/onboarding/RiskProfileScreen.kt:83`, `ui/settings/SettingsScreens.kt:87,185`, `ui/explore/ExploreScreens.kt:163` | Low | `Row`s of 3–5 `FilterChip`s had no `horizontalScroll`; at 200% font scale the last chips are clipped (age band, loan type, income stability, theme, reminder interval, template band). | `Modifier.horizontalScroll(rememberScrollState())` added; reminder-interval chips raised to the 48 dp minimum. |
| 19 | `res/values-hi/strings.xml` (`screener_intro`, `tax_result_note`) | Low | Hindi screener intro omitted the "36 slots / 37 rows" clarification present in English; tax result note described the old 87A behaviour. | Both strings updated; placeholder parity re-checked programmatically (671/671 strings, every multi-argument string indexed, no mismatches). |
| 20 | `app/build.gradle.kts:26-27,54` | — | Release bump. | `versionCode 2`, `versionName "1.0.1"`, `buildConfig = true`. No library version changed. |

## 2. Judged acceptable as-is (checked, not changed)

**Financial logic**
- `SipCalculator`: monthly rate `(1+r)^(1/12)−1` everywhere (loop, closed form, `lumpSum`, `requiredMonthly`, Monte Carlo zero-vol limit); start-of-month default; step-up applied at months 12, 24, … so year-k instalment = P·(1+g)^(k−1) (test matches sum of yearly annuities within ₹1); r = 0 and r < 0 handled without NaN; `requiredMonthly` scales FV(P = 1) (FV is linear in P).
- `Inflation`/`GoalMath`: inflate/deflate round-trip; scenarios ordered conservative ≤ base ≤ optimistic; required monthly monotone in return; `% funded` compares today's rupees to today's target (consistent on Home, Goals and detail).
- `Xirr`: Newton with bisection fallback and sign-change scan; null for < 2 flows, single-sign flows or zero span; 365-day year (Excel convention); fixtures within 0.05 pp.
- `MonteCarlo`: xorshift64 state with multiplicative output, seeded; `nextDouble` strictly in (0,1) so `ln(u1)` is finite; Box–Muller uses both outputs; accumulation uses lognormal monthly returns with `μ = ln(1+m)/12 − σ²/2` so the zero-volatility path equals the deterministic SIP (tested); correlation via Cholesky with ρ clamped to ±0.999; percentiles from an in-place sort with linear interpolation (ordering tested); SWR survival uses normal annual returns and year-end withdrawals, reproducing the BasuNivesh 96.5/89.9/77.7% within ±2.5 pp (the `swrSurvival` KDoc says "withdrawal at start of year" — the code and the class comment say year-end; code left unchanged because it matches the study). Balance floored at 0.
- Capital gains: FIFO by acquisition date; long-term iff `saleDate > acquiredOn.plusMonths(N)` ("more than N months" — exactly 12 months is short-term, the conservative reading; leap day counted via `ChronoUnit.DAYS`); grandfathering cost = max(actual, min(FMV 31 Jan 2018, sale price)) only for lots ≤ 31 Jan 2018; ₹1.25 lakh exemption shared across sales via `exemptionAlreadyUsed`; indexation option only when every long-term lot was acquired ≤ 22 Jul 2024 and the user supplies the indexed cost (CII not bundled); losses reported with the set-off note.
- Slabs and age bands: `effectiveSlabs` raises the nil band for seniors/super-seniors and clips lower slabs; new regime has no age bands (correct). 80D caps 25k/50k self + 25k/50k parents; 80CCD(2) 14%/10% of basic+DA; 24(b) self-occupied ₹2 lakh, old regime only; HRA least-of-three with the four statutory metros.
- Surcharge bands 10/15/25 and 25 (new) / 37 (old) above ₹5 cr; cess 4% on tax + surcharge; half-even rupee rounding at the end; surcharge marginal relief approximated (documented in README and pack notes).
- TDS: thresholds treated as inclusive (`amount >= threshold`) for every section — conservative; the statute varies by section (194A/194/194K/193/194S "does not exceed" → exclusive; 192A/194DA/194-IA "less than" → inclusive). Left as-is and listed under §4.
- EPF/PPF/NPS projections: EPF monthly running-balance interest credited yearly (EPFO method); PPF start-of-year deposit capped at ₹1.5 lakh; NPS 60/40 baseline with the conflict flagged. `EpfProjection`/`TermCoverSizer` are not wired to any screen (tests only) — the employer-share default of 12% to EPF ignores the EPS diversion; left because the notes carry no sourced figure and nothing displays it.
- Emergency fund, SWR multiples (100/SWR), EMI (standard formula, zero-rate branch, final-row clean-up), cash flow (NaN-safe), net worth, allocation drift, percentile (mid-rank), SM-2-lite (7 d, 28 d, then ×ease, fail → 1 d), risk score (8×1–4 → 5 bands, capacity cap).
- `Money.full`: Indian grouping ₹12,34,567, negative sign before the rupee symbol, NaN/∞ → "₹—".
- `CasCsvParser`: RFC-4180 quoting with doubled quotes, `,`/`;` separators, dd-MMM-yyyy / dd-MMM-yy / dd/MM/yyyy (tried before MM/dd) / yyyy-MM-dd / yyyyMMdd, `Rs.`/`₹`/thousands separators, parentheses negatives, derives the third of amount/units/NAV, skips and counts malformed rows; duplicate detection happens in `ImportViewModel.commit` via `countDuplicate` (date, units, amount) per holding.

**Compliance**
- No named fund, AMC or security is presented anywhere as a suggestion: the screener is SEBI-category level (37 rows), sorted alphabetically, default "No filters applied", "why this appears" line, TER/A1 fields explicitly "not available offline"; instruments are generic types; templates are asset-class ranges labelled "educational illustration"; `BundledAssetsTest` bans recommendation phrases in lesson bodies.
- `DisclaimerFooter` is present on Explore, Market context, Templates, Instruments, Screener, Checklist, Scam check, Tax, Capital gains, TDS, Goal detail and Portfolio; every PDF page carries the "Illustrative only — not investment advice" header and footer; the CSV carries it in the header comment.
- `AssumptionsChip` (bottom-sheet drawer) sits on the goal projection card; the fan chart prints paths, seed, means, volatilities and correlation; the nominal/real toggle is above the charts.
- No urgency timers, countdowns, confetti or celebration states; the optimistic scenario uses the same calm styling; no red for declines; reminders are low-importance channels without vibration and never carry balances.

**Android**
- No main-thread asset parsing (`BundledData` on `Dispatchers.IO` behind a mutex, cached per process) or Room access (all DAOs `suspend`/`Flow`); Monte Carlo and regime comparison on `Dispatchers.Default`; what-if debounced 250 ms with job cancellation.
- `BiometricPrompt` with `BIOMETRIC_WEAK | DEVICE_CREDENTIAL`; when `canAuthenticate` is not SUCCESS (no biometrics and no credential, or API 28/29 combination unsupported) the lock is skipped gracefully with a message. `FragmentActivity` host. Lock state is `remember`ed, so process death re-locks.
- Language: `attachBaseContext` + `createConfigurationContext` + `recreate()`; all forms use `rememberSaveable` (custom `listSaver`s for `TaxForm` and `Assumptions`), so recreation and process death keep user input.
- `LazyColumn` keys are stable primitives/strings everywhere; bottom bar visibility derives from type-safe route names (no prefix collisions: Goals/GoalEdit, Home/HoldingEdit, Explore/Export checked).
- WorkManager: one `enqueueUniquePeriodicWork(KEEP)`; `POST_NOTIFICATIONS` requested only when the user enables reminders and re-checked in the worker; `FLAG_IMMUTABLE` pending intents; default initializer removed in favour of the Hilt `Configuration.Provider`.
- `ACTION_CREATE_DOCUMENT` MIME types `application/pdf` and `text/csv`; `ACTION_OPEN_DOCUMENT` MIME list includes `*/*` fallback.
- Hindi strings: 671/671 keys, zero placeholder mismatches (the four flagged by the regex are literal "%" followed by a space in `formatted="false"` strings), no unescaped apostrophes, numeric figures identical in both languages except the two fixed above.
- Divide-by-zero guards verified for zero income, zero months, zero target, zero SWR (→ ∞ → "₹—"), empty allocation, empty history, zero NAV.
- Manifest: exactly `POST_NOTIFICATIONS` + `USE_BIOMETRIC` declared; INTERNET/ACCESS_NETWORK_STATE/ACCESS_WIFI_STATE/FOREGROUND_SERVICE/RECEIVE_BOOT_COMPLETED removed; `allowBackup=false`; data-extraction rules exclude everything; network security config trusts no CAs.

**Content**
- All 6 level files parse with the production models; 41 lessons, unique IDs matching file names, every `body`/`bodyHi` exists and every file is referenced; 3–5 quiz items each with 3–4 options, answer indices in range, explanations present; glossary `lessonId`s resolve; Levels 0–1 fully bilingual (14 Hindi bodies, Hindi titles, quiz text); `pairedAction` types, `triggers` and `unlocks` all within the spec vocabulary; manifest languages `en`/`hi`, diagnostic 10 items with routing 0-3/4-6/7-10.

## 3. Data figures verified against the research notes

Every bundled figure below was located in `india_investment_system.md` (or, where noted, `investment_academic_market.md` / `investment_education_and_suggestions.md`) and matches:

| Figure (bundled) | Where | Source note |
|---|---|---|
| New-regime slabs 0/5/10/15/20/25/30% at 4/8/12/16/20/24 lakh; old 0/5/20/30% at 2.5/5/10 lakh; senior ₹3 lakh, super-senior ₹5 lakh | rule packs | KQ2 slabs |
| Standard deduction ₹75,000 / ₹50,000; 87A ₹60,000 to ₹12 lakh (new), ₹12,500 to ₹5 lakh (old); marginal relief new regime; not against special-rate income | rule packs, lessons L2M3L2/L5M2L1 | KQ2 |
| Surcharge 10/15/25/25-37; 15% cap; cess 4% | rule packs, L5M2L1 | KQ2 |
| 80C 1.5 L; 80CCD(1B) 50 k; 80D 25 k/50 k + 25 k/50 k (₹1 lakh all seniors); 24(b) 2 L; 80GG 60 k; 80CCD(2) 14/10% | rule packs, L4M1L1, L4M2L2 | KQ2 |
| Equity 12 m / 20% / 12.5% above ₹1.25 lakh; others 24 m / 12.5%; debt MF ≥ 1 Apr 2023 at slab; land 20% with indexation if acquired ≤ 22 Jul 2024; grandfathering 31 Jan 2018; ₹3 lakh → ₹21,875 | rule packs, lessons, tests | KQ2 capital-gains matrix |
| TDS 192A 50 k/10; 193 10 k/10; 194 10 k/10; 194A 50 k / 1 L / 10; 194K 10 k/10 (Sahi ₹5,000 conflict noted); 194DA 1 L/2; 194-IA 50 L/1; 194S 10 k/1; 20% no PAN; Form 121 | rule packs, L0M2L3, L1M2L3, L3M2L1, L4M1L1 | KQ2 TDS table |
| Section map 80C→123, 112A→198, 112→197, 54→82, 54EC→85, 54F→86, 15G/15H→Form 121 | rule packs | KQ2 |
| PPF 7.10 (since Apr 2020), SSY 8.20, SCSS 8.20 (₹30 lakh cap), NSC 7.70, KVP 7.50 (115 m), POMIS 7.40 (₹9 L/₹15 L), TD 6.9/7.0/7.1/7.5, PO savings 4.00; next reset 1 Jan 2027 | instruments.json, market_context, lessons | KQ1 small savings |
| EPF 8.25% FY2025-26 ratified Jun 2026; 10-yr range 8.10–8.80; ₹2.5 lakh interest threshold; VPF 5-yr | instruments.json, L4M2L1 | KQ1 EPF |
| FRSB 8.05% = NSC 7.70 + 0.35, Jul–Dec 2026, 7 years, senior-only exit 6/5/4 yrs | instruments.json, L3M2L2 | KQ1 FRSB |
| Repo 5.50, SDF 5.25, MSF 5.75, CRR 3.00, SLR 18.00 (7 Oct 2026) | market_context, lessons | KQ1 |
| CPI 5.54% Sep 2026 (rural 6.08, urban 4.88, food 7.74, education 3.94, health 1.40, personal care 13.75, housing 2.74, transport 5.01), Aug 4.83, Jul 4.45 | market_context, L0M1L1, L4M3L3 | KQ3 |
| NPS MSF 1 Oct 2025, 100% equity (earlier 75%), charges ≤ 0.30%, Tier I min ₹1,000, Tier II ₹250, 60/40 vs 80/20 conflict, ₹5 lakh threshold | instruments.json, L4M2L2 | KQ1 NPS |
| RBI Retail Direct ₹10,000 min, ₹2 cr per auction, 5%/1%/4 kg caps, T+1, no fees, nomination | instruments.json, L3M2L2 | KQ1 |
| SGB: no tranche since Feb 2024 (Series IV 2023-24), 2.5% coupon, 8 yrs, 12-vs-24-month conflict | instruments.json, L3M2L2 | KQ1 |
| SIP ₹32,490 cr Sep 2026, Aug ₹32,297, Sep 2025 ₹29,361; 10.89/10.06 cr accounts; 63.26 lakh new, 49.68 lakh stopped; stoppage 78.5% (81.1% Aug); 297.73% Apr 2025 (136.99 vs 46.01 lakh), 109% Jan 2025 | market_context, L1M3L2, L4M3L2 | KQ6 / academic_market |
| Equity inflow ₹38,307 cr (+30.6%), smallcap 9,039, midcap 7,835, flexicap 6,702, largecap 859, ELSS −662 (14th), debt −₹1.83 lakh cr, gold ETF +4,451; 22 NFOs ₹2,372 cr | market_context, L1M3L2, L1M2L1 | KQ6 |
| Demat CDSL 19,34,06,915 / NSDL 4,71,83,877 (320 DPs) ≈ 24.06 cr; BSDA 6.91 cr | market_context, L1M1L2 | KQ6 |
| Household 2024-25: gross financial assets ₹35,60,845 cr (10.8% GDP), liabilities ₹15,66,643 cr (4.7%), deposits ₹12,54,664 cr total / ₹11,86,081 cr bank, MF ₹4,65,930 cr (from ₹2.39 lakh cr), life ₹5,34,815 cr, PF ₹7,92,529 cr; 77/11/5% HFC 2017 | market_context (`bankDepositsCrore` = bank deposits), L0M2L1, L0M2L2 | KQ6 |
| F&O: ~91% lost; ₹1,05,603 cr (+41% from ₹74,812 cr); ~96 lakh; ~₹1.1 lakh; FY2025-26 78.6 lakh / ₹91,685 cr / ₹1.17 lakh; STT 0.02→0.05, 0.10→0.15, 0.125→0.15 | market_context, L3M1L3, L5M3L1 | academic_market; KQ2 |
| SWR 96.5/89.9/77.7% at 3/3.5/4% (10%/18%, 7.5%/3%, ρ −0.2, 6% inflation); Bengen 4.15%; buckets 0–7/10, 10–15 (25–40%), long term (40–50%) | templates.json, assumptions, L4M2L3 | KQ3 |
| Vanguard 68/65/69%, 2.2%/1.2% | templates.json, L2M3L1 | education_and_suggestions |
| Axis MF 19.1 / 13.8 / 15.2%; hybrid 12.5/7.4/10.1; debt 0.40 | market_context, L3M3L1, L4M3L2 | academic_market |
| Literacy 27.18% (NCFE 2019); 35% compound interest, 41% TVM, 73% inflation, 42% simple interest | L0M1L1, L0M1L2 | KQ6 / academic_market |
| SEBI Investor Survey 2025: 63% aware, 9.5% participate, 6.7% MF/ETF, 5.3% equity, >90,000 households | L1M3L2, L3M1L3 | academic_market |
| Life-insurance penetration 2.7% (2.8% prior); 91% protection gap (industry estimate); mystery-shopper >80% | L0M3L2, L4M1L1 | academic_market |
| RIA fee cap ₹1.51 lakh, ₹1–10 lakh deposit, 75 clients part-time; finfluencer ₹546 cr (Dec 2025); ~2% registered | L1M1L2, L0M3L2 | KQ4 |
| RBI P2P Aug 2024: ₹50 lakh cap, CA certificate above ₹10 lakh, no assured returns | instruments.json, L0M3L1 | KQ1 |
| Google Play loan-app rules: RBI DLA list, 60-day rule, 2,000+ apps removed, 8 May 2025 directions | L0M3L1 | KQ4 |
| SEBI 2017 categories: 36 slots / 37 rows, cap bands 1–100 / 101–250 / 251+, 65/80/95% floors, duration buckets, hybrid bands | mf_categories.json, L1M3L1, L2M2L1 | KQ1 |

Honest "not available in bundled data" placeholders confirmed for: Nifty P/E & P/B, 10-yr G-sec yield, TER bands, CII table, 80TTA/80TTB/80E/80G limits, DICGC cover, ULIP/REIT distribution taxation, six-level risk-o-meter detail, SPIVA India, flexi-cap definition, international/gold FoF rule, corporate-bond face value, SEBI algo circular provisions.

## 4. Remaining limitations — device test or professional review required

**Chartered-accountant review (tax engine readings)**
1. s.87A: eligibility on total income and the FA 2025 proviso are implemented; the interplay of marginal relief with special-rate income is computed on normal-rate tax only (conservative). Confirm against the Finance Act text / ITR utility for AY 2026-27 and AY 2027-28.
2. Let-out home-loan interest (`24B_LETOUT`) is deducted from gross income in both regimes because there is no separate rental-income field; the law caps house-property loss set-off at ₹2 lakh (old) and forbids inter-head set-off in the new regime. Can overstate the deduction.
3. TDS thresholds are treated as inclusive for every section; the statute is "does not exceed" for 194A/194/194K/193/194S (exclusive) and "less than" for 192A/194DA/194-IA (inclusive). One-rupee boundary only.
4. Surcharge marginal relief is an approximation (pack note and README say so); dividends are not modelled as a separate special-rate line, so the 15% cap does not apply to dividend tax (dividends sit in "other income").
5. Tax-if-sold on holdings assumes a 30% slab for slab-rate gains (labelled on screen); hybrid/other MF categories default to the 24-month rule; SGB holding-period conflict left unresolved.
6. HRA uses basic+DA when entered, else gross salary; only the four statutory metros.
7. `EpfProjection` (unused in UI) models the full employer 12% into EPF; the 8.33% EPS diversion is not in the sourced notes.
8. NPS exit modelled 60/40 with the ₹5 lakh threshold; the 80/20 / ₹8 lakh conflict is flagged, not resolved.

**SEBI counsel review (Posture 1)**
9. Explore surfaces (category screener, templates, market-context tiles, instrument explorer) and the lesson wording were checked against the roadmap's rules; the README's release gate (counsel sign-off against the Feb 2026 IA Master Circular before commercial distribution) still stands.

**Device/emulator testing not performed**
10. `BiometricPrompt` on API 28/29 (where `BIOMETRIC_WEAK | DEVICE_CREDENTIAL` can report unsupported — the app then skips the lock) and on devices with no credential; the lock re-appears after `recreate()` on a language change (by design, since the unlock flag is not saveable).
11. 200% font scale and TalkBack pass per screen (chip rows now scroll; dense `InfoRow`/two-column tax layout wraps rather than clips, but was not seen on a device); dark-theme contrast of Canvas charts beyond the two hue adjustments.
12. WorkManager periodic timing, notification channels and the POST_NOTIFICATIONS flow on API 33+; `ACTION_OPEN_DOCUMENT` with the `*/*` fallback on OEM document providers; PDF rendering of long names in `wrap()` (a single token longer than 95 characters is not broken).
13. Room schema is still version 1 (no migration needed for this release; `fallbackToDestructiveMigration(false)` would wipe data on a future schema bump — plan a migration before changing entities).
14. Portfolio summary (XIRR per holding) runs inside `combine` on the collecting dispatcher; negligible for typical portfolios but not profiled on a low-end device.

**Build toolchain**
15. 82 Kotlin compiler warnings and 58 lint warnings remain, all pre-existing categories (Hilt `hiltViewModel` package move, AutoMirrored icons, `@ApplicationContext` annotation-target notice, newer-dependency notices, PluralsCandidate, TypographyDashes, ModifierParameter). None indicates a bug; dependency versions are pinned by `BUILD_CONVENTIONS.md` and were not changed.
