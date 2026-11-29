package tools.senko.opencord.ast.rule

import tools.senko.opencord.ast.util.*

import tools.senko.opencord.ast.node.LinkNode

import tools.senko.opencord.ast.node.CodeNode

import tools.senko.opencord.ast.node.TextNode
import tools.senko.opencord.ast.util.PATTERN_OTHER
import tools.senko.simpleast.Node
import tools.senko.simpleast.ParseSpec
import tools.senko.simpleast.Rule
import tools.senko.simpleast.createRule

fun <RC, S> createOtherRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_OTHER) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = TextNode(matcher.group()),
            state = state,
        )
    }

fun <RC, S> createCodeBlockRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_CODE_BLOCK) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = CodeNode(matcher.group(2)!!, block = true),
            state = state,
        )
    }

fun <RC, S> createInlineCodeRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_INLINE_CODE) { matcher, _, state ->
        ParseSpec.createTerminal(
            node = CodeNode(matcher.group(2)!!.trim(), block = false),
            state = state,
        )
    }

fun <RC, S> createMaskedLinkRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_MASKED_LINK) { matcher, _, state ->
        ParseSpec.createNonTerminal(
            node = LinkNode(matcher.group(2)!!),
            state = state,
            startIndex = matcher.start(1),
            endIndex = matcher.end(1),
        )
    }

fun <RC, S> createUrlRule(): Rule<RC, Node<RC>, S> =
    createRule(PATTERN_URL) { matcher, _, state ->
        val url = matcher.group(1)!!
        ParseSpec.createTerminal(
            node = LinkNode<RC>(url).apply { addChild(TextNode(url)) },
            state = state,
        )
    }
