@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.biro.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import es.biro.*
import es.biro.core.*
import es.biro.data.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import kotlinx.coroutines.delay

internal fun number(value: Double, digits: Int = 2) =
    String.format(Locale.forLanguageTag("es-ES"), "%.${digits}f", value)

internal fun date(at: Long) =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(at))

internal fun decimal(value: String) =
    value.trim().replace(',', '.').toDoubleOrNull()
        ?: throw IllegalArgumentException("Introduce un número válido")

internal val bands =
    listOf(Color(0xFF35844E), Color(0xFF9B7900), Color(0xFFBA5700), Color(0xFFBD333D))
private val sections = listOf("Sesión", "Favoritos", "Histórico", "Perfil", "Ajustes")
private val icons =
    listOf(
        Icons.Outlined.Timeline,
        Icons.Outlined.StarBorder,
        Icons.Outlined.History,
        Icons.Outlined.Person,
        Icons.Outlined.Tune,
    )

@Composable
fun BiroApp(vm: BiroViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val dark =
        when (state.settings.theme) {
            "Claro" -> false
            "Oscuro" -> true
            else -> isSystemInDarkTheme()
        }
    val scheme =
        if (dark)
            darkColorScheme(
                primary = Color(0xFFA2DFC0),
                background = Color(0xFF101C1C),
                surface = Color(0xFF152323),
            )
        else
            lightColorScheme(
                primary = Color(0xFF24654E),
                background = Color(0xFFF6F8F3),
                surface = Color(0xFFF6F8F3),
            )
    MaterialTheme(colorScheme = scheme) {
        var selected by rememberSaveable { mutableIntStateOf(0) }
        var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
        val snackbar = remember { SnackbarHostState() }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        var now by remember { mutableLongStateOf(vm.clock.millis()) }
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    now = vm.clock.millis()
                    delay(10_000)
                }
            }
        }
        LaunchedEffect(state.ready, state.sessions, state.settings, now) {
            if (state.ready)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    vm.notifications.refresh()
                }
        }
        LaunchedEffect(message) {
            message?.let {
                snackbar.showSnackbar(it)
                vm.clearMessage()
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("biro", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text(
                                "Tu registro personal",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    sections.forEachIndexed { index, title ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = {
                                selected = index
                                detailId = null
                            },
                            icon = { Icon(icons[index], contentDescription = title) },
                            label = { Text(title, maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            if (!state.ready)
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            else
                Column(
                    Modifier.padding(padding)
                        .imePadding()
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (selected) {
                        0 -> {
                            val current = state.sessions.firstOrNull { it.session.active == 1 }
                            Text(
                                "Sesión actual",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (current == null) {
                                val latest = state.sessions.firstOrNull()
                                if (latest != null)
                                    EstimateCard(
                                        vm.model.valueAt(latest.timeline(), now),
                                        state.settings.thresholds,
                                    )
                                else
                                    Text(
                                        "Registra tus bebidas y observa una evolución orientativa."
                                    )
                                if (state.profile == null) {
                                    Text(
                                        "Primero configura tu perfil para poder iniciar una sesión."
                                    )
                                    Button(
                                        onClick = { selected = 3 },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Configurar perfil")
                                    }
                                } else
                                    Button(
                                        onClick = { vm.action { vm.repository.start() } },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, null)
                                        Text("Iniciar sesión")
                                    }
                                if (latest != null)
                                    Text(
                                        "El nivel residual continúa después de finalizar. La próxima sesión lo incorporará automáticamente.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                            } else SessionContent(current, state, vm, now, editable = true)
                            NoticeCard()
                        }
                        1 -> FavoritesScreen(state, vm)
                        2 -> {
                            val detail = state.sessions.find { it.session.id == detailId }
                            if (detail == null)
                                HistoryScreen(state, now, onOpen = { detailId = it })
                            else {
                                TextButton(onClick = { detailId = null }) {
                                    Text("← Todas las sesiones")
                                }
                                Text(
                                    "Detalle de sesión",
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                SessionContent(
                                    detail,
                                    state,
                                    vm,
                                    now,
                                    editable =
                                        state.sessions.firstOrNull()?.session?.id ==
                                            detail.session.id,
                                )
                                NoticeCard()
                            }
                        }
                        3 -> ProfileScreen(state, vm)
                        4 -> SettingsScreen(state, vm)
                    }
                    Spacer(Modifier.height(16.dp))
                }
        }
    }
}

@Composable
private fun NoticeCard() {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Text(NOTICE, Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun EstimateCard(value: Double, thresholds: Thresholds) {
    val band = thresholds.band(value)
    val range =
        when (band) {
            0 -> "Menos de ${number(thresholds.yellow)}"
            1 -> "Desde ${number(thresholds.yellow)} hasta menos de ${number(thresholds.orange)}"
            2 -> "Desde ${number(thresholds.orange)} hasta menos de ${number(thresholds.red)}"
            else -> "Desde ${number(thresholds.red)}"
        }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ESTIMACIÓN · SANGRE", style = MaterialTheme.typography.labelLarge)
            Text(
                "${number(value)} g/L",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                color = bands[band],
                contentColor = Color.White,
                shape = RoundedCornerShape(24.dp),
            ) {
                Text(
                    listOf("Verde", "Amarillo", "Naranja", "Rojo")[band],
                    Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    fontWeight = FontWeight.Bold,
                )
            }
            Text("$range g/L", style = MaterialTheme.typography.bodySmall)
            Text(
                "Los colores indican intervalos, no seguridad.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SessionContent(
    bundle: SessionBundle,
    state: UiState,
    vm: BiroViewModel,
    now: Long,
    editable: Boolean,
) {
    val session = bundle.session
    val timeline = remember(bundle) { bundle.timeline() }
    var editor by remember { mutableStateOf<ConsumptionEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var finish by remember { mutableStateOf(false) }
    var deleteSession by remember { mutableStateOf(false) }
    var deleteDrink by remember { mutableStateOf<ConsumptionEntity?>(null) }
    val reference = session.end ?: now
    Text(
        "${date(session.start)} · ${if (session.end == null) "En curso" else "Finalizada"}",
        style = MaterialTheme.typography.bodyMedium,
    )
    EstimateCard(
        vm.model.valueAt(timeline, if (session.end == null) now else session.end),
        state.settings.thresholds,
    )
    if (session.end != null)
        Text(
            "Valor estimado al finalizar. Cerrar la sesión no elimina el alcohol residual.",
            style = MaterialTheme.typography.bodySmall,
        )
    val elapsed = ((reference - session.start).coerceAtLeast(0) / 60_000)
    Text(
        "${elapsed / 60} h ${elapsed % 60} min · ${bundle.drinks.size} bebidas · ${number(bundle.drinks.sumOf { it.beverage().grams }, 1)} g de etanol"
    )
    if (session.initialBac > 0 || bundle.residuals.isNotEmpty())
        Text(
            "Continuidad inicial: ${number(session.initialBac)} g/L y ${bundle.residuals.size} aportes con absorción pendiente.",
            style = MaterialTheme.typography.bodySmall,
        )
    if (session.active == 1) {
        Text("Añadir desde favoritos", style = MaterialTheme.typography.titleMedium)
        if (state.favorites.isEmpty())
            Text("Añade favoritos en su pestaña o registra una bebida personalizada.")
        state.favorites.forEach { favorite ->
            OutlinedButton(
                onClick = {
                    vm.action {
                        vm.repository.saveDrink(
                            0,
                            session.id,
                            favorite.beverage(),
                            vm.clock.millis(),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${favorite.name} · ${number(favorite.volumeMl, 0)} ml · ${number(favorite.abv, 1)} %"
                )
            }
        }
        Button(
            onClick = {
                editor = null
                adding = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Registrar otra bebida")
        }
    }
    Text("Evolución estimada", style = MaterialTheme.typography.titleLarge)
    AlcoholChart(timeline, bundle.drinks.map { it.at }, reference, vm.model)
    Text(
        "Hora local · Línea continua: periodo registrado. Discontinua: proyección sin más consumos. Los puntos indican bebidas. No son mediciones reales.",
        style = MaterialTheme.typography.bodySmall,
    )
    Text("Bebidas registradas", style = MaterialTheme.typography.titleLarge)
    if (bundle.drinks.isEmpty()) Text("Todavía no hay bebidas.")
    bundle.drinks.sortedWith(compareBy({ it.at }, { it.id })).forEach { drink ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(drink.name, fontWeight = FontWeight.Bold)
                Text(
                    "${date(drink.at)} · ${number(drink.volumeMl, 0)} ml · ${number(drink.abv, 1)} %"
                )
                Text(
                    "${number(drink.beverage().grams, 1)} g de etanol",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (editable)
                    Row {
                        TextButton(
                            onClick = {
                                editor = drink
                                adding = true
                            }
                        ) {
                            Text("Editar")
                        }
                        TextButton(onClick = { deleteDrink = drink }) { Text("Eliminar") }
                    }
            }
        }
    }
    if (!editable)
        Text(
            "Bebidas en solo lectura: una sesión posterior conserva su estado residual al comenzar.",
            style = MaterialTheme.typography.bodySmall,
        )
    SessionEntries(bundle, vm)
    Text("Parámetros conservados", style = MaterialTheme.typography.titleMedium)
    Text(
        "${number(session.weightKg, 1)} kg · ${Physiology.valueOf(session.physiology).label} · Vd ${number(session.distribution)} L/kg\nEliminación ${number(session.beta)} g/L/h · Absorción ${session.absorptionMs / 60_000} min\nModelo ${session.modelVersion}",
        style = MaterialTheme.typography.bodySmall,
    )
    if (session.active == 1)
        OutlinedButton(onClick = { finish = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Finalizar sesión")
        }
    else TextButton(onClick = { deleteSession = true }) { Text("Eliminar sesión") }
    if (adding)
        BeverageEditor(
            title = if (editor == null) "Registrar bebida" else "Editar consumo",
            initial = editor?.beverage(),
            initialAt = editor?.at ?: vm.clock.millis(),
            onDismiss = { adding = false },
        ) { beverage, at ->
            vm.action {
                vm.repository.saveDrink(editor?.id ?: 0, session.id, beverage, requireNotNull(at))
                adding = false
            }
        }
    if (finish)
        Confirm(
            "Finalizar sesión",
            "Se cerrará el registro. La estimación y la proyección seguirán teniendo en cuenta la absorción y eliminación.",
            { finish = false },
        ) {
            vm.action {
                vm.repository.finish(session.id)
                finish = false
            }
        }
    if (deleteSession)
        Confirm(
            "Eliminar sesión",
            "Se eliminarán sus bebidas. Los estados residuales numéricos ya conservados en otras sesiones permanecerán. Esta acción no se puede deshacer.",
            { deleteSession = false },
        ) {
            vm.action {
                vm.repository.deleteSession(session.id)
                deleteSession = false
            }
        }
    deleteDrink?.let { drink ->
        Confirm(
            "Eliminar consumo",
            "Se recalculará la curva sin esta bebida.",
            { deleteDrink = null },
        ) {
            vm.action {
                vm.repository.deleteDrink(drink)
                deleteDrink = null
            }
        }
    }
}

@Composable
private fun FavoritesScreen(state: UiState, vm: BiroViewModel) {
    var editing by remember { mutableStateOf<FavoriteEntity?>(null) }
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<FavoriteEntity?>(null) }
    Text(
        "Tus favoritos",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Text(
        "Atajos para registrar tus bebidas habituales. Comprueba siempre el volumen y la graduación de la etiqueta."
    )
    Button(
        onClick = {
            editing = null
            open = true
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Añadir favorito")
    }
    state.favorites.forEach { favorite ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(favorite.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${number(favorite.volumeMl, 0)} ml · ${number(favorite.abv, 1)} % · ${number(favorite.beverage().grams, 1)} g etanol"
                )
                Row {
                    TextButton(
                        onClick = {
                            editing = favorite
                            open = true
                        }
                    ) {
                        Text("Editar")
                    }
                    TextButton(onClick = { deleting = favorite }) { Text("Quitar de favoritos") }
                }
            }
        }
    }
    if (open)
        BeverageEditor("Bebida favorita", editing?.beverage(), null, { open = false }) { beverage, _
            ->
            vm.action {
                vm.repository.saveFavorite(editing?.id ?: 0, beverage)
                open = false
            }
        }
    deleting?.let { favorite ->
        Confirm(
            "Quitar favorito",
            "Los consumos ya registrados conservarán sus datos.",
            { deleting = null },
        ) {
            vm.action {
                vm.repository.dao.deleteFavorite(favorite)
                deleting = null
            }
        }
    }
}

@Composable
private fun HistoryScreen(state: UiState, now: Long, onOpen: (Long) -> Unit) {
    Text(
        "Tu histórico",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Text("Un registro de lo que anotaste y una reconstrucción de su evolución estimada.")
    if (state.sessions.isEmpty()) Text("Tus sesiones aparecerán aquí.")
    state.sessions.forEach { bundle ->
        val s = bundle.session
        val minutes = (((s.end ?: now) - s.start) / 60_000).coerceAtLeast(0)
        Card(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(date(s.start), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (s.end == null) "En curso" else "Finalizada"} · ${minutes / 60} h ${minutes % 60} min"
                )
                Text(
                    "${bundle.drinks.size} bebidas · ${number(bundle.drinks.sumOf { it.beverage().grams }, 1)} g de etanol"
                )
                Text("Ver gráfica y detalle →", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ProfileScreen(state: UiState, vm: BiroViewModel) {
    var weight by
        rememberSaveable(state.profile?.weightKg) {
            mutableStateOf(state.profile?.weightKg?.toString() ?: "")
        }
    var physiology by
        rememberSaveable(state.profile?.physiology) {
            mutableStateOf(state.profile?.physiology ?: Physiology.FEMALE.name)
        }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var error by remember { mutableStateOf<String?>(null) }
    Text("Tu perfil", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
        "El peso y el coeficiente de distribución determinan la estimación. Los cambios se aplican a nuevas sesiones."
    )
    OutlinedTextField(
        weight,
        { weight = it },
        label = { Text("Peso en kg") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) keyboard?.show() },
    )
    Text(
        "Sexo fisiológico · aproximación del volumen de distribución",
        style = MaterialTheme.typography.titleSmall,
    )
    Physiology.entries.forEach { option ->
        Row(
            Modifier.fillMaxWidth().selectableProfile { physiology = option.name },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = physiology == option.name,
                onClick = { physiology = option.name },
            )
            Text("${option.label} · ${number(option.distribution)} L/kg")
        }
    }
    Text(
        "Estos coeficientes poblacionales son simplificaciones y pueden no representar tu composición corporal. La edad y la altura no se solicitan porque este modelo no las utiliza. Tampoco corrige por comida, enfermedades, medicación o tolerancia.",
        style = MaterialTheme.typography.bodySmall,
    )
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(
        onClick = {
            try {
                val profile = Profile(decimal(weight), Physiology.valueOf(physiology))
                error = null
                focus.clearFocus()
                keyboard?.hide()
                vm.saveProfile(profile)
            } catch (e: IllegalArgumentException) {
                error = e.message
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Guardar perfil")
    }
    NoticeCard()
}

private fun Modifier.selectableProfile(onClick: () -> Unit) =
    this.clickable(onClick = onClick).heightIn(min = 48.dp)

@Composable
private fun SettingsScreen(state: UiState, vm: BiroViewModel) {
    val settings = state.settings
    var yellow by
        rememberSaveable(settings) { mutableStateOf(settings.thresholds.yellow.toString()) }
    var orange by
        rememberSaveable(settings) { mutableStateOf(settings.thresholds.orange.toString()) }
    var red by rememberSaveable(settings) { mutableStateOf(settings.thresholds.red.toString()) }
    var theme by rememberSaveable(settings) { mutableStateOf(settings.theme) }
    var error by remember { mutableStateOf<String?>(null) }
    Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text("Intervalos de color", style = MaterialTheme.typography.titleLarge)
    Text(
        "Valores orientativos de visualización, sin relación con límites legales. Cada umbral pertenece a la franja superior."
    )
    listOf(
            Triple("Inicio amarillo · g/L", yellow, { v: String -> yellow = v }),
            Triple("Inicio naranja · g/L", orange, { v: String -> orange = v }),
            Triple("Inicio rojo · g/L", red, { v: String -> red = v }),
        )
        .forEach { (label, value, update) ->
            OutlinedTextField(
                value,
                update,
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
            )
        }
    Text("Apariencia", style = MaterialTheme.typography.titleLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Sistema", "Claro", "Oscuro").forEach {
            FilterChip(selected = theme == it, onClick = { theme = it }, label = { Text(it) })
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(
        onClick = {
            try {
                val thresholds = Thresholds(decimal(yellow), decimal(orange), decimal(red))
                error = null
                vm.saveSettings(Settings(thresholds, theme, settings.notifications))
            } catch (e: IllegalArgumentException) {
                error = e.message
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Guardar ajustes")
    }
    NotificationSettings(state, vm)
    Text("Cómo se estima", style = MaterialTheme.typography.titleLarge)
    Text(
        "Etanol (g) = ml × graduación / 100 × 0,789. Potencial (g/L) = etanol / (peso × Vd). Cada bebida aporta su potencial gradualmente durante 60 minutos desde la hora registrada, que representa el comienzo del consumo. Se resta 0,15 g/L por hora una sola vez del nivel conjunto, sin bajar de cero. Absorción uniforme y eliminación constante son supuestos de simulación, no parámetros medidos."
    )
    Text("Referencias", style = MaterialTheme.typography.titleMedium)
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    TextButton(
        onClick = {
            uri.openUri(
                "https://www.nist.gov/system/files/documents/2022/05/02/OSAC%202020-S-0003_Guidelines%20for%20Performing%20Alcohol%20Calculations%20in%20Forensic%20Tox_REGISTRY%20VERSION.pdf"
            )
        }
    ) {
        Text("OSAC / NIST · cálculos y variabilidad")
    }
    TextButton(
        onClick = { uri.openUri("https://www.niaaa.nih.gov/publications/alcohol-metabolism") }
    ) {
        Text("NIAAA · metabolismo del alcohol")
    }
    Text(
        "Datos guardados solo en este dispositivo, sin copia automática en la nube. Desinstalar la aplicación elimina el registro. Las sesiones posteriores conservan un estado residual numérico aunque se elimine la sesión de origen.",
        style = MaterialTheme.typography.bodySmall,
    )
    NoticeCard()
}

@Composable
internal fun Confirm(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun BeverageEditor(
    title: String,
    initial: Beverage?,
    initialAt: Long?,
    onDismiss: () -> Unit,
    onSave: (Beverage, Long?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var volume by rememberSaveable { mutableStateOf(initial?.volumeMl?.toString() ?: "") }
    var abv by rememberSaveable { mutableStateOf(initial?.abv?.toString() ?: "") }
    val formatter = remember {
        DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)
    }
    val initialText = remember {
        initialAt?.let { formatter.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) }
            ?: ""
    }
    var time by rememberSaveable { mutableStateOf(initialText) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    name,
                    { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                )
                OutlinedTextField(
                    volume,
                    { volume = it },
                    label = { Text("Volumen · ml") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    abv,
                    { abv = it },
                    label = { Text("Graduación · %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                if (initialAt != null) {
                    OutlinedTextField(
                        time,
                        { time = it },
                        label = { Text("Inicio del consumo · hora local") },
                        supportingText = { Text("dd/MM/aaaa HH:mm:ss") },
                        singleLine = true,
                    )
                    Text(
                        "El modelo distribuye la absorción durante 60 minutos desde esta hora.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val beverage = Beverage(name.trim(), decimal(volume), decimal(abv))
                        val at =
                            if (initialAt == null) null
                            else if (time == initialText) initialAt
                            else {
                                val local = LocalDateTime.parse(time, formatter)
                                val zone = ZoneId.systemDefault()
                                val offsets = zone.rules.getValidOffsets(local)
                                require(offsets.size == 1) {
                                    "Hora inexistente o ambigua por cambio horario. Usa una hora inequívoca."
                                }
                                local.toInstant(offsets.single()).toEpochMilli()
                            }
                        onSave(beverage, at)
                    } catch (e: Exception) {
                        error = e.message ?: "Revisa los datos y el formato de fecha"
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
