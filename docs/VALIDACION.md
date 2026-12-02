# Verificación · 28 de noviembre de 2026

## Resultado

- **14 pruebas JVM del motor: correctas**, sin fallos ni omitidas.
- **8 pruebas instrumentadas de repositorio/Room: correctas**.
- **1 recorrido completo de interfaz Compose: correcto**.
- **APK de depuración generado e instalado en el emulador**.
- **Android Lint: cero errores**. Quedan 12 avisos `GradleDependency` sobre versiones más recientes de dependencias. Se han fijado las versiones que se han compilado y probado aquí.
- **Spotless: aplicado y comprobado correctamente**.

Entorno: macOS ARM64, JDK Microsoft 21.0.9, Gradle Wrapper 8.11.1, Android Gradle Plugin 8.9.2, Kotlin 2.1.20, SDK / Build Tools 35, emulador Pixel 7 ARM64 con Android 15 (API 35).

Comandos finales ejecutados, en este orden:

```sh
./gradlew spotlessApply
./gradlew :core:test :app:lintDebug :app:assembleDebug :app:connectedDebugAndroidTest spotlessCheck -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

También se ejecutó `:app:testDebugUnitTest`; este módulo no contiene pruebas JVM propias (`NO-SOURCE`): las pruebas JVM están en `core` y las de Android en `app/src/androidTest`.

## Cobertura significativa

El motor comprueba gramos/unidades con resultados numéricos conocidos, ausencia de consumos, graduación cero, absorción, bajada, eliminación única al sumar bebidas, tiempos desordenados, reconstrucción tras corregir, huecos largos, límite cero, arrastre durante y después de la absorción, incorporación de otro consumo sin duplicar el residual, final de proyección, límites de colores y rechazo de entradas/fechas inválidas.

Las pruebas de Room comprueban copias históricas de perfil y bebida, exclusión de sesiones simultáneas, arrastre equivalente a una simulación continua, edición y borrado de consumos, borrado de sesión, rechazo de fechas futuras sin escribir, precarga única de favoritos, protección de sesiones anteriores y reapertura real de una base de datos en disco.

El recorrido de interfaz configura el perfil, registra una cerveza desde favoritos, comprueba los gramos, recrea la actividad, finaliza con confirmación, abre histórico/gráfica y modifica un umbral aceptando coma decimal. El cierre tras recreación usa la acción semántica de accesibilidad para evitar un desfase de coordenadas del toque automatizado. Se comprobó además el cierre mediante un toque real con ADB y su diálogo de confirmación.

## Revisión visual

Se inspeccionaron las capturas de la pantalla principal y la gráfica histórica del emulador:

- [Pantalla principal](screenshots/principal.png).
- [Gráfica histórica](screenshots/historial.png).

Las capturas contienen datos sintéticos de pruebas. No forman parte de los datos iniciales del APK.

## Límites de la validación

No se ha instalado en un teléfono físico ni probado una matriz de versiones Android, TalkBack o todos los tamaños de letra/pantalla. Se ha verificado persistencia al reabrir la base y al recrear la actividad; no se ha realizado un reinicio completo del dispositivo. Tampoco se ha abierto el proyecto dentro de IntelliJ IDEA: se ha validado mediante Gradle Wrapper.

Las pruebas validan la implementación y sus supuestos matemáticos; no validan su precisión fisiológica. El cálculo no se ha comparado clínicamente con análisis de sangre o alcoholímetros. No se ha generado un APK de publicación ni configurado una clave de firma privada.

## Informes generados

Tras la ejecución, disponibles en:

- `core/build/reports/tests/test/index.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `app/build/reports/lint-results-debug.html`
- APK: `app/build/outputs/apk/debug/app-debug.apk`

## Actualización 1.1 · 28 de noviembre de 2026

- 20 pruebas JVM superadas (las 14 originales más 6 de cruces de nivel y validación de agua/comida).
- 13 pruebas Android únicas superadas en el dispositivo separado **Biro_Test_API35**, puerto 5556: 8 de repositorio, 2 de migración/agua/comida, 2 de notificaciones y 1 recorrido de interfaz. Se ejecutó la suite de 12 pruebas y después las 2 de notificaciones, una ya incluida en la suite anterior.
- La migración de esquema 1 a 2 conserva registros anteriores y se valida contra ambos esquemas exportados.
- Los registros de agua/comida persisten, se editan y borran y no cambian la curva.
- La prueba de avisos reproduce los tres cruces y comprueba que no se dupliquen al recrear el coordinador. La segunda comprueba la entrega **por AlarmManager al receptor, sin actividad abierta**, permitiendo alarmas precisas en el emulador de pruebas.
- El recorrido de interfaz ahora incluye foco y edición del peso, agua y comida, además del histórico y los umbrales.
- Se ha confirmado manualmente el teclado numérico visible y la entrada por eventos de teclado en el emulador personal, restaurando el texto sin guardar cambios en el perfil.
- Se revisó la [gráfica de seis horas con desplazamiento](screenshots/historial-v11.png) usando únicamente datos sintéticos.
- APK 1.1 instalado con `adb install -r` en el emulador personal. Se conserva una copia local previa a la migración en `.tools/biro-before-v11.tar` (no se incluye en Git).

No se ha probado físicamente la recepción en el Garmin Forerunner 245. Requiere Biro en el teléfono real, emparejamiento con Garmin Connect y los permisos de reflejo de notificaciones.

Comandos usados para esta actualización (Spotless se aplicó antes de las comprobaciones):

```sh
./gradlew spotlessApply
ANDROID_SERIAL=emulator-5556 ./gradlew :core:test :app:lintDebug :app:assembleDebug :app:connectedDebugAndroidTest spotlessCheck -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
ANDROID_SERIAL=emulator-5556 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=es.biro.notifications.LevelNotificationsTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```
