package es.biro.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.biro.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersonalFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun profileSessionFavoriteHistoryAndSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("biro.db")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Configurar perfil").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Configurar perfil").performClick()
            compose.onNodeWithText("Peso en kg").performClick().assertIsFocused()
            compose.onNodeWithText("Peso en kg").performTextInput("70")
            compose.onNodeWithText("Guardar perfil").performScrollTo().performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Perfil guardado").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Peso en kg").performTextReplacement("75,5")
            compose.onNodeWithText("Guardar perfil").performScrollTo().performClick()
            compose.onNodeWithText("Sesión", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Iniciar sesión").performClick()
            compose.waitUntil(5000) {
                compose
                    .onAllNodesWithText("Añadir desde favoritos")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose
                .onNodeWithText("Tercio de cerveza", substring = true)
                .performScrollTo()
                .performClick()
            compose.onNodeWithText("Bebidas registradas").performScrollTo()
            compose.waitUntil(5000) {
                compose
                    .onAllNodesWithText("Tercio de cerveza", substring = false)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText("13,0 g de etanol").performScrollTo().assertIsDisplayed()
            compose
                .onNodeWithText("Registrar vaso de agua")
                .performScrollTo()
                .performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.onNodeWithText("Guardar registro").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Agua · 250 ml").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Registrar comida").performScrollTo().performSemanticsAction(
                SemanticsActions.OnClick
            ) {
                it()
            }
            compose.onNodeWithText("Descripción").performTextInput("Cena de prueba")
            compose.onNodeWithText("Guardar registro").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Cena de prueba").fetchSemanticsNodes().isNotEmpty()
            }
            scenario.recreate()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Sesión actual").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Finalizar sesión").performScrollTo().performSemanticsAction(
                SemanticsActions.OnClick
            ) {
                it()
            }
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Confirmar").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Confirmar").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Iniciar sesión").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Histórico", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Ver gráfica y detalle →").performClick()
            compose.onNodeWithText("Evolución estimada").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
                context.getExternalFilesDir(null)!!.resolve("historial.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            compose.onNodeWithText("Ajustes", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Inicio amarillo · g/L").performTextReplacement("0,3")
            compose.onNodeWithText("Guardar ajustes").performScrollTo().performSemanticsAction(
                SemanticsActions.OnClick
            ) {
                it()
            }
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Ajustes guardados").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
