package com.example.admin.Model;

import java.util.List;

public class ChatCompletionResponse {
    public String id;
    public long created;
    public String model;
    public List<Choice> choices;

    public static class Choice {
        public int index;
        public ChatMessage message;   // assistant message
        public String finish_reason;
    }
}
