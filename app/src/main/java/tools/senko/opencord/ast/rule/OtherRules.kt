package tools.senko.opencord.ast.rule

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
