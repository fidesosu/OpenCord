package tools.senko.opencord.ui.screens.home.panels.guild

import tools.senko.opencord.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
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
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_error),
                    contentDescription = stringResource(R.string.guilds_load_error),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
