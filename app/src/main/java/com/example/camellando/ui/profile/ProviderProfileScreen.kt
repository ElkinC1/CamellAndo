package com.example.camellando.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.camellando.ui.components.FullscreenMediaViewerDialog
import com.example.camellando.ui.components.MediaThumbnail
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale

private val ProfileBlue = Color(0xFF9A6700)
private val ProfileText = Color(0xFF111827)
private val ProfileGray = Color(0xFF6B7280)
private val ProfileGold = Color(0xFFF59E0B)

@Composable
fun ProviderProfileScreen(
    modifier: Modifier = Modifier,
    cvViewModel: ProviderCvViewModel,
    onBack: (() -> Unit)? = null,
    onStartChat: (String) -> Unit = {},
    onRequestQuote: (String) -> Unit = {},
    onNavigateToPortfolio: () -> Unit = {},
    onSignOut: () -> Unit = {},
    isSigningOut: Boolean = false,
    signOutError: String? = null,
    onEditProfile: () -> Unit = {},
    onPrivacySecurity: () -> Unit = {}
) {
    val context = LocalContext.current
    val cvState by cvViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, cvViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) cvViewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val selectCv = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) cvViewModel.uploadCv(uri, context.contentResolver)
    }
    LaunchedEffect(cvState.cvUrl) {
        val url = cvState.cvUrl ?: return@LaunchedEffect
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            android.widget.Toast.makeText(context, "No se pudo abrir el CV.", android.widget.Toast.LENGTH_LONG).show()
        }
        cvViewModel.onCvUrlHandled()
    }
    if (cvState.isLoading && cvState.profile == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFFF3F4F6))
        ) {
            onBack?.let {
                IconButton(
                    onClick = it,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = ProfileText
                    )
                }
            }
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        return
    }

    if (cvState.profile == null && cvState.errorMessage != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFFF3F4F6))
                .padding(20.dp)
        ) {
            onBack?.let {
                IconButton(
                    onClick = it,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = ProfileText
                    )
                }
            }
            Text(
                text = cvState.errorMessage ?: "No se pudo cargar el perfil.",
                color = ProfileGray,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF3F4F6))
            .verticalScroll(rememberScrollState())
    ) {
        cvState.profile?.let {
            ProviderHeader(
                profile = it,
                avatarUrl = cvState.avatarUrl,
                averageRating = cvState.averageRating,
                reviewCount = cvState.reviews.size,
                showLocationOnProfile = cvState.showLocationOnProfile,
                isOwnProfile = cvState.isOwnProfile,
                onBack = onBack,
                onSignOut = onSignOut,
                isSigningOut = isSigningOut,
                signOutError = signOutError,
                onEditProfile = onEditProfile,
                onPrivacySecurity = onPrivacySecurity
            )
        }
        if (!cvState.isOwnProfile) {
            Button(
                onClick = { cvState.profile?.id?.let(onStartChat) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                enabled = !cvState.isLoading
            ) {
                Text("Enviar mensaje")
            }
            OutlinedButton(
                onClick = { cvState.profile?.id?.let(onRequestQuote) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                enabled = !cvState.isLoading
            ) {
                Text("Solicitar cotización")
            }
        }
        ProviderCvCard(
            state = cvState,
            onSelectCv = { selectCv.launch("application/pdf") },
            onOpenCv = { cvViewModel.openCv() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        PortfolioSummary(
            items = cvState.portfolioItems,
            errorMessage = cvState.portfolioErrorMessage,
            onViewPortfolio = onNavigateToPortfolio
        )
        Spacer(Modifier.height(12.dp))
        if (cvState.isOwnProfile) {
            ContractHistorySection(
                contracts = cvState.contracts,
                onContractClick = cvViewModel::selectContract
            )
            Spacer(Modifier.height(12.dp))
        }
        RecentReviews(reviews = cvState.reviews)
        Spacer(Modifier.height(12.dp))
        ProviderPosts(
            providerName = cvState.profile?.displayName?.ifBlank { null } ?: "Proveedor",
            posts = cvState.posts
        )
    }

    cvState.selectedContract?.let { contract ->
        ContractDetailDialog(
            contract = contract,
            isOwnProfile = cvState.isOwnProfile,
            isUpdating = cvState.isUpdatingContract,
            errorMessage = cvState.contractActionError,
            onDismiss = cvViewModel::dismissContractDetail,
            onFinalize = { _, _ -> },
            onCancel = {},
            onRespondToRequest = cvViewModel::respondToContractRequest,
            onViewCounterpartProfile = { /* No hay navegación de perfil disponible desde esta pantalla */ }
        )
    }

}

@Composable
private fun ProviderCvCard(
    state: ProviderCvUiState,
    onSelectCv: () -> Unit,
    onOpenCv: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Currículum", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ProfileText)
            Text(
                when {
                    state.isOwnProfile && state.hasCv -> "Tienes un CV guardado. Puedes abrirlo o reemplazarlo."
                    state.isOwnProfile -> "Agrega tu CV en PDF para complementar tu perfil."
                    state.hasCv -> "Puedes consultar el CV en PDF de este trabajador."
                    else -> "Este trabajador aún no ha subido su CV."
                },
                fontSize = 14.sp,
                color = ProfileGray
            )
            if (state.isLoading || state.isUploading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            if (state.hasCv || state.isOwnProfile) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.hasCv) OutlinedButton(onClick = onOpenCv, enabled = !state.isUploading) {
                        Text("Ver CV")
                    }
                    if (state.isOwnProfile) {
                        Button(
                            onClick = onSelectCv,
                            enabled = state.canManageCv && !state.isLoading && !state.isUploading
                        ) {
                            Text(if (state.hasCv) "Reemplazar CV" else "Subir CV")
                        }
                    }
                }
            }
            state.errorMessage?.let { Text(it, color = Color(0xFFB91C1C), fontSize = 13.sp) }
            state.successMessage?.let { Text(it, color = Color(0xFF15803D), fontSize = 13.sp) }
            if (state.isOwnProfile) {
                Text("Formato PDF, máximo 10 MB.", color = ProfileGray, fontSize = 12.sp)
            }
        }
    }
}
@Composable
private fun ProviderHeader(
    profile: com.example.camellando.data.model.Profile,
    avatarUrl: String?,
    averageRating: Double?,
    reviewCount: Int,
    showLocationOnProfile: Boolean,
    isOwnProfile: Boolean,
    onBack: (() -> Unit)?,
    onSignOut: () -> Unit,
    isSigningOut: Boolean,
    signOutError: String?,
    onEditProfile: () -> Unit,
    onPrivacySecurity: () -> Unit
) {
    var avatarInViewer by remember { mutableStateOf<String?>(null) }
    val priceRange = if (profile.minPrice != null && profile.maxPrice != null) {
        "\$${profile.minPrice} - \$${profile.maxPrice}"
    } else {
        "Rango de precios no definido"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        // Portada: por ahora usamos un fondo gris.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(125.dp)
                .background(Color(0xFFD9D9D9))
        )

        onBack?.let {
            IconButton(
                onClick = it,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = ProfileText
                )
            }
        }

        if (isOwnProfile) {
            ProfileSettingsMenu(
                onSignOut = onSignOut,
                isSigningOut = isSigningOut,
                errorMessage = signOutError,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 4.dp, end = 8.dp),
                onEditProfile = onEditProfile,
                onPrivacySecurity = onPrivacySecurity
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 69.dp)
                .padding(horizontal = 20.dp)
        ) {
            // Avatar del prestador (imagen real o iniciales).
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .border(
                        width = 2.dp,
                        color = Color(0xFF087E99),
                        shape = CircleShape
                    )
                    .background(Color.White, CircleShape)
                    .padding(4.dp)
                    .background(
                        color = Color(0xFFFFF8E8),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "Foto de perfil",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable { avatarInViewer = avatarUrl },
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = profile.displayName
                            .split(" ")
                            .take(2)
                            .mapNotNull { it.firstOrNull() }
                            .joinToString(""),
                        color = ProfileBlue,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nombre del prestador.
            Text(
                text = profile.displayName,
                fontSize = 25.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = ProfileText
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Oficio.
            Text(
                text = profile.occupation ?: "Oficio no definido",
                fontSize = 17.sp,
                color = ProfileText
            )

            // Rango de precios.
            Text(
                text = priceRange,
                fontSize = 17.sp,
                color = ProfileText
            )

            // Ciudad o zona de cobertura.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = "Ciudad",
                    tint = ProfileGray,
                    modifier = Modifier.size(18.dp)
                )

                Text(
                    text = if (isOwnProfile && !showLocationOnProfile) {
                        "Ubicación oculta"
                    } else {
                        profile.location ?: "Ubicación no definida"
                    },
                    fontSize = 16.sp,
                    color = ProfileText
                )
            }

            profile.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bio,
                    fontSize = 14.sp,
                    color = ProfileGray,
                    lineHeight = 20.sp
                )
            }

            // Estado del prestador.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .background(
                            color = if (profile.accountStatus == com.example.camellando.data.model.AccountStatus.ACTIVE) {
                                Color(0xFF16A34A)
                            } else {
                                Color(0xFF9CA3AF)
                            },
                            shape = CircleShape
                        )
                )

                Text(
                    text = if (profile.accountStatus == com.example.camellando.data.model.AccountStatus.ACTIVE) "Activo" else "Inactivo",
                    fontSize = 16.sp,
                    color = if (profile.accountStatus == com.example.camellando.data.model.AccountStatus.ACTIVE) {
                        Color(0xFF15803D)
                    } else {
                        ProfileGray
                    }
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Calificación y número de reseñas.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = "Calificación",
                    tint = ProfileGold,
                    modifier = Modifier.size(23.dp)
                )

                Text(
                    text = averageRating?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "—",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ProfileText
                )

                Text(
                    text = if (reviewCount > 0) "($reviewCount reseñas)" else "(sin calificaciones)",
                    fontSize = 15.sp,
                    color = ProfileGray
                )
            }
        }
    }
    avatarInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, "image/*") { avatarInViewer = null }
    }
}


@Composable
private fun PortfolioSummary(
    items: List<ProviderPortfolioItem>,
    errorMessage: String?,
    onViewPortfolio: () -> Unit = {}
) {
    androidx.compose.material3.Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Portafolio",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProfileText
                )

                androidx.compose.material3.TextButton(
                    onClick = onViewPortfolio
                ) {
                    Text(
                        text = "Ver portafolio",
                        color = ProfileBlue,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items.forEach { item ->
                            if (item.imageUrls.isEmpty()) {
                                PortfolioImage(item, null)
                            } else {
                                item.imageUrls.forEach { imageUrl ->
                                    PortfolioImage(item, imageUrl)
                                }
                            }
                    }
                }
            } else {
                Text(
                    text = errorMessage ?: "Aún no hay trabajos agregados al portafolio.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontSize = 14.sp,
                    color = if (errorMessage == null) ProfileGray else Color(0xFFB91C1C)
                )
            }

            if (items.isNotEmpty() && errorMessage != null) {
                Text(
                    text = errorMessage,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    fontSize = 13.sp,
                    color = Color(0xFFB91C1C)
                )
            }
        }
    }
}

@Composable
private fun PortfolioImage(
    item: ProviderPortfolioItem,
    imageUrl: String?
) {
    var mediaInViewer by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.width(155.dp)
    ) {
        if (imageUrl != null) {
            MediaThumbnail(
                url = imageUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(105.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE5E7EB)),
                onClick = { mediaInViewer = imageUrl }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(105.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE5E7EB)),
                contentAlignment = Alignment.Center
            ) {
                Text("Sin imagen", fontSize = 12.sp, color = ProfileGray)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            fontSize = 13.sp,
            color = ProfileText,
            fontWeight = FontWeight.Medium
        )
        if (item.description.isNotBlank()) {
            Text(
                text = item.description,
                fontSize = 12.sp,
                color = ProfileGray,
                maxLines = 2
            )
        }
    }
    mediaInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, null) { mediaInViewer = null }
    }
}


@Composable
fun RecentReviews(
    reviews: List<ProviderReviewItem> = emptyList(),
    onViewAll: () -> Unit = {}
) {
    androidx.compose.material3.Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            // Título
            Text(
                text = "Reseñas recientes",
                modifier = Modifier.padding(horizontal = 16.dp),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = ProfileText
            )

            Spacer(Modifier.height(8.dp))

            if (reviews.isEmpty()) {
                Text(
                    text = "Aún no hay reseñas registradas.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    fontSize = 14.sp,
                    color = ProfileGray
                )
            } else {
                // Lista de reseñas reales
                reviews.forEachIndexed { index, review ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = review.reviewerName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ProfileText
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(review.rating) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Outlined.Star,
                                    contentDescription = null,
                                    tint = ProfileGold,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Spacer(Modifier.width(6.dp))

                            Text(
                                text = "${review.rating}/5",
                                fontSize = 13.sp,
                                color = ProfileGray
                            )
                        }

                        if (review.comment.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))

                            Text(
                                text = review.comment,
                                fontSize = 14.sp,
                                color = ProfileText,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    if (index < reviews.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = Color(0xFFE5E7EB)
                        )
                    }
                }
            }

            // Enlace inferior
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.TextButton(
                    onClick = onViewAll
                ) {
                    Text(
                        text = "Ver todas las reseñas",
                        color = ProfileBlue,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
@Composable
private fun ProviderPosts(
    providerName: String,
    posts: List<ProviderPostItem>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        Text(
            text = "Publicaciones",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = ProfileText,
            modifier = Modifier.padding(
                horizontal = 20.dp,
                vertical = 16.dp
            )
        )

        if (posts.isEmpty()) {
            Text(
                text = "Aún no tienes publicaciones registradas.",
                fontSize = 14.sp,
                color = ProfileGray,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        } else {
            posts.forEach { post ->
                ProviderPostCard(providerName = providerName, post = post)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}


@Composable
private fun ProviderPostCard(
    providerName: String,
    post: ProviderPostItem
) {
    var mediaInViewer by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            // Nombre del prestador y fecha
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            Color(0xFFFFF8E8),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = providerName
                            .split(" ")
                            .take(2)
                            .mapNotNull { it.firstOrNull() }
                            .joinToString(""),
                        color = ProfileBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column {
                    Text(
                        text = providerName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ProfileText
                    )

                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = "${post.createdAt} • ${post.priceLabel}",
                        fontSize = 12.sp,
                        color = ProfileGray
                    )
                }
            }

            // Título y descripción de la publicación
            if (post.title.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = post.title,
                    modifier = Modifier.padding(horizontal = 14.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ProfileText
                )
            }

            if (post.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = post.description,
                    modifier = Modifier.padding(horizontal = 14.dp),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = ProfileText
                )
            }

            // Galería de imágenes reales
            if (post.imageUrls.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    post.imageUrls.forEachIndexed { index, url ->
                        MediaThumbnail(
                            url = url,
                            contentDescription = "Imagen o video ${index + 1} de la publicación",
                            modifier = Modifier
                                .width(230.dp)
                                .height(170.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFE5E7EB)),
                            onClick = { mediaInViewer = url }
                        )
                    }
                }
            }
        }
    }
    mediaInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, null) { mediaInViewer = null }
    }
}

