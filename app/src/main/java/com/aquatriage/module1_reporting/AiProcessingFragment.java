package com.aquatriage.module1_reporting;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;

import com.google.android.material.textfield.TextInputEditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.R;
import com.aquatriage.module2_priority.DuplicateCheckBottomSheet;
import com.aquatriage.module2_priority.Ticket;
import com.aquatriage.module2_priority.TicketRepository;
import com.aquatriage.module2_priority.LocationKeys;
import com.aquatriage.module2_priority.TicketRepositoryProvider;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.google.android.material.button.MaterialButton;

import java.io.File;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AiProcessingFragment extends Fragment {
    private static final java.util.concurrent.ExecutorService TRIAGE_PREPARATION_EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Call<AiDetectionResult> call;
    private boolean triageInFlight;
    private boolean offlineSaveRequested;
    private Runnable timeout;
    private TextView status;
    private View fallback;
    private int viewGeneration;

    public AiProcessingFragment() { super(R.layout.fragment_ai_processing); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        status = view.findViewById(R.id.ai_status);
        fallback = view.findViewById(R.id.ai_timeout_actions);
        fallback.setVisibility(View.GONE);
        view.<MaterialButton>findViewById(R.id.keep_waiting_button).setOnClickListener(v -> {
            if (online()) {
                fallback.setVisibility(View.GONE);
                if (triageInFlight) beginTimeout(); else startTriage();
            } else {
                status.setText(R.string.offline_saved_notice);
                fallback.setVisibility(View.VISIBLE);
            }
        });
        view.<MaterialButton>findViewById(R.id.fill_manually_button).setOnClickListener(v -> {
            ((ReportingActivity) requireActivity()).show(new VerificationFormFragment(), false);
        });
        view.<MaterialButton>findViewById(R.id.save_later_button).setOnClickListener(v -> savePending());
        if (!online()) {
            status.setText(R.string.offline_saved_notice);
            fallback.setVisibility(View.VISIBLE);
            return;
        }
        startTriage();
    }

    private boolean online() {
        ConnectivityManager cm = (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        android.net.Network network = cm.getActiveNetwork();
        NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
        return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }

    private void startTriage() {
        if (triageInFlight) {
            return;
        }
        status.setText(R.string.ai_stage_reading);
        handler.postDelayed(() -> status.setText(R.string.ai_stage_fault), 2500);
        handler.postDelayed(() -> status.setText(R.string.ai_stage_loss), 5000);
        beginTimeout();
        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
        if (flow.getPhotoUri() == null || flow.getVideoUri() == null) {
            cancelTimeout();
            android.util.Log.e("AquaTriage-M1", "Cannot start AI triage: captured photo or video URI is missing.");
            showVerificationFallback();
            return;
        }
        File photo = new File(flow.getPhotoUri().getPath());
        File video = new File(flow.getVideoUri().getPath());
        if (!photo.isFile() || !video.isFile()) {
            cancelTimeout();
            android.util.Log.e("AquaTriage-M1", "Cannot start AI triage: captured media file is missing.");
            showVerificationFallback();
            return;
        }
        triageInFlight = true;
        Uri photoUri = flow.getPhotoUri();
        String imageType = imageMimeType(photoUri);
        double lat = flow.getLocation() == null ? 0 : flow.getLocation().getLatitude();
        double lng = flow.getLocation() == null ? 0 : flow.getLocation().getLongitude();
        Context appContext = requireContext().getApplicationContext();
        File cacheDir = appContext.getCacheDir();
        int generation = viewGeneration;
        TRIAGE_PREPARATION_EXECUTOR.execute(() -> {
            MultipartBody.Part photoPart;
            MultipartBody.Part videoPart;
            File uploadPhoto;
            String uploadMimeType;
            try {
                uploadPhoto = compressedPhoto(photo, cacheDir);
                uploadMimeType = uploadPhoto.equals(photo) ? imageType : "image/jpeg";
                photoPart = part("doorSign", uploadPhoto, uploadMimeType);
                videoPart = part("faultVideo", video, "video/mp4");
            } catch (RuntimeException error) {
                handler.post(() -> showTriagePreparationError(generation, error));
                return;
            }
            handler.post(() -> {
                if (generation != viewGeneration || !isAdded() || getView() == null) {
                    return;
                }
                try {
                    android.util.Log.d("AI_DEBUG", "Starting triage request: photo=" + uploadPhoto.getName()
                            + ", mime=" + uploadMimeType + ", bytes=" + uploadPhoto.length()
                            + " (original " + photo.length() + ")"
                            + ", video=" + video.getName() + ", bytes=" + video.length());
                    call = AiApiService.create(appContext).triage(
                            photoPart, videoPart, text(String.valueOf(lat)), text(String.valueOf(lng)));
                    call.enqueue(new Callback<AiDetectionResult>() {
                        @Override
                        public void onResponse(@NonNull Call<AiDetectionResult> c,
                                               @NonNull Response<AiDetectionResult> response) {
                            if (generation != viewGeneration || !isAdded() || getView() == null) {
                                return;
                            }
                            cancelTimeout();
                            triageInFlight = false;
                            if (response.isSuccessful() && response.body() != null) {
                                AiDetectionResult result = response.body();
                                result.applyOperationalFaultDefault();
                                flow.setResult(result);
                                flow.setFaculty(result.faculty == null ? "" : result.faculty);
                                flow.setBuilding(result.building == null ? "" : result.building);
                                flow.setRoom(result.room == null ? "" : result.room);
                                flow.setCategory(result.category == null ? "" : result.category);
                                flow.setFlowClass(result.flowClass == null ? "" : result.flowClass);
                                flow.setDepartment(result.receivingDepartment == null
                                        ? "" : result.receivingDepartment);
                                flow.setDescription(result.description == null ? "" : result.description);
                                flow.setLocationId(result.locationId);
                                handleAiResult(result);
                            } else {
                                android.util.Log.e("AI_DEBUG", "AI proxy returned HTTP " + response.code()
                                        + " " + response.message());
                                status.setText(R.string.ai_service_error);
                                showVerificationFallback();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<AiDetectionResult> c,
                                              @NonNull Throwable error) {
                            if (generation != viewGeneration || !isAdded() || getView() == null) {
                                return;
                            }
                            cancelTimeout();
                            triageInFlight = false;
                            android.util.Log.e("AI_DEBUG", "AI proxy request failed: "
                                    + (error.getMessage() == null
                                    ? error.getClass().getSimpleName() : error.getMessage()), error);
                            if (!c.isCanceled()) {
                                showVerificationFallback();
                            }
                        }
                    });
                } catch (RuntimeException error) {
                    showTriagePreparationError(generation, error);
                }
            });
        });
    }

    private void showTriagePreparationError(int generation, @NonNull RuntimeException error) {
        if (generation != viewGeneration || !isAdded() || getView() == null) {
            return;
        }
        triageInFlight = false;
        cancelTimeout();
        android.util.Log.e("AI_DEBUG", "Could not prepare AI request: "
                + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()), error);
        status.setText(R.string.ai_service_error);
        showVerificationFallback();
    }

    /**
     * The proxy returns 200 with whatever it managed to extract; empty fields
     * are its signal for media it could not read. Distinguish those so the
     * user gets a retake prompt instead of a silent manual form.
     */
    private void handleAiResult(@NonNull AiDetectionResult result) {
        boolean doorSignReadable = result.locationId != null && !result.locationId.trim().isEmpty();
        boolean faultVisible = result.category != null && !result.category.trim().isEmpty();
        if (!doorSignReadable && !faultVisible) {
            // Both unreadable: ask about the photo first (it drives the location).
            showMediaQualityDialog(true);
            return;
        }
        if (!doorSignReadable) {
            showMediaQualityDialog(true);
            return;
        }
        if (!faultVisible) {
            showMediaQualityDialog(false);
            return;
        }
        continueAfterDuplicateCheck();
    }

    /** Retake-or-continue prompt naming the offending capture (photo vs video). */
    private void showMediaQualityDialog(boolean photo) {
        if (!isAdded()) return;
        cancelTimeout();
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(photo ? R.string.ai_door_sign_missing_title : R.string.ai_video_unclear_title)
                .setMessage(photo ? R.string.ai_door_sign_missing_message : R.string.ai_video_unclear_message)
                .setNegativeButton(photo ? R.string.ai_retake_photo : R.string.ai_retake_video,
                        (dialog, which) -> ((ReportingActivity) requireActivity()).show(
                                photo ? new DoorSignCameraFragment() : new FaultVideoCameraFragment(), false))
                .setPositiveButton(R.string.ai_continue_manually,
                        (dialog, which) -> {
                            if (photo) {
                                // No parsed location: prompt for exact location so the
                                // duplicate ("Me too") check still runs.
                                promptExactLocation();
                            } else {
                                showVerificationForm();
                            }
                        })
                .setCancelable(false)
                .show();
    }

    /**
     * GPS gives coordinates, never floor-level precision, so when the AI could
     * not read the door sign the user keys in building + floor/room. The result
     * feeds the same duplicate check the parsed locationId would have.
     */
    private void promptExactLocation() {
        if (!isAdded()) return;
        View dialogView = getLayoutInflater().inflate(
                R.layout.m1_dialog_confirm_location, null, false);
        TextInputEditText etBuilding = dialogView.findViewById(R.id.et_confirm_building);
        TextInputEditText etFloor = dialogView.findViewById(R.id.et_confirm_floor);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.m1_confirm_location_title)
                .setMessage(R.string.m1_confirm_location_message)
                .setView(dialogView)
                .setPositiveButton(R.string.continue_label, (dialog, which) -> {
                    String building = etBuilding.getText().toString().trim();
                    String floor = etFloor.getText().toString().trim();
                    if (building.isEmpty() || floor.isEmpty()) {
                        Toast.makeText(requireContext(), R.string.m1_location_required,
                                Toast.LENGTH_LONG).show();
                        showVerificationForm();
                        return;
                    }
                    ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
                    flow.setBuilding(building);
                    flow.setRoom(floor);
                    // Derived id, same scheme as the submit path uses for manual reports.
                    flow.setLocationId(LocationKeys.forBuildingAndRoom(building, floor));
                    continueAfterDuplicateCheck();
                })
                .setNegativeButton(R.string.cancel, (dialog, which) -> showVerificationForm())
                .setCancelable(false)
                .show();
    }

    private void showVerificationFallback() {
        if (!isAdded()) return;
        Toast.makeText(requireContext(), R.string.ai_service_error, Toast.LENGTH_LONG).show();
        ((ReportingActivity) requireActivity()).show(new VerificationFormFragment(), false);
    }

    /**
     * NAVIGATION.md §4: after AI triage, check module 2 for an open ticket at the
     * detected location — show the duplicate sheet if one exists, otherwise go
     * straight to the verification form.
     */
    private void continueAfterDuplicateCheck() {
        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
        if (flow.getLocationId() == null || flow.getLocationId().trim().isEmpty()) {
            showVerificationForm();
            return;
        }
        // Module 2 keys tickets by building + room, so look up with the same key rather
        // than the AI's own locationId format (they would never match).
        String locationId = LocationKeys.forBuildingAndRoom(flow.getBuilding(), flow.getRoom());
        TicketRepositoryProvider.get().getActiveTicketsAtLocation(locationId,
                new TicketRepository.Callback<java.util.List<Ticket>>() {
                    @Override public void onSuccess(java.util.List<Ticket> tickets) {
                        if (!isAdded()) return;
                        if (tickets != null && !tickets.isEmpty()) {
                            showDuplicateSheet(tickets.get(0));
                        } else {
                            showVerificationForm();
                        }
                    }
                    @Override public void onError(Exception error) {
                        // The queue is best-effort: never trap the user in the flow.
                        android.util.Log.e("AquaTriage-M1", "Duplicate check failed.", error);
                        if (isAdded()) showVerificationForm();
                    }
                });
    }

    private void showDuplicateSheet(Ticket ticket) {
        String userId = FirebaseSession.currentUid();
        if (userId == null) {
            userId = "anonymous-reporter";
        }
        androidx.fragment.app.FragmentManager fm = getParentFragmentManager();
        // Same-lifecycle listener registration: the sheet reports on the activity FM.
        // Guarded by tag so a repeated AI result never stacks two listeners.
        if (fm.findFragmentByTag(DuplicateCheckBottomSheet.TAG) == null) {
            fm.setFragmentResultListener(DuplicateCheckBottomSheet.RESULT_KEY, this,
                    (requestKey, result) -> handleDuplicateResult(result));
        }
        DuplicateCheckBottomSheet.newInstance(ticket.getId(), userId)
                .show(fm, DuplicateCheckBottomSheet.TAG);
    }

    private void handleDuplicateResult(Bundle result) {
        if (!isAdded()) return;
        String action = result.getString(DuplicateCheckBottomSheet.RESULT_ACTION);
        if (DuplicateCheckBottomSheet.ACTION_ME_TOO.equals(action)) {
            // Upvote recorded: the temporary media is no longer needed.
            deleteTemporaryMedia();
            String outcome = result.getString(DuplicateCheckBottomSheet.RESULT_OUTCOME, "");
            ((ReportingActivity) requireActivity())
                    .show(SubmissionSuccessFragment.createUpvoteRecorded(outcome), false);
        } else {
            // Different issue (or anything unexpected): continue as a new ticket.
            showVerificationForm();
        }
    }

    private void deleteTemporaryMedia() {
        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
        deleteFile(flow.getPhotoUri());
        deleteFile(flow.getVideoUri());
    }

    private void deleteFile(Uri uri) {
        if (uri != null && "file".equals(uri.getScheme())) {
            File file = new File(uri.getPath());
            if (file.isFile() && !file.delete()) {
                android.util.Log.w("AquaTriage-M1", "Could not delete temporary media: " + file);
            }
        }
    }

    private void showVerificationForm() {
        ((ReportingActivity) requireActivity()).show(new VerificationFormFragment(), false);
    }

    private String imageMimeType(Uri uri) {
        String type = uri == null ? null : requireContext().getContentResolver().getType(uri);
        if (type == null || type.trim().isEmpty()) {
            String path = uri == null ? "" : uri.getLastPathSegment();
            String lower = path == null ? "" : path.toLowerCase(java.util.Locale.ROOT);
            if (lower.endsWith(".png")) type = "image/png";
            else if (lower.endsWith(".webp")) type = "image/webp";
            else type = "image/jpeg";
        }
        if (!"image/jpeg".equalsIgnoreCase(type) && !"image/png".equalsIgnoreCase(type)
                && !"image/webp".equalsIgnoreCase(type)) {
            android.util.Log.w("AI_DEBUG", "Unsupported image MIME type " + type + "; using image/jpeg.");
            return "image/jpeg";
        }
        return type.toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Downscales and re-compresses the camera photo before upload: a 3-8 MB
     * original becomes a ~300 KB JPEG, cutting the mobile-data upload — the
     * dominant wait before the AI even starts — by several times. Door-sign
     * text stays legible at 1280 px on the long edge. Falls back to the
     * original file if decoding or compression fails.
     */
    private File compressedPhoto(File original, File cacheDir) {
        try {
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(original.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return original;
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) {
                sample *= 2;
            }
            android.graphics.BitmapFactory.Options decode = new android.graphics.BitmapFactory.Options();
            decode.inSampleSize = sample;
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeFile(
                    original.getAbsolutePath(), decode);
            if (bitmap == null) {
                return original;
            }
            File scaled = File.createTempFile("triage_photo", ".jpg",
                    cacheDir);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(scaled)) {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out);
            }
            bitmap.recycle();
            return scaled;
        } catch (Exception error) {
            android.util.Log.w("AI_DEBUG", "Photo compression failed; uploading original.", error);
            return original;
        }
    }

    private MultipartBody.Part part(String name, File file, String type) {        RequestBody body = RequestBody.create(file, MediaType.parse(type));
        String filename = file.getName();
        String extension = "image/png".equals(type) ? ".png"
                : "image/webp".equals(type) ? ".webp"
                : "video/mp4".equals(type) ? ".mp4" : ".jpg";
        int extensionStart = filename.lastIndexOf('.');
        String stem = extensionStart > 0 ? filename.substring(0, extensionStart) : filename;
        return MultipartBody.Part.createFormData(name, stem + extension, body);
    }
    private RequestBody text(String value) { return RequestBody.create(value, MediaType.parse("text/plain")); }

    private void beginTimeout() {
        cancelTimeout();
        timeout = () -> {
            status.setText(R.string.ai_timeout);
            fallback.setVisibility(View.VISIBLE);
        };
        // Give the 60-second HTTP deadline time to report its failure first.
        handler.postDelayed(timeout, 65_000);
    }
    private void cancelTimeout() { if (timeout != null) handler.removeCallbacks(timeout); }
    private void savePending() {
        if (!isAdded() || getContext() == null || getActivity() == null || offlineSaveRequested) return;
        offlineSaveRequested = true;
        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
        AiDetectionResult ai = flow.getResult();
        String faculty = nonEmpty(flow.getFaculty(), "Unknown faculty");
        String building = nonEmpty(flow.getBuilding(), "Unknown building");
        String room = nonEmpty(flow.getRoom(), "Location pending review");
        String category = nonEmpty(flow.getCategory(), "Unclassified fault");
        String flowClass = nonEmpty(flow.getFlowClass(), "Unknown flow");
        String department = nonEmpty(flow.getDepartment(), "Unassigned");
        String description = nonEmpty(flow.getDescription(),
                "Saved before AI analysis completed; review the attached media.");
        String locationLabel = nonEmpty(flow.getLocationId(),
                faculty + " • " + building + " • " + room);
        double litresPerDay = ai == null ? 0d : Math.max(0d, ai.estimatedLitresPerDay);
        double latitude = flow.getLocation() == null ? 0d : flow.getLocation().getLatitude();
        double longitude = flow.getLocation() == null ? 0d : flow.getLocation().getLongitude();
        Context appContext = getContext().getApplicationContext();
        CaseTrackingRepository repository = CaseTrackingRepository.getInstance(appContext);
        repository.saveReportOffline(
                repository.getCurrentUserUid(), locationLabel, faculty, building, room,
                category, flowClass, litresPerDay, department, description,
                path(flow.getPhotoUri()), path(flow.getVideoUri()), latitude, longitude,
                new CaseTrackingRepository.SaveOfflineCallback() {
                    @Override public void onSaved(long localId) {
                        if (!isAdded() || getContext() == null) return;
                        if (status != null) status.setText(R.string.saved_pending_sync);
                        Toast.makeText(getContext(), R.string.saved_pending_sync, Toast.LENGTH_LONG).show();
                    }

                    @Override public void onError(@NonNull Exception error) {
                        offlineSaveRequested = false;
                        android.util.Log.e("AquaTriage-M1", "Could not queue the report for shared offline sync.", error);
                        if (!isAdded() || getContext() == null) return;
                        if (status != null) status.setText(R.string.ai_service_error);
                        Toast.makeText(getContext(), R.string.ai_service_error, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private static String nonEmpty(@Nullable String value, @NonNull String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
    private String path(Uri uri) { return uri == null ? "" : uri.getPath(); }

    @Override public void onDestroyView() {
        viewGeneration++;
        cancelTimeout();
        handler.removeCallbacksAndMessages(null);
        if (call != null && !call.isCanceled()) call.cancel();
        call = null;
        triageInFlight = false;
        status = null;
        fallback = null;
        super.onDestroyView();
    }

}
