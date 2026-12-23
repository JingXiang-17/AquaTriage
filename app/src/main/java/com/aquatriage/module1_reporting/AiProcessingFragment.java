package com.aquatriage.module1_reporting;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.room.Dao;
import androidx.room.Database;
import androidx.room.Entity;
import androidx.room.Insert;
import androidx.room.PrimaryKey;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.aquatriage.General_Module.auth.FirebaseSession;
import com.aquatriage.R;
import com.aquatriage.module2_priority.DuplicateCheckBottomSheet;
import com.aquatriage.module2_priority.Ticket;
import com.aquatriage.module2_priority.TicketRepository;
import com.aquatriage.module2_priority.TicketRepositoryProvider;
import com.google.android.material.button.MaterialButton;

import java.io.File;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AiProcessingFragment extends Fragment {
    private static final java.util.concurrent.ExecutorService PENDING_DB_EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private static volatile PendingDb pendingDb;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Call<AiDetectionResult> call;
    private boolean triageInFlight;
    private Runnable timeout;
    private TextView status;
    private View fallback;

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
        view.<MaterialButton>findViewById(R.id.save_later_button).setOnClickListener(v -> {
            savePending();
            status.setText(R.string.saved_pending_sync);
        });
        if (!online()) {
            savePending();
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
        try {
        MultipartBody.Part photoPart = part("doorSign", photo, "image/jpeg");
        MultipartBody.Part videoPart = part("faultVideo", video, "video/mp4");
        double lat = flow.getLocation() == null ? 0 : flow.getLocation().getLatitude();
        double lng = flow.getLocation() == null ? 0 : flow.getLocation().getLongitude();
        call = AiApiService.create(requireContext()).triage(photoPart, videoPart, text(String.valueOf(lat)), text(String.valueOf(lng)));
        triageInFlight = true;
        call.enqueue(new Callback<AiDetectionResult>() {
            @Override public void onResponse(@NonNull Call<AiDetectionResult> c, @NonNull Response<AiDetectionResult> response) {
                cancelTimeout();
                triageInFlight = false;
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    AiDetectionResult result = response.body();
                    result.applyOperationalFaultDefault();
                    flow.setResult(result);
                    flow.setFaculty(result.faculty == null ? "" : result.faculty);
                    flow.setBuilding(result.building == null ? "" : result.building);
                    flow.setRoom(result.room == null ? "" : result.room);
                    flow.setCategory(result.category == null ? "" : result.category);
                    flow.setFlowClass(result.flowClass == null ? "" : result.flowClass);
                    flow.setDepartment(result.receivingDepartment == null ? "" : result.receivingDepartment);
                    flow.setDescription(result.description == null ? "" : result.description);
                    flow.setLocationId(result.locationId);
                    continueAfterDuplicateCheck();
                } else {
                    android.util.Log.e("AquaTriage-M1", "AI proxy returned HTTP " + response.code());
                    showVerificationFallback();
                }
            }
            @Override public void onFailure(@NonNull Call<AiDetectionResult> c, @NonNull Throwable error) {
                cancelTimeout();
                triageInFlight = false;
                android.util.Log.e("AquaTriage-M1", "AI proxy request failed.", error);
                if (isAdded() && !c.isCanceled()) showVerificationFallback();
            }
        });
        } catch (Exception error) {
            triageInFlight = false;
            cancelTimeout();
            android.util.Log.e("AquaTriage-M1", "Could not prepare the AI proxy request.", error);
            showVerificationFallback();
        }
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
        String locationId = flow.getLocationId();
        if (locationId == null || locationId.trim().isEmpty()) {
            showVerificationForm();
            return;
        }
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

    private MultipartBody.Part part(String name, File file, String type) {
        RequestBody body = RequestBody.create(file, MediaType.parse(type));
        return MultipartBody.Part.createFormData(name, file.getName(), body);
    }
    private RequestBody text(String value) { return RequestBody.create(value, MediaType.parse("text/plain")); }

    private void beginTimeout() {
        cancelTimeout();
        timeout = () -> {
            status.setText(R.string.ai_timeout);
            fallback.setVisibility(View.VISIBLE);
        };
        handler.postDelayed(timeout, 8_000);
    }
    private void cancelTimeout() { if (timeout != null) handler.removeCallbacks(timeout); }
    private void savePending() {
        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
        PendingReport item = new PendingReport();
        item.photoPath = path(flow.getPhotoUri()); item.videoPath = path(flow.getVideoUri());
        item.latitude = flow.getLocation() == null ? 0 : flow.getLocation().getLatitude();
        item.longitude = flow.getLocation() == null ? 0 : flow.getLocation().getLongitude();
        PENDING_DB_EXECUTOR.execute(() -> {
            try {
                pendingDatabase(requireContext().getApplicationContext()).pendingDao().insert(item);
            } catch (RuntimeException error) {
                android.util.Log.e("AquaTriage-M1", "Could not save the pending report locally.", error);
            }
        });
    }
    private String path(Uri uri) { return uri == null ? "" : uri.getPath(); }

    @Override public void onDestroyView() {
        cancelTimeout();
        handler.removeCallbacksAndMessages(null);
        if (call != null && !call.isCanceled()) call.cancel();
        super.onDestroyView();
    }

    @Entity(tableName = "pending_module1_reports")
    public static class PendingReport {
        @PrimaryKey(autoGenerate = true) public int id;
        public String photoPath;
        public String videoPath;
        public double latitude;
        public double longitude;
    }
    @Dao public interface PendingDao { @Insert void insert(PendingReport report); }
    @Database(entities = {PendingReport.class}, version = 1, exportSchema = false)
    public abstract static class PendingDb extends RoomDatabase { public abstract PendingDao pendingDao(); }

    private static PendingDb pendingDatabase(Context context) {
        PendingDb result = pendingDb;
        if (result == null) {
            synchronized (AiProcessingFragment.class) {
                result = pendingDb;
                if (result == null) {
                    result = Room.databaseBuilder(context.getApplicationContext(),
                            PendingDb.class, "module1-pending-reports.db").build();
                    pendingDb = result;
                }
            }
        }
        return result;
    }
}
