package com.aquatriage.module1_reporting;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;

public class MediaPreviewFragment extends Fragment {
    public MediaPreviewFragment() { super(R.layout.fragment_media_preview); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        boolean video = "video".equals(requireArguments().getString("media_kind"));
        Uri uri = video ? ((ReportingActivity) requireActivity()).flow().getVideoUri()
                : ((ReportingActivity) requireActivity()).flow().getPhotoUri();
        if (video) {
            VideoView player = view.findViewById(R.id.preview_video);
            player.setVisibility(View.VISIBLE); player.setVideoURI(uri);
            player.setOnPreparedListener(mp -> { mp.setLooping(true); player.start(); });
        } else {
            ImageView image = view.findViewById(R.id.preview_photo);
            image.setVisibility(View.VISIBLE); image.setImageURI(uri);
        }
        view.<MaterialButton>findViewById(R.id.retake_button).setOnClickListener(v -> {
            ((ReportingActivity) requireActivity()).show(video ? new FaultVideoCameraFragment() : new DoorSignCameraFragment(), false);
        });
        view.<MaterialButton>findViewById(R.id.use_media_button).setOnClickListener(v -> {
            if (video) ((ReportingActivity) requireActivity()).show(new AiProcessingFragment(), false);
            else ((ReportingActivity) requireActivity()).continueAfterPhoto();
        });
    }
}
