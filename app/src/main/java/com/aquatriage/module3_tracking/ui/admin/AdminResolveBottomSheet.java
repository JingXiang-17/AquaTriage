package com.aquatriage.module3_tracking.ui.admin;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

/**
 * Admin modal bottom sheet enforcing mandatory "after" repair photo upload
 * before a defect ticket can be marked as Resolved.
 */
public class AdminResolveBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "AdminResolveBottomSheet";
    public static final String REQUEST_KEY_TICKET_RESOLVED = "aquatriage_ticket_resolved";
    public static final String KEY_REPORT_ID = "report_id";
    private static final String ARG_REPORT_ID = "arg_report_id";
    private static final String ARG_REPLACE_RESOLVED_PHOTO = "arg_replace_resolved_photo";

    public interface OnTicketResolvedListener {
        void onTicketResolved(@NonNull String reportId);
    }

    private String reportId;
    @Nullable
    private Uri selectedPhotoUri;
    @Nullable
    private Uri pendingCameraUri;
    private boolean isSubmitting = false;
    private boolean replacingResolvedPhoto = false;

    @Nullable
    private OnTicketResolvedListener resolvedListener;

    private CaseTrackingRepository repository;
    private View cardPreview;
    private ImageView ivPreview;
    private ImageButton btnClearPhoto;
    private TextView tvResolveTitle;
    private TextView tvResolveSubtitle;
    private TextView tvPhotoRequiredHint;
    private TextView tvResolveError;
    private MaterialButton btnTakePhoto;
    private MaterialButton btnChoosePhoto;
    private MaterialButton btnMarkAsResolved;
    private ProgressBar progressResolving;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    setSelectedPhoto(uri);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    setSelectedPhoto(pendingCameraUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    launchCameraCapture();
                } else {
                    showError(getString(R.string.admin_resolve_error_no_photo));
                }
            });

    @NonNull
    public static AdminResolveBottomSheet newInstance(@NonNull String reportId) {
        return newInstance(reportId, false);
    }

    @NonNull
    public static AdminResolveBottomSheet newInstance(
            @NonNull String reportId,
            boolean replacingResolvedPhoto
    ) {
        AdminResolveBottomSheet sheet = new AdminResolveBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_REPORT_ID, reportId);
        args.putBoolean(ARG_REPLACE_RESOLVED_PHOTO, replacingResolvedPhoto);
        sheet.setArguments(args);
        return sheet;
    }

    public void setOnTicketResolvedListener(@Nullable OnTicketResolvedListener listener) {
        this.resolvedListener = listener;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        reportId = getArguments() != null ? getArguments().getString(ARG_REPORT_ID) : null;
        replacingResolvedPhoto = getArguments() != null
                && getArguments().getBoolean(ARG_REPLACE_RESOLVED_PHOTO, false);
        repository = CaseTrackingRepository.getInstance(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.bottom_sheet_admin_resolve, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        cardPreview = view.findViewById(R.id.cardAfterPhotoPreview);
        ivPreview = view.findViewById(R.id.ivAfterPhotoPreview);
        btnClearPhoto = view.findViewById(R.id.btnClearAfterPhoto);
        tvResolveTitle = view.findViewById(R.id.tvResolveTitle);
        tvResolveSubtitle = view.findViewById(R.id.tvResolveSubtitle);
        tvPhotoRequiredHint = view.findViewById(R.id.tvPhotoRequiredHint);
        tvResolveError = view.findViewById(R.id.tvResolveError);
        btnTakePhoto = view.findViewById(R.id.btnTakeAfterPhoto);
        btnChoosePhoto = view.findViewById(R.id.btnChooseAfterPhoto);
        btnMarkAsResolved = view.findViewById(R.id.btnMarkAsResolved);
        progressResolving = view.findViewById(R.id.progressResolving);

        tvResolveTitle.setText(replacingResolvedPhoto
                ? R.string.admin_retake_photo_title : R.string.admin_resolve_title);
        tvResolveSubtitle.setText(replacingResolvedPhoto
                ? R.string.admin_retake_photo_subtitle : R.string.admin_resolve_subtitle);
        tvPhotoRequiredHint.setText(replacingResolvedPhoto
                ? R.string.admin_retake_photo_required_hint
                : R.string.admin_resolve_photo_required_hint);
        btnMarkAsResolved.setText(replacingResolvedPhoto
                ? R.string.btn_save_repair_photo : R.string.btn_mark_as_resolved);

        btnTakePhoto.setOnClickListener(v -> onTakePhotoClicked());
        btnChoosePhoto.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        btnClearPhoto.setOnClickListener(v -> clearSelectedPhoto());
        btnMarkAsResolved.setOnClickListener(v -> onMarkAsResolvedClicked());

        updateResolutionButtonState();
    }

    private void onTakePhotoClicked() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraCapture() {
        try {
            File dir = new File(requireContext().getCacheDir(), "after_repair");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Unable to create camera cache folder");
            }
            File photoFile = new File(dir, "after_" + UUID.randomUUID() + ".jpg");
            String authority = requireContext().getPackageName() + ".fileprovider";
            pendingCameraUri = FileProvider.getUriForFile(requireContext(), authority, photoFile);
            cameraLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            showError(e.getMessage() != null ? e.getMessage() : getString(R.string.error_generic_retry));
        }
    }

    private void setSelectedPhoto(@NonNull Uri uri) {
        selectedPhotoUri = uri;
        tvResolveError.setVisibility(View.GONE);
        cardPreview.setVisibility(View.VISIBLE);
        Glide.with(ivPreview)
                .load(uri)
                .centerCrop()
                .into(ivPreview);
        updateResolutionButtonState();
    }

    private void clearSelectedPhoto() {
        selectedPhotoUri = null;
        ivPreview.setImageDrawable(null);
        cardPreview.setVisibility(View.GONE);
        updateResolutionButtonState();
    }

    private void updateResolutionButtonState() {
        boolean hasPhoto = selectedPhotoUri != null;
        btnMarkAsResolved.setEnabled(hasPhoto && !isSubmitting);
        tvPhotoRequiredHint.setVisibility(hasPhoto ? View.GONE : View.VISIBLE);
    }

    private void onMarkAsResolvedClicked() {
        if (isSubmitting) {
            return;
        }
        if (selectedPhotoUri == null) {
            showError(getString(R.string.admin_resolve_error_no_photo));
            updateResolutionButtonState();
            return;
        }
        if (TextUtils.isEmpty(reportId)) {
            showError(getString(R.string.error_generic_retry));
            return;
        }

        Uri photoUri = selectedPhotoUri;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(replacingResolvedPhoto
                        ? R.string.admin_retake_photo_title : R.string.admin_action_confirm_title)
                .setMessage(replacingResolvedPhoto
                        ? getString(R.string.admin_retake_photo_confirm)
                        : getString(R.string.admin_action_confirm_message,
                                getString(R.string.priority_status_resolved)))
                .setNegativeButton(R.string.admin_action_cancel, null)
                .setPositiveButton(replacingResolvedPhoto
                        ? R.string.btn_save_repair_photo : R.string.admin_action_confirm, (dialog, which) ->
                        uploadAfterPhoto(photoUri))
                .show();
    }

    private void uploadAfterPhoto(@NonNull Uri photoUri) {
        setLoadingState(true);
        CaseTrackingRepository.OperationCallback callback =
                new CaseTrackingRepository.OperationCallback() {
                    @Override public void onSuccess() {
                        if (!isAdded() || getView() == null) return;
                        setLoadingState(false);
                        Bundle result = new Bundle();
                        result.putString(KEY_REPORT_ID, reportId);
                        getParentFragmentManager().setFragmentResult(REQUEST_KEY_TICKET_RESOLVED, result);
                        if (resolvedListener != null) resolvedListener.onTicketResolved(reportId);
                        dismissAllowingStateLoss();
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (!isAdded() || getView() == null) return;
                        setLoadingState(false);
                        showError(error.getMessage() != null
                                ? error.getMessage()
                                : getString(R.string.error_generic_retry));
                    }
                };
        if (replacingResolvedPhoto) {
            repository.replaceResolvedAfterRepairPhoto(reportId, photoUri, callback);
        } else {
            repository.uploadAfterPhotoAndResolveTicket(reportId, photoUri, callback);
        }
    }

    private void setLoadingState(boolean loading) {
        isSubmitting = loading;
        progressResolving.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnMarkAsResolved.setText(loading ? "" : getString(replacingResolvedPhoto
                ? R.string.btn_save_repair_photo : R.string.btn_mark_as_resolved));
        btnTakePhoto.setEnabled(!loading);
        btnChoosePhoto.setEnabled(!loading);
        btnClearPhoto.setEnabled(!loading);
        setCancelable(!loading);
        updateResolutionButtonState();
    }

    private void showError(@NonNull String message) {
        tvResolveError.setText(message);
        tvResolveError.setVisibility(View.VISIBLE);
    }
}
