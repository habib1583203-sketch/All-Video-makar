package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.GeneratedPostBundle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareHelper {
    private var activeToast: Toast? = null

    fun copyToClipboard(
        context: Context,
        label: String,
        text: String,
        view: View? = null
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))

        // Tactile confirmation without requiring the VIBRATE permission
        view?.let { targetView ->
            val feedbackConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            targetView.performHapticFeedback(feedbackConstant)
        }

        // Replace any queued toast immediately so rapid copy taps feel responsive
        activeToast?.cancel()
        activeToast = Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).also {
            it.show()
        }
    }

    fun shareText(context: Context, title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Share post"))
    }

    fun buildExportFileName(bundle: GeneratedPostBundle): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(bundle.createdAtMs))
        val prefix = if (bundle.postsByPlatform.size > 1) {
            "social_posts"
        } else {
            "${bundle.primaryPlatform.id}_post"
        }
        return "${prefix}_${stamp}_v${bundle.variantNumber}.txt"
    }

    fun formatExportDocument(bundle: GeneratedPostBundle): String = buildString {
        val formattedDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(Date(bundle.createdAtMs))
        appendLine("Social Post Maker AI")
        appendLine("Version: ${bundle.variantNumber}")
        appendLine("Language: ${bundle.language.displayName}")
        appendLine("Created: $formattedDate")
        if (bundle.userIdea.isNotBlank()) {
            appendLine("Idea: ${bundle.userIdea}")
        }
        appendLine()
        appendLine("====================")
        appendLine()
        append(bundle.formatAllPlatformsForSharing())
        appendLine()
    }.trim()

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open destination file for writing.")
        stream.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    fun shareTextFile(context: Context, fileName: String, content: String): Result<Unit> = runCatching {
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val exportFile = File(sharedDir, fileName)
        exportFile.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share text file"))
    }

    fun shareToWhatsApp(context: Context, body: String) {
        val pm = context.packageManager
        val whatsAppPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

        if (whatsAppPackage != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(whatsAppPackage)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Fall back to system share chooser
            }
        }

        activeToast?.cancel()
        activeToast = Toast.makeText(
            context,
            "WhatsApp not found — opening share menu",
            Toast.LENGTH_SHORT
        ).also { it.show() }
        shareText(context, "Social Post", body)
    }
}

