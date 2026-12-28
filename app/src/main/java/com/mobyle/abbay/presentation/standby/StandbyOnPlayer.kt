package com.mobyle.abbay.presentation.standby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.mobyle.abbay.infra.navigation.NavigationItem
import com.mobyle.abbay.presentation.booklist.LibraryPlayerDependencies
import com.mobyle.abbay.presentation.booklist.LibraryPlayerHost

@Composable
internal fun StandbyOnPlayer(
    standby: PlayerStandby,
    player: LibraryPlayerDependencies,
    host: LibraryPlayerHost,
    navController: NavHostController,
) {
    val entry by navController.currentBackStackEntryAsState()
    val settings by player.viewModel.appSettings.collectAsState()
    val showsText by player.readAlongViewModel.textToggle.showsText.collectAsState()
    val isOnLibrary = entry?.destination?.route == NavigationItem.BookList.route
    val isReadingAlong = settings.readAlongEnabled && showsText
    val isPlayerShown = host.presentation.isOpen && isOnLibrary && !isReadingAlong
    DisposableEffect(standby, isPlayerShown) {
        standby.isPlayerShown = isPlayerShown
        onDispose { standby.isPlayerShown = false }
    }
}
