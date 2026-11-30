package tools.senko.opencord.ui.screens.home.panels.guild

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tools.senko.opencord.ui.viewmodel.GuildsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun GuildsList(
    onGuildSelect: () -> Unit,
    onDirectMessagesSelect: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GuildsViewModel = koinViewModel(),
) {
    when (viewModel.state) {
        GuildsViewModel.State.Loading -> {
            GuildsListLoading(modifier = modifier)
        }
        GuildsViewModel.State.Loaded -> {
            GuildsListLoaded(
                items = viewModel.listItems,
                modifier = modifier,
                directMessagesMentions = viewModel.directMessagesMentions,
                onGuildSelect = {
                    viewModel.selectGuild(it)
                    onGuildSelect()
                },
                onDirectMessagesSelect = {
                    viewModel.selectDirectMessages()
                    onDirectMessagesSelect()
                },
                directMessagesSelected = viewModel.directMessagesSelected,
            )
        }
        GuildsViewModel.State.Error -> {

        }
    }
}
