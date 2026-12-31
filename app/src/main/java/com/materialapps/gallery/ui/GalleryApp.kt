package com.materialapps.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.materialapps.gallery.R
import com.materialapps.gallery.data.AppSettings
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.ui.nav.DetailRoute
import com.materialapps.gallery.ui.nav.NavState
import com.materialapps.gallery.ui.nav.TopLevel
import com.materialapps.gallery.ui.nav.ViewerSource
import com.materialapps.gallery.ui.nav.viewerPhotos
import com.materialapps.gallery.ui.screens.AboutScreen
import com.materialapps.gallery.ui.screens.AlbumDetailScreen
import com.materialapps.gallery.ui.screens.AlbumsScreen
import com.materialapps.gallery.ui.screens.AlbumsTwoPane
import com.materialapps.gallery.ui.screens.FavoritesScreen
import com.materialapps.gallery.ui.screens.LicensesScreen
import com.materialapps.gallery.ui.screens.PhotosScreen
import com.materialapps.gallery.ui.screens.SettingsScreen
import com.materialapps.gallery.ui.screens.ViewerScreen

/** Saves the navigation stack as its route keys list for `rememberSaveable`. */
private val NavStateSaver = listSaver<NavState, String>(
    save = { it.toKeys() },
    restore = { keys -> NavState.fromKeys(keys) ?: NavState() },
)

private fun forwardContentTransform(): ContentTransform =
    (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
        scaleIn(
            tween(420, easing = FastOutSlowInEasing),
            initialScale = 0.94f,
        )) togetherWith
        (fadeOut(tween(420, easing = FastOutSlowInEasing)) +
            scaleOut(
                tween(420, easing = FastOutSlowInEasing),
                targetScale = 0.98f,
            ))

private fun backContentTransform(): ContentTransform =
    (fadeIn(tween(360, easing = FastOutSlowInEasing)) +
        scaleIn(
            tween(360, easing = FastOutSlowInEasing),
            initialScale = 0.98f,
        )) togetherWith
        (fadeOut(tween(360, easing = FastOutSlowInEasing)) +
            scaleOut(
                tween(360, easing = FastOutSlowInEasing),
                targetScale = 0.94f,
            ))

private fun tabContentTransform(): ContentTransform =
    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
        fadeOut(tween(180, easing = FastOutSlowInEasing))

/**
 * Navigable app shell: hosts the top-level destinations inside a compact bottom bar or a
 * medium+ navigation rail, each with a shared small top app bar titled by the selected
 * destination, and pushes detail routes above the shell with the collection fade+scale route
 * transitions (STYLE.md §10).
 *
 * Every top-level destination and detail route renders its real screen.
 */
@Composable
fun GalleryApp(
    viewModel: GalleryViewModel,
    access: MediaAccess,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photosState by viewModel.photos.collectAsState()
    val settings by viewModel.settings.collectAsState()
    // Used by the Favorites tab and the Viewer route.
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    var nav by rememberSaveable(stateSaver = NavStateSaver) { mutableStateOf(NavState()) }
    var selectedAlbumId by rememberSaveable { mutableStateOf<String?>(null) }
    val windowSize = rememberWindowSize()
    val navMode = navModeFor(windowSize)

    val onGridSizeChange: (GridSize) -> Unit = { new ->
        viewModel.updateSettings { it.copy(gridSize = new) }
    }

    val selectTop: (TopLevel) -> Unit = { level -> nav = nav.selectTop(level) }
    val backFrom: (DetailRoute) -> Unit = { from ->
        // Only pop when [from] is still on top so a double-tap during the exit
        // transition cannot pop the route below it as well.
        if (nav.currentDetail == from) nav = nav.back() ?: nav
    }

    BackHandler(enabled = nav.canGoBack) {
        nav = nav.back() ?: nav
    }

    // The page color paints the root behind the fade+scale transitions, so the window
    // background cannot flash through while screens swap.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        AnimatedContent(
            targetState = nav,
            transitionSpec = {
                when {
                    targetState.details.size > initialState.details.size ->
                        forwardContentTransform()

                    targetState.details.size < initialState.details.size ->
                        backContentTransform()

                    targetState.top != initialState.top -> tabContentTransform()

                    else -> forwardContentTransform()
                }
            },
            label = "gallery-route",
            modifier = Modifier.fillMaxSize(),
        ) { state ->
            val detail = state.currentDetail
            if (detail == null) {
                TopLevelShell(
                    currentTab = state.top,
                    navMode = navMode,
                    onSelectTop = selectTop,
                    photosState = photosState,
                    settings = settings,
                    onSettingsChange = { updated -> viewModel.updateSettings { updated } },
                    onOpenAbout = { nav = nav.push(DetailRoute.About) },
                    access = access,
                    favoriteIds = favoriteIds,
                    images = viewModel.images,
                    onRequestAccess = onRequestAccess,
                    onOpenSettings = onOpenSettings,
                    onManageAccess = onRequestAccess,
                    onRetry = viewModel::retry,
                    onPhotoClick = { index ->
                        nav = nav.push(DetailRoute.Viewer(ViewerSource.PHOTOS, index))
                    },
                    onAlbumClick = { bucketId ->
                        nav = nav.push(DetailRoute.Album(bucketId))
                    },
                    onFavoritePhotoClick = { index ->
                        nav = nav.push(DetailRoute.Viewer(ViewerSource.FAVORITES, index))
                    },
                    windowSize = windowSize,
                    onAlbumPhotoClick = { albumId, index ->
                        nav = nav.push(DetailRoute.Viewer(ViewerSource.ALBUM, index, albumId))
                    },
                    selectedAlbumId = selectedAlbumId,
                    onSelectAlbum = { selectedAlbumId = it },
                    gridSize = settings.gridSize,
                    onGridSizeChange = onGridSizeChange,
                )
            } else {
                when (detail) {
                    DetailRoute.About -> AboutScreen(
                        onBack = { backFrom(detail) },
                        onOpenLicenses = { nav = nav.push(DetailRoute.Licenses) },
                    )

                    DetailRoute.Licenses -> LicensesScreen(
                        onBack = { backFrom(detail) },
                    )

                    is DetailRoute.Album -> AlbumDetailScreen(
                        albumId = detail.bucketId,
                        access = access,
                        photosState = photosState,
                        images = viewModel.images,
                        onRequestAccess = onRequestAccess,
                        onOpenSettings = onOpenSettings,
                        onRetry = viewModel::retry,
                        onPhotoClick = { index ->
                            nav = nav.push(
                                DetailRoute.Viewer(ViewerSource.ALBUM, index, detail.bucketId),
                            )
                        },
                        onBack = { backFrom(detail) },
                        gridSize = settings.gridSize,
                        onGridSizeChange = onGridSizeChange,
                    )

                    is DetailRoute.Viewer -> {
                        val readyPhotos = (photosState as? PhotosState.Ready)?.photos.orEmpty()
                        val viewerList = remember(
                            readyPhotos,
                            favoriteIds,
                            detail.source,
                            detail.albumId,
                        ) {
                            viewerPhotos(
                                source = detail.source,
                                photos = readyPhotos,
                                favoriteIds = favoriteIds,
                                albumId = detail.albumId,
                            )
                        }
                        // The Favorites viewer has no photos left once the last favorite is
                        // removed: return to Favorites instead of showing "unavailable".
                        // PHOTOS/ALBUM viewers keep their unavailable state.
                        LaunchedEffect(detail.source, photosState, viewerList) {
                            if (detail.source == ViewerSource.FAVORITES &&
                                photosState is PhotosState.Ready &&
                                viewerList.isEmpty()
                            ) {
                                backFrom(detail)
                            }
                        }
                        ViewerScreen(
                            photos = viewerList,
                            startIndex = detail.startIndex,
                            images = viewModel.images,
                            favoriteIds = favoriteIds,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onBack = { backFrom(detail) },
                            photosState = photosState,
                            onRetry = viewModel::retry,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Top-level destination shell: shared small top app bar plus bottom [NavigationBar] on
 * compact windows, or [NavigationRail] beside the app bar and content on medium and wider
 * windows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopLevelShell(
    currentTab: TopLevel,
    navMode: NavMode,
    onSelectTop: (TopLevel) -> Unit,
    photosState: PhotosState,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenAbout: () -> Unit,
    access: MediaAccess,
    favoriteIds: Set<Long>,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onManageAccess: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onAlbumClick: (String) -> Unit,
    onFavoritePhotoClick: (Int) -> Unit,
    windowSize: WindowSize,
    onAlbumPhotoClick: (String, Int) -> Unit,
    selectedAlbumId: String?,
    onSelectAlbum: (String?) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (navMode) {
        NavMode.BAR -> Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(topLevelTitleRes(currentTab)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    TopLevelBarItems(currentTab = currentTab, onSelectTop = onSelectTop)
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
            ) {
                TopLevelContent(
                    tab = currentTab,
                    photosState = photosState,
                    settings = settings,
                    onSettingsChange = onSettingsChange,
                    onOpenAbout = onOpenAbout,
                    access = access,
                    favoriteIds = favoriteIds,
                    images = images,
                    onRequestAccess = onRequestAccess,
                    onOpenSettings = onOpenSettings,
                    onManageAccess = onManageAccess,
                    onRetry = onRetry,
                    onPhotoClick = onPhotoClick,
                    onAlbumClick = onAlbumClick,
                    onFavoritePhotoClick = onFavoritePhotoClick,
                    windowSize = windowSize,
                    onAlbumPhotoClick = onAlbumPhotoClick,
                    selectedAlbumId = selectedAlbumId,
                    onSelectAlbum = onSelectAlbum,
                    gridSize = gridSize,
                    onGridSizeChange = onGridSizeChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        NavMode.RAIL -> Row(modifier = modifier.fillMaxSize()) {
            NavigationRail(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Start + WindowInsetsSides.Vertical,
                    ),
                ),
            ) {
                TopLevelRailItems(currentTab = currentTab, onSelectTop = onSelectTop)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(topLevelTitleRes(currentTab)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.End + WindowInsetsSides.Bottom,
                            ),
                        ),
                ) {
                    TopLevelContent(
                        tab = currentTab,
                        photosState = photosState,
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        onOpenAbout = onOpenAbout,
                        access = access,
                        favoriteIds = favoriteIds,
                        images = images,
                        onRequestAccess = onRequestAccess,
                        onOpenSettings = onOpenSettings,
                        onManageAccess = onManageAccess,
                        onRetry = onRetry,
                        onPhotoClick = onPhotoClick,
                        onAlbumClick = onAlbumClick,
                        onFavoritePhotoClick = onFavoritePhotoClick,
                        windowSize = windowSize,
                        onAlbumPhotoClick = onAlbumPhotoClick,
                        selectedAlbumId = selectedAlbumId,
                        onSelectAlbum = onSelectAlbum,
                        gridSize = gridSize,
                        onGridSizeChange = onGridSizeChange,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** Renders the selected top-level destination. */
@Composable
private fun TopLevelContent(
    tab: TopLevel,
    photosState: PhotosState,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenAbout: () -> Unit,
    access: MediaAccess,
    favoriteIds: Set<Long>,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onManageAccess: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onAlbumClick: (String) -> Unit,
    onFavoritePhotoClick: (Int) -> Unit,
    windowSize: WindowSize,
    onAlbumPhotoClick: (String, Int) -> Unit,
    selectedAlbumId: String?,
    onSelectAlbum: (String?) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        TopLevel.PHOTOS -> PhotosScreen(
            photosState = photosState,
            access = access,
            images = images,
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onManageAccess = onManageAccess,
            onRetry = onRetry,
            onPhotoClick = onPhotoClick,
            gridSize = gridSize,
            onGridSizeChange = onGridSizeChange,
            modifier = modifier,
        )

        TopLevel.ALBUMS -> if (isAlbumsTwoPane(windowSize)) {
            AlbumsTwoPane(
                access = access,
                photosState = photosState,
                images = images,
                onRequestAccess = onRequestAccess,
                onOpenSettings = onOpenSettings,
                onRetry = onRetry,
                onPhotoClick = onAlbumPhotoClick,
                selectedAlbumId = selectedAlbumId,
                onSelectAlbum = onSelectAlbum,
                gridSize = gridSize,
                onGridSizeChange = onGridSizeChange,
                modifier = modifier,
            )
        } else {
            AlbumsScreen(
                access = access,
                photosState = photosState,
                images = images,
                onRequestAccess = onRequestAccess,
                onOpenSettings = onOpenSettings,
                onRetry = onRetry,
                onAlbumClick = onAlbumClick,
                modifier = modifier,
            )
        }

        TopLevel.FAVORITES -> FavoritesScreen(
            access = access,
            photosState = photosState,
            favoriteIds = favoriteIds,
            images = images,
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            onPhotoClick = onFavoritePhotoClick,
            gridSize = gridSize,
            onGridSizeChange = onGridSizeChange,
            modifier = modifier,
        )

        TopLevel.SETTINGS -> SettingsScreen(
            settings = settings,
            onSettingsChange = onSettingsChange,
            onOpenAbout = onOpenAbout,
            modifier = modifier,
        )
    }
}

@StringRes
private fun topLevelTitleRes(top: TopLevel): Int = when (top) {
    TopLevel.PHOTOS -> R.string.tab_photos
    TopLevel.ALBUMS -> R.string.tab_albums
    TopLevel.FAVORITES -> R.string.tab_favorites
    TopLevel.SETTINGS -> R.string.tab_settings
}

@Composable
private fun RowScope.TopLevelBarItems(
    currentTab: TopLevel,
    onSelectTop: (TopLevel) -> Unit,
) {
    TopLevel.entries.forEach { level ->
        NavigationBarItem(
            selected = currentTab == level,
            onClick = { onSelectTop(level) },
            icon = {
                Icon(
                    painter = painterResource(level.iconRes()),
                    contentDescription = null,
                )
            },
            label = {
                Text(
                    text = stringResource(topLevelTitleRes(level)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

@Composable
private fun ColumnScope.TopLevelRailItems(
    currentTab: TopLevel,
    onSelectTop: (TopLevel) -> Unit,
) {
    TopLevel.entries.forEach { level ->
        NavigationRailItem(
            selected = currentTab == level,
            onClick = { onSelectTop(level) },
            icon = {
                Icon(
                    painter = painterResource(level.iconRes()),
                    contentDescription = null,
                )
            },
            label = {
                Text(
                    text = stringResource(topLevelTitleRes(level)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

private fun TopLevel.iconRes(): Int = when (this) {
    TopLevel.PHOTOS -> R.drawable.ic_photo_library
    TopLevel.ALBUMS -> R.drawable.ic_photo_album
    TopLevel.FAVORITES -> R.drawable.ic_favorite
    TopLevel.SETTINGS -> R.drawable.ic_settings
}
