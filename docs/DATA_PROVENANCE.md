# Data provenance (dataset 2026Q4.1, as of 2026-10-23)

Every figure bundled in `app/src/main/assets/data/` traces to the research notes compiled on 23 October 2026 (`research_notes/Three Android app roadmaps/india_investment_system.md`, `investment_education_and_suggestions.md`, `investment_academic_market.md`) and `ROADMAP.md` §3/§6/§7. Nothing was added from memory. Where the notes flagged a conflict or a gap, the JSON carries a `confidence`/`conflictNote`/`flags` field and the UI shows it or says "not available in bundled data".

| Figure | Value bundled | As of | Source | Confidence |
|---|---|---|---|---|
| New-regime slabs | 0/5/10/15/20/25/30 % at 4/8/12/16/20/24 lakh | FY2025-26 & 2026-27 | ClearTax slabs; Razorpay Budget 2026 | concordant secondary |
| Old-regime slabs | 0/5/20/30 % at 2.5/5/10 lakh; senior 3 lakh; super senior 5 lakh | same | ClearTax slabs | concordant secondary |
| Standard deduction | ₹75,000 new / ₹50,000 old | same | ClearTax slabs | concordant secondary |
| 87A rebate | ₹60,000 to ₹12 lakh (new), ₹12,500 to ₹5 lakh (old); eligibility on total income; never offsets special-rate tax; marginal relief new regime only (v1.0.1) | same | ClearTax slabs; roadmap engine rule 4 | concordant secondary |
| Surcharge | 10/15/25 %; above ₹5 cr 25 % new / 37 % old; 15 % cap on capital-gains tax (112A/112 LTCG and 111A STCG from v1.0.1); cess 4 % | same | ClearTax slabs/LTCG | concordant secondary |
| Deduction caps | 80C 1.5 L, 80CCD(1B) 50 k, 80D 25 k/50 k (self) + 25 k/50 k (parents), 24(b) 2 L self-occupied, 80GG 60 k, 80CCD(2) 14 % new / 10 % old | same | ClearTax 80C/80D/HRA/home loan | concordant secondary |
| HRA metros | Delhi, Mumbai, Chennai, Kolkata (four statutory) | — | ClearTax HRA (eight-city list treated as suspect) | flagged |
| Capital gains | Equity 12 m / 20 % / 12.5 % above ₹1.25 lakh; others 24 m / 12.5 %; debt MF post-1-Apr-2023 at slab; land indexation option 20 % if acquired ≤ 22 Jul 2024; grandfathering 31 Jan 2018 | post 23 Jul 2024 | ClearTax LTCG; Sahi; Tata MF | concordant secondary |
| Worked example | ₹3 lakh equity LTCG → ₹21,875 before cess | — | Sahi | used as golden test |
| Worked example | ₹14 lakh: ₹1,09,408 old vs ₹73,008 new | post Budget 2025 | Business Standard | old reproduced exactly; new reproduced only with 87A marginal relief switched off (article omitted it) — documented in `TaxEngineTest` |
| TDS | 192A 50 k/10 %; 193 10 k/10 %; 194 10 k/10 %; 194A 50 k/1 L seniors/10 %; 194K 10 k/10 %; 194DA 1 L/2 %; 194-IA 50 L/1 %; 194S 10 k/1 %; 20 % without PAN | FY2026-27 | ClearTax TDS; Value Research | 194/194K ₹5,000 (Sahi) noted as conflict |
| Section map | 80C→123, 112A→198, 112→197, 54→82, 54EC→85, 54F→86, 15G/15H→Form 121 | ITA 2025 from 1 Apr 2026 | ClearTax SSY/ELSS/LTCG/TDS | concordant secondary |
| Small savings | PPF 7.10, SSY 8.20, SCSS 8.20, NSC 7.70, KVP 7.50, POMIS 7.40, TD 6.9/7.0/7.1/7.5 | Oct–Dec 2026; next reset 1 Jan 2027 | Outlook Money 1 Oct 2026; ClearTax; CalcGuru | three concordant secondary |
| EPF | 8.25 % FY2025-26 (ratified Jun 2026); 10-yr range 8.10–8.80 % | FY2025-26 | Outlook Money | concordant secondary; FY2026-27 provisional |
| FRSB | 8.05 % (NSC + 0.35 %) Jul–Dec 2026, 7 years | 2026-07-01 | RBI press release | official |
| Repo | 5.50 %; SDF 5.25; MSF 5.75; CRR 3.00; SLR 18.00 | 7 Oct 2026 | RBI | official |
| NPS | MSF from 1 Oct 2025; up to 100 % equity (earlier 75 %); charges ≤ 0.30 %; Tier I min ₹1,000/yr; exit 60/40 modelled, 80/20 conflict flagged | 2025-10-01 | NPS Trust; freefincal; ClearTax | official + conflicting secondary |
| RBI Retail Direct | ₹10,000 min; ₹2 cr per auction; no fees; T+1; NDS-OM; nomination compulsory | 2021-11-12 FAQ | RBI | official |
| SGB | No tranche since Feb 2024; 2.5 % coupon; 8 yrs; holding-period conflict 12 vs 24 m | 2026 | GoldenPi; Retirewise | conflicting |
| CPI | 5.54 % YoY Sep 2026 (rural 6.08, urban 4.88; food 7.74; education 3.94; health 1.40; personal care 13.75); Aug 4.83; Jul 4.45 | 2026-09 | MoSPI press release 12 Oct 2026 | official |
| SIP flows | ₹32,490 cr Sep 2026; Aug ₹32,297; Sep 2025 ₹29,361; Jul 2026 ₹31,961; SIP AUM ₹17,86,095 cr; 10.89 cr outstanding / 10.06 cr contributing accounts; stoppage 78.5 % | 2026-09 | AMFI; Kotak Neo; Outlook Money; Telangana Today | official + secondary |
| Equity flows | ₹38,307 cr; smallcap 9,039; midcap 7,835; flexicap 6,702; largecap 859; ELSS −662 (14th outflow) | 2026-09 | Outlook Money (AMFI) | secondary |
| Demat | CDSL 19,34,06,915; NSDL 4,71,83,877; ≈24.06 cr; CDSL BSDA 6.91 cr | 2026-09-30 | CDSL; NSDL | official |
| Household savings | Gross financial assets ₹35,60,845 cr (10.8 % GDP); MF ₹4,65,930 cr; deposits ₹11,86,081 cr; PF/pension ₹7,92,529 cr; life insurance ₹5,34,815 cr | 2024-25 prelim | RBI Bulletin | official |
| Household assets | 77 % real estate, 11 % gold, 5 % financial | 2017 | RBI Household Finance Committee | official (dated) |
| F&O losses | ~91 % lost; ₹1,05,603 cr (+41 %); ~96 lakh; ~₹1.1 lakh average; FY2025-26 78.6 lakh / ₹91,685 cr | 2025-07; 2026-08 | SEBI study via Moneylife; Rajya Sabha reply via Moneylife | secondary coverage of official data |
| SWR study | 30-yr survival 96.5/89.9/77.7 % at 3/3.5/4 %; 50/50 Nifty TRI 10 %/18 %, G-sec 7.5 %/3 %, corr −0.2, 6 % inflation | — | BasuNivesh | practitioner; reproduced in unit test within ±2.5 pp |
| Buckets | 0–7/10 yrs cash & short debt; 10–15 yrs 25–40 % equity; long-term 40–50 % | — | BasuNivesh | practitioner convention |
| Stagger vs lump sum | LS beat 3-month CA 68 %; 65 % with cash interest; CA beat cash 69 %; 2.2 %/1.2 % median edge | 1976–2022 | Vanguard 2023 | research |
| SEBI categories | 37 category rows (36 slots) with mandates and cap bands | 2017-10-06 | SEBI circular 2017/114 (taxguru mirror) | official circular |
| Behaviour gap | Equity fund 19.1 % vs lump-sum 13.8 % / SIP 15.2 % | 2003–2022 | Axis MF via Cafemutual/Moneylife | press-sourced |
| Literacy | 27.18 % threshold (NCFE 2019); compound interest 35 %, TVM 41 % | 2019; 2017 deck | RBI NSFE; RBI/OECD deck | official |

## Deliberately not bundled (shown as "not available in bundled data")

Nifty 50 P/E and P/B history (NSE Indices licence unverified); 10-year G-sec yield (RBI DBIE unreachable); typical TER bands by category; fund-level NAVs or returns (AMFI terms); CII table; 80TTA/80TTB/80E/80G/LTA limits; DICGC cover; ULIP and REIT distribution taxation; six-level risk-o-meter detail; SPIVA India percentages; NSE factor-index figures; official emergency-fund, term-cover and glide-path norms (shipped as labelled conventions).

## Allocation templates and risk-band defaults

`templates.json` ranges, the per-goal default equity share (`defaultEquityShare`) and the drift-education target map (`targetAllocationFor`) are conventions derived from the sourced three-bucket guidance and the roadmap's assumption anchors. They are labelled "educational illustration — convention, not regulation" in the UI and are never mapped to named schemes.
