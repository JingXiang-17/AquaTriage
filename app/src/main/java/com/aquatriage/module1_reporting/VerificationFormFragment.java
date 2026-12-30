package com.aquatriage.module1_reporting;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;
import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.aquatriage.module2_priority.Department;
import com.aquatriage.module2_priority.InMemoryTicketRepository;
import com.aquatriage.module2_priority.Ticket;
import com.aquatriage.module2_priority.TicketRepositoryProvider;
import com.aquatriage.module2_priority.TicketStatus;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class VerificationFormFragment extends Fragment {
    private ReportFlowViewModel flow;
    public VerificationFormFragment() { super(R.layout.fragment_verification_form); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        flow = ((ReportingActivity) requireActivity()).flow();
        bind(view, R.id.faculty_input, flow.getFaculty());
        bind(view, R.id.building_input, flow.getBuilding());
        bind(view, R.id.room_input, flow.getRoom());
        bind(view, R.id.category_input, flow.getCategory());
        bind(view, R.id.flow_input, flow.getFlowClass());
        bind(view, R.id.department_input, flow.getDepartment());
        bind(view, R.id.description_input, flow.getDescription());

        dropdown(view, R.id.category_input, R.array.fault_categories);
        dropdown(view, R.id.flow_input, R.array.flow_classes);
        dropdown(view, R.id.department_input, R.array.receiving_departments);

        TextView waterLoss = view.findViewById(R.id.water_loss_value);
        Chip locationChip = view.findViewById(R.id.location_ai_chip);
        Chip faultChip = view.findViewById(R.id.fault_ai_chip);
        Chip departmentChip = view.findViewById(R.id.department_ai_chip);
        AiDetectionResult result = flow.getResult();
        if (result != null) {
            waterLoss.setText(result.leaking ? getString(R.string.litres_per_day, result.estimatedLitresPerDay)
                    : getString(R.string.zero_water_loss));
            if (!result.leaking) view.<TextView>findViewById(R.id.water_loss_note).setVisibility(View.VISIBLE);
        } else {
            waterLoss.setText(getString(R.string.estimate_pending));
            locationChip.setVisibility(View.GONE); faultChip.setVisibility(View.GONE); departmentChip.setVisibility(View.GONE);
        }
        trackEdits(view.findViewById(R.id.location_card), locationChip,
                R.id.faculty_input, R.id.building_input, R.id.room_input);
        trackEdits(view.findViewById(R.id.fault_card), faultChip, R.id.category_input, R.id.flow_input);
        trackEdits(view.findViewById(R.id.department_card), departmentChip, R.id.department_input);

        TextView photo = view.findViewById(R.id.photo_attachment);
        TextView video = view.findViewById(R.id.video_attachment);
        photo.setText(flow.getPhotoUri() == null ? getString(R.string.no_photo) : flow.getPhotoUri().getLastPathSegment());
        video.setText(flow.getVideoUri() == null ? getString(R.string.no_video) : flow.getVideoUri().getLastPathSegment());
        view.<MaterialButton>findViewById(R.id.retake_photo_button).setOnClickListener(v -> ((ReportingActivity) requireActivity()).show(new DoorSignCameraFragment(), false));
        view.<MaterialButton>findViewById(R.id.retake_video_button).setOnClickListener(v -> ((ReportingActivity) requireActivity()).show(new FaultVideoCameraFragment(), false));
        view.<MaterialButton>findViewById(R.id.submit_report_button).setOnClickListener(v -> submit());
    }

    private void bind(View root, int id, String value) {
        TextInputLayout wrapper = root.findViewById(id);
        if (wrapper != null && wrapper.getEditText() != null && value != null) wrapper.getEditText().setText(value);
    }
    private void dropdown(View root, int id, int values) {
        TextInputLayout wrapper = root.findViewById(id);
        if (wrapper != null && wrapper.getEditText() instanceof MaterialAutoCompleteTextView) {
            MaterialAutoCompleteTextView input = (MaterialAutoCompleteTextView) wrapper.getEditText();
            input.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line,
                    getResources().getStringArray(values)));
            input.setThreshold(1); // filter from the first letter typed
            input.setOnClickListener(v -> input.showDropDown());
            input.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) input.showDropDown(); });
        }
    }
    private void trackEdits(View card, Chip chip, int... fields) {
        for (int id : fields) {
            TextInputLayout wrapper = card == null ? null : card.findViewById(id);
            if (wrapper != null && wrapper.getEditText() != null) wrapper.getEditText().addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { chip.setVisibility(View.GONE); }
                @Override public void afterTextChanged(Editable s) { }
            });
        }
    }

    private String value(View root, int id) {
        TextInputLayout wrapper = root.findViewById(id);
        return wrapper == null || wrapper.getEditText() == null || wrapper.getEditText().getText() == null
                ? "" : wrapper.getEditText().getText().toString().trim();
    }

    private boolean validateRequiredFields(View root) {
        int[] requiredInputs = {
                R.id.faculty_input, R.id.building_input, R.id.room_input, R.id.category_input,
                R.id.department_input
        };
        TextInputLayout firstInvalid = null;
        for (int id : requiredInputs) {
            TextInputLayout input = root.findViewById(id);
            boolean valid = input != null && input.getEditText() != null
                    && input.getEditText().getText() != null
                    && !input.getEditText().getText().toString().trim().isEmpty();
            if (input != null) input.setError(valid ? null : getString(R.string.report_required_field));
            if (!valid && firstInvalid == null) firstInvalid = input;
        }
        if (firstInvalid != null) {
            if (firstInvalid.getEditText() != null) firstInvalid.getEditText().requestFocus();
            return false;
        }
        return true;
    }

    private void submit() {
        View root = getView();
        if (root == null || !validateRequiredFields(root)) return;
        flow.setFaculty(value(root, R.id.faculty_input));
        flow.setBuilding(value(root, R.id.building_input));
        flow.setRoom(value(root, R.id.room_input));
        flow.setCategory(value(root, R.id.category_input));
        flow.setFlowClass(value(root, R.id.flow_input));
        flow.setDepartment(value(root, R.id.department_input));
        flow.setDescription(value(root, R.id.description_input));
        MaterialButton submit = root.findViewById(R.id.submit_report_button);
        setSubmitBusy(submit,
                root.findViewById(R.id.submit_spinner), true);
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            String reportId = UUID.randomUUID().toString();
            beginUpload(reportId, auth, submit);
        } catch (Exception error) { fail(submit, error); }
    }

    /**
     * Busy state for the submit button: spinner overlay inside the button area,
     * faded button, taps disabled — a clear "wait, don't tap again" signal.
     */
    private void setSubmitBusy(MaterialButton submit, android.widget.ProgressBar spinner,
                               boolean busy) {
        submit.setEnabled(!busy);
        submit.setAlpha(busy ? 0.5f : 1f);
        if (spinner != null) {
            spinner.setVisibility(busy ? View.VISIBLE : View.GONE);
        }
    }

    private void beginUpload(String reportId, FirebaseAuth auth, MaterialButton submit) {
        com.google.firebase.auth.FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            android.util.Log.e("UPLOAD_DEBUG", "Upload stopped: Firebase user is null; reportId=" + reportId);
            resetSubmitButton(submit);
            Toast.makeText(requireContext(), R.string.report_login_required, Toast.LENGTH_LONG).show();
            return;
        }
        String uid = user.getUid();
        submit.setText(R.string.submit_stage_uploading);
        android.util.Log.i("AquaTriage-M1", "Submit stage: uploading media to Firebase Storage");
        try {
            Uri photo = flow.getPhotoUri(), video = flow.getVideoUri();
            FirebaseStorage storage = FirebaseStorage.getInstance("gs://aquatriage.firebasestorage.app");
            com.google.firebase.storage.StorageReference ref = storage.getReference().child("reports/" + reportId);
            String photoPath = photo == null ? null : "reports/" + reportId + "/door-sign" + mediaExtension(photo);
            String videoPath = video == null ? null : "reports/" + reportId + "/fault-video.mp4";
            com.google.android.gms.tasks.Task<?> photoTask = photo == null ? Tasks.forResult(null)
                    : ref.child("door-sign" + mediaExtension(photo)).putFile(photo)
                            .addOnFailureListener(error -> logStorageFailure(photoPath, uid, error));
            com.google.android.gms.tasks.Task<?> videoTask = video == null ? Tasks.forResult(null)
                    : ref.child("fault-video.mp4").putFile(video)
                            .addOnFailureListener(error -> logStorageFailure(videoPath, uid, error));
            Tasks.whenAllSuccess(photoTask, videoTask)
                    .addOnSuccessListener(ignored -> writeReport(reportId, auth, submit))
                    .addOnFailureListener(error -> fail(submit, error));
        } catch (Exception error) {
            fail(submit, error);
        }
    }

    private void writeReport(String reportId, FirebaseAuth auth, MaterialButton submit) {
        submit.setText(R.string.submit_stage_saving);
        android.util.Log.i("AquaTriage-M1", "Submit stage: writing report to Firestore");
        com.google.firebase.auth.FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            fail(submit, new IllegalStateException("Sign-in expired. Please try submitting again."));
            return;
        }
        String reporterUid = user.getUid();
        com.aquatriage.General_Module.auth.FirestoreRoleStore.readCurrentProfile(
                new com.aquatriage.General_Module.auth.FirestoreRoleStore.ProfileCallback() {
                    @Override public void onSuccess(@NonNull String role, @Nullable String department) {
                        persistReportWithRole(reportId, reporterUid, normalizeRole(role), submit);
                    }

                    @Override public void onFailure(@NonNull Exception error) {
                        android.util.Log.w("AquaTriage-M1",
                                "Could not read the signed-in user's Firestore role; using student fallback.", error);
                        persistReportWithRole(reportId, reporterUid, "student", submit);
                    }
                });
    }

    private void persistReportWithRole(String reportId, String reporterUid, String role,
                                       MaterialButton submit) {
        Map<String, Object> report = new HashMap<>();
        report.put("reportId", reportId);
        report.put("reporterId", reporterUid);
        // Module 3's model and My Reports query key on these two fields.
        report.put("reporterUid", reporterUid);
        // Display name for the Case Tracking screen ("reported by ...").
        com.aquatriage.General_Module.model.User appUser =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        report.put("reporterName", appUser == null || appUser.getFullName().trim().isEmpty()
                ? "Anonymous" : appUser.getFullName().trim());
        report.put("subscriberUids", java.util.Collections.singletonList(reporterUid));
        report.put("role", role);
        report.put("faculty", flow.getFaculty());
        report.put("building", flow.getBuilding());
        report.put("room", flow.getRoom());
        report.put("category", flow.getCategory());
        report.put("flowClass", flow.getFlowClass());
        report.put("estimatedLitresPerDay", flow.getResult() == null ? 0d : flow.getResult().estimatedLitresPerDay);
        report.put("receivingDepartment", flow.getDepartment());
        report.put("description", flow.getDescription());
        report.put("latitude", flow.getLocation() == null ? null : flow.getLocation().getLatitude());
        report.put("longitude", flow.getLocation() == null ? null : flow.getLocation().getLongitude());
        if (flow.getPhotoUri() != null) {
            report.put("photoStoragePath", "reports/" + reportId + "/door-sign" + mediaExtension(flow.getPhotoUri()));
        }
        if (flow.getVideoUri() != null) {
            report.put("videoStoragePath", "reports/" + reportId + "/fault-video.mp4");
        }
        report.put("status", "Pending");
        report.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection("reports").document(reportId).set(report)
                .addOnSuccessListener(unused -> {
                    createQueueTicket(reportId, reporterUid);
                    deleteTemporaryMedia();
                    if (isAdded() && getActivity() instanceof ReportingActivity) {
                        ((ReportingActivity) getActivity()).show(SubmissionSuccessFragment.create(reportId), false);
                    }
                }).addOnFailureListener(error -> fail(submit, error));
    }

    private String normalizeRole(@Nullable String role) {
        String normalized = role == null ? "" : role.trim().toLowerCase(java.util.Locale.ROOT);
        return "student".equals(normalized) || "staff".equals(normalized) || "admin".equals(normalized)
                ? normalized : "student";
    }

    /**
     * Bridges the submitted report into module 2's admin queue (in-memory ticket
     * carrying the Firestore reportId). Best-effort: a queue failure must never
     * block or fail the successful report submission.
     */
    private void createQueueTicket(String reportId, String reporterUid) {
        try {
            String locationId = flow.getLocationId();
            if (locationId == null || locationId.trim().isEmpty()) {
                // No AI-detected location id (manual path): derive a stable one from the form.
                locationId = (flow.getBuilding() + "-" + flow.getRoom()).trim().toUpperCase()
                        .replaceAll("\\s+", "-");
            }
            if (locationId.isEmpty()) {
                return;
            }
            double litres = flow.getResult() == null ? 0d : flow.getResult().estimatedLitresPerDay;
            String locationLabel = (flow.getBuilding() + (flow.getRoom().isEmpty() ? "" : " · " + flow.getRoom())).trim();
            if (locationLabel.isEmpty()) {
                locationLabel = locationId;
            }
            Ticket ticket = new Ticket(
                    "T-" + reportId.substring(0, Math.min(8, reportId.length())).toUpperCase(),
                    locationId, locationLabel,
                    flow.getCategory().isEmpty() ? "Water leak" : flow.getCategory(),
                    (int) Math.max(0, Math.round(litres)),
                    departmentOf(flow.getDepartment()),
                    TicketStatus.PENDING,
                    reporterUid,
                    System.currentTimeMillis(),
                    null,
                    reportId);
            InMemoryTicketRepository queueRepository = (InMemoryTicketRepository) TicketRepositoryProvider.get();
            queueRepository.save(ticket);
        } catch (Exception error) {
            android.util.Log.w("AquaTriage-M1", "Queue ticket could not be created.", error);
        }
    }

    private static Department departmentOf(String receivingDepartment) {
        if (receivingDepartment == null) return Department.JPPHB;
        String normalized = receivingDepartment.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        for (Department department : Department.values()) {
            if (normalized.contains(department.name())) {
                return department;
            }
        }
        return Department.JPPHB;
    }

    private String mediaExtension(Uri uri) {
        String path = uri == null ? null : uri.getLastPathSegment();
        String lower = path == null ? "" : path.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".png")) return ".png";
        if (lower.endsWith(".webp")) return ".webp";
        if (lower.endsWith(".jpeg")) return ".jpeg";
        return ".jpg";
    }

    private void logStorageFailure(String storagePath, String uid, Exception error) {
        com.google.firebase.storage.StorageException storageError = null;
        Throwable cause = error;
        while (cause != null) {
            if (cause instanceof com.google.firebase.storage.StorageException) {
                storageError = (com.google.firebase.storage.StorageException) cause;
                break;
            }
            cause = cause.getCause();
        }
        int httpCode = storageError == null ? -1 : storageError.getHttpResultCode();
        android.util.Log.e("UPLOAD_DEBUG", "Storage upload failed: path=" + storagePath
                + ", uid=" + uid + ", httpResultCode=" + httpCode, error);
    }

    private void deleteTemporaryMedia() {
        delete(flow.getPhotoUri()); delete(flow.getVideoUri());
    }
    private void delete(Uri uri) { if (uri != null && "file".equals(uri.getScheme())) new File(uri.getPath()).delete(); }
    private void fail(MaterialButton button, Exception error) {
        android.util.Log.e("AquaTriage-M1", "Submit failed at the current stage.", error);
        resetSubmitButton(button);
        android.content.Context context = getContext();
        if (!isAdded() || context == null) return;
        String details = error == null || error.getMessage() == null ? "" : error.getMessage();
        Toast.makeText(context, context.getString(R.string.submit_failed, details), Toast.LENGTH_LONG).show();
    }

    /** Restores the submit button after a failed attempt (spinner off, full opacity). */
    private void resetSubmitButton(MaterialButton button) {
        android.view.View root = getView();
        android.widget.ProgressBar spinner = root == null
                ? null : root.findViewById(R.id.submit_spinner);
        setSubmitBusy(button, spinner, false);
        button.setText(R.string.submit_report);
    }
}
