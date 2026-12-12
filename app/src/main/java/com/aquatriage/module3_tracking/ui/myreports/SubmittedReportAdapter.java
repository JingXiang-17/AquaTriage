package com.aquatriage.module3_tracking.ui.myreports;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.ui.common.StatusChipHelper;

import java.util.Objects;

/**
 * RecyclerView adapter for cloud-synced submitted/subscribed defect reports.
 */
public class SubmittedReportAdapter extends ListAdapter<DefectReport, SubmittedReportAdapter.ViewHolder> {

    public interface OnReportClickListener {
        void onReportClick(@NonNull DefectReport report);
    }

    private final OnReportClickListener reportClickListener;

    public SubmittedReportAdapter(@NonNull OnReportClickListener reportClickListener) {
        super(DIFF_CALLBACK);
        this.reportClickListener = reportClickListener;
    }

    private static final DiffUtil.ItemCallback<DefectReport> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<DefectReport>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull DefectReport oldItem,
                        @NonNull DefectReport newItem
                ) {
                    return Objects.equals(oldItem.getReportId(), newItem.getReportId());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull DefectReport oldItem,
                        @NonNull DefectReport newItem
                ) {
                    return oldItem.getUpdatedAt() == newItem.getUpdatedAt()
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getLocationLabel(), newItem.getLocationLabel())
                            && Objects.equals(oldItem.getFaultCategory(), newItem.getFaultCategory())
                            && oldItem.getEstimatedLitresPerDay() == newItem.getEstimatedLitresPerDay()
                            && oldItem.getNotFixedCount() == newItem.getNotFixedCount();
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_submitted_report, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), reportClickListener);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivThumbnail;
        private final TextView tvLocation;
        private final TextView tvCategory;
        private final TextView tvWaterLoss;
        private final Chip chipStatus;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.ivReportThumbnail);
            tvLocation = itemView.findViewById(R.id.tvReportLocation);
            tvCategory = itemView.findViewById(R.id.tvReportCategory);
            tvWaterLoss = itemView.findViewById(R.id.tvReportWaterLoss);
            chipStatus = itemView.findViewById(R.id.chipReportStatus);
        }

        void bind(@NonNull DefectReport report, @NonNull OnReportClickListener listener) {
            tvLocation.setText(report.getDisplayLocation());
            tvCategory.setText(!TextUtils.isEmpty(report.getFaultCategory())
                    ? report.getFaultCategory()
                    : itemView.getContext().getString(R.string.section_submitted_reports));
            tvWaterLoss.setText(report.getFormattedWaterLoss());

            StatusChipHelper.bind(chipStatus, report.getTicketStatus());

            if (!TextUtils.isEmpty(report.getDoorSignPhotoUrl())) {
                Glide.with(ivThumbnail)
                        .load(report.getDoorSignPhotoUrl())
                        .placeholder(R.drawable.ic_water_drop)
                        .error(R.drawable.ic_water_drop)
                        .centerCrop()
                        .into(ivThumbnail);
            } else {
                ivThumbnail.setImageResource(R.drawable.ic_water_drop);
            }

            itemView.setOnClickListener(v -> listener.onReportClick(report));
        }
    }
}
