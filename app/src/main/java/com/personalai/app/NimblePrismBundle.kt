package com.personalai.app

import io.noties.prism4j.annotations.PrismBundle

/**
 * Bundles Prism4j grammars into the app at compile time.
 * The generated locator is consumed by MarkdownRendererFactory; highlighting
 * therefore works offline and does not download grammars at runtime.
 */
@PrismBundle(
    includeAll = true,
    grammarLocatorClassName = ".NimbleGrammarLocator"
)
class NimblePrismBundle
