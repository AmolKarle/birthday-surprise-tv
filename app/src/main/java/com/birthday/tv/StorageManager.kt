package com.birthday.tv

import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.InputStream
import java.io.File
import android.os.storage.StorageManager as AndroidStorageManager

class StorageManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("birthday_storage", Context.MODE_PRIVATE)
    companion object {
        const val SOURCE_BUILT_IN = "built_in"
        const val SOURCE_USB = "usb"
        const val KEY_SOURCE = "media_source"
        const val KEY_USB_URI = "usb_folder_uri"
    }
    fun getSource(): String = prefs.getString(KEY_SOURCE, SOURCE_BUILT_IN) ?: SOURCE_BUILT_IN
    fun isUsbSelected(): Boolean = getSource() == SOURCE_USB
    fun useBuiltInStorage() { prefs.edit().putString(KEY_SOURCE, SOURCE_BUILT_IN).apply() }
    fun saveUsbFolder(uri: Uri): Boolean {
        return try {
            appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val folder = DocumentFile.fromTreeUri(appContext, uri)
            if (folder == null || !folder.isDirectory || !folder.canRead()) return false
            prefs.edit().putString(KEY_USB_URI, uri.toString()).putString(KEY_SOURCE, SOURCE_USB).commit()
        } catch (_: Exception) { false }
    }
    fun getUsbUri(): Uri? = prefs.getString(KEY_USB_URI, null)?.let { Uri.parse(it) }
    fun usbVolumes(): List<File> {
        val manager = appContext.getSystemService(AndroidStorageManager::class.java)
        return manager.storageVolumes.filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }.mapNotNull { it.directory }.filter { it.isDirectory }
    }
    fun saveDirectFolder(folder: File): Boolean {
        if (!folder.isDirectory || !folder.canRead()) return false
        return prefs.edit().putString(KEY_USB_URI, Uri.fromFile(folder).toString()).putString(KEY_SOURCE, SOURCE_USB).commit()
    }
    fun getUsbRoot(): DocumentFile? {
        return try {
            val uri = getUsbUri() ?: return null
            (if (uri.scheme == "file") DocumentFile.fromFile(File(uri.path ?: return null)) else DocumentFile.fromTreeUri(appContext, uri))?.takeIf { it.exists() && it.isDirectory && it.canRead() }
        } catch (_: Exception) { null }
    }
    fun isUsbAccessible(): Boolean = getUsbRoot() != null
    fun getFolderName(): String = if (isUsbSelected()) getUsbRoot()?.name ?: "USB unavailable" else "Built-in assets"
    private fun findUsbFile(path: String): DocumentFile? {
        var current = getUsbRoot() ?: return null
        val parts = path.split("/").filter { it.isNotBlank() }
        if (parts.any { it == ".." || it == "." }) return null
        for (part in parts) current = current.findFile(part) ?: return null
        return current
    }
    fun listFiles(folder: String, extensions: Set<String>): List<String> {
        return try {
            val names = if (isUsbSelected()) {
                val directory = findUsbFile(folder) ?: return emptyList()
                directory.listFiles().filter { it.isFile && it.canRead() }.mapNotNull { it.name }
            } else appContext.assets.list(folder).orEmpty().toList()
            names.filter { it.substringAfterLast(".").lowercase() in extensions }.sorted().map { "$folder/$it" }
        } catch (_: Exception) { emptyList() }
    }
    fun openInputStream(path: String): InputStream? {
        return try {
            if (isUsbSelected()) {
                val file = findUsbFile(path) ?: return null
                if (file.uri.scheme == "file") File(file.uri.path!!).inputStream() else appContext.contentResolver.openInputStream(file.uri)
            } else appContext.assets.open(path)
        } catch (_: Exception) { null }
    }
    fun openMediaDescriptor(path: String): AssetFileDescriptor? {
        return try {
            if (isUsbSelected()) {
                val file = findUsbFile(path) ?: return null
                if (file.uri.scheme == "file") AssetFileDescriptor(android.os.ParcelFileDescriptor.open(File(file.uri.path!!), android.os.ParcelFileDescriptor.MODE_READ_ONLY), 0, file.length()) else appContext.contentResolver.openAssetFileDescriptor(file.uri, "r")
            } else appContext.assets.openFd(path)
        } catch (_: Exception) { null }
    }
    fun readText(path: String): String? = try {
        openInputStream(path)?.bufferedReader()?.use { it.readText() }
    } catch (_: Exception) { null }
    fun validateStorage(): List<String> {
        if (isUsbSelected() && !isUsbAccessible()) return listOf("USB folder is unavailable. Connect the pen drive and select it again.")
        if (listFiles("photos", setOf("jpg","jpeg","png","webp")).isEmpty() &&
            listFiles("videos", setOf("mp4","m4v","webm")).isEmpty()) return listOf("No supported photos or videos found.")
        return emptyList()
    }
}
