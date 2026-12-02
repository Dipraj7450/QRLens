package com.qrlens.dip.generator

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.barcode.AppLinkPayload
import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.SocialPayload
import com.qrlens.dip.barcode.UrlPayload
import com.qrlens.dip.barcode.WifiEncryption
import com.qrlens.dip.barcode.WifiPayload
import com.qrlens.dip.settings.MyContactProfile
import com.qrlens.dip.settings.QrExportFormatOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GeneratorUiState(
    val selectedType: GeneratorType = GeneratorType.URL,
    val urlInput: String = "https://",
    val plainTextInput: String = "",
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    val wifiEncryption: WifiEncryption = WifiEncryption.WPA,
    val wifiHidden: Boolean = false,
    val contactName: String = "",
    val contactOrg: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val contactAddress: String = "",
    val contactWebsite: String = "",
    val contactNote: String = "",
    val emailRecipient: String = "",
    val emailSubject: String = "",
    val emailBody: String = "",
    val smsPhone: String = "",
    val smsMessage: String = "",
    val phoneInput: String = "",
    val eventTitle: String = "",
    val eventStartDate: String = "2026-12-01",
    val eventStartTime: String = "09:00",
    val eventEndDate: String = "2026-12-01",
    val eventEndTime: String = "10:00",
    val eventLocation: String = "",
    val eventDescription: String = "",
    val geoLatitude: String = "",
    val geoLongitude: String = "",
    val geoLabel: String = "",
    val socialPlatform: String = "Instagram",
    val socialHandleOrUrl: String = "",
    val appStoreType: String = "Google Play",
    val appIdOrUrl: String = "",
    val paymentMethod: String = "UPI",
    val paymentAddress: String = "",
    val paymentName: String = "",
    val paymentAmount: String = "",
    val paymentNote: String = "",
    val productGtin: String = "",
    val productName: String = "",
    val productBatch: String = "",
    val customPayload: String = "",
    val barcode1DInput: String = "",
    val foregroundArgb: Int = Color.BLACK,
    val backgroundArgb: Int = Color.WHITE,
    val gradientEndArgb: Int? = null,
    val transparentBackground: Boolean = false,
    val errorCorrection: QrErrorCorrection = QrErrorCorrection.MEDIUM,
    val moduleShape: QrModuleShape = QrModuleShape.SQUARE,
    val finderShape: QrFinderShape = QrFinderShape.SQUARE,
    val quietZoneModules: Int = 2,
    val logoSizePercent: Int = 21,
    val exportSizePx: Int = 1024,
    val frameLabel: String = "",
    val generatedPayload: String = "",
    val previewBitmap: Bitmap? = null,
    val qualityReport: QrQualityReport? = null,
    val validationError: String? = null
)

class GeneratorViewModel(
    prefillText: String,
    prefillType: String,
    private val settingsRepository: SettingsRepository,
    private val generatedCodeRepository: GeneratedCodeRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = settingsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), settingsRepository.currentSnapshot)

    val myContactProfile: StateFlow<MyContactProfile> = settingsRepository.preferences
        .map { it.myContactProfile }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MyContactProfile())

    val recentTypes: StateFlow<List<GeneratorType>> = settingsRepository.preferences
        .map { prefs ->
            prefs.recentGeneratorTypes.mapNotNull { name ->
                GeneratorType.entries.firstOrNull { it.name == name }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedGeneratedCodes: StateFlow<List<GeneratedCodeEntity>> = generatedCodeRepository.generatedCodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val designPresets: StateFlow<List<DesignPresetEntity>> = generatedCodeRepository.designPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val initialPrefs = settingsRepository.currentSnapshot
    private val _uiState = MutableStateFlow(
        GeneratorUiState(
            foregroundArgb = initialPrefs.defaultQrForegroundArgb,
            backgroundArgb = initialPrefs.defaultQrBackgroundArgb,
            errorCorrection = initialPrefs.defaultQrErrorCorrection,
            quietZoneModules = initialPrefs.defaultQuietZoneModules,
            logoSizePercent = initialPrefs.defaultLogoSizePercent,
            exportSizePx = initialPrefs.defaultExportSizePx
        )
    )
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    @Volatile
    private var defaultLogoBitmap: Bitmap? = null
    private var userModifiedColors = false

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                val logo = if (prefs.defaultLogoEnabled && settingsRepository.hasDefaultLogoFile()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            BitmapFactory.decodeFile(settingsRepository.defaultLogoFile.absolutePath)
                        }.getOrNull()
                    }
                } else {
                    null
                }
                defaultLogoBitmap = logo
                _uiState.update { state ->
                    state.copy(
                        foregroundArgb = if (userModifiedColors) state.foregroundArgb else prefs.defaultQrForegroundArgb,
                        backgroundArgb = if (userModifiedColors) state.backgroundArgb else prefs.defaultQrBackgroundArgb,
                        errorCorrection = prefs.defaultQrErrorCorrection,
                        quietZoneModules = prefs.defaultQuietZoneModules,
                        logoSizePercent = prefs.defaultLogoSizePercent,
                        exportSizePx = prefs.defaultExportSizePx
                    )
                }
                if (_uiState.value.generatedPayload.isNotBlank()) {
                    regenerate()
                }
            }
        }
        if (prefillText.isNotBlank()) {
            applyPrefill(prefillText, prefillType)
        }
    }

    fun applyPrefill(prefillText: String, prefillType: String = "TEXT") {
        if (prefillText.isBlank()) return
        val formatHint = BarcodeFormatType.entries.firstOrNull { it.name == prefillType }
            ?: BarcodeFormatType.QR_CODE
        val parsed = BarcodeContentParser.parse(prefillText, formatHint).payload
        _uiState.update { state ->
            when {
                formatHint in BarcodeFormatType.generatable1DFormats -> {
                    val genType = GeneratorType.entries.firstOrNull { it.barcodeFormat == formatHint }
                        ?: GeneratorType.BARCODE_CODE_128
                    state.copy(selectedType = genType, barcode1DInput = prefillText)
                }
                parsed is UrlPayload -> state.copy(
                    selectedType = GeneratorType.URL,
                    urlInput = parsed.url
                )
                parsed is SocialPayload -> state.copy(
                    selectedType = GeneratorType.SOCIAL,
                    socialPlatform = parsed.platform,
                    socialHandleOrUrl = parsed.url
                )
                parsed is AppLinkPayload -> state.copy(
                    selectedType = GeneratorType.APP_LINK,
                    appStoreType = parsed.storeName,
                    appIdOrUrl = parsed.url
                )
                parsed is PaymentPayload -> state.copy(
                    selectedType = GeneratorType.PAYMENT,
                    paymentMethod = parsed.schemeLabel,
                    paymentAddress = parsed.payeeAddress,
                    paymentName = parsed.payeeName,
                    paymentAmount = parsed.amount,
                    paymentNote = parsed.note
                )
                parsed is WifiPayload -> state.copy(
                    selectedType = GeneratorType.WIFI,
                    wifiSsid = parsed.ssid,
                    wifiPassword = parsed.password,
                    wifiEncryption = parsed.encryptionType,
                    wifiHidden = parsed.isHidden
                )
                parsed is ContactPayload -> state.copy(
                    selectedType = if (parsed.sourceFormat.equals("MeCard", true)) {
                        GeneratorType.MECARD
                    } else {
                        GeneratorType.VCARD
                    },
                    contactName = parsed.fullName,
                    contactOrg = parsed.organization,
                    contactPhone = parsed.phones.firstOrNull().orEmpty(),
                    contactEmail = parsed.emails.firstOrNull().orEmpty(),
                    contactAddress = parsed.address,
                    contactWebsite = parsed.website,
                    contactNote = parsed.note
                )
                parsed is EmailPayload -> state.copy(
                    selectedType = GeneratorType.EMAIL,
                    emailRecipient = parsed.recipient,
                    emailSubject = parsed.subject,
                    emailBody = parsed.body
                )
                parsed is SmsPayload -> state.copy(
                    selectedType = GeneratorType.SMS,
                    smsPhone = parsed.phoneNumber,
                    smsMessage = parsed.message
                )
                parsed is PhonePayload -> state.copy(
                    selectedType = GeneratorType.PHONE,
                    phoneInput = parsed.phoneNumber
                )
                parsed is GeoPayload -> state.copy(
                    selectedType = GeneratorType.GEO,
                    geoLatitude = parsed.latitude.toString(),
                    geoLongitude = parsed.longitude.toString(),
                    geoLabel = parsed.queryLabel
                )
                else -> state.copy(
                    selectedType = GeneratorType.TEXT,
                    plainTextInput = prefillText
                )
            }
        }
        regenerate()
    }

    fun selectType(type: GeneratorType) {
        _uiState.update { it.copy(selectedType = type, validationError = null) }
        viewModelScope.launch {
            settingsRepository.recordRecentGeneratorType(type.name)
        }
        regenerate()
    }

    fun updateField(transform: (GeneratorUiState) -> GeneratorUiState) {
        _uiState.update { transform(it).copy(validationError = null) }
        regenerate()
    }

    fun setForegroundColor(argb: Int) {
        userModifiedColors = true
        _uiState.update { it.copy(foregroundArgb = argb) }
        regenerate()
    }

    fun setBackgroundColor(argb: Int) {
        userModifiedColors = true
        _uiState.update { it.copy(backgroundArgb = argb) }
        regenerate()
    }

    fun setErrorCorrection(level: QrErrorCorrection) {
        _uiState.update { it.copy(errorCorrection = level) }
        regenerate()
    }

    fun loadMyContactProfile() {
        val profile = myContactProfile.value
        _uiState.update {
            it.copy(
                contactName = profile.fullName,
                contactOrg = profile.organization,
                contactPhone = profile.phone,
                contactEmail = profile.email,
                contactAddress = profile.address,
                contactWebsite = profile.website
            )
        }
        regenerate()
    }

    fun saveCurrentAsMyContactProfile() {
        val s = _uiState.value
        viewModelScope.launch {
            settingsRepository.saveMyContactProfile(
                MyContactProfile(
                    fullName = s.contactName,
                    organization = s.contactOrg,
                    phone = s.contactPhone,
                    email = s.contactEmail,
                    address = s.contactAddress,
                    website = s.contactWebsite
                )
            )
        }
    }

    fun saveCurrentToGeneratedHistory() {
        val s = _uiState.value
        if (s.generatedPayload.isBlank()) return
        viewModelScope.launch {
            generatedCodeRepository.saveGeneratedCode(
                GeneratedCodeEntity(
                    payload = s.generatedPayload,
                    title = "${s.selectedType.label}: ${s.generatedPayload.take(36)}",
                    generatorType = s.selectedType.name,
                    barcodeFormat = s.selectedType.barcodeFormat.name,
                    foregroundArgb = s.foregroundArgb,
                    backgroundArgb = s.backgroundArgb,
                    gradientEndArgb = s.gradientEndArgb,
                    errorCorrection = s.errorCorrection.name,
                    moduleShape = s.moduleShape.name,
                    finderShape = s.finderShape.name,
                    transparentBg = s.transparentBackground,
                    frameLabel = s.frameLabel
                )
            )
        }
    }

    fun loadFromGeneratedCode(item: GeneratedCodeEntity) {
        val type = GeneratorType.entries.firstOrNull { it.name == item.generatorType }
        if (type != null) {
            userModifiedColors = true
            _uiState.update {
                it.copy(
                    foregroundArgb = item.foregroundArgb,
                    backgroundArgb = item.backgroundArgb,
                    gradientEndArgb = item.gradientEndArgb,
                    transparentBackground = item.transparentBg,
                    frameLabel = item.frameLabel,
                    moduleShape = QrModuleShape.entries.firstOrNull { m -> m.name == item.moduleShape } ?: QrModuleShape.SQUARE,
                    finderShape = QrFinderShape.entries.firstOrNull { f -> f.name == item.finderShape } ?: QrFinderShape.SQUARE,
                    errorCorrection = QrErrorCorrection.entries.firstOrNull { e -> e.name == item.errorCorrection } ?: QrErrorCorrection.MEDIUM
                )
            }
        }
        applyPrefill(item.payload, item.barcodeFormat)
    }

    fun deleteGeneratedCode(id: Long) {
        viewModelScope.launch {
            generatedCodeRepository.deleteGeneratedCode(id)
        }
    }

    fun regenerate() {
        val s = _uiState.value
        val prefs = settingsRepository.currentSnapshot
        val (payload, error) = buildAndValidate(s)
        if (error != null || payload.isBlank()) {
            _uiState.update {
                it.copy(
                    generatedPayload = "",
                    previewBitmap = null,
                    qualityReport = null,
                    validationError = error
                )
            }
            return
        }
        if (!s.transparentBackground && s.foregroundArgb == s.backgroundArgb) {
            _uiState.update {
                it.copy(
                    generatedPayload = payload,
                    previewBitmap = null,
                    qualityReport = null,
                    validationError = "Foreground and background colors must contrast."
                )
            }
            return
        }

        val quality = QrQualityAdvisor.analyze(
            content = payload,
            foregroundArgb = s.foregroundArgb,
            backgroundArgb = s.backgroundArgb,
            transparentBg = s.transparentBackground,
            errorCorrection = s.errorCorrection,
            is1DBarcode = s.selectedType.is1DBarcode,
            checkLength = prefs.showContentLengthWarning,
            checkContrast = prefs.showContrastWarning
        )

        viewModelScope.launch {
            val bitmapResult = withContext(Dispatchers.Default) {
                if (s.selectedType.is1DBarcode) {
                    QrCodeEncoder.encodeBarcodeBitmap(
                        content = payload,
                        format = s.selectedType.barcodeFormat,
                        widthPx = s.exportSizePx.coerceIn(480, 2048),
                        foregroundColor = s.foregroundArgb,
                        backgroundColor = s.backgroundArgb,
                        transparentBackground = s.transparentBackground,
                        customLabel = s.frameLabel
                    )
                } else {
                    QrCodeEncoder.encodeStyledQrBitmap(
                        content = payload,
                        style = QrRenderStyle(
                            sizePx = s.exportSizePx.coerceIn(512, 2048),
                            foregroundColor = s.foregroundArgb,
                            backgroundColor = s.backgroundArgb,
                            gradientEndColor = s.gradientEndArgb,
                            transparentBackground = s.transparentBackground,
                            errorCorrection = s.errorCorrection,
                            moduleShape = s.moduleShape,
                            finderShape = s.finderShape,
                            centerLogo = defaultLogoBitmap,
                            frameLabel = s.frameLabel,
                            quietZoneModules = s.quietZoneModules,
                            logoScaleFraction = s.logoSizePercent / 100f
                        )
                    )
                }
            }
            bitmapResult.onSuccess { bmp ->
                _uiState.update {
                    it.copy(
                        generatedPayload = payload,
                        previewBitmap = bmp,
                        qualityReport = quality,
                        validationError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        generatedPayload = payload,
                        previewBitmap = null,
                        qualityReport = quality,
                        validationError = err.localizedMessage ?: "Failed to encode code."
                    )
                }
            }
        }
    }

    suspend fun generateBatchEntries(
        lines: List<String>,
        targetFormat: BarcodeFormatType = _uiState.value.selectedType.barcodeFormat,
        exportSizePx: Int = settingsRepository.currentSnapshot.batchExportSizePx,
        exportFormat: QrExportFormatOption = settingsRepository.currentSnapshot.batchExportFormat,
        titles: List<String>? = null,
        onProgress: (Int) -> Unit = {}
    ): List<BatchExportEntry> = withContext(Dispatchers.Default) {
        val s = _uiState.value
        val prefs = settingsRepository.currentSnapshot
        val is1D = targetFormat in BarcodeFormatType.generatable1DFormats

        val pairedRows = lines.mapIndexedNotNull { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) null
            else trimmed to (titles?.getOrNull(idx)?.trim()?.takeIf { it.isNotEmpty() } ?: trimmed.take(28))
        }
        val filteredRows = if (prefs.batchDeduplicate) {
            pairedRows.distinctBy { it.first }
        } else {
            pairedRows
        }

        val result = mutableListOf<BatchExportEntry>()
        filteredRows.forEachIndexed { idx, (line, rowTitle) ->
            val effectivePayload = if (is1D) {
                val (norm, err) = QrPayloadBuilder.validateAndNormalize1D(targetFormat, line)
                if (err != null) null else norm
            } else {
                line
            }
            if (effectivePayload != null) {
                val qrStyle = QrRenderStyle(
                    sizePx = exportSizePx.coerceIn(512, 2048),
                    foregroundColor = s.foregroundArgb,
                    backgroundColor = s.backgroundArgb,
                    gradientEndColor = s.gradientEndArgb,
                    transparentBackground = s.transparentBackground,
                    errorCorrection = s.errorCorrection,
                    moduleShape = s.moduleShape,
                    finderShape = s.finderShape,
                    centerLogo = defaultLogoBitmap,
                    quietZoneModules = s.quietZoneModules,
                    logoScaleFraction = s.logoSizePercent / 100f
                )
                if (exportFormat == QrExportFormatOption.SVG) {
                    val svg = if (is1D) {
                        QrSvgExporter.build1DBarcodeSvg(
                            content = effectivePayload,
                            format = targetFormat,
                            foregroundColor = s.foregroundArgb,
                            backgroundColor = s.backgroundArgb,
                            transparentBackground = s.transparentBackground
                        ).getOrNull()
                    } else {
                        QrSvgExporter.buildQrSvg(content = effectivePayload, style = qrStyle).getOrNull()
                    }
                    if (svg != null) {
                        result += BatchExportEntry(
                            index = idx,
                            title = rowTitle,
                            payload = effectivePayload,
                            bitmap = null,
                            svgContent = svg
                        )
                    }
                } else {
                    val bmp = if (is1D) {
                        QrCodeEncoder.encodeBarcodeBitmap(
                            content = effectivePayload,
                            format = targetFormat,
                            widthPx = exportSizePx.coerceIn(512, 2048),
                            foregroundColor = s.foregroundArgb,
                            backgroundColor = s.backgroundArgb,
                            transparentBackground = s.transparentBackground
                        ).getOrNull()
                    } else {
                        QrCodeEncoder.encodeStyledQrBitmap(
                            content = effectivePayload,
                            style = qrStyle
                        ).getOrNull()
                    }
                    if (bmp != null) {
                        result += BatchExportEntry(
                            index = idx,
                            title = rowTitle,
                            payload = effectivePayload,
                            bitmap = bmp
                        )
                    }
                }
            }
            onProgress(idx + 1)
        }
        result
    }

    private fun buildAndValidate(s: GeneratorUiState): Pair<String, String?> = when (s.selectedType) {
        GeneratorType.URL -> {
            val trimmed = s.urlInput.trim()
            if (trimmed.isEmpty() || trimmed == "https://" || trimmed == "http://") {
                "" to "Enter a website URL to generate a QR code."
            } else {
                val built = QrPayloadBuilder.buildUrl(trimmed)
                if (!built.contains('.')) {
                    "" to "Enter a valid domain name (e.g. https://example.com)."
                } else {
                    built to null
                }
            }
        }
        GeneratorType.TEXT -> {
            if (s.plainTextInput.isBlank()) "" to "Enter text to encode." else s.plainTextInput to null
        }
        GeneratorType.WIFI -> {
            if (s.wifiSsid.isBlank()) {
                "" to "Network name (SSID) is required."
            } else if (s.wifiEncryption == WifiEncryption.WPA && s.wifiPassword.length < 8) {
                "" to "WPA passwords must be at least 8 characters."
            } else if (s.wifiEncryption == WifiEncryption.WEP && s.wifiPassword.isBlank()) {
                "" to "Enter a WEP key or choose Open."
            } else {
                QrPayloadBuilder.buildWifi(s.wifiSsid, s.wifiPassword, s.wifiEncryption, s.wifiHidden) to null
            }
        }
        GeneratorType.VCARD -> {
            if (s.contactName.isBlank() && s.contactPhone.isBlank() && s.contactEmail.isBlank()) {
                "" to "Enter at least a name, phone, or email."
            } else {
                QrPayloadBuilder.buildVCard(
                    s.contactName, s.contactOrg, s.contactPhone, s.contactEmail,
                    s.contactAddress, s.contactWebsite, s.contactNote
                ) to null
            }
        }
        GeneratorType.MECARD -> {
            if (s.contactName.isBlank() && s.contactPhone.isBlank() && s.contactEmail.isBlank()) {
                "" to "Enter at least a name, phone, or email."
            } else {
                QrPayloadBuilder.buildMeCard(
                    s.contactName, s.contactPhone, s.contactEmail, s.contactOrg,
                    s.contactAddress, s.contactWebsite, s.contactNote
                ) to null
            }
        }
        GeneratorType.EMAIL -> {
            if (s.emailRecipient.isBlank()) {
                "" to "Recipient email address is required."
            } else if (!s.emailRecipient.contains('@')) {
                "" to "Enter a valid email address."
            } else {
                QrPayloadBuilder.buildEmail(s.emailRecipient, s.emailSubject, s.emailBody) to null
            }
        }
        GeneratorType.SMS -> {
            if (s.smsPhone.isBlank()) {
                "" to "Phone number is required for SMS."
            } else {
                QrPayloadBuilder.buildSms(s.smsPhone, s.smsMessage) to null
            }
        }
        GeneratorType.PHONE -> {
            if (s.phoneInput.isBlank()) "" to "Phone number is required." else QrPayloadBuilder.buildPhone(s.phoneInput) to null
        }
        GeneratorType.CALENDAR -> {
            if (s.eventTitle.isBlank()) {
                "" to "Event title is required."
            } else {
                QrPayloadBuilder.buildCalendar(
                    s.eventTitle, s.eventStartDate, s.eventStartTime,
                    s.eventEndDate, s.eventEndTime, s.eventLocation, s.eventDescription
                ) to null
            }
        }
        GeneratorType.GEO -> {
            val lat = s.geoLatitude.toDoubleOrNull()
            val lng = s.geoLongitude.toDoubleOrNull()
            if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                "" to "Enter valid latitude (-90..90) and longitude (-180..180)."
            } else {
                QrPayloadBuilder.buildGeo(lat, lng, s.geoLabel) to null
            }
        }
        GeneratorType.SOCIAL -> {
            if (s.socialHandleOrUrl.isBlank()) {
                "" to "Enter a username handle or profile URL."
            } else {
                QrPayloadBuilder.buildSocial(s.socialPlatform, s.socialHandleOrUrl) to null
            }
        }
        GeneratorType.APP_LINK -> {
            if (s.appIdOrUrl.isBlank()) {
                "" to "Enter a package name, App ID, or store URL."
            } else {
                QrPayloadBuilder.buildAppLink(s.appStoreType, s.appIdOrUrl) to null
            }
        }
        GeneratorType.PAYMENT -> {
            if (s.paymentAddress.isBlank()) {
                "" to "Enter a payment ID, IBAN, or wallet address."
            } else {
                QrPayloadBuilder.buildPayment(
                    s.paymentMethod, s.paymentAddress, s.paymentName, s.paymentAmount, s.paymentNote
                ) to null
            }
        }
        GeneratorType.PRODUCT -> {
            if (s.productGtin.isBlank() && s.productName.isBlank()) {
                "" to "Enter a product barcode/GTIN or product name."
            } else {
                QrPayloadBuilder.buildProduct(s.productGtin, s.productName, s.productBatch) to null
            }
        }
        GeneratorType.CUSTOM -> {
            if (s.customPayload.isBlank()) "" to "Enter raw payload content." else s.customPayload to null
        }
        GeneratorType.BARCODE_CODE_128,
        GeneratorType.BARCODE_EAN_13,
        GeneratorType.BARCODE_EAN_8,
        GeneratorType.BARCODE_UPC_A,
        GeneratorType.BARCODE_UPC_E,
        GeneratorType.BARCODE_CODE_39,
        GeneratorType.BARCODE_ITF -> {
            QrPayloadBuilder.validateAndNormalize1D(s.selectedType.barcodeFormat, s.barcode1DInput)
        }
    }

    class Factory(
        private val prefillText: String,
        private val prefillType: String,
        private val settingsRepository: SettingsRepository,
        private val generatedCodeRepository: GeneratedCodeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GeneratorViewModel(prefillText, prefillType, settingsRepository, generatedCodeRepository) as T
    }
}
