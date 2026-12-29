package com.medcy1.wateros.launcher.model

import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

data class AppItem(
    val packageName: String,
    val label: String,
    /** Rasterised once at load so tiles and the screen draw synchronously. */
    val icon: ImageBitmap,
    val banner: ImageBitmap?,
    val launchIntent: Intent?,
    /** Average colour of the icon, used for banner-less tiles and the ambient house light. */
    val tint: Color,
)
