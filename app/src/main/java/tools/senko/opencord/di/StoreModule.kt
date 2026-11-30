package tools.senko.opencord.di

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
    singleOf(::GuildStoreImpl) { createdAtStart() } bind GuildStore::class
    singleOf(::UserSettingsStoreImpl) { createdAtStart() } bind UserSettingsStore::class
    singleOf(::CurrentUserStoreImpl) { createdAtStart() } bind CurrentUserStore::class
    singleOf(::SessionStoreImpl) { createdAtStart() } bind SessionStore::class
    singleOf(::UnreadStoreImpl) { createdAtStart() } bind UnreadStore::class
    singleOf(::ReactionStoreImpl) { createdAtStart() } bind ReactionStore::class
    singleOf(::ComposerStoreImpl) bind ComposerStore::class
    singleOf(::RoleStoreImpl) { createdAtStart() } bind RoleStore::class
    singleOf(::MemberListStoreImpl) { createdAtStart() } bind MemberListStore::class
    singleOf(::PrivateChannelStoreImpl) { createdAtStart() } bind PrivateChannelStore::class
    singleOf(::PermissionStoreImpl) { createdAtStart() } bind PermissionStore::class
    singleOf(::TypingStoreImpl) { createdAtStart() } bind TypingStore::class
}
