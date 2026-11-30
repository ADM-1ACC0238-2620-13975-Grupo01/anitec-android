package com.anitec.platform.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.anitec.platform.activities.infrastructure.local.ActivitiesDao
import com.anitec.platform.activities.infrastructure.local.ActivityEntity
import com.anitec.platform.core.common.UserDataCleaner
import com.anitec.platform.core.outbox.OutboxDao
import com.anitec.platform.core.outbox.PendingOperationEntity
import com.anitec.platform.devices.infrastructure.local.DeviceEntity
import com.anitec.platform.devices.infrastructure.local.DevicesDao
import com.anitec.platform.financial.infrastructure.local.FinancialDao
import com.anitec.platform.financial.infrastructure.local.FinancialRecordEntity
import com.anitec.platform.livestock.infrastructure.local.AnimalEntity
import com.anitec.platform.livestock.infrastructure.local.CorralEntity
import com.anitec.platform.livestock.infrastructure.local.HerdEntity
import com.anitec.platform.livestock.infrastructure.local.LivestockDao
import com.anitec.platform.sanitary.infrastructure.local.HealthEventEntity
import com.anitec.platform.sanitary.infrastructure.local.SanitaryDao
import com.anitec.platform.veterinary.infrastructure.local.ClientEntity
import com.anitec.platform.veterinary.infrastructure.local.VeterinaryDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room database that caches the signed-in user's livestock and sanitary records.
 *
 * Contents are always rebuildable from the API after sync; schema is exported under
 * `app/schemas` for review. Version bumps currently wipe the DB via destructive migration.
 * Any new cached entity must be added here and to the user-data cleanup path.
 */
@Database(
    entities = [
        HerdEntity::class, CorralEntity::class, AnimalEntity::class, HealthEventEntity::class, ClientEntity::class,
        ActivityEntity::class, FinancialRecordEntity::class, DeviceEntity::class,
        PendingOperationEntity::class,
    ],
    version = 9,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun livestockDao(): LivestockDao
    abstract fun sanitaryDao(): SanitaryDao
    abstract fun veterinaryDao(): VeterinaryDao
    abstract fun activitiesDao(): ActivitiesDao
    abstract fun financialDao(): FinancialDao
    abstract fun devicesDao(): DevicesDao
    abstract fun outboxDao(): OutboxDao
}

/**
 * [UserDataCleaner] backed by Room: clears every table on the IO dispatcher
 * when the session ends so the next user starts with an empty cache.
 */
class RoomUserDataCleaner @Inject constructor(
    private val database: AppDatabase,
) : UserDataCleaner {
    override suspend fun clear() = withContext(Dispatchers.IO) { database.clearAllTables() }
}

/** Binds [RoomUserDataCleaner] as the app-wide [UserDataCleaner]. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {
    @Binds
    abstract fun bindUserDataCleaner(impl: RoomUserDataCleaner): UserDataCleaner
}

/**
 * 7 to 8: each queued change gets the idempotency key it is sent with. This one keeps the table, because it holds
 * changes made offline that are not on the server yet and cannot be rebuilt; rows queued before get a blank key,
 * for which [PendingOperationEntity.sendKey] makes a stable one.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pending_operations` ADD COLUMN `idempotencyKey` TEXT NOT NULL DEFAULT ''")
    }
}

/**
 * 8 to 9: the cached animals, health events, activities and financial records keep the version the server holds, so
 * an edit can be sent against it. The tables stay (they may hold records created offline, with their queue); the
 * existing rows start at version 1 and take the real one at the next refresh.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("animals", "health_events", "activities", "financial_records").forEach { table ->
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `version` INTEGER NOT NULL DEFAULT 1")
        }
    }
}

/**
 * Provides the singleton [AppDatabase] (`anitec.db`) and its DAOs.
 * Destructive migration is intentional: the cache is disposable and refilled from the API.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "anitec.db")
            .addMigrations(MIGRATION_7_8, MIGRATION_8_9)
            // The rest of the schema is cache: a change without a migration just rebuilds it from the API.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideLivestockDao(database: AppDatabase): LivestockDao = database.livestockDao()

    @Provides
    fun provideSanitaryDao(database: AppDatabase): SanitaryDao = database.sanitaryDao()

    @Provides
    fun provideVeterinaryDao(database: AppDatabase): VeterinaryDao = database.veterinaryDao()

    @Provides
    fun provideActivitiesDao(database: AppDatabase): ActivitiesDao = database.activitiesDao()

    @Provides
    fun provideFinancialDao(database: AppDatabase): FinancialDao = database.financialDao()

    @Provides
    fun provideDevicesDao(database: AppDatabase): DevicesDao = database.devicesDao()

    @Provides
    fun provideOutboxDao(database: AppDatabase): OutboxDao = database.outboxDao()
}
