package com.aquatriage.module3_tracking.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/**
 * Singleton Room SQLite database for offline defect report persistence.
 */
@Database(entities = {OfflineReportEntity.class}, version = 1, exportSchema = false)
public abstract class AquaTriageDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "aquatriage.db";
    private static volatile AquaTriageDatabase instance;

    public abstract OfflineReportDao offlineReportDao();

    @NonNull
    public static AquaTriageDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (AquaTriageDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AquaTriageDatabase.class,
                            DATABASE_NAME
                    ).build();
                }
            }
        }
        return instance;
    }
}
