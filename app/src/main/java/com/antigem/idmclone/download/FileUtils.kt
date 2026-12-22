package com.antigem.idmclone.download

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.antigem.idmclone.util.formatBytes
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.security.MessageDigest

/** A download target. SAF targets cannot do random access, so they always use single-part mode. */
sealed interface Destination {
    val path: String
    val supportsRandomAccess: Boolean
    fun length(): Long
    fun inputStream(): InputStream
    fun openOutput(append: Boolean): OutputStream
    fun randomAccess(): RandomAccessFile?
    fun shareUri(context: Context): Uri
}

class FileDestination(val file: File) : Destination {
    override val path: String get() = file.absolutePath
    override val supportsRandomAccess: Boolean = true
    override fun length(): Long = if (file.exists()) file.length() else 0L
    override fun inputStream(): InputStream = FileInputStream(file)
    override fun openOutput(append: Boolean): OutputStream = FileOutputStream(file, append)
    override fun randomAccess(): RandomAccessFile = RandomAccessFile(file, "rw")
    override fun shareUri(context: Context): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

class SafDestination(private val context: Context, val uri: Uri) : Destination {
    private val doc: DocumentFile? get() = DocumentFile.fromSingleUri(context, uri)

    override val path: String get() = uri.toString()
    override val supportsRandomAccess: Boolean = false
    override fun length(): Long = doc?.length() ?: 0L
    override fun inputStream(): InputStream =
        context.contentResolver.openInputStream(uri) ?: error("Cannot open $uri")
    override fun openOutput(append: Boolean): OutputStream =
        context.contentResolver.openOutputStream(uri, if (append) "wa" else "wt")
            ?: error("Cannot write $uri")
    override fun randomAccess(): RandomAccessFile? = null
    override fun shareUri(context: Context): Uri = uri
}

object FileUtils {
    fun sanitize(name: String): String {
        val cleaned = name.map {
            if (it.isISOControl() || it in "/\\:*?\"<>|") '_' else it
        }.joinToString("").trim('.', ' ')
        return cleaned.ifBlank { "download" }
    }

    fun fileNameFromUrl(url: String): String {
        val segment = runCatching { Uri.parse(url).lastPathSegment }.getOrNull().orEmpty()
        val decoded = runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)
        return sanitize(decoded.ifBlank { "download" })
    }

    fun mimeTypeFor(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun defaultFolder(context: Context): File {
        val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        } else {
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }
        dir.mkdirs()
        return dir
    }

    fun createDestination(
        context: Context,
        treeUriString: String?,
        fileName: String,
        mimeType: String?
    ): Destination {
        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val tree = DocumentFile.fromTreeUri(context, Uri.parse(treeUriString))
                val mime = mimeType ?: mimeTypeFor(fileName)
                val doc = tree?.findFile(fileName) ?: tree?.createFile(mime, fileName)
                if (doc != null) return SafDestination(context, doc.uri)
            }
        }
        val file = File(defaultFolder(context), fileName)
        if (file.exists() && file.isDirectory) file.delete()
        return FileDestination(file)
    }

    fun delete(context: Context, path: String) {
        runCatching {
            if (path.startsWith("content://")) {
                DocumentFile.fromSingleUri(context, Uri.parse(path))?.delete()
            } else {
                File(path).delete()
            }
        }
    }

    fun checksum(context: Context, destination: Destination, algorithm: String = "MD5"): String? =
        runCatching {
            val digest = MessageDigest.getInstance(algorithm)
            destination.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                var n: Int
                while (input.read(buf).also { n = it } != -1) digest.update(buf, 0, n)
            }
            digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }.getOrNull()

    /** Make a human label for the configured folder. */
    fun folderLabel(context: Context, treeUriString: String?): String = when {
        treeUriString.isNullOrBlank() -> defaultFolder(context).absolutePath
        else -> runCatching {
            DocumentFile.fromTreeUri(context, Uri.parse(treeUriString))?.name
        }.getOrNull() ?: "SD card"
    }

    fun readableSize(length: Long): String = formatBytes(length)
}
