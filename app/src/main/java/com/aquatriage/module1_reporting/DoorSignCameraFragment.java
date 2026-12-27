package com.aquatriage.module1_reporting;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DoorSignCameraFragment extends Fragment {
    private PreviewView previewView;
    private ImageCapture imageCapture;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String> permission;

    public DoorSignCameraFragment() { super(R.layout.fragment_door_sign_camera); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) bindCamera();
            else Toast.makeText(requireContext(), R.string.camera_required, Toast.LENGTH_LONG).show();
        });
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        previewView = view.findViewById(R.id.camera_preview);
        view.findViewById(R.id.capture_button).setOnClickListener(v -> takePhoto());
        if (ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED) bindCamera();
        else permission.launch(android.Manifest.permission.CAMERA);
        // Preview stays full-bleed; controls must clear the camera cutout and nav bar.
        View overlay = requireView().findViewById(R.id.camera_overlay);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(overlay, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left + 24, bars.top + 40, bars.right + 24, bars.bottom + 24);
            return insets;
        });
    }

    private void bindCamera() {
        if (!isAdded() || previewView == null) return;
        ProcessCameraProvider.getInstance(requireContext()).addListener(() -> {
            try {
                ProcessCameraProvider provider = ProcessCameraProvider.getInstance(requireContext()).get();
                Preview preview = new Preview.Builder().build();
                imageCapture = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture);
            } catch (Exception error) {
                Toast.makeText(requireContext(), R.string.camera_start_failed, Toast.LENGTH_LONG).show();
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void takePhoto() {
        if (imageCapture == null) return;
        File directory = new File(requireContext().getCacheDir(), "module1-media");
        if (!directory.exists() && !directory.mkdirs()) return;
        File photo = new File(directory, "door-" + System.currentTimeMillis() + ".jpg");
        imageCapture.takePicture(new ImageCapture.OutputFileOptions.Builder(photo).build(), executor,
                new ImageCapture.OnImageSavedCallback() {
                    @Override public void onImageSaved(@NonNull ImageCapture.OutputFileResults result) {
                        ReportFlowViewModel flow = ((ReportingActivity) requireActivity()).flow();
                        flow.setPhotoUri(Uri.fromFile(photo));
                        requireActivity().runOnUiThread(() -> ((ReportingActivity) requireActivity()).show(new MediaPreviewFragment(), false, BundleArgs.photo()));
                    }
                    @Override public void onError(@NonNull ImageCaptureException error) {
                        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), R.string.capture_failed, Toast.LENGTH_SHORT).show());
                    }
                });
    }

    @Override public void onDestroy() { super.onDestroy(); executor.shutdown(); }

    static final class BundleArgs {
        static Bundle photo() { Bundle b = new Bundle(); b.putString("media_kind", "photo"); return b; }
        static Bundle video() { Bundle b = new Bundle(); b.putString("media_kind", "video"); return b; }
    }
}
