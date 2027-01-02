package com.personalai.app

class ChatMessage(@JvmField var role: String, @JvmField var content: String) {
    @JvmField var id: Long = 0L
    @JvmField var createdAt: Long = 0L
    @JvmField var artifactPaths: List<String> = emptyList()
    @JvmField var inlineUiSpec: String = ""
}
