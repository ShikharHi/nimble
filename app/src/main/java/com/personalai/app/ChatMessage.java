package com.personalai.app;

final class ChatMessage {
    long id;
    String role;
    String content;
    long createdAt;
    ChatMessage(String role, String content) { this.role = role; this.content = content; }
}
