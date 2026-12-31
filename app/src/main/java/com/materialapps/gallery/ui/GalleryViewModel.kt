package com.materialapps.gallery.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.materialapps.gallery.data.AppSettings
import com.materialapps.gallery.data.FavoritesCodec
import com.materialapps.gallery.data.GalleryRepository
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.data.SettingsKeys
import com.materialapps.gallery.data.SettingsMapper
import com.materialapps.gallery.data.SharedPrefsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Photo list load state exposed by [GalleryViewModel]. */
sealed interface PhotosState {
    data object Idle : PhotosState
    data object Loading : PhotosState
    data class Ready(val photos: List<Photo>) : PhotosState
    data object Error : PhotosState
}

/**
 * App-level state holder: persisted settings and favorites, MediaStore photos, and the
 * shared thumbnail loader. Media access is pushed in from the UI via [onAccessChanged].
 */
class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SharedPrefsStore(application)
    private val repository = GalleryRepository(application.contentResolver)
    val images: ImageLoader = ImageLoader(application.contentResolver)

    private val _settings = MutableStateFlow(SettingsMapper.read(store))
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _favoriteIds = MutableStateFlow(
        FavoritesCodec.decode(store.getString(SettingsKeys.FAVORITES)),
    )
    val favoriteIds: StateFlow<Set<Long>> = _favoriteIds.asStateFlow()

    private val _photos = MutableStateFlow<PhotosState>(PhotosState.Idle)
    val photos: StateFlow<PhotosState> = _photos.asStateFlow()

    private var loadJob: Job? = null
    private var lastLoadedAtMillis = 0L
    private var lastAccess: MediaAccess? = null

    /** Applies [transform] to the current settings, persists them, and updates [settings]. */
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        SettingsMapper.write(store, updated)
        _settings.value = updated
    }

    /** Toggles [id] in the locally persisted favorites set. */
    fun toggleFavorite(id: Long) {
        val current = _favoriteIds.value
        val updated = if (id in current) current - id else current + id
        store.putString(SettingsKeys.FAVORITES, FavoritesCodec.encode(updated))
        _favoriteIds.value = updated
    }

    /** Reacts to a new media access state: clears photos when denied, loads otherwise. */
    fun onAccessChanged(access: MediaAccess, forceReload: Boolean = false) {
        val previous = lastAccess
        lastAccess = access
        if (access == MediaAccess.DENIED) {
            loadJob?.cancel()
            loadJob = null
            _photos.value = PhotosState.Idle
            return
        }
        val changed = previous != access
        if (changed) {
            // A result from the old access level may still land; drop it before reloading.
            loadJob?.cancel()
            loadJob = null
        }
        if (forceReload ||
            changed ||
            _photos.value is PhotosState.Idle ||
            _photos.value is PhotosState.Error
        ) {
            // Access-level changes drop stale data; same-access forced reloads keep Ready.
            refresh(force = true, clearExisting = changed && previous != null)
        }
    }

    /** Refreshes photos on resume when access is available and the cache window has passed. */
    fun onResume() {
        val access = lastAccess
        if (access == null || access == MediaAccess.DENIED) return
        refresh(force = false)
    }

    /**
     * Loads photos from MediaStore unless already loading or within the refresh window. A forced
     * reload cancels and restarts an active job; [clearExisting] drops a previous Ready list.
     */
    fun refresh(force: Boolean, clearExisting: Boolean = false) {
        val access = lastAccess
        if (access == null || access == MediaAccess.DENIED) return
        if (loadJob?.isActive == true) {
            if (!force) return
            loadJob?.cancel()
            loadJob = null
        }
        if (!force &&
            _photos.value is PhotosState.Ready &&
            System.currentTimeMillis() - lastLoadedAtMillis < RefreshWindowMillis
        ) {
            return
        }
        // Keep an existing result visible while a background reload runs; only show Loading
        // (and fall back to Error on failure) when there is no list to keep.
        val hadData = !clearExisting && _photos.value is PhotosState.Ready
        if (!hadData) {
            _photos.value = PhotosState.Loading
        }
        loadJob = viewModelScope.launch {
            runCatching { repository.loadPhotos() }
                .onSuccess { loaded ->
                    _photos.value = PhotosState.Ready(loaded)
                    lastLoadedAtMillis = System.currentTimeMillis()
                }
                .onFailure { error ->
                    // A cancelled load (access revoked) must not overwrite Idle with Error.
                    if (error is CancellationException) throw error
                    if (!hadData) {
                        _photos.value = PhotosState.Error
                    }
                }
        }
    }

    /** Retries a failed load unconditionally. */
    fun retry() = refresh(force = true)

    companion object {
        const val RefreshWindowMillis = 30_000L
    }
}
