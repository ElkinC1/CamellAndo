package com.example.camellando.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.UserRole
import com.example.camellando.ui.components.FullscreenMediaViewerDialog
import com.example.camellando.ui.components.MediaThumbnail

private val PortfolioBackground = Color(0xFFF3F4F6)
private val PortfolioBlue = Color(0xFF9A6700)
private val PortfolioText = Color(0xFF172B4D)
private val PortfolioMuted = Color(0xFF64748B)

@Composable
fun ProviderDetailScreen(
    modifier: Modifier = Modifier,
    viewModel: ProviderCvViewModel = hiltViewModel(),
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PortfolioBackground)
    ) {
        PortfolioTopBar(onBack = onBack)

        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PortfolioBlue)
            }
        } else if (uiState.profile?.role != UserRole.PROVIDER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Las cuentas de cliente no tienen portafolio de publicaciones.",
                    color = PortfolioMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp)
            ) {
                Spacer(Modifier.height(12.dp))

                uiState.profile?.let { profile ->
                    PortfolioProviderHeader(profile = profile)
                    Spacer(Modifier.height(18.dp))
                    PortfolioExperience(profile = profile)
                    Spacer(Modifier.height(18.dp))
                }

                PortfolioWorkGallery(
                    items = uiState.portfolioItems,
                    errorMessage = uiState.portfolioErrorMessage
                )
                Spacer(Modifier.height(18.dp))

                PortfolioProjects(
                    posts = uiState.posts,
                    reviews = uiState.reviews
                )
            }
        }
    }
}

@Composable
private fun PortfolioTopBar(
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PortfolioBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Regresar al perfil",
                tint = PortfolioMuted
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "PORTAFOLIO PROFESIONAL",
            fontSize = 12.sp,
            color = PortfolioMuted,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun PortfolioProviderHeader(profile: Profile) {
    val displayName = profile.displayName.ifBlank { "Proveedor" }
    val initial = displayName.trim().firstOrNull()?.uppercase() ?: "P"
    val profession = profile.occupation?.ifBlank { null }
        ?: profile.bio?.ifBlank { null }
        ?: "Servicios generales"
    val location = profile.location?.ifBlank { null } ?: "Ecuador"
    val isAvailable = profile.accountStatus == AccountStatus.ACTIVE

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PortfolioBlue),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = PortfolioText
            )

            Text(
                text = profession,
                fontSize = 12.sp,
                color = PortfolioBlue
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = PortfolioMuted,
                    modifier = Modifier.size(13.dp)
                )

                Spacer(Modifier.width(2.dp))

                Text(
                    text = location,
                    fontSize = 11.sp,
                    color = PortfolioMuted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isAvailable) Color(0xFF10B981) else PortfolioMuted)
                )

                Spacer(Modifier.width(5.dp))

                Text(
                    text = if (isAvailable) "Disponible" else "Inactivo",
                    fontSize = 11.sp,
                    color = if (isAvailable) Color(0xFF059669) else PortfolioMuted
                )
            }
        }
    }
}

@Composable
private fun PortfolioExperience(profile: Profile) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Conocimiento / Experiencia",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PortfolioText
                )

                profile.experienceYears?.takeIf { it.isNotBlank() }?.let { exp ->
                    Surface(
                        color = Color(0xFFFFF4D6),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = exp,
                            fontSize = 10.sp,
                            color = PortfolioBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = profile.bio?.ifBlank { null }
                    ?: "Especialista en ${profile.occupation?.ifBlank { null } ?: "servicios profesionales"}.",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = PortfolioMuted
            )

            profile.occupation?.takeIf { it.isNotBlank() }?.let { occ ->
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = Color(0xFFF1F5F9)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    occ.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { tag ->
                        ExperienceTag(tag)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExperienceTag(text: String) {
    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(7.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            fontSize = 10.sp,
            color = PortfolioText
        )
    }
}

@Composable
private fun PortfolioWorkGallery(
    items: List<ProviderPortfolioItem>,
    errorMessage: String?
) {
    var mediaInViewer by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Trabajos del portafolio",
            modifier = Modifier.padding(horizontal = 18.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = PortfolioText
        )
        Spacer(Modifier.height(10.dp))

        if (items.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Text(
                    text = errorMessage ?: "Aún no hay trabajos agregados al portafolio.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    color = if (errorMessage == null) PortfolioMuted else Color(0xFFB91C1C)
                )
            }
        } else {
            items.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PortfolioText
                        )
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = PortfolioMuted
                            )
                        }
                        if (item.imageUrls.isEmpty()) {
                            Text(
                                text = "Este trabajo todavía no tiene fotos.",
                                fontSize = 12.sp,
                                color = PortfolioMuted
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item.imageUrls.forEach { imageUrl ->
                                    MediaThumbnail(
                                        url = imageUrl,
                                        contentDescription = "Foto o video de ${item.title}",
                                        modifier = Modifier
                                            .size(width = 210.dp, height = 150.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFE5E7EB)),
                                        onClick = { mediaInViewer = imageUrl }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontSize = 12.sp,
                    color = Color(0xFFB91C1C)
                )
            }
        }
    }
    mediaInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, null) { mediaInViewer = null }
    }
}

@Composable
private fun PortfolioProjects(
    posts: List<ProviderPostItem>,
    reviews: List<ProviderReviewItem>
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "Historial de Trabajos",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = PortfolioText
            )
        }

        Spacer(Modifier.height(10.dp))

        if (posts.isEmpty() && reviews.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Text(
                    text = "Aún no hay trabajos ni reseñas registradas.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    color = PortfolioMuted
                )
            }
        } else {
            posts.forEachIndexed { index, post ->
                val relatedReview = reviews.getOrNull(index)
                ProjectCard(post = post, review = relatedReview)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ProjectCard(
    post: ProviderPostItem,
    review: ProviderReviewItem?
) {
    var mediaInViewer by remember { mutableStateOf<String?>(null) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (!post.imageUrl.isNullOrBlank()) {
                MediaThumbnail(
                    url = post.imageUrl,
                    contentDescription = post.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE5E7EB)),
                    onClick = { mediaInViewer = post.imageUrl }
                )
                Spacer(Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = post.category.uppercase(),
                    fontSize = 10.sp,
                    color = PortfolioMuted
                )

                Surface(
                    color = Color(0xFFFFF7E6),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = if (review != null) "★ ${review.rating}.0" else post.priceLabel,
                        color = Color(0xFFB77900),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = post.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PortfolioText
            )

            if (post.description.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = post.description,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = PortfolioMuted
                )
            }

            if (review != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = Color(0xFFF1F5F9)
                )
                Text(
                    text = "“${review.comment}”",
                    fontSize = 12.sp,
                    color = PortfolioText
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Reseña de ${review.reviewerName}",
                    fontSize = 10.sp,
                    color = PortfolioMuted
                )
            }
        }
    }
    mediaInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, null) { mediaInViewer = null }
    }
}
