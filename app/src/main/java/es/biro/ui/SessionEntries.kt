package es.biro.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.biro.BiroViewModel
import es.biro.core.*
import es.biro.data.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Composable
internal fun SessionEntries(bundle: SessionBundle, vm: BiroViewModel) {
    var kind by remember { mutableStateOf<EntryKind?>(null) }
    var editing by remember { mutableStateOf<SessionEntryEntity?>(null) }
    var deleting by remember { mutableStateOf<SessionEntryEntity?>(null) }
    Text("Agua y comida", style = MaterialTheme.typography.titleLarge)
    val water = bundle.entries.filter { it.kind == EntryKind.WATER.name }
    Text(
        "${water.size} registros de agua · ${number(water.sumOf { it.volumeMl ?: 0.0 }, 0)} ml · ${bundle.entries.count { it.kind == EntryKind.FOOD.name }} comidas"
    )
    Text(
        "El agua y la comida no restan alcohol a esta estimación. Comer puede ralentizar la absorción; no acelera la eliminación del alcohol ya absorbido.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (bundle.session.active == 1) {
        OutlinedButton(
            onClick = {
                kind = EntryKind.WATER
                editing = null
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Registrar vaso de agua")
        }
        OutlinedButton(
            onClick = {
                kind = EntryKind.FOOD
                editing = null
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Registrar comida")
        }
    }
    bundle.entries
        .sortedBy { it.at }
        .forEach { entry ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (entry.kind == EntryKind.WATER.name)
                            "Agua · ${number(entry.volumeMl ?: 0.0, 0)} ml"
                        else "Comida",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(entry.note)
                    Text(date(entry.at), style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(
                            onClick = {
                                editing = entry
                                kind = EntryKind.valueOf(entry.kind)
                            }
                        ) {
                            Text("Editar registro")
                        }
                        TextButton(onClick = { deleting = entry }) { Text("Eliminar registro") }
                    }
                }
            }
        }
    kind?.let { selected ->
        EntryEditor(selected, editing, vm.clock.millis(), { kind = null }) { entry, at ->
            vm.action {
                vm.repository.saveEntry(editing?.id ?: 0, bundle.session.id, entry, at)
                kind = null
            }
        }
    }
    deleting?.let { entry ->
        Confirm(
            "Eliminar registro",
            "Se quitará este registro de agua o comida. La curva de alcohol no cambia.",
            { deleting = null },
        ) {
            vm.action {
                vm.repository.deleteEntry(entry)
                deleting = null
            }
        }
    }
}

@Composable
private fun EntryEditor(
    kind: EntryKind,
    initial: SessionEntryEntity?,
    now: Long,
    onDismiss: () -> Unit,
    onSave: (SessionEntry, Long) -> Unit,
) {
    var note by rememberSaveable {
        mutableStateOf(initial?.note ?: if (kind == EntryKind.WATER) "Vaso de agua" else "")
    }
    var volume by rememberSaveable { mutableStateOf(initial?.volumeMl?.toString() ?: "250") }
    val initialAt = remember { initial?.at ?: now }
    val format = remember {
        DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)
    }
    val originalTime = remember {
        format.format(Instant.ofEpochMilli(initialAt).atZone(ZoneId.systemDefault()))
    }
    var time by rememberSaveable { mutableStateOf(originalTime) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar ${kind.label.lowercase()}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(note, { note = it }, label = { Text("Descripción") })
                if (kind == EntryKind.WATER)
                    OutlinedTextField(
                        volume,
                        { volume = it },
                        label = { Text("Agua · ml") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                OutlinedTextField(
                    time,
                    { time = it },
                    label = { Text("Fecha y hora local") },
                    supportingText = { Text("dd/MM/aaaa HH:mm:ss") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val entry =
                            SessionEntry(
                                kind,
                                note.trim(),
                                if (kind == EntryKind.WATER) decimal(volume) else null,
                            )
                        val at =
                            if (time == originalTime) initialAt
                            else {
                                val local = LocalDateTime.parse(time, format)
                                val offsets = ZoneId.systemDefault().rules.getValidOffsets(local)
                                require(offsets.size == 1) {
                                    "Hora inexistente o ambigua por cambio horario"
                                }
                                local.toInstant(offsets.single()).toEpochMilli()
                            }
                        onSave(entry, at)
                    } catch (e: Exception) {
                        error = e.message ?: "Revisa los datos"
                    }
                }
            ) {
                Text("Guardar registro")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
