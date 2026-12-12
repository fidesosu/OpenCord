package tools.senko.opencord.di

import org.koin.android.ext.koin.androidContext
import tools.senko.opencord.store.*
import org.koin.core.module.dsl.createdAtStart
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val storeModule = module {
    // Everything listening to the gateway is created up front so it never misses READY
    singleOf(::MessageStoreImpl) { createdAtStart() } bind MessageStore::class
    singleOf(::LastMessageStoreImpl) { createdAtStart() } bind LastMessageStore::class
    singleOf(::ChannelStoreImpl) { createdAtStart() } bind ChannelStore::class
    singleOf(::PresenceStoreImpl) { createdAtStart() } bind PresenceStore::class
    single { ChatNavigator() }
    singleOf(::GuildSettingsStoreImpl) { createdAtStart() } bind GuildSettingsStore::class
    single {
        tools.senko.opencord.notifications.NotificationPrefs(
            androidContext().getSharedPreferences("notifications", android.content.Context.MODE_PRIVATE),
        )
    }
    single(createdAtStart = true) {
        tools.senko.opencord.notifications.MessageNotifier(
            androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
        )
    }
    singleOf(::EmojiStoreImpl) { createdAtStart() } bind EmojiStore::class
    singleOf(::RelationshipStoreImpl) { createdAtStart() } bind RelationshipStore::class
    singleOf(::GuildStoreImpl) { createdAtStart() } bind GuildStore::class
    singleOf(::UserSettingsStoreImpl) { createdAtStart() } bind UserSettingsStore::class
    singleOf(::CurrentUserStoreImpl) { createdAtStart() } bind CurrentUserStore::class
    singleOf(::SessionStoreImpl) { createdAtStart() } bind SessionStore::class
    singleOf(::UnreadStoreImpl) { createdAtStart() } bind UnreadStore::class
    singleOf(::ReactionStoreImpl) { createdAtStart() } bind ReactionStore::class
    singleOf(::ComposerStoreImpl) bind ComposerStore::class
    singleOf(::InviteStoreImpl) bind InviteStore::class
    singleOf(::RoleStoreImpl) { createdAtStart() } bind RoleStore::class
    singleOf(::MemberListStoreImpl) { createdAtStart() } bind MemberListStore::class
    singleOf(::PrivateChannelStoreImpl) { createdAtStart() } bind PrivateChannelStore::class
    singleOf(::PermissionStoreImpl) { createdAtStart() } bind PermissionStore::class
    singleOf(::TypingStoreImpl) { createdAtStart() } bind TypingStore::class
    singleOf(::InteractionStoreImpl) { createdAtStart() } bind InteractionStore::class
    // Created up front: it takes the display settings from READY, which isn't replayed
    singleOf(::ChatDisplayStoreImpl) { createdAtStart() } bind ChatDisplayStore::class
}
