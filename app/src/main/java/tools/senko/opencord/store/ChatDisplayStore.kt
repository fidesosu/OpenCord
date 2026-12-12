package tools.senko.opencord.store

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlin.coroutines.cancellation.CancellationException
import tools.senko.opencord.R
import tools.senko.opencord.manager.ToastManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tools.senko.opencord.domain.usersettings.DomainUserSettings
import tools.senko.opencord.domain.usersettings.DomainUserSettingsPartial
import tools.senko.opencord.rest.models.user.settings.EXPLICIT_FILTER_DEFAULT
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

/** When smaller pictures are asked for and GIFs wait for a tap */
enum class DataSaverMode { Off, MobileData, Always }

/**
 * How messages are shown: Discord's own (synced) display settings, plus a few of the app's.
 * The defaults are Discord's, used until READY brings the real values.
 */
@Immutable
data class ChatDisplayPrefs(
    val gifAutoPlay: Boolean = true,
    val animateEmoji: Boolean = true,
    val renderEmbeds: Boolean = true,
    val inlineAttachmentMedia: Boolean = true,
    val inlineEmbedMedia: Boolean = true,
    val renderReactions: Boolean = true,
    val compact: Boolean = false,
    /** 0 off, 1 DMs from non-friends, 2 all DMs */
    val explicitContentFilter: Int = EXPLICIT_FILTER_DEFAULT,
    /** Keep the link of a message that's only a link to a picture or GIF */
    val showMediaLinks: Boolean = false,
    val dataSaver: DataSaverMode = DataSaverMode.Off,
    /** The data saver applies right now (always, or on a metered network) */
    val dataSaverActive: Boolean = false,
    /** Discord's values came (READY); until then the ones above are Discord's defaults */
    val discordLoaded: Boolean = false,
) {
    /** GIFs move by themselves: Discord's setting, unless saving data */
    val autoplayGifs: Boolean
        get() = gifAutoPlay && !dataSaverActive

    /** Longest side asked of the media proxy for pictures in chat */
    val previewMaxSide: Int
        get() = if (dataSaverActive) DATA_SAVER_PREVIEW_SIDE else DiscordCdnServiceImpl.MAX_PREVIEW_SIDE

    /** Scales a size meant for normal previews down the same way, for grids and thumbnails */
    fun scaled(side: Int): Int = if (dataSaverActive) side / 2 else side

    /**
     * Whether media Discord flagged as explicit is blurred: in servers whenever the filter is on,
     * in DMs depending on the level and whether the author is a friend
     */
    fun blurExplicit(isDirectMessage: Boolean, authorIsFriend: Boolean): Boolean = when {
        explicitContentFilter <= 0 -> false
        !isDirectMessage -> true
        explicitContentFilter >= 2 -> true
        else -> !authorIsFriend
    }

    companion object {
        const val DATA_SAVER_PREVIEW_SIDE = 640
    }
}

interface ChatDisplayStore {
    val prefs: StateFlow<ChatDisplayPrefs>

    fun setShowMediaLinks(show: Boolean)
    fun setDataSaver(mode: DataSaverMode)

    /**
     * Changes Discord's settings: shown right away through [optimistic], undone with a toast
     * when Discord refuses. Runs on its own, so leaving the screen doesn't interrupt it.
     */
    fun updateDiscord(
        partial: DomainUserSettingsPartial,
        optimistic: (ChatDisplayPrefs) -> ChatDisplayPrefs,
    )
}

class ChatDisplayStoreImpl(
    context: Context,
    private val userSettingsStore: UserSettingsStore,
    private val toasts: ToastManager,
) : ChatDisplayStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val localPrefs: SharedPreferences = context.getSharedPreferences("display", Context.MODE_PRIVATE)

    /** The Discord half; the app's own values in it are ignored */
    private val discord = MutableStateFlow(ChatDisplayPrefs())

    private data class Local(val showMediaLinks: Boolean, val dataSaver: DataSaverMode)

    private val local = MutableStateFlow(
        Local(
            showMediaLinks = localPrefs.getBoolean(KEY_SHOW_MEDIA_LINKS, false),
            dataSaver = localPrefs.getString(KEY_DATA_SAVER, null)
                ?.let { name -> DataSaverMode.entries.find { it.name == name } }
                ?: DataSaverMode.Off,
        ),
    )

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val metered = MutableStateFlow(connectivity.isActiveNetworkMetered)

    override val prefs: StateFlow<ChatDisplayPrefs> = combine(discord, local, metered) { d, l, m ->
        d.copy(
            showMediaLinks = l.showMediaLinks,
            dataSaver = l.dataSaver,
            dataSaverActive = when (l.dataSaver) {
                DataSaverMode.Off -> false
                DataSaverMode.MobileData -> m
                DataSaverMode.Always -> true
            },
        )
    }.stateIn(scope, SharingStarted.Eagerly, ChatDisplayPrefs())

    override fun setShowMediaLinks(show: Boolean) {
        local.value = local.value.copy(showMediaLinks = show)
        localPrefs.edit { putBoolean(KEY_SHOW_MEDIA_LINKS, show) }
    }

    override fun setDataSaver(mode: DataSaverMode) {
        local.value = local.value.copy(dataSaver = mode)
        localPrefs.edit { putString(KEY_DATA_SAVER, mode.name) }
    }

    override fun updateDiscord(
        partial: DomainUserSettingsPartial,
        optimistic: (ChatDisplayPrefs) -> ChatDisplayPrefs,
    ) {
        val previous = discord.value
        discord.update(optimistic)
        scope.launch {
            try {
                userSettingsStore.updateUserSettings(partial)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Back to what Discord has; settings changed since then come with the next update
                discord.value = userSettingsStore.getUserSettings()?.toDisplay() ?: previous
                withContext(Dispatchers.Main) {
                    toasts.showToast(R.string.display_settings_update_failed)
                }
            }
        }
    }

    init {
        scope.launch {
            userSettingsStore.observeUserSettings().collect { discord.value = it.toDisplay() }
        }

        // Metered or not follows the default network (Wi-Fi to mobile data and back)
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                metered.value = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
                    !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)
            }

            override fun onLost(network: Network) {
                metered.value = connectivity.isActiveNetworkMetered
            }
        })
    }

    private companion object {
        const val KEY_SHOW_MEDIA_LINKS = "show_media_links"
        const val KEY_DATA_SAVER = "data_saver"
    }
}

private fun DomainUserSettings.toDisplay() = ChatDisplayPrefs(
    gifAutoPlay = gifAutoPlay,
    animateEmoji = animateEmoji,
    renderEmbeds = renderEmbeds,
    inlineAttachmentMedia = inlineAttachmentMedia,
    inlineEmbedMedia = inlineEmbedMedia,
    renderReactions = renderReactions,
    compact = messageDisplayCompact,
    explicitContentFilter = explicitContentFilter,
    discordLoaded = true,
)
