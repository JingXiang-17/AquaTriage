package com.aquatriage.module1_reporting;

import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.aquatriage.core.LocationHelper;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.Arrays;
import java.util.Locale;

public class FaultVideoCameraFragment extends Fragment {
    private PreviewView previewView;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private CountDownTimer timer;
    private long startedAt;
    private MaterialButton recordButton;

    public FaultVideoCameraFragment() { super(R.layout.fragment_fault_video_camera); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        previewView = view.findViewById(R.id.camera_preview);
        recordButton = view.findViewById(R.id.record_button);
        recordButton.setEnabled(false);
        TextView timerLabel = view.findViewById(R.id.record_timer);
        recordButton.setOnClickListener(v -> {
            if (recording == null) startRecording(timerLabel);
            else stopRecording();
        });
        LocationHelper.fetchCurrentLocation(requireContext(), new LocationHelper.Callback() {
            @Override public void onLocation(Location location) {
                if (isAdded()) ((ReportingActivity) requireActivity()).flow().setLocation(location);
            }
            @Override public void onUnavailable(Exception error) {
                // Never block the flow, but tell the user why coordinates are missing.
                android.util.Log.w("AquaTriage-M1", "Location unavailable for report.", error);
                if (isAdded()) {
                    Toast.makeText(requireContext(), R.string.location_unavailable,
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        // Preview stays full-bleed; controls must clear the camera cutout and nav bar.
        View overlay = requireView().findViewById(R.id.camera_overlay);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(overlay, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left + 24, bars.top + 40, bars.right + 24, bars.bottom + 24);
            return insets;
        });
        bindCamera();
    }

    private void bindCamera() {
        ProcessCameraProvider.getInstance(requireContext()).addListener(() -> {
            try {
                ProcessCameraProvider provider = ProcessCameraProvider.getInstance(requireContext()).get();
                Preview preview = new Preview.Builder().build();
                QualitySelector qualitySelector = QualitySelector.fromOrderedList(
                        Arrays.asList(Quality.UHD, Quality.FHD, Quality.HD, Quality.SD),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD));
                Recorder recorder = new Recorder.Builder().setQualitySelector(qualitySelector).build();
                videoCapture = VideoCapture.withOutput(recorder);
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview, videoCapture);
                recordButton.setEnabled(true);
            } catch (Exception error) {
                android.util.Log.e("AquaTriage-M1", "Camera/video use case could not bind.", error);
                if (isAdded()) {
                    recordButton.setEnabled(false);
                    recordButton.setText(R.string.camera_unavailable);
                    Toast.makeText(requireContext(), R.string.camera_start_failed, Toast.LENGTH_LONG).show();
                }
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void startRecording(TextView timerLabel) {
        if (videoCapture == null) {
            Toast.makeText(requireContext(), R.string.camera_start_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        File folder = new File(requireContext().getCacheDir(), "module1-media");
        if (!folder.exists() && !folder.mkdirs()) return;
        File output = new File(folder, "fault-" + System.currentTimeMillis() + ".mp4");
        try {
            PendingRecording pending = videoCapture.getOutput().prepareRecording(requireContext(), new FileOutputOptions.Builder(output).build());
            recording = pending.start(ContextCompat.getMainExecutor(requireContext()), event -> {
            if (event instanceof VideoRecordEvent.Start) {
                startedAt = System.currentTimeMillis();
                recordButton.setText(R.string.stop_recording);
                timer = new CountDownTimer(10_000, 250) {
                    @Override public void onTick(long left) {
                        long elapsed = (System.currentTimeMillis() - startedAt) / 1000;
                        timerLabel.setText(String.format(Locale.getDefault(), "00:%02d / 00:10", elapsed));
                        recordButton.setEnabled(elapsed >= 5);
                    }
                    @Override public void onFinish() { stopRecording(); }
                }.start();
            } else if (event instanceof VideoRecordEvent.Finalize) {
                VideoRecordEvent.Finalize result = (VideoRecordEvent.Finalize) event;
                recording = null;
                if (timer != null) timer.cancel();
                if (!result.hasError() && output.exists()) {
                    ((ReportingActivity) requireActivity()).flow().setVideoUri(Uri.fromFile(output));
                    ((ReportingActivity) requireActivity()).show(new MediaPreviewFragment(), false, DoorSignCameraFragment.BundleArgs.video());
                } else {
                    output.delete();
                    android.util.Log.e("AquaTriage-M1", "CameraX finalized the video with error code " + result.getError());
                    recordButton.setText(R.string.start_recording);
                    recordButton.setEnabled(true);
                    Toast.makeText(requireContext(), R.string.capture_failed, Toast.LENGTH_SHORT).show();
                }
            }
            });
        } catch (Exception error) {
            android.util.Log.e("AquaTriage-M1", "Could not start CameraX video recording.", error);
            recordButton.setText(R.string.start_recording);
            recordButton.setEnabled(true);
            Toast.makeText(requireContext(), R.string.capture_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void stopRecording() {
        if (recording == null) return;
        if (System.currentTimeMillis() - startedAt < 5_000) return;
        if (timer != null) timer.cancel();
        recording.stop();
    }

    @Override public void onDestroyView() {
        if (recording != null) recording.stop();
        if (timer != null) timer.cancel();
        super.onDestroyView();
    }
}
