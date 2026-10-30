package com.biofield.investplanner.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.biofield.investplanner.R
import com.biofield.investplanner.data.prefs.Settings
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.ui.explore.ChecklistScreen
import com.biofield.investplanner.ui.explore.ExploreScreen
import com.biofield.investplanner.ui.explore.InstrumentsScreen
import com.biofield.investplanner.ui.explore.MarketContextScreen
import com.biofield.investplanner.ui.explore.ScamCheckScreen
import com.biofield.investplanner.ui.explore.ScreenerScreen
import com.biofield.investplanner.ui.explore.TemplatesScreen
import com.biofield.investplanner.ui.goals.GoalDetailScreen
import com.biofield.investplanner.ui.goals.GoalEditScreen
import com.biofield.investplanner.ui.goals.GoalsScreen
import com.biofield.investplanner.ui.home.CashFlowScreen
import com.biofield.investplanner.ui.home.HomeScreen
import com.biofield.investplanner.ui.learn.DiagnosticScreen
import com.biofield.investplanner.ui.learn.GlossaryScreen
import com.biofield.investplanner.ui.learn.LearnScreen
import com.biofield.investplanner.ui.learn.LessonScreen
import com.biofield.investplanner.ui.learn.QuizScreen
import com.biofield.investplanner.ui.learn.ReviewQueueScreen
import com.biofield.investplanner.ui.lock.LockScreen
import com.biofield.investplanner.ui.nav.About
import com.biofield.investplanner.ui.nav.Assumptions
import com.biofield.investplanner.ui.nav.CapitalGains
import com.biofield.investplanner.ui.nav.CashFlow
import com.biofield.investplanner.ui.nav.Checklist
import com.biofield.investplanner.ui.nav.Diagnostic
import com.biofield.investplanner.ui.nav.Explore
import com.biofield.investplanner.ui.nav.Export
import com.biofield.investplanner.ui.nav.Glossary
import com.biofield.investplanner.ui.nav.GoalDetail
import com.biofield.investplanner.ui.nav.GoalEdit
import com.biofield.investplanner.ui.nav.Goals
import com.biofield.investplanner.ui.nav.HoldingDetail
import com.biofield.investplanner.ui.nav.HoldingEdit
import com.biofield.investplanner.ui.nav.Home
import com.biofield.investplanner.ui.nav.ImportCsv
import com.biofield.investplanner.ui.nav.Instruments
import com.biofield.investplanner.ui.nav.Learn
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.MarketContext
import com.biofield.investplanner.ui.nav.Portfolio
import com.biofield.investplanner.ui.nav.Privacy
import com.biofield.investplanner.ui.nav.QuizRoute
import com.biofield.investplanner.ui.nav.Reminders
import com.biofield.investplanner.ui.nav.ReviewQueue
import com.biofield.investplanner.ui.nav.RiskProfile
import com.biofield.investplanner.ui.nav.ScamCheck
import com.biofield.investplanner.ui.nav.Screener
import com.biofield.investplanner.ui.nav.Tax
import com.biofield.investplanner.ui.nav.Tds
import com.biofield.investplanner.ui.nav.Templates
import com.biofield.investplanner.ui.onboarding.OnboardingScreen
import com.biofield.investplanner.ui.onboarding.RiskProfileScreen
import com.biofield.investplanner.ui.portfolio.HoldingDetailScreen
import com.biofield.investplanner.ui.portfolio.HoldingEditScreen
import com.biofield.investplanner.ui.portfolio.ImportScreen
import com.biofield.investplanner.ui.portfolio.PortfolioScreen
import com.biofield.investplanner.ui.settings.AboutScreen
import com.biofield.investplanner.ui.settings.AssumptionsScreen
import com.biofield.investplanner.ui.settings.ExportScreen
import com.biofield.investplanner.ui.settings.PrivacyScreen
import com.biofield.investplanner.ui.settings.RemindersScreen
import com.biofield.investplanner.ui.settings.SettingsScreen
import com.biofield.investplanner.ui.tax.CapitalGainsScreen
import com.biofield.investplanner.ui.tax.TaxScreen
import com.biofield.investplanner.ui.tax.TdsScreen
import com.biofield.investplanner.ui.theme.NiveshTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(prefs: UserPrefs) : ViewModel() {
    val settings: StateFlow<Settings?> = prefs.settings.map { it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Navigation helper handed to every screen. */
class AppNav(val controller: NavHostController) {
    fun to(route: Any) = controller.navigate(route)
    fun back() { controller.popBackStack() }
    fun toTab(route: Any) = controller.navigate(route) {
        popUpTo(controller.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    /** Lesson "paired action" deep links. */
    fun pairedAction(type: String) {
        when (type) {
            "OPEN_GOAL_CREATE" -> to(GoalEdit())
            "OPEN_CASHFLOW" -> to(CashFlow)
            "OPEN_PORTFOLIO" -> to(Portfolio)
            "OPEN_TAX" -> to(Tax)
            "OPEN_CAPITAL_GAINS" -> to(CapitalGains)
            "OPEN_SCREENER" -> to(Screener)
            "OPEN_INSTRUMENTS" -> to(Instruments)
            "OPEN_TEMPLATES" -> to(Templates)
            "OPEN_CHECKLIST" -> to(Checklist)
            "OPEN_SCAM_CHECK" -> to(ScamCheck)
            "OPEN_RETIREMENT" -> to(GoalEdit(type = "RETIREMENT"))
            "OPEN_REMINDERS" -> to(Reminders)
            "OPEN_MARKET_CONTEXT" -> to(MarketContext)
            "OPEN_GLOSSARY" -> to(Glossary)
            "OPEN_RISK_PROFILE" -> to(RiskProfile)
            else -> {}
        }
    }
}

@Composable
fun AppRoot(onRecreate: () -> Unit, vm: RootViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    NiveshTheme(s) {
        // Deliberately not saveable: a killed-and-restored process must re-lock.
        var unlocked by androidx.compose.runtime.remember { mutableStateOf(!s.appLock) }
        LaunchedEffect(s.appLock) { if (!s.appLock) unlocked = true }
        when {
            !s.onboardingDone || !s.disclaimerAccepted -> OnboardingScreen(onRecreate = onRecreate)
            !unlocked -> LockScreen(onUnlocked = { unlocked = true })
            else -> MainScaffold(onRecreate)
        }
    }
}

private data class Tab(val route: Any, val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector, val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector, val routeName: String)

@Composable
private fun MainScaffold(onRecreate: () -> Unit) {
    val controller = rememberNavController()
    val nav = AppNav(controller)
    val tabs = listOf(
        Tab(Home, R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home, Home::class.qualifiedName!!),
        Tab(Goals, R.string.tab_goals, Icons.Outlined.Flag, Icons.Filled.Flag, Goals::class.qualifiedName!!),
        Tab(Learn, R.string.tab_learn, Icons.Outlined.School, Icons.Filled.School, Learn::class.qualifiedName!!),
        Tab(Explore, R.string.tab_explore, Icons.Outlined.Explore, Icons.Filled.Explore, Explore::class.qualifiedName!!),
    )
    val backStack by controller.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = tabs.any { currentRoute?.startsWith(it.routeName) == true }
    Scaffold(
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { t ->
                    val selected = currentRoute?.startsWith(t.routeName) == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { nav.toTab(t.route) },
                        icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(controller, startDestination = Home, modifier = Modifier.padding(bottom = if (showBar) padding.calculateBottomPadding() else dp0())) {
            composable<Home> { HomeScreen(nav) }
            composable<CashFlow> { CashFlowScreen(nav) }
            composable<Goals> { GoalsScreen(nav) }
            composable<GoalEdit> { e -> val r = e.toRoute<GoalEdit>(); GoalEditScreen(nav, r.goalId, r.type) }
            composable<GoalDetail> { e -> GoalDetailScreen(nav, e.toRoute<GoalDetail>().goalId) }
            composable<Portfolio> { PortfolioScreen(nav) }
            composable<HoldingEdit> { e -> HoldingEditScreen(nav, e.toRoute<HoldingEdit>().holdingId) }
            composable<HoldingDetail> { e -> HoldingDetailScreen(nav, e.toRoute<HoldingDetail>().holdingId) }
            composable<ImportCsv> { ImportScreen(nav) }
            composable<Tax> { TaxScreen(nav) }
            composable<CapitalGains> { CapitalGainsScreen(nav) }
            composable<Tds> { TdsScreen(nav) }
            composable<Learn> { LearnScreen(nav) }
            composable<LessonRoute> { e -> LessonScreen(nav, e.toRoute<LessonRoute>().lessonId) }
            composable<QuizRoute> { e -> val r = e.toRoute<QuizRoute>(); QuizScreen(nav, r.lessonId, r.review) }
            composable<ReviewQueue> { ReviewQueueScreen(nav) }
            composable<Glossary> { GlossaryScreen(nav) }
            composable<Diagnostic> { DiagnosticScreen(nav) }
            composable<Explore> { ExploreScreen(nav) }
            composable<MarketContext> { MarketContextScreen(nav) }
            composable<Templates> { TemplatesScreen(nav) }
            composable<Instruments> { InstrumentsScreen(nav) }
            composable<Screener> { ScreenerScreen(nav) }
            composable<Checklist> { ChecklistScreen(nav) }
            composable<ScamCheck> { ScamCheckScreen(nav) }
            composable<com.biofield.investplanner.ui.nav.Settings> { SettingsScreen(nav, onRecreate) }
            composable<Reminders> { RemindersScreen(nav) }
            composable<Export> { ExportScreen(nav) }
            composable<About> { AboutScreen(nav) }
            composable<RiskProfile> { RiskProfileScreen(nav) }
            composable<Assumptions> { AssumptionsScreen(nav) }
            composable<Privacy> { PrivacyScreen(nav) }
        }
    }
}

private fun dp0() = androidx.compose.ui.unit.Dp(0f)
