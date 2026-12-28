package com.personalai.app;

public final class ChatMessage {
    public long id;
    public String role;
    public String content;
    public long createdAt;
    public ChatMessage(String role, String content) { this.role = role; this.content = content; }
}
