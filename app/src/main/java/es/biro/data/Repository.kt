package es.biro.data

import androidx.room.withTransaction
import es.biro.core.*
import java.time.Clock

class Repository(private val db: BiroDatabase, private val clock: Clock = Clock.systemUTC()) {
    val dao = db.dao()
    private val model = AlcoholModel(clock)

    suspend fun seed() =
        db.withTransaction {
            if (dao.metadata() == null) {
                listOf(
                        FavoriteEntity(name = "Tercio de cerveza", volumeMl = 330.0, abv = 5.0),
                        FavoriteEntity(name = "Copa de vino tinto", volumeMl = 150.0, abv = 13.0),
                        FavoriteEntity(name = "Vermut", volumeMl = 100.0, abv = 15.0),
                    )
                    .forEach { dao.saveFavorite(it) }
                dao.markSeeded(Metadata())
            }
        }

    suspend fun saveProfile(profile: Profile) =
        dao.saveProfile(
            ProfileEntity(weightKg = profile.weightKg, physiology = profile.physiology.name)
        )

    suspend fun saveFavorite(id: Long, beverage: Beverage) =
        dao.saveFavorite(FavoriteEntity(id, beverage.name, beverage.volumeMl, beverage.abv))

    suspend fun start(): Long =
        db.withTransaction {
            val profile =
                requireNotNull(dao.profile()) { "Configura y guarda tu perfil antes de iniciar" }
                    .domain()
            val now = clock.millis()
            val latest = dao.latest()
            require(latest?.session?.active == null) { "Ya hay una sesión abierta" }
            require(latest == null || now >= requireNotNull(latest.session.end)) {
                "El reloj es anterior a la última sesión"
            }
            val carry = latest?.let { model.carryForward(it.timeline(), now) } ?: Timeline(now)
            val id =
                dao.insertSession(
                    SessionEntity(
                        start = now,
                        weightKg = profile.weightKg,
                        physiology = profile.physiology.name,
                        distribution = profile.physiology.distribution,
                        initialBac = carry.initial,
                    )
                )
            dao.insertResiduals(
                carry.doses.map {
                    ResidualEntity(
                        sessionId = id,
                        start = it.start,
                        end = it.end,
                        potential = it.potential,
                    )
                }
            )
            id
        }

    suspend fun finish(id: Long) =
        db.withTransaction {
            val bundle = requireNotNull(dao.session(id))
            val now = clock.millis()
            require(
                now >= bundle.session.start &&
                    bundle.drinks.all { it.at <= now } &&
                    bundle.entries.all { it.at <= now }
            ) {
                "Revisa la fecha del dispositivo antes de finalizar"
            }
            dao.finish(id, now)
        }

    suspend fun saveDrink(id: Long, sessionId: Long, beverage: Beverage, at: Long) =
        db.withTransaction {
            val bundle = requireNotNull(dao.session(sessionId)) { "La sesión ya no existe" }
            require(dao.laterSessions(bundle.session.id) == 0) {
                "Las sesiones con una sesión posterior son de solo lectura para conservar su continuidad"
            }
            ConsumptionRules.validateTime(
                at,
                bundle.session.start,
                bundle.session.end,
                clock.millis(),
            )
            require(id == 0L || bundle.drinks.any { it.id == id }) { "El consumo ya no existe" }
            dao.saveDrink(
                ConsumptionEntity(id, sessionId, beverage.name, beverage.volumeMl, beverage.abv, at)
            )
        }

    suspend fun deleteDrink(drink: ConsumptionEntity) =
        db.withTransaction {
            val bundle = requireNotNull(dao.session(drink.sessionId))
            require(dao.laterSessions(bundle.session.id) == 0) {
                "Esta sesión es de solo lectura porque existe una posterior"
            }
            dao.deleteDrink(drink.id, drink.sessionId)
        }

    suspend fun saveEntry(id: Long, sessionId: Long, entry: SessionEntry, at: Long) =
        db.withTransaction {
            val bundle = requireNotNull(dao.session(sessionId)) { "La sesión ya no existe" }
            ConsumptionRules.validateTime(
                at,
                bundle.session.start,
                bundle.session.end,
                clock.millis(),
            )
            require(id == 0L || bundle.entries.any { it.id == id }) { "El registro ya no existe" }
            dao.saveEntry(
                SessionEntryEntity(id, sessionId, entry.kind.name, entry.note, entry.volumeMl, at)
            )
        }

    suspend fun deleteEntry(entry: SessionEntryEntity) = dao.deleteEntry(entry.id, entry.sessionId)

    suspend fun deleteSession(id: Long) =
        db.withTransaction {
            val bundle = requireNotNull(dao.session(id))
            require(bundle.session.active == null) { "Finaliza la sesión antes de eliminarla" }
            dao.deleteSession(id)
        }
}
