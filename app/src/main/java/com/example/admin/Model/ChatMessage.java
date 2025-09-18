package com.example.admin.Model;

public class ChatMessage {
    public String role;     // "system" | "user" | "assistant"
    public String content;

    public ChatMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }
}
