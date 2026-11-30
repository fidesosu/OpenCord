package tools.senko.opencord.ast.rule

import tools.senko.opencord.ast.node.*
import tools.senko.opencord.ast.util.*
import tools.senko.simpleast.Node
import tools.senko.simpleast.ParseSpec
import tools.senko.simpleast.Rule
import tools.senko.simpleast.createRule

fun <RC, S> createSpoilerRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_SPOILER) { matcher, _, state ->
        ParseSpec.createNonTerminal(
            node = SpoilerNode(),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createEmoteRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_EMOTE) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = EmoteNode(matcher.group(3)!!),
            state = state,
        )
    }

fun <RC, S> createUserMentionRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_USER_MENTION) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = UserMentionNode(matcher.group(1)),
            state = state,
        )
    }

fun <RC, S> createEveryoneMentionRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_EVERYONE_MENTION) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = UserMentionNode(null, everyone = matcher.group(1)),
            state = state,
        )
    }

fun <RC, S> createRoleMentionRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_ROLE_MENTION) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = RoleMentionNode(matcher.group(1)!!.toLong()),
            state = state,
        )
    }

fun <RC, S> createSlashCommandRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_SLASH_COMMAND) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = SlashCommandNode(matcher.group(1)!!),
            state = state,
        )
    }

fun <RC, S> createTimestampRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_TIMESTAMP) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = TimestampNode(matcher.group(1)!!.toLong(), matcher.group(2)?.firstOrNull()),
            state = state,
        )
    }

/** A rule that only matches at the start of a line, like Discord's block markdown */
private inline fun <RC, S> createBlockRule(
    pattern: java.util.regex.Pattern,
    crossinline block: (java.util.regex.Matcher, S) -> ParseSpec<RC, S>,
): Rule<RC, Node<RC>, S> = object : Rule.BlockRule<RC, Node<RC>, S>(pattern) {
    override fun parse(
        matcher: java.util.regex.Matcher,
        parser: tools.senko.simpleast.Parser<RC, in Node<RC>, S>,
        state: S,
    ): ParseSpec<RC, S> = block(matcher, state)
}

fun <RC, S> createHeadingRule(): Rule<RC, Node<RC>, S> =
    createBlockRule(PATTERN_HEADING) { matcher, state ->
        ParseSpec.createNonTerminal(
            node = HeadingNode(matcher.group(1)!!.length),
            state = state,
            startIndex = matcher.start(2),
            endIndex = matcher.end(2),
        )
    }

fun <RC, S> createSubtextRule(): Rule<RC, Node<RC>, S> =
    createBlockRule(PATTERN_SUBTEXT) { matcher, state ->
        ParseSpec.createNonTerminal(
            node = SubtextNode(),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createQuoteBlockRule(): Rule<RC, Node<RC>, S> =
    createBlockRule(PATTERN_QUOTE_BLOCK) { matcher, state ->
        ParseSpec.createNonTerminal(
            node = QuoteNode(),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createQuoteLineRule(): Rule<RC, Node<RC>, S> =
    createBlockRule(PATTERN_QUOTE_LINE) { matcher, state ->
        ParseSpec.createNonTerminal(
            node = QuoteNode(),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createListItemRule(): Rule<RC, Node<RC>, S> =
    createBlockRule(PATTERN_LIST_ITEM) { matcher, state ->
        ParseSpec.createNonTerminal(
            node = ListItemNode(
                bullet = matcher.group(2)!!,
                depth = (matcher.group(1)!!.length / 2).coerceAtMost(3),
            ),
            state = state,
            startIndex = matcher.start(3),
            endIndex = matcher.end(3),
        )
    }

fun <RC, S> createChannelMentionRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_CHANNEL_MENTION) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = ChannelMentionNode(matcher.group(1)!!),
            state = state,
        )
    }

fun <RC, S> createEscapeRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_ESCAPE) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = TextNode(matcher.group(1)!!),
            state = state,
        )
    }
