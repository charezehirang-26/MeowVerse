package com.example.admin.Model;

import java.util.List;

public class ChatCompletionRequest {
    public String model;                // e.g., "gpt-4o-mini"
    public List<ChatMessage> messages;
    public Double temperature;          // optional

    public ChatCompletionRequest(String model, List<ChatMessage> messages, Double temperature) {
        this.model = model;
        this.messages = messages;
        this.temperature = temperature;
    }
}