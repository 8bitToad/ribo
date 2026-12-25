package app.ribo.foodtracker

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "nodes", indices = [Index("parentId")], foreignKeys = [ForeignKey(entity = NodeEntity::class, parentColumns = ["id"], childColumns = ["parentId"], onDelete = ForeignKey.CASCADE)])
data class NodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val isProduct: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
@Entity(tableName = "events", indices = [Index("nodeId"), Index("timestamp")], foreignKeys = [ForeignKey(entity = NodeEntity::class, parentColumns = ["id"], childColumns = ["nodeId"], onDelete = ForeignKey.CASCADE)])
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nodeId: Long,
    val timestamp: Long,
    val photoPath: String? = null,
    val note: String = "",
    val rearPhotoPath: String? = null,
    val frontPhotoPath: String? = null
)
@Dao
interface TrackerDao {
    @Query("SELECT * FROM nodes ORDER BY name COLLATE NOCASE") fun nodes(): Flow<List<NodeEntity>>
    @Query("SELECT * FROM nodes WHERE id = :id") suspend fun node(id: Long): NodeEntity?
    @Insert suspend fun add(node: NodeEntity): Long
    @Query("UPDATE nodes SET name = :name WHERE id = :id") suspend fun rename(id: Long, name: String)
    @Delete suspend fun delete(node: NodeEntity)
    @Query("SELECT * FROM events ORDER BY timestamp DESC") fun events(): Flow<List<EventEntity>>
    @Insert suspend fun addEvent(event: EventEntity): Long
    @Delete suspend fun deleteEvent(event: EventEntity)
    @Query("UPDATE events SET nodeId = :nodeId, timestamp = :timestamp, note = :note WHERE id = :id") suspend fun editEvent(id: Long, nodeId: Long, timestamp: Long, note: String)
}
@Database(entities = [NodeEntity::class, EventEntity::class], version = 2, exportSchema = false)
abstract class TrackerDatabase : RoomDatabase() {
    abstract fun dao(): TrackerDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN rearPhotoPath TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN frontPhotoPath TEXT")
            }
        }
    }
}

private val Context.appearanceDataStore by preferencesDataStore("appearance")
private val Context.cameraDataStore by preferencesDataStore("camera")
data class AppearancePrefs(
    val preset: String = "Midnight",
    val dark: Boolean = true,
    val gradient: Boolean = true,
    val background: Int = 0xFF08090C.toInt(),
    val surface: Int = 0xFF171A21.toInt(),
    val primary: Int = 0xFF9CA8FF.toInt(),
    val secondary: Int = 0xFF4CC9A7.toInt(),
    val text: Int = 0xFFF5F5F5.toInt(),
    val radius: Float = 18f,
    val buttonRadius: Float = 18f,
    val inputRadius: Float = 14f,
    val dialogRadius: Float = 24f,
    val navRadius: Float = 28f,
    val density: Float = 1f,
    val border: Boolean = false,
    val borderWidth: Float = 1f,
    val elevation: Float = 3f,
    val direction: Int = 0,
    val intensity: Float = .35f,
    val gradientTargets: Int = 7,
)
data class CameraPrefs(val mode: String = "Solo", val countdownEnabled: Boolean = false, val countdownSeconds: Int = 3, val lensFacing: Int = -1)
class CameraStore(private val context: Context) {
    private val mode = stringPreferencesKey("mode")
    private val countdown = booleanPreferencesKey("countdown")
    private val seconds = intPreferencesKey("seconds")
    private val lens = intPreferencesKey("lens")
    val flow: Flow<CameraPrefs> = context.cameraDataStore.data.map { CameraPrefs(it[mode] ?: "Solo", it[countdown] ?: false, it[seconds] ?: 3, it[lens] ?: -1) }
    suspend fun save(value: CameraPrefs) = context.cameraDataStore.edit { it[mode] = value.mode; it[countdown] = value.countdownEnabled; it[seconds] = value.countdownSeconds; it[lens] = value.lensFacing }
}
class AppearanceStore(private val context: Context) {
    private object K {
        val preset = stringPreferencesKey("preset"); val dark = booleanPreferencesKey("dark")
        val gradient = booleanPreferencesKey("gradient"); val background = intPreferencesKey("background")
        val surface = intPreferencesKey("surface"); val primary = intPreferencesKey("primary")
        val secondary = intPreferencesKey("secondary"); val text = intPreferencesKey("text")
        val radius = floatPreferencesKey("radius"); val buttonRadius = floatPreferencesKey("buttonRadius")
        val inputRadius = floatPreferencesKey("inputRadius"); val dialogRadius = floatPreferencesKey("dialogRadius")
        val navRadius = floatPreferencesKey("navRadius"); val density = floatPreferencesKey("density")
        val border = booleanPreferencesKey("border"); val borderWidth = floatPreferencesKey("borderWidth")
        val elevation = floatPreferencesKey("elevation"); val direction = intPreferencesKey("direction")
        val intensity = floatPreferencesKey("intensity"); val targets = intPreferencesKey("targets")
    }
    val flow: Flow<AppearancePrefs> = context.appearanceDataStore.data.map { p -> AppearancePrefs(
        p[K.preset] ?: "Midnight", p[K.dark] ?: true, p[K.gradient] ?: true,
        p[K.background] ?: 0xFF08090C.toInt(), p[K.surface] ?: 0xFF171A21.toInt(), p[K.primary] ?: 0xFF9CA8FF.toInt(),
        p[K.secondary] ?: 0xFF4CC9A7.toInt(), p[K.text] ?: 0xFFF5F5F5.toInt(), p[K.radius] ?: 18f,
        p[K.buttonRadius] ?: 18f, p[K.inputRadius] ?: 14f, p[K.dialogRadius] ?: 24f, p[K.navRadius] ?: 28f,
        p[K.density] ?: 1f, p[K.border] ?: false, p[K.borderWidth] ?: 1f, p[K.elevation] ?: 3f,
        p[K.direction] ?: 2, p[K.intensity] ?: .25f, p[K.targets] ?: 7
    ) }
    suspend fun save(value: AppearancePrefs) = context.appearanceDataStore.edit { p ->
        p[K.preset] = value.preset; p[K.dark] = value.dark; p[K.gradient] = value.gradient
        p[K.background] = value.background; p[K.surface] = value.surface; p[K.primary] = value.primary
        p[K.secondary] = value.secondary; p[K.text] = value.text; p[K.radius] = value.radius
        p[K.buttonRadius] = value.buttonRadius; p[K.inputRadius] = value.inputRadius
        p[K.dialogRadius] = value.dialogRadius; p[K.navRadius] = value.navRadius
        p[K.density] = value.density; p[K.border] = value.border; p[K.borderWidth] = value.borderWidth
        p[K.elevation] = value.elevation; p[K.direction] = value.direction; p[K.intensity] = value.intensity
        p[K.targets] = value.gradientTargets
    }
}
class TrackerApplication : android.app.Application() {
    val db: TrackerDatabase by lazy { Room.databaseBuilder(this, TrackerDatabase::class.java, "ribo.db").addMigrations(TrackerDatabase.MIGRATION_1_2).build() }
    val appearanceStore: AppearanceStore by lazy { AppearanceStore(this) }
    val cameraStore: CameraStore by lazy { CameraStore(this) }
}
