package com.biofield.investplanner.ui.nav

import kotlinx.serialization.Serializable

@Serializable object Onboarding
@Serializable object Lock
@Serializable object Home
@Serializable object CashFlow
@Serializable object Goals
@Serializable data class GoalEdit(val goalId: Long = 0L, val type: String = "CUSTOM")
@Serializable data class GoalDetail(val goalId: Long)
@Serializable object Portfolio
@Serializable data class HoldingEdit(val holdingId: Long = 0L)
@Serializable data class HoldingDetail(val holdingId: Long)
@Serializable object ImportCsv
@Serializable object Tax
@Serializable object CapitalGains
@Serializable object Tds
@Serializable object Learn
@Serializable data class LessonRoute(val lessonId: String)
@Serializable data class QuizRoute(val lessonId: String, val review: Boolean = false)
@Serializable object ReviewQueue
@Serializable object Glossary
@Serializable object Diagnostic
@Serializable object Explore
@Serializable object MarketContext
@Serializable object Templates
@Serializable object Instruments
@Serializable object Screener
@Serializable object Checklist
@Serializable object ScamCheck
@Serializable object Settings
@Serializable object Reminders
@Serializable object Export
@Serializable object About
@Serializable object RiskProfile
@Serializable object Assumptions
@Serializable object Privacy
