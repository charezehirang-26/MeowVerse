package com.example.admin.Adapter;

import com.example.admin.Model.ChatCompletionRequest;
import com.example.admin.Model.ChatCompletionResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface OpenAIService {
    @POST("v1/chat/completions")
    Call<ChatCompletionResponse> createChatCompletion(@Body ChatCompletionRequest body);
}