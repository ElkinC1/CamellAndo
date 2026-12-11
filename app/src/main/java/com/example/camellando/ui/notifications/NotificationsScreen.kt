package com.example.camellando.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val NotifBlue = Color(0xFF9A6700)
private val NotifBg = Color(0xFFF8FAFC)
private val NotifDark = Color(0xFF0F172A)
private val NotifMuted = Color(0xFF64748B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    onBack: () -> Unit,
    onOpenOffer: (String) -> Unit,
    onOpenPostComments: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var requestToDecline by remember { mutableStateOf<NotificationItemUi?>(null) }
    var declineReason by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(Color.White)) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Notificaciones",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = NotifDark
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = NotifDark
                            )
                        }
                    },
                    actions = {
                        if (state.unreadCount > 0) {
                            TextButton(onClick = viewModel::markAllAsRead) {
                                Icon(
                                    imageVector = Icons.Outlined.DoneAll,
                                    contentDescription = null,
                                    tint = NotifBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Leer todo", color = NotifBlue, fontSize = 12.sp)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Todas", "Ofertas", "Comentarios").forEach { filter ->
                        val selected = state.selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onFilterSelected(filter) },
                            label = { Text(filter, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NotifBlue,
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFFF1F5F9),
                                labelColor = Color(0xFF475569)
                            )
                        )
                    }
                }
            }
        },
        containerColor = NotifBg
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading && state.notifications.isEmpty() -> {
                    CircularProgressIndicator(
                        color = NotifBlue,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.filteredNotifications.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            color = Color(0xFFFFF4D6),
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = NotifBlue,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "No tienes notificaciones",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NotifDark
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Aquí aparecerán tus ofertas, contraofertas, comentarios y respuestas.",
                            fontSize = 13.sp,
                            color = NotifMuted
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.errorMessage?.let { err ->
                            item {
                                Surface(
                                    color = Color(0xFFFEE2E2),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = err,
                                        color = Color(0xFFB91C1C),
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        items(state.filteredNotifications, key = { it.id }) { item ->
                            NotificationCard(
                                item = item,
                                onAcceptContractRequest = { viewModel.respondToContractRequest(item, accepted = true) },
                                onDeclineContractRequest = {
                                    declineReason = ""
                                    requestToDecline = item
                                },
                                onClick = {
                                    viewModel.markAsRead(item)
                                    val relatedId = item.relatedId
                                    when {
                                        relatedId != null && (
                                            item.relatedType.equals("OFFER", ignoreCase = true) ||
                                                item.type.contains("OFFER", ignoreCase = true)
                                            ) -> onOpenOffer(relatedId)

                                        relatedId != null && (
                                            item.relatedType.equals("POST", ignoreCase = true) ||
                                                item.type.contains("COMMENT", ignoreCase = true)
                                            ) -> onOpenPostComments(relatedId)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    requestToDecline?.let { item ->
        AlertDialog(
            onDismissRequest = { requestToDecline = null },
            title = { Text("Declinar solicitud") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Indica al contratador por qué no aceptas la solicitud.")
                    OutlinedTextField(
                        value = declineReason,
                        onValueChange = { declineReason = it },
                        label = { Text("Motivo") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = declineReason.isNotBlank(),
                    onClick = {
                        viewModel.respondToContractRequest(item, accepted = false, reason = declineReason.trim())
                        requestToDecline = null
                    }
                ) { Text("Enviar motivo") }
            },
            dismissButton = {
                TextButton(onClick = { requestToDecline = null }) { Text("Volver") }
            }
        )
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItemUi,
    onAcceptContractRequest: () -> Unit,
    onDeclineContractRequest: () -> Unit,
    onClick: () -> Unit
) {
    val (icon, iconTint, iconBg) = notificationVisuals(item.type)
    val cardBg = if (item.isRead) Color.White else Color(0xFFFFF4D6)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isRead) 1.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = iconBg,
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        fontSize = 14.sp,
                        fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                        color = NotifDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.timeLabel,
                        fontSize = 11.sp,
                        color = NotifMuted
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = item.body,
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isPendingContractRequest) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Solicitud pendiente: indica si aceptas o declinas.",
                        fontSize = 12.sp,
                        color = NotifBlue
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onAcceptContractRequest) { Text("Aceptar") }
                        OutlinedButton(onClick = onDeclineContractRequest) { Text("Declinar") }
                    }
                }
            }

            if (!item.isRead) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(9.dp)
                        .background(NotifBlue, CircleShape)
                )
            }
        }
    }
}

private fun notificationVisuals(type: String): Triple<ImageVector, Color, Color> = when (type.uppercase()) {
    "CONTRACT_COMPLETION_REQUESTED", "CONTRACT_CANCELLATION_REQUESTED" ->
        Triple(Icons.Outlined.SyncAlt, Color(0xFF9A6700), Color(0xFFFFF4D6))
    "CONTRACT_COMPLETION_ACCEPTED", "CONTRACT_CANCELLATION_ACCEPTED" ->
        Triple(Icons.Outlined.CheckCircle, Color(0xFF059669), Color(0xFFECFDF5))
    "CONTRACT_REQUEST_DECLINED" ->
        Triple(Icons.Outlined.Close, Color(0xFFDC2626), Color(0xFFFEF2F2))
    "OFFER_RECEIVED" -> Triple(Icons.Outlined.LocalOffer, Color(0xFF9A6700), Color(0xFFFFF4D6))
    "COUNTER_OFFER_RECEIVED" -> Triple(Icons.Outlined.SyncAlt, Color(0xFF9A6700), Color(0xFFFFF4D6))
    "OFFER_ACCEPTED" -> Triple(Icons.Outlined.CheckCircle, Color(0xFF059669), Color(0xFFECFDF5))
    "OFFER_REJECTED" -> Triple(Icons.Outlined.Close, Color(0xFFDC2626), Color(0xFFFEF2F2))
    "POST_COMMENT", "COMMENT_REPLY" -> Triple(Icons.Outlined.ChatBubbleOutline, Color(0xFFD97706), Color(0xFFFFFBEB))
    else -> Triple(Icons.Outlined.NotificationsNone, Color(0xFF9A6700), Color(0xFFFFF4D6))
}
