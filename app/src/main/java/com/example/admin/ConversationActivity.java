package com.example.admin;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import com.bumptech.glide.Glide;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.HashMap;
import java.util.Map;

public class ConversationActivity extends AppCompatActivity {

	private EditText inputMessage;
	private ImageView btnSend, backArrow, recipientProfilePic;
	private LinearLayout messageContainer, messagesInnerContainer;
	private TextView recipientName;
	private String recipientUid;
	private String recipientNameStr;
	private String currentUserName;
	private FirebaseUser currentUser;
	private FirebaseFirestore db;
	private ListenerRegistration messagesListener;
	private String roomId; // ChatRooms/{roomId}
	private boolean roomReady = false;
	private String pendingMessage = null;
	private UserProfileSyncManager.UserProfileUpdateListener userProfileListener;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_conversation);

		try {
			inputMessage = findViewById(R.id.inputMessage);
			btnSend = findViewById(R.id.btnSend);
			messageContainer = findViewById(R.id.messageContainer);
			messagesInnerContainer = findViewById(R.id.messagesInnerContainer);
			backArrow = findViewById(R.id.btnback);
			recipientProfilePic = findViewById(R.id.recipientProfilePic);
			recipientName = findViewById(R.id.recipientName);

			recipientNameStr = getIntent().getStringExtra("recipient_name");
			if (recipientNameStr != null && !recipientNameStr.isEmpty()) {
				recipientName.setText(recipientNameStr);
			}
			recipientUid = getIntent().getStringExtra("recipient_uid");
			
			// Load recipient's profile image
			if (recipientUid != null && !recipientUid.isEmpty()) {
				android.util.Log.d("ConversationActivity", "About to load profile image for recipientUid: " + recipientUid);
				loadRecipientProfileImage(recipientUid);
			} else {
				android.util.Log.d("ConversationActivity", "recipientUid is null or empty: " + recipientUid);
			}

		currentUser = FirebaseAuth.getInstance().getCurrentUser();
		db = FirebaseFirestore.getInstance();
		
		// Set up user profile synchronization for real-time updates
		setupUserProfileSync();

			btnSend.setOnClickListener(v -> sendMessage());
			inputMessage.setOnEditorActionListener((v, actionId, event) -> {
				if (actionId == EditorInfo.IME_ACTION_SEND) {
					sendMessage();
					return true;
				}
				return false;
			});

			backArrow.setOnClickListener(v -> finish());

			if (recipientUid != null && currentUser != null) {
				ensureCurrentUserDoc(() -> ensureRecipientUserDoc(recipientUid, recipientNameStr, () -> ensureRoomAndStart(recipientUid)));
			} else if (recipientNameStr != null && currentUser != null) {
				findRecipientUidByName(recipientNameStr);
			} else {
				Toast.makeText(this, "Error: Invalid recipient information", Toast.LENGTH_SHORT).show();
				finish();
			}
		} catch (Exception e) {
			android.util.Log.e("ConversationActivity", "Error in onCreate: " + e.getMessage());
			Toast.makeText(this, "Error initializing conversation", Toast.LENGTH_SHORT).show();
			finish();
		}
	}

	private void ensureCurrentUserDoc(Runnable onDone) {
		if (currentUser == null) { onDone.run(); return; }
		DocumentReference userRef = db.collection("Users").document(currentUser.getUid());
		userRef.get().addOnSuccessListener(snap -> {
			if (snap == null || !snap.exists()) {
				Map<String, Object> data = new HashMap<>();
				data.put("username", currentUser.getDisplayName() != null ? currentUser.getDisplayName() : (currentUser.getEmail() != null ? currentUser.getEmail().split("@")[0] : "User"));
				data.put("email", currentUser.getEmail());
				data.put("status", "online");
				data.put("lastSeen", FieldValue.serverTimestamp());
				data.put("createdAt", FieldValue.serverTimestamp());
				userRef.set(data);
			}
			onDone.run();
		}).addOnFailureListener(e -> onDone.run());
	}

	private void ensureRecipientUserDoc(String uid, String name, Runnable onDone) {
		DocumentReference userRef = db.collection("Users").document(uid);
		userRef.get().addOnSuccessListener(snap -> {
			if (snap == null || !snap.exists()) {
				Map<String, Object> data = new HashMap<>();
				data.put("username", name != null ? name : "Friend");
				data.put("email", "");
				data.put("status", "offline");
				data.put("lastSeen", FieldValue.serverTimestamp());
				data.put("createdAt", FieldValue.serverTimestamp());
				userRef.set(data);
			}
			onDone.run();
		}).addOnFailureListener(e -> onDone.run());
	}

	private void ensureRoomAndStart(String otherUid) {
		String myUid = currentUser.getUid();
		String pairKey = myUid.compareTo(otherUid) < 0 ? myUid + "_" + otherUid : otherUid + "_" + myUid;
		db.collection("ChatRooms")
				.whereEqualTo("type", "direct")
				.whereArrayContains("members", myUid)
				.get()
				.addOnSuccessListener(snap -> {
					String found = null;
					for (QueryDocumentSnapshot d : snap) {
						java.util.List<String> members = (java.util.List<String>) d.get("members");
						if (members != null && members.size() == 2 && members.contains(otherUid)) {
							found = d.getId();
							break;
						}
					}
					if (found != null) {
						roomId = found;
						roomReady = true;
						btnSend.setEnabled(true);
						startMessagesListener();
						flushPendingMessageIfAny();
						markLastMessageSeen();
					} else {
						Map<String, Object> room = new HashMap<>();
						room.put("type", "direct");
						room.put("members", java.util.Arrays.asList(myUid, otherUid));
						room.put("createdBy", myUid);
						room.put("createdAt", FieldValue.serverTimestamp());
						room.put("updatedAt", FieldValue.serverTimestamp());
						room.put("lastMessage", new HashMap<String, Object>());
						db.collection("ChatRooms").add(room).addOnSuccessListener(ref -> {
							roomId = ref.getId();
							roomReady = true;
							btnSend.setEnabled(true);
							startMessagesListener();
							flushPendingMessageIfAny();
							markLastMessageSeen();
						});
					}
				});
	}

	private void sendMessage() {
		try {
			if (inputMessage == null || currentUser == null) return;
			if (recipientUid == null) {
				Toast.makeText(this, "Resolving recipient...", Toast.LENGTH_SHORT).show();
				if (recipientNameStr != null) {
					findRecipientUidByName(recipientNameStr);
				}
				return;
			}
			String message = inputMessage.getText().toString().trim();
			if (message.isEmpty()) return;

			if (!roomReady || roomId == null) {
				pendingMessage = message;
				Toast.makeText(this, "Setting up chat...", Toast.LENGTH_SHORT).show();
				btnSend.setEnabled(false);
				ensureRoomAndStart(recipientUid);
				return;
			}

			addMessageBubble(message, true);
			try { inputMessage.setText(""); } catch (Exception ignored) {}

			btnSend.setEnabled(false);
			Map<String, Object> msg = new HashMap<>();
			msg.put("senderId", currentUser.getUid());
			msg.put("text", message);
			msg.put("timestamp", FieldValue.serverTimestamp());
			msg.put("type", "text");
			msg.put("readBy", new java.util.ArrayList<String>());

			db.collection("ChatRooms").document(roomId)
					.collection("Messages")
					.add(msg)
					.addOnSuccessListener(r -> {
						Map<String, Object> last = new HashMap<>();
						last.put("text", message);
						last.put("senderId", currentUser.getUid());
						last.put("timestamp", FieldValue.serverTimestamp());
						last.put("readBy", new java.util.ArrayList<String>()); // reset readBy on new send
						db.collection("ChatRooms").document(roomId)
								.update("lastMessage", last, "updatedAt", FieldValue.serverTimestamp());
						btnSend.setEnabled(true);
					})
					.addOnFailureListener(e -> {
						Toast.makeText(this, "Failed to send: " + e.getMessage(), Toast.LENGTH_SHORT).show();
						btnSend.setEnabled(true);
					});
		} catch (Exception e) {
			android.util.Log.e("ConversationActivity", "Error sending message: " + e.getMessage());
		}
	}

	private void flushPendingMessageIfAny() {
		if (pendingMessage != null && roomReady && roomId != null) {
			String toSend = pendingMessage;
			pendingMessage = null;
			inputMessage.setText(toSend);
			sendMessage();
		}
	}

	private void addMessageBubble(String message, boolean isUser) {
		try {
			if (messagesInnerContainer == null) return;
			LinearLayout container = new LinearLayout(this);
			container.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
			container.setOrientation(LinearLayout.VERTICAL);
			LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) container.getLayoutParams();
			params.gravity = isUser ? Gravity.END : Gravity.START;
			params.setMargins(0, 0, 0, 16);
			container.setLayoutParams(params);

			TextView bubble = new TextView(this);
			bubble.setText(message);
			bubble.setTextSize(14);
			bubble.setTextColor(getResources().getColor(android.R.color.black));
			bubble.setBackgroundResource(isUser ? R.drawable.message_bubble : R.drawable.message_bubble_received);
			bubble.setPadding(16, 12, 16, 12);
			bubble.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
			container.addView(bubble);

			LinearLayout timeContainer = new LinearLayout(this);
			timeContainer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
			timeContainer.setOrientation(LinearLayout.HORIZONTAL);
			timeContainer.setGravity(isUser ? Gravity.END : Gravity.START);
			timeContainer.setPadding(isUser ? 8 : 0, 4, isUser ? 0 : 8, 0);
			container.addView(timeContainer);

			TextView timeText = new TextView(this);
			timeText.setText(getCurrentTime());
			timeText.setTextSize(10);
			timeText.setTextColor(getResources().getColor(android.R.color.darker_gray));
			timeContainer.addView(timeText);

			messagesInnerContainer.addView(container);
			scrollToLatestMessage();
		} catch (Exception e) { android.util.Log.e("ConversationActivity", "UI add error: " + e.getMessage()); }
	}

	private String getCurrentTime() {
		java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
		return sdf.format(new java.util.Date());
	}

	private void startMessagesListener() {
		try {
			if (roomId == null) return;
			messagesInnerContainer.removeAllViews();
			messagesListener = db.collection("ChatRooms").document(roomId)
					.collection("Messages")
					.orderBy("timestamp", Query.Direction.ASCENDING)
					.addSnapshotListener((snap, err) -> {
						if (err != null || snap == null) return;
						messagesInnerContainer.removeAllViews();
						for (QueryDocumentSnapshot doc : snap) {
							String text = doc.getString("text");
							String senderId = doc.getString("senderId");
							if (text != null) addMessageBubble(text, currentUser.getUid().equals(senderId));
						}
						scrollToLatestMessage();
						markLastMessageSeen();
					});
		} catch (Exception e) {
			android.util.Log.e("ConversationActivity", "Error starting listener: " + e.getMessage());
		}
	}

	private void markLastMessageSeen() {
		try {
			if (roomId == null || currentUser == null) return;
			db.collection("ChatRooms").document(roomId).get().addOnSuccessListener(snap -> {
				if (snap != null && snap.exists()) {
					Object lastObj = snap.get("lastMessage");
					if (lastObj instanceof java.util.Map) {
						java.util.Map<?, ?> last = (java.util.Map<?, ?>) lastObj;
						java.util.List<String> readBy = (java.util.List<String>) last.get("readBy");
						if (readBy == null) readBy = new java.util.ArrayList<>();
						if (!readBy.contains(currentUser.getUid())) readBy.add(currentUser.getUid());
						db.collection("ChatRooms").document(roomId).update("lastMessage.readBy", readBy);
					}
				}
			});
		} catch (Exception ignored) {}
	}

	private void findRecipientUidByName(String name) {
		if (name == null || currentUser == null) { finish(); return; }
		db.collection("Users").whereEqualTo("username", name).get()
				.addOnSuccessListener(snap -> {
					if (snap != null && !snap.isEmpty()) {
						String foundUid = snap.getDocuments().get(0).getId();
						recipientUid = foundUid;
						ensureCurrentUserDoc(() -> ensureRecipientUserDoc(recipientUid, name, () -> ensureRoomAndStart(recipientUid)));
					} else { Toast.makeText(this, "User not found: " + name, Toast.LENGTH_SHORT).show(); finish(); }
				});
	}

	private void scrollToLatestMessage() {
		try {
			messagesInnerContainer.post(() -> {
				try {
					View scrollView = (View) messagesInnerContainer.getParent();
					if (scrollView instanceof ScrollView) {
						((ScrollView) scrollView).fullScroll(View.FOCUS_DOWN);
					}
				} catch (Exception ignored) {}
			});
		} catch (Exception ignored) {}
	}

	@Override
	protected void onResume() {
		super.onResume();
		if (recipientUid != null && currentUser != null && roomId != null) {
			if (messagesListener != null) { messagesListener.remove(); messagesListener = null; }
			startMessagesListener();
			markLastMessageSeen();
		}
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		
		// Clean up message listener
		if (messagesListener != null) {
			messagesListener.remove();
			messagesListener = null;
		}
		
		// Clean up user profile sync manager
		if (userProfileListener != null) {
			UserProfileSyncManager.getInstance().removeListener(userProfileListener);
			userProfileListener = null;
		}
		
		// Stop listening for the recipient's profile updates
		if (recipientUid != null && !recipientUid.isEmpty()) {
			UserProfileSyncManager.getInstance().stopListeningForUser(recipientUid);
		}
	}
	
	private void loadRecipientProfileImage(String recipientUid) {
		if (recipientUid == null || recipientUid.isEmpty()) {
			android.util.Log.d("ConversationActivity", "No recipient UID found, using default profile image");
			return; // Keep default image
		}
		
		android.util.Log.d("ConversationActivity", "Loading profile image for recipient: " + recipientUid);
		
		// Use comprehensive profile image loading utility
		ProfileImageUtils.loadUserProfileImage(recipientUid, recipientProfilePic, new ProfileImageUtils.OnProfileImageLoadedListener() {
			@Override
			public void onImageLoaded(boolean success, String source) {
				android.util.Log.d("ConversationActivity", "Profile image loaded successfully from: " + source);
			}
			
			@Override
			public void onImageLoadFailed() {
				android.util.Log.d("ConversationActivity", "No profile image found for recipient, keeping default");
			}
		});
		
		// Start listening for real-time updates for this recipient
		UserProfileSyncManager.getInstance().startListeningForUser(recipientUid);
	}
	
	private void loadRecipientProfileImageFromBase64(String base64Data) {
		try {
			Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
			if (bitmap != null) {
				recipientProfilePic.setImageBitmap(bitmap);
				
				// Ensure circular display
				recipientProfilePic.setClipToOutline(true);
				recipientProfilePic.post(() -> {
					recipientProfilePic.invalidate();
					recipientProfilePic.requestLayout();
				});
				
				android.util.Log.d("ConversationActivity", "Recipient profile image loaded successfully from base64");
			} else {
				android.util.Log.e("ConversationActivity", "Failed to convert base64 to bitmap for recipient profile image");
			}
		} catch (Exception e) {
			android.util.Log.e("ConversationActivity", "Error loading recipient profile image from base64", e);
		}
	}
	
	private void loadRecipientProfileImageFromUrl(String imageUrl) {
		try {
			Glide.with(this)
				.load(imageUrl)
				.into(recipientProfilePic);
			
			// Ensure circular display
			recipientProfilePic.setClipToOutline(true);
			recipientProfilePic.post(() -> {
				recipientProfilePic.invalidate();
				recipientProfilePic.requestLayout();
			});
			
			android.util.Log.d("ConversationActivity", "Recipient profile image loaded successfully from URL");
		} catch (Exception e) {
			android.util.Log.e("ConversationActivity", "Error loading recipient profile image from URL", e);
		}
	}
	
	private void setupUserProfileSync() {
		// Create and store the listener reference for recipient profile updates
		userProfileListener = new UserProfileSyncManager.UserProfileUpdateListener() {
			@Override
			public void onUserProfileUpdated(String userId, String displayName, String imageData, String imageUrl) {
				// Only update if this is the recipient we're talking to
				if (userId.equals(recipientUid)) {
					android.util.Log.d("ConversationActivity", "Received real-time profile update for recipient: " + displayName);
					runOnUiThread(() -> {
						// Update recipient's name if provided
						if (displayName != null && !displayName.isEmpty()) {
							recipientName.setText(displayName);
						}
						// Update recipient's profile image
						UserProfileSyncManager.loadUserProfileImage(userId, imageData, imageUrl, recipientProfilePic);
					});
				}
			}
			
			@Override
			public void onUserProfileRemoved(String userId) {
				// Only update if this is the recipient we're talking to
				if (userId.equals(recipientUid)) {
					android.util.Log.d("ConversationActivity", "Recipient profile removed: " + userId);
					runOnUiThread(() -> {
						// Reset to default image
						ProfileImageUtils.applyCircularStyling(recipientProfilePic);
					});
				}
			}
		};
		
		// Register for real-time user profile updates
		UserProfileSyncManager.getInstance().addListener(userProfileListener);
		
		// Start listening for updates for the recipient
		if (recipientUid != null && !recipientUid.isEmpty()) {
			UserProfileSyncManager.getInstance().startListeningForUser(recipientUid);
		}
		
		android.util.Log.d("ConversationActivity", "User profile sync listener registered for recipient: " + recipientUid);
	}
	
}
