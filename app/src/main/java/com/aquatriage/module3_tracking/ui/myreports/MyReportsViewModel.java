package com.aquatriage.module3_tracking.ui.myreports;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.firestore.ListenerRegistration;
import com.aquatriage.module3_tracking.data.local.OfflineReportEntity;
import com.aquatriage.module3_tracking.data.repository.CaseTrackingRepository;
import com.aquatriage.module3_tracking.model.DefectReport;

import java.util.Collections;
import java.util.List;

/**
 * ViewModel for {@link MyReportsFragment} exposing both Room offline reports
 * and real-time Firestore submitted/subscribed reports.
 */
public class MyReportsViewModel extends AndroidViewModel {

    private final CaseTrackingRepository repository;
    private final LiveData<List<OfflineReportEntity>> offlineReports;
    private final MutableLiveData<List<DefectReport>> submittedReports =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration reportsListenerRegistration;

    public MyReportsViewModel(@NonNull Application application) {
        super(application);
        this.repository = CaseTrackingRepository.getInstance(application);
        this.offlineReports = repository.observeOfflineReports();
    }

    @NonNull
    public LiveData<List<OfflineReportEntity>> getOfflineReports() {
        return offlineReports;
    }

    @NonNull
    public LiveData<List<DefectReport>> getSubmittedReports() {
        return submittedReports;
    }

    @NonNull
    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    /** Current Firebase auth uid (null when signed out); used to gate withdraw buttons. */
    @Nullable
    public String getCurrentUserUid() {
        return repository.getCurrentUserUid();
    }

    public void startObservingCloudReports(@Nullable String overrideUid) {
        stopObservingCloudReports();
        String uid = overrideUid != null ? overrideUid : repository.getCurrentUserUid();
        android.util.Log.i("AquaTriage-M3", "MyReports: start observing with uid=" + uid);
        if (uid == null || uid.trim().isEmpty()) {
            submittedReports.setValue(Collections.emptyList());
            return;
        }
        reportsListenerRegistration = repository.observeUserReports(
                uid,
                new CaseTrackingRepository.ReportsListener() {
                    @Override
                    public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                        android.util.Log.i("AquaTriage-M3",
                                "MyReports: listener delivered " + reports.size() + " reports");
                        submittedReports.postValue(reports);
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        android.util.Log.e("AquaTriage-M3", "MyReports: listener error", e);
                        errorMessage.postValue(e.getMessage());
                    }
                }
        );
    }

    public void stopObservingCloudReports() {
        if (reportsListenerRegistration != null) {
            reportsListenerRegistration.remove();
            reportsListenerRegistration = null;
        }
    }

    public void retryOfflineReport(long localId) {
        repository.retryOfflineReportNow(localId);
    }

    /** Deletes a queued offline report that has not been uploaded yet. */
    public void deleteOfflineReport(long localId) {
        repository.deleteOfflineReport(localId, null);
    }

    /** Hard-deletes a pending cloud report the user submitted (withdraw). */
    public void withdrawReport(@NonNull DefectReport report) {
        repository.withdrawReport(report, new CaseTrackingRepository.OperationCallback() {
            @Override
            public void onSuccess() {
                // The snapshot listener refreshes the list automatically
            }

            @Override
            public void onError(@NonNull Exception e) {
                errorMessage.postValue(e.getMessage());
            }
        });
    }

    public void triggerAutoSync() {
        repository.triggerAutoSync();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopObservingCloudReports();
    }
}
