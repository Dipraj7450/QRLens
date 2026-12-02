package com.qrlens.dip.result

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.barcode.AppLinkPayload
import com.qrlens.dip.barcode.CalendarPayload
import com.qrlens.dip.barcode.ChecksumValidationResult
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.ProductPayload
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.SocialPayload
import com.qrlens.dip.barcode.TextPayload
import com.qrlens.dip.barcode.UrlPayload
import com.qrlens.dip.barcode.WifiPayload
import com.qrlens.dip.search.SearchEngineEntity
import com.qrlens.dip.search.SearchUrlBuilder
import com.qrlens.dip.security.UrlRiskLevel
import com.qrlens.dip.security.UrlSecurityAnalyzer
import com.qrlens.dip.settings.ContactFieldOption
import com.qrlens.dip.settings.LinkOpeningModeOption
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.SuccessGreen
import com.qrlens.dip.ui.theme.WarningYellow
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun accentHeadingColor() = MaterialTheme.colorScheme.primary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UrlResultPanel(
    payload: UrlPayload,
    normalizedUrl: NormalizedUrlResult? = null,
    normalizeUrlsEnabled: Boolean = true,
    showUrlPreviewCard: Boolean = true,
    linkOpeningMode: LinkOpeningModeOption = LinkOpeningModeOption.CONFIRM_DIALOG,
    confirmSuspiciousLinks: Boolean = true,
    allowPrimaryAction: Boolean = true,
    compactText: Boolean = false,
    onOpenUrl: (String) -> Unit
) {
    val norm = remember(payload.url, normalizedUrl) { normalizedUrl ?: UrlNormalizer.normalize(payload.url) }
    var useCleanUrl by remember(normalizeUrlsEnabled, norm.cleanUrl) {
        mutableStateOf(normalizeUrlsEnabled && norm.strippedParamCount > 0)
    }
    val effectiveUrl = if (useCleanUrl) norm.cleanUrl else payload.url
    val securityReport = remember(effectiveUrl) { UrlSecurityAnalyzer.analyze(effectiveUrl) }
    var showConfirmOpen by remember { mutableStateOf(false) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    if (showConfirmOpen) {
        AlertDialog(
            onDismissRequest = { showConfirmOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = {
                Icon(
                    imageVector = if (securityReport.riskLevel == UrlRiskLevel.HIGH_RISK) {
                        QRLensIcons.WarningAmber
                    } else {
                        QRLensIcons.OpenInNew
                    },
                    contentDescription = null,
                    tint = if (securityReport.riskLevel == UrlRiskLevel.HIGH_RISK) MaterialTheme.colorScheme.error else primaryColor
                )
            },
            title = {
                Text(
                    if (linkOpeningMode == LinkOpeningModeOption.IN_APP_PREVIEW_SHEET) {
                        "Inspect Website Link"
                    } else {
                        "Open Website?"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Domain: ${securityReport.host}",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Protocol: ${norm.scheme.uppercase(Locale.US)}${if (norm.port != null) " (Port ${norm.port})" else ""}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (norm.path.isNotBlank() && norm.path != "/") {
                        Text("Path: ${norm.path}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(effectiveUrl, style = MonoCodeStyle)
                    if (securityReport.warnings.isNotEmpty()) {
                        Text(
                            text = securityReport.warnings.joinToString("\n• ", prefix = "• "),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            text = "Opening external websites launches your device browser and requires internet. Verify the domain before entering credentials.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmOpen = false
                        onOpenUrl(effectiveUrl)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier.testTag("confirm_open_url_button")
                ) {
                    Text("Open in Browser", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmOpen = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Destination") {
            Text(
                text = securityReport.host,
                style = MaterialTheme.typography.titleLarge,
                color = accentHeadingColor(),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            SelectionContainer {
                Text(text = effectiveUrl, style = MonoCodeStyle)
            }
            if (norm.strippedParamCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useCleanUrl,
                        onClick = { useCleanUrl = true },
                        label = { Text("Clean URL (-${norm.strippedParamCount} trackers)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryColor,
                            selectedLabelColor = onPrimaryColor
                        ),
                        modifier = Modifier.testTag("url_clean_chip")
                    )
                    FilterChip(
                        selected = !useCleanUrl,
                        onClick = { useCleanUrl = false },
                        label = { Text("Raw URL") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryColor,
                            selectedLabelColor = onPrimaryColor
                        ),
                        modifier = Modifier.testTag("url_raw_chip")
                    )
                }
            }
        }

        if (showUrlPreviewCard) {
            ResultInfoCard(title = "Link Inspection") {
                KeyValueRow("Transport", if (norm.isHttps) "HTTPS (Encrypted)" else "${norm.scheme.uppercase(Locale.US)} (Unencrypted)")
                KeyValueRow("Host", norm.host.ifBlank { securityReport.host }, mono = true)
                if (!compactText) {
                    KeyValueRow("Path", norm.path, mono = true)
                    KeyValueRow(
                        label = "Query Parameters",
                        value = if (norm.queryParams.isEmpty()) {
                            if (norm.strippedParamCount > 0) "0 kept (${norm.strippedParamCount} tracking removed)" else "None"
                        } else {
                            norm.queryParams.joinToString(", ") { (k, v) -> "$k=$v" }.take(120)
                        },
                        mono = true
                    )
                }
            }
        }

        val isHighRisk = securityReport.riskLevel == UrlRiskLevel.HIGH_RISK
        val isCaution = securityReport.riskLevel == UrlRiskLevel.CAUTION
        Surface(
            color = if (isHighRisk) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = if (isHighRisk) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                when {
                    isHighRisk -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    isCaution -> WarningYellow.copy(alpha = 0.65f)
                    else -> MaterialTheme.colorScheme.outline
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = if (isHighRisk || isCaution) QRLensIcons.WarningAmber else QRLensIcons.Info,
                    contentDescription = null,
                    tint = when {
                        isHighRisk -> MaterialTheme.colorScheme.error
                        isCaution -> WarningYellow
                        else -> accentHeadingColor()
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            isHighRisk -> "Suspicious Destination Detected"
                            isCaution -> "Review Destination Before Opening"
                            else -> "Verify Domain Before Opening"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (securityReport.warnings.isNotEmpty()) {
                        securityReport.warnings.forEach { warning ->
                            Text(text = "• $warning", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text(
                            text = "QRLens works offline and never auto-opens links. Opening this website launches your external browser (requires internet).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (allowPrimaryAction) {
            Button(
                onClick = {
                    val mustConfirm = (isHighRisk && confirmSuspiciousLinks) ||
                        linkOpeningMode != LinkOpeningModeOption.DIRECT_CUSTOM_TAB
                    if (mustConfirm) {
                        showConfirmOpen = true
                    } else {
                        onOpenUrl(effectiveUrl)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryColor,
                    contentColor = onPrimaryColor
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("url_open_button")
            ) {
                Icon(QRLensIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    when (linkOpeningMode) {
                        LinkOpeningModeOption.DIRECT_CUSTOM_TAB -> if (isHighRisk && confirmSuspiciousLinks) "Review Suspicious Link" else "Open Website"
                        LinkOpeningModeOption.IN_APP_PREVIEW_SHEET -> "Inspect & Open Website"
                        LinkOpeningModeOption.CONFIRM_DIALOG -> "Open Website"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun SocialResultPanel(
    payload: SocialPayload,
    allowPrimaryAction: Boolean = true,
    normalizedUrl: NormalizedUrlResult? = null,
    normalizeUrlsEnabled: Boolean = true,
    onOpenProfile: (String) -> Unit
) {
    val effectiveUrl = if (normalizeUrlsEnabled && normalizedUrl != null) normalizedUrl.cleanUrl else payload.url
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Social Profile") {
            KeyValueRow("Platform", payload.platform)
            if (payload.handle.isNotBlank()) KeyValueRow("Handle", payload.handle, mono = true)
            KeyValueRow("Profile URL", effectiveUrl, mono = true)
            Text(
                text = "Opening external social profiles launches your browser or app (requires internet).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (allowPrimaryAction) {
            Button(
                onClick = { onOpenProfile(effectiveUrl) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("social_open_button")
            ) {
                Icon(QRLensIcons.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open ${payload.platform} Profile", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AppLinkResultPanel(
    payload: AppLinkPayload,
    allowPrimaryAction: Boolean = true,
    normalizedUrl: NormalizedUrlResult? = null,
    normalizeUrlsEnabled: Boolean = true,
    onOpenStoreLink: (String) -> Unit
) {
    val effectiveUrl = if (normalizeUrlsEnabled && normalizedUrl != null) normalizedUrl.cleanUrl else payload.url
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "App Store Link") {
            KeyValueRow("Store", payload.storeName)
            if (payload.packageOrAppId.isNotBlank()) KeyValueRow("App / Package ID", payload.packageOrAppId, mono = true)
            KeyValueRow("Store URL", effectiveUrl, mono = true)
            Text(
                text = "Opening store listings launches Play Store or your browser (requires internet).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (allowPrimaryAction) {
            Button(
                onClick = { onOpenStoreLink(effectiveUrl) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("applink_open_button")
            ) {
                Icon(QRLensIcons.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open in ${payload.storeName}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PaymentResultPanel(
    payload: PaymentPayload,
    maskSensitiveResults: Boolean = false,
    allowPrimaryAction: Boolean = true,
    onCopyPayeeId: () -> Unit,
    onOpenPaymentApp: () -> Unit
) {
    var revealPayee by remember(maskSensitiveResults) { mutableStateOf(!maskSensitiveResults) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "${payload.schemeLabel} Payment Request") {
            KeyValueRow("Method", payload.schemeLabel)
            if (payload.payeeName.isNotBlank()) KeyValueRow("Payee", payload.payeeName)
            if (payload.payeeAddress.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Address / ID",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val displayAddr = if (revealPayee || payload.payeeAddress.length <= 4) {
                            payload.payeeAddress
                        } else {
                            payload.payeeAddress.take(3) + "••••" + payload.payeeAddress.takeLast(2)
                        }
                        Text(text = displayAddr, style = MonoCodeStyle)
                    }
                    if (maskSensitiveResults) {
                        IconButton(onClick = { revealPayee = !revealPayee }) {
                            Icon(
                                imageVector = if (revealPayee) QRLensIcons.VisibilityOff else QRLensIcons.Visibility,
                                contentDescription = if (revealPayee) "Mask payee ID" else "Reveal payee ID"
                            )
                        }
                    }
                }
            }
            if (payload.amount.isNotBlank()) {
                val formatted = listOf(payload.amount, payload.currency).filter { it.isNotBlank() }.joinToString(" ")
                KeyValueRow("Amount", formatted, mono = true)
            }
            if (payload.note.isNotBlank()) KeyValueRow("Reference / Note", payload.note)
            Text(
                text = "Verify payee details carefully before authorizing any payment in an external wallet or banking app.",
                style = MaterialTheme.typography.labelSmall,
                color = WarningYellow
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (allowPrimaryAction) {
                Button(
                    onClick = onOpenPaymentApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("payment_open_button")
                ) {
                    Icon(QRLensIcons.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Wallet / App", fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = onCopyPayeeId,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("payment_copy_id_button")
            ) {
                Text("Copy ID", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun WifiResultPanel(
    payload: WifiPayload,
    showWifiDetailsBeforeConnect: Boolean = true,
    allowPrimaryAction: Boolean = true,
    onConnectWifi: () -> Unit,
    onCopyPassword: () -> Unit,
    onGenerateWifiQr: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    var showConnectConfirm by remember { mutableStateOf(false) }

    if (showConnectConfirm) {
        AlertDialog(
            onDismissRequest = { showConnectConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Connect to Wi-Fi?") },
            text = { Text("Add or connect to '${payload.ssid}' (${payload.encryptionType.label}) using Android Wi-Fi settings?") },
            confirmButton = {
                Button(
                    onClick = {
                        showConnectConfirm = false
                        onConnectWifi()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text("Continue", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConnectConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Wi-Fi Credentials") {
            KeyValueRow("Network (SSID)", payload.ssid.ifBlank { "(Hidden / Blank)" })
            KeyValueRow("Security", payload.encryptionType.label)
            if (payload.isHidden) {
                KeyValueRow("Visibility", "Hidden SSID")
            }
            if (payload.password.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Password",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (showPassword) payload.password else "•".repeat(payload.password.length.coerceAtLeast(8)),
                            style = MonoCodeStyle
                        )
                    }
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.testTag("wifi_toggle_password_button")
                    ) {
                        Icon(
                            imageVector = if (showPassword) QRLensIcons.VisibilityOff else QRLensIcons.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (allowPrimaryAction) {
                Button(
                    onClick = {
                        if (showWifiDetailsBeforeConnect) {
                            showConnectConfirm = true
                        } else {
                            onConnectWifi()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("wifi_connect_button")
                ) {
                    Icon(QRLensIcons.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect Wi-Fi", fontWeight = FontWeight.Bold)
                }
            }
            if (payload.password.isNotEmpty()) {
                OutlinedButton(
                    onClick = onCopyPassword,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("wifi_copy_pass_button")
                ) {
                    Text("Copy Pass", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        OutlinedButton(
            onClick = onGenerateWifiQr,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(QRLensIcons.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Customize Wi-Fi QR", color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun ContactResultPanel(
    payload: ContactPayload,
    enabledFields: Set<ContactFieldOption> = ContactFieldOption.entries.toSet(),
    compactText: Boolean = false,
    allowPrimaryAction: Boolean = true,
    onAddContact: () -> Unit,
    onGenerateQr: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "${payload.sourceFormat} Details") {
            if (ContactFieldOption.NAME in enabledFields && payload.fullName.isNotBlank()) {
                KeyValueRow("Name", payload.fullName)
            }
            if (ContactFieldOption.ORGANIZATION in enabledFields && payload.organization.isNotBlank()) {
                KeyValueRow("Organization", payload.organization)
            }
            if (payload.jobTitle.isNotBlank() && !compactText) KeyValueRow("Title", payload.jobTitle)
            if (ContactFieldOption.PHONE in enabledFields) {
                if (compactText && payload.phones.isNotEmpty()) {
                    KeyValueRow("Phone", payload.phones.joinToString(", "), mono = true)
                } else {
                    payload.phones.forEachIndexed { i, phone ->
                        KeyValueRow(if (i == 0) "Phone" else "Phone ${i + 1}", phone, mono = true)
                    }
                }
            }
            if (ContactFieldOption.EMAIL in enabledFields) {
                if (compactText && payload.emails.isNotEmpty()) {
                    KeyValueRow("Email", payload.emails.joinToString(", "))
                } else {
                    payload.emails.forEachIndexed { i, email ->
                        KeyValueRow(if (i == 0) "Email" else "Email ${i + 1}", email)
                    }
                }
            }
            if (ContactFieldOption.ADDRESS in enabledFields && payload.address.isNotBlank()) {
                KeyValueRow("Address", payload.address)
            }
            if (ContactFieldOption.WEBSITE in enabledFields && payload.website.isNotBlank()) {
                KeyValueRow("Website", payload.website)
            }
            if (payload.note.isNotBlank() && !compactText) KeyValueRow("Note", payload.note)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (allowPrimaryAction) {
                Button(
                    onClick = onAddContact,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("contact_add_button")
                ) {
                    Icon(QRLensIcons.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Contact", fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = onGenerateQr,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Icon(QRLensIcons.QrCode2, contentDescription = "Edit in Generator", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun CalendarResultPanel(
    payload: CalendarPayload,
    compactText: Boolean = false,
    allowPrimaryAction: Boolean = true,
    onAddCalendarEvent: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Event Details") {
            KeyValueRow("Event", payload.summary)
            val startDisplay = payload.startMillis?.let {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
            } ?: payload.startRaw
            if (startDisplay.isNotBlank()) KeyValueRow("Starts", startDisplay)

            val endDisplay = payload.endMillis?.let {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
            } ?: payload.endRaw
            if (endDisplay.isNotBlank()) KeyValueRow("Ends", endDisplay)
            if (payload.location.isNotBlank()) KeyValueRow("Location", payload.location)
            if (payload.description.isNotBlank() && !compactText) KeyValueRow("Description", payload.description)
        }
        if (allowPrimaryAction) {
            Button(
                onClick = onAddCalendarEvent,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("calendar_add_button")
            ) {
                Icon(QRLensIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add to Calendar", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PhoneResultPanel(
    payload: PhonePayload,
    allowPrimaryAction: Boolean = true,
    onCallNumber: () -> Unit,
    onSaveContact: () -> Unit
) {
    var confirmDial by remember { mutableStateOf(false) }
    if (confirmDial) {
        AlertDialog(
            onDismissRequest = { confirmDial = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Open Dialer?") },
            text = { Text("Prepare call to ${payload.phoneNumber} in your Phone app?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDial = false
                        onCallNumber()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text("Open Dialer", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDial = false }) { Text("Cancel") }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Phone Number") {
            SelectionContainer {
                Text(text = payload.phoneNumber, style = MaterialTheme.typography.headlineSmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (allowPrimaryAction) {
                Button(
                    onClick = { confirmDial = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("phone_call_button")
                ) {
                    Icon(QRLensIcons.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Call", fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = onSaveContact,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Text("Save Contact", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun EmailResultPanel(
    payload: EmailPayload,
    compactText: Boolean = false,
    allowPrimaryAction: Boolean = true,
    onComposeEmail: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Email Message") {
            KeyValueRow("To", payload.recipient)
            if (payload.subject.isNotBlank()) KeyValueRow("Subject", payload.subject)
            if (payload.body.isNotBlank() && !compactText) KeyValueRow("Body", payload.body)
        }
        if (allowPrimaryAction) {
            Button(
                onClick = onComposeEmail,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("email_compose_button")
            ) {
                Icon(QRLensIcons.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Compose Email", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SmsResultPanel(
    payload: SmsPayload,
    allowPrimaryAction: Boolean = true,
    onOpenSms: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "SMS Message") {
            KeyValueRow("Recipient", payload.phoneNumber, mono = true)
            if (payload.message.isNotBlank()) KeyValueRow("Message", payload.message)
        }
        if (allowPrimaryAction) {
            Button(
                onClick = onOpenSms,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sms_send_button")
            ) {
                Icon(QRLensIcons.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Messaging", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GeoResultPanel(
    payload: GeoPayload,
    allowPrimaryAction: Boolean = true,
    onOpenMaps: () -> Unit,
    onShareCoords: () -> Unit
) {
    val coords = String.format(Locale.US, "%.6f, %.6f", payload.latitude, payload.longitude)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Geographic Coordinates") {
            if (payload.queryLabel.isNotBlank()) KeyValueRow("Label", payload.queryLabel)
            KeyValueRow("Coordinates", coords, mono = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (allowPrimaryAction) {
                Button(
                    onClick = onOpenMaps,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("geo_open_maps_button")
                ) {
                    Icon(QRLensIcons.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open in Maps", fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = onShareCoords,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Icon(QRLensIcons.Share, contentDescription = "Share coordinates", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductBarcodeResultPanel(
    payload: ProductPayload,
    checksumValidation: ChecksumValidationResult,
    searchEngines: List<SearchEngineEntity>,
    enableProductLookup: Boolean = true,
    onSearchWithUrl: (String) -> Unit,
    onManageSearchEngines: () -> Unit
) {
    val defaultEngine = searchEngines.firstOrNull { it.isDefault } ?: searchEngines.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultInfoCard(title = "Product Identifier") {
            SelectionContainer {
                Text(
                    text = payload.code,
                    style = MonoCodeStyle.copy(
                        fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(payload.format.displayName)
                    if (payload.semanticSubtype.badgeLabel.isNotEmpty()) {
                        append(" • ${payload.semanticSubtype.badgeLabel}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (checksumValidation.isApplicable && checksumValidation.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = if (checksumValidation.isValid) {
                        SuccessGreen.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (checksumValidation.isValid) SuccessGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.error
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (checksumValidation.isValid) QRLensIcons.CheckCircle else QRLensIcons.WarningAmber,
                            contentDescription = null,
                            tint = if (checksumValidation.isValid) SuccessGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = checksumValidation.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (checksumValidation.isValid) SuccessGreen else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("product_checksum_status")
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (enableProductLookup) {
                    "Online lookup below opens your external browser and requires internet access."
                } else {
                    "Product web lookup is disabled in Settings (offline mode)."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (payload.gs1Fields.isNotEmpty()) {
            ResultInfoCard(title = "GS1 Application Identifiers") {
                payload.gs1Fields.forEach { field ->
                    KeyValueRow(
                        label = "(${field.ai}) ${field.label}",
                        value = field.formattedValue,
                        mono = true
                    )
                }
            }
        }

        if (enableProductLookup) {
            if (defaultEngine != null) {
                Button(
                    onClick = {
                        val url = SearchUrlBuilder.buildSearchUrl(defaultEngine.urlTemplate, payload.code)
                        onSearchWithUrl(url)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("product_search_primary_button")
                ) {
                    Icon(QRLensIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Search on ${defaultEngine.name}", fontWeight = FontWeight.Bold)
                }
            }

            if (searchEngines.size > 1) {
                Text(
                    text = "Other Search Providers",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    searchEngines.forEach { engine ->
                        AssistChip(
                            onClick = {
                                val url = SearchUrlBuilder.buildSearchUrl(engine.urlTemplate, payload.code)
                                onSearchWithUrl(url)
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            label = { Text(engine.name) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onManageSearchEngines,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_manage_search_button")
            ) {
                Icon(QRLensIcons.ManageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage Search Engines", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun PlainTextResultPanel(
    payload: TextPayload
) {
    ResultInfoCard(title = "Decoded Text") {
        SelectionContainer {
            Text(text = payload.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun ResultInfoCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(Locale.US),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentHeadingColor()
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun KeyValueRow(label: String, value: String, mono: Boolean = false) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SelectionContainer {
            Text(
                text = value,
                style = if (mono) MonoCodeStyle else MaterialTheme.typography.bodyLarge
            )
        }
    }
}
