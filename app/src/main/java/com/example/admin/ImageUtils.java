package com.example.admin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ImageUtils {
    private static final String TAG = "ImageUtils";
    
    /**
     * Convert a Bitmap to base64 string
     */
    public static String bitmapToBase64(Bitmap bitmap) {
        if (bitmap == null) {
            Log.w(TAG, "Bitmap is null, cannot convert to base64");
            return null;
        }
        
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            // Compress to JPEG with 80% quality to reduce size
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64String = Base64.encodeToString(imageBytes, Base64.DEFAULT);
            
            Log.d(TAG, "Image converted to base64, size: " + base64String.length() + " characters");
            return base64String;
        } catch (Exception e) {
            Log.e(TAG, "Error converting bitmap to base64", e);
            return null;
        }
    }
    
    /**
     * Convert base64 string to Bitmap
     */
    public static Bitmap base64ToBitmap(String base64String) {
        if (base64String == null || base64String.isEmpty()) {
            Log.w(TAG, "Base64 string is null or empty");
            return null;
        }
        
        try {
            byte[] imageBytes = Base64.decode(base64String, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
            
            if (bitmap != null) {
                Log.d(TAG, "Base64 converted to bitmap successfully");
            } else {
                Log.e(TAG, "Failed to decode base64 string to bitmap");
            }
            
            return bitmap;
        } catch (Exception e) {
            Log.e(TAG, "Error converting base64 to bitmap", e);
            return null;
        }
    }
    
    /**
     * Convert Uri to Bitmap
     */
    public static Bitmap uriToBitmap(Context context, Uri uri) {
        if (uri == null) {
            Log.w(TAG, "URI is null");
            return null;
        }
        
        try {
            InputStream inputStream = context.getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                Log.e(TAG, "Could not open input stream for URI: " + uri);
                return null;
            }
            
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            inputStream.close();
            
            if (bitmap != null) {
                Log.d(TAG, "URI converted to bitmap successfully");
            } else {
                Log.e(TAG, "Failed to decode URI to bitmap: " + uri);
            }
            
            return bitmap;
        } catch (IOException e) {
            Log.e(TAG, "Error converting URI to bitmap", e);
            return null;
        }
    }
    
    /**
     * Convert Uri to base64 string (convenience method)
     */
    public static String uriToBase64(Context context, Uri uri) {
        Bitmap bitmap = uriToBitmap(context, uri);
        return bitmapToBase64(bitmap);
    }
    
    /**
     * Resize bitmap to reduce file size while maintaining aspect ratio
     */
    public static Bitmap resizeBitmap(Bitmap originalBitmap, int maxWidth, int maxHeight) {
        if (originalBitmap == null) {
            return null;
        }
        
        int originalWidth = originalBitmap.getWidth();
        int originalHeight = originalBitmap.getHeight();
        
        // Calculate the scaling factor
        float scaleWidth = (float) maxWidth / originalWidth;
        float scaleHeight = (float) maxHeight / originalHeight;
        float scale = Math.min(scaleWidth, scaleHeight);
        
        // Don't upscale if the image is already smaller
        if (scale >= 1.0f) {
            return originalBitmap;
        }
        
        int newWidth = Math.round(originalWidth * scale);
        int newHeight = Math.round(originalHeight * scale);
        
        Log.d(TAG, "Resizing bitmap from " + originalWidth + "x" + originalHeight + 
              " to " + newWidth + "x" + newHeight);
        
        return Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true);
    }
}
