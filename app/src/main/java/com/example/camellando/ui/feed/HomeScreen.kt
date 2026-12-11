package com.example.camellando.ui.feed

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.camellando.ui.components.BottomNavigationBar
import com.example.camellando.ui.components.FullscreenPhotoViewerDialog
import com.example.camellando.ui.components.FullscreenMediaViewerDialog
import com.example.camellando.ui.components.MediaThumbnail
import com.example.camellando.ui.components.inferMediaMimeType
import com.example.camellando.ui.navigation.Screen
import com.example.camellando.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    navController: NavController? = null,
    onNavigateToCreatePost: () -> Unit = {},
    onNavigateToDetail: (String) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToMyProfile: () -> Unit = onNavigateToProfile,
    onNavigateToProviderProfile: (String) -> Unit = {},
    onContactarProveedor: (String) -> Unit = {},
    onNavigateToChat: () -> Unit = {},
    onNavigateToOfferReceived: () -> Unit = {},
    unreadMessagesCount: Int = 0,
    unreadNotificationsCount: Int = 0,
    onRefreshNotifications: () -> Unit = {},
    onNavigate: (Screen) -> Unit = { screen ->
        when (screen) {
            Screen.Chat -> onNavigateToChat()
            Screen.Search -> onNavigateToSearch()
            Screen.MyProfile -> onNavigateToMyProfile()
            Screen.OfferReceived -> onNavigateToOfferReceived()
            else -> {}
        }
    }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Recargar feed automáticamente al regresar de Crear Publicación o de otra pantalla
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.cargarFeed(forzar = true)
                onRefreshNotifications()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    HomeContent(
        uiState = uiState,
        navController = navController,
        onRefresh = {
            viewModel.cargarFeed(forzar = true)
            onRefreshNotifications()
        },
        onPestañaSelected = viewModel::onPestañaSelected,
        onCategoriaSelected = viewModel::onCategoriaSelected,
        onToggleGuardar = viewModel::toggleGuardarServicio,
        onToggleLike = viewModel::toggleLikeServicio,
        onDoubleTapLike = viewModel::darLikePorDobleToque,
        onOpenReacciones = viewModel::abrirReaccionesPost,
        onCerrarReacciones = viewModel::cerrarReaccionesPost,
        onOpenComments = viewModel::abrirComentarios,
        onCerrarComentarios = viewModel::cerrarComentarios,
        onComentarioDraftChanged = viewModel::onComentarioDraftChanged,
        onIniciarRespuestaComentario = viewModel::iniciarRespuestaComentario,
        onCancelarRespuestaComentario = viewModel::cancelarRespuestaComentario,
        onEnviarComentario = viewModel::enviarComentario,
        onToggleRespuestasComentario = viewModel::toggleRespuestasVisibles,
        onToggleLikeComentario = viewModel::toggleLikeComentario,
        onAbrirMenuComentario = viewModel::abrirMenuComentario,
        onCerrarMenuComentario = viewModel::cerrarMenuComentario,
        onIniciarEdicionComentario = viewModel::iniciarEdicionComentario,
        onComentarioEditDraftChanged = viewModel::onComentarioEditDraftChanged,
        onGuardarEdicionComentario = viewModel::guardarEdicionComentario,
        onCancelarEdicionComentario = viewModel::cancelarEdicionComentario,
        onSolicitarEliminarComentario = viewModel::solicitarEliminarComentario,
        onConfirmarEliminarComentario = viewModel::confirmarEliminarComentario,
        onCancelarEliminarComentario = viewModel::cancelarEliminarComentario,
        onOpenMenu = viewModel::abrirMenuOpciones,
        onDismissMenu = viewModel::cerrarMenuOpciones,
        onEditarPublicacion = viewModel::iniciarEdicion,
        onTituloEdicionChanged = viewModel::onTituloEdicionChanged,
        onDescripcionEdicionChanged = viewModel::onDescripcionEdicionChanged,
        onCategoriaEdicionChanged = viewModel::onCategoriaEdicionChanged,
        onPrecioEdicionChanged = viewModel::onPrecioEdicionChanged,
        onTipoTarifaEdicionChanged = viewModel::onTipoTarifaEdicionChanged,
        onNuevasFotosEdicionAgregadas = viewModel::onNuevasFotosEdicionAgregadas,
        onEliminarNuevaFotoEdicion = viewModel::onEliminarNuevaFotoEdicion,
        onEliminarFotoEnEdicion = viewModel::onEliminarFotoEnEdicion,
        onGuardarEdicion = viewModel::guardarEdicion,
        onCancelarEdicion = viewModel::cancelarEdicion,
        onSolicitarEliminar = viewModel::solicitarEliminarPublicacion,
        onConfirmarEliminar = viewModel::confirmarEliminarPublicacion,
        onCancelarEliminar = viewModel::cancelarEliminarPublicacion,
        onNavigateToCreatePost = onNavigateToCreatePost,
        onNavigateToDetail = onNavigateToDetail,
        onNavigateToSearch = onNavigateToSearch,
        onNavigateToProfile = onNavigateToProfile,
        onNavigateToMyProfile = onNavigateToMyProfile,
        onNavigateToProviderProfile = onNavigateToProviderProfile,
        onContactarProveedor = onContactarProveedor,
        onNavigateToChat = onNavigateToChat,
        onNavigateToOfferReceived = onNavigateToOfferReceived,
        onNavigate = onNavigate,
        unreadMessagesCount = unreadMessagesCount,
        unreadNotificationsCount = unreadNotificationsCount,
        onDismissAlerta = viewModel::ocultarAlertaPublicacionCreada
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeContent(
    uiState: HomeUiState,
    navController: NavController? = null,
    onRefresh: () -> Unit = {},
    onPestañaSelected: (Int) -> Unit,
    onCategoriaSelected: (String) -> Unit,
    onToggleGuardar: (String) -> Unit,
    onToggleLike: (String) -> Unit = {},
    onDoubleTapLike: (String) -> Unit = {},
    onOpenReacciones: (ServicioModel) -> Unit = {},
    onCerrarReacciones: () -> Unit = {},
    onOpenComments: (ServicioModel) -> Unit = {},
    onCerrarComentarios: () -> Unit = {},
    onComentarioDraftChanged: (String) -> Unit = {},
    onIniciarRespuestaComentario: (ComentarioModel) -> Unit = {},
    onCancelarRespuestaComentario: () -> Unit = {},
    onEnviarComentario: () -> Unit = {},
    onToggleRespuestasComentario: (String) -> Unit = {},
    onToggleLikeComentario: (String) -> Unit = {},
    onAbrirMenuComentario: (String) -> Unit = {},
    onCerrarMenuComentario: () -> Unit = {},
    onIniciarEdicionComentario: (ComentarioModel) -> Unit = {},
    onComentarioEditDraftChanged: (String) -> Unit = {},
    onGuardarEdicionComentario: () -> Unit = {},
    onCancelarEdicionComentario: () -> Unit = {},
    onSolicitarEliminarComentario: (String) -> Unit = {},
    onConfirmarEliminarComentario: () -> Unit = {},
    onCancelarEliminarComentario: () -> Unit = {},
    onOpenMenu: (String) -> Unit = {},
    onDismissMenu: () -> Unit = {},
    onEditarPublicacion: (String) -> Unit = {},
    onTituloEdicionChanged: (String) -> Unit = {},
    onDescripcionEdicionChanged: (String) -> Unit = {},
    onCategoriaEdicionChanged: (String) -> Unit = {},
    onPrecioEdicionChanged: (String) -> Unit = {},
    onTipoTarifaEdicionChanged: (String) -> Unit = {},
    onNuevasFotosEdicionAgregadas: (List<Uri>) -> Unit = {},
    onEliminarNuevaFotoEdicion: (Uri) -> Unit = {},
    onEliminarFotoEnEdicion: (FotoPostModel) -> Unit = {},
    onGuardarEdicion: () -> Unit = {},
    onCancelarEdicion: () -> Unit = {},
    onSolicitarEliminar: (String) -> Unit = {},
    onConfirmarEliminar: () -> Unit = {},
    onCancelarEliminar: () -> Unit = {},
    onNavigateToCreatePost: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToMyProfile: () -> Unit = onNavigateToProfile,
    onNavigateToProviderProfile: (String) -> Unit,
    onContactarProveedor: (String) -> Unit = {},
    onNavigateToChat: () -> Unit,
    onNavigateToOfferReceived: () -> Unit = {},
    onNavigate: (Screen) -> Unit = {},
    unreadMessagesCount: Int = 0,
    unreadNotificationsCount: Int = 0,
    onDismissAlerta: () -> Unit = {}
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }
    val feedListState = rememberLazyListState()
    var feedTopBarVisible by remember { mutableStateOf(true) }

    LaunchedEffect(feedListState) {
        var previousIndex = 0
        var previousOffset = 0
        snapshotFlow { feedListState.firstVisibleItemIndex to feedListState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (index != previousIndex || offset != previousOffset) {
                    val scrollingUp = index < previousIndex ||
                        (index == previousIndex && offset < previousOffset)
                    feedTopBarVisible = scrollingUp || (index == 0 && offset == 0)
                    previousIndex = index
                    previousOffset = offset
                }
            }
    }

    val publicacionesFiltradas = remember(
        uiState.pestañaSeleccionada,
        uiState.categoriaSeleccionada,
        uiState.publicaciones
    ) {
        uiState.publicaciones.filter { servicio ->
            val coincideGuardado =
                if (uiState.pestañaSeleccionada == 1) servicio.esGuardado else true

            val coincideCategoria = when (uiState.categoriaSeleccionada) {
                "Todos" -> true
                "Electricidad" -> servicio.categoria.contains("Electri", ignoreCase = true)
                "Plomería" -> servicio.categoria.contains("Plomer", ignoreCase = true)
                "Pintura" -> servicio.categoria.contains("Pint", ignoreCase = true)
                "Limpieza" -> servicio.categoria.contains("Limpie", ignoreCase = true)
                "Construcción" -> servicio.categoria.contains("Constru", ignoreCase = true) ||
                    servicio.categoria.contains("Albañil", ignoreCase = true)
                else -> servicio.categoria.equals(uiState.categoriaSeleccionada, ignoreCase = true)
            }

            coincideGuardado && coincideCategoria
        }
    }

    Scaffold(
        topBar = {
            AnimatedVisibility(
                visible = feedTopBarVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
            Column(modifier = Modifier.background(Color.White)) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.camellando_brand_logo),
                                contentDescription = "Logo de CamellAndo",
                                modifier = Modifier.size(40.dp),
                                contentScale = ContentScale.Fit
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = "CamellAndo",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Actualizar feed",
                                tint = primaryBlue
                            )
                        }
                        IconButton(onClick = onNavigateToOfferReceived) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationsCount > 0) {
                                        Badge(
                                            containerColor = Color(0xFFEF4444),
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = "Notificaciones",
                                    tint = primaryBlue
                                )
                            }
                        }
                        IconButton(onClick = onNavigateToMyProfile) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = "Perfil",
                                tint = primaryBlue
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White
                    )
                )

                TabRow(
                    selectedTabIndex = uiState.pestañaSeleccionada,
                    containerColor = Color.White,
                    contentColor = primaryBlue,
                    divider = {}
                ) {
                    Tab(
                        selected = uiState.pestañaSeleccionada == 0,
                        onClick = { onPestañaSelected(0) },
                        text = {
                            Text(
                                "Para ti",
                                fontWeight = if (uiState.pestañaSeleccionada == 0)
                                    FontWeight.Bold else FontWeight.Normal,
                                color = if (uiState.pestañaSeleccionada == 0)
                                    primaryBlue else Color(0xFF94A3B8)
                            )
                        }
                    )

                    Tab(
                        selected = uiState.pestañaSeleccionada == 1,
                        onClick = { onPestañaSelected(1) },
                        text = {
                            Text(
                                "Mis Guardados",
                                fontWeight = if (uiState.pestañaSeleccionada == 1)
                                    FontWeight.Bold else FontWeight.Normal,
                                color = if (uiState.pestañaSeleccionada == 1)
                                    primaryBlue else Color(0xFF94A3B8)
                            )
                        }
                    )
                }

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.listaCategorias) { categoria ->
                        val isSelected = categoria == uiState.categoriaSeleccionada

                        FilterChip(
                            selected = isSelected,
                            onClick = { onCategoriaSelected(categoria) },
                            label = { Text(categoria, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = primaryBlue,
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFFF1F5F9),
                                labelColor = Color(0xFF475569)
                            )
                        )
                    }
                }
            }
            }
        },
        bottomBar = {
            if (navController != null) {
                BottomNavigationBar(navController = navController, unreadMessagesCount = unreadMessagesCount)
            } else {
                BottomNavigationBar(
                    currentRoute = Screen.Home.route,
                    onNavigate = onNavigate,
                    unreadMessagesCount = unreadMessagesCount
                )
            }
        },
        floatingActionButton = {
            if (uiState.canCreatePost) {
                FloatingActionButton(
                    onClick = onNavigateToCreatePost,
                    containerColor = primaryBlue,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Crear publicación",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        containerColor = Color(0xFFF8FAFC)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (uiState.isLoading && uiState.publicaciones.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryBlue)
                }
            } else {
                LazyColumn(
                    state = feedListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    if (uiState.errorMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = uiState.errorMessage,
                                        color = Color(0xFFB91C1C),
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onRefresh) {
                                        Text("Reintentar", color = primaryBlue)
                                    }
                                }
                            }
                        }
                    }

                    if (publicacionesFiltradas.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (uiState.pestañaSeleccionada == 1) {
                                        "No tienes publicaciones guardadas aún."
                                    } else {
                                        "No hay servicios disponibles en esta categoría."
                                    },
                                    fontSize = 14.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    } else {
                        items(publicacionesFiltradas, key = { it.id }) { servicio ->
                            TarjetaServicioFeed(
                                servicio = servicio,
                                isMenuExpanded = uiState.menuAbiertoPostId == servicio.id,
                                onContactar = { onContactarProveedor(servicio.providerId) },
                                onCotizar = { onNavigateToDetail(servicio.id) },
                                onToggleGuardar = { onToggleGuardar(servicio.id) },
                                onToggleLike = { onToggleLike(servicio.id) },
                                onDoubleTapLike = { onDoubleTapLike(servicio.id) },
                                onOpenPhotoViewer = { photos, index ->
                                    photoViewerState = photos to index
                                },
                                onOpenReacciones = { onOpenReacciones(servicio) },
                                onOpenComments = { onOpenComments(servicio) },
                                onOpenMenu = { onOpenMenu(servicio.id) },
                                onDismissMenu = onDismissMenu,
                                onEditar = { onEditarPublicacion(servicio.id) },
                                onEliminar = { onSolicitarEliminar(servicio.id) },
                                onNavigateToProviderProfile = onNavigateToProviderProfile
                            )
                        }
                    }
                }
            }
        }

        // Modal centralizado para editar publicación (detalles y fotos)
        if (uiState.edicionPostState != null) {
            EditarPublicacionDialog(
                state = uiState.edicionPostState,
                listaCategorias = uiState.listaCategorias,
                onTituloChanged = onTituloEdicionChanged,
                onDescripcionChanged = onDescripcionEdicionChanged,
                onCategoriaChanged = onCategoriaEdicionChanged,
                onPrecioChanged = onPrecioEdicionChanged,
                onTipoTarifaChanged = onTipoTarifaEdicionChanged,
                onNuevasFotosAgregadas = onNuevasFotosEdicionAgregadas,
                onEliminarNuevaFoto = onEliminarNuevaFotoEdicion,
                onEliminarFoto = onEliminarFotoEnEdicion,
                onGuardar = onGuardarEdicion,
                onDismiss = onCancelarEdicion
            )
        }

        // Diálogo centralizado para confirmación de eliminación en HomeUiState
        if (uiState.postIdParaEliminar != null) {
            AlertDialog(
                onDismissRequest = onCancelarEliminar,
                title = {
                    Text(
                        text = "Eliminar publicación de prueba",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Color(0xFF0F172A)
                    )
                },
                text = {
                    Text(
                        text = "¿Deseas eliminar esta publicación? Se borrará de Supabase junto con todas sus imágenes en Storage para no saturar el almacenamiento.",
                        fontSize = 14.sp,
                        color = Color(0xFF475569)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmarEliminar,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Eliminar", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onCancelarEliminar) {
                        Text("Cancelar", color = Color.Gray)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        // Diálogo para ver la lista de personas que reaccionaron a la publicación
        if (uiState.postParaReacciones != null) {
            ReaccionesPostDialog(
                post = uiState.postParaReacciones,
                reacciones = uiState.listaReaccionesPost,
                isCargando = uiState.isCargandoReacciones,
                errorMessage = uiState.reaccionesError,
                onDismiss = onCerrarReacciones
            )
        }

        // Diálogo para comentarios y respuestas compartidas en Supabase
        if (uiState.postParaComentarios != null) {
            ComentariosDialog(
                post = uiState.postParaComentarios,
                comentarioDraft = uiState.comentarioDraft,
                respondiendoA = uiState.comentarioRespondiendoA,
                respuestasVisiblesIds = uiState.comentariosConRespuestasVisibles,
                menuAbiertoCommentId = uiState.menuAbiertoCommentId,
                comentarioEditando = uiState.comentarioEditando,
                comentarioEditDraft = uiState.comentarioEditDraft,
                isGuardandoEdicion = uiState.isGuardandoEdicionComentario,
                isCargando = uiState.isCargandoComentarios,
                isEnviando = uiState.isEnviandoComentario,
                errorMessage = uiState.comentariosError,
                onDraftChanged = onComentarioDraftChanged,
                onResponder = onIniciarRespuestaComentario,
                onCancelarRespuesta = onCancelarRespuestaComentario,
                onEnviar = onEnviarComentario,
                onToggleRespuestas = onToggleRespuestasComentario,
                onToggleLikeComentario = onToggleLikeComentario,
                onAbrirMenuComentario = onAbrirMenuComentario,
                onCerrarMenuComentario = onCerrarMenuComentario,
                onIniciarEdicionComentario = onIniciarEdicionComentario,
                onEditDraftChanged = onComentarioEditDraftChanged,
                onGuardarEdicionComentario = onGuardarEdicionComentario,
                onCancelarEdicionComentario = onCancelarEdicionComentario,
                onSolicitarEliminarComentario = onSolicitarEliminarComentario,
                onNavigateToUser = { userId -> onNavigateToProviderProfile(userId) },
                onDismiss = onCerrarComentarios
            )
        }

        // Diálogo centralizado para confirmar eliminación de comentario propio
        if (uiState.comentarioIdParaEliminar != null) {
            AlertDialog(
                onDismissRequest = onCancelarEliminarComentario,
                title = {
                    Text(
                        text = "Eliminar comentario",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Color(0xFF0F172A)
                    )
                },
                text = {
                    Text(
                        text = "¿Deseas eliminar este comentario? Esta acción no se puede deshacer.",
                        fontSize = 14.sp,
                        color = Color(0xFF475569)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmarEliminarComentario,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Eliminar", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onCancelarEliminarComentario) {
                        Text("Cancelar", color = Color.Gray)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        val activeViewer = photoViewerState
        if (activeViewer != null && activeViewer.first.isNotEmpty()) {
            val selectedUrl = activeViewer.first.getOrNull(activeViewer.second) as? String
            if (selectedUrl != null && inferMediaMimeType(selectedUrl).startsWith("video/")) {
                FullscreenMediaViewerDialog(selectedUrl, null) { photoViewerState = null }
            } else {
                FullscreenPhotoViewerDialog(
                    photos = activeViewer.first,
                    initialIndex = activeViewer.second,
                    onDismiss = { photoViewerState = null }
                )
            }
        }

        if (uiState.mostrarAlertaCreada) {
            AlertDialog(
                onDismissRequest = onDismissAlerta,
                title = {
                    Text(
                        text = "Publicación creada",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF0F172A)
                    )
                },
                text = {
                    Text(
                        text = "Tu publicación ha sido compartida con éxito.",
                        fontSize = 14.sp,
                        color = Color(0xFF475569)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onDismissAlerta,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
                    ) {
                        Text("Aceptar", color = Color.White)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }
    }
}

@Composable
private fun TarjetaServicioFeed(
    servicio: ServicioModel,
    isMenuExpanded: Boolean = false,
    onContactar: () -> Unit,
    onCotizar: () -> Unit,
    onToggleGuardar: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit = {},
    onOpenPhotoViewer: (List<Any>, Int) -> Unit = { _, _ -> },
    onOpenReacciones: () -> Unit = {},
    onOpenComments: () -> Unit,
    onOpenMenu: () -> Unit = {},
    onDismissMenu: () -> Unit = {},
    onEditar: () -> Unit = {},
    onEliminar: () -> Unit = {},
    onNavigateToProviderProfile: (String) -> Unit
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }
    var showDoubleTapHeart by remember(servicio.id) { mutableStateOf(false) }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            kotlinx.coroutines.delay(650)
            showDoubleTapHeart = false
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Encabezado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = servicio.providerId.isNotBlank()) {
                        onNavigateToProviderProfile(servicio.providerId)
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = Color(0xFFCBD5E1)
                    ) {
                        if (!servicio.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = servicio.avatarUrl,
                                contentDescription = "Foto de perfil de ${servicio.nombreProveedor}",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    if (servicio.estaDisponibleHoy) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(Color(0xFF10B981), CircleShape)
                                .align(Alignment.BottomEnd)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = servicio.nombreProveedor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )

                        if (servicio.esVerificado) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Verificado",
                                tint = primaryBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Text(
                        text = servicio.profesion,
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                }

                // Categoría, botón Guardar directo y menú de tres puntos (solo publicaciones propias)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Color(0xFFFFF4D6),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = servicio.categoria,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryBlue,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 4.dp
                            )
                        )
                    }

                    // Botón de guardar con acceso directo de un solo toque
                    IconButton(onClick = onToggleGuardar) {
                        Icon(
                            imageVector = if (servicio.esGuardado) {
                                Icons.Default.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = "Guardar",
                            tint = if (servicio.esGuardado) {
                                primaryBlue
                            } else {
                                Color(0xFF94A3B8)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Menú de tres puntos (⋮) únicamente cuando la publicación pertenece al usuario logueado
                    if (servicio.esPropia) {
                        Box {
                            IconButton(onClick = onOpenMenu) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Opciones de publicación",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = isMenuExpanded,
                                onDismissRequest = onDismissMenu
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Editar publicación") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = null,
                                            tint = Color(0xFF475569)
                                        )
                                    },
                                    onClick = onEditar
                                )

                                DropdownMenuItem(
                                    text = { Text("Eliminar publicación", color = Color(0xFFDC2626)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = null,
                                            tint = Color(0xFFDC2626)
                                        )
                                    },
                                    onClick = onEliminar
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tarifa estimada (opcional)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tarifa estimada:",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B)
                )

                Text(
                    text = servicio.precio,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryBlue
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (servicio.tituloDescripcion.isNotBlank()) {
                Text(
                    text = servicio.tituloDescripcion,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A),
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Imagen(es) de la publicación con soporte para deslizar múltiples fotos y doble toque para dar like
            if (servicio.imagenesUrls.isNotEmpty()) {
                val pagerState = rememberPagerState { servicio.imagenesUrls.size }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE2E8F0))
                        .pointerInput(servicio.id) {
                            detectTapGestures(
                                onTap = {
                                    onOpenPhotoViewer(servicio.imagenesUrls, pagerState.currentPage)
                                },
                                onDoubleTap = {
                                    showDoubleTapHeart = true
                                    onDoubleTapLike()
                                }
                            )
                        }
                ) {
                    if (servicio.imagenesUrls.size > 1) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            MediaThumbnail(
                                url = servicio.imagenesUrls[page],
                                contentDescription = "Imagen o video del trabajo ${page + 1}",
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(servicio.imagenesUrls.size) { index ->
                                val active = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) Color.White else Color.White.copy(alpha = 0.5f)
                                        )
                                )
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "📷 ${pagerState.currentPage + 1}/${servicio.imagenesUrls.size}",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        AsyncImage(
                            model = servicio.imagenesUrls.first(),
                            contentDescription = "Imagen del trabajo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "📷 1/1",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDoubleTapHeart,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (servicio.imagenUri != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE2E8F0))
                        .pointerInput(servicio.id) {
                            detectTapGestures(
                                onTap = {
                                    onOpenPhotoViewer(listOf(servicio.imagenUri), 0)
                                },
                                onDoubleTap = {
                                    showDoubleTapHeart = true
                                    onDoubleTapLike()
                                }
                            )
                        }
                ) {
                    AsyncImage(
                        model = servicio.imagenUri,
                        contentDescription = "Imagen del trabajo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "📷 ${servicio.cantidadFotos}",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDoubleTapHeart,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (servicio.imagenResId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE2E8F0))
                        .pointerInput(servicio.id) {
                            detectTapGestures(
                                onTap = {
                                    onOpenPhotoViewer(listOf(servicio.imagenResId), 0)
                                },
                                onDoubleTap = {
                                    showDoubleTapHeart = true
                                    onDoubleTapLike()
                                }
                            )
                        }
                ) {
                    Image(
                        painter = painterResource(id = servicio.imagenResId),
                        contentDescription = "Imagen del trabajo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDoubleTapHeart,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (servicio.descripcionDetallada.isNotBlank()) {
                Text(
                    text = servicio.descripcionDetallada,
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Reacciones compartidas (post_likes / post_comments) y disponibilidad
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleLike() }
                                .padding(4.dp)
                        ) {
                            Icon(
                                imageVector = if (servicio.esLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Me gusta",
                                tint = if (servicio.esLiked) primaryBlue else Color(0xFF94A3B8),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = if (servicio.likes == 1) "1 me gusta" else "${servicio.likes} me gusta",
                            fontSize = 12.sp,
                            fontWeight = if (servicio.esLiked) FontWeight.Bold else FontWeight.Medium,
                            color = if (servicio.esLiked) primaryBlue else Color(0xFF64748B),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenReacciones() }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenComments() }
                            .padding(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comentarios",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            servicio.comentarios.toString(),
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                if (servicio.estaDisponibleHoy) {
                    Surface(
                        color = Color(0xFFECFDF5),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Disponible hoy",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF059669),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onContactar,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Outlined.QuestionAnswer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text("Contactar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onCotizar,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
                ) {
                    Text("Cotizar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ReaccionesPostDialog(
    post: ServicioModel,
    reacciones: List<ReaccionUsuarioModel>,
    isCargando: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }
    val countLabel = if (isCargando) post.likes else reacciones.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reacciones ($countLabel)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF0F172A)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.Gray)
                }
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp)
            ) {
                when {
                    isCargando -> {
                        CircularProgressIndicator(
                            color = primaryBlue,
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.Center)
                        )
                    }

                    errorMessage != null -> {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    reacciones.isEmpty() -> {
                        Text(
                            text = "Aún no hay reacciones en esta publicación.",
                            color = Color.Gray,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(reacciones, key = { it.userId }) { usuario ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF8FAFC),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(primaryBlue.copy(alpha = 0.14f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!usuario.avatarUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = usuario.avatarUrl,
                                                    contentDescription = "Foto de perfil de ${usuario.nombre}",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Text(
                                                    text = usuario.inicial,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryBlue
                                                )
                                            }
                                        }

                                        Text(
                                            text = if (usuario.esUsuarioActual) {
                                                "${usuario.nombre} (Tú)"
                                            } else {
                                                usuario.nombre
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.weight(1f)
                                        )

                                        Icon(
                                            imageVector = Icons.Filled.ThumbUp,
                                            contentDescription = null,
                                            tint = primaryBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}

@Composable
private fun ComentariosDialog(
    post: ServicioModel,
    comentarioDraft: String,
    respondiendoA: ComentarioModel?,
    respuestasVisiblesIds: Set<String>,
    menuAbiertoCommentId: String?,
    comentarioEditando: ComentarioModel?,
    comentarioEditDraft: String,
    isGuardandoEdicion: Boolean,
    isCargando: Boolean,
    isEnviando: Boolean,
    errorMessage: String?,
    onDraftChanged: (String) -> Unit,
    onResponder: (ComentarioModel) -> Unit,
    onCancelarRespuesta: () -> Unit,
    onEnviar: () -> Unit,
    onToggleRespuestas: (String) -> Unit,
    onToggleLikeComentario: (String) -> Unit,
    onAbrirMenuComentario: (String) -> Unit,
    onCerrarMenuComentario: () -> Unit,
    onIniciarEdicionComentario: (ComentarioModel) -> Unit,
    onEditDraftChanged: (String) -> Unit,
    onGuardarEdicionComentario: () -> Unit,
    onCancelarEdicionComentario: () -> Unit,
    onSolicitarEliminarComentario: (String) -> Unit,
    onNavigateToUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comentarios (${post.comentarios})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF0F172A)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 410.dp)
            ) {
                if (isCargando && post.comentariosList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = primaryBlue,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else if (post.comentariosList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sé el primero en comentar.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(post.comentariosList, key = { it.id }) { comentario ->
                            val respuestasVisibles = comentario.id in respuestasVisiblesIds
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ComentarioItemCard(
                                    comentario = comentario,
                                    esRespuesta = false,
                                    isMenuExpanded = menuAbiertoCommentId == comentario.id,
                                    isEditing = comentarioEditando?.id == comentario.id,
                                    editDraft = comentarioEditDraft,
                                    isGuardandoEdicion = isGuardandoEdicion,
                                    onEditDraftChanged = onEditDraftChanged,
                                    onGuardarEdicion = onGuardarEdicionComentario,
                                    onCancelarEdicion = onCancelarEdicionComentario,
                                    onOpenMenu = { onAbrirMenuComentario(comentario.id) },
                                    onDismissMenu = onCerrarMenuComentario,
                                    onEditar = { onIniciarEdicionComentario(comentario) },
                                    onEliminar = { onSolicitarEliminarComentario(comentario.id) },
                                    onToggleLike = { onToggleLikeComentario(comentario.id) },
                                    onResponder = { onResponder(comentario) },
                                    onNavigateToUser = { onNavigateToUser(comentario.userId) }
                                )

                                // Respuestas ocultas por defecto (estilo Instagram)
                                if (comentario.respuestas.isNotEmpty()) {
                                    if (!respuestasVisibles) {
                                        val count = comentario.respuestas.size
                                        val label = if (count == 1) "Ver 1 respuesta" else "Ver $count respuestas"
                                        Row(
                                            modifier = Modifier
                                                .padding(start = 24.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable { onToggleRespuestas(comentario.id) }
                                                .padding(vertical = 2.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(18.dp)
                                                    .height(1.dp)
                                                    .background(Color(0xFF94A3B8))
                                            )
                                            Text(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    } else {
                                        comentario.respuestas.forEach { respuesta ->
                                            ComentarioItemCard(
                                                comentario = respuesta,
                                                esRespuesta = true,
                                                isMenuExpanded = menuAbiertoCommentId == respuesta.id,
                                                isEditing = comentarioEditando?.id == respuesta.id,
                                                editDraft = comentarioEditDraft,
                                                isGuardandoEdicion = isGuardandoEdicion,
                                                onEditDraftChanged = onEditDraftChanged,
                                                onGuardarEdicion = onGuardarEdicionComentario,
                                                onCancelarEdicion = onCancelarEdicionComentario,
                                                onOpenMenu = { onAbrirMenuComentario(respuesta.id) },
                                                onDismissMenu = onCerrarMenuComentario,
                                                onEditar = { onIniciarEdicionComentario(respuesta) },
                                                onEliminar = { onSolicitarEliminarComentario(respuesta.id) },
                                                onToggleLike = { onToggleLikeComentario(respuesta.id) },
                                                onResponder = { onResponder(respuesta) },
                                                onNavigateToUser = { onNavigateToUser(respuesta.userId) }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .padding(start = 24.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable { onToggleRespuestas(comentario.id) }
                                                .padding(vertical = 2.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(18.dp)
                                                    .height(1.dp)
                                                    .background(Color(0xFF94A3B8))
                                            )
                                            Text(
                                                text = "Ocultar respuestas",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (respondiendoA != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFF4D6),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Respondiendo a @${respondiendoA.autorNombre}",
                                fontSize = 12.sp,
                                color = primaryBlue,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onCancelarRespuesta,
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancelar respuesta",
                                    tint = primaryBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = comentarioDraft,
                        onValueChange = onDraftChanged,
                        placeholder = {
                            Text(
                                text = if (respondiendoA != null) {
                                    "Responde a @${respondiendoA.autorNombre}..."
                                } else {
                                    "Escribe un comentario..."
                                },
                                fontSize = 13.sp
                            )
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isEnviando,
                        shape = RoundedCornerShape(12.dp)
                    )

                    IconButton(
                        onClick = onEnviar,
                        enabled = comentarioDraft.isNotBlank() && !isEnviando,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = primaryBlue,
                            disabledContainerColor = Color(0xFFE6C77A)
                        )
                    ) {
                        if (isEnviando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}

@Composable
private fun ComentarioItemCard(
    comentario: ComentarioModel,
    esRespuesta: Boolean,
    isMenuExpanded: Boolean,
    isEditing: Boolean,
    editDraft: String,
    isGuardandoEdicion: Boolean,
    onEditDraftChanged: (String) -> Unit,
    onGuardarEdicion: () -> Unit,
    onCancelarEdicion: () -> Unit,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onToggleLike: () -> Unit,
    onResponder: () -> Unit,
    onNavigateToUser: () -> Unit
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }
    val likeColor = Color(0xFFEF4444)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (esRespuesta) Color(0xFFF8FAFC) else Color(0xFFF1F5F9),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (esRespuesta) 24.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(primaryBlue.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!comentario.autorAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = comentario.autorAvatarUrl,
                            contentDescription = "Foto de perfil de ${comentario.autorNombre}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = comentario.autorInicial,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryBlue
                        )
                    }
                }

                Text(
                    text = comentario.autorNombre,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f).clickable { onNavigateToUser() }
                )

                if (comentario.tiempo.isNotBlank()) {
                    Text(
                        text = comentario.tiempo,
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                if (comentario.esPropio) {
                    Box {
                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opciones de comentario",
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = isMenuExpanded,
                            onDismissRequest = onDismissMenu
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar", fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = onEditar
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar", fontSize = 13.sp, color = Color(0xFFDC2626)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = onEliminar
                            )
                        }
                    }
                }
            }

            if (isEditing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = onEditDraftChanged,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        enabled = !isGuardandoEdicion,
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onCancelarEdicion,
                            enabled = !isGuardandoEdicion,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Cancelar", fontSize = 12.sp, color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            onClick = onGuardarEdicion,
                            enabled = editDraft.isNotBlank() && !isGuardandoEdicion,
                            colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (isGuardandoEdicion) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Guardar", fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }
            } else {
                val trimmedContent = comentario.contenido.trimStart()
                val replyTarget = comentario.respondiendoANombre?.takeIf {
                    esRespuesta && !trimmedContent.startsWith("@")
                }
                val mentionPrefix = if (trimmedContent.startsWith("@")) {
                    val target = comentario.respondiendoANombre
                    if (!target.isNullOrBlank() && trimmedContent.startsWith("@$target")) {
                        "@$target"
                    } else {
                        trimmedContent.substringBefore(' ').takeIf { it.length > 1 }
                    }
                } else {
                    null
                }
                val commentText = buildAnnotatedString {
                    if (replyTarget != null) {
                        withStyle(
                            SpanStyle(
                                color = primaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append("@$replyTarget ")
                        }
                        append(comentario.contenido)
                    } else if (mentionPrefix != null) {
                        withStyle(
                            SpanStyle(
                                color = primaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(mentionPrefix)
                        }
                        append(trimmedContent.removePrefix(mentionPrefix))
                    } else {
                        append(comentario.contenido)
                    }
                }
                Text(
                    text = commentText,
                    fontSize = 13.sp,
                    color = Color(0xFF1E293B),
                    lineHeight = 17.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Responder",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onResponder() }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onToggleLike() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (comentario.esLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Me gusta comentario",
                        tint = if (comentario.esLiked) likeColor else Color(0xFF94A3B8),
                        modifier = Modifier.size(14.dp)
                    )
                    if (comentario.likesCount > 0) {
                        Text(
                            text = comentario.likesCount.toString(),
                            fontSize = 11.sp,
                            fontWeight = if (comentario.esLiked) FontWeight.Bold else FontWeight.Normal,
                            color = if (comentario.esLiked) likeColor else Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditarPublicacionDialog(
    state: EditarPostUiState,
    listaCategorias: List<String>,
    onTituloChanged: (String) -> Unit,
    onDescripcionChanged: (String) -> Unit,
    onCategoriaChanged: (String) -> Unit,
    onPrecioChanged: (String) -> Unit,
    onTipoTarifaChanged: (String) -> Unit,
    onNuevasFotosAgregadas: (List<Uri>) -> Unit,
    onEliminarNuevaFoto: (Uri) -> Unit,
    onEliminarFoto: (FotoPostModel) -> Unit,
    onGuardar: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryBlue = Color(0xFF9A6700)
    var photoViewerState by remember { mutableStateOf<Pair<List<Any>, Int>?>(null) }
    val maxNuevas = (3 - state.totalFotos).coerceAtLeast(1)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxNuevas)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onNuevasFotosAgregadas(uris)
        }
    }

    val tiposTarifa = listOf("Por trabajo", "Por hora", "Por cita")

    AlertDialog(
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Editar publicación",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF0F172A)
                )
                IconButton(onClick = onDismiss, enabled = !state.isSaving) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.titulo,
                    onValueChange = onTituloChanged,
                    label = { Text("Título") },
                    placeholder = { Text("Título de la publicación") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                    enabled = !state.isSaving
                )

                OutlinedTextField(
                    value = state.descripcion,
                    onValueChange = onDescripcionChanged,
                    label = { Text("Descripción") },
                    placeholder = { Text("Detalla tu servicio o trabajo...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !state.isSaving
                )

                // Tarifa estimada y modalidad de cobro
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TARIFA ESTIMADA Y COBRO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )

                        OutlinedTextField(
                            value = state.precio,
                            onValueChange = onPrecioChanged,
                            label = { Text("Tarifa estimada (USD)") },
                            placeholder = { Text("0.00") },
                            prefix = { Text("$ ") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            enabled = !state.isSaving
                        )

                        Text(
                            text = "Modalidad de cobro:",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(tiposTarifa) { tipo ->
                                val isSelected = tipo.equals(state.tipoTarifa, ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onTipoTarifaChanged(tipo) },
                                    label = { Text(tipo, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = primaryBlue,
                                        selectedLabelColor = Color.White
                                    ),
                                    enabled = !state.isSaving
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "CATEGORÍA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(listaCategorias.filter { it != "Todos" }) { cat ->
                        val isSelected = cat.equals(state.categoria, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onCategoriaChanged(cat) },
                            label = { Text(cat, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = primaryBlue,
                                selectedLabelColor = Color.White
                            ),
                            enabled = !state.isSaving
                        )
                    }
                }

                // Sección de fotos (actuales y nuevas)
                Text(
                    text = "FOTOS (${state.totalFotos}/3)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray
                )

                if (state.totalFotos > 0) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Fotos ya existentes en la publicación
                        items(state.fotos, key = { it.id }) { foto ->
                            Box(modifier = Modifier.size(80.dp)) {
                                AsyncImage(
                                    model = foto.url,
                                    contentDescription = "Foto de publicación",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                )

                                IconButton(
                                    onClick = { onEliminarFoto(foto) },
                                    enabled = !state.isSaving,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Eliminar foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Fotos nuevas agregadas durante la edición
                        items(state.nuevasFotos) { uri ->
                            Box(modifier = Modifier.size(80.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Foto nueva agregada",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                )

                                IconButton(
                                    onClick = { onEliminarNuevaFoto(uri) },
                                    enabled = !state.isSaving,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Eliminar foto nueva",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No hay fotos en esta publicación.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }

                // Botón para agregar más fotos si hay cupo (< 3 fotos)
                if (state.totalFotos < 3) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.isSaving) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Agregar fotos",
                                tint = primaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Agregar fotos (${state.totalFotos}/3)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryBlue
                            )
                        }
                    }
                }

                if (state.errorMessage != null) {
                    Text(
                        text = "⚠️ ${state.errorMessage}",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onGuardar,
                enabled = !state.isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Guardar cambios", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) {
                Text("Cancelar", color = Color.Gray)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}
