package com.materialapps.gallery.ui.nav

/** Top-level destinations of the bottom bar / navigation rail. */
enum class TopLevel(val key: String) {
    PHOTOS("photos"),
    ALBUMS("albums"),
    FAVORITES("favorites"),
    SETTINGS("settings");

    companion object {
        fun fromKey(key: String): TopLevel? = entries.firstOrNull { it.key == key }
    }
}

/** Which ordered photo list the viewer is paging through. */
enum class ViewerSource { PHOTOS, FAVORITES, ALBUM }

/**
 * Detail destinations pushed above the top-level shell. Each route has a stable string
 * [key] used to save and restore the navigation stack without Android dependencies.
 */
sealed interface DetailRoute {
    val key: String

    data object About : DetailRoute {
        override val key: String = "about"
    }

    data object Licenses : DetailRoute {
        override val key: String = "licenses"
    }

    data class Album(val bucketId: String) : DetailRoute {
        override val key: String = "album:$bucketId"
    }

    data class Viewer(
        val source: ViewerSource,
        val startIndex: Int,
        val albumId: String? = null,
    ) : DetailRoute {
        override val key: String = "viewer:${source.name}:$startIndex:${albumId ?: ""}"
    }

    companion object {
        private const val ALBUM_PREFIX = "album:"
        private const val VIEWER_PREFIX = "viewer:"
        private const val VIEWER_KEY = "viewer"

        fun fromKey(key: String): DetailRoute? = when {
            key == About.key -> About
            key == Licenses.key -> Licenses
            key.startsWith(ALBUM_PREFIX) -> Album(key.substring(ALBUM_PREFIX.length))
            key.startsWith(VIEWER_PREFIX) -> parseViewer(key)
            else -> null
        }

        private fun parseViewer(key: String): Viewer? {
            // Full key has the form viewer:<source>:<startIndex>:<albumId>. Limit 4 keeps any
            // ':' inside albumId in the last part.
            val parts = key.split(":", limit = 4)
            if (parts.size != 4 || parts[0] != VIEWER_KEY) return null
            val source = ViewerSource.entries.firstOrNull { it.name == parts[1] } ?: return null
            val startIndex = parts[2].toIntOrNull() ?: return null
            if (startIndex < 0) return null
            return Viewer(source, startIndex, parts[3].ifEmpty { null })
        }
    }
}

/**
 * Pure navigation state: a top-level destination plus a stack of detail routes shown above
 * the shell. [toKeys] / [fromKeys] serialize the state for `rememberSaveable`.
 */
data class NavState(
    val top: TopLevel = TopLevel.PHOTOS,
    val details: List<DetailRoute> = emptyList(),
) {
    val currentDetail: DetailRoute?
        get() = details.lastOrNull()

    val canGoBack: Boolean
        get() = details.isNotEmpty()

    /** Switches the top-level destination; always clears the detail stack. */
    fun selectTop(level: TopLevel): NavState = NavState(top = level)

    /** Pushes a detail route on top of the detail stack. */
    fun push(route: DetailRoute): NavState = copy(details = details + route)

    /** Pops the top detail route, or returns null when at the top-level root. */
    fun back(): NavState? =
        if (details.isEmpty()) null else copy(details = details.dropLast(1))

    /** Serializable keys, top-level destination first. */
    fun toKeys(): List<String> = listOf(top.key) + details.map { it.key }

    companion object {
        /**
         * Restores a state saved by [toKeys]. Returns null when the list is null/empty, the
         * first key is not a [TopLevel], or any detail key is not a valid [DetailRoute].
         */
        fun fromKeys(keys: List<String>?): NavState? {
            if (keys.isNullOrEmpty()) return null
            val top = TopLevel.fromKey(keys.first()) ?: return null
            val details = ArrayList<DetailRoute>(keys.size - 1)
            for (index in 1 until keys.size) {
                val route = DetailRoute.fromKey(keys[index]) ?: return null
                details.add(route)
            }
            return NavState(top, details)
        }
    }
}
