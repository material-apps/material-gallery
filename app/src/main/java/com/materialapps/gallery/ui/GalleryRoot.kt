package com.materialapps.gallery.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialapps.gallery.MaterialGalleryTheme
import com.materialapps.gallery.PreloadGalleryFont
import com.materialapps.gallery.data.MediaPermissions

/**
 * Root of the Material Gallery UI: observes settings from [GalleryViewModel], applies the
 * app theme, wires the media-access permission launcher and lifecycle refresh hooks, and
 * delegates rendering to [GalleryApp]. System bar styling is handled by [MaterialGalleryTheme].
 */
@Composable
fun GalleryRoot(viewModel: GalleryViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsState()

    val context = LocalContext.current
    val accessHandle = rememberMediaAccessHandle()
    val access = accessHandle.access
    val accessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        accessHandle.refresh()
        viewModel.onAccessChanged(currentMediaAccess(context), forceReload = true)
    }
    val requestAccess: () -> Unit = {
        accessLauncher.launch(
            MediaPermissions.required(Build.VERSION.SDK_INT).toTypedArray(),
        )
    }
    val openSettings: () -> Unit = { openAppSettings(context) }

    LaunchedEffect(access) {
        viewModel.onAccessChanged(access)
    }

    // The read state changes whenever the app resumes (permission dialog closed, returning
    // from app settings), so refresh the photo cache window on every ON_RESUME as well.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MaterialGalleryTheme(
        themeSeedArgb = settings.themeSeedArgb,
        dynamicColor = settings.dynamicColor,
        darkMode = settings.darkMode,
    ) {
        PreloadGalleryFont()
        GalleryApp(
            viewModel = viewModel,
            access = access,
            onRequestAccess = requestAccess,
            onOpenSettings = openSettings,
        )
    }
}
