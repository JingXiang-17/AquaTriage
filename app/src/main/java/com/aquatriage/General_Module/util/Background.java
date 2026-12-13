package com.aquatriage.General_Module.util;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;

import androidx.fragment.app.Fragment;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

/**
 * Runs slow work (database, password hashing) off the main thread and delivers the result
 * back on the main thread. One worker thread is used, so tasks run one after another.
 * The callback is skipped if the screen has been closed in the meantime.
 */
public final class Background {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Background() {
    }

    public interface Task<T> {
        T run() throws Exception;
    }

    /** Exactly one of result / error is meaningful: error is null on success. */
    public interface Callback<T> {
        void done(T result, Exception error);
    }

    public static <T> void run(Activity owner, Task<T> task, Callback<T> callback) {
        submit(() -> !owner.isFinishing() && !owner.isDestroyed(), task, callback);
    }

    public static <T> void run(Fragment owner, Task<T> task, Callback<T> callback) {
        submit(() -> owner.isAdded() && owner.getView() != null, task, callback);
    }

    /** Fire and forget, no screen involved. */
    public static void execute(Runnable runnable) {
        EXECUTOR.execute(runnable);
    }

    private static <T> void submit(BooleanSupplier alive, Task<T> task, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            T result = null;
            Exception error = null;
            try {
                result = task.run();
            } catch (Exception e) {
                error = e;
            }
            final T finalResult = result;
            final Exception finalError = error;
            MAIN.post(() -> {
                if (alive.getAsBoolean()) {
                    callback.done(finalResult, finalError);
                }
            });
        });
    }
}
