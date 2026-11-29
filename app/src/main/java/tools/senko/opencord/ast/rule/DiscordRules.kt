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
        ParseSpec.createNonTerminal(
            node = UserMentionNode(matcher.group(1)),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createEveryoneMentionRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_EVERYONE_MENTION) { matcher, _, state ->
        ParseSpec.createNonTerminal(
            node = UserMentionNode(null),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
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
