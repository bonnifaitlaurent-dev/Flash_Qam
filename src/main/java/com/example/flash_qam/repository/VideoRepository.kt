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
}
