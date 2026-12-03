package com.vixo.tv

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var rvVideos: RecyclerView
    private lateinit var tvVideoCount: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var tvCurrentFolder: TextView
    private lateinit var etSearch: EditText

    private var allVideos = mutableListOf<VideoItem>()
    private var filteredVideos = mutableListOf<VideoItem>()
    private lateinit var adapter: VideoAdapter

    private var currentFolder: String? = null
    private var currentSort: SortOption = SortOption.DATE_DESC
    private var showHidden = false

    enum class SortOption(val label: String) {
        NAME_ASC("Name A-Z"), NAME_DESC("Name Z-A"),
        DATE_DESC("Newest first"), DATE_ASC("Oldest first"),
        SIZE_DESC("Largest first"), DURATION_DESC("Longest first")
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) loadVideos()
        else {
            tvEmpty.visibility = View.VISIBLE
            tvEmpty.text = "Storage permission needed\nTap refresh to try again"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvVideos = findViewById(R.id.rvVideos)
        tvVideoCount = findViewById(R.id.tvVideoCount)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvCurrentFolder = findViewById(R.id.tvCurrentFolder)
        etSearch = findViewById(R.id.etSearch)

        rvVideos.layoutManager = LinearLayoutManager(this)
        adapter = VideoAdapter(filteredVideos,
            onClick = { video, position ->
                val playlist = filteredVideos.map { it.uri.toString() }
                startActivity(Intent(this, PlayerActivity::class.java).apply {
                    putExtra("video_uri", video.uri.toString())
                    putExtra("video_title", video.title)
                    putExtra("video_id", video.id)
                    putExtra("playlist", ArrayList(playlist))
                    putExtra("playlist_index", position)
                })
            },
            onLongClick = { video, position -> showVideoOptions(video, position) }
        )
        rvVideos.adapter = adapter

        findViewById<ImageButton>(R.id.btnRefresh).setOnClickListener { checkPermissionAndLoad() }
        findViewById<ImageButton>(R.id.btnSearch).setOnClickListener { toggleSearch() }
        findViewById<ImageButton>(R.id.btnFolder).setOnClickListener { showFolderPicker() }
        findViewById<ImageButton>(R.id.btnSort).setOnClickListener { showSortPicker() }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { applyFilters() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        checkPermissionAndLoad()
    }

    private fun showVideoOptions(video: VideoItem, position: Int) {
        val options = mutableListOf<String>()
        options.add("ℹ️ Details")
        options.add("✏️ Rename")
        options.add("📤 Share")
        options.add("🗑️ Delete")
        if (PrivateFolderManager.hasPin(this)) {
            options.add("🔒 Hide folder")
        }

        AlertDialog.Builder(this)
            .setTitle(video.title)
            .setItems(options.toTypedArray()) { dialog, which ->
                when (which) {
                    0 -> showVideoDetails(video)
                    1 -> showRenameDialog(video)
                    2 -> shareVideo(video)
                    3 -> confirmDelete(video)
                    4 -> hideVideo(video)
                }
                dialog.dismiss()
            }
            .show()
    }

    private fun showVideoDetails(video: VideoItem) {
        val details = buildString {
            appendLine("Name: ${video.title}")
            appendLine("Folder: ${video.folderName}")
            appendLine("Duration: ${formatDuration(video.duration)}")
            appendLine("Size: ${formatSize(video.size)}")
            appendLine("Path: ${video.path ?: "N/A"}")
            append("ID: ${video.id}")
        }
        AlertDialog.Builder(this)
            .setTitle("Video Details")
            .setMessage(details)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showRenameDialog(video: VideoItem) {
        val input = EditText(this).apply {
            setText(video.title)
            setSelection(text.length)
        }
        AlertDialog.Builder(this)
            .setTitle("Rename Video")
            .setView(input)
            .setPositiveButton("Rename") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotBlank() && newName != video.title) {
                    val values = android.content.ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, newName)
                    }
                    val updated = contentResolver.update(video.uri, values, null, null)
                    if (updated > 0) {
                        Toast.makeText(this, "Renamed", Toast.LENGTH_SHORT).show()
                        loadVideos()
                    } else {
                        Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun shareVideo(video: VideoItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, video.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share video"))
    }

    private fun confirmDelete(video: VideoItem) {
        AlertDialog.Builder(this)
            .setTitle("Delete Video")
            .setMessage("Are you sure you want to delete \"${video.title}\"?")
            .setPositiveButton("Delete") { _, _ ->
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pendingIntent = MediaStore.createDeleteRequest(
                            contentResolver, listOf(video.uri)
                        )
                        startIntentSenderForResult(pendingIntent.intentSender, 1001, null, 0, 0, 0)
                    } else {
                        val deleted = contentResolver.delete(video.uri, null, null)
                        if (deleted > 0) {
                            Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show()
                            loadVideos()
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "Delete failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun hideVideo(video: VideoItem) {
        PrivateFolderManager.hideFolder(this, video.folderName)
        Toast.makeText(this, "Folder \"${video.folderName}\" hidden", Toast.LENGTH_SHORT).show()
        applyFilters()
    }

    private fun toggleSearch() {
        etSearch.visibility = if (etSearch.visibility == View.GONE) View.VISIBLE else View.GONE
        if (etSearch.visibility == View.GONE) { etSearch.text.clear() }
    }

    private fun showSortPicker() {
        val options = SortOption.values().map { it.label }.toTypedArray()
        val currentIndex = SortOption.values().indexOf(currentSort)
        AlertDialog.Builder(this)
            .setTitle("Sort by")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                currentSort = SortOption.values()[which]
                applyFilters()
                dialog.dismiss()
            }
            .show()
    }

    private fun showFolderPicker() {
        val hiddenFolders = PrivateFolderManager.getHiddenFolders(this)
        val folders = allVideos.map { it.folderName }.distinct().sorted()
        val visibleFolders = if (showHidden) folders else folders.filter { it !in hiddenFolders }
        val items = mutableListOf("All folders")
        items.addAll(visibleFolders)
        if (hiddenFolders.isNotEmpty()) {
            items.add(if (showHidden) "🔓 Hide private folders" else "🔒 Show private folders")
        }
        val currentIndex = if (currentFolder == null) 0 else visibleFolders.indexOf(currentFolder) + 1

        AlertDialog.Builder(this)
            .setTitle("Select folder")
            .setSingleChoiceItems(items.toTypedArray(), currentIndex) { dialog, which ->
                if (which == 0) {
                    currentFolder = null
                } else if (which == items.size - 1 && hiddenFolders.isNotEmpty()) {
                    if (showHidden) {
                        showHidden = false
                        currentFolder = null
                        applyFilters()
                    } else {
                        showPinDialog { success ->
                            if (success) {
                                showHidden = true
                                applyFilters()
                            }
                        }
                    }
                } else {
                    currentFolder = visibleFolders[which - 1]
                }
                applyFilters()
                dialog.dismiss()
            }
            .show()
    }

    private fun showPinDialog(onSuccess: (Boolean) -> Unit) {
        if (!PrivateFolderManager.hasPin(this)) {
            onSuccess(true)
            return
        }
        val input = EditText(this).apply {
            hint = "Enter PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Private Folders")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                onSuccess(PrivateFolderManager.verifyPin(this, input.text.toString()))
            }
            .setNegativeButton("Cancel") { _, _ -> onSuccess(false) }
            .show()
    }

    private fun applyFilters() {
        var result = allVideos.toList()
        val hiddenFolders = PrivateFolderManager.getHiddenFolders(this)

        if (!showHidden) {
            result = result.filter { it.folderName !in hiddenFolders }
        }

        currentFolder?.let { folder ->
            result = result.filter { it.folderName == folder }
        }

        val query = etSearch.text.toString()
        if (query.isNotBlank()) {
            result = result.filter { it.title.contains(query, ignoreCase = true) }
        }

        result = when (currentSort) {
            SortOption.NAME_ASC -> result.sortedBy { it.title.lowercase() }
            SortOption.NAME_DESC -> result.sortedByDescending { it.title.lowercase() }
            SortOption.DATE_DESC -> result.sortedByDescending { it.dateAdded }
            SortOption.DATE_ASC -> result.sortedBy { it.dateAdded }
            SortOption.SIZE_DESC -> result.sortedByDescending { it.size }
            SortOption.DURATION_DESC -> result.sortedByDescending { it.duration }
        }

        filteredVideos.clear()
        filteredVideos.addAll(result)
        adapter.notifyDataSetChanged()

        tvVideoCount.text = "${filteredVideos.size} videos"
        tvCurrentFolder.text = currentFolder?.let { "📁 $it" } ?: ""
        tvEmpty.visibility = if (filteredVideos.isEmpty()) View.VISIBLE else View.GONE
        rvVideos.visibility = if (filteredVideos.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun checkPermissionAndLoad() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_VIDEO
        else Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED)
            loadVideos()
        else requestPermissionLauncher.launch(permission)
    }

    private fun loadVideos() {
        allVideos.clear()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED
        )
        contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection,
            null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = android.net.Uri.withAppendedPath(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id.toString()
                )
                allVideos.add(VideoItem(
                    id,
                    cursor.getString(nameCol) ?: "Unknown",
                    cursor.getLong(durCol),
                    cursor.getLong(sizeCol),
                    uri,
                    cursor.getString(dataCol),
                    cursor.getString(bucketCol) ?: "Unknown",
                    cursor.getLong(dateCol) * 1000
                ))
            }
        }
        applyFilters()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            Toast.makeText(this, "Video deleted", Toast.LENGTH_SHORT).show()
            loadVideos()
        }
    }

    private fun formatDuration(ms: Long): String {
        val h = ms / 3600000
        val m = (ms % 3600000) / 60000
        val s = (ms % 60000) / 1000
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format("%.1f GB", bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> String.format("%.1f MB", bytes / 1_000_000.0)
        else -> String.format("%.0f KB", bytes / 1000.0)
    }
}