package com.example.camellando.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.compose.ui.text.style.TextAlign

/** Visor local para medios remotos; la URL se obtiene desde el ViewModel/repositorio correspondiente. */
@Composable
fun FullscreenMediaViewerDialog(
    url: String,
    mimeType: String?,
    onDismiss: () -> Unit
) {
    val resolvedMimeType = inferMediaMimeType(url, mimeType)
    if (resolvedMimeType.startsWith("image/")) {
        FullscreenPhotoViewerDialog(photos = listOf(url), onDismiss = onDismiss)
        return
    }
    if (!resolvedMimeType.startsWith("video/")) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { context ->
                    VideoView(context).apply {
                        setVideoURI(Uri.parse(url))
                        setMediaController(MediaController(context).also { it.setAnchorView(this) })
                        setOnPreparedListener { it.start() }
                    }
                },
                update = { view -> if (view.tag != url) {
                    view.tag = url
                    view.setVideoURI(Uri.parse(url))
                    view.setOnPreparedListener { it.start() }
                } },
                onRelease = { it.stopPlayback() },
                modifier = Modifier.fillMaxWidth().height(280.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar visor", tint = Color.White)
            }
        }
    }
}

fun inferMediaMimeType(url: String, mimeType: String? = null): String {
    if (!mimeType.isNullOrBlank() && mimeType != "application/octet-stream") return mimeType
    val extension = Uri.parse(url.substringBefore('?')).lastPathSegment
        ?.substringAfterLast('.', "")
        ?.lowercase()
    return when (extension) {
        "mp4", "m4v" -> "video/mp4"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/*"
    }
}

@Composable
fun MediaThumbnail(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    mimeType: String? = null,
    onClick: (() -> Unit)? = null
) {
    if (inferMediaMimeType(url, mimeType).startsWith("video/")) {
        Box(
            modifier = modifier.background(Color.Black).let { base ->
                if (onClick != null) base.clickable(onClick = onClick) else base
            },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir video", tint = Color.White)
                Text("Tocar para reproducir", color = Color.White, textAlign = TextAlign.Center)
            }
        }
    } else {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
    }
}

