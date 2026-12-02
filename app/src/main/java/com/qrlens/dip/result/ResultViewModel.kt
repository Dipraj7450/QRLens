package com.qrlens.dip.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.barcode.AppLinkPayload
import com.qrlens.dip.barcode.BarcodeChecksumValidator
import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.CalendarPayload
import com.qrlens.dip.barcode.ChecksumValidationResult
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.ParsedPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.ProductPayload
import com.qrlens.dip.barcode.SemanticSubtype
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.SocialPayload
import com.qrlens.dip.barcode.TextPayload
import com.qrlens.dip.barcode.UrlPayload
import com.qrlens.dip.barcode.WifiPayload
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.search.SearchEngineEntity
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.settings.CopyFormatOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ResultUiState(
    val recordId: Long = -1L,
    val isSavedInHistory: Boolean = false,
    val rawValue: String = "",
    val format: BarcodeFormatType = BarcodeFormatType.QR_CODE,
    val semanticSubtype: SemanticSubtype = SemanticSubtype.NONE,
    val parsedPayload: ParsedPayload? = null,
    val normalizedUrl: NormalizedUrlResult? = null,
    val autoLabel: String = "",
    val isSensitiveContent: Boolean = false,
    val checksumValidation: ChecksumValidationResult = ChecksumValidationResult(isApplicable = false, isValid = true),
    val scanLatencyMs: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val note: String = "",
    val isInventoryItem: Boolean = false,
    val inventoryQuantity: Int = 1,
    val inventorySku: String = "",
    val inventoryCategory: String = "",
    val productDescription: String = "",
    val searchEngines: List<SearchEngineEntity> = emptyList(),
    val confirmBeforeDelete: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val deleted: Boolean = false
)

class ResultViewModel(
    initialRecordId: Long,
    initialRawValue: String,
    initialFormatName: String,
    initialTimestampMillis: Long,
    private val initialScanLatencyMs: Long = 0L,
    private val historyRepository: HistoryRepository,
    searchEngineRepository: SearchEngineRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val fallbackRecordId = initialRecordId
    private val fallbackRawValue = initialRawValue
    private val activeRecordId = MutableStateFlow(initialRecordId)
    private val deletedState = MutableStateFlow(false)
    private val fallbackFormat = BarcodeFormatType.fromNameOrDefault(initialFormatName)
    private val fallbackTime = if (initialTimestampMillis > 0L) initialTimestampMillis else System.currentTimeMillis()
    private val overrideCode = MutableStateFlow<Pair<String, BarcodeFormatType>?>(null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val observedRecord = activeRecordId.flatMapLatest { id ->
        if (id > 0L) historyRepository.observeScan(id) else flowOf(null)
    }

    val uiState: StateFlow<ResultUiState> = combine(
        observedRecord,
        searchEngineRepository.searchEngines,
        settingsRepository.preferences,
        deletedState,
        overrideCode
    ) { record: ScanRecordEntity?, engines: List<SearchEngineEntity>, prefs: UserPreferences, isDeleted: Boolean, codeOverride: Pair<String, BarcodeFormatType>? ->
        if (record != null && codeOverride == null) {
            val fmt = record.formatEnum()
            val parsed = BarcodeContentParser.parse(record.rawValue, fmt)
            val normUrl = extractNormalizedUrl(parsed.payload)
            ResultUiState(
                recordId = record.id,
                isSavedInHistory = true,
                rawValue = record.rawValue,
                format = fmt,
                semanticSubtype = parsed.semanticSubtype,
                parsedPayload = parsed.payload,
                normalizedUrl = normUrl,
                autoLabel = buildAutoLabel(parsed.payload, normUrl, fmt),
                isSensitiveContent = isPayloadSensitive(parsed.payload),
                checksumValidation = BarcodeChecksumValidator.validate(record.rawValue, fmt),
                scanLatencyMs = initialScanLatencyMs,
                timestampMillis = record.timestampMillis,
                isFavorite = record.isFavorite,
                note = record.note,
                isInventoryItem = record.isInventoryItem,
                inventoryQuantity = record.inventoryQuantity,
                inventorySku = record.inventorySku,
                inventoryCategory = record.inventoryCategory,
                productDescription = record.productDescription,
                searchEngines = engines,
                confirmBeforeDelete = prefs.confirmBeforeDelete,
                preferences = prefs,
                deleted = isDeleted
            )
        } else {
            val raw = codeOverride?.first ?: fallbackRawValue
            val fmt = codeOverride?.second ?: fallbackFormat
            val parsed = BarcodeContentParser.parse(raw, fmt)
            val normUrl = extractNormalizedUrl(parsed.payload)
            ResultUiState(
                recordId = if (codeOverride == null) activeRecordId.value else -1L,
                isSavedInHistory = false,
                rawValue = raw,
                format = fmt,
                semanticSubtype = parsed.semanticSubtype,
                parsedPayload = parsed.payload,
                normalizedUrl = normUrl,
                autoLabel = buildAutoLabel(parsed.payload, normUrl, fmt),
                isSensitiveContent = isPayloadSensitive(parsed.payload),
                checksumValidation = BarcodeChecksumValidator.validate(raw, fmt),
                scanLatencyMs = initialScanLatencyMs,
                timestampMillis = fallbackTime,
                isFavorite = false,
                searchEngines = engines,
                confirmBeforeDelete = prefs.confirmBeforeDelete,
                preferences = prefs,
                deleted = isDeleted
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = run {
            val parsed = BarcodeContentParser.parse(initialRawValue, fallbackFormat)
            val normUrl = extractNormalizedUrl(parsed.payload)
            val snap = settingsRepository.currentSnapshot
            ResultUiState(
                recordId = initialRecordId,
                isSavedInHistory = initialRecordId > 0L,
                rawValue = initialRawValue,
                format = fallbackFormat,
                semanticSubtype = parsed.semanticSubtype,
                parsedPayload = parsed.payload,
                normalizedUrl = normUrl,
                autoLabel = buildAutoLabel(parsed.payload, normUrl, fallbackFormat),
                isSensitiveContent = isPayloadSensitive(parsed.payload),
                checksumValidation = BarcodeChecksumValidator.validate(initialRawValue, fallbackFormat),
                scanLatencyMs = initialScanLatencyMs,
                timestampMillis = fallbackTime,
                confirmBeforeDelete = snap.confirmBeforeDelete,
                preferences = snap
            )
        }
    )

    fun formatValueForCopy(): String {
        val state = uiState.value
        val prefs = state.preferences
        return when (prefs.copyFormat) {
            CopyFormatOption.RAW -> state.rawValue
            CopyFormatOption.FORMATTED -> formatHumanPayload(state, prefs.normalizeScannedUrls)
            CopyFormatOption.LABELED -> {
                val label = state.autoLabel.ifBlank { state.format.displayName }
                "$label\n${formatHumanPayload(state, prefs.normalizeScannedUrls)}"
            }
        }
    }

    private fun formatHumanPayload(state: ResultUiState, normalizeUrls: Boolean): String {
        return when (val p = state.parsedPayload) {
            is UrlPayload -> if (normalizeUrls && state.normalizedUrl != null) state.normalizedUrl.cleanUrl else p.url
            is WifiPayload -> buildString {
                append("SSID: ${p.ssid}\nSecurity: ${p.encryptionType.label}")
                if (p.password.isNotEmpty()) append("\nPassword: ${p.password}")
            }
            is ContactPayload -> buildList {
                if (p.fullName.isNotBlank()) add("Name: ${p.fullName}")
                if (p.organization.isNotBlank()) add("Org: ${p.organization}")
                if (p.phones.isNotEmpty()) add("Phone: ${p.phones.joinToString(", ")}")
                if (p.emails.isNotEmpty()) add("Email: ${p.emails.joinToString(", ")}")
                if (p.address.isNotBlank()) add("Address: ${p.address}")
                if (p.website.isNotBlank()) add("Web: ${p.website}")
            }.joinToString("\n").ifBlank { state.rawValue }
            is CalendarPayload -> buildList {
                add("Event: ${p.summary}")
                if (p.location.isNotBlank()) add("Location: ${p.location}")
                if (p.startRaw.isNotBlank()) add("Starts: ${p.startRaw}")
            }.joinToString("\n")
            is EmailPayload -> "To: ${p.recipient}" +
                (if (p.subject.isNotBlank()) "\nSubject: ${p.subject}" else "") +
                (if (p.body.isNotBlank()) "\n${p.body}" else "")
            is SmsPayload -> "SMS ${p.phoneNumber}" + (if (p.message.isNotBlank()) ": ${p.message}" else "")
            is PhonePayload -> p.phoneNumber
            is GeoPayload -> "${p.latitude}, ${p.longitude}" + (if (p.queryLabel.isNotBlank()) " (${p.queryLabel})" else "")
            is PaymentPayload -> listOfNotNull(
                p.schemeLabel,
                p.payeeAddress.takeIf { it.isNotBlank() },
                p.amount.takeIf { it.isNotBlank() }?.let { "$it ${p.currency}".trim() }
            ).joinToString(" • ").ifBlank { p.rawUri }
            is ProductPayload -> "${p.format.displayName}: ${p.code}"
            is SocialPayload -> "${p.platform}: ${p.url}"
            is AppLinkPayload -> "${p.storeName}: ${p.url}"
            is TextPayload, null -> state.rawValue
        }
    }

    private fun extractNormalizedUrl(payload: ParsedPayload?): NormalizedUrlResult? {
        return when (payload) {
            is UrlPayload -> UrlNormalizer.normalize(payload.url)
            is SocialPayload -> UrlNormalizer.normalize(payload.url)
            is AppLinkPayload -> UrlNormalizer.normalize(payload.url)
            else -> null
        }
    }

    private fun buildAutoLabel(
        payload: ParsedPayload?,
        normalizedUrl: NormalizedUrlResult?,
        format: BarcodeFormatType
    ): String {
        return when (payload) {
            is UrlPayload -> "Web Link • ${normalizedUrl?.host ?: payload.domain}".trim(' ', '•')
            is SocialPayload -> "${payload.platform} Profile • ${payload.handle.ifBlank { normalizedUrl?.host.orEmpty() }}".trim(' ', '•')
            is AppLinkPayload -> "${payload.storeName} • ${payload.packageOrAppId.ifBlank { normalizedUrl?.host.orEmpty() }}".trim(' ', '•')
            is WifiPayload -> "Wi-Fi • ${payload.ssid.ifBlank { "Hidden Network" }}"
            is ContactPayload -> "Contact • ${payload.fullName.ifBlank { payload.phones.firstOrNull().orEmpty() }}".trim(' ', '•')
            is CalendarPayload -> "Calendar • ${payload.summary}"
            is PaymentPayload -> "${payload.schemeLabel} Payment • ${payload.payeeName.ifBlank { payload.payeeAddress }}".trim(' ', '•')
            is PhonePayload -> "Phone • ${payload.phoneNumber}"
            is EmailPayload -> "Email • ${payload.recipient}"
            is SmsPayload -> "SMS • ${payload.phoneNumber}"
            is GeoPayload -> "Location • ${payload.queryLabel.ifBlank { "${payload.latitude}, ${payload.longitude}" }}"
            is ProductPayload -> "${format.displayName} • ${payload.code}"
            is TextPayload -> "${format.displayName} • ${payload.text.take(28)}"
            null -> format.displayName
        }
    }

    private fun isPayloadSensitive(payload: ParsedPayload?): Boolean {
        return when (payload) {
            is WifiPayload, is PaymentPayload, is PhonePayload, is ContactPayload -> true
            else -> false
        }
    }

    fun selectCodeFromBatch(rawValue: String, formatName: String) {
        val fmt = BarcodeFormatType.fromNameOrDefault(formatName)
        if (rawValue == fallbackRawValue && fmt == fallbackFormat) {
            overrideCode.value = null
            activeRecordId.value = fallbackRecordId
        } else {
            overrideCode.value = rawValue to fmt
        }
    }

    fun saveToHistory() {
        val current = uiState.value
        if (current.isSavedInHistory) return
        viewModelScope.launch {
            val newId = historyRepository.recordScan(
                rawValue = current.rawValue,
                format = current.format,
                timestampMillis = current.timestampMillis
            )
            historyRepository.enforceRetentionAndLimit(
                retentionDays = current.preferences.historyRetentionDays,
                maxItems = current.preferences.historyMaxItems
            )
            activeRecordId.value = newId
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch {
            val current = uiState.value
            if (current.recordId <= 0L) {
                val newId = historyRepository.recordScan(
                    rawValue = current.rawValue,
                    format = current.format,
                    timestampMillis = current.timestampMillis
                )
                historyRepository.setFavorite(newId, true)
                activeRecordId.value = newId
            } else {
                historyRepository.setFavorite(current.recordId, !current.isFavorite)
            }
        }
    }

    fun ensureRecordSavedForAnnotation(onReady: (Long) -> Unit) {
        val current = uiState.value
        if (current.recordId > 0L) {
            onReady(current.recordId)
        } else {
            viewModelScope.launch {
                val newId = historyRepository.recordScan(
                    rawValue = current.rawValue,
                    format = current.format,
                    timestampMillis = current.timestampMillis
                )
                activeRecordId.value = newId
                onReady(newId)
            }
        }
    }

    fun editScannedContent(newRawValue: String) {
        val cleaned = newRawValue.trim()
        if (cleaned.isEmpty()) return
        val current = uiState.value
        if (current.recordId > 0L) {
            viewModelScope.launch {
                historyRepository.updateScanContent(
                    id = current.recordId,
                    newRawValue = cleaned,
                    format = current.format
                )
            }
        } else {
            overrideCode.value = cleaned to current.format
        }
    }

    fun deleteRecord() {
        val id = uiState.value.recordId
        viewModelScope.launch {
            if (id > 0L) {
                historyRepository.deleteById(id)
            }
            deletedState.value = true
        }
    }

    class Factory(
        private val recordId: Long,
        private val rawValue: String,
        private val formatName: String,
        private val timestampMillis: Long,
        private val scanLatencyMs: Long = 0L,
        private val historyRepository: HistoryRepository,
        private val searchEngineRepository: SearchEngineRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ResultViewModel(
                initialRecordId = recordId,
                initialRawValue = rawValue,
                initialFormatName = formatName,
                initialTimestampMillis = timestampMillis,
                initialScanLatencyMs = scanLatencyMs,
                historyRepository = historyRepository,
                searchEngineRepository = searchEngineRepository,
                settingsRepository = settingsRepository
            ) as T
    }
}
