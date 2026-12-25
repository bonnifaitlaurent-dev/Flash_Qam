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
        val seenBaseNames = mutableSetOf<String>()

        fun processMetadataContent(content: String, mdFileName: String) {
            if (content.isBlank()) return
            val metadata = com.example.flash_qam.optics.MetadataParser.parse(content, mdFileName)
            if (metadata != null && !seenFileNames.contains(metadata.mdFileName)) {
                result.add(metadata)
                seenFileNames.add(metadata.mdFileName)
                seenBaseNames.add(metadata.baseName)
            }
        }

        fun processAcquisitionAnchor(cleanName: String, grpName: String? = null, videoName: String? = null) {
            val mdFileName = "${cleanName}-MD.txt"
            val grpFileName = grpName ?: "${cleanName}-GRP.dat"
            val videoFileName = videoName ?: "${cleanName}-VID.mp4"

            if (!seenFileNames.contains(mdFileName) && !seenBaseNames.contains(cleanName)) {
                val versionRegex = Regex("(.*?)(_v\\d+)?$")
                val match = versionRegex.matchEntire(cleanName)
                val baseName = match?.groupValues?.get(1) ?: cleanName
                val versionSuffix = match?.groupValues?.get(2) ?: ""

                val fallbackMetadata = com.example.flash_qam.model.AcquisitionMetadata(
                    baseName = baseName,
                    versionSuffix = versionSuffix,
                    mdFileName = mdFileName,
                    timestampStr = cleanName,
                    videoFileName = videoFileName,
                    grpFileName = grpFileName,
                    pitchDeg = null,
                    rollDeg = null,
                    fovHDegrees = null,
                    fovVDegrees = null,
                    waterDistanceMeters = 1.5f,
                    waterHeightMeters = -999.0f,
                    comment = "Acquisition détectée"
                )
                result.add(fallbackMetadata)
                seenFileNames.add(mdFileName)
                seenBaseNames.add(cleanName)
            }
        }

        // 1. Direct File System check across all possible directories
        val possibleDirs = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Flash_Qam"),
            File(Environment.getExternalStorageDirectory(), "Download/Flash_Qam"),
            File("/storage/emulated/0/Download/Flash_Qam")
        )

        for (dir in possibleDirs) {
            try {
                if (dir.exists() && dir.isDirectory) {
                    val files = dir.listFiles()
                    files?.filter { it.name.endsWith("-MD.txt") }?.forEach { file ->
                        try {
                            val content = file.readText(Charsets.UTF_8)
                            processMetadataContent(content, file.name)
                        } catch (e: Exception) {
                            Log.e(TAG, "Erreur lecture metadata ${file.name}: ${e.message}")
                        }
                    }
                    files?.filter { it.name.endsWith("-GRP.dat") }?.forEach { file ->
                        processAcquisitionAnchor(file.name.substringBefore("-GRP"), grpName = file.name)
                    }
                    files?.filter { it.name.endsWith("-VID.mp4") || it.name.endsWith(".mp4") }?.forEach { file ->
                        if (file.name.contains("-VID")) {
                            processAcquisitionAnchor(file.name.substringBefore("-VID"), videoName = file.name)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur accès dossier direct ${dir.absolutePath}: ${e.message}", e)
            }
        }

        // 2. MediaStore Video Anchor (PISTE 2) - 100% accessible via READ_MEDIA_VIDEO / CAMERA permissions
        try {
            val videoCollections = mutableListOf<Uri>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                videoCollections.add(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY))
            }
            videoCollections.add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)

            for (collectionUri in videoCollections.distinct()) {
                try {
                    val projection = arrayOf(
                        MediaStore.MediaColumns._ID,
                        MediaStore.MediaColumns.DISPLAY_NAME
                    )
                    context.contentResolver.query(collectionUri, projection, null, null, null)?.use { cursor ->
                        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (nameCol != -1) {
                            while (cursor.moveToNext()) {
                                val displayName = cursor.getString(nameCol) ?: continue
                                if (displayName.contains("-VID.mp4")) {
                                    val cleanName = displayName.substringBefore("-VID")
                                    processAcquisitionAnchor(cleanName, videoName = displayName)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Erreur MediaStore Video query $collectionUri: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur globale MediaStore Video: ${e.message}")
        }

        // 3. MediaStore Downloads WITHOUT SQL WILDCARDS (PISTE 1) - Filter in Kotlin
        try {
            val downloadsCollections = mutableListOf<Uri>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                downloadsCollections.add(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY))
                downloadsCollections.add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }

            for (collectionUri in downloadsCollections.distinct()) {
                try {
                    val projection = arrayOf(
                        MediaStore.MediaColumns._ID,
                        MediaStore.MediaColumns.DISPLAY_NAME
                    )
                    context.contentResolver.query(collectionUri, projection, null, null, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)

                        if (idCol != -1 && nameCol != -1) {
                            while (cursor.moveToNext()) {
                                val displayName = cursor.getString(nameCol) ?: continue
                                val id = cursor.getLong(idCol)

                                if (displayName.endsWith("-MD.txt")) {
                                    if (!seenFileNames.contains(displayName)) {
                                        val fileUri = android.content.ContentUris.withAppendedId(collectionUri, id)
                                        try {
                                            context.contentResolver.openInputStream(fileUri)?.use { isStream ->
                                                val content = isStream.bufferedReader(Charsets.UTF_8).readText()
                                                processMetadataContent(content, displayName)
                                            }
                                        } catch (e: Exception) {
                                            Log.e(TAG, "Erreur flux MediaStore $displayName: ${e.message}")
                                        }
                                    }
                                } else if (displayName.endsWith("-GRP.dat")) {
                                    val cleanName = displayName.substringBefore("-GRP")
                                    processAcquisitionAnchor(cleanName, grpName = displayName)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Erreur MediaStore Downloads query $collectionUri: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur globale MediaStore Downloads: ${e.message}")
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
