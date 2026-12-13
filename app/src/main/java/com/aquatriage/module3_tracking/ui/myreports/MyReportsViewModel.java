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

    public void startObservingCloudReports(@Nullable String overrideUid) {
        stopObservingCloudReports();
        String uid = overrideUid != null ? overrideUid : repository.getCurrentUserUid();
        if (uid == null || uid.trim().isEmpty()) {
            submittedReports.setValue(Collections.emptyList());
            return;
        }
        reportsListenerRegistration = repository.observeUserReports(
                uid,
                new CaseTrackingRepository.ReportsListener() {
                    @Override
                    public void onReportsUpdated(@NonNull List<DefectReport> reports) {
                        submittedReports.postValue(reports);
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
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

    public void triggerAutoSync() {
        repository.triggerAutoSync();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopObservingCloudReports();
    }
}
