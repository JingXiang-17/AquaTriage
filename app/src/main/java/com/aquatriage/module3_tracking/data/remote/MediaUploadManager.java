package com.aquatriage.module3_tracking.data.remote;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Coordinates cloud media uploads for door sign photos, fault videos, and admin after-repair photos.
 * Supports pluggable backend uploaders (e.g., Module 1 / backend multipart service) while keeping
 * temporary local file cleanup strictly gated on confirmed cloud upload success.
 */
public final class MediaUploadManager {

    private static final String TAG = "MediaUploadManager";
    private static volatile UploadProvider customProvider;
    private static volatile String configuredEndpointUrl;

    /**
     * Signals a permanent upload failure (e.g., missing configuration or missing local file)
     * that should not be retried automatically by WorkManager.
     */
    public static final class NonRetryableException extends IOException {
        public NonRetryableException(@NonNull String message) {
            super(message);
        }

        public NonRetryableException(@NonNull String message, @Nullable Throwable cause) {
            super(message, cause);
        }
    }

    public interface UploadProvider {
        @NonNull
        String uploadFile(@NonNull Context context, @NonNull File file, @NonNull String mimeType)
                throws IOException;

        @NonNull
        default String uploadFile(
                @NonNull Context context,
                @NonNull File file,
                @NonNull String mimeType,
                @Nullable String reportId
        ) throws IOException {
            return uploadFile(context, file, mimeType);
        }
    }

    private MediaUploadManager() {
    }

    /**
     * Allows external modules (e.g., backend API module or tests) to register a custom media uploader.
     */
    public static void setUploadProvider(@Nullable UploadProvider provider) {
        customProvider = provider;
    }

    /**
     * Configures the HTTP multipart endpoint URL for media uploads.
     * Expected JSON response contains {@code url} or {@code fileUrl}.
     */
    public static void setUploadEndpointUrl(@Nullable String endpointUrl) {
        configuredEndpointUrl = endpointUrl;
    }

    public static boolean isRemoteUrl(@Nullable String pathOrUrl) {
        if (TextUtils.isEmpty(pathOrUrl)) {
            return false;
        }
        String lower = pathOrUrl.trim().toLowerCase();
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    /**
     * Uploads a local file path or returns an already-remote URL unchanged.
     */
    @NonNull
    public static String uploadIfLocal(
            @NonNull Context context,
            @Nullable String pathOrUrl,
            @NonNull String mimeType
    ) throws IOException {
        return uploadIfLocal(context, pathOrUrl, mimeType, null);
    }

    /**
     * Uploads a local file path scoped to {@code reportId} (when supported by the provider)
     * or returns an already-remote URL unchanged.
     */
    @NonNull
    public static String uploadIfLocal(
            @NonNull Context context,
            @Nullable String pathOrUrl,
            @NonNull String mimeType,
            @Nullable String reportId
    ) throws IOException {
        if (TextUtils.isEmpty(pathOrUrl)) {
            return "";
        }
        String trimmed = pathOrUrl.trim();
        if (isRemoteUrl(trimmed)) {
            return trimmed;
        }

        File localFile = new File(trimmed);
        if (!localFile.exists() || !localFile.isFile()) {
            throw new NonRetryableException("Local media file missing: " + trimmed);
        }

        UploadProvider provider = customProvider;
        if (provider != null) {
            String uploaded = provider.uploadFile(
                    context.getApplicationContext(), localFile, mimeType, reportId);
            if (TextUtils.isEmpty(uploaded)) {
                throw new IOException("Upload provider returned an empty URL");
            }
            return uploaded;
        }

        String endpoint = configuredEndpointUrl;
        if (!TextUtils.isEmpty(endpoint)) {
            return uploadMultipartHttp(endpoint, localFile, mimeType);
        }

        throw new NonRetryableException("Cloud media upload endpoint is not configured");
    }

    /**
     * Uploads a content:// or file:// Uri by copying it to a temporary app-private file first,
     * uploading to the cloud, and cleaning up the temporary copy upon completion.
     */
    @NonNull
    public static String uploadUri(
            @NonNull Context context,
            @NonNull Uri mediaUri,
            @NonNull String mimeType
    ) throws IOException {
        if (isRemoteUrl(mediaUri.toString())) {
            return mediaUri.toString();
        }
        File tempFile = copyUriToCacheFile(context, mediaUri, "after_repair_");
        try {
            return uploadIfLocal(context, tempFile.getAbsolutePath(), mimeType);
        } finally {
            deleteLocalFileIfOwned(context, tempFile.getAbsolutePath());
        }
    }

    /**
     * Copies a {@link Uri} into app cache so it can be persisted safely across restarts or uploaded.
     */
    @NonNull
    public static File copyUriToCacheFile(
            @NonNull Context context,
            @NonNull Uri sourceUri,
            @NonNull String prefix
    ) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        File targetDir = new File(context.getFilesDir(), "pending_media");
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw new IOException("Unable to create local media directory");
        }

        String extension = ".jpg";
        String type = resolver.getType(sourceUri);
        if (type != null && type.contains("video")) {
            extension = ".mp4";
        } else if (type != null && type.contains("png")) {
            extension = ".png";
        }

        File dest = new File(targetDir, prefix + UUID.randomUUID() + extension);
        try (InputStream in = resolver.openInputStream(sourceUri);
             FileOutputStream out = new FileOutputStream(dest)) {
            if (in == null) {
                throw new IOException("Unable to open selected media URI");
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        }
        return dest;
    }

    /**
     * Deletes a local media file ONLY if it resides inside the application's own storage
     * directories and is not a remote URL.
     */
    public static void deleteLocalFileIfOwned(@NonNull Context context, @Nullable String localPath) {
        if (TextUtils.isEmpty(localPath) || isRemoteUrl(localPath)) {
            return;
        }
        try {
            File file = new File(localPath);
            if (!file.exists()) {
                return;
            }
            String canonicalFile = file.getCanonicalPath();
            String filesRoot = context.getFilesDir().getCanonicalPath();
            String cacheRoot = context.getCacheDir().getCanonicalPath();
            File extFiles = context.getExternalFilesDir(null);
            String extRoot = extFiles != null ? extFiles.getCanonicalPath() : "";

            boolean isAppOwned = canonicalFile.startsWith(filesRoot)
                    || canonicalFile.startsWith(cacheRoot)
                    || (!extRoot.isEmpty() && canonicalFile.startsWith(extRoot));

            if (isAppOwned && !file.delete()) {
                Log.w(TAG, "Failed to delete temporary local media file: " + canonicalFile);
            }
        } catch (IOException e) {
            Log.w(TAG, "Error checking local media path before deletion", e);
        }
    }

    @NonNull
    private static String uploadMultipartHttp(
            @NonNull String endpointUrl,
            @NonNull File file,
            @NonNull String mimeType
    ) throws IOException {
        String boundary = "----AquaTriageBoundary" + UUID.randomUUID().toString().replace("-", "");
        HttpURLConnection conn = null;
        try {
            URL url = new URL(endpointUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (DataOutputStream dos = new DataOutputStream(conn.getOutputStream());
                 FileInputStream fis = new FileInputStream(file)) {
                dos.writeBytes("--" + boundary + "\r\n");
                dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\""
                        + file.getName() + "\"\r\n");
                dos.writeBytes("Content-Type: " + mimeType + "\r\n\r\n");

                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = fis.read(buffer)) != -1) {
                    dos.write(buffer, 0, bytesRead);
                }
                dos.writeBytes("\r\n--" + boundary + "--\r\n");
                dos.flush();
            }

            int statusCode = conn.getResponseCode();
            InputStream responseStream = statusCode >= 200 && statusCode < 300
                    ? conn.getInputStream()
                    : conn.getErrorStream();

            StringBuilder responseBody = new StringBuilder();
            if (responseStream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(responseStream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        responseBody.append(line);
                    }
                }
            }

            if (statusCode < 200 || statusCode >= 300) {
                throw new IOException("Upload failed with HTTP " + statusCode + ": " + responseBody);
            }

            JSONObject json = new JSONObject(responseBody.toString());
            String uploadedUrl = json.optString("url", json.optString("fileUrl", ""));
            if (TextUtils.isEmpty(uploadedUrl)) {
                throw new IOException("Upload response missing url field");
            }
            return uploadedUrl;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to parse upload response", e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
