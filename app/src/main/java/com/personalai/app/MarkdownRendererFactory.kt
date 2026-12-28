package com.personalai.app

import android.content.Context
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.syntax.Prism4jThemeDarkula
import io.noties.markwon.syntax.Prism4jThemeDefault
import io.noties.markwon.syntax.SyntaxHighlightPlugin
import io.noties.prism4j.Prism4j

/** Builds the Markdown renderer using the Prism grammars generated at build time. */
object MarkdownRendererFactory {
    @JvmStatic fun create(context: Context, lightTheme: Boolean): Markwon {
        val prism = Prism4j(PersonalGrammarLocator())
        return Markwon.builder(context)
            .usePlugin(TablePlugin.create(context))
            .usePlugin(SyntaxHighlightPlugin.create(
                prism,
                if (lightTheme) Prism4jThemeDefault.create() else Prism4jThemeDarkula.create()
            ))
            .build()
    }
}
