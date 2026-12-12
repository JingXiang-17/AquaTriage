package com.aquatriage.module3_tracking.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

/**
 * Room DAO for managing locally queued defect reports awaiting sync.
 */
@Dao
public interface OfflineReportDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(OfflineReportEntity entity);

    @Update
    void update(OfflineReportEntity entity);

    @Query("DELETE FROM offline_reports WHERE localId = :localId")
    void deleteById(long localId);

    @Query("SELECT * FROM offline_reports WHERE localId = :localId LIMIT 1")
    OfflineReportEntity getById(long localId);

    @Query("SELECT * FROM offline_reports ORDER BY createdAt ASC")
    List<OfflineReportEntity> getAllQueuedSync();

    @Query("SELECT * FROM offline_reports ORDER BY createdAt DESC")
    LiveData<List<OfflineReportEntity>> observeAllQueued();

    @Query("SELECT COUNT(*) FROM offline_reports")
    LiveData<Integer> observeQueuedCount();

    @Query("UPDATE offline_reports SET syncState = :syncState, updatedAt = :updatedAt WHERE localId = :localId")
    void updateSyncState(long localId, String syncState, long updatedAt);

    @Query("UPDATE offline_reports SET syncState = :syncState, retryCount = retryCount + 1, lastError = :lastError, updatedAt = :updatedAt WHERE localId = :localId")
    void markSyncFailed(long localId, String syncState, String lastError, long updatedAt);
}
