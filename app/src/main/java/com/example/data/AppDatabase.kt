package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "worlds")
data class WorldEntity(
    @PrimaryKey val id: String,
    val name: String,
    val format: String,
    val version: String?,
    val gameMode: String?,
    val spawnX: Int,
    val spawnY: Int,
    val spawnZ: Int,
    val chunkCount: Int,
    val minChunkX: Int,
    val maxChunkX: Int,
    val minChunkZ: Int,
    val maxChunkZ: Int,
    val chunkCoordsJson: String,
    val storageDir: String,
    val iconPath: String?,
    val overviewPath: String?,
    val totalBytes: Long,
    val importedAt: Long,
    val seed: Long? = null
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val worldId: String,
    val worldName: String,
    val sceneJson: String,
    val previewPath: String?,
    val isFavorite: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "skins")
data class SkinEntity(
    @PrimaryKey val id: String,
    val name: String,
    val filePath: String,
    val isSlim: Boolean,
    val isFavorite: Boolean,
    val isBuiltIn: Boolean
)

@Dao
interface WorldDao {
    @Query("SELECT * FROM worlds ORDER BY importedAt DESC")
    fun observeWorlds(): Flow<List<WorldEntity>>

    @Query("SELECT * FROM worlds WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WorldEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WorldEntity)

    @Query("DELETE FROM worlds WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SkinDao {
    @Query("SELECT * FROM skins ORDER BY isBuiltIn DESC, name ASC")
    fun observeSkins(): Flow<List<SkinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SkinEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<SkinEntity>)

    @Query("DELETE FROM skins WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomSkin(id: String)
}

@Database(
    entities = [WorldEntity::class, ProjectEntity::class, SkinEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun worldDao(): WorldDao
    abstract fun projectDao(): ProjectDao
    abstract fun skinDao(): SkinDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE worlds ADD COLUMN seed INTEGER")
            }
        }
    }
}
