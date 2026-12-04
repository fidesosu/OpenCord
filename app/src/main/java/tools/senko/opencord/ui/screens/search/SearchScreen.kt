package tools.senko.opencord.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.R
import tools.senko.opencord.domain.search.SearchQuery
import tools.senko.opencord.ui.components.message.MessageAvatar
import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageMenu
import tools.senko.opencord.ui.screens.mentions.MentionsMessage
import tools.senko.opencord.ui.screens.mentions.MentionsPageMessage
import tools.senko.opencord.ui.viewmodel.SearchViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class SearchPicker { From, Mentions, In, Has, Before, After }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBackClick: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    var picker by remember { mutableStateOf<SearchPicker?>(null) }
    var messageMenuTarget by remember { mutableStateOf<Long?>(null) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val scope = viewModel.scope

    if (messageMenuTarget != null) {
        MessageMenu(
            messageId = messageMenuTarget!!,
            onDismiss = { messageMenuTarget = null },
        )
    }

    when (picker) {
        SearchPicker.From, SearchPicker.Mentions -> {
            val selected = if (picker == SearchPicker.From) viewModel.authors else viewModel.mentions
            UserPickerSheet(
                options = viewModel.userOptions,
                selected = selected.keys,
                onQueryChange = viewModel::updateUserQuery,
                onToggle = if (picker == SearchPicker.From) viewModel::toggleAuthor else viewModel::toggleMention,
                onDismiss = { picker = null },
            )
        }
        SearchPicker.In -> PickerSheet(onDismiss = { picker = null }) {
            items(viewModel.channelOptions, key = { it.id }) { channel ->
                CheckRow(
                    label = "#" + channel.name,
                    checked = channel.id in viewModel.inChannels,
                    onClick = { viewModel.toggleChannel(channel) },
                )
            }
        }
        SearchPicker.Has -> PickerSheet(onDismiss = { picker = null }) {
            items(SearchQuery.Has.entries) { value ->
                CheckRow(
                    label = stringResource(value.label),
                    checked = value in viewModel.has,
                    onClick = { viewModel.toggleHas(value) },
                )
            }
        }
        SearchPicker.Before, SearchPicker.After -> {
            val isBefore = picker == SearchPicker.Before
            DayPickerDialog(
                initial = if (isBefore) viewModel.before else viewModel.after,
                onPick = { if (isBefore) viewModel.updateBefore(it) else viewModel.updateAfter(it) },
                onDismiss = { picker = null },
            )
        }
        null -> {}
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigation_back),
                        )
                    }
                },
                title = {
                    TextField(
                        value = viewModel.content,
                        onValueChange = viewModel::updateContent,
                        singleLine = true,
                        enabled = viewModel.hasScope,
                        placeholder = {
                            Text(
                                text = scope?.name?.takeIf { it.isNotEmpty() }
                                    ?.let { stringResource(R.string.search_hint, it) }
                                    ?: stringResource(R.string.search_hint_unknown),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            focusManager.clearFocus()
                            viewModel.search()
                        }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            disabledContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = MaterialTheme.colorScheme.surface,
                            unfocusedIndicatorColor = MaterialTheme.colorScheme.surface,
                            disabledIndicatorColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!viewModel.hasScope) {
                MentionsMessage(
                    title = stringResource(R.string.search_no_scope_title),
                    text = stringResource(R.string.search_no_scope_text),
                    modifier = Modifier.fillMaxSize(),
                )
                return@Column
            }

            FilterChips(
                viewModel = viewModel,
                isGuild = scope?.guildId != null,
                onOpen = {
                    focusManager.clearFocus()
                    picker = it
                },
            )

            if (viewModel.searched == null) {
                MentionsMessage(
                    title = stringResource(R.string.search_start_title),
                    text = stringResource(R.string.search_start_text),
                    modifier = Modifier.fillMaxSize(),
                )
                return@Column
            }

            val results = viewModel.results.collectAsLazyPagingItems()
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val total = viewModel.totalResults
                if (total != null && results.loadState.refresh is LoadState.NotLoading && total > 0) item {
                    Text(
                        text = pluralStringResource(R.plurals.search_results, total, total),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }

                when (val refresh = results.loadState.refresh) {
                    LoadState.Loading -> item {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .padding(32.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                        )
                    }
                    is LoadState.Error -> item {
                        MentionsMessage(
                            title = stringResource(R.string.search_load_error),
                            text = refresh.error.message,
                            onRetry = results::retry,
                            modifier = Modifier.fillParentMaxSize(),
                        )
                    }
                    is LoadState.NotLoading -> {
                        if (results.itemCount == 0) item {
                            MentionsMessage(
                                title = stringResource(R.string.search_empty_title),
                                text = stringResource(R.string.search_empty_text),
                                modifier = Modifier.fillParentMaxSize(),
                            )
                        }
                        items(
                            count = results.itemCount,
                            key = results.itemKey { it.id },
                        ) { index ->
                            val message = results[index] ?: return@items
                            Column(modifier = Modifier.fillParentMaxWidth()) {
                                viewModel.channelNames[message.channelId]?.let { channelName ->
                                    Text(
                                        text = "#$channelName",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                                    )
                                }
                                MentionsPageMessage(
                                    message = message,
                                    onClick = {
                                        viewModel.openMessage(message)
                                        onOpenChat()
                                    },
                                    onLongClick = { messageMenuTarget = message.id },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                when (results.loadState.append) {
                    LoadState.Loading -> item {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .padding(16.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                        )
                    }
                    is LoadState.Error -> item {
                        MentionsMessage(
                            title = stringResource(R.string.search_load_error),
                            onRetry = results::retry,
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .padding(vertical = 16.dp),
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun FilterChips(
    viewModel: SearchViewModel,
    isGuild: Boolean,
    onOpen: (SearchPicker) -> Unit,
) {
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val hasLabels = viewModel.has.map { stringResource(it.label) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        SearchChip(R.string.search_filter_from, viewModel.authors.values) { onOpen(SearchPicker.From) }
        SearchChip(R.string.search_filter_mentions, viewModel.mentions.values) { onOpen(SearchPicker.Mentions) }
        if (isGuild) {
            SearchChip(R.string.search_filter_in, viewModel.inChannels.values.map { "#$it" }) { onOpen(SearchPicker.In) }
        }
        SearchChip(R.string.search_filter_has, hasLabels) { onOpen(SearchPicker.Has) }
        SearchChip(R.string.search_filter_before, listOfNotNull(viewModel.before?.format(dateFormat))) { onOpen(SearchPicker.Before) }
        SearchChip(R.string.search_filter_after, listOfNotNull(viewModel.after?.format(dateFormat))) { onOpen(SearchPicker.After) }

        val anyFilter = viewModel.authors.isNotEmpty() || viewModel.mentions.isNotEmpty() ||
            viewModel.inChannels.isNotEmpty() || viewModel.has.isNotEmpty() ||
            viewModel.before != null || viewModel.after != null
        if (anyFilter) {
            AssistChip(
                onClick = viewModel::clearFilters,
                label = { Text(stringResource(R.string.search_filter_clear)) },
            )
        }
    }
}

@Composable
private fun SearchChip(name: Int, values: Collection<String>, onClick: () -> Unit) {
    val title = stringResource(name)
    FilterChip(
        selected = values.isNotEmpty(),
        onClick = onClick,
        label = {
            Text(
                text = if (values.isEmpty()) title else stringResource(R.string.search_filter_value, title, values.joinToString(", ")),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSheet(
    onDismiss: () -> Unit,
    header: (@Composable () -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        header?.invoke()
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.padding(bottom = 24.dp),
            content = content,
        )
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = checked, onCheckedChange = { onClick() })
    }
}

@Composable
private fun UserPickerSheet(
    options: List<SearchViewModel.UserOption>,
    selected: Set<Long>,
    onQueryChange: (String) -> Unit,
    onToggle: (SearchViewModel.UserOption) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { onQueryChange("") }

    PickerSheet(
        onDismiss = onDismiss,
        header = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    onQueryChange(it)
                },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_user_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            )
        },
    ) {
        if (options.isEmpty()) item {
            Text(
                text = stringResource(R.string.search_user_none),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        items(options, key = { it.user.id }) { option ->
            CheckRow(
                label = option.label,
                checked = option.user.id in selected,
                onClick = { onToggle(option) },
                leading = {
                    MessageAvatar(
                        url = option.user.avatarUrl,
                        modifier = Modifier.size(32.dp),
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPickerDialog(
    initial: LocalDate?,
    onPick: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker works in UTC midnights
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    onPick(millis?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate() })
                    onDismiss()
                },
            ) { Text(stringResource(R.string.search_date_ok)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onPick(null)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.search_date_clear)) }
        },
    ) {
        DatePicker(state = state)
    }
}

private val SearchQuery.Has.label: Int
    get() = when (this) {
        SearchQuery.Has.Link -> R.string.search_has_link
        SearchQuery.Has.Embed -> R.string.search_has_embed
        SearchQuery.Has.File -> R.string.search_has_file
        SearchQuery.Has.Image -> R.string.search_has_image
        SearchQuery.Has.Video -> R.string.search_has_video
        SearchQuery.Has.Sound -> R.string.search_has_sound
        SearchQuery.Has.Sticker -> R.string.search_has_sticker
        SearchQuery.Has.Poll -> R.string.search_has_poll
    }
