# Biro · registro personal de bebidas

Aplicación Android nativa en Kotlin, en español, con Compose / Material 3. Funciona sin conexión, cuentas, publicidad ni permiso de Internet. **Ofrece una estimación orientativa: no mide la alcoholemia ni determina si puedes conducir.**

## Abrir en IntelliJ IDEA

1. Abre esta carpeta como proyecto Gradle y espera a la sincronización.
2. Necesitas una edición de IntelliJ IDEA que admita los plugins [Android](https://plugins.jetbrains.com/plugin/22989-android) y [Android Design Tools](https://plugins.jetbrains.com/plugin/22990-android-design-tools), instalados y habilitados. Su disponibilidad depende de la versión del IDE. Si tu versión no admite desarrollo Android, abre el mismo proyecto en Android Studio; el código y la compilación por terminal son los mismos.
3. Configura **Gradle JVM: JDK 21**, ya instalada en este equipo en `/Users/sergiocandel/Library/Java/JavaVirtualMachines/ms-21.0.9/Contents/Home`. No ha sido necesario descargar otra JDK. El bytecode de ambos módulos usa Java 17.
4. `local.properties` apunta al SDK instalado para este proyecto en `.tools/android-sdk`. En otro equipo cambia `sdk.dir`; cambia también `org.gradle.java.home` en `gradle.properties` para tu JDK 21.
5. Selecciona el módulo `app`, conecta un Android con depuración USB o crea un dispositivo virtual API 26 o superior, y pulsa Run. Se ha compilado con SDK 35 y Build Tools 35.0.0.

Para compilar desde terminal, usa siempre el wrapper incluido:

```sh
./gradlew spotlessApply
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

Para ejecutar las pruebas, utiliza el dispositivo de pruebas independiente `Biro_Test_API35` en el puerto 5556; nunca el emulador personal. Puedes arrancarlo con `.tools/android-sdk/emulator/emulator -avd Biro_Test_API35 -port 5556`. Las pruebas de avisos programados habilitan las alarmas precisas en ese dispositivo de pruebas:

```sh
./gradlew spotlessApply
ANDROID_SERIAL=emulator-5556 ./gradlew :app:connectedDebugAndroidTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk` (firma de depuración, instalación personal). Puedes instalarlo con:

```sh
.tools/android-sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Probar sin móvil: emulador instalado

En este equipo ya está instalado **Biro_API35**, un Pixel 7 virtual con Android 15 (API 35). No necesitas conectar un teléfono.

Abre una terminal en la carpeta del proyecto y ejecuta:

```sh
cd /Users/sergiocandel/Projects/personal/biro
./scripts/emulator-start.sh
```

Se abrirá una ventana con el teléfono virtual. Mantén esa terminal abierta. En una segunda terminal ejecuta:

```sh
cd /Users/sergiocandel/Projects/personal/biro
./scripts/emulator-run-app.sh
```

El segundo script espera al arranque, aplica el formato, compila el APK, lo instala con `adb install -r` y abre Biro. Puedes repetirlo después de modificar el código: conserva la base de datos y los ajustes. Solo selecciona este emulador, aunque haya otros dispositivos conectados.

Usa el ratón como si fuera tu dedo. Guarda un perfil, inicia una sesión, registra bebidas y consulta el histórico. El emulador puede contener los datos sintéticos usados durante la verificación inicial.

Para comprobar la persistencia, anota un consumo y pulsa el botón Inicio del teléfono virtual; después vuelve a Biro desde el listado de aplicaciones. También puedes cerrar la ventana del emulador y volver a ejecutar los dos scripts: los datos deben seguir allí. Para una comprobación más estricta, usa Ajustes de Android → Aplicaciones → Biro → Forzar detención y vuelve a abrirla.

Para cerrar el emulador, cierra su ventana. Su almacenamiento se conserva. Evita **Wipe Data**, desinstalar Biro, borrar su almacenamiento o eliminar el dispositivo virtual si quieres conservar el registro. Las pruebas instrumentadas están pensadas para un emulador de pruebas: **no las ejecutes sobre un emulador donde tengas datos personales**, porque preparan datos limpios y pueden desinstalar la app.

## Persistencia local

La aplicación real utiliza **Room sobre SQLite**, creada con `Room.databaseBuilder`, no una base en memoria. El fichero se llama `biro.db` y Android lo guarda en el directorio privado de la aplicación, normalmente `/data/user/0/es.biro/databases/`. SQLite puede usar también ficheros auxiliares `-wal` y `-shm`; forman parte de su funcionamiento habitual.

Perfil, favoritos, sesiones y consumos quedan guardados en disco al completarse cada operación. Los ajustes usan DataStore, también persistente. Cerrar la app, matar su proceso o reiniciar Android no borra estos datos. El cierre de una sesión tampoco borra su histórico. La base en memoria aparece únicamente en pruebas aisladas.

En el emulador, ese almacenamiento pertenece al disco virtual del dispositivo, ubicado en `~/.android/avd/Biro_API35.avd/`, y permanece entre arranques. No se ha sustituido por texto porque la persistencia actual ya cumple este requisito. No hay copia de seguridad externa: borrar almacenamiento, desinstalar o eliminar el dispositivo virtual sí elimina los datos correspondientes.

## Uso

- Guarda tu peso y sexo fisiológico en Perfil. El modelo utiliza un coeficiente poblacional y puede no representar tu composición corporal. No pide edad ni altura porque no intervienen en las ecuaciones elegidas.
- Revisa las graduaciones orientativas de los favoritos precargados: cerveza 330 ml / 5 %, vino 150 ml / 13 %, vermut 100 ml / 15 %. Puedes editar, añadir o quitar favoritos.
- Inicia una sesión. Un toque en un favorito registra una bebida con la hora actual. «Registrar otra bebida» permite personalizar los datos.
- La hora representa el **inicio del consumo**. En el formulario puedes modificarla en formato `dd/MM/aaaa HH:mm:ss`, dentro de la sesión y sin fechas futuras. Las horas inexistentes o ambiguas por cambio horario se rechazan al introducirlas manualmente.
- Edita o elimina errores de registro. Finalizar cierra la sesión, pero no lleva la estimación a cero.
- Consulta el histórico, los consumos y la gráfica con proyección discontinua. El indicador de una sesión cerrada muestra el valor al finalizar; el de la pantalla principal sigue actualizando el residual actual.
- Configura colores y tema en Ajustes. Los tres umbrales iniciales son 0,2 / 0,5 / 0,8 g/L; son elecciones de presentación, no límites legales ni sanitarios.

## Cambios de la versión 1.1

- Perfil: el campo de peso solicita el teclado al obtener foco; guardar oculta el teclado. El emulador personal activa tanto el teclado del ordenador como el teclado en pantalla. Si escribes con el ordenador, haz clic primero dentro de la ventana del emulador y en el campo.
- Gráfica: horizonte mínimo de seis horas, cuadrícula y etiquetas horarias, con desplazamiento horizontal. Se extiende si la sesión/proyección dura más.
- Agua y comida: botones propios dentro de la sesión; cada registro guarda hora, descripción y, para el agua, mililitros (250 ml inicialmente). Se muestran el número de registros y el total de agua. Puedes corregirlos o borrarlos, también en sesiones históricas. No alteran el cálculo de alcohol.
- Base de datos: migración explícita de Room 1 a 2, sin borrado destructivo. Conserva perfil, favoritos, sesiones y consumos anteriores.

## Avisos y Garmin Forerunner 245

En **Ajustes → Notificaciones y reloj**, activa «Avisar al subir de franja» y concede el permiso de Android. Se avisa al alcanzar amarillo, naranja y rojo; no al bajar. Cambiar los umbrales o corregir consumos reinicia el seguimiento desde ese momento, sin enviar avisos retrospectivos. Terminar una sesión no cancela las subidas que queden durante la absorción.

Los avisos se programan con AlarmManager y funcionan con la app cerrada; no necesitan mantener una pantalla o un servicio abiertos. Se recalculan tras registros/correcciones, al abrir la app y tras reinicios o actualizaciones. Si Android no permite alarmas precisas, se usa una alarma aproximada y puede haber retrasos. En Ajustes puedes permitir alarmas precisas y abrir la configuración de notificaciones del sistema. El ahorro de batería, No molestar o una detención forzada pueden impedir o retrasar la entrega: tras forzar detención, vuelve a abrir Biro para reprogramar los avisos.

Para tu Forerunner 245:

1. Empareja el reloj con el **teléfono real** mediante Garmin Connect.
2. En Garmin Connect, ve a Ajustes → Notificaciones / Notificaciones inteligentes y permite Biro. Los nombres pueden variar con la versión.
3. Concede a Garmin Connect acceso a notificaciones cuando Android lo solicite y activa las notificaciones Bluetooth en el reloj, tanto durante actividades como fuera de ellas si quieres recibirlas en ambos casos.
4. En Biro, pulsa **Enviar aviso de prueba** y comprueba que llega al teléfono y al reloj.

No hace falta una aplicación propia en el reloj. El emulador permite comprobar el aviso Android; la recepción en el Garmin requiere probar con el teléfono y reloj emparejados. Referencias: [gestionar notificaciones del Forerunner 245](https://www8.garmin.com/manuals/webhelp/forerunner245/EN-US/GUID-5A95D297-7177-4745-ADAF-AC4855E0B7FA.html), [activar notificaciones Bluetooth](https://www8.garmin.com/manuals/webhelp/forerunner245/EN-US/GUID-599D739A-21A7-4EF2-98F4-29258D407B47.html), [permisos de Android](https://developer.android.com/develop/ui/compose/notifications/notification-permission), [alarmas Android](https://developer.android.com/develop/background-work/services/alarms).

## Arquitectura

- `core`: Kotlin/JVM puro; validaciones, unidades, modelo temporal exacto por tramos y reloj inyectable. No depende de Android.
- `app/data`: Room para perfil, favoritos, sesiones, consumos, estados residuales y marca de inicialización; DataStore para umbrales y tema. Transacciones para iniciar, finalizar y corregir; índice único para impedir dos sesiones abiertas.
- `BiroViewModel`: StateFlow, coroutines, operaciones y errores de interfaz.
- `app/ui`: Compose, cinco pestañas, formularios y gráfica Canvas con etiquetas y descripción accesible. Soporta tema claro/oscuro/sistema y escalado de texto.

Cada sesión conserva peso, distribución, eliminación, ventana de absorción y versión del modelo. Cada consumo copia el nombre, volumen y graduación del favorito. Cambiar perfil o favoritos no reescribe el pasado. Los tiempos se guardan como epoch milliseconds y se presentan en la zona local.

La pantalla visible recalcula cada 10 segundos y al volver al primer plano. No necesita servicio ni temporizador activo con la aplicación cerrada. Room conserva el registro tras matar el proceso o reiniciar el móvil.

## Continuidad y correcciones

Al empezar otra sesión se calcula el estado anterior en ese instante: concentración inicial y aportes de absorción que quedan pendientes. Esos aportes conservan su tasa original; las bebidas anteriores no se duplican como consumos nuevos. La continuidad se conserva incluso si cambias de peso entre sesiones.

Los consumos alcohólicos de la última sesión admiten correcciones, también después de finalizarla. Si hay otra sesión posterior, sus consumos alcohólicos son de solo lectura: corregirla exigiría reconstruir explícitamente las sesiones dependientes. Es una limitación deliberada de esta primera versión.

Eliminar una sesión borra sus consumos; los estados residuales numéricos ya guardados en sesiones posteriores permanecen para no alterar sus curvas. No copian nombres ni registros de bebidas anteriores. Se avisa antes de borrar. Para borrar absolutamente todos los datos usa «Borrar almacenamiento» en los ajustes Android de Biro. No hay copia automática en la nube; desinstalar borra los datos.

## Cálculo, pruebas y límites

Consulta [el modelo, sus fuentes y el ejemplo reproducible](docs/MODELO.md) y [la verificación realizada](docs/VALIDACION.md).

La versión inicial muestra solo g/L en sangre. No calcula aire espirado, intervalos de confianza ni recomendaciones de conducción. Los parámetros fisiológicos individuales no se pueden inferir de estos pocos datos. La absorción real no es uniforme y la eliminación real no es idéntica entre personas o situaciones.
