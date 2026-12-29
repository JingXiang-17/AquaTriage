package com.aquatriage.module3_tracking.ui.tracking;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.storage.FirebaseStorage;
import com.aquatriage.R;
import com.aquatriage.General_Module.auth.FirestoreRoleStore;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.admin.AdminResolveBottomSheet;
import com.aquatriage.module3_tracking.ui.common.StatusChipHelper;

/**
 * Report Detail & Case Tracking Screen.
 * Shows live ticket status, 4-step progress timeline, full defect details,
 * admin after-repair photo, and closed-loop community verification ("Is it fixed?") (FR-6).
 */
public class ReportDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REPORT_ID = "extra_report_id";

    private String reportId;
    private CaseTrackingRepository repository;
    @Nullable
    private ListenerRegistration detailRegistration;
    @Nullable
    private DefectReport currentReport;
    private boolean verificationSubmitting = false;
    private boolean firestoreAdmin = false;
    private boolean profileResolved = false;
    private String adminDepartment = "";
    private boolean statusSubmitting = false;

    private ProgressBar progressLoading;
    private Chip chipDetailStatus;
    private View bannerReopened;

    private View[] stepNodes;
    private View[] stepTracks;
    private TextView[] stepLabels;

    private TextView tvDetailLocation;
    private TextView tvDetailFault;
    private TextView tvDetailWaterLoss;
    private TextView tvDetailDepartment;
    private TextView tvDetailDescription;
    private ImageView ivDoorSignPhoto;
    private MaterialButton btnWatchFaultVideo;
    private MaterialButton btnWithdrawReport;
    private MaterialButton btnApproveReport;
    private MaterialButton btnRejectReport;
    private MaterialButton btnClearRejected;

    private View sectionResolvedVerification;
    private View cardCommunityVerification;
    private ImageView ivAfterRepairPhoto;
    private ImageButton btnEditAfterRepairPhoto;
    private TextView tvNotFixedProgress;
    private TextView tvVerificationFeedback;
    private View layoutVerificationButtons;
    private MaterialButton btnYesFixed;
    private MaterialButton btnNotFixed;
    private MaterialButton btnAdminResolve;

    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull String reportId) {
        Intent intent = new Intent(context, ReportDetailActivity.class);
        intent.putExtra(EXTRA_REPORT_ID, reportId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        reportId = getIntent().getStringExtra(EXTRA_REPORT_ID);
        repository = CaseTrackingRepository.getInstance(this);

        bindViews();
        setupListeners();

        if (TextUtils.isEmpty(reportId)) {
            Snackbar.make(findViewById(android.R.id.content), R.string.error_generic_retry, Snackbar.LENGTH_LONG)
                    .show();
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        profileResolved = false;
        FirestoreRoleStore.readCurrentProfile(new FirestoreRoleStore.ProfileCallback() {
            @Override public void onSuccess(@NonNull String role, @Nullable String department) {
                if (isFinishing() || isDestroyed()) return;
                firestoreAdmin = "admin".equals(role);
                profileResolved = true;
                adminDepartment = department == null ? "" : department.trim();
                if (currentReport != null) renderReport(currentReport);
            }

            @Override public void onFailure(@NonNull Exception error) {
                if (isFinishing() || isDestroyed()) return;
                firestoreAdmin = false;
                profileResolved = true;
                if (currentReport != null) renderReport(currentReport);
            }
        });
        if (!TextUtils.isEmpty(reportId)) {
            progressLoading.setVisibility(View.VISIBLE);
            detailRegistration = repository.observeReportDetail(
                    reportId,
                    new CaseTrackingRepository.ReportDetailListener() {
                        @Override public void onReportUpdated(@Nullable DefectReport report) {
                            if (isFinishing() || isDestroyed()) return;
                            progressLoading.setVisibility(View.GONE);
                            if (report == null) {
                                Snackbar.make(findViewById(android.R.id.content),
                                        R.string.admin_missing_ticket, Snackbar.LENGTH_LONG).show();
                                finish();
                                return;
                            }
                            currentReport = report;
                            renderReport(report);
                        }

                        @Override public void onError(@NonNull Exception error) {
                            if (isFinishing() || isDestroyed()) return;
                            progressLoading.setVisibility(View.GONE);
                            Snackbar.make(findViewById(android.R.id.content),
                                    TextUtils.isEmpty(error.getMessage())
                                            ? getString(R.string.error_generic_retry) : error.getMessage(),
                                    Snackbar.LENGTH_LONG).show();
                        }
                    });
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (detailRegistration != null) {
            detailRegistration.remove();
            detailRegistration = null;
        }
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        progressLoading = findViewById(R.id.progressLoading);
        chipDetailStatus = findViewById(R.id.chipDetailStatus);
        bannerReopened = findViewById(R.id.bannerReopened);

        stepNodes = new View[]{
                findViewById(R.id.stepNode1),
                findViewById(R.id.stepNode2),
                findViewById(R.id.stepNode3),
                findViewById(R.id.stepNode4)
        };
        stepTracks = new View[]{
                findViewById(R.id.stepTrack1),
                findViewById(R.id.stepTrack2),
                findViewById(R.id.stepTrack3)
        };
        stepLabels = new TextView[]{
                findViewById(R.id.stepLabel1),
                findViewById(R.id.stepLabel2),
                findViewById(R.id.stepLabel3),
                findViewById(R.id.stepLabel4)
        };

        tvDetailLocation = findViewById(R.id.tvDetailLocation);
        tvDetailFault = findViewById(R.id.tvDetailFault);
        tvDetailWaterLoss = findViewById(R.id.tvDetailWaterLoss);
        tvDetailDepartment = findViewById(R.id.tvDetailDepartment);
        tvDetailDescription = findViewById(R.id.tvDetailDescription);
        ivDoorSignPhoto = findViewById(R.id.ivDoorSignPhoto);
        btnWatchFaultVideo = findViewById(R.id.btnWatchFaultVideo);
        btnWithdrawReport = findViewById(R.id.btnWithdrawReport);
        btnApproveReport = findViewById(R.id.btnApproveReport);
        btnRejectReport = findViewById(R.id.btnRejectReport);
        btnClearRejected = findViewById(R.id.btnClearRejected);

        sectionResolvedVerification = findViewById(R.id.sectionResolvedVerification);
        cardCommunityVerification = findViewById(R.id.cardCommunityVerification);
        ivAfterRepairPhoto = findViewById(R.id.ivAfterRepairPhoto);
        btnEditAfterRepairPhoto = findViewById(R.id.btnEditAfterRepairPhoto);
        tvNotFixedProgress = findViewById(R.id.tvNotFixedProgress);
        tvVerificationFeedback = findViewById(R.id.tvVerificationFeedback);
        layoutVerificationButtons = findViewById(R.id.layoutVerificationButtons);
        btnYesFixed = findViewById(R.id.btnYesFixed);
        btnNotFixed = findViewById(R.id.btnNotFixed);
        btnAdminResolve = findViewById(R.id.btnAdminResolve);
    }

    private void setupListeners() {
        btnWatchFaultVideo.setOnClickListener(v -> openFaultVideoPlayer());
        btnWithdrawReport.setOnClickListener(v -> confirmWithdrawReport());
        btnApproveReport.setOnClickListener(v -> approveCurrentReport());
        btnRejectReport.setOnClickListener(v -> showRejectDialog());
        btnYesFixed.setOnClickListener(v -> submitVerification(true));
        btnNotFixed.setOnClickListener(v -> submitVerification(false));
        btnAdminResolve.setOnClickListener(v -> onAdminActionClicked());
        ivAfterRepairPhoto.setOnClickListener(v -> openAfterRepairPhotoEditor());
        btnEditAfterRepairPhoto.setOnClickListener(v -> openAfterRepairPhotoEditor());
    }

    private boolean isAssignedAdmin(@Nullable DefectReport report) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        boolean seedAdmin = FirestoreRoleStore.isSeedAdminEmail(
                currentUser == null ? null : currentUser.getEmail());
        return firestoreAdmin && report != null && (seedAdmin
                || (!adminDepartment.isEmpty()
                && adminDepartment.equals(report.getReceivingDepartment() == null
                ? "" : report.getReceivingDepartment().trim())));
    }

    private boolean isAdminView() {
        com.aquatriage.General_Module.model.User appUser =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        return firestoreAdmin
                || (appUser != null && appUser.isAdmin())
                || FirestoreRoleStore.isSeedAdminEmail(
                        firebaseUser == null ? null : firebaseUser.getEmail());
    }

    private void openAfterRepairPhotoEditor() {
        DefectReport report = currentReport;
        if (statusSubmitting || report == null
                || report.getTicketStatus() != TicketStatus.RESOLVED
                || !isAssignedAdmin(report)) {
            return;
        }
        AdminResolveBottomSheet.newInstance(report.getReportId(), true)
                .show(getSupportFragmentManager(), AdminResolveBottomSheet.TAG);
    }

    private void onAdminActionClicked() {
        if (statusSubmitting || currentReport == null || !isAssignedAdmin(currentReport)) return;
        TicketStatus current = currentReport.getTicketStatus();
        TicketStatus next = nextAdminStatus(current);
        if (next == null) return;
        if (next == TicketStatus.RESOLVED) {
            AdminResolveBottomSheet.newInstance(reportId)
                    .show(getSupportFragmentManager(), AdminResolveBottomSheet.TAG);
            return;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_action_confirm_title)
                .setMessage(getString(R.string.admin_action_confirm_message, next.getDisplayLabel()))
                .setNegativeButton(R.string.admin_action_cancel, null)
                .setPositiveButton(R.string.admin_action_confirm, (dialog, which) ->
                        updateAdminStatus(next))
                .show();
    }

    @Nullable
    private static TicketStatus nextAdminStatus(@NonNull TicketStatus current) {
        switch (current) {
            case PENDING:
                return TicketStatus.VERIFIED;
            case VERIFIED:
                return TicketStatus.IN_PROGRESS;
            case IN_PROGRESS:
                return TicketStatus.RESOLVED;
            case REOPENED:
                return TicketStatus.VERIFIED;
            default:
                return null;
        }
    }

    private void updateAdminStatus(@NonNull TicketStatus next) {
        statusSubmitting = true;
        btnAdminResolve.setEnabled(false);
        btnAdminResolve.setText(R.string.admin_status_saving);
        repository.updateTicketStatusByAdmin(reportId, next, null,
                new CaseTrackingRepository.OperationCallback() {
                    @Override public void onSuccess() {
                        if (isFinishing() || isDestroyed()) return;
                        statusSubmitting = false;
                        Snackbar.make(findViewById(android.R.id.content),
                                getString(R.string.admin_status_updated, next.getDisplayLabel()),
                                Snackbar.LENGTH_SHORT).show();
                        if (currentReport != null) renderReport(currentReport);
                    }

                    @Override public void onError(@NonNull Exception error) {
                        if (isFinishing() || isDestroyed()) return;
                        statusSubmitting = false;
                        if (currentReport != null) renderReport(currentReport);
                        Snackbar.make(findViewById(android.R.id.content),
                                TextUtils.isEmpty(error.getMessage())
                                        ? getString(R.string.error_generic_retry) : error.getMessage(),
                                Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    private void renderReport(@NonNull DefectReport report) {
        TicketStatus status = report.getTicketStatus();
        com.aquatriage.General_Module.model.User appUser =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        boolean isAdminUser = isAdminView();
        StatusChipHelper.bind(chipDetailStatus, status);
        bannerReopened.setVisibility(status == TicketStatus.REOPENED ? View.VISIBLE : View.GONE);

        TicketStatus nextStatus = nextAdminStatus(status);
        boolean canManage = isAssignedAdmin(report) && nextStatus != null;
        btnAdminResolve.setVisibility(canManage ? View.VISIBLE : View.GONE);
        btnAdminResolve.setEnabled(canManage && !statusSubmitting);
        if (canManage) {
            if (nextStatus == TicketStatus.VERIFIED) {
                btnAdminResolve.setText(R.string.admin_action_verify);
            } else if (nextStatus == TicketStatus.IN_PROGRESS) {
                btnAdminResolve.setText(R.string.admin_action_progress);
            } else {
                btnAdminResolve.setText(R.string.admin_action_resolve);
            }
        }

        // Reporter can withdraw their own still-pending report (same rules as
        // Module 5: own report + pending only; hard delete for user and admin)
        String currentUid = CaseTrackingRepository.getInstance(this).getCurrentUserUid();
        boolean withdrawable = currentUid != null
                && currentUid.equals(report.getReporterUid())
                && status == TicketStatus.PENDING;
        btnWithdrawReport.setVisibility(withdrawable ? View.VISIBLE : View.GONE);

        // Admin quick actions: approve/reject only on pending reports
        boolean adminCanDecide = isAdminUser && status == TicketStatus.PENDING;
        btnApproveReport.setVisibility(adminCanDecide ? View.VISIBLE : View.GONE);
        btnRejectReport.setVisibility(adminCanDecide ? View.VISIBLE : View.GONE);

        // Rejection reason: students read it; admins can edit it in place
        TextView reason = findViewById(R.id.tvDetailRejectionReason);
        String rejectionReason = report.getRejectionReason();
        if (status == TicketStatus.REJECTED && !TextUtils.isEmpty(rejectionReason)) {
            reason.setVisibility(View.VISIBLE);
            if (isAssignedAdmin(report)) {
                // Admin: tap the banner to edit the message
                reason.setText(getString(R.string.detail_rejected_reason_editable, rejectionReason));
                reason.setOnClickListener(v -> showEditRejectionDialog(currentReport));
            } else {
                reason.setText(getString(R.string.detail_rejected_reason, rejectionReason));
                reason.setOnClickListener(null);
                reason.setClickable(false);
            }
        } else {
            reason.setVisibility(View.GONE);
        }

        // "Clear" a rejected ticket: per-side dismissal. Each side hides it for
        // itself only; the other side still sees it in its own Rejected queue.
        boolean isStudentView = currentUid != null
                && currentUid.equals(report.getReporterUid());
        boolean studentCanClear = status == TicketStatus.REJECTED
                && isStudentView && !report.isRejectedClearedByStudent();
        boolean adminCanClear = isAdminUser
                && status == TicketStatus.REJECTED && !report.isRejectedClearedByAdmin();
        btnClearRejected.setVisibility(
                studentCanClear || adminCanClear ? View.VISIBLE : View.GONE);
        btnClearRejected.setOnClickListener(v -> {
            final boolean byAdmin = adminCanClear && !studentCanClear;
            CaseTrackingRepository.getInstance(this).clearRejectedTicket(
                    report.getReportId(), byAdmin,
                    new CaseTrackingRepository.OperationCallback() {
                        @Override
                        public void onSuccess() {
                            if (currentReport != null) {
                                if (byAdmin) currentReport.setRejectedClearedByAdmin(true);
                                else currentReport.setRejectedClearedByStudent(true);
                                renderReport(currentReport);
                            }
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            Toast.makeText(ReportDetailActivity.this,
                                    getString(R.string.admin_status_failed,
                                            String.valueOf(e.getMessage())),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });

        renderTimeline(status);

        tvDetailLocation.setText(report.getDisplayLocation());

        TextView reporter = findViewById(R.id.tvDetailReporter);
        reporter.setVisibility(View.GONE); // replaced below when a name exists
        String name = report.getReporterName();
        if (!TextUtils.isEmpty(name)) {
            reporter.setVisibility(View.VISIBLE);
            reporter.setText(getString(R.string.detail_reported_by, name));
        }

        StringBuilder faultText = new StringBuilder();
        if (!TextUtils.isEmpty(report.getFaultCategory())) {
            faultText.append(report.getFaultCategory());
        } else {
            faultText.append("-");
        }
        if (!TextUtils.isEmpty(report.getFlowClass())) {
            faultText.append(" • ").append(report.getFlowClass());
        }
        tvDetailFault.setText(faultText.toString());

        tvDetailWaterLoss.setText(report.getFormattedWaterLoss());
        tvDetailDepartment.setText(!TextUtils.isEmpty(report.getReceivingDepartment())
                ? report.getReceivingDepartment()
                : "-");
        tvDetailDescription.setText(!TextUtils.isEmpty(report.getDescription())
                ? report.getDescription()
                : "-");

        bindReportImage(ivDoorSignPhoto, report.getDoorSignPhotoUrl(),
                report.getPhotoStoragePath(), R.drawable.ic_camera);
        boolean hasVideo = !TextUtils.isEmpty(report.getFaultVideoUrl())
                || !TextUtils.isEmpty(report.getVideoStoragePath());
        btnWatchFaultVideo.setEnabled(hasVideo);

        if (status == TicketStatus.RESOLVED) {
            sectionResolvedVerification.setVisibility(View.VISIBLE);
            boolean canEditPhoto = isAssignedAdmin(report);
            btnEditAfterRepairPhoto.setVisibility(canEditPhoto ? View.VISIBLE : View.GONE);
            ivAfterRepairPhoto.setClickable(canEditPhoto);
            ivAfterRepairPhoto.setFocusable(canEditPhoto);
            ivAfterRepairPhoto.setContentDescription(getString(canEditPhoto
                    ? R.string.cd_after_repair_photo_editable
                    : R.string.cd_after_repair_photo));
            bindReportImage(ivAfterRepairPhoto, report.getAfterRepairPhotoUrl(),
                    report.getAfterRepairPhotoStoragePath(), R.drawable.ic_photo_library);
            boolean canVerify = profileResolved && !isAdminUser
                    && report.isCommunityVerifier(currentUid);
            cardCommunityVerification.setVisibility(canVerify ? View.VISIBLE : View.GONE);
            if (canVerify) {
                renderCommunityVerificationState(report);
            }
        } else {
            sectionResolvedVerification.setVisibility(View.GONE);
            btnEditAfterRepairPhoto.setVisibility(View.GONE);
            ivAfterRepairPhoto.setClickable(false);
            ivAfterRepairPhoto.setFocusable(false);
            cardCommunityVerification.setVisibility(View.GONE);
        }
    }

    private void bindReportImage(@NonNull ImageView image, @Nullable String url,
                                 @Nullable String storagePath, int fallbackDrawable) {
        if (!TextUtils.isEmpty(url)) {
            Glide.with(this).load(url).placeholder(R.drawable.bg_thumbnail_placeholder)
                    .error(fallbackDrawable).centerCrop().into(image);
            return;
        }
        image.setImageResource(fallbackDrawable);
        if (TextUtils.isEmpty(storagePath)) return;
        String expectedId = currentReport == null ? "" : currentReport.getReportId();
        FirebaseStorage.getInstance().getReference().child(storagePath).getDownloadUrl()
                .addOnSuccessListener(uri -> {
                    if (isFinishing() || isDestroyed() || currentReport == null
                            || !TextUtils.equals(expectedId, currentReport.getReportId())) return;
                    Glide.with(this).load(uri).placeholder(R.drawable.bg_thumbnail_placeholder)
                            .error(fallbackDrawable).centerCrop().into(image);
                })
                .addOnFailureListener(error -> {
                    if (isFinishing() || isDestroyed()) return;
                    image.setImageResource(fallbackDrawable);
                });
    }

    private void renderTimeline(@NonNull TicketStatus status) {
        int activeStep = status.getTimelineStepIndex();
        boolean isReopened = status == TicketStatus.REOPENED;

        int activeTrackColor = ContextCompat.getColor(this, R.color.aqua_teal);
        int inactiveTrackColor = ContextCompat.getColor(this, R.color.aqua_progress_track);
        int navyColor = ContextCompat.getColor(this, R.color.aqua_navy);
        int slateColor = ContextCompat.getColor(this, R.color.m3_aqua_slate);

        for (int i = 0; i < stepNodes.length; i++) {
            int stepNumber = i + 1;
            if (isReopened && i == 0) {
                stepNodes[i].setBackgroundResource(R.drawable.bg_timeline_node_reopened);
                stepLabels[i].setTextColor(navyColor);
                stepLabels[i].setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (!isReopened && stepNumber <= activeStep) {
                stepNodes[i].setBackgroundResource(R.drawable.bg_timeline_node_active);
                stepLabels[i].setTextColor(navyColor);
                stepLabels[i].setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                stepNodes[i].setBackgroundResource(R.drawable.bg_timeline_node_inactive);
                stepLabels[i].setTextColor(slateColor);
                stepLabels[i].setTypeface(null, android.graphics.Typeface.NORMAL);
            }
        }

        for (int i = 0; i < stepTracks.length; i++) {
            int trackStep = i + 1;
            boolean isTrackActive = !isReopened && trackStep < activeStep;
            stepTracks[i].setBackgroundColor(isTrackActive ? activeTrackColor : inactiveTrackColor);
        }
    }

    private void renderCommunityVerificationState(@NonNull DefectReport report) {
        tvNotFixedProgress.setText(getString(
                R.string.verification_not_fixed_count_fmt,
                report.getNotFixedCount()
        ));

        String uid = repository.getCurrentUserUid();
        boolean alreadyVotedNotFixed = report.hasUserVotedNotFixed(uid);

        if (report.isFixedConfirmed()) {
            tvVerificationFeedback.setText(R.string.verification_confirmed_message);
            tvVerificationFeedback.setTextColor(ContextCompat.getColor(this, R.color.aqua_success));
            tvVerificationFeedback.setVisibility(View.VISIBLE);
            layoutVerificationButtons.setVisibility(View.GONE);
        } else if (alreadyVotedNotFixed) {
            tvVerificationFeedback.setText(R.string.verification_not_fixed_recorded);
            tvVerificationFeedback.setTextColor(ContextCompat.getColor(this, R.color.aqua_navy));
            tvVerificationFeedback.setVisibility(View.VISIBLE);
            layoutVerificationButtons.setVisibility(View.GONE);
        } else {
            tvVerificationFeedback.setVisibility(View.GONE);
            layoutVerificationButtons.setVisibility(View.VISIBLE);
            btnYesFixed.setEnabled(!verificationSubmitting);
            btnNotFixed.setEnabled(!verificationSubmitting);
        }
    }

    private void submitVerification(boolean isFixed) {
        if (verificationSubmitting || currentReport == null) {
            return;
        }
        String uid = repository.getCurrentUserUid();
        if (TextUtils.isEmpty(uid)) {
            Snackbar.make(findViewById(android.R.id.content), R.string.error_sign_in_required, Snackbar.LENGTH_LONG)
                    .show();
            return;
        }
        if (!profileResolved || isAdminView() || !currentReport.isCommunityVerifier(uid)) {
            Snackbar.make(findViewById(android.R.id.content),
                    R.string.verification_only_participants, Snackbar.LENGTH_LONG).show();
            return;
        }

        verificationSubmitting = true;
        btnYesFixed.setEnabled(false);
        btnNotFixed.setEnabled(false);

        repository.submitCommunityVerification(
                currentReport.getReportId(),
                uid,
                isFixed,
                new CaseTrackingRepository.VerificationCallback() {
                    @Override
                    public void onComplete(@NonNull CaseTrackingRepository.VerificationResult result) {
                        verificationSubmitting = false;
                        int messageRes;
                        if (result.isFixedConfirmed()) {
                            messageRes = R.string.verification_confirmed_message;
                        } else if (result.isReopened()) {
                            messageRes = R.string.verification_reopened_toast;
                        } else {
                            messageRes = R.string.verification_not_fixed_recorded;
                        }
                        Snackbar.make(findViewById(android.R.id.content), messageRes, Snackbar.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        verificationSubmitting = false;
                        if (currentReport != null) {
                            renderCommunityVerificationState(currentReport);
                        }
                        Snackbar.make(
                                findViewById(android.R.id.content),
                                e.getMessage() != null ? e.getMessage() : getString(R.string.error_generic_retry),
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    /** Admin edits the rejection message shown to the student. */
    private void showEditRejectionDialog(@NonNull DefectReport report) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(report.getRejectionReason());
        input.setMinLines(2);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.admin_edit_rejection_title)
                .setView(input)
                .setPositiveButton(R.string.gm_save_changes, (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, R.string.admin_reject_reason_required,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    CaseTrackingRepository.getInstance(this).rejectReport(
                            report.getReportId(), reason,
                            new CaseTrackingRepository.OperationCallback() {
                                @Override
                                public void onSuccess() {
                                    Toast.makeText(ReportDetailActivity.this,
                                            R.string.admin_rejection_updated,
                                            Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(@NonNull Exception e) {
                                    Toast.makeText(ReportDetailActivity.this,
                                            getString(R.string.admin_status_failed,
                                                    String.valueOf(e.getMessage())),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openFaultVideoPlayer() {
        if (currentReport == null) {
            Snackbar.make(findViewById(android.R.id.content), R.string.no_video_available, Snackbar.LENGTH_SHORT)
                    .show();
            return;
        }
        String videoUrl = currentReport.getFaultVideoUrl();
        if (TextUtils.isEmpty(videoUrl) && !TextUtils.isEmpty(currentReport.getVideoStoragePath())) {
            String expectedId = currentReport.getReportId();
            FirebaseStorage.getInstance("aquatriage.firebasestorage.app").getReference()
                    .child(currentReport.getVideoStoragePath())
                    .getDownloadUrl()
                    .addOnSuccessListener(uri -> {
                        if (isFinishing() || isDestroyed() || currentReport == null
                                || !TextUtils.equals(expectedId, currentReport.getReportId())) return;
                        currentReport.setFaultVideoUrl(uri.toString());
                        openFaultVideoPlayer();
                    })
                    .addOnFailureListener(error -> {
                        if (!isFinishing() && !isDestroyed()) {
                            Snackbar.make(findViewById(android.R.id.content),
                                    R.string.no_video_available, Snackbar.LENGTH_SHORT).show();
                        }
                    });
            return;
        }
        if (TextUtils.isEmpty(videoUrl)) {
            Snackbar.make(findViewById(android.R.id.content), R.string.no_video_available, Snackbar.LENGTH_SHORT)
                    .show();
            return;
        }

        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_video_player);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        VideoView videoView = dialog.findViewById(R.id.videoViewFault);
        ProgressBar progressVideo = dialog.findViewById(R.id.progressVideoLoading);
        MaterialButton btnClose = dialog.findViewById(R.id.btnCloseVideo);

        MediaController controller = new MediaController(this);
        controller.setAnchorView(videoView);
        videoView.setMediaController(controller);
        videoView.setVideoURI(Uri.parse(videoUrl));
        videoView.setOnPreparedListener(mp -> {
            progressVideo.setVisibility(View.GONE);
            videoView.start();
        });
        videoView.setOnErrorListener((mp, what, extra) -> {
            progressVideo.setVisibility(View.GONE);
            dialog.dismiss();
            Snackbar.make(findViewById(android.R.id.content), R.string.error_generic_retry, Snackbar.LENGTH_LONG)
                    .show();
            return true;
        });

        btnClose.setOnClickListener(v -> {
            videoView.stopPlayback();
            dialog.dismiss();
        });
        dialog.setOnDismissListener(d -> videoView.stopPlayback());
        dialog.show();
    }

    /** Confirm, then hard-delete this pending report (user + admin lose access). */
    private void confirmWithdrawReport() {
        if (currentReport == null) {
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.withdraw_report_title)
                .setMessage(R.string.withdraw_report_message)
                .setNegativeButton(R.string.withdraw_cancel, null)
                .setPositiveButton(R.string.btn_withdraw, (dialog, which) ->
                        CaseTrackingRepository.getInstance(this).withdrawReport(currentReport,
                                new CaseTrackingRepository.OperationCallback() {
                                    @Override
                                    public void onSuccess() {
                                        Toast.makeText(ReportDetailActivity.this,
                                                R.string.withdraw_report_done,
                                                Toast.LENGTH_SHORT).show();
                                        finish(); // the report no longer exists
                                    }

                                    @Override
                                    public void onError(@NonNull Exception e) {
                                        Toast.makeText(ReportDetailActivity.this,
                                                R.string.withdraw_failed,
                                                Toast.LENGTH_LONG).show();
                                    }
                                }))
                .show();
    }

    /** Admin approval: report becomes Verified for everyone. */
    private void approveCurrentReport() {
        if (currentReport == null) {
            return;
        }
        CaseTrackingRepository.getInstance(this).approveReport(currentReport.getReportId(),
                new CaseTrackingRepository.OperationCallback() {
                    @Override
                    public void onSuccess() {
                        Toast.makeText(ReportDetailActivity.this,
                                R.string.admin_approved, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        Toast.makeText(ReportDetailActivity.this,
                                getString(R.string.admin_status_failed,
                                        String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Admin rejection with a mandatory, stored explanation. */
    private void showRejectDialog() {
        if (currentReport == null) {
            return;
        }
        android.widget.EditText input = new android.widget.EditText(this);
        input.setHint(R.string.admin_reject_reason_hint);
        input.setMinLines(2);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.admin_reject_title)
                .setMessage(R.string.admin_reject_message)
                .setView(input)
                .setPositiveButton(R.string.admin_reject, (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, R.string.admin_reject_reason_required,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    CaseTrackingRepository.getInstance(this).rejectReport(
                            currentReport.getReportId(), reason,
                            new CaseTrackingRepository.OperationCallback() {
                                @Override
                                public void onSuccess() {
                                    Toast.makeText(ReportDetailActivity.this,
                                            R.string.admin_rejected, Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(@NonNull Exception e) {
                                    Toast.makeText(ReportDetailActivity.this,
                                            getString(R.string.admin_status_failed,
                                                    String.valueOf(e.getMessage())),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

}
