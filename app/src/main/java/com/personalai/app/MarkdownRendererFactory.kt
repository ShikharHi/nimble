package com.personalai.app

import android.content.Context
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin

/** Kotlin-only Markwon setup; fenced code blocks are rendered by Markwon core. */
object MarkdownRendererFactory {
    @JvmStatic
    fun create(context: Context, lightTheme: Boolean): Markwon =
        Markwon.builder(context).usePlugin(TablePlugin.create(context)).build()
}
