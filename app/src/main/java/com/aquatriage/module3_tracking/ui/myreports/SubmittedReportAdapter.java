package com.aquatriage.module3_tracking.ui.myreports;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.aquatriage.R;
import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.common.StatusChipHelper;

import java.util.Objects;

/**
 * RecyclerView adapter for cloud-synced submitted/subscribed defect reports.
 */
public class SubmittedReportAdapter extends ListAdapter<DefectReport, SubmittedReportAdapter.ViewHolder> {

    public interface OnReportClickListener {
        void onReportClick(@NonNull DefectReport report);
    }

    public interface OnWithdrawClickListener {
        void onWithdrawClick(@NonNull DefectReport report);
    }

    private final OnReportClickListener reportClickListener;
    private final OnWithdrawClickListener withdrawClickListener;
    @Nullable
    private String currentUserUid;

    public SubmittedReportAdapter(@NonNull OnReportClickListener reportClickListener) {
        this(reportClickListener, null, null);
    }

    public SubmittedReportAdapter(@NonNull OnReportClickListener reportClickListener,
                                  @Nullable OnWithdrawClickListener withdrawClickListener,
                                  @Nullable String currentUserUid) {
        super(DIFF_CALLBACK);
        this.reportClickListener = reportClickListener;
        this.withdrawClickListener = withdrawClickListener;
        this.currentUserUid = currentUserUid;
    }

    /** Re-binds the uid once the ViewModel is available (fragment construction order). */
    public void updateCurrentUserUid(@Nullable String uid) {
        if (!Objects.equals(currentUserUid, uid)) {
            this.currentUserUid = uid;
            notifyDataSetChanged();
        }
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
        holder.bind(getItem(position), reportClickListener, withdrawClickListener, currentUserUid);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivThumbnail;
        private final TextView tvLocation;
        private final TextView tvCategory;
        private final TextView tvWaterLoss;
        private final Chip chipStatus;
        private final MaterialButton btnWithdraw;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.ivReportThumbnail);
            tvLocation = itemView.findViewById(R.id.tvReportLocation);
            tvCategory = itemView.findViewById(R.id.tvReportCategory);
            tvWaterLoss = itemView.findViewById(R.id.tvReportWaterLoss);
            chipStatus = itemView.findViewById(R.id.chipReportStatus);
            btnWithdraw = itemView.findViewById(R.id.btnWithdrawReport);
        }

        void bind(@NonNull DefectReport report,
                  @NonNull OnReportClickListener listener,
                  @Nullable OnWithdrawClickListener withdrawListener,
                  @Nullable String currentUserUid) {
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

            // Withdraw only the user's own still-pending reports; subscribed or
            // already-actioned reports are locked
            boolean withdrawable = withdrawListener != null
                    && currentUserUid != null
                    && currentUserUid.equals(report.getReporterUid())
                    && report.getTicketStatus() == TicketStatus.PENDING;
            btnWithdraw.setVisibility(withdrawable ? View.VISIBLE : View.GONE);
            btnWithdraw.setOnClickListener(v -> {
                if (withdrawListener != null) {
                    withdrawListener.onWithdrawClick(report);
                }
            });

            itemView.setOnClickListener(v -> listener.onReportClick(report));
        }
    }
}
