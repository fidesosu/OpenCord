package tools.senko.opencord.ui

import tools.senko.opencord.ui.navigation.LastScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import tools.senko.opencord.notifications.AppVisibility
import tools.senko.opencord.notifications.NotificationPrefs
import tools.senko.opencord.notifications.NotificationService
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.koin.compose.koinInject
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.util.DiscordLink
import tools.senko.opencord.util.DiscordLinks
import tools.senko.opencord.ui.screens.invite.InviteDialog
import tools.senko.opencord.ui.screens.media.MediaViewerScreen

import tools.senko.opencord.ui.screens.media.LocalMediaViewer

import androidx.compose.runtime.CompositionLocalProvider

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import tools.senko.opencord.ui.screens.media.LocalNavAnimatedVisibilityScope
import tools.senko.opencord.ui.screens.media.LocalSharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.Modifier
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.ui.navigation.AppDestination
import tools.senko.opencord.ui.navigation.back
import tools.senko.opencord.ui.navigation.toChat
import tools.senko.opencord.ui.screens.Settings
import tools.senko.opencord.ui.screens.home.HomeScreen
import tools.senko.opencord.ui.screens.mentions.MentionsScreen
import tools.senko.opencord.ui.screens.search.SearchScreen
import tools.senko.opencord.ui.screens.friends.FriendsScreen
import tools.senko.opencord.ui.screens.pins.PinsScreen
import tools.senko.opencord.ui.theme.OpenCordTheme
import tools.senko.opencord.ui.util.SystemBarsControl
import dev.olshevski.navigation.reimagined.AnimatedNavHost
import dev.olshevski.navigation.reimagined.navigate
import dev.olshevski.navigation.reimagined.replaceAll
import dev.olshevski.navigation.reimagined.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get

class AppActivity : AppCompatActivity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        liveInstances++
        AppVisibility.activityAlive = true

        val notificationPrefs: NotificationPrefs = get()
        tools.senko.opencord.notifications.BackgroundNotifications.apply(this, notificationPrefs.settings.value)
        askForNotificationPermission(notificationPrefs)

        scope.launch(Dispatchers.IO) {
            get<DiscordGateway>().connect()
        }

        scope.launch(Dispatchers.IO) {
            get<CacheDatabase>().apply {
                messages().clear()
                embeds().clear()
                reactions().clear()
                attachments().clear()
                users().deleteUnusedUsers()
            }
        }

        setContent {
            // Reopen on the last screen, unless a link or notification is opening a chat
            val navigator: ChatNavigator = koinInject()
            val nav = rememberNavController(
                initialBackstack = if (navigator.pending.value != null) {
                    listOf<AppDestination>(AppDestination.Main)
                } else {
                    LastScreen.restore(this@AppActivity)
                },
            )
            LaunchedEffect(nav) {
                snapshotFlow { nav.backstack.entries.lastOrNull()?.destination }
                    .collect { it?.let { LastScreen.save(this@AppActivity, it) } }
            }

            BackHandler { nav.back(this@AppActivity) }

            OpenCordTheme {
                SystemBarsControl()

                val systemUriHandler = LocalUriHandler.current
                val uriHandler = remember(systemUriHandler) {
                    object : UriHandler {
                        override fun openUri(uri: String) {
                            val link = DiscordLinks.parse(uri)
                            if (link != null) {
                                navigator.openLink(link)
                                if (link is DiscordLink.Channel) nav.toChat()
                            } else {
                                systemUriHandler.openUri(uri)
                            }
                        }
                    }
                }
                // Showing a server happens on the home screen, wherever it was asked from
                val showGuild by navigator.showGuild.collectAsState()
                LaunchedEffect(showGuild) {
                    if (showGuild != null) nav.toChat()
                }
                val invite by navigator.invite.collectAsState()
                invite?.let { code ->
                    InviteDialog(code = code, onDismiss = navigator::dismissInvite)
                }
                val forward by navigator.forward.collectAsState()
                forward?.let { message ->
                    tools.senko.opencord.ui.screens.forward.ForwardSheet(
                        message = message,
                        onDismiss = navigator::dismissForward,
                    )
                }
                tools.senko.opencord.ui.screens.interaction.InteractionModalHost()

                CompositionLocalProvider(
                    LocalMediaViewer provides { data -> nav.navigate(AppDestination.MediaViewer(data)) },
                    LocalUriHandler provides uriHandler,
                ) {
                SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                AnimatedNavHost(
                    controller = nav,
                    emptyBackstackPlaceholder = { nav.navigate(AppDestination.Main) },
                    transitionSpec = { _, from, to ->
                        if (to is AppDestination.MediaViewer) {
                            // The picture grows out of its thumbnail (sharedMedia) over a fading
                            // background; the screen behind stays where it is
                            fadeIn(tween(MEDIA_FADE_MS)) togetherWith ExitTransition.None
                        } else if (from is AppDestination.MediaViewer) {
                            // Drawn under the closing viewer, which fades out on top of it
                            (EnterTransition.None togetherWith fadeOut(tween(MEDIA_FADE_MS)))
                                .apply { targetContentZIndex = -1f }
                        } else if (to == AppDestination.Main) {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                initialOffset = { it },
                            ) togetherWith fadeOut() + slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                targetOffset = { it / 3 },
                            )
                        } else {
                            fadeIn() + slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                initialOffset = { it / 3 },
                            ) togetherWith slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                targetOffset = { it },
                            )
                        }
                    },
                ) { dest ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                    when (dest) {
                        AppDestination.Main -> HomeScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onPinsClick = { nav.navigate(AppDestination.Pins(data = it)) },
                            onSettingsClick = { nav.navigate(AppDestination.Settings) },
                            onMentionsClick = { nav.navigate(AppDestination.Mentions) },
                            onFriendsClick = { nav.navigate(AppDestination.Friends) },
                            onSearchClick = { nav.navigate(AppDestination.Search) },
                        )

                        AppDestination.Settings -> Settings(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onBackClick = { nav.back(this@AppActivity) },
                        )

                        AppDestination.Friends -> FriendsScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onBackClick = { nav.back(this@AppActivity) },
                            onOpenChat = { nav.toChat() },
                        )

                        AppDestination.Search -> SearchScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onBackClick = { nav.back(this@AppActivity) },
                            onOpenChat = { nav.toChat() },
                        )

                        AppDestination.Mentions -> MentionsScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onBackClick = { nav.back(this@AppActivity) },
                            onOpenChat = { nav.toChat() },
                        )

                        is AppDestination.Pins -> PinsScreen(
                            data = dest.data,
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding(),
                            onBackClick = { nav.back(this@AppActivity) },
                        )

                        is AppDestination.MediaViewer -> MediaViewerScreen(
                            data = dest.data,
                            onBackClick = { nav.back(this@AppActivity) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    }
                }
                }
                }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.inForeground = true
    }

    override fun onStop() {
        AppVisibility.inForeground = false
        super.onStop()
    }

    private val notificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}

    /** Once, on Android 13+: notifications need the user's permission */
    private fun askForNotificationPermission(prefs: NotificationPrefs) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return
        if (!prefs.settings.value.enabled) return
        val asked = getSharedPreferences("notifications", MODE_PRIVATE)
        if (asked.getBoolean("permission_asked", false)) return
        asked.edit().putBoolean("permission_asked", true).apply()
        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onDestroy() {
        liveInstances--

        // Rotating or resizing recreates the activity, and switching accounts starts a new one
        // before this one goes; the connection belongs to the remaining one in both cases
        if (!isChangingConfigurations && liveInstances == 0) {
            AppVisibility.activityAlive = false
            // In the background the service keeps the connection, for notifications
            if (!NotificationService.running) {
                scope.launch(Dispatchers.IO) {
                    get<DiscordGateway>().disconnect()
                }
            }
        }

        super.onDestroy()
    }

    private companion object {
        /** Only touched on the main thread */
        var liveInstances = 0
    }
}

/** How long the media viewer's background fades in and out */
private const val MEDIA_FADE_MS = 300
