package tools.senko.opencord.di

import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageActionRegistry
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
    viewModelOf(::SearchViewModel)
    viewModelOf(::ChatInputViewModel)
    viewModelOf(::DirectMessagesViewModel)
    viewModelOf(::MembersViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ThreadListViewModel)
    viewModelOf(::UserProfileViewModel)
    viewModelOf(::FriendsViewModel)
    viewModelOf(::BehaviourSettingsViewModel)

    // Extension points the UI is built from (see ROADMAP.md, plugins)
    single { MessageActionRegistry() }
}
