package com.nfcbridge.tools.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Money
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.ui.components.CustomColorPickerDialog
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.components.rememberNfcModalBottomSheetState
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class RecordFormPickerSpec(
    val mode: RecordPickerMode,
    val icon: ImageVector,
    @StringRes val contentDescriptionRes: Int
)

private fun pickerSpecForRecordType(type: NdefRecordType): RecordFormPickerSpec? = when (type) {
    NdefRecordType.LOCATION,
    NdefRecordType.CUSTOM_LOCATION,
    NdefRecordType.PROXIMITY_SEARCH,
    NdefRecordType.STREET_VIEW -> RecordFormPickerSpec(
        mode = RecordPickerMode.LOCATION,
        icon = Icons.Default.MyLocation,
        contentDescriptionRes = ToolsR.string.tools_write_cd_location
    )
    NdefRecordType.WIFI_WSC -> RecordFormPickerSpec(
        mode = RecordPickerMode.WIFI,
        icon = NfcRecordSymbolIcons.WifiFind,
        contentDescriptionRes = ToolsR.string.tools_write_cd_wifi
    )
    NdefRecordType.BLUETOOTH_OOB -> RecordFormPickerSpec(
        mode = RecordPickerMode.BLUETOOTH,
        icon = Icons.AutoMirrored.Filled.BluetoothSearching,
        contentDescriptionRes = ToolsR.string.tools_write_cd_bt
    )
    NdefRecordType.APPLICATION -> RecordFormPickerSpec(
        mode = RecordPickerMode.APP,
        icon = Icons.Default.Search,
        contentDescriptionRes = ToolsR.string.tools_write_cd_app
    )
    NdefRecordType.PHONE,
    NdefRecordType.SMS -> RecordFormPickerSpec(
        mode = RecordPickerMode.PHONE_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_phone
    )
    NdefRecordType.VCARD -> RecordFormPickerSpec(
        mode = RecordPickerMode.VCARD_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_vcard
    )
    NdefRecordType.EMERGENCY -> RecordFormPickerSpec(
        mode = RecordPickerMode.EMERGENCY_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_emergency
    )
    NdefRecordType.FILE_LINK -> RecordFormPickerSpec(
        mode = RecordPickerMode.FILE,
        icon = NfcRecordSymbolIcons.DocumentSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_file
    )
    NdefRecordType.SEARCH -> RecordFormPickerSpec(
        mode = RecordPickerMode.SEARCH_ENGINE,
        icon = NfcRecordSymbolIcons.TravelExplore,
        contentDescriptionRes = ToolsR.string.tools_write_cd_search
    )
    NdefRecordType.SOCIAL -> RecordFormPickerSpec(
        mode = RecordPickerMode.SOCIAL_NETWORK,
        icon = NfcRecordSymbolIcons.GroupSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_social
    )
    NdefRecordType.VIDEO -> RecordFormPickerSpec(
        mode = RecordPickerMode.VIDEO_PLATFORM,
        icon = NfcRecordSymbolIcons.VideoSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_video
    )
    NdefRecordType.PAYMENT_LINK -> RecordFormPickerSpec(
        mode = RecordPickerMode.PAYMENT_PROVIDER,
        icon = NfcRecordSymbolIcons.DatabaseSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_payment
    )
    else -> null
}

@Composable
private fun lockedRecordTextFieldColors() = OutlinedTextFieldDefaults.colors(
    disabledContainerColor = Color.Transparent,
    disabledTextColor = NfcTheme.colors.textMuted,
    disabledBorderColor = NfcTheme.colors.outlineGhost.copy(alpha = 0.65f),
    disabledLabelColor = NfcTheme.colors.textMuted
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecordFormDialog(
    meta: RecordTypeMeta,
    initialFields: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val fieldState = remember(meta, initialFields) {
        mutableStateMapOf<String, String>().apply {
            meta.fields.forEach { def ->
                put(def.key, initialFields[def.key] ?: def.defaultValue)
            }
        }
    }
    var isSocialPresetLocked by remember(meta, initialFields) {
        val initNet = initialFields["network"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.SOCIAL &&
            socialNetworkPresets().any { !it.isCustom && it.prefixUrl.equals(initNet, ignoreCase = true) }
        mutableStateOf(matchesPreset)
    }
    var isSearchPresetLocked by remember(meta, initialFields) {
        val initEngine = initialFields["engine"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.SEARCH &&
            searchEnginePresets().any {
                !it.isCustom && (
                    it.domain.equals(initEngine, ignoreCase = true) ||
                        it.id.equals(initEngine, ignoreCase = true) ||
                        it.name.equals(initEngine, ignoreCase = true)
                    )
            }
        mutableStateOf(matchesPreset)
    }
    var isPaymentPresetLocked by remember(meta, initialFields) {
        val initProv = (initialFields["provider"] ?: if (meta.type == NdefRecordType.PAYMENT_LINK) "PayPal" else "").trim()
        val matchesPreset = meta.type == NdefRecordType.PAYMENT_LINK &&
            paymentProviderPresets().any { !it.isCustom && (it.name.equals(initProv, ignoreCase = true) || it.id.equals(initProv, ignoreCase = true)) }
        mutableStateOf(matchesPreset)
    }
    var isCurrencyPresetLocked by remember(meta, initialFields) {
        val initCurrency = initialFields["currency"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.PAYMENT_LINK &&
            currencyPresets().any { !it.isCustom && it.code.equals(initCurrency, ignoreCase = true) }
        mutableStateOf(matchesPreset)
    }
    var activeDatePickerKey by remember(meta) { mutableStateOf<String?>(null) }
    var activeColorPickerKey by remember(meta) { mutableStateOf<String?>(null) }
    var showAdvanced3dFields by remember(meta, initialFields) {
        val hasAdvancedPopulated = meta.type == NdefRecordType.PRINT_3D_FILAMENT &&
            PRINT_3D_ADVANCED_KEYS.any { !initialFields[it].isNullOrBlank() }
        mutableStateOf(hasAdvancedPopulated)
    }

    var videoBasePrefix by remember(meta, initialFields) {
        val rawUrl = initialFields["url"].orEmpty().trim()
        val matched = if (meta.type == NdefRecordType.VIDEO && rawUrl.isNotEmpty()) {
            when {
                rawUrl.startsWith("https://youtu.be/", ignoreCase = true) -> "https://youtu.be/"
                rawUrl.startsWith("http://youtu.be/", ignoreCase = true) -> "https://youtu.be/"
                rawUrl.startsWith("https://vimeo.com/", ignoreCase = true) -> "vimeo.com/"
                rawUrl.startsWith("vimeo.com/", ignoreCase = true) -> "vimeo.com/"
                rawUrl.startsWith("https://dai.ly/", ignoreCase = true) -> "dai.ly/"
                rawUrl.startsWith("dai.ly/", ignoreCase = true) -> "dai.ly/"
                else -> ""
            }
        } else ""
        mutableStateOf(matched)
    }
    var videoSuffix by remember(meta, initialFields) {
        val rawUrl = initialFields["url"].orEmpty().trim()
        val suffix = when {
            videoBasePrefix == "https://youtu.be/" -> rawUrl.replaceFirst(Regex("^https?://youtu\\.be/", RegexOption.IGNORE_CASE), "")
            videoBasePrefix == "vimeo.com/" -> rawUrl.replaceFirst(Regex("^(https?://)?vimeo\\.com/", RegexOption.IGNORE_CASE), "")
            videoBasePrefix == "dai.ly/" -> rawUrl.replaceFirst(Regex("^(https?://)?dai\\.ly/", RegexOption.IGNORE_CASE), "")
            else -> ""
        }
        mutableStateOf(suffix)
    }

    var isAppLinkMode by remember(meta) { mutableStateOf(false) }
    var playStoreLinkInput by remember(meta) { mutableStateOf("") }
    var isResolvingAppLink by remember(meta) { mutableStateOf(false) }
    var appLinkError by remember(meta) { mutableStateOf<String?>(null) }
    val formScope = rememberCoroutineScope()

    var activePicker by remember(meta) { mutableStateOf<RecordPickerMode?>(null) }
    val pickerSpec = remember(meta.type) { pickerSpecForRecordType(meta.type) }
    val sheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true)
    DismissKeyboardOnSheetHide(sheetState)
    val standardFieldColors = NfcTheme.outlinedTextFieldColors()
    val lockedFieldColors = lockedRecordTextFieldColors()

    NfcModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                .guardedVerticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NfcTheme.colors.accentSoft, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = null,
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = meta.localizedTitle(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pickerSpec != null && meta.type != NdefRecordType.EMERGENCY) {
                    IconButton(
                        onClick = { activePicker = pickerSpec.mode }
                    ) {
                        Icon(
                            imageVector = pickerSpec.icon,
                            contentDescription = stringResource(pickerSpec.contentDescriptionRes),
                            tint = NfcTheme.colors.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            if (meta.type == NdefRecordType.VIDEO && videoBasePrefix.isNotEmpty()) {
                OutlinedTextField(
                    value = videoBasePrefix,
                    onValueChange = {},
                    enabled = false,
                    label = { Text(stringResource(ToolsR.string.rec_field_video_platform)) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = NfcTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = lockedFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = videoSuffix,
                    onValueChange = { videoSuffix = it },
                    label = { Text(stringResource(ToolsR.string.rec_field_video_url)) },
                    placeholder = { Text(stringResource(ToolsR.string.rec_field_video_id)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = standardFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                meta.fields.forEach { def ->
                    if (meta.type == NdefRecordType.PRINT_3D_FILAMENT) {
                        if (def.key == "color2Hex") {
                            OutlinedButton(
                                onClick = { showAdvanced3dFields = !showAdvanced3dFields },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (showAdvanced3dFields) {
                                            ToolsR.string.tools_write_hide_advanced
                                        } else {
                                            ToolsR.string.tools_write_show_advanced
                                        }
                                    ),
                                    color = NfcTheme.colors.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (showAdvanced3dFields) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (def.key in PRINT_3D_ADVANCED_KEYS && !showAdvanced3dFields) {
                            return@forEach
                        }
                        print3dSectionTitleRes(def.key)?.let { secRes ->
                            FilamentFormSectionHeader(stringResource(secRes))
                        }
                    }

                    if (meta.type == NdefRecordType.EMERGENCY && def.key == "contactName") {
                        FilamentFormSectionHeader(
                            title = stringResource(ToolsR.string.rec_field_emg_contact_section),
                            emphasizeTitle = true,
                            actionIcon = pickerSpec?.icon ?: Icons.Default.PersonSearch,
                            actionContentDescription = pickerSpec?.let { stringResource(it.contentDescriptionRes) },
                            onActionClick = { activePicker = RecordPickerMode.EMERGENCY_CONTACT }
                        )
                    }

                    val is3dColorField = meta.type == NdefRecordType.PRINT_3D_FILAMENT &&
                        def.key in PRINT_3D_COLOR_KEYS
                    val is3dTagsField = meta.type == NdefRecordType.PRINT_3D_FILAMENT && def.key == "tags"
                    val is3dCertsField = meta.type == NdefRecordType.PRINT_3D_FILAMENT && def.key == "certifications"
                    val isPaymentCurrencyField = meta.type == NdefRecordType.PAYMENT_LINK && def.key == "currency"

                    if (meta.type == NdefRecordType.APPLICATION && def.key == "package" && isAppLinkMode) {
                        val emptyLinkErr = stringResource(ToolsR.string.rec_app_link_err_empty)
                        val invalidLinkErr = stringResource(ToolsR.string.rec_app_link_err_invalid)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = playStoreLinkInput,
                                onValueChange = {
                                    playStoreLinkInput = it
                                    appLinkError = null
                                },
                                label = {
                                    Text(
                                        text = stringResource(ToolsR.string.rec_field_play_store_link),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(ToolsR.string.rec_ph_play_store_link),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = NfcTheme.inputShape,
                                colors = standardFieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isResolvingAppLink) {
                                        val raw = playStoreLinkInput.trim()
                                        if (raw.isEmpty()) {
                                            appLinkError = emptyLinkErr
                                            return@clickable
                                        }
                                        isResolvingAppLink = true
                                        appLinkError = null
                                        formScope.launch {
                                            val pkg = resolvePlayStorePackageId(raw)
                                            isResolvingAppLink = false
                                            if (pkg != null) {
                                                fieldState["package"] = pkg
                                            } else {
                                                appLinkError = invalidLinkErr
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isResolvingAppLink) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = NfcTheme.colors.accentContent
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = stringResource(ToolsR.string.rec_app_link_search_cd),
                                            tint = NfcTheme.colors.accentContent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (!appLinkError.isNullOrBlank()) {
                            Text(
                                text = appLinkError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RedDisconnect
                            )
                        }
                    }

                    if (def.options.isNotEmpty()) {
                        var expandedMenu by remember(def.key) { mutableStateOf(false) }
                        var menuWidthPx by remember(def.key) { mutableIntStateOf(0) }
                        val currentOpt = fieldState[def.key].orEmpty().ifBlank { def.defaultValue }
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth()
                                .onGloballyPositioned { menuWidthPx = it.size.width }
                        ) {
                            Surface(
                                shape = NfcTheme.inputShape,
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(NfcTheme.inputShape)
                                    .clickable { expandedMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = def.localizedLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NfcTheme.colors.textMuted
                                        )
                                        Text(
                                            text = localizedOptionLabel(currentOpt),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = NfcTheme.colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.textMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            ToolsStyledDropdownMenu(
                                expanded = expandedMenu,
                                onDismissRequest = { expandedMenu = false },
                                matchWidthPx = menuWidthPx
                            ) {
                                def.options.forEach { option ->
                                    ToolsStyledDropdownItem(
                                        text = localizedOptionLabel(option),
                                        selected = option == currentOpt,
                                        onClick = {
                                            fieldState[def.key] = option
                                            expandedMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    } else if (is3dColorField) {
                        FilamentHexColorFieldRow(
                            label = def.localizedLabel(),
                            placeholder = def.localizedPlaceholder(),
                            value = fieldState[def.key].orEmpty(),
                            onValueChange = { raw ->
                                fieldState[def.key] = raw.removePrefix("#").uppercase(Locale.ROOT).take(8)
                            },
                            onOpenColorPicker = { activeColorPickerKey = def.key },
                            colors = standardFieldColors
                        )
                    } else if (isPaymentCurrencyField) {
                        val phText = def.localizedPlaceholder()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = fieldState[def.key].orEmpty(),
                                onValueChange = { if (!isCurrencyPresetLocked) fieldState[def.key] = it.uppercase(Locale.ROOT) },
                                enabled = !isCurrencyPresetLocked,
                                label = { Text(def.localizedLabel()) },
                                placeholder = { if (phText.isNotEmpty()) Text(phText) },
                                trailingIcon = if (isCurrencyPresetLocked) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                shape = NfcTheme.inputShape,
                                colors = if (isCurrencyPresetLocked) lockedFieldColors else standardFieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activePicker = RecordPickerMode.CURRENCY }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Money,
                                        contentDescription = stringResource(ToolsR.string.tools_write_cd_currency),
                                        tint = NfcTheme.colors.accentContent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    } else if (is3dTagsField || is3dCertsField) {
                        FilamentPickerActionRow(
                            label = def.localizedLabel(),
                            summaryText = fieldState[def.key].orEmpty().ifBlank {
                                stringResource(ToolsR.string.rec_opt_none)
                            },
                            icon = if (is3dTagsField) Icons.Default.Sell else Icons.Default.Verified,
                            onClick = {
                                activePicker = if (is3dTagsField) {
                                    RecordPickerMode.FILAMENT_TAGS
                                } else {
                                    RecordPickerMode.FILAMENT_CERTIFICATIONS
                                }
                            }
                        )
                    } else {
                        val isLockedSocialNetwork =
                            meta.type == NdefRecordType.SOCIAL && def.key == "network" && isSocialPresetLocked
                        val isLockedSearchEngine =
                            meta.type == NdefRecordType.SEARCH && def.key == "engine" && isSearchPresetLocked
                        val isLockedPaymentProvider =
                            meta.type == NdefRecordType.PAYMENT_LINK && def.key == "provider" && isPaymentPresetLocked
                        val isLockedField = isLockedSocialNetwork || isLockedSearchEngine || isLockedPaymentProvider
                        val isDatePickerField =
                            (meta.type == NdefRecordType.EMERGENCY && def.key == "birthDate") ||
                                (meta.type == NdefRecordType.PRINT_3D_FILAMENT && (def.key == "manufactureDate" || def.key == "expirationDate"))
                        val phText = def.localizedPlaceholder()
                        OutlinedTextField(
                            value = fieldState[def.key].orEmpty(),
                            onValueChange = { if (!isLockedField) fieldState[def.key] = it },
                            enabled = !isLockedField,
                            label = {
                                Text(
                                    text = def.localizedLabel(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            placeholder = {
                                if (phText.isNotEmpty()) {
                                    Text(
                                        text = phText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            trailingIcon = when {
                                isLockedField -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                isDatePickerField -> {
                                    {
                                        IconButton(onClick = { activeDatePickerKey = def.key }) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = stringResource(ToolsR.string.tools_write_pick_date),
                                                tint = NfcTheme.colors.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                else -> null
                            },
                            singleLine = def.singleLine,
                            shape = NfcTheme.inputShape,
                            colors = if (isLockedField) lockedFieldColors else standardFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel))
                }
                Button(
                    onClick = {
                        val out = fieldState.toMutableMap()
                        if (meta.type == NdefRecordType.VIDEO && videoBasePrefix.isNotEmpty()) {
                            out["url"] = videoBasePrefix + videoSuffix.trim().trimStart('/')
                        }
                        onSave(out)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors()
                ) {
                    Text(stringResource(ToolsR.string.tools_action_accept), fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    val dateFieldKey = activeDatePickerKey
    if (dateFieldKey != null) {
        val datePickerState = rememberDatePickerState()
        val pattern = if (dateFieldKey == "birthDate") "dd/MM/yyyy" else "yyyy-MM-dd"
        val datePickerColors = DatePickerDefaults.colors(
            containerColor = NfcTheme.colors.surfaceCard,
            titleContentColor = NfcTheme.colors.textMuted,
            headlineContentColor = NfcTheme.colors.textPrimary,
            weekdayContentColor = NfcTheme.colors.textMuted,
            subheadContentColor = NfcTheme.colors.textPrimary,
            navigationContentColor = NfcTheme.colors.textPrimary,
            yearContentColor = NfcTheme.colors.textPrimary,
            currentYearContentColor = NfcTheme.colors.accentContent,
            selectedYearContentColor = NfcTheme.colors.onAccent,
            selectedYearContainerColor = NfcTheme.colors.accent,
            dayContentColor = NfcTheme.colors.textPrimary,
            selectedDayContentColor = NfcTheme.colors.onAccent,
            selectedDayContainerColor = NfcTheme.colors.accent,
            todayContentColor = NfcTheme.colors.accentContent,
            todayDateBorderColor = NfcTheme.colors.accentOutline,
            dividerColor = NfcTheme.colors.outlineGhost
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePickerKey = null },
            colors = datePickerColors,
            tonalElevation = 0.dp,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            fieldState[dateFieldKey] = fmt.format(Date(millis))
                        }
                        activeDatePickerKey = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = NfcTheme.colors.accentContent)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_accept), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeDatePickerKey = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = NfcTheme.colors.textMuted)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState, colors = datePickerColors)
        }
    }

    val colorFieldKey = activeColorPickerKey
    if (colorFieldKey != null) {
        val initialParsedColor = parseHexColorOrNull(fieldState[colorFieldKey].orEmpty()) ?: NfcTheme.colors.accent
        CustomColorPickerDialog(
            initialColor = initialParsedColor,
            onColorSelected = { pickedColor ->
                fieldState[colorFieldKey] = String.format(Locale.US, "%06X", pickedColor.toArgb() and 0xFFFFFF)
            },
            onDismissRequest = { activeColorPickerKey = null }
        )
    }

    val currentPicker = activePicker
    if (currentPicker != null) {
        RecordPickerOverlayDialog(
            mode = currentPicker,
            initialFields = fieldState.toMap(),
            onDismiss = { activePicker = null },
            onApplyFields = { updates ->
                if (updates.containsKey("__social_custom")) {
                    val custom = updates["__social_custom"] == "true"
                    isSocialPresetLocked = !custom
                    if (!custom) {
                        fieldState["network"] = updates["network"].orEmpty()
                    }
                } else if (updates.containsKey("__search_custom")) {
                    val wasLocked = isSearchPresetLocked
                    val custom = updates["__search_custom"] == "true"
                    isSearchPresetLocked = !custom
                    if (!custom) {
                        fieldState["engine"] = updates["engine"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["engine"] = ""
                    }
                } else if (updates.containsKey("__payment_custom")) {
                    val wasLocked = isPaymentPresetLocked
                    val custom = updates["__payment_custom"] == "true"
                    isPaymentPresetLocked = !custom
                    if (!custom) {
                        fieldState["provider"] = updates["provider"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["provider"] = ""
                    }
                } else if (updates.containsKey("__currency_custom")) {
                    val wasLocked = isCurrencyPresetLocked
                    val custom = updates["__currency_custom"] == "true"
                    isCurrencyPresetLocked = !custom
                    if (!custom) {
                        fieldState["currency"] = updates["currency"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["currency"] = ""
                    }
                } else if (updates.containsKey("__video_base")) {
                    val newBase = updates["__video_base"].orEmpty()
                    videoBasePrefix = newBase
                    videoSuffix = ""
                } else if (updates.containsKey("__app_by_link")) {
                    isAppLinkMode = true
                    appLinkError = null
                } else {
                    if (meta.type == NdefRecordType.APPLICATION && updates.containsKey("package")) {
                        isAppLinkMode = false
                        appLinkError = null
                    }
                    updates.forEach { (k, v) ->
                        fieldState[k] = v
                    }
                }
            }
        )
    }
}

private val PRINT_3D_COLOR_KEYS = setOf("colorHex", "color2Hex", "color3Hex", "color4Hex")

private val PRINT_3D_ADVANCED_KEYS = setOf(
    "color2Hex", "color3Hex", "color4Hex", "ral",
    "preheatTemp", "chamberTemp", "chamberTempMin", "chamberTempMax", "dryingTemp", "dryingTime",
    "minNozzleDiameter", "tdHueForge", "shoreA", "shoreD",
    "measuredWeight", "emptySpoolWeight", "nominalLength", "measuredLength",
    "coreDiameter", "spoolWidth", "outerDiameter", "hubDiameter",
    "tags", "certifications", "abbreviation", "country",
    "gtin", "unitId", "productId", "materialId", "manufactureDate", "expirationDate"
)

@StringRes
private fun print3dSectionTitleRes(fieldKey: String): Int? = when (fieldKey) {
    "color2Hex" -> ToolsR.string.rec_sec_3d_colors
    "preheatTemp" -> ToolsR.string.rec_sec_3d_temps
    "minNozzleDiameter" -> ToolsR.string.rec_sec_3d_print
    "measuredWeight" -> ToolsR.string.rec_sec_3d_spool
    "tags" -> ToolsR.string.rec_sec_3d_props
    "gtin" -> ToolsR.string.rec_sec_3d_trace
    else -> null
}

private fun parseHexColorOrNull(raw: String): Color? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        return null
    }
    return try {
        Color(android.graphics.Color.parseColor("#$clean"))
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
private fun FilamentFormSectionHeader(
    title: String,
    emphasizeTitle: Boolean = false,
    actionIcon: ImageVector? = null,
    actionContentDescription: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(color = NfcTheme.colors.outlineGhost)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = if (emphasizeTitle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontSize = if (emphasizeTitle) 16.sp else MaterialTheme.typography.titleSmall.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.accentContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (actionIcon != null && onActionClick != null) {
                IconButton(
                    onClick = onActionClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = actionContentDescription,
                        tint = NfcTheme.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilamentHexColorFieldRow(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onOpenColorPicker: () -> Unit,
    colors: androidx.compose.material3.TextFieldColors
) {
    val parsedColor = remember(value) { parseHexColorOrNull(value) }
    val iconTint = if (parsedColor != null) {
        val luminance = 0.299f * parsedColor.red + 0.587f * parsedColor.green + 0.114f * parsedColor.blue
        if (luminance > 0.55f) Color(0xFF101211) else Color.White
    } else {
        NfcTheme.colors.textPrimary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
            prefix = { Text("#", color = NfcTheme.colors.textMuted) },
            singleLine = true,
            shape = NfcTheme.inputShape,
            colors = colors,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(parsedColor ?: NfcTheme.colors.surfaceElevated)
                .border(
                    width = if (parsedColor != null) 2.dp else 1.dp,
                    color = if (parsedColor != null) iconTint else NfcTheme.colors.outlineGhost,
                    shape = CircleShape
                )
                .clickable(onClick = onOpenColorPicker),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Colorize,
                contentDescription = stringResource(ToolsR.string.tools_write_pick_color),
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FilamentPickerActionRow(
    label: String,
    summaryText: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = NfcTheme.inputShape,
        color = NfcTheme.colors.surfaceElevated,
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(NfcTheme.inputShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = NfcTheme.colors.textMuted
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NfcTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = NfcTheme.colors.accentContent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private val ANDROID_PACKAGE_ID_REGEX =
    Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

private val PLAY_STORE_URL_ID_REGEX =
    Regex("""(?:play\.google\.com/store/apps/details|market://details)\?[^"'\s<>]*\bid=([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)+)""")

private fun isValidAndroidPackageId(candidate: String): Boolean {
    val clean = candidate.trim()
    return clean.length in 3..255 && ANDROID_PACKAGE_ID_REGEX.matches(clean)
}

private fun extractPlayStorePackageFromUrl(rawUrl: String, depth: Int = 0): String? {
    if (depth > 2) return null
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val normalized = if (
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("market://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }

    runCatching {
        val uri = Uri.parse(normalized)
        val idParam = uri.getQueryParameter("id")?.trim().orEmpty()
        if (isValidAndroidPackageId(idParam)) return idParam

        val nested = uri.getQueryParameter("link") ?: uri.getQueryParameter("url")
        if (!nested.isNullOrBlank()) {
            extractPlayStorePackageFromUrl(nested, depth + 1)?.let { return it }
        }
    }

    return PLAY_STORE_URL_ID_REGEX.find(normalized)?.groupValues?.getOrNull(1)
        ?.takeIf(::isValidAndroidPackageId)
}

private suspend fun resolvePlayStorePackageId(rawInput: String): String? = withContext(Dispatchers.IO) {
    extractPlayStorePackageFromUrl(rawInput)?.let { return@withContext it }

    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return@withContext null
    val startUrl = if (
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }

    var currentUrl = startUrl
    repeat(6) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(currentUrl)
            val proto = url.protocol.lowercase(Locale.ROOT)
            if (proto != "http" && proto != "https") return@withContext null

            conn = (url.openConnection() as? HttpURLConnection) ?: return@withContext null
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 6_000
            conn.readTimeout = 6_000
            conn.requestMethod = "GET"
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"
            )

            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank()) {
                val resolvedNext = runCatching { URL(url, location).toString() }.getOrElse { location }
                extractPlayStorePackageFromUrl(resolvedNext)?.let { return@withContext it }
                currentUrl = resolvedNext
                return@repeat
            }

            if (code in 200..299) {
                extractPlayStorePackageFromUrl(conn.url.toString())?.let { return@withContext it }
                val snippet = conn.inputStream.bufferedReader().use { reader ->
                    val buf = CharArray(65_536)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
                PLAY_STORE_URL_ID_REGEX.find(snippet)?.groupValues?.getOrNull(1)
                    ?.takeIf(::isValidAndroidPackageId)
                    ?.let { return@withContext it }
            }
            return@withContext null
        } catch (_: Exception) {
            return@withContext null
        } finally {
            conn?.disconnect()
        }
    }
    null
}
