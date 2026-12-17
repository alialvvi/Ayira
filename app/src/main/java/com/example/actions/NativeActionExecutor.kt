package com.example.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.model.NativeActionType
import com.example.model.PendingNativeAction
import java.net.URLEncoder
import java.util.Locale

object NativeActionExecutor {

    private val knownAppPackages = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "gmail" to "com.google.android.gm",
        "chrome" to "com.android.chrome",
        "maps" to "com.google.android.apps.maps",
        "camera" to "com.android.camera2",
        "calendar" to "com.google.android.calendar",
        "calculator" to "com.google.android.calculator",
        "clock" to "com.google.android.deskclock",
    )

    fun detectActionFromPrompt(prompt: String): PendingNativeAction? {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        // 1. WhatsApp message detection
        if (lower.startsWith("whatsapp ") || lower.contains("send whatsapp") || lower.contains("message on whatsapp")) {
            val digits = Regex("\\+?[0-9]{7,15}").find(trimmed)?.value.orEmpty()
            val body = trimmed
                .replace(Regex("^(send\\s+)?whatsapp(\\s+message)?(\\s+to)?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(digits, "")
                .trim()
                .ifBlank { "Hello from Aaiyra" }
            return PendingNativeAction(
                type = NativeActionType.WHATSAPP_MESSAGE,
                title = "Confirm WhatsApp Message",
                summary = if (digits.isNotBlank()) "Send to $digits: \"$body\"" else "Open WhatsApp with message: \"$body\"",
                target = digits,
                body = body,
            )
        }

        // 2. Gmail compose detection
        if (lower.startsWith("gmail ") || lower.contains("send email") || lower.contains("compose email") || lower.contains("email ")) {
            val emailAddr = Regex("[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(trimmed)?.value.orEmpty()
            val body = trimmed
                .replace(Regex("^(send|compose)?\\s*(gmail|email)(\\s+to)?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(emailAddr, "")
                .trim()
            return PendingNativeAction(
                type = NativeActionType.GMAIL_COMPOSE,
                title = "Confirm Email Draft",
                summary = if (emailAddr.isNotBlank()) "Compose email to $emailAddr" else "Open Gmail compose",
                target = emailAddr,
                body = body,
            )
        }

        // 3. Call / Dial detection (safe ACTION_DIAL with confirmation)
        if (lower.startsWith("call ") || lower.startsWith("dial ")) {
            val targetRaw = trimmed.substringAfter(' ').trim()
            val phone = Regex("\\+?[0-9\\- ]{5,18}").find(targetRaw)?.value?.replace(" ", "").orEmpty()
            return PendingNativeAction(
                type = NativeActionType.DIAL_CONTACT,
                title = "Confirm Call",
                summary = if (phone.isNotBlank()) "Open dialer for $phone" else "Open Phone dialer for \"$targetRaw\"",
                target = phone,
            )
        }

        // 4. Native Android app launching
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            val appName = trimmed.substringAfter(' ').trim()
            if (appName.isNotBlank()) {
                return PendingNativeAction(
                    type = NativeActionType.LAUNCH_APP,
                    title = "Launch Android App",
                    summary = "Open \"$appName\" on this device",
                    target = appName,
                )
            }
        }

        return null
    }

    fun execute(context: Context, action: PendingNativeAction): Result<String> {
        return runCatching {
            when (action.type) {
                NativeActionType.LAUNCH_APP -> launchApp(context, action.target)
                NativeActionType.DIAL_CONTACT -> openDialer(context, action.target)
                NativeActionType.WHATSAPP_MESSAGE -> openWhatsApp(context, action.target, action.body)
                NativeActionType.GMAIL_COMPOSE -> openGmail(context, action.target, action.body)
            }
        }
    }

    private fun launchApp(context: Context, appQuery: String): String {
        val lower = appQuery.lowercase(Locale.ROOT)
        if (lower.contains("setting")) {
            val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Opened Android Settings."
        }
        val pm = context.packageManager
        val directPkg = knownAppPackages.entries.firstOrNull { lower.contains(it.key) }?.value
        if (directPkg != null) {
            pm.getLaunchIntentForPackage(directPkg)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "Launched $appQuery."
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = pm.queryIntentActivities(launcherIntent, 0)
        val matched = matches.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label.contains(lower) || lower.contains(label)
        }
        if (matched != null) {
            pm.getLaunchIntentForPackage(matched.activityInfo.packageName)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "Launched ${matched.loadLabel(pm)}."
            }
        }
        error("App \"$appQuery\" is not installed on this device.")
    }

    private fun openDialer(context: Context, phoneNumber: String): String {
        val uri = if (phoneNumber.isNotBlank()) Uri.parse("tel:$phoneNumber") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return if (phoneNumber.isNotBlank()) "Opened dialer for $phoneNumber." else "Opened Phone dialer."
    }

    private fun openWhatsApp(context: Context, phone: String, message: String): String {
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = if (phone.isNotBlank()) {
            val cleanPhone = phone.replace("+", "").replace("-", "").replace(" ", "")
            Uri.parse("https://wa.me/$cleanPhone?text=$encoded")
        } else {
            Uri.parse("https://api.whatsapp.com/send?text=$encoded")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Opened WhatsApp message draft."
    }

    private fun openGmail(context: Context, recipient: String, body: String): String {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$recipient")
            putExtra(Intent.EXTRA_SUBJECT, "From Aaiyra Assistant")
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val gmailIntent = Intent(intent).apply { setPackage("com.google.android.gm") }
        val pm = context.packageManager
        if (gmailIntent.resolveActivity(pm) != null) {
            context.startActivity(gmailIntent)
        } else {
            context.startActivity(intent)
        }
        return "Opened email compose."
    }
}
