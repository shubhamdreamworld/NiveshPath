# Architecture

Single `:app` module (v1), MVVM with unidirectional data flow, Hilt DI, Room as the single source of truth for user data, bundled JSON for reference data.

```
com.biofield.investplanner
├── calc/                 Pure Kotlin/JVM calculators — no Android imports, fully unit-tested
│   ├── Money.kt          Indian grouping (₹12,34,567), lakh/crore compact form (band chosen after rupee rounding), half-even rounding, (1+r)^(1/12)−1
│   ├── SipCalculator.kt  SIP FV (start/end of month), step-up loop, required monthly, lump sum
│   ├── GoalMath.kt       Inflation, Assumptions (single editable set), Scenario spreads, GoalPlan, Retirement SWR corpus
│   ├── Xirr.kt           Newton–Raphson + bisection fallback, null on ill-posed input
│   ├── MonteCarlo.kt     xorshift64* RNG, Box–Muller, lognormal monthly accumulation, annual SWR survival
│   ├── Projections.kt    EPF/PPF/NPS projections, EMI schedule, cash flow, emergency fund, term cover
│   ├── Sm2Lite.kt        Spaced-repetition scheduler (7 d, 28 d, then ×ease)
│   ├── RiskScore.kt      8-item tolerance → band, capacity cap
│   ├── CasCsvParser.kt   Documented CSV + RTA-style headers, FIFO-friendly transactions
│   ├── Allocation.kt     Allocation slices, drift rows, percentile helper
│   └── tax/              RulePack (serializable models) + TaxEngine (regimes, 87A, surcharge, capital gains, TDS)
├── data/
│   ├── db/               Room entities, DAOs, AppDatabase (15 tables, wipeAllUserData)
│   ├── prefs/            Preferences DataStore → Settings (language, theme, lock, grouping, assumptions, gates, triggers)
│   ├── bundled/          kotlinx.serialization models + BundledData loader (assets/data, cached, off main thread, data stamps)
│   └── repo/             PortfolioRepository (valuation, XIRR, allocation, snapshots)
├── di/                   Hilt module (Room + DAOs)
├── work/                 NotificationChannels, ReminderScheduler (daily inexact periodic), ReminderWorker (@HiltWorker)
├── export/               PlanExporter (PdfDocument + CSV to ACTION_CREATE_DOCUMENT URIs)
└── ui/
    ├── AppRoot.kt        RootViewModel (settings), onboarding/lock gating, NavigationBar (Home·Goals·Learn·Explore), NavHost, AppNav
    ├── nav/Routes.kt     @Serializable type-safe routes
    ├── theme/            Material 3 scheme (two-hue, dynamic colour optional), Noto-friendly type scale, LocalFormat
    ├── common/           SectionCard, DataStamp, DisclaimerFooter, AssumptionsChip (bottom sheet), MoneyField, Markdown renderer, Canvas charts (donut, fan, line, bars)
    ├── onboarding/ lock/ home/ goals/ portfolio/ tax/ learn/ explore/ settings/   one ViewModel per screen, StateFlow<UiState>
```

## Data flow

- **User data**: Compose screen → ViewModel → DAO/Repository (Room, suspend + Flow) → StateFlow → UI. All monetary values are `Double` rupees in Room (display rounds to the rupee; tax engine rounds at the end). Dates are epoch days.
- **Reference data**: `BundledData` reads `assets/data/*.json` once per process on `Dispatchers.IO`, parses with kotlinx.serialization, and exposes `stamp(asset)` (as-of, dataset version, staleness vs cadence from `manifest.json`). No Room seeding is needed because reference data is read-only and small.
- **Heavy maths**: Monte Carlo and tax comparison run on `Dispatchers.Default` from ViewModels; what-if sliders are debounced (250 ms) and cancel the previous simulation job.
- **Language**: a tiny synchronous SharedPreferences value is read in `MainActivity.attachBaseContext` to build a localised configuration context; Settings/onboarding call `recreate()` after a change. DataStore mirrors the value for Compose state.
- **Lock**: `AppRoot` keeps an `unlocked` flag per process; `LockScreen` runs `BiometricPrompt` with `BIOMETRIC_WEAK | DEVICE_CREDENTIAL`.
- **Reminders**: `ReminderScheduler.schedule()` enqueues one unique `PeriodicWorkRequest` (1 day, 6 h flex). `ReminderWorker` reads due `ReminderEntity` rows, posts notifications on three low-importance channels, and rolls `nextFireAt` forward. No exact alarms, no boot receiver (WorkManager persists).
- **Gates**: level gates and tool gates are computed from lesson progress (`Gates`); skips are stored in DataStore and shown as a soft one-screen acknowledgement.
- **Teachable moments**: app actions call `prefs.markTriggerSeen(tag)`; Learn surfaces incomplete lessons whose `triggers` intersect the seen set.

## Manifest contract

Declared: `POST_NOTIFICATIONS`, `USE_BIOMETRIC`; library-merged and kept: `WAKE_LOCK` (WorkManager), `USE_FINGERPRINT` (biometric on API 26–27). Removed via `tools:node="remove"`: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`. `allowBackup=false`, `dataExtractionRules` exclude all domains, `networkSecurityConfig` with no trust anchors. WorkManager default initializer removed (Hilt `Configuration.Provider`).

## Testing

JUnit 4 tests under `app/src/test` cover every calculator (golden cases from ROADMAP §16), rule-pack loading in both numbering schemes, and a `BundledAssetsTest` that parses every asset with the production models and checks curriculum consistency (unique IDs, bodies exist, 3–5 quiz items with valid answer indices, sources present, word counts, bilingual Levels 0–1).

## Performance notes

- Monte Carlo: 10,000 paths × 360 months with primitive arrays and a seeded xorshift generator; unit test asserts < 2 s on the JVM.
- LazyColumn everywhere with stable keys; strong skipping (Kotlin 2.x Compose compiler).
- R8 full mode + resource shrinking in release; kotlinx.serialization keep rules for the app's serializers and navigation route classes.
