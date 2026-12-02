package es.biro.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import es.biro.BiroViewModel
import es.biro.UiState

@Composable
internal fun NotificationSettings(state: UiState, vm: BiroViewModel) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var permitted by remember { mutableStateOf(vm.notifications.permitted()) }
    var exact by remember { mutableStateOf(vm.notifications.exactPermitted()) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permitted = vm.notifications.permitted()
                exact = vm.notifications.exactPermitted()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permitted = granted && vm.notifications.permitted()
            vm.saveSettings(state.settings.copy(notifications = permitted))
        }
    Text("Notificaciones y reloj", style = MaterialTheme.typography.titleLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Avisar al subir de franja", modifier = Modifier.weight(1f))
        Switch(
            checked = state.settings.notifications,
            onCheckedChange = { enable ->
                if (enable && Build.VERSION.SDK_INT >= 33 && !vm.notifications.permitted())
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else vm.saveSettings(state.settings.copy(notifications = enable))
            },
        )
    }
    Text(
        "Avisos al alcanzar amarillo, naranja y rojo, incluso con la app cerrada y durante la absorción tras finalizar una sesión. No se avisa al bajar. Cambiar umbrales o corregir consumos reinicia el seguimiento desde ese momento.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (!permitted)
        Text(
            "Las notificaciones están bloqueadas en Android. Permítelas para recibir los avisos.",
            color = MaterialTheme.colorScheme.error,
        )
    OutlinedButton(
        onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    ) {
        Text("Permisos de notificaciones")
    }
    Button(onClick = { vm.notifications.test() }, enabled = permitted) {
        Text("Enviar aviso de prueba")
    }
    Text(
        if (exact)
            "Programación precisa permitida. Android aún puede retrasar avisos por ahorro de batería."
        else
            "Sin permiso de alarmas precisas, Android puede retrasar los avisos, incluso varios minutos. Puedes permitirlas para mejorar la puntualidad.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (Build.VERSION.SDK_INT >= 31 && !exact)
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${context.packageName}"),
                    )
                )
            }
        ) {
            Text("Permitir alarmas precisas")
        }
    Text(
        "Garmin Forerunner 245: empareja el reloj con el teléfono mediante Garmin Connect. En Garmin Connect, Ajustes → Notificaciones / Notificaciones inteligentes, permite Biro. Activa las notificaciones Bluetooth en el reloj y concede a Garmin Connect acceso a las notificaciones si lo solicita. La recepción en el reloj se comprueba con el teléfono y reloj reales; el emulador solo prueba el aviso Android.",
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(4.dp))
}
