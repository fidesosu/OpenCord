package tools.senko.opencord.di

import org.koin.core.qualifier.named
import tools.senko.opencord.manager.AttachmentUploaderImpl
import tools.senko.opencord.manager.EmojiFrecency
import tools.senko.opencord.manager.EmojiFrecencyImpl
import tools.senko.opencord.manager.AttachmentUploader
import tools.senko.opencord.manager.AppearanceManagerImpl
import tools.senko.opencord.manager.AppearanceManager
import android.content.Context
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.manager.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.createdAtStart
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val managerModule = module {
    fun provideAccountManager(
        context: Context,
        accountDatabase: AccountDatabase,
    ): AccountManager {
        return AccountManagerImpl(
            authPrefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE),
            accounts = accountDatabase,
        )
    }

    fun providePersistentDataManager(
        context: Context
    ): PersistentDataManager {
        return PersistentDataManagerImpl(
            persistentPrefs = context.getSharedPreferences("persistent_data", Context.MODE_PRIVATE),
        )
    }

    single { provideAccountManager(androidContext(), get()) }
    single { providePersistentDataManager(androidContext()) }
    single<AttachmentUploader> {
        AttachmentUploaderImpl(androidContext(), get(), get(named("uploadHttp")))
    }
    single<AppearanceManager> {
        AppearanceManagerImpl(androidContext().getSharedPreferences("appearance", Context.MODE_PRIVATE))
    }
    single<ActivityManager> { ActivityManagerImpl(androidContext()) }
    single<AppIconManager> { AppIconManagerImpl(androidContext()) }
    // Created at start: it moves the saved account along when READY refreshes the token
    singleOf(::AccountSwitcherImpl) { createdAtStart() } bind AccountSwitcher::class
    singleOf(::AccountCookieManagerImpl) bind AccountCookieManager::class
    singleOf(::ClipboardManagerImpl) bind ClipboardManager::class
    singleOf(::ToastManagerImpl) bind ToastManager::class
    singleOf(::DownloadManagerImpl) bind DownloadManager::class
    single<NetworkMonitor> { NetworkMonitorImpl(androidContext()) }
    single<EmojiFrecency> {
        EmojiFrecencyImpl(androidContext().getSharedPreferences("emoji", Context.MODE_PRIVATE))
    }
    single { BehaviourPrefs(androidContext().getSharedPreferences("behaviour", Context.MODE_PRIVATE)) }
}
