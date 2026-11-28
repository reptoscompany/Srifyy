package fr.spotifeur.presentation.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.preferences.AppSettings
import fr.spotifeur.presentation.screens.AlbumDetailScreen
import fr.spotifeur.presentation.screens.ArtistDetailScreen
import fr.spotifeur.presentation.screens.ConvertScreen
import fr.spotifeur.presentation.screens.EqualizerScreen
import fr.spotifeur.presentation.screens.GoogleSignInScreen
import fr.spotifeur.presentation.screens.HistoryScreen
import fr.spotifeur.presentation.screens.HomeScreen
import fr.spotifeur.presentation.screens.LibraryScreen
import fr.spotifeur.presentation.screens.PlaylistDetailScreen
import fr.spotifeur.presentation.screens.SearchScreen
import fr.spotifeur.presentation.screens.SettingsCategoryScreen
import fr.spotifeur.presentation.screens.SettingsScreen
import fr.spotifeur.ui.glass.LocalGlassMotion
import java.net.URLDecoder

internal fun isTopLevelTabSwitch(fromRoute: String?, toRoute: String?): Boolean {
    val fromIndex = mainRootRouteIndex(fromRoute) ?: return false
    val toIndex = mainRootRouteIndex(toRoute) ?: return false
    return fromIndex != toIndex
}

@Composable
fun AppNavigation(
    model: SpotifeurModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
    onSearchBarActiveChange: (Boolean) -> Unit,
) {
    // The tab chosen in the settings applies at the next start, not while navigating.
    val defaultTab = remember { model.ui.settings.value.defaultTab }
    val motion = LocalGlassMotion.current

    val forwardEnter = remember(motion) { glassForwardEnter(motion) }
    val forwardExit = remember(motion) { glassForwardExit(motion) }
    val backEnter = remember(motion) { glassBackEnter(motion) }
    val backExit = remember(motion) { glassBackExit(motion) }
    val tabEnter = remember(motion) { glassTabEnter(motion) }
    val tabExit = remember(motion) { glassTabExit(motion) }

    NavHost(
        navController = navController,
        startDestination = when (defaultTab) {
            AppSettings.TAB_SEARCH -> Screen.Search.route
            AppSettings.TAB_LIBRARY -> Screen.Library.route
            else -> Screen.Home.route
        },
        enterTransition = { forwardEnter },
        exitTransition = { forwardExit },
        popEnterTransition = { backEnter },
        popExitTransition = { backExit },
    ) {
        composable(
            Screen.Home.route,
            enterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else forwardEnter
            },
            exitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else forwardExit
            },
            popEnterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else backEnter
            },
            popExitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else backExit
            },
        ) { HomeScreen(model, navController, paddingValues) }
        composable(
            Screen.Search.route,
            enterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else forwardEnter
            },
            exitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else forwardExit
            },
            popEnterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else backEnter
            },
            popExitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else backExit
            },
        ) { SearchScreen(model, navController, paddingValues, onSearchBarActiveChange) }
        composable(
            Screen.Library.route,
            enterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else forwardEnter
            },
            exitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else forwardExit
            },
            popEnterTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabEnter else backEnter
            },
            popExitTransition = {
                if (isTopLevelTabSwitch(initialState.destination.route, targetState.destination.route)) tabExit else backExit
            },
        ) { LibraryScreen(model, navController, paddingValues) }
        composable(Screen.Settings.route) { SettingsScreen(model, navController) }
        composable(Screen.History.route) { HistoryScreen(model, navController) }
        composable(Screen.GoogleSignIn.route) { GoogleSignInScreen(model, navController) }
        composable(
            Screen.Convert.route,
            arguments = listOf(navArgument("playlistId") { type = NavType.StringType }, navArgument("target") { type = NavType.StringType }),
        ) { entry ->
            val id = decodeRouteArg(entry.arguments?.getString("playlistId").orEmpty())
            ConvertScreen(model, navController, id, entry.arguments?.getString("target").orEmpty())
        }
        composable(Screen.Equalizer.route) { EqualizerScreen(navController = navController, playerViewModel = model.ui) }
        composable(
            Screen.SettingsCategory.route,
            arguments = listOf(navArgument("categoryId") { type = NavType.StringType }),
        ) { entry -> SettingsCategoryScreen(model, navController, entry.arguments?.getString("categoryId").orEmpty()) }
        composable(
            Screen.PlaylistDetail.route,
            arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
        ) { entry ->
            val id = decodeRouteArg(entry.arguments?.getString("playlistId").orEmpty())
            PlaylistDetailScreen(model, navController, id)
        }
        composable(
            Screen.AlbumDetail.route,
            arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
        ) { entry -> AlbumDetailScreen(model, navController, entry.arguments?.getLong("albumId") ?: -1L) }
        composable(
            Screen.ArtistDetail.route,
            arguments = listOf(navArgument("artistId") { type = NavType.LongType }),
        ) { entry -> ArtistDetailScreen(model, navController, entry.arguments?.getLong("artistId") ?: -1L) }
    }
}

internal fun decodeRouteArg(raw: String): String =
    runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
