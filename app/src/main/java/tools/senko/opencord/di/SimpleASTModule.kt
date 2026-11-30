package tools.senko.opencord.di

import tools.senko.opencord.ast.rule.*
import tools.senko.simpleast.Node
import tools.senko.simpleast.Parser
import tools.senko.simpleast.createParser
import org.koin.dsl.module

/** The parser for message text (Discord's markdown); order matters, first match wins */
fun createMessageParser(): Parser<Any?, Node<Any?>, Any?> {
        return createParser {
            rule(createEscapeRule())
            rule(createCodeBlockRule())
            rule(createHeadingRule())
            rule(createSubtextRule())
            rule(createQuoteBlockRule())
            rule(createQuoteLineRule())
            rule(createListItemRule())
            rule(createInlineCodeRule())
            rule(createMaskedLinkRule())
            rule(createUrlRule())
            rule(createSpoilerRule())
            rule(createBoldTextRule())
            rule(createUnderlineTextRule())
            rule(createItalicAsteriskTextRule())
            rule(createItalicUnderscoreTextRule())
            rule(createStrikeThroughRule())
            rule(createEmoteRule())
            rule(createRoleMentionRule())
            rule(createUserMentionRule())
            rule(createSlashCommandRule())
            rule(createTimestampRule())
            rule(createEveryoneMentionRule())
            rule(createChannelMentionRule())
            rule(createOtherRule())
        }
}

val simpleAstModule = module {
    single { createMessageParser() }
}
