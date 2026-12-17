package org.studentmodulehub.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Emulator (instrumented) tests for the 2.0 navigation contract.
 *
 * Verifies the exact chain required by the redesign brief:
 * Home -> Modules -> Module materials -> Document viewer, and Back
 * unwinding in reverse order without jumping to Home, restoring the
 * previous screens. Runs entirely in sample mode so no account, network
 * or Supabase session is required.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class NavigationFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun systemBack() {
        rule.runOnUiThread {
            rule.activity.onBackPressedDispatcher.onBackPressed()
        }
        rule.waitForIdle()
    }

    private fun enterSampleMode() {
        // The same process may already be in sample mode from a previous test.
        if (rule.onAllNodesWithText("Welcome back,").fetchSemanticsNodes().isNotEmpty()) return

        // A clean emulator install opens the three-page introduction; a returning
        // install opens Welcome. Support both without bypassing either screen.
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Skip introduction").fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithText("Explore the app in sample mode").fetchSemanticsNodes().isNotEmpty()
        }

        if (rule.onAllNodesWithText("Skip introduction").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithText("Skip introduction").performClick()
            rule.waitForIdle()
        }

        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Explore the app in sample mode").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Explore the app in sample mode").performClick()
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Welcome back,").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Welcome back,").assertExists()
    }

    @Test
    fun aFreshInstallShowsOnboardingAndCanEnterSampleMode() {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Your materials in one place").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Your materials in one place").assertExists()
        rule.onNodeWithText("Skip introduction").performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Explore the app in sample mode").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Explore the app in sample mode").performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Welcome back,").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Welcome back,").assertExists()
    }

    @Test
    fun studyFlowBackUnwindsInReverseOrder() {
        enterSampleMode()

        // Home -> Modules (bottom tab)
        rule.onNodeWithContentDescription("Modules tab").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Study modules").assertExists()
        rule.onNodeWithText("FOR3701").assertExists()

        // Modules -> module materials folder
        rule.onNodeWithText("FOR3701").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Documents").assertExists()
        rule.onNodeWithText("Study Guide").assertExists()

        // Folder -> document viewer
        rule.onNodeWithText("Study Guide").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Close viewer and go back").assertExists()
        rule.onNodeWithText("Document preview").assertExists()

        // Back from the viewer closes the viewer first and restores materials
        systemBack()
        rule.onNodeWithText("Study Guide").assertExists()
        rule.onNodeWithText("Documents").assertExists()

        // Back restores the module folder list
        systemBack()
        rule.onNodeWithText("FOR3701").assertExists()

        // Back restores the study modules list (NOT a jump to home)
        systemBack()
        rule.onNodeWithText("Study modules").assertExists()
        rule.onNodeWithText("FOR3701").assertExists()

        // Back finally returns home
        systemBack()
        rule.onNodeWithText("Welcome back,").assertExists()
    }

    @Test
    fun viewerToolbarBackAlsoRestoresMaterials() {
        enterSampleMode()
        rule.onNodeWithContentDescription("Modules tab").performClick()
        rule.onNodeWithText("FOR3701").performClick()
        rule.onNodeWithText("Assignment 01").performClick()
        rule.onNodeWithContentDescription("Close viewer and go back").assertExists()

        // Toolbar back behaves exactly like the system back
        rule.onNodeWithContentDescription("Close viewer and go back").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Assignment 01").assertExists()
        rule.onNodeWithText("Documents").assertExists()
    }

    @Test
    fun studyOsBottomBarAndQuickAccessReturnHome() {
        enterSampleMode()

        rule.onNodeWithContentDescription("Files tab").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("My files").assertExists()
        rule.onNodeWithText("No saved PDFs yet").assertExists()

        rule.onNodeWithContentDescription("Search modules").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Search").assertExists()
        systemBack()

        rule.onNodeWithContentDescription("Home tab").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Student services").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Student services").assertExists()

        rule.onNodeWithContentDescription("Profile tab").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Sample student").assertExists()

        rule.onNodeWithContentDescription("Home tab").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Welcome back,").assertExists()
    }

    @Test
    fun homeSearchAndProfileShortcutsOpenTheirExistingRoutes() {
        enterSampleMode()

        rule.onNodeWithContentDescription("Search modules").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Search").assertExists()

        systemBack()
        rule.onNodeWithContentDescription("Open profile").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Sample student").assertExists()
    }

    @Test
    fun navigationDrawerKeepsStudyAndSupportDestinationsReachable() {
        enterSampleMode()
        rule.onNodeWithContentDescription("Open navigation menu").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("UNISA Student Guide").assertExists()
        rule.onNodeWithText("Request a module").assertExists()
        rule.onNodeWithText("Contact & support").assertExists()
        rule.onNodeWithText("UNISA Student Guide").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("UNISA Student Guide").assertExists()
    }

    @Test
    fun servicesContactScreenOpensAndBacksOut() {
        enterSampleMode()
        rule.onNodeWithContentDescription("Open navigation menu").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Contact & support").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("WhatsApp support").assertExists()

        systemBack()
        rule.onNodeWithText("Welcome back,").assertExists()
    }
    @Test
    fun sortDropdownClosesOnSelectionAndShowsChoice() {
        enterSampleMode()
        rule.onNodeWithContentDescription("Modules tab").performClick()
        rule.waitForIdle()

        // Open the sort dropdown via its selector
        rule.onNodeWithContentDescription("Sort: Recently updated").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("A to Z").assertExists()

        // Selecting an option closes the menu and shows the choice
        rule.onNodeWithText("A to Z").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Sort: A to Z").assertExists()
        rule.onNodeWithText("FOR3701").assertExists()
    }

    @Test
    fun rootExitRequiresSecondBackPress() {
        enterSampleMode()
        // First back at the home root arms the exit guard instead of finishing
        systemBack()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("Press back again to exit Student Module Hub").fetchSemanticsNodes().isNotEmpty()
        }
        // The app is still on the home screen
        rule.onNodeWithText("Welcome back,").assertExists()
    }
}
