package com.aquatriage.module3_tracking.ui.myreports;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.data.local.OfflineReportEntity;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.ui.tracking.ReportDetailActivity;

import java.util.Collections;
import java.util.List;

/**
 * My Reports & Local Report Dashboard screen.
 * Monitors network state via {@link ConnectivityManager.NetworkCallback}, surfaces the offline
 * warning banner, triggers WorkManager auto-sync on reconnection, and lists both locally
 * queued Room reports and cloud-synced Firestore reports.
 */
public class MyReportsFragment extends Fragment {

    private static final String ARG_USER_UID = "arg_user_uid";

    private MyReportsViewModel viewModel;
    private OfflineReportAdapter offlineAdapter;
    private SubmittedReportAdapter submittedAdapter;

    private View bannerOffline;
    private View sectionLocalQueue;
    private View sectionSubmittedReports;
    private View cardEmptyState;

    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean wasOffline = false;

    public static MyReportsFragment newInstance(@Nullable String uid) {
        MyReportsFragment fragment = new MyReportsFragment();
        if (uid != null) {
            Bundle args = new Bundle();
            args.putString(ARG_USER_UID, uid);
            fragment.setArguments(args);
        }
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_my_reports, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Defensive: admins never get this tab, so this only fires via explicit
        // intents — show the empty state and skip the student-only wiring.
        com.aquatriage.General_Module.model.User sessionUser =
                com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        boolean viewerIsAdmin = sessionUser != null && sessionUser.isAdmin();

        bannerOffline = view.findViewById(R.id.bannerOffline);
        sectionLocalQueue = view.findViewById(R.id.sectionLocalQueue);
        sectionSubmittedReports = view.findViewById(R.id.sectionSubmittedReports);
        cardEmptyState = view.findViewById(R.id.cardEmptyState);

        RecyclerView rvOffline = view.findViewById(R.id.rvOfflineReports);
        RecyclerView rvSubmitted = view.findViewById(R.id.rvSubmittedReports);

        viewModel = new ViewModelProvider(this).get(MyReportsViewModel.class);
        if (viewerIsAdmin) {
            cardEmptyState.setVisibility(View.VISIBLE);
            return;
        }

        offlineAdapter = new OfflineReportAdapter(entity -> {
            viewModel.retryOfflineReport(entity.getLocalId());
            Snackbar.make(view, R.string.sync_retry_enqueued, Snackbar.LENGTH_SHORT).show();
        }, this::confirmDiscardOffline);
        rvOffline.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvOffline.setAdapter(offlineAdapter);

        submittedAdapter = new SubmittedReportAdapter(report -> {
            if (report.getReportId() != null && !report.getReportId().isEmpty()) {
                startActivity(ReportDetailActivity.createIntent(requireContext(), report.getReportId()));
            }
        }, this::confirmWithdrawReport, viewModel.getCurrentUserUid());
        rvSubmitted.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSubmitted.setAdapter(submittedAdapter);

        viewModel.getOfflineReports().observe(getViewLifecycleOwner(), entities -> {
            List<OfflineReportEntity> safeList = entities != null ? entities : Collections.emptyList();
            offlineAdapter.submitList(safeList, () -> updateSectionVisibility(
                    offlineAdapter.getCurrentList().size(),
                    submittedAdapter.getCurrentList().size()));
            updateSectionVisibility(safeList.size(), submittedAdapter.getCurrentList().size());
        });

        android.view.ViewGroup myReportsShimmer =
                view.findViewById(R.id.my_reports_shimmer);
        viewModel.getSubmittedReports().observe(getViewLifecycleOwner(), reports -> {
            android.util.Log.i("AquaTriage-M3", "MyReports UI observer fired: "
                    + (reports == null ? 0 : reports.size()) + " reports");
            List<DefectReport> safeList = reports != null ? reports : Collections.emptyList();
            submittedAdapter.submitList(safeList, () -> updateSectionVisibility(
                    offlineAdapter.getCurrentList().size(),
                    submittedAdapter.getCurrentList().size()));
            updateSectionVisibility(offlineAdapter.getCurrentList().size(), safeList.size());
            if (myReportsShimmer != null) {
                // First delivery (any content) ends the loading shimmer
                myReportsShimmer.setVisibility(View.GONE);
            }
        });
        if (myReportsShimmer != null) {
            myReportsShimmer.setVisibility(View.VISIBLE);
        }

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty() && getView() != null) {
                Snackbar.make(getView(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        String uidArg = getArguments() != null ? getArguments().getString(ARG_USER_UID) : null;
        viewModel.startObservingCloudReports(uidArg);
        registerNetworkCallback();
    }

    @Override
    public void onStop() {
        super.onStop();
        viewModel.stopObservingCloudReports();
        unregisterNetworkCallback();
    }

    private void updateSectionVisibility(int offlineCount, int submittedCount) {
        boolean hasOffline = offlineCount > 0;
        boolean hasSubmitted = submittedCount > 0;

        sectionLocalQueue.setVisibility(hasOffline ? View.VISIBLE : View.GONE);
        sectionSubmittedReports.setVisibility(hasSubmitted ? View.VISIBLE : View.GONE);
        cardEmptyState.setVisibility(!hasOffline && !hasSubmitted ? View.VISIBLE : View.GONE);
    }

    /** Confirm, then hard-delete the pending cloud report for user and admins. */
    private void confirmWithdrawReport(@NonNull DefectReport report) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.withdraw_report_title)
                .setMessage(R.string.withdraw_report_message)
                .setNegativeButton(R.string.withdraw_cancel, null)
                .setPositiveButton(R.string.btn_withdraw, (dialog, which) -> {
                    viewModel.withdrawReport(report);
                    if (getView() != null) {
                        Snackbar.make(getView(), R.string.withdraw_report_done,
                                Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    /** Confirm, then delete a locally queued report that has not been uploaded. */
    private void confirmDiscardOffline(@NonNull OfflineReportEntity entity) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.discard_offline_title)
                .setMessage(R.string.discard_offline_message)
                .setNegativeButton(R.string.withdraw_cancel, null)
                .setPositiveButton(R.string.btn_discard, (dialog, which) -> {
                    viewModel.deleteOfflineReport(entity.getLocalId());
                    if (getView() != null) {
                        Snackbar.make(getView(), R.string.discard_offline_done,
                                Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void registerNetworkCallback() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager == null) {
            return;
        }

        boolean initiallyOnline = isCurrentlyOnline(connectivityManager);
        wasOffline = !initiallyOnline;
        updateOfflineBanner(!initiallyOnline);

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    updateOfflineBanner(false);
                    if (wasOffline) {
                        wasOffline = false;
                        viewModel.triggerAutoSync();
                    } else if (offlineAdapter != null && offlineAdapter.getItemCount() > 0) {
                        viewModel.triggerAutoSync();
                    }
                });
            }

            @Override
            public void onCapabilitiesChanged(
                    @NonNull Network network,
                    @NonNull NetworkCapabilities capabilities
            ) {
                boolean hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    updateOfflineBanner(!hasInternet);
                    if (hasInternet && wasOffline) {
                        wasOffline = false;
                        viewModel.triggerAutoSync();
                    } else if (!hasInternet) {
                        wasOffline = true;
                    }
                });
            }

            @Override
            public void onLost(@NonNull Network network) {
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    boolean stillOnline = isCurrentlyOnline(connectivityManager);
                    wasOffline = !stillOnline;
                    updateOfflineBanner(!stillOnline);
                });
            }
        };

        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        } catch (Exception e) {
            updateOfflineBanner(!initiallyOnline);
        }
    }

    private void unregisterNetworkCallback() {
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
            networkCallback = null;
        }
    }

    private boolean isCurrentlyOnline(@Nullable ConnectivityManager cm) {
        if (cm == null) {
            return false;
        }
        Network active = cm.getActiveNetwork();
        if (active == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void updateOfflineBanner(boolean offline) {
        if (bannerOffline != null) {
            bannerOffline.setVisibility(offline ? View.VISIBLE : View.GONE);
        }
    }
}
