package es.biro

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import es.biro.core.*
import es.biro.data.*
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UiState(
    val ready: Boolean = false,
    val profile: ProfileEntity? = null,
    val favorites: List<FavoriteEntity> = emptyList(),
    val sessions: List<SessionBundle> = emptyList(),
    val settings: Settings = Settings(),
)

class BiroViewModel(application: Application) : AndroidViewModel(application) {
    private val database =
        Room.databaseBuilder(application, BiroDatabase::class.java, "biro.db")
            .addMigrations(MIGRATION_1_2)
            .build()
    val notifications = es.biro.notifications.LevelNotifications(application)
    val repository = Repository(database)
    private val preferences = Preferences(application)
    val clock: Clock = Clock.systemUTC()
    val model = AlcoholModel(clock)
    private val initialized = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    val state =
        combine(
                repository.dao.observeProfile(),
                repository.dao.observeFavorites(),
                repository.dao.observeSessions(),
                preferences.settings,
                initialized,
            ) { profile, favorites, sessions, settings, ready ->
                UiState(ready, profile, favorites, sessions, settings)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    init {
        action {
            repository.seed()
            initialized.value = true
        }
    }

    fun action(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    notifications.refresh()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _message.value = error.message ?: "No se pudo guardar el cambio"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun saveSettings(settings: Settings) = action {
        preferences.save(settings)
        _message.value = "Ajustes guardados"
    }

    fun saveProfile(profile: Profile) = action {
        repository.saveProfile(profile)
        _message.value = "Perfil guardado"
    }

    override fun onCleared() {
        database.close()
    }
}
