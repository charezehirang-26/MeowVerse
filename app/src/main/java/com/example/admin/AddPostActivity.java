package com.example.admin;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class AddPostActivity extends AppCompatActivity {

    private static final int MAX_CAPTION_LENGTH = 500;

    private ImageView btnback, selectedImageView, placeholderImage;
    private Button btnSelectImage, btnPost;
    private EditText captionInput, locationInput, tagsInput;
    private TextView characterCount;
    private Switch locationSwitch;

    private Bitmap selectedImageBitmap;
    private FirebaseHelper firebaseHelper;
    private AuthHelper authHelper;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    openImagePicker();
                } else {
                    Toast.makeText(this, "Permission denied to access gallery. Please grant permission in Settings to test posting.", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Intent> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) {
                        loadSelectedImage(imageUri);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_post);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initializeViews();
        setupClickListeners();
        setupCaptionInput();
        firebaseHelper = new FirebaseHelper();
        authHelper = new AuthHelper(this);
    }

    private void initializeViews() {
        btnback = findViewById(R.id.btnback);
        selectedImageView = findViewById(R.id.selectedImageView);
        placeholderImage = findViewById(R.id.placeholderImage);
        btnSelectImage = findViewById(R.id.btnSelectImage);
        btnPost = findViewById(R.id.btnPost);
        captionInput = findViewById(R.id.captionInput);
        characterCount = findViewById(R.id.characterCount);
        locationSwitch = findViewById(R.id.locationSwitch);
        locationInput = findViewById(R.id.locationInput);
        tagsInput = findViewById(R.id.tagsInput);
    }

    private void setupClickListeners() {
        btnback.setOnClickListener(v -> finish());
        btnSelectImage.setOnClickListener(v -> checkPermissionAndPickImage());
        placeholderImage.setOnClickListener(v -> checkPermissionAndPickImage());
        btnPost.setOnClickListener(v -> createPost());
    }

    private void setupCaptionInput() {
        captionInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateCharacterCount(s.length());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void updateCharacterCount(int currentLength) {
        characterCount.setText(currentLength + "/" + MAX_CAPTION_LENGTH);
        characterCount.setTextColor(currentLength > MAX_CAPTION_LENGTH * 0.9 ? 
            getResources().getColor(android.R.color.holo_red_dark) : 
            getResources().getColor(android.R.color.darker_gray));
    }

    private void checkPermissionAndPickImage() {
        String permission = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU ?
            Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
        
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionLauncher.launch(permission);
        } else {
            openImagePicker();
        }
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        imagePickerLauncher.launch(intent);
    }

    private void loadSelectedImage(Uri imageUri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(inputStream, null, options);
            
            if (inputStream != null) inputStream.close();
            
            options.inSampleSize = calculateInSampleSize(options, 1024, 1024);
            options.inJustDecodeBounds = false;
            
            inputStream = getContentResolver().openInputStream(imageUri);
            Bitmap originalBitmap = BitmapFactory.decodeStream(inputStream, null, options);
            
            if (originalBitmap != null) {
                selectedImageBitmap = fixImageRotation(imageUri, originalBitmap);
                displaySelectedImage();
            }
            
            if (inputStream != null) inputStream.close();
        } catch (IOException e) {
            Toast.makeText(this, "Error loading image", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private Bitmap fixImageRotation(Uri imageUri, Bitmap bitmap) {
        try {
            android.media.ExifInterface exif = new android.media.ExifInterface(getContentResolver().openInputStream(imageUri));
            int orientation = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);

            android.graphics.Matrix matrix = new android.graphics.Matrix();
            switch (orientation) {
                case android.media.ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;
                default:
                    return bitmap;
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (IOException e) {
            e.printStackTrace();
            return bitmap;
        }
    }

    private void displaySelectedImage() {
        if (selectedImageBitmap != null) {
            selectedImageView.setImageBitmap(selectedImageBitmap);
            selectedImageView.setVisibility(View.VISIBLE);
            placeholderImage.setVisibility(View.GONE);
            btnSelectImage.setText("Change Image");
        }
    }

    private void createPost() {
        String caption = captionInput.getText().toString().trim();
        String location = locationInput.getText().toString().trim();
        String tagsString = tagsInput.getText().toString().trim();
        
        if (selectedImageBitmap == null) {
            Toast.makeText(this, "Please select an image", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (caption.isEmpty()) {
            Toast.makeText(this, "Please add a caption", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (caption.length() > MAX_CAPTION_LENGTH) {
            Toast.makeText(this, "Caption is too long", Toast.LENGTH_SHORT).show();
            return;
        }
        
        btnPost.setEnabled(false);
        btnPost.setText("Posting...");
        
        List<String> tags = processTags(tagsString);
        simulatePosting(caption, location, tags);
    }

    private List<String> processTags(String tagsString) {
        List<String> tags = new ArrayList<>();
        if (!tagsString.isEmpty()) {
            String[] tagArray = tagsString.split(",");
            for (String tag : tagArray) {
                String trimmedTag = tag.trim();
                if (!trimmedTag.isEmpty()) {
                    if (trimmedTag.startsWith("#")) {
                        trimmedTag = trimmedTag.substring(1);
                    }
                    if (!trimmedTag.isEmpty()) {
                        tags.add("#" + trimmedTag);
                    }
                }
            }
        }
        return tags;
    }

    private void simulatePosting(String caption, String location, List<String> tags) {
        btnPost.setEnabled(false);
        btnPost.setText("Saving...");
        
        String base64Image = convertImageToBase64(selectedImageBitmap);
        
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please sign in to create a post", Toast.LENGTH_SHORT).show();
            btnPost.setEnabled(true);
            btnPost.setText("Post");
            return;
        }
        
        Log.d("AddPostActivity", "User authenticated: " + (currentUser != null));
        Log.d("AddPostActivity", "User UID: " + currentUser.getUid());
        Log.d("AddPostActivity", "User email: " + currentUser.getEmail());

        authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
            @Override
            public void onUserDataSuccess(User user) {
                // Ensure we have a valid username
                String username = user.getUsername();
                if (username == null || username.isEmpty()) {
                    // Fallback to extracting username from email
                    String email = currentUser.getEmail();
                    if (email != null && email.contains("@")) {
                        username = email.substring(0, email.indexOf("@"));
                    } else {
                        username = "user" + System.currentTimeMillis();
                    }
                }
                
                Post post = new Post(currentUser.getUid(), username, currentUser.getEmail(), 
                                   caption, base64Image, location, tags, 0.0, 0.0, location);
        
                Log.d("AddPostActivity", "Creating post with userId: " + currentUser.getUid());
                Log.d("AddPostActivity", "Original username from user: " + user.getUsername());
                Log.d("AddPostActivity", "Final username being used: " + username);
                Log.d("AddPostActivity", "Email: " + currentUser.getEmail());
                Log.d("AddPostActivity", "Caption: " + caption);
                Log.d("AddPostActivity", "Location: " + location);
                Log.d("AddPostActivity", "Tags: " + tags.toString());
        
                firebaseHelper.savePost(post, new FirebaseHelper.OnPostSaveListener() {
                    @Override
                    public void onPostSaveSuccess(Post savedPost) {
                        runOnUiThread(() -> {
                            Toast.makeText(AddPostActivity.this, "Post created successfully!", Toast.LENGTH_LONG).show();
                            
                            Intent resultIntent = new Intent();
                            resultIntent.putExtra("postCreated", true);
                            resultIntent.putExtra("postId", savedPost.getId());
                            setResult(RESULT_OK, resultIntent);
                            finish();
                        });
                    }
                    
                    @Override
                    public void onPostSaveFailure(String error) {
                        runOnUiThread(() -> {
                            Toast.makeText(AddPostActivity.this, "Failed to save post: " + error, Toast.LENGTH_LONG).show();
                            btnPost.setEnabled(true);
                            btnPost.setText("Post");
                        });
                    }
                });
            }

            @Override
            public void onUserDataFailure(String error) {
                runOnUiThread(() -> {
                    Toast.makeText(AddPostActivity.this, "Failed to get user data: " + error, Toast.LENGTH_LONG).show();
                    btnPost.setEnabled(true);
                    btnPost.setText("Post");
                });
            }
        });
    }

    private String convertImageToBase64(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        byte[] imageBytes = baos.toByteArray();
        return Base64.encodeToString(imageBytes, Base64.DEFAULT);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (selectedImageBitmap != null && !selectedImageBitmap.isRecycled()) {
            selectedImageBitmap.recycle();
            selectedImageBitmap = null;
        }
    }
}
