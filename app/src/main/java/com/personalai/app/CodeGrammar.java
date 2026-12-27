package com.personalai.app;

import io.noties.prism4j.annotations.PrismBundle;

@PrismBundle(
        includes = {"clike", "c", "cpp", "css", "git", "go", "java", "javascript",
                "json", "kotlin", "markup", "python", "sql", "yaml"},
        grammarLocatorClassName = ".PersonalGrammarLocator"
)
final class CodeGrammar {
    private CodeGrammar() {}
}
