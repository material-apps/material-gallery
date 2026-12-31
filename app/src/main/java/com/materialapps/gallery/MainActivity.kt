package com.materialapps.gallery

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.materialapps.gallery.ui.GalleryRoot

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Android 12L and older: apply the stored in-app language before the activity
        // inflates. Android 13+ applies the platform LocaleManager choice instead.
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            GalleryRoot()
        }
    }
}
