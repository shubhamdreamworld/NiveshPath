package com.biofield.investplanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.ui.common.APP_VERSION
import com.biofield.investplanner.ui.common.AssumptionsChip
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.MarkdownText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI smoke tests for the mandatory compliance components (compile in CI; run on a device/emulator). */
@RunWith(AndroidJUnit4::class)
class ComponentsUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun disclaimerFooterShowsMandatoryText() {
        rule.setContent { MaterialTheme { DisclaimerFooter() } }
        rule.onNodeWithText("Educational content, not investment advice. Not SEBI-registered.").assertIsDisplayed()
    }

    @Test fun dataStampShowsVersionAndAssumptionsChipRenders() {
        rule.setContent { MaterialTheme { DataStamp(asOf = "2026-10-23"); AssumptionsChip(Assumptions()) } }
        rule.onNodeWithText("bundled with app v$APP_VERSION", substring = true).assertIsDisplayed()
    }

    @Test fun markdownRendersHeadingsAndBullets() {
        rule.setContent { MaterialTheme { MarkdownText("# Title\n\nA paragraph with **bold**.\n\n- first\n- second") } }
        rule.onNodeWithText("Title").assertIsDisplayed()
        rule.onNodeWithText("first").assertIsDisplayed()
    }
}
