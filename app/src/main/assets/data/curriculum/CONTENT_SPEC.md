# NiveshPath curriculum content spec (for writers)

App: NiveshPath — a local-only, educational Indian investment planner. SEBI posture: education only (IA Reg. 4(a)).
Hard rules for every lesson:
1. No named mutual fund schemes, stocks, AMCs-as-recommendations, brokers-as-recommendations. Category/asset-class level only. Regulators (SEBI, RBI, IRDAI, PFRDA, AMFI, NSE/BSE, CAMS/KFintech, RBI Retail Direct) MAY be named as institutions.
2. No return claims, no predictions, no "buy/sell" wording. Say "historically", "evidence suggests", "convention".
3. Every number must come from the research notes or roadmap (paths below) and carry its source URL in the lesson's `sources` array and an inline "(source, as-of date)" the first time it appears. If a figure is not in the notes, do not invent it — write "not covered in bundled data; check <official source>".
4. Plain English, short sentences, no double negatives. 300–700 words per lesson body. End every lesson with a "## Do this now" section (one concrete in-app action) and a "## Key terms" bullet list (2–4 terms).
5. Markdown subset ONLY: `#`/`##`/`###` headings, paragraphs, `- ` bullets, `1. ` numbered lists, `**bold**`, `*italic*`, `> ` callout lines. No tables, no images, no HTML, no links inside the body (sources go in JSON).
6. Quiz: 3–5 items per lesson, 3–4 options each, exactly one correct, each with a one-sentence explanation. Plain language, no trick questions.
7. Disclaimer tone: educational, calm, never urgent.

Source files (read-only):
- E:\New folder\research_notes\Three Android app roadmaps\india_investment_system.md
- E:\New folder\research_notes\Three Android app roadmaps\investment_education_and_suggestions.md
- E:\New folder\research_notes\Three Android app roadmaps\investment_academic_market.md
- E:\New folder\investment-planner-india\ROADMAP.md (§3, §6, §7)

File layout:
- Lesson body: app/src/main/assets/data/curriculum/en/<LESSON_ID>.md   (Hindi: curriculum/hi/<LESSON_ID>.md)
- Level metadata: app/src/main/assets/data/curriculum/levels/level<N>.json

level<N>.json schema:
{
  "id": 2,
  "title": {"en": "Evaluate and select mutual funds", "hi": "..."},
  "description": {"en": "...", "hi": "..."},
  "unlocks": ["SCREENER"],
  "modules": [
    {"id": "L2M1", "title": {"en": "..."},
     "lessons": [
       {"id": "L2M1L1", "title": {"en": "..."}, "minutes": 5,
        "body": "en/L2M1L1.md", "bodyHi": null,
        "sources": ["https://..."], "reviewedOn": "2026-10-23",
        "triggers": ["FIRST_SCREENER_USE"],
        "pairedAction": {"type": "OPEN_SCREENER", "label": {"en": "Open the category screener"}},
        "quiz": [
          {"q": {"en": "..."}, "options": [{"en": "..."}, {"en": "..."}, {"en": "..."}], "answer": 1, "explanation": {"en": "..."}}
        ]}
     ]}
  ],
  "glossary": [ {"term": {"en": "Expense ratio"}, "definition": {"en": "..."}, "lessonId": "L2M1L2"} ]
}
- "hi" keys are optional for Levels 2–5 (English is shown with a note). Title "hi" is welcome if you can write natural Hindi.
- Lesson IDs: L<level>M<module>L<lesson>, e.g. L3M2L1. Keep module count 2–3 per level, 5–8 lessons per level total.
- pairedAction.type one of: OPEN_GOAL_CREATE, OPEN_CASHFLOW, OPEN_PORTFOLIO, OPEN_TAX, OPEN_CAPITAL_GAINS, OPEN_SCREENER, OPEN_INSTRUMENTS, OPEN_TEMPLATES, OPEN_CHECKLIST, OPEN_SCAM_CHECK, OPEN_RETIREMENT, OPEN_REMINDERS, OPEN_MARKET_CONTEXT, OPEN_GLOSSARY, OPEN_RISK_PROFILE, NONE
- triggers (0–2 per lesson) from: FIRST_GOAL_CREATED, FIRST_SIP_LOGGED, FIRST_HOLDING_ADDED, DRAWDOWN_10, FIRST_SCREENER_USE, TAX_SEASON, FIRST_FO_VIEW, NO_EMERGENCY_FUND, NO_TERM_COVER, RETIREMENT_GOAL_CREATED, FIRST_IMPORT, HIGH_EMI, FIRST_EXPLORE_VISIT
- unlocks values: NET_WORTH, EMERGENCY_FUND, EXPLORE, SCREENER, TEMPLATES, RETIREMENT_MC, FACTOR_EXPLORER (any subset)
- reviewedOn: "2026-10-23"
