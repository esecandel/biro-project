package es.biro.data

import androidx.room.*
import es.biro.core.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val weightKg: Double,
    val physiology: String,
) {
    fun domain() = Profile(weightKg, Physiology.valueOf(physiology))
}

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val volumeMl: Double,
    val abv: Double,
) {
    fun beverage() = Beverage(name, volumeMl, abv)
}

@Entity(tableName = "sessions", indices = [Index(value = ["active"], unique = true)])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val start: Long,
    val end: Long? = null,
    // SQLite permits multiple NULLs but only one row with active=1.
    val active: Int? = 1,
    val weightKg: Double,
    val physiology: String,
    val initialBac: Double = 0.0,
    val distribution: Double,
    val beta: Double = ELIMINATION,
    val absorptionMs: Long = ABSORPTION_MS,
    val modelVersion: String = MODEL_VERSION,
)

@Entity(
    tableName = "consumptions",
    foreignKeys =
        [
            ForeignKey(
                entity = SessionEntity::class,
                parentColumns = ["id"],
                childColumns = ["sessionId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index("sessionId")],
)
data class ConsumptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val name: String,
    val volumeMl: Double,
    val abv: Double,
    val at: Long,
) {
    fun beverage() = Beverage(name, volumeMl, abv)
}

@Entity(
    tableName = "residuals",
    foreignKeys =
        [
            ForeignKey(
                entity = SessionEntity::class,
                parentColumns = ["id"],
                childColumns = ["sessionId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index("sessionId")],
)
data class ResidualEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val start: Long,
    val end: Long,
    val potential: Double,
)

@Entity(
    tableName = "session_entries",
    foreignKeys =
        [
            ForeignKey(
                entity = SessionEntity::class,
                parentColumns = ["id"],
                childColumns = ["sessionId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index("sessionId")],
)
data class SessionEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val kind: String,
    val note: String,
    val volumeMl: Double?,
    val at: Long,
) {
    fun domain() = SessionEntry(EntryKind.valueOf(kind), note, volumeMl)
}

@Entity(tableName = "metadata") data class Metadata(@PrimaryKey val id: Int = 1)

data class SessionBundle(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val drinks: List<ConsumptionEntity>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val residuals: List<ResidualEntity>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val entries: List<SessionEntryEntity>,
) {
    fun timeline(): Timeline =
        Timeline(
            session.start,
            session.initialBac,
            residuals.map { Dose(it.start, it.end, it.potential) } +
                drinks.map {
                    Dose(
                        it.at,
                        it.at + session.absorptionMs,
                        it.beverage().grams / (session.weightKg * session.distribution),
                    )
                },
            session.beta,
        )
}

@Dao
interface BiroDao {
    @Query("SELECT * FROM profile WHERE id=1") fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id=1") suspend fun profile(): ProfileEntity?

    @Upsert suspend fun saveProfile(profile: ProfileEntity)

    @Query("SELECT * FROM favorites ORDER BY name COLLATE NOCASE")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Upsert suspend fun saveFavorite(favorite: FavoriteEntity)

    @Delete suspend fun deleteFavorite(favorite: FavoriteEntity)

    @Query("SELECT * FROM metadata WHERE id=1") suspend fun metadata(): Metadata?

    @Insert suspend fun markSeeded(value: Metadata)

    @Transaction
    @Query("SELECT * FROM sessions ORDER BY start DESC, id DESC")
    fun observeSessions(): Flow<List<SessionBundle>>

    @Transaction
    @Query("SELECT * FROM sessions ORDER BY start DESC, id DESC LIMIT 1")
    suspend fun latest(): SessionBundle?

    @Transaction
    @Query("SELECT * FROM sessions WHERE id=:id")
    suspend fun session(id: Long): SessionBundle?

    @Query("SELECT COUNT(*) FROM sessions WHERE id > :id") suspend fun laterSessions(id: Long): Int

    @Insert suspend fun insertSession(session: SessionEntity): Long

    @Query("UPDATE sessions SET active=NULL, end=:at WHERE id=:id AND active=1")
    suspend fun finish(id: Long, at: Long)

    @Query("DELETE FROM sessions WHERE id=:id") suspend fun deleteSession(id: Long)

    @Upsert suspend fun saveDrink(drink: ConsumptionEntity)

    @Query("DELETE FROM consumptions WHERE id=:id AND sessionId=:sessionId")
    suspend fun deleteDrink(id: Long, sessionId: Long)

    @Upsert suspend fun saveEntry(entry: SessionEntryEntity)

    @Query("DELETE FROM session_entries WHERE id=:id AND sessionId=:sessionId")
    suspend fun deleteEntry(id: Long, sessionId: Long)

    @Insert suspend fun insertResiduals(rows: List<ResidualEntity>)
}

@Database(
    entities =
        [
            ProfileEntity::class,
            FavoriteEntity::class,
            SessionEntity::class,
            ConsumptionEntity::class,
            ResidualEntity::class,
            Metadata::class,
            SessionEntryEntity::class,
        ],
    version = 2,
    exportSchema = true,
)
abstract class BiroDatabase : RoomDatabase() {
    abstract fun dao(): BiroDao
}

val MIGRATION_1_2 =
    object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `session_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `note` TEXT NOT NULL, `volumeMl` REAL, `at` INTEGER NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_session_entries_sessionId` ON `session_entries` (`sessionId`)"
            )
        }
    }
