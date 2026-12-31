package com.materialapps.gallery.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.data.MediaPermissions

/** Resolves the current photo-read access state from the runtime permission grants. */
fun currentMediaAccess(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): MediaAccess {
    val hasReadImages = ContextCompat.checkSelfPermission(
        context,
        MediaPermissions.READ_MEDIA_IMAGES,
    ) == PackageManager.PERMISSION_GRANTED
    val hasVisualSelected = ContextCompat.checkSelfPermission(
        context,
        MediaPermissions.READ_MEDIA_VISUAL_USER_SELECTED,
    ) == PackageManager.PERMISSION_GRANTED
    val hasLegacyRead = ContextCompat.checkSelfPermission(
        context,
        MediaPermissions.READ_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
    return MediaPermissions.resolve(
        sdkInt = sdkInt,
        hasReadImages = hasReadImages,
        hasVisualSelected = hasVisualSelected,
        hasLegacyRead = hasLegacyRead,
    )
}

/** Current [access] plus a [refresh] callback that recomputes it on demand. */
data class MediaAccessHandle(
    val access: MediaAccess,
    val refresh: () -> Unit,
)

/**
 * Remembers the photo access state and refreshes it whenever the host resumes, so returning
 * from the system permission dialog or app settings updates the UI.
 */
@Composable
fun rememberMediaAccessHandle(): MediaAccessHandle {
    val context = LocalContext.current
    var access by remember { mutableStateOf(currentMediaAccess(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = currentMediaAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return MediaAccessHandle(
        access = access,
        refresh = { access = currentMediaAccess(context) },
    )
}

/** Opens this app's system details settings page so the user can change photo access. */
fun openAppSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
        context.startActivity(intent)
    }
}
