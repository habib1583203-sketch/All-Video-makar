package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast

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
