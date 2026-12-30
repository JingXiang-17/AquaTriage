package com.aquatriage.module3_tracking.data.remote;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

/**
 * Default {@link MediaUploadManager.UploadProvider} backed by the project's existing
 * Firebase Storage bucket ({@value #STORAGE_BUCKET}), matching Module 1 and server/storage.rules.
 */
public final class FirebaseStorageUploadProvider implements MediaUploadManager.UploadProvider {

    public static final String STORAGE_BUCKET = "gs://aquatriage.firebasestorage.app";

    @NonNull
    @Override
    public String uploadFile(
            @NonNull Context context,
            @NonNull File file,
            @NonNull String mimeType
    ) throws IOException {
        return uploadFile(context, file, mimeType, null);
    }

    @NonNull
    @Override
    public String uploadFile(
            @NonNull Context context,
            @NonNull File file,
            @NonNull String mimeType,
            @Nullable String reportId
    ) throws IOException {
        if (FirebaseApp.getApps(context).isEmpty()) {
            try {
                FirebaseApp.initializeApp(context);
            } catch (Exception ignored) {
            }
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            throw new IOException("Firebase is not initialized.");
        }
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            throw new MediaUploadManager.NonRetryableException(
                    "Sign in is required before uploading queued report media.");
        }

        String folderId = !TextUtils.isEmpty(reportId)
                ? reportId.trim()
                : UUID.randomUUID().toString();
        String fileName = buildStorageFileName(file, mimeType);
        String storagePath = "reports/" + folderId + "/" + fileName;

        StorageReference ref = FirebaseStorage.getInstance(STORAGE_BUCKET)
                .getReference()
                .child(storagePath);
        StorageMetadata metadata = new StorageMetadata.Builder()
                .setContentType(mimeType)
                .build();

        try {
            Tasks.await(ref.putFile(Uri.fromFile(file), metadata));
            Uri downloadUrl = Tasks.await(ref.getDownloadUrl());
            if (downloadUrl == null || TextUtils.isEmpty(downloadUrl.toString())) {
                throw new IOException("Firebase Storage returned an empty download URL.");
            }
            return downloadUrl.toString();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Media upload interrupted.", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IOException(
                    cause.getMessage() != null ? cause.getMessage() : "Firebase Storage upload failed.",
                    cause
            );
        }
    }

    /**
     * Ensures the uploaded object name matches the extension allowlist in server/storage.rules:
     * {@code .jpg}, {@code .jpeg}, {@code .png}, {@code .webp}, or {@code .mp4}.
     */
    @NonNull
    private static String buildStorageFileName(@NonNull File file, @NonNull String mimeType) {
        String lowerMime = mimeType.toLowerCase(Locale.ROOT);
        String ext = extensionFromFileName(file.getName());
        if (ext == null) {
            if (lowerMime.contains("video")) {
                ext = ".mp4";
            } else if (lowerMime.contains("png")) {
                ext = ".png";
            } else if (lowerMime.contains("webp")) {
                ext = ".webp";
            } else {
                ext = ".jpg";
            }
        }
        String baseName = lowerMime.contains("video") ? "fault-video" : "door-sign";
        return baseName + ext;
    }

    @Nullable
    private static String extensionFromFileName(@NonNull String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return ".jpg";
        }
        if (lower.endsWith(".png")) {
            return ".png";
        }
        if (lower.endsWith(".webp")) {
            return ".webp";
        }
        if (lower.endsWith(".mp4")) {
            return ".mp4";
        }
        return null;
    }
}
