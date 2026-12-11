package com.example.camellando.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.camellando.ui.components.FullscreenMediaViewerDialog
import com.example.camellando.ui.components.MediaThumbnail

private val PostDetailBlue = Color(0xFF9A6700)
private val PostDetailMuted = Color(0xFF64748B)
private val PostDetailBackground = Color(0xFFF5F7FB)

@Composable
fun ServicePostDetailScreen(
    viewModel: ServicePostDetailViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onProviderClick: (String) -> Unit,
    onStartChat: (String) -> Unit,
    onCotizar: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var mediaInViewer by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PostDetailBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
            }
            Text("Publicación", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }

        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PostDetailBlue)
            }

            state.post == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(state.errorMessage ?: "No se encontró esta publicación.", color = PostDetailMuted)
                Spacer(Modifier.height(12.dp))
                Button(onClick = viewModel::loadPost) { Text("Reintentar") }
            }

            else -> {
                val post = state.post!!
                val imageErrorMessage = state.imageErrorMessage
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Column {
                            Text(
                                "Fotos de la publicación",
                                color = Color(0xFF172B4D),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            when {
                                imageErrorMessage != null -> Text(
                                    imageErrorMessage,
                                    color = PostDetailMuted,
                                    fontSize = 13.sp
                                )
                                state.imageUrls.isEmpty() -> Text(
                                    "Esta publicación no tiene fotos.",
                                    color = PostDetailMuted,
                                    fontSize = 13.sp
                                )
                                else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(state.imageUrls) { imageUrl ->
                                        MediaThumbnail(
                                            url = imageUrl,
                                            contentDescription = "Foto o video de la publicación",
                                            modifier = Modifier
                                                .size(width = 300.dp, height = 220.dp)
                                                .clip(RoundedCornerShape(18.dp)),
                                            onClick = { mediaInViewer = imageUrl }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 1.dp
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Surface(
                                    color = Color(0xFFFFF4D6),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        post.category,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        color = PostDetailBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    post.title?.ifBlank { null } ?: post.category,
                                    color = Color(0xFF111827),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val description = post.description.orEmpty()
                                    .replace(Regex("\\n?Cobro:\\s*[^\\n]+", RegexOption.IGNORE_CASE), "")
                                    .trim()
                                if (description.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(description, color = PostDetailMuted, fontSize = 15.sp)
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    post.priceCents?.takeIf { it > 0 }
                                        ?.let { "Precio publicado: $${it / 100} ${post.currency}" }
                                        ?: "Precio: a cotizar",
                                    color = Color(0xFF16805D),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("Publicado: ${post.createdAt.take(10)}", color = PostDetailMuted, fontSize = 12.sp)
                            }
                        }
                    }

                    item {
                        val provider = state.provider
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(PostDetailBlue, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!state.providerAvatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = state.providerAvatarUrl,
                                                contentDescription = "Foto de perfil de ${provider?.displayName ?: "Prestador"}",
                                                modifier = Modifier.fillMaxSize().clickable {
                                                    mediaInViewer = state.providerAvatarUrl
                                                },
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Text(
                                                provider?.displayName?.firstOrNull()?.uppercase() ?: "P",
                                                color = Color.White,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            provider?.displayName?.ifBlank { null } ?: "Prestador",
                                            color = Color(0xFF111827),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = PostDetailMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                provider?.location?.ifBlank { null } ?: "Ecuador",
                                                color = PostDetailMuted,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { onProviderClick(post.providerId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PostDetailBlue),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text("Ver perfil", fontSize = 12.sp)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onStartChat(post.providerId) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Contactar")
                                }
                                Button(
                                    onClick = { onCotizar(post.id) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = PostDetailBlue),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Cotizar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    mediaInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, null) { mediaInViewer = null }
    }
}
