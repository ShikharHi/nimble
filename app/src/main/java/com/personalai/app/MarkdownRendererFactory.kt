package com.personalai.app

import android.content.Context
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.syntax.Prism4jThemeDarkula
import io.noties.markwon.syntax.Prism4jThemeDefault
import io.noties.markwon.syntax.SyntaxHighlightPlugin
import io.noties.prism4j.Prism4j

/** Kotlin-only Markwon setup with local Prism4j grammar and theme support. */
object MarkdownRendererFactory {
    private val prism4j: Prism4j by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Prism4j(NimbleGrammarLocator())
    }

    @JvmStatic
    fun create(context: Context, lightTheme: Boolean): Markwon {
        val codeTheme = if (lightTheme) {
            Prism4jThemeDefault.create()
        } else {
            Prism4jThemeDarkula.create()
        }

        return Markwon.builder(context)
            .usePlugin(TablePlugin.create(context))
            .usePlugin(SyntaxHighlightPlugin.create(prism4j, codeTheme))
            .build()
    }
}
