package com.qrlens.dip.result

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.net.toUri
import com.qrlens.dip.barcode.CalendarPayload
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.WifiEncryption
import com.qrlens.dip.barcode.WifiPayload
import com.qrlens.dip.settings.ContactFieldOption
import com.qrlens.dip.settings.DeviceCapabilityChecker
import com.qrlens.dip.settings.NetworkLookupPolicyOption
import com.qrlens.dip.settings.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface ActionOutcome {
    data class Success(val message: String) : ActionOutcome
    data class Info(val message: String) : ActionOutcome
    data class Failure(val message: String) : ActionOutcome
}

object ResultIntentDispatcher {

    fun copyToClipboard(
        context: Context,
        label: String,
        value: String,
        isSensitive: Boolean = false
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, value)
        if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
    }

    fun scheduleClipboardClear(
        scope: CoroutineScope,
        context: Context,
        expectedValue: String,
        clearAfterSeconds: Int
    ) {
        if (clearAfterSeconds <= 0) return
        val appContext = context.applicationContext
        scope.launch {
            delay(clearAfterSeconds * 1000L)
            runCatching {
                val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@launch
                val current = cm.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString()
                if (current == expectedValue) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        cm.clearPrimaryClip()
                    } else {
                        cm.setPrimaryClip(ClipData.newPlainText("", ""))
                    }
                }
            }
        }
    }

    fun checkNetworkLookupAllowed(context: Context, prefs: UserPreferences): ActionOutcome.Failure? {
        if (prefs.offlineOnlyMode) {
            return ActionOutcome.Failure("Offline-Only Mode is active. External web links are blocked in Settings.")
        }
        if (prefs.networkLookupPolicy == NetworkLookupPolicyOption.WIFI_ONLY &&
            !DeviceCapabilityChecker.isWifiCurrentlyConnected(context)
        ) {
            return ActionOutcome.Failure("Wi-Fi Only policy active. Connect to Wi-Fi to open external links.")
        }
        return null
    }

    fun openUrlWithPolicy(
        context: Context,
        url: String,
        toolbarColorArgb: Int,
        prefs: UserPreferences
    ): ActionOutcome {
        checkNetworkLookupAllowed(context, prefs)?.let { return it }
        return openUrlInCustomTabs(context, url, toolbarColorArgb)
    }

    fun sharePlainText(context: Context, text: String, title: String = "Share Scanned Content"): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, title))
        }.fold(
            onSuccess = { ActionOutcome.Success("Share sheet opened") },
            onFailure = { ActionOutcome.Failure("No app available to share text.") }
        )
    }

    fun shareFileUri(context: Context, uri: Uri, mimeType: String, title: String): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        }.fold(
            onSuccess = { ActionOutcome.Success("Share sheet opened") },
            onFailure = { ActionOutcome.Failure("Unable to share file.") }
        )
    }

    fun openUrlInCustomTabs(context: Context, url: String, toolbarColorArgb: Int): ActionOutcome {
        return runCatching {
            val parsedUri = url.toUri()
            val intent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                putExtras(
                    Bundle().apply {
                        putBinder("android.support.customtabs.extra.SESSION", null)
                    }
                )
                putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", toolbarColorArgb)
                putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1)
            }
            context.startActivity(intent)
        }.recoverCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }.fold(
            onSuccess = { ActionOutcome.Success("Opened in external browser") },
            onFailure = { ActionOutcome.Failure("No external browser available or device is offline.") }
        )
    }

    fun openPaymentUri(context: Context, payment: PaymentPayload): ActionOutcome {
        val raw = payment.rawUri.trim()
        val hasScheme = raw.contains("://") || raw.startsWith("bitcoin:", true) || raw.startsWith("ethereum:", true)
        if (!hasScheme) {
            val copyText = payment.payeeAddress.ifBlank { raw }
            copyToClipboard(context, payment.schemeLabel, copyText, isSensitive = true)
            return ActionOutcome.Info("Copied ${payment.schemeLabel} details ($copyText) to clipboard.")
        }
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, raw.toUri()))
        }.fold(
            onSuccess = { ActionOutcome.Success("Opened ${payment.schemeLabel} app") },
            onFailure = {
                val copyText = payment.payeeAddress.ifBlank { raw }
                copyToClipboard(context, payment.schemeLabel, copyText, isSensitive = true)
                ActionOutcome.Info("No ${payment.schemeLabel} app installed. Copied payment ID to clipboard.")
            }
        )
    }

    fun connectToWifi(context: Context, wifi: WifiPayload): ActionOutcome {
        if (wifi.ssid.isBlank()) {
            return ActionOutcome.Failure("Wi-Fi SSID is missing.")
        }
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val suggestion = buildSuggestion(wifi) ?: run {
                    copyToClipboard(context, "Wi-Fi Password", wifi.password, isSensitive = true)
                    openWifiSettings(context)
                    return ActionOutcome.Info("WEP networks require manual entry. Password copied and Wi-Fi Settings opened.")
                }
                val bundle = Bundle().apply {
                    putParcelableArrayList(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(suggestion))
                }
                val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS).apply {
                    putExtras(bundle)
                }
                runCatching {
                    context.startActivity(intent)
                }.fold(
                    onSuccess = { ActionOutcome.Success("System Wi-Fi confirmation opened") },
                    onFailure = {
                        copyToClipboard(context, "Wi-Fi Password", wifi.password, isSensitive = true)
                        openWifiSettings(context)
                        ActionOutcome.Info("Opened Wi-Fi Settings; password copied to clipboard.")
                    }
                )
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                val suggestion = buildSuggestion(wifi)
                if (suggestion != null) {
                    val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    val status = wifiManager?.addNetworkSuggestions(listOf(suggestion))
                    if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                        ActionOutcome.Success("Wi-Fi suggestion added for '${wifi.ssid}'.")
                    } else {
                        copyToClipboard(context, "Wi-Fi Password", wifi.password, isSensitive = true)
                        openWifiSettings(context)
                        ActionOutcome.Info("Opened Wi-Fi Settings; password copied to clipboard.")
                    }
                } else {
                    copyToClipboard(context, "Wi-Fi Password", wifi.password, isSensitive = true)
                    openWifiSettings(context)
                    ActionOutcome.Info("Password copied. Select '${wifi.ssid}' in Wi-Fi Settings.")
                }
            }
            else -> {
                if (wifi.password.isNotEmpty()) {
                    copyToClipboard(context, "Wi-Fi Password", wifi.password, isSensitive = true)
                }
                openWifiSettings(context)
                ActionOutcome.Info("Password copied. Select '${wifi.ssid}' in Wi-Fi Settings.")
            }
        }
    }

    private fun buildSuggestion(wifi: WifiPayload): WifiNetworkSuggestion? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val builder = WifiNetworkSuggestion.Builder()
            .setSsid(wifi.ssid)
            .setIsHiddenSsid(wifi.isHidden)
        return when (wifi.encryptionType) {
            WifiEncryption.WPA -> {
                if (wifi.password.length >= 8) {
                    builder.setWpa2Passphrase(wifi.password).build()
                } else null
            }
            WifiEncryption.OPEN -> builder.build()
            WifiEncryption.WEP -> null
        }
    }

    private fun openWifiSettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
    }

    fun addContactToAddressBook(
        context: Context,
        contact: ContactPayload,
        enabledFields: Set<ContactFieldOption> = ContactFieldOption.entries.toSet()
    ): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                if (ContactFieldOption.NAME in enabledFields && contact.fullName.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.NAME, contact.fullName)
                }
                if (ContactFieldOption.ORGANIZATION in enabledFields && contact.organization.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.COMPANY, contact.organization)
                }
                if (contact.jobTitle.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.JOB_TITLE, contact.jobTitle)
                }
                if (ContactFieldOption.PHONE in enabledFields) {
                    contact.phones.firstOrNull()?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
                }
                if (ContactFieldOption.EMAIL in enabledFields) {
                    contact.emails.firstOrNull()?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
                }
                if (ContactFieldOption.ADDRESS in enabledFields && contact.address.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.POSTAL, contact.address)
                }
                val combinedNotes = buildList {
                    if (ContactFieldOption.WEBSITE in enabledFields && contact.website.isNotBlank()) {
                        add("Website: ${contact.website}")
                    }
                    if (contact.note.isNotBlank()) add(contact.note)
                }.joinToString("\n")
                if (combinedNotes.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.NOTES, combinedNotes)
                }
            }
            context.startActivity(intent)
        }.fold(
            onSuccess = { ActionOutcome.Success("Contacts app opened") },
            onFailure = { ActionOutcome.Failure("No Contacts app available.") }
        )
    }

    fun addEventToCalendar(context: Context, event: CalendarPayload): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, event.summary)
                if (event.location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
                if (event.description.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, event.description)
                event.startMillis?.let { putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
                event.endMillis?.let { putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
            }
            context.startActivity(intent)
        }.fold(
            onSuccess = { ActionOutcome.Success("Calendar app opened") },
            onFailure = { ActionOutcome.Failure("No Calendar app available.") }
        )
    }

    fun dialPhoneNumber(context: Context, phone: PhonePayload): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(phone.phoneNumber)}".toUri())
            context.startActivity(intent)
        }.fold(
            onSuccess = { ActionOutcome.Success("Dialer opened") },
            onFailure = { ActionOutcome.Failure("No Phone app available.") }
        )
    }

    fun composeEmail(context: Context, email: EmailPayload): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:${Uri.encode(email.recipient)}".toUri()
                if (email.subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, email.subject)
                if (email.body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, email.body)
            }
            context.startActivity(intent)
        }.fold(
            onSuccess = { ActionOutcome.Success("Email app opened") },
            onFailure = { ActionOutcome.Failure("No Email app available.") }
        )
    }

    fun composeSms(context: Context, sms: SmsPayload): ActionOutcome {
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:${Uri.encode(sms.phoneNumber)}".toUri()
                if (sms.message.isNotBlank()) putExtra("sms_body", sms.message)
            }
            context.startActivity(intent)
        }.fold(
            onSuccess = { ActionOutcome.Success("Messaging app opened") },
            onFailure = { ActionOutcome.Failure("No SMS app available.") }
        )
    }

    fun openGeoLocation(context: Context, geo: GeoPayload): ActionOutcome {
        return runCatching {
            val uriString = if (geo.queryLabel.isNotBlank()) {
                "geo:${geo.latitude},${geo.longitude}?q=${geo.latitude},${geo.longitude}(${Uri.encode(geo.queryLabel)})"
            } else {
                "geo:${geo.latitude},${geo.longitude}?q=${geo.latitude},${geo.longitude}"
            }
            context.startActivity(Intent(Intent.ACTION_VIEW, uriString.toUri()))
        }.fold(
            onSuccess = { ActionOutcome.Success("Maps app opened") },
            onFailure = { ActionOutcome.Failure("No Maps app installed.") }
        )
    }
}
