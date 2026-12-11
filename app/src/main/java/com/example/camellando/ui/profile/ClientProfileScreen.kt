package com.example.camellando.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.camellando.ui.components.FullscreenMediaViewerDialog

private val ClientBlue = Color(0xFF9A6700)
private val ClientGray = Color(0xFF64748B)

@Composable
fun ClientProfileScreen(
    viewModel: ClientProfileViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSignOut: () -> Unit = {},
    isSigningOut: Boolean = false,
    signOutError: String? = null,
    onViewDetail: (String) -> Unit = {},
    onEditProfile: () -> Unit = {},
    onPrivacySecurity: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var avatarInViewer by remember { mutableStateOf<String?>(null) }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val profile = state.profile
    val initials = profile?.displayName.orEmpty().split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString("")
    Column(
        modifier
            .fillMaxSize()
            .background(Color(0xFFF7F9FC))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Volver",
                    tint = Color(0xFF334155)
                )
            }

            if (state.isOwnProfile) {
                ProfileSettingsMenu(
                    onSignOut = onSignOut,
                    isSigningOut = isSigningOut,
                    errorMessage = signOutError,
                    onEditProfile = onEditProfile,
                    onPrivacySecurity = onPrivacySecurity
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .padding(top = 3.dp)
                    .size(104.dp)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(
                                Color(0xFFC68E17),
                                Color(0xFF805500)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!state.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.avatarUrl,
                        contentDescription = "Foto de perfil",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable { avatarInViewer = state.avatarUrl },
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        initials.ifBlank { "U" },
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(25.dp)
                        .background(
                            if (profile?.accountStatus == com.example.camellando.data.model.AccountStatus.DEACTIVATED) {
                                Color(0xFF9CA3AF)
                            } else {
                                Color(0xFF10B981)
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = "Estado de cuenta",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                profile?.displayName ?: if (state.isLoading) "Cargando perfil..." else "Perfil de cliente",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111827)
            )

            val visibleLocation = if (state.showLocationOnProfile) profile?.location else null
            Text(
                listOfNotNull(
                    if (profile != null) {
                        if (profile.accountStatus == com.example.camellando.data.model.AccountStatus.ACTIVE) {
                            "Cuenta activa"
                        } else {
                            "Cuenta inactiva"
                        }
                    } else null,
                    visibleLocation
                ).joinToString(" • ").ifBlank { state.errorMessage ?: "Información de tu cuenta" },
                fontSize = 12.sp,
                color = ClientGray
            )

            profile?.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = bio,
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp)
                )
            }

            /* Temporalmente oculto mientras se revisa la presentación de la calificación.
            Spacer(Modifier.height(16.dp))

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 1.dp
            ) {
                Column(
                    Modifier.padding(
                        horizontal = 22.dp,
                        vertical = 10.dp
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val rating = state.averageRating
                    Text(
                        if (rating == null) "☆☆☆☆☆" else buildString {
                            for (star in 1..5) append(if (star <= rating.toInt()) "★" else "☆")
                        },
                        color = Color(0xFFF4B51C),
                        fontSize = 24.sp
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            rating?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "—",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827)
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(
                            if (state.reviews.isEmpty()) "Sin calificaciones" else "/ 5.0 • ${state.reviews.size} evaluaciones",
                            fontSize = 12.sp,
                            color = ClientGray
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            RecentReviews(reviews = state.reviews)

            Spacer(Modifier.height(12.dp))
            */

            ContractHistorySection(
                contracts = state.contracts,
                onContractClick = viewModel::selectContract
            )
        }
    }

    state.selectedContract?.let { contract ->
        ContractDetailDialog(
            contract = contract,
            isOwnProfile = state.isOwnProfile,
            isUpdating = state.isUpdatingContract,
            errorMessage = state.contractActionError,
            onDismiss = viewModel::dismissContractDetail,
            onFinalize = viewModel::finalizeContract,
            onCancel = viewModel::cancelContract,
            onRespondToRequest = { _, _ -> },
            onViewCounterpartProfile = { userId ->
                viewModel.dismissContractDetail()
                onViewDetail(userId)
            }
        )
    }
    avatarInViewer?.let { url ->
        FullscreenMediaViewerDialog(url, "image/*") { avatarInViewer = null }
    }
}
