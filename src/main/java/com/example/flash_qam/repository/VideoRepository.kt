package com.example.flash_qam.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File

class VideoRepository(private val context: Context) {

    companion object {
        private const val TAG = "VideoRepository"
        private const val RELATIVE_SUBDIRECTORY = "Download/Flash_Qam"
    }

    fun getPrivateTempVideoFile(fileName: String = "calib_temp.mp4"): File {
        val file = File(context.cacheDir, fileName)
        if (file.exists()) {
            file.delete()
        }
        return file
    }

    fun preparePendingVideoOutputOptions(tempName: String): Pair<Uri, ContentValues> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, tempName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_SUBDIRECTORY)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        return Pair(collection, values)
    }

    fun saveDatFile(fileName: String, content: String): Boolean {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_SUBDIRECTORY)
            }
            val contentUri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            return try {
                val uri = resolver.insert(contentUri, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { os ->
                        os.write(content.toByteArray(Charsets.UTF_8))
                    }
                    Log.i(TAG, "Fichier DAT enregistré avec succès dans MediaStore: $fileName")
                    true
                } else false
            } catch (e: Exception) {
                Log.e(TAG, "Erreur enregistrement DAT MediaStore: ${e.message}", e)
                false
            }
        } else {
            return try {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Flash_Qam")
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val datFile = File(dir, fileName)
                datFile.writeText(content, Charsets.UTF_8)

                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(datFile.absolutePath),
                    arrayOf("application/octet-stream")
                ) { path, uri ->
                    Log.i(TAG, "Fichier DAT scanné dans MediaStore: $path -> $uri")
                }

                Log.i(TAG, "Fichier DAT enregistré avec succès : ${datFile.absolutePath}")
                true
            } catch (e: Exception) {
                Log.e(TAG, "Erreur enregistrement DAT: ${e.message}", e)
                false
            }
        }
    }

    fun saveMetadataFile(fileName: String, content: String): Boolean {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_SUBDIRECTORY)
            }
            val contentUri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            return try {
                val uri = resolver.insert(contentUri, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { os ->
                        os.write(content.toByteArray(Charsets.UTF_8))
                    }
                    Log.i(TAG, "Fichier Metadata TXT enregistré avec succès dans MediaStore: $fileName")
                    true
                } else false
            } catch (e: Exception) {
                Log.e(TAG, "Erreur enregistrement Metadata TXT MediaStore: ${e.message}", e)
                false
            }
        } else {
            return try {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Flash_Qam")
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val mdFile = File(dir, fileName)
                mdFile.writeText(content, Charsets.UTF_8)

                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(mdFile.absolutePath),
                    arrayOf("text/plain")
                ) { path, uri ->
                    Log.i(TAG, "Fichier Metadata TXT scanné dans MediaStore: $path -> $uri")
                }

                Log.i(TAG, "Fichier Metadata TXT enregistré avec succès : ${mdFile.absolutePath}")
                true
            } catch (e: Exception) {
                Log.e(TAG, "Erreur enregistrement Metadata TXT: ${e.message}", e)
                false
            }
        }
    }

    fun finalizeAndRenameVideo(savedUri: Uri, finalFileName: String): String {
        val resolver = context.contentResolver

        try {
            val updateValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalFileName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
            }

            val rowsUpdated = resolver.update(savedUri, updateValues, null, null)
            if (rowsUpdated > 0) {
                Log.i(TAG, "Vidéo renommée avec succès dans MediaStore: $finalFileName")
                return finalFileName
            } else {
                Log.w(TAG, "Mise à jour MediaStore a renvoyé 0 ligne")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur lors du renommage MediaStore: ${e.message}", e)
        }

        return finalFileName
    }

    fun listMetadataFiles(): List<com.example.flash_qam.model.AcquisitionMetadata> {
        val result = mutableListOf<com.example.flash_qam.model.AcquisitionMetadata>()
        val seenFileNames = mutableSetOf<String>()

        // 1. Direct File System check
        try {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Flash_Qam")
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles { _, name -> name.endsWith("-MD.txt") }?.forEach { file ->
                    val content = file.readText(Charsets.UTF_8)
                    val metadata = com.example.flash_qam.optics.MetadataParser.parse(content, file.name)
                    if (metadata != null) {
                        result.add(metadata)
                        seenFileNames.add(file.name)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error listing metadata files via File system: ${e.message}", e)
        }

        // 2. MediaStore check for API 29+ or supplementary search
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
                val selectionArgs = arrayOf("%-MD.txt")

                context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        val displayName = cursor.getString(nameCol) ?: continue
                        if (!seenFileNames.contains(displayName)) {
                            val id = cursor.getLong(idCol)
                            val uri = android.content.ContentUris.withAppendedId(collection, id)
                            context.contentResolver.openInputStream(uri)?.use { isStream ->
                                val content = isStream.bufferedReader(Charsets.UTF_8).readText()
                                val metadata = com.example.flash_qam.optics.MetadataParser.parse(content, displayName)
                                if (metadata != null) {
                                    result.add(metadata)
                                    seenFileNames.add(displayName)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error listing metadata files via MediaStore: ${e.message}", e)
            }
        }

        return result.sortedByDescending { it.mdFileName }
    }

    fun getNextVersionSuffix(baseName: String): String {
        val allMetadata = listMetadataFiles()
        val matchingVersions = allMetadata
            .filter { it.baseName == baseName }
            .map { meta ->
                if (meta.versionSuffix.isBlank()) {
                    1
                } else {
                    meta.versionSuffix.removePrefix("_v").toIntOrNull() ?: 1
                }
            }

        val maxVersion = matchingVersions.maxOrNull() ?: 1
        val nextVersion = maxVersion + 1
        return "_v$nextVersion"
    }
}
