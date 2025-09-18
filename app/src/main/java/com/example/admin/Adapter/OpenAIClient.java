package com.example.admin.Adapter;


import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class OpenAIClient {
    private static OpenAIService INSTANCE;

    public static OpenAIService get(String apiKey) {
        if (INSTANCE == null) {
            HttpLoggingInterceptor log = new HttpLoggingInterceptor();
            log.setLevel(HttpLoggingInterceptor.Level.BODY);

            Interceptor auth = chain -> {
                Request req = chain.request().newBuilder()
                        .addHeader("Authorization", "Bearer " + apiKey)
                        .addHeader("Content-Type", "application/json")
                        .build();
                return chain.proceed(req);
            };

            OkHttpClient ok = new OkHttpClient.Builder()
                    .addInterceptor(auth)
                    .addInterceptor(log)
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .build();

            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl("https://api.openai.com/")
                    .client(ok)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            INSTANCE = retrofit.create(OpenAIService.class);
        }
        return INSTANCE;
    }

    private OpenAIClient() {}
}
