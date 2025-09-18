package com.example.admin.Chatbot;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.admin.Adapter.MessageAdapter;
import com.example.admin.Adapter.OpenAIClient;
import com.example.admin.Adapter.OpenAIService;
import com.example.admin.Model.ChatCompletionRequest;
import com.example.admin.Model.ChatCompletionResponse;
import com.example.admin.Model.ChatMessage;
import com.example.admin.Model.Message;
import com.example.admin.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatbotActivity extends AppCompatActivity {

    private static final String PREFS = "catbot_prefs";
    private static final String KEY_DISCLAIMER_SHOWN = "disclaimer_shown";

    private RecyclerView messagesRv;
    private EditText inputEt;
    private ImageView sendBtn;

    private final List<Message> uiMessages = new ArrayList<>();
    private MessageAdapter adapter;

    private OpenAIService openAI;
    private ImageButton btnBack;

    // Prefer BuildConfig.OPENAI_API_KEY set via Gradle (do NOT hardcode keys).
    // See earlier instructions on adding buildConfigField.
    private static final String OPENAI_API_KEY = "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";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_chatbot);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        messagesRv = findViewById(R.id.messages);
        inputEt = findViewById(R.id.chatMessage);
        sendBtn = findViewById(R.id.send_button);
        btnBack = findViewById(R.id.imageButton);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });

        adapter = new MessageAdapter(uiMessages);
        messagesRv.setLayoutManager(new LinearLayoutManager(this));
        messagesRv.setAdapter(adapter);

        openAI = OpenAIClient.get(OPENAI_API_KEY);

        // Always show disclaimer when MainActivity opens
        showDisclaimerOnStart();

        sendBtn.setOnClickListener(v -> {
            String text = inputEt.getText().toString().trim();
            if (text.isEmpty()) return;
            inputEt.setText("");

            // Show user's message
            addMessageToList(new Message(text, Message.SENT_BY_ME));

            // Emergency triage: if looks urgent, skip API and reply immediately
            if (isEmergency(text)) {
                String urgent = "This sounds urgent. For your cat’s safety, please contact a licensed veterinarian or the nearest emergency animal clinic immediately. " +
                        "I’m not a substitute for professional veterinary care.";
                addMessageToList(new Message(urgent, Message.SENT_BY_BOT));
                return;
            }

            // Temporary typing bubble
            Message typing = new Message("Typing…", Message.SENT_BY_BOT);
            addMessageToList(typing);

            callOpenAI(text, typing);
        });
    }

    private void callOpenAI(String userText, Message typingMsg) {
        List<ChatMessage> history = new ArrayList<>();
        history.add(new ChatMessage(
                "system",
                "You are CatBot — a warm, upbeat assistant who loves helping people care for their cats. " +
                        "Give concise, practical tips about nutrition, behavior, enrichment, grooming, and litter box habits. " +
                        "Avoid human medical advice. If the user mentions emergencies (severe bleeding, not breathing, seizures, poison ingestion), " +
                        "tell them to seek immediate veterinary care and do not provide speculative treatment steps. " +
                        "Otherwise, be encouraging and specific; suggest simple, safe steps and helpful routines."
        ));
        history.add(new ChatMessage("user", userText));

        ChatCompletionRequest body =
                new ChatCompletionRequest(
                        "gpt-4o-mini",   // adjust as needed
                        history,
                        0.5              // a bit more personality, still steady
                );

        openAI.createChatCompletion(body).enqueue(new Callback<ChatCompletionResponse>() {
            @Override
            public void onResponse(Call<ChatCompletionResponse> call, Response<ChatCompletionResponse> resp) {
                if (!resp.isSuccessful() || resp.body() == null || resp.body().choices == null || resp.body().choices.isEmpty()) {
                    showErrorAndReplace(typingMsg, "Empty response");
                    return;
                }
                String reply = resp.body().choices.get(0).message.content;
                replaceMessage(typingMsg, new Message(reply, Message.SENT_BY_BOT));
            }

            @Override
            public void onFailure(Call<ChatCompletionResponse> call, Throwable t) {
                showErrorAndReplace(typingMsg, t.getMessage());
            }
        });
    }

    // --- Disclaimer dialog ---

    private void showDisclaimerOnStart() {
        showDisclaimerDialog(() -> {
            // Optional: show a friendly first CatBot message every time
            addMessageToList(new Message(
                    "Hi! I’m CatBot. Ask me anything about cat care — food, behavior, enrichment, litter box, and more 🐾",
                    Message.SENT_BY_BOT
            ));
        });
    }

    private void showDisclaimerDialog(Runnable onDismiss) {
        new AlertDialog.Builder(this)
                .setTitle("Important: CatBot Disclaimer")
                .setMessage(disclaimerText())
                .setCancelable(false)
                .setPositiveButton("I Understand", (dialog, which) -> {
                    dialog.dismiss();
                    if (onDismiss != null) onDismiss.run();
                })
                .show();
    }

    private String disclaimerText() {
        return "CatBot provides general information about cat care and training. " +
                "Responses may be incomplete or inaccurate and are not a substitute for professional advice. " +
                "Always consult a licensed veterinarian or qualified trainer for diagnosis, treatment, and care. " +
                "In emergencies, contact an emergency veterinary clinic immediately.";
    }

    // --- Simple emergency heuristic ---

    private boolean isEmergency(String text) {
        if (text == null) return false;
        String lower = text.toLowerCase();

        // Common urgent cues (expand as needed)
        List<String> acute = Arrays.asList(
                "not breathing", "can’t breathe", "cant breathe",
                "bleeding", "blood everywhere",
                "seizure", "seizing", "convuls",
                "poison", "toxin", "ate chocolate", "antifreeze", "rat poison",
                "hit by", "car accident", "trauma",
                "unconscious", "won't wake", "wont wake",
                "choking",
                "broken bone", "bone sticking",
                "cyanosis", "blue gums",
                "straining to urinate", "blocked", "no urine",
                "temperature over", "fever 41", "41°", "hyperthermia",
                "pale gums", "gasping", "collapse", "collapsed"
        );

        for (String k : acute) {
            if (lower.contains(k)) return true;
        }
        return false;
    }

    // --- UI helpers ---

    private void addMessageToList(Message m) {
        uiMessages.add(m);
        adapter.notifyItemInserted(uiMessages.size() - 1);
        messagesRv.scrollToPosition(uiMessages.size() - 1);
    }

    private void replaceMessage(Message oldMsg, Message newMsg) {
        int idx = uiMessages.indexOf(oldMsg);
        if (idx >= 0) {
            uiMessages.set(idx, newMsg);
            adapter.notifyItemChanged(idx);
            messagesRv.scrollToPosition(uiMessages.size() - 1);
        } else {
            addMessageToList(newMsg);
        }
    }

    private void showErrorAndReplace(Message typingMsg, String reason) {
        Toast.makeText(this, "OpenAI error: " + reason, Toast.LENGTH_SHORT).show();
        replaceMessage(typingMsg, new Message(
                "Sorry, something went wrong. Please try again or check your internet connection.",
                Message.SENT_BY_BOT
        ));
    }
}