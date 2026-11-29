package tools.senko.opencord.di

import tools.senko.opencord.ast.rule.*
import tools.senko.simpleast.Node
import tools.senko.simpleast.Parser
import tools.senko.simpleast.createParser
import org.koin.dsl.module

val simpleAstModule = module {
    fun provideSimpleAst(): Parser<Any?, Node<Any?>, Any?> {
        return createParser {
            rule(createEscapeRule())
            rule(createCodeBlockRule())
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
            rule(createUserMentionRule())
            rule(createEveryoneMentionRule())
            rule(createChannelMentionRule())
            rule(createOtherRule())
        }
    }

    single { provideSimpleAst() }
}
