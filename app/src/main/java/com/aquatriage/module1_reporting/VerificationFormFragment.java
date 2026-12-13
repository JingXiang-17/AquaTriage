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

    private void submit() {
        flow.setFaculty(value(requireView(), R.id.faculty_input));
        flow.setBuilding(value(requireView(), R.id.building_input));
        flow.setRoom(value(requireView(), R.id.room_input));
        flow.setCategory(value(requireView(), R.id.category_input));
        flow.setFlowClass(value(requireView(), R.id.flow_input));
        flow.setDepartment(value(requireView(), R.id.department_input));
        flow.setDescription(value(requireView(), R.id.description_input));
        MaterialButton submit = requireView().findViewById(R.id.submit_report_button);
        submit.setEnabled(false);
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            if (auth.getCurrentUser() == null) throw new IllegalStateException("Sign in before submitting this report.");
            String reportId = UUID.randomUUID().toString();
            Uri photo = flow.getPhotoUri(), video = flow.getVideoUri();
            FirebaseStorage storage = FirebaseStorage.getInstance();
            com.google.firebase.storage.StorageReference ref = storage.getReference().child("reports/" + reportId);
            com.google.android.gms.tasks.Task<?> photoTask = photo == null ? Tasks.forResult(null)
                    : ref.child("door-sign.jpg").putFile(photo);
            com.google.android.gms.tasks.Task<?> videoTask = video == null ? Tasks.forResult(null)
                    : ref.child("fault-video.mp4").putFile(video);
            Tasks.whenAllSuccess(photoTask, videoTask).addOnSuccessListener(ignored -> writeReport(reportId, auth, submit))
                    .addOnFailureListener(error -> fail(submit, error));
        } catch (Exception error) { fail(submit, error); }
    }

    private void writeReport(String reportId, FirebaseAuth auth, MaterialButton submit) {
        Map<String, Object> report = new HashMap<>();
        report.put("reportId", reportId);
        report.put("reporterId", auth.getCurrentUser().getUid());
        report.put("role", "student");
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
        report.put("photoStoragePath", "reports/" + reportId + "/door-sign.jpg");
        report.put("videoStoragePath", "reports/" + reportId + "/fault-video.mp4");
        report.put("status", "Pending");
        report.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection("reports").document(reportId).set(report)
                .addOnSuccessListener(unused -> {
                    deleteTemporaryMedia();
                    ((ReportingActivity) requireActivity()).show(SubmissionSuccessFragment.create(reportId), false);
                }).addOnFailureListener(error -> fail(submit, error));
    }

    private void deleteTemporaryMedia() {
        delete(flow.getPhotoUri()); delete(flow.getVideoUri());
    }
    private void delete(Uri uri) { if (uri != null && "file".equals(uri.getScheme())) new File(uri.getPath()).delete(); }
    private void fail(MaterialButton button, Exception error) {
        button.setEnabled(true);
        Toast.makeText(requireContext(), getString(R.string.submit_failed, error.getMessage() == null ? "" : error.getMessage()), Toast.LENGTH_LONG).show();
    }
}
