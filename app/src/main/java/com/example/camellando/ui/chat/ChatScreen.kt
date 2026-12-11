package com.example.camellando.ui.chat

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import com.example.camellando.ui.components.BottomNavigationBar
import com.example.camellando.ui.navigation.Screen
import com.example.camellando.ui.components.FullscreenMediaViewerDialog
import coil.compose.AsyncImage

private val PrimaryBlue = Color(0xFF9A6700)
private val BackgroundGray = Color(0xFFF8FAFC)
private val TextDark = Color(0xFF0F172A)
private val TextMuted = Color(0xFF64748B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = hiltViewModel(),
    navController: NavController? = null,
    onNavigate: (Screen) -> Unit = {},
    onBack: (() -> Unit)? = null,
    onOpenUserProfile: (String) -> Unit = {},
    onQuote: (String) -> Unit = {},
    unreadMessagesCount: Int = 0
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeChat = uiState.chats.find { it.id == uiState.selectedChatId }
    var mediaInViewer by remember { mutableStateOf<Pair<String, String?>?>(null) }

    if (activeChat != null) {
        // Conversation Detail View
        ChatDetailView(
            chat = activeChat,
            messages = uiState.activeMessages,
            isSending = uiState.isSending,
            lastSentMessageId = uiState.lastSentMessageId,
            errorMessage = uiState.errorMessage,
            onBack = viewModel::cerrarChat,
            onOpenUserProfile = onOpenUserProfile,
            onQuote = onQuote,
            onSendMessage = viewModel::enviarMensaje,
            onEditMessage = viewModel::editarMensaje,
            onDeleteMessage = viewModel::eliminarMensaje,
            onSendAttachment = { uri, caption ->
                viewModel.enviarAdjunto(uri, context.contentResolver, caption)
            },
            onOpenAttachment = { path, mimeType ->
                viewModel.obtenerUrlAdjunto(path) { url ->
                    if (url != null && (mimeType?.startsWith("image/") == true || mimeType?.startsWith("video/") == true)) {
                        mediaInViewer = url to mimeType
                    } else if (url != null) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                setDataAndType(Uri.parse(url), mimeType ?: "*/*")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        }
                    }
                }
            },
            onGetAttachmentUrl = { path, callback -> viewModel.obtenerUrlAdjunto(path, callback) }
        )
        mediaInViewer?.let { (url, mimeType) ->
            FullscreenMediaViewerDialog(url, mimeType) { mediaInViewer = null }
        }
    } else {
        // Chat List View
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Mensajes",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextDark
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Regresar",
                                    tint = TextMuted
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
            },
            bottomBar = {
                if (navController != null) {
                    BottomNavigationBar(navController = navController, unreadMessagesCount = unreadMessagesCount)
                } else {
                    BottomNavigationBar(
                        currentRoute = Screen.Chat.route,
                        onNavigate = onNavigate,
                        unreadMessagesCount = unreadMessagesCount
                    )
                }
            },
            containerColor = BackgroundGray
        ) { paddingValues ->
            when {
                uiState.isLoading || uiState.isOpeningChat -> {
                    Box(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                    }
                }
                uiState.chats.isEmpty() -> {
                    Box(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "Aún no tienes conversaciones.",
                            color = TextMuted,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(uiState.chats, key = { it.id }) { chat ->
                            ChatItemCard(
                                chat = chat,
                                onClick = { viewModel.seleccionarChat(chat.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatItemCard(
    chat: ChatPreviewItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center
            ) {
                if (!chat.otherUserAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = chat.otherUserAvatarUrl,
                        contentDescription = "Foto de perfil de ${chat.otherUserName}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = chat.otherUserName.split(" ").mapNotNull { it.firstOrNull() }.joinToString("").take(2),
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = chat.otherUserName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextDark,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = chat.time,
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = chat.profession,
                    fontSize = 12.sp,
                    color = PrimaryBlue
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chat.lastMessage,
                        fontSize = 13.sp,
                        color = TextMuted,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )

                    if (chat.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge(containerColor = PrimaryBlue) {
                            Text(text = chat.unreadCount.toString(), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatDetailView(
    chat: ChatPreviewItem,
    messages: List<ChatMessageItem>,
    isSending: Boolean,
    lastSentMessageId: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onQuote: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onSendAttachment: (Uri, String) -> Unit,
    onOpenAttachment: (String, String?) -> Unit,
    onGetAttachmentUrl: (String, (String?) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    val photoVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { onSendAttachment(it, textInput) } }
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { onSendAttachment(it, textInput) } }
    var messageToEdit by remember { mutableStateOf<ChatMessageItem?>(null) }
    var editText by remember { mutableStateOf("") }
    var messageToDelete by remember { mutableStateOf<ChatMessageItem?>(null) }
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(lastSentMessageId) {
        if (lastSentMessageId != null) textInput = ""
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(15_000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE2E8F0)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!chat.otherUserAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = chat.otherUserAvatarUrl,
                                    contentDescription = "Foto de perfil de ${chat.otherUserName}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = chat.otherUserName.split(" ").mapNotNull { it.firstOrNull() }.joinToString("").take(2),
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.clickable { onOpenUserProfile(chat.otherUserId) }) {
                            Text(
                                text = chat.otherUserName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = chat.profession,
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { onQuote(chat.otherUserId) }) {
                        Text("Cotizar", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar",
                            tint = TextMuted
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                tonalElevation = 4.dp,
                modifier = Modifier.imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        IconButton(onClick = { attachmentMenuExpanded = true }, enabled = !isSending) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Adjuntar archivo", tint = PrimaryBlue)
                        }
                        DropdownMenu(expanded = attachmentMenuExpanded, onDismissRequest = { attachmentMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Foto o video") },
                                onClick = {
                                    attachmentMenuExpanded = false
                                    photoVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Documento o audio") },
                                onClick = {
                                    attachmentMenuExpanded = false
                                    documentPicker.launch(arrayOf("*/*"))
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Escribe un mensaje...", color = TextMuted) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank() && !isSending) {
                                onSendMessage(textInput.trim())
                            }
                        },
                        enabled = !isSending,
                        modifier = Modifier
                            .size(48.dp)
                            .background(PrimaryBlue, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar",
                            tint = Color.White
                        )
                    }
                }
            }
        },
        containerColor = BackgroundGray
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (errorMessage != null) {
                item(key = "chat_error") {
                    Text(
                        errorMessage,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        color = Color(0xFFB91C1C),
                        fontSize = 12.sp
                    )
                }
            }
            items(messages, key = { it.id }) { message ->
                val hasReply = messages.any {
                    !it.isFromMe && it.createdAtMillis >= message.createdAtMillis
                }
                val canManage = message.isFromMe &&
                    !message.isDeleted &&
                    message.createdAtMillis > 0L &&
                    currentTimeMillis >= message.createdAtMillis &&
                    currentTimeMillis - message.createdAtMillis <= 30 * 60 * 1000L &&
                    !hasReply
                MessageBubble(
                    message = message,
                    canManage = canManage,
                    onEdit = {
                        messageToEdit = message
                        editText = message.text
                    },
                    onDelete = { messageToDelete = message },
                    onOpenAttachment = {
                        message.attachmentPath?.let { onOpenAttachment(it, message.attachmentMimeType) }
                    },
                    onGetAttachmentUrl = onGetAttachmentUrl
                )
            }
        }
    }

    messageToEdit?.let { message ->
        AlertDialog(
            onDismissRequest = { messageToEdit = null },
            title = { Text("Editar mensaje") },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditMessage(message.id, editText)
                        messageToEdit = null
                    },
                    enabled = editText.isNotBlank()
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { messageToEdit = null }) { Text("Cancelar") }
            }
        )
    }

    messageToDelete?.let { message ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text("Eliminar mensaje") },
            text = { Text("El mensaje se reemplazará por ‘Mensaje eliminado’. ¿Continuar?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMessage(message.id)
                        messageToDelete = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageItem,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenAttachment: () -> Unit,
    onGetAttachmentUrl: (String, (String?) -> Unit) -> Unit
) {
    val isMe = message.isFromMe
    val context = LocalContext.current
    var attachmentUrl by remember(message.attachmentPath) { mutableStateOf<String?>(null) }
    var menuExpanded by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(message.attachmentPath) {
        if (!message.isDeleted) message.attachmentPath?.let { path ->
            onGetAttachmentUrl(path) { attachmentUrl = it }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Surface(
            color = if (isMe) PrimaryBlue else Color.White,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.attachmentPath != null && !message.isDeleted) {
                    val mime = message.attachmentMimeType.orEmpty()
                    if (mime.startsWith("image/") && attachmentUrl != null) {
                        AsyncImage(
                            model = attachmentUrl,
                            contentDescription = message.attachmentName ?: "Imagen adjunta",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenAttachment)
                        )
                    } else if (mime.startsWith("video/") && attachmentUrl != null) {
                        AndroidView(
                            factory = { viewContext ->
                                VideoView(viewContext).apply {
                                    setVideoURI(Uri.parse(attachmentUrl))
                                    setMediaController(MediaController(viewContext).also { it.setAnchorView(this) })
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(210.dp).clickable(onClick = onOpenAttachment)
                        )
                    }
                    Text(
                        text = "📎 ${message.attachmentName ?: "Archivo adjunto"}",
                        fontSize = 13.sp,
                        color = if (isMe) Color.White else TextDark,
                        modifier = Modifier.clickable(onClick = onOpenAttachment),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.text.isNotBlank() && message.text != message.attachmentName) Spacer(Modifier.height(4.dp))
                }
                if (message.text.isNotBlank() && (message.attachmentPath == null || message.text != message.attachmentName || message.isDeleted)) {
                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    color = if (isMe) Color.White else TextDark
                )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEdited && !message.isDeleted) {
                        Text("editado", fontSize = 9.sp, color = if (isMe) Color.White.copy(.7f) else TextMuted)
                    }
                    Text(
                        text = message.timestamp,
                        fontSize = 10.sp,
                        color = if (isMe) Color.White.copy(alpha = 0.7f) else TextMuted
                    )
                    if (isMe) {
                        Text(
                            text = if (message.isDelivered) "✓✓" else "✓",
                            fontSize = 11.sp,
                            color = when {
                                message.isRead -> Color(0xFF8DE1FF)
                                message.isDelivered -> Color.White.copy(alpha = .7f)
                                else -> Color.White.copy(alpha = .7f)
                            }
                        )
                    }
                }
            }
        }
        if (canManage) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Acciones del mensaje", tint = TextMuted)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar") },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}
