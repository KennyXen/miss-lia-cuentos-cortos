package continental.valdez.miss_lia_v0.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.ui.creator.CreatorScreen
import continental.valdez.miss_lia_v0.ui.parental.ParentalGateScreen
import continental.valdez.miss_lia_v0.ui.parental.ParentalSettingsScreen
import continental.valdez.miss_lia_v0.ui.rest.RestTimeScreen
import continental.valdez.miss_lia_v0.ui.storyteller.StorytellerScreen

object Routes {
    const val CREATOR = "creator"

    /** HU-11: the three-second gate in front of the parental settings. */
    const val PARENTAL_GATE = "parental_gate"
    const val PARENTAL_SETTINGS = "parental_settings"

    /** HU-12: shown when the daily limit is over. */
    const val REST = "rest"

    /** `none` stands for a missing character, scene or ending. */
    const val NONE = "none"

    /** Saved-state flag the storyteller sets to empty the creator selection. */
    const val CLEAR_SELECTION = "clear_selection"

    const val STORYTELLER = "storyteller/{main}/{companion}/{scene}/{ending}"
    fun storyteller(choices: StoryChoices): String {
        val main = choices.characterIds.getOrNull(0) ?: NONE
        val companion = choices.characterIds.getOrNull(1) ?: NONE
        val scene = choices.sceneId ?: NONE
        val ending = choices.endingId ?: NONE
        return "storyteller/$main/$companion/$scene/$ending"
    }
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.CREATOR) {
        composable(Routes.CREATOR) { entry ->
            val clearSelection by entry.savedStateHandle
                .getStateFlow(Routes.CLEAR_SELECTION, false)
                .collectAsState()

            CreatorScreen(
                onPlay = { choices -> navController.navigate(Routes.storyteller(choices)) },
                onOpenParentalGate = { navController.navigate(Routes.PARENTAL_GATE) },
                onRestTime = { navController.navigate(Routes.REST) },
                clearSelection = clearSelection,
                onClearSelectionHandled = {
                    entry.savedStateHandle[Routes.CLEAR_SELECTION] = false
                },
            )
        }
        composable(
            route = Routes.STORYTELLER,
            arguments = listOf(
                navArgument("main") { type = NavType.StringType },
                navArgument("companion") { type = NavType.StringType },
                navArgument("scene") { type = NavType.StringType },
                navArgument("ending") { type = NavType.StringType },
            ),
        ) { entry ->
            val arguments = entry.arguments
            StorytellerScreen(
                mainId = arguments?.getString("main").orNone(),
                companionId = arguments?.getString("companion").orNone(),
                sceneId = arguments?.getString("scene").orNone(),
                endingId = arguments?.getString("ending").orNone(),
                onBack = { navController.popBackStack() },
                onFinish = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.CLEAR_SELECTION, true)
                    navController.popBackStack()
                },
                onOpenParentalGate = { navController.navigate(Routes.PARENTAL_GATE) },
            )
        }
        composable(Routes.REST) {
            RestTimeScreen(
                onOpenParentalGate = { navController.navigate(Routes.PARENTAL_GATE) },
                onBackToCreator = { navController.popBackStack() },
            )
        }
        composable(Routes.PARENTAL_GATE) {
            ParentalGateScreen(
                onUnlocked = {
                    navController.navigate(Routes.PARENTAL_SETTINGS) {
                        popUpTo(Routes.PARENTAL_GATE) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PARENTAL_SETTINGS) {
            ParentalSettingsScreen(
                onBack = { navController.popBackStack() },
                onBackToStories = {
                    if (!navController.popBackStack(Routes.CREATOR, inclusive = false)) {
                        navController.navigate(Routes.CREATOR) { launchSingleTop = true }
                    }
                },
            )
        }
    }
}

private fun String?.orNone(): String? =
    takeUnless { it.isNullOrBlank() || it == Routes.NONE }
