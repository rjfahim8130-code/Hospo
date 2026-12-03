package com.vixo.tv

import android.net.Uri

data class VideoItem(
    val id: Long,
    val title: String,
    val duration: Long,
    val size: Long,
    val uri: Uri,
    val path: String?,
    val folderName: String = "Unknown",
    val dateAdded: Long = 0L
)