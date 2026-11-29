package tools.senko.opencord.di

import tools.senko.opencord.ui.viewmodel.*
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelModule = module {
    viewModelOf(::LoginViewModel)
    viewModelOf(::ChatViewModel)
    viewModelOf(::GuildsViewModel)
    viewModelOf(::ChannelsViewModel)
    viewModelOf(::ChannelPinsViewModel)
    viewModelOf(::CurrentUserViewModel)
    viewModelOf(::MessageMenuViewModel)
    viewModelOf(::MentionsViewModel)
    viewModelOf(::ChatInputViewModel)
    viewModelOf(::DirectMessagesViewModel)
    viewModelOf(::MembersViewModel)
    viewModelOf(::SettingsViewModel)
}
