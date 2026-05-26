package com.example

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "guest_apks")
data class GuestApk(
    @PrimaryKey val packageName: String,
    @ColumnInfo(name = "app_name") val appName: String,
    @ColumnInfo(name = "main_activity") val mainActivity: String,
    @ColumnInfo(name = "install_time") val installTime: Long,
    @ColumnInfo(name = "is_cloned") val isCloned: Boolean
)

@Dao
interface GuestApkDao {
    @Query("SELECT * FROM guest_apks ORDER BY install_time DESC")
    fun getAllGuestApks(): Flow<List<GuestApk>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGuestApk(apk: GuestApk)

    @Delete
    suspend fun deleteGuestApk(apk: GuestApk)

    @Query("SELECT * FROM guest_apks WHERE packageName = :pkg LIMIT 1")
    suspend fun getGuestApkByPackageName(pkg: String): GuestApk?
}

@Database(entities = [GuestApk::class], version = 1, exportSchema = false)
abstract class VirtualAppDatabase : RoomDatabase() {
    abstract fun guestApkDao(): GuestApkDao

    companion object {
        @Volatile
        private var INSTANCE: VirtualAppDatabase? = null

        fun getDatabase(context: Context): VirtualAppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VirtualAppDatabase::class.java,
                    "virtual_app_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
