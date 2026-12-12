package tools.senko.opencord.rest.models.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiSnowflake

/**
 * Any message component: action rows, buttons and selects, and the layout components
 * (containers, text, sections, galleries...). One class with every field optional, so new
 * kinds and fields from Discord never break decoding the message; `type` says which it is.
 */
@Serializable
data class ApiComponent(
    @SerialName("type")
    val type: Int,

    @SerialName("id")
    val id: Int? = null,

    // Buttons and selects
    @SerialName("custom_id")
    val customId: String? = null,

    /** Buttons: 1 primary, 2 secondary, 3 success, 4 danger, 5 link, 6 premium */
    @SerialName("style")
    val style: Int? = null,

    @SerialName("label")
    val label: String? = null,

    @SerialName("emoji")
    val emoji: ApiComponentEmoji? = null,

    @SerialName("url")
    val url: String? = null,

    @SerialName("disabled")
    val disabled: Boolean = false,

    @SerialName("placeholder")
    val placeholder: String? = null,

    @SerialName("min_values")
    val minValues: Int? = null,

    @SerialName("max_values")
    val maxValues: Int? = null,

    @SerialName("options")
    val options: List<ApiSelectOption> = emptyList(),

    // Text inputs (in forms)
    @SerialName("required")
    val required: Boolean? = null,

    @SerialName("min_length")
    val minLength: Int? = null,

    @SerialName("max_length")
    val maxLength: Int? = null,

    @SerialName("value")
    val value: String? = null,

    /** A form's label: the input it labels */
    @SerialName("component")
    val component: ApiComponent? = null,

    // Layout
    @SerialName("components")
    val components: List<ApiComponent> = emptyList(),

    /** A section's button or thumbnail */
    @SerialName("accessory")
    val accessory: ApiComponent? = null,

    /** Text display */
    @SerialName("content")
    val content: String? = null,

    /** Thumbnail */
    @SerialName("media")
    val media: ApiUnfurledMedia? = null,

    @SerialName("description")
    val description: String? = null,

    @SerialName("spoiler")
    val spoiler: Boolean = false,

    /** Media gallery */
    @SerialName("items")
    val items: List<ApiMediaGalleryItem> = emptyList(),

    /** File */
    @SerialName("file")
    val file: ApiUnfurledMedia? = null,

    @SerialName("name")
    val name: String? = null,

    @SerialName("size")
    val size: Long? = null,

    /** Separator */
    @SerialName("divider")
    val divider: Boolean = true,

    /** Separator: 1 small, 2 large */
    @SerialName("spacing")
    val spacing: Int = 1,

    /** Container */
    @SerialName("accent_color")
    val accentColor: Int? = null,
)

@Serializable
data class ApiComponentEmoji(
    @SerialName("id")
    val id: ApiSnowflake? = null,

    @SerialName("name")
    val name: String? = null,

    @SerialName("animated")
    val animated: Boolean = false,
)

@Serializable
data class ApiSelectOption(
    @SerialName("label")
    val label: String,

    @SerialName("value")
    val value: String,

    @SerialName("description")
    val description: String? = null,

    @SerialName("emoji")
    val emoji: ApiComponentEmoji? = null,

    @SerialName("default")
    val default: Boolean = false,
)

@Serializable
data class ApiUnfurledMedia(
    @SerialName("url")
    val url: String,

    @SerialName("proxy_url")
    val proxyUrl: String? = null,

    @SerialName("width")
    val width: Int? = null,

    @SerialName("height")
    val height: Int? = null,

    @SerialName("content_type")
    val contentType: String? = null,
)

@Serializable
data class ApiMediaGalleryItem(
    @SerialName("media")
    val media: ApiUnfurledMedia,

    @SerialName("description")
    val description: String? = null,

    @SerialName("spoiler")
    val spoiler: Boolean = false,
)

/** Who ran the command or pressed the component a bot's message answers ("X used /cmd") */
@Serializable
data class ApiInteractionMetadata(
    @SerialName("id")
    val id: ApiSnowflake? = null,

    /** 2 command, 3 component, 5 modal */
    @SerialName("type")
    val type: Int = 2,

    @SerialName("user")
    val user: ApiInteractionUser? = null,

    /** The command's name, for commands (newer messages) */
    @SerialName("name")
    val name: String? = null,

    /** Subcommands joined with spaces, for commands (newer messages) */
    @SerialName("command_name")
    val commandName: String? = null,

)

/** Just what the "used /cmd" line needs; full users come with the message's mentions */
@Serializable
data class ApiInteractionUser(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("username")
    val username: String,

    @SerialName("global_name")
    val globalName: String? = null,

    @SerialName("avatar")
    val avatar: String? = null,
)
