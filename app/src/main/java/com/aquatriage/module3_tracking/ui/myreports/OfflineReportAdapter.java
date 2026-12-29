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
import com.aquatriage.module3_tracking.data.local.OfflineReportEntity;
import com.aquatriage.module3_tracking.model.TicketStatus;
import com.aquatriage.module3_tracking.ui.common.StatusChipHelper;

import java.io.File;
import java.util.Objects;

/**
 * RecyclerView adapter for locally queued Room SQLite reports awaiting sync.
 */
public class OfflineReportAdapter extends ListAdapter<OfflineReportEntity, OfflineReportAdapter.ViewHolder> {

    public interface OnRetryClickListener {
        void onRetryClick(@NonNull OfflineReportEntity entity);
    }

    public interface OnDiscardClickListener {
        void onDiscardClick(@NonNull OfflineReportEntity entity);
    }

    private final OnRetryClickListener retryClickListener;
    private final OnDiscardClickListener discardClickListener;

    public OfflineReportAdapter(@NonNull OnRetryClickListener retryClickListener) {
        this(retryClickListener, null);
    }

    public OfflineReportAdapter(@NonNull OnRetryClickListener retryClickListener,
                                @Nullable OnDiscardClickListener discardClickListener) {
        super(DIFF_CALLBACK);
        this.retryClickListener = retryClickListener;
        this.discardClickListener = discardClickListener;
    }

    private static final DiffUtil.ItemCallback<OfflineReportEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<OfflineReportEntity>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull OfflineReportEntity oldItem,
                        @NonNull OfflineReportEntity newItem
                ) {
                    return oldItem.getLocalId() == newItem.getLocalId();
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull OfflineReportEntity oldItem,
                        @NonNull OfflineReportEntity newItem
                ) {
                    return oldItem.getUpdatedAt() == newItem.getUpdatedAt()
                            && Objects.equals(oldItem.getSyncState(), newItem.getSyncState())
                            && Objects.equals(oldItem.getLastError(), newItem.getLastError())
                            && Objects.equals(oldItem.getLocationLabel(), newItem.getLocationLabel());
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_offline_report, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), retryClickListener, discardClickListener);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivThumbnail;
        private final TextView tvLocation;
        private final TextView tvFault;
        private final TextView tvMeta;
        private final Chip chipPendingSync;
        private final MaterialButton btnRetryNow;
        private final MaterialButton btnDiscard;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.ivOfflineThumbnail);
            tvLocation = itemView.findViewById(R.id.tvOfflineLocation);
            tvFault = itemView.findViewById(R.id.tvOfflineFault);
            tvMeta = itemView.findViewById(R.id.tvOfflineMeta);
            chipPendingSync = itemView.findViewById(R.id.chipPendingSync);
            btnRetryNow = itemView.findViewById(R.id.btnRetryNow);
            btnDiscard = itemView.findViewById(R.id.btnDiscardOffline);
        }

        void bind(@NonNull OfflineReportEntity entity,
                  @NonNull OnRetryClickListener listener,
                  @Nullable OnDiscardClickListener discardListener) {
            tvLocation.setText(entity.getDisplayLocation());
            tvFault.setText(!TextUtils.isEmpty(entity.getFaultCategory())
                    ? entity.getFaultCategory()
                    : itemView.getContext().getString(R.string.status_pending_sync));

            if (OfflineReportEntity.SYNC_STATE_SYNCING.equals(entity.getSyncState())) {
                tvMeta.setText(R.string.sync_retry_enqueued);
                btnRetryNow.setEnabled(false);
            } else if (OfflineReportEntity.SYNC_STATE_FAILED.equals(entity.getSyncState())
                    && !TextUtils.isEmpty(entity.getLastError())) {
                tvMeta.setText(entity.getLastError());
                btnRetryNow.setEnabled(true);
            } else {
                tvMeta.setText(R.string.sync_queued_msg);
                btnRetryNow.setEnabled(true);
            }

            StatusChipHelper.bind(chipPendingSync, TicketStatus.PENDING_SYNC);

            String localPath = entity.getDoorSignLocalPath();
            if (!TextUtils.isEmpty(localPath)) {
                Glide.with(ivThumbnail)
                        .load(new File(localPath))
                        .placeholder(R.drawable.ic_water_drop)
                        .error(R.drawable.ic_water_drop)
                        .centerCrop()
                        .into(ivThumbnail);
            } else {
                ivThumbnail.setImageResource(R.drawable.ic_water_drop);
            }

            btnRetryNow.setOnClickListener(v -> listener.onRetryClick(entity));

            // Discard only before upload starts; a syncing report is already on its way
            boolean discardable = discardListener != null
                    && !OfflineReportEntity.SYNC_STATE_SYNCING.equals(entity.getSyncState());
            btnDiscard.setVisibility(discardable ? View.VISIBLE : View.GONE);
            btnDiscard.setOnClickListener(v -> {
                if (discardListener != null) {
                    discardListener.onDiscardClick(entity);
                }
            });
        }
    }
}
