package es.biro.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import es.biro.core.Thresholds
import java.io.IOException
import kotlinx.coroutines.flow.*

private val Context.preferences by preferencesDataStore("biro_settings")

data class Settings(
    val thresholds: Thresholds = Thresholds(),
    val theme: String = "Sistema",
    val notifications: Boolean = false,
)

class Preferences(private val context: Context) {
    private val yellow = doublePreferencesKey("yellow")
    private val orange = doublePreferencesKey("orange")
    private val red = doublePreferencesKey("red")
    private val theme = stringPreferencesKey("theme")
    private val notifications = booleanPreferencesKey("notifications")
    val settings =
        context.preferences.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .map {
                Settings(
                    Thresholds(it[yellow] ?: 0.2, it[orange] ?: 0.5, it[red] ?: 0.8),
                    it[theme] ?: "Sistema",
                    it[notifications] ?: false,
                )
            }

    suspend fun save(settings: Settings) {
        require(settings.theme in listOf("Sistema", "Claro", "Oscuro"))
        context.preferences.edit {
            it[yellow] = settings.thresholds.yellow
            it[orange] = settings.thresholds.orange
            it[red] = settings.thresholds.red
            it[theme] = settings.theme
            it[notifications] = settings.notifications
        }
    }
}
