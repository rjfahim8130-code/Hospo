package com.vixo.tv

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class VideoAdapter(
    private val videos: List<VideoItem>,
    private val onClick: (VideoItem, Int) -> Unit,
    private val onLongClick: (VideoItem, Int) -> Unit
) : RecyclerView.Adapter<VideoAdapter.VideoViewHolder>() {

    private val thumbExecutor = Executors.newFixedThreadPool(4)

    class VideoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val thumbnail: ImageView = view.findViewById(R.id.ivThumbnail)
        val title: TextView = view.findViewById(R.id.tvTitle)
        val duration: TextView = view.findViewById(R.id.tvDuration)
        val size: TextView = view.findViewById(R.id.tvSize)
        val folder: TextView = view.findViewById(R.id.tvFolder)
        val favIcon: ImageView = view.findViewById(R.id.ivFav)
        val progressBar: ProgressBar = view.findViewById(R.id.pbWatchProgress)
        val watchedLabel: TextView = view.findViewById(R.id.tvWatchedLabel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_video, parent, false)
        return VideoViewHolder(view)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        val video = videos[position]
        holder.title.text = video.title
        holder.duration.text = formatDuration(video.duration)
        holder.size.text = formatSize(video.size)
        holder.folder.text = video.folderName
        holder.thumbnail.setImageResource(R.drawable.ic_video_placeholder)

        loadThumbnail(holder, video, position)

        val prefs = holder.itemView.context.getSharedPreferences("vixo_favs", Context.MODE_PRIVATE)
        holder.favIcon.visibility = if (prefs.getBoolean("fav_${video.id}", false)) View.VISIBLE else View.GONE

        val progress = WatchHistoryManager.getProgressPercent(
            holder.itemView.context, video.id, video.duration
        )
        if (progress in 1..99) {
            holder.progressBar.visibility = View.VISIBLE
            holder.progressBar.progress = progress
            holder.watchedLabel.visibility = View.VISIBLE
            holder.watchedLabel.text = "${progress}% watched"
        } else {
            holder.progressBar.visibility = View.GONE
            holder.watchedLabel.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { onClick(video, position) }
        holder.itemView.setOnLongClickListener {
            onLongClick(video, position)
            true
        }
    }

    private fun loadThumbnail(holder: VideoViewHolder, video: VideoItem, position: Int) {
        thumbExecutor.execute {
            var bitmap: Bitmap? = null
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    bitmap = holder.itemView.context.contentResolver.loadThumbnail(
                        video.uri, Size(320, 180), null
                    )
                } else {
                    val path = video.path
                    if (path != null) {
                        @Suppress("DEPRECATION")
                        bitmap = ThumbnailUtils.createVideoThumbnail(
                            path, MediaStore.Video.Thumbnails.MINI_KIND
                        )
                    }
                }
            } catch (_: Exception) { }

            if (bitmap != null) {
                holder.itemView.post {
                    if (holder.bindingAdapterPosition == position) {
                        holder.thumbnail.setImageBitmap(bitmap)
                    }
                }
            }
        }
    }

    override fun getItemCount() = videos.size

    private fun formatDuration(ms: Long): String {
        val h = TimeUnit.MILLISECONDS.toHours(ms)
        val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format("%.1f GB", bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> String.format("%.1f MB", bytes / 1_000_000.0)
        else -> String.format("%.0f KB", bytes / 1000.0)
    }
}
