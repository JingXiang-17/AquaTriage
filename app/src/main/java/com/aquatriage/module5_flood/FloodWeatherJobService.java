package com.aquatriage.module5_flood;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.util.Log;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class FloodWeatherJobService extends JobService {
    private static final String TAG = "FloodWeatherJob";
    private volatile ExecutorService executor;
    private volatile AtomicBoolean stopped;

    @Override
    public boolean onStartJob(JobParameters params) {
        ExecutorService jobExecutor = Executors.newSingleThreadExecutor();
        AtomicBoolean jobStopped = new AtomicBoolean(false);
        executor = jobExecutor;
        stopped = jobStopped;
        jobExecutor.execute(() -> {
            boolean retry = false;
            try {
                FloodStore store = new FloodStore(this);
                List<FloodZone> zones = store.getZones();
                Map<String, Double> rainfall = new HashMap<>();
                Map<String, String> errors = new HashMap<>();
                OpenMeteoClient client = new OpenMeteoClient();
                for (FloodZone zone : zones) {
                    try {
                        rainfall.put(zone.id,
                                client.fetchPrecipitationMmPerHour(zone.latitude, zone.longitude));
                    } catch (IOException exception) {
                        errors.put(zone.id, exception.getMessage());
                    }
                }
                store.saveWeatherResults(rainfall, errors);
            } catch (IllegalStateException exception) {
                Log.e(TAG, "Background weather readings could not be stored.", exception);
                retry = true;
            } finally {
                if (!jobStopped.getAndSet(true)) {
                    jobFinished(params, retry);
                }
                jobExecutor.shutdown();
                if (executor == jobExecutor) {
                    executor = null;
                }
            }
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        AtomicBoolean currentJobStopped = stopped;
        if (currentJobStopped != null) {
            currentJobStopped.set(true);
        }
        ExecutorService currentExecutor = executor;
        if (currentExecutor != null) {
            currentExecutor.shutdownNow();
            executor = null;
        }
        return true;
    }
}
