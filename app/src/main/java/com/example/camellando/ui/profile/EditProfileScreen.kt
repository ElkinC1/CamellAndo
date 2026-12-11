package com.example.camellando.ui.profile

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.camellando.data.model.UserRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val EditBlue = Color(0xFF2563EB)
private val EditBg = Color(0xFFF7F9FC)
private val EditTextDark = Color(0xFF111827)
private val EditTextMuted = Color(0xFF64748B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    viewModel: EditProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    var expandedCanton by remember { mutableStateOf(false) }
    var expandedOficio by remember { mutableStateOf(false) }
    var expandedExp by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val pickAvatarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.onAvatarSelected(uri)
    }
    val pickPortfolioPhotosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PORTFOLIO_PHOTOS)
    ) { uris ->
        viewModel.onPortfolioPhotosSelected(uris)
    }

    LaunchedEffect(state.saveSucceeded) {
        if (state.saveSucceeded) {
            Toast.makeText(context, "Perfil actualizado correctamente.", Toast.LENGTH_SHORT).show()
            viewModel.onSaveHandled()
            onBack()
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            viewModel.onBirthDateChanged(fmt.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar", color = EditBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar", color = EditTextMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Editar perfil",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditTextDark
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = EditTextDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = EditBg
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = EditBlue)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar & foto de perfil
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val initials = state.displayName
                        .split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercase() }
                        .take(2)
                        .joinToString("")
                        .ifBlank { "U" }

                    val avatarModel: Any? = state.pendingAvatarUri ?: state.currentAvatarUrl

                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clickable(enabled = !state.isSaving) {
                                pickAvatarLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        if (avatarModel != null) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = "Foto de perfil",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .border(2.dp, EditBlue, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        brush = Brush.linearGradient(
                                            listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp),
                            shape = CircleShape,
                            color = EditBlue,
                            shadowElevation = 2.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Cambiar foto",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pickAvatarLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !state.isSaving,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Cambiar foto", fontSize = 13.sp, color = EditBlue)
                        }
                        if (avatarModel != null) {
                            TextButton(
                                onClick = viewModel::onRemoveAvatar,
                                enabled = !state.isSaving
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Quitar", fontSize = 13.sp, color = Color(0xFFDC2626))
                            }
                        }
                    }

                    if (state.email.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.email,
                            fontSize = 12.sp,
                            color = EditTextMuted
                        )
                    }
                }
            }

            // Datos personales
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Información personal",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditTextDark
                    )

                    EditFieldLabel("Nombre completo")
                    OutlinedTextField(
                        value = state.displayName,
                        onValueChange = viewModel::onDisplayNameChanged,
                        placeholder = { Text("Tu nombre y apellido") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = editTextFieldColors()
                    )

                    EditFieldLabel("Biografía / Presentación")
                    OutlinedTextField(
                        value = state.bio,
                        onValueChange = viewModel::onBioChanged,
                        placeholder = { Text("Cuéntale a la comunidad sobre ti...") },
                        minLines = 3,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = editTextFieldColors()
                    )

                    EditFieldLabel("Cantón / Ubicación")
                    ExposedDropdownMenuBox(
                        expanded = expandedCanton,
                        onExpandedChange = { expandedCanton = !expandedCanton }
                    ) {
                        OutlinedTextField(
                            value = state.location.ifBlank { "Selecciona tu cantón" },
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            colors = editTextFieldColors()
                        )
                        ExposedDropdownMenu(
                            expanded = expandedCanton,
                            onDismissRequest = { expandedCanton = false }
                        ) {
                            viewModel.cantonesDisponibles.forEach { canton ->
                                DropdownMenuItem(
                                    text = { Text(canton) },
                                    onClick = {
                                        viewModel.onLocationChanged(canton)
                                        expandedCanton = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            EditFieldLabel("Nacimiento")
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = state.birthDateDisplay,
                                onValueChange = viewModel::onBirthDateChanged,
                                placeholder = { Text("DD/MM/AAAA", fontSize = 12.sp) },
                                singleLine = true,
                                trailingIcon = {
                                    IconButton(onClick = { showDatePicker = true }) {
                                        Icon(
                                            Icons.Default.CalendarToday,
                                            contentDescription = "Seleccionar fecha",
                                            tint = EditBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                colors = editTextFieldColors()
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            EditFieldLabel("Identificación")
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = state.identification,
                                onValueChange = viewModel::onIdentificationChanged,
                                placeholder = { Text("Cédula") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                colors = editTextFieldColors()
                            )
                        }
                    }
                }
            }

            // Datos profesionales para prestadores de servicio
            if (state.role == UserRole.PROVIDER) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Perfil profesional",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditTextDark
                        )

                        EditFieldLabel("Oficio principal")
                        ExposedDropdownMenuBox(
                            expanded = expandedOficio,
                            onExpandedChange = { expandedOficio = !expandedOficio }
                        ) {
                            OutlinedTextField(
                                value = state.occupation.ifBlank { "Selecciona tu oficio" },
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                colors = editTextFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = expandedOficio,
                                onDismissRequest = { expandedOficio = false }
                            ) {
                                viewModel.oficiosDisponibles.forEach { oficio ->
                                    DropdownMenuItem(
                                        text = { Text(oficio) },
                                        onClick = {
                                            viewModel.onOccupationChanged(oficio)
                                            expandedOficio = false
                                        }
                                    )
                                }
                            }
                        }

                        EditFieldLabel("Tiempo de experiencia")
                        ExposedDropdownMenuBox(
                            expanded = expandedExp,
                            onExpandedChange = { expandedExp = !expandedExp }
                        ) {
                            OutlinedTextField(
                                value = state.experienceYears.ifBlank { "Selecciona tu experiencia" },
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                colors = editTextFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = expandedExp,
                                onDismissRequest = { expandedExp = false }
                            ) {
                                viewModel.experienciaDisponible.forEach { exp ->
                                    DropdownMenuItem(
                                        text = { Text(exp) },
                                        onClick = {
                                            viewModel.onExperienceYearsChanged(exp)
                                            expandedExp = false
                                        }
                                    )
                                }
                            }
                        }

                        EditFieldLabel("Rango de precios estimado (USD)")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.minPriceText,
                                onValueChange = viewModel::onMinPriceChanged,
                                placeholder = { Text("Mínimo") },
                                trailingIcon = { Text("$", color = EditTextMuted, fontWeight = FontWeight.Bold) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                colors = editTextFieldColors()
                            )
                            OutlinedTextField(
                                value = state.maxPriceText,
                                onValueChange = viewModel::onMaxPriceChanged,
                                placeholder = { Text("Máximo") },
                                trailingIcon = { Text("$", color = EditTextMuted, fontWeight = FontWeight.Bold) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                colors = editTextFieldColors()
                            )
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Mi portafolio",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditTextDark
                        )
                        Text(
                            text = "Agrega trabajos realizados y fotos reales para que los clientes puedan ver tu experiencia.",
                            fontSize = 13.sp,
                            color = EditTextMuted
                        )

                        if (state.isPortfolioLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = EditBlue,
                                strokeWidth = 2.dp
                            )
                        } else if (state.portfolioItems.isEmpty()) {
                            Text(
                                text = "Todavía no tienes trabajos en tu portafolio.",
                                fontSize = 13.sp,
                                color = EditTextMuted
                            )
                        } else {
                            state.portfolioItems.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EditTextDark
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            fontSize = 12.sp,
                                            color = EditTextMuted
                                        )
                                    }
                                    if (item.imageUrls.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(
                                                    androidx.compose.foundation.rememberScrollState()
                                                ),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            item.imageUrls.forEach { imageUrl ->
                                                AsyncImage(
                                                    model = imageUrl,
                                                    contentDescription = "Foto de ${item.title}",
                                                    modifier = Modifier
                                                        .size(76.dp)
                                                        .clip(RoundedCornerShape(10.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = state.portfolioTitle,
                            onValueChange = viewModel::onPortfolioTitleChanged,
                            label = { Text("Nombre del trabajo") },
                            placeholder = { Text("Ej. Instalación eléctrica residencial") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = editTextFieldColors()
                        )
                        OutlinedTextField(
                            value = state.portfolioDescription,
                            onValueChange = viewModel::onPortfolioDescriptionChanged,
                            label = { Text("Descripción (opcional)") },
                            placeholder = { Text("Describe brevemente el trabajo realizado") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = editTextFieldColors()
                        )

                        OutlinedButton(
                            onClick = {
                                pickPortfolioPhotosLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = !state.isAddingPortfolioItem && !state.isPortfolioLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (state.selectedPortfolioPhotos.isEmpty()) {
                                    "Seleccionar fotos (máximo $MAX_PORTFOLIO_PHOTOS)"
                                } else {
                                    "Cambiar fotos (${state.selectedPortfolioPhotos.size}/$MAX_PORTFOLIO_PHOTOS)"
                                }
                            )
                        }

                        if (state.selectedPortfolioPhotos.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(
                                        androidx.compose.foundation.rememberScrollState()
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.selectedPortfolioPhotos.forEach { uri ->
                                    Box(modifier = Modifier.size(76.dp)) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "Foto seleccionada para el portafolio",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        IconButton(
                                            onClick = { viewModel.removeSelectedPortfolioPhoto(uri) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(28.dp)
                                                .background(Color.White, CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Quitar foto",
                                                tint = Color(0xFFB91C1C),
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        state.portfolioErrorMessage?.let { error ->
                            Text(
                                text = error,
                                color = Color(0xFFB91C1C),
                                fontSize = 13.sp
                            )
                        }
                        state.portfolioSuccessMessage?.let { message ->
                            Text(
                                text = message,
                                color = Color(0xFF15803D),
                                fontSize = 13.sp
                            )
                        }

                        Button(
                            onClick = viewModel::addPortfolioItem,
                            enabled = !state.isAddingPortfolioItem &&
                                !state.isPortfolioLoading &&
                                state.portfolioTitle.isNotBlank() &&
                                state.selectedPortfolioPhotos.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EditBlue)
                        ) {
                            if (state.isAddingPortfolioItem) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (state.isAddingPortfolioItem) "Subiendo trabajo..." else "Agregar al portafolio")
                        }
                    }
                }
            }

            state.errorMessage?.let { error ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = viewModel::saveProfile,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EditBlue)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Guardando cambios...", fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Guardar cambios", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EditFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF334155)
    )
}

@Composable
private fun editTextFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = Color(0xFFF8FAFC),
    focusedContainerColor = Color.White,
    unfocusedBorderColor = Color(0xFFE2E8F0),
    focusedBorderColor = EditBlue
)
