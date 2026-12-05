package io.github.locngu.beforeyoubuy.core.data.di

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Build
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.locngu.beforeyoubuy.core.data.backup.RoomBackupRepository
import io.github.locngu.beforeyoubuy.core.data.db.BeforeYouBuyDatabase
import io.github.locngu.beforeyoubuy.core.data.image.FileItemImageStore
import io.github.locngu.beforeyoubuy.core.data.item.RoomItemRepository
import io.github.locngu.beforeyoubuy.core.data.notifications.RoomNotificationLogRepository
import io.github.locngu.beforeyoubuy.core.data.pool.RoomPoolRepository
import io.github.locngu.beforeyoubuy.core.data.settings.DataStorePreferencesRepository
import io.github.locngu.beforeyoubuy.core.data.settings.RoomPolicyRepository
import io.github.locngu.beforeyoubuy.core.domain.backup.BackupRepository
import io.github.locngu.beforeyoubuy.core.domain.item.ItemImageStore
import io.github.locngu.beforeyoubuy.core.domain.item.ItemRepository
import io.github.locngu.beforeyoubuy.core.domain.notifications.NotificationLogRepository
import io.github.locngu.beforeyoubuy.core.domain.pool.PoolRepository
import io.github.locngu.beforeyoubuy.core.domain.settings.PolicyRepository
import io.github.locngu.beforeyoubuy.core.domain.settings.PreferencesRepository
import io.github.locngu.beforeyoubuy.core.domain.settings.defaultCurrency
import java.io.File
import java.time.Clock
import javax.inject.Singleton

/**
 * Binds the domain's repository interfaces to their implementations. Singletons: one database and one DataStore per
 * process (two DataStores on the same file corrupt it).
 */
@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context, clock: Clock): BeforeYouBuyDatabase =
        BeforeYouBuyDatabase.create(context, clock) {
            // The device's region decides the first currency. Not Locale.getDefault(): a per-app language replaces
            // it, often without a region.
            defaultCurrency(Resources.getSystem().configuration.locales[0])
        }

    @Provides
    @Singleton
    fun provideItemRepository(database: BeforeYouBuyDatabase): ItemRepository = RoomItemRepository(database)

    @Provides
    @Singleton
    fun provideItemImageStore(@ApplicationContext context: Context): ItemImageStore =
        FileItemImageStore(context.contentResolver, File(context.filesDir, IMAGES_DIRECTORY))

    @Provides
    @Singleton
    fun provideNotificationLogRepository(database: BeforeYouBuyDatabase): NotificationLogRepository =
        RoomNotificationLogRepository(database)

    @Provides
    @Singleton
    fun providePoolRepository(database: BeforeYouBuyDatabase): PoolRepository = RoomPoolRepository(database)

    @Provides
    @Singleton
    fun providePolicyRepository(database: BeforeYouBuyDatabase): PolicyRepository = RoomPolicyRepository(database)

    @Provides
    @Singleton
    fun providePreferencesRepository(@ApplicationContext context: Context): PreferencesRepository {
        // Stays the same across updates and is new on every install, a phone a backup is restored to included.
        val installId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") // The flags overload exists from Android 13.
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.firstInstallTime
        return DataStorePreferencesRepository(
            DataStorePreferencesRepository.createDataStore(
                migrations = listOf(DataStorePreferencesRepository.permissionAskedPerInstall(installId))
            ) { context.preferencesDataStoreFile(PREFERENCES_FILE) },
            installId
        )
    }

    /** Backups are staged in the cache directory, which neither Auto Backup nor an export includes. */
    @Provides
    @Singleton
    fun provideBackupRepository(
        @ApplicationContext context: Context,
        database: BeforeYouBuyDatabase,
        preferences: PreferencesRepository,
        clock: Clock
    ): BackupRepository = RoomBackupRepository(
        database = database,
        preferences = preferences,
        imagesDirectory = File(context.filesDir, IMAGES_DIRECTORY),
        stagingRoot = File(context.cacheDir, "backup-staging"),
        clock = clock
    )

    private const val PREFERENCES_FILE = "preferences"
    private const val IMAGES_DIRECTORY = "images"
}
