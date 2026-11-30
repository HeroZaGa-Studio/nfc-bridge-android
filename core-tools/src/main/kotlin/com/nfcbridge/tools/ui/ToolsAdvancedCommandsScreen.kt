package com.nfcbridge.tools.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.RawConsoleEntry
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.NfcIoClass
import com.nfcbridge.tools.storage.AccordionCategoryPrefs
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardSheetLazyScroll
import com.nfcbridge.ui.components.rememberNfcModalBottomSheetState
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolsAdvancedCommandsView(
    controller: ToolsController,
    rawHistory: List<RawConsoleEntry>
) {
    val context = LocalContext.current
    val savedCustomCommands by controller.savedRawCommands.collectAsState()
    var selectedIoClass by rememberSaveable { mutableStateOf(NfcIoClass.NFC_A) }
    var showIoClassMenu by remember { mutableStateOf(false) }
    var rawCmdInput by rememberSaveable { mutableStateOf("") }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showSaveCustomSheet by remember { mutableStateOf(false) }
    var customCmdNameInput by remember { mutableStateOf("") }
    var customCmdHexInput by remember { mutableStateOf("") }
    var customCmdIoClass by remember { mutableStateOf(NfcIoClass.NFC_A) }
    var showCustomIoMenu by remember { mutableStateOf(false) }
    var collapsedCategories by remember {
        mutableStateOf(
            AccordionCategoryPrefs.loadCollapsedIds(context, AccordionCategoryPrefs.KEY_PRESET_COMMANDS)
        )
    }

    val staticCategories = remember(context.resources.configuration) {
        buildStaticAdvancedCommandCategories(context)
    }

    val categories = remember(savedCustomCommands, staticCategories, context.resources.configuration) {
        if (savedCustomCommands.isEmpty()) {
            staticCategories
        } else {
            val customCat = AdvancedCommandCategory(
                id = "custom",
                title = context.getString(ToolsR.string.tools_other_cat_custom),
                items = savedCustomCommands.map { saved ->
                    AdvancedCommandPreset(
                        title = saved.name,
                        hex = saved.hex,
                        ioClass = saved.ioClass,
                        savedId = saved.id
                    )
                }
            )
            listOf(customCat) + staticCategories
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToolsCard(itemSpacing = 0.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(ToolsR.string.tools_other_io_class_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
                var ioMenuWidthPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { ioMenuWidthPx = it.size.width }
                ) {
                    Surface(
                        shape = NfcTheme.inputShape,
                        color = NfcTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(NfcTheme.inputShape)
                            .clickable { showIoClassMenu = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedIoClass.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = NfcTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    ToolsStyledDropdownMenu(
                        expanded = showIoClassMenu,
                        onDismissRequest = { showIoClassMenu = false },
                        matchWidthPx = ioMenuWidthPx
                    ) {
                        NfcIoClass.entries.forEach { ioClass ->
                            ToolsStyledDropdownItem(
                                text = ioClass.label,
                                selected = ioClass == selectedIoClass,
                                onClick = {
                                    selectedIoClass = ioClass
                                    showIoClassMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hasValidHex = remember(rawCmdInput) { NdefCodec.parseHexCommandSequence(rawCmdInput).isNotEmpty() }
                OutlinedTextField(
                    value = rawCmdInput,
                    onValueChange = { rawCmdInput = it },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_data_hex_ph), style = MonoSmall) },
                    label = { Text(stringResource(ToolsR.string.tools_other_data_hex)) },
                    textStyle = MonoSmall,
                    singleLine = true,
                    trailingIcon = {
                        if (hasValidHex) {
                            IconButton(
                                onClick = {
                                    customCmdNameInput = ""
                                    customCmdHexInput = rawCmdInput
                                    customCmdIoClass = selectedIoClass
                                    showSaveCustomSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = stringResource(ToolsR.string.tools_other_save_custom_cd),
                                    tint = NfcTheme.colors.accentContent
                                )
                            }
                        }
                    },
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = NfcTheme.inputShape,
                    color = NfcTheme.colors.surfaceElevated,
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(56.dp)
                        .clip(NfcTheme.inputShape)
                        .clickable { showPresetsSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(ToolsR.string.tools_other_freq_cmds),
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    val commands = NdefCodec.parseHexCommandSequence(rawCmdInput)
                    if (commands.isEmpty()) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_hex_invalid), Toast.LENGTH_SHORT).show()
                    } else {
                        controller.prepareRawCommandHex(rawCmdInput, selectedIoClass)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = NfcTheme.filledButtonBorder(),
                colors = NfcTheme.filledButtonColors()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(ToolsR.string.tools_other_send_cmd), fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(ToolsR.string.tools_other_logs_header),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { controller.clearRawConsoleHistory() },
                    enabled = rawHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_clear), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        val formatted = rawHistory.joinToString("\n\n") { entry ->
                            buildString {
                                if (entry.ioClassLabel.isNotBlank()) appendLine("[${entry.ioClassLabel}]")
                                appendLine("TX > ${entry.commandHex}")
                                append("RX < ${entry.responseHex}")
                            }
                        }
                        copyToClipboardWithToast(
                            context = context,
                            label = "NFC Logs",
                            value = formatted,
                            toastMessage = context.getString(ToolsR.string.tools_other_logs_copied)
                        )
                    },
                    enabled = rawHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_other_copy_clip), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NfcTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (rawHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(ToolsR.string.tools_other_waiting_cmd),
                        style = MonoSmall,
                        color = NfcTheme.colors.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rawHistory, key = { it.id }) { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (entry.ioClassLabel.isNotBlank()) {
                                Text(
                                    text = "> [${entry.ioClassLabel}]",
                                    style = MonoSmall,
                                    color = NfcTheme.colors.accentContent
                                )
                            }
                            Text(
                                text = "TX > ${entry.commandHex}",
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                            Text(
                                text = "RX < ${entry.responseHex}",
                                style = MonoSmall,
                                color = if (entry.isError) RedDisconnect else LedGreen
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPresetsSheet) {
        val sheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true)
        NfcModalBottomSheet(
            onDismissRequest = { showPresetsSheet = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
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
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = NfcTheme.colors.accentContent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(ToolsR.string.tools_other_freq_cmds),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NfcTheme.colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            customCmdNameInput = ""
                            customCmdHexInput = rawCmdInput
                            customCmdIoClass = selectedIoClass
                            showSaveCustomSheet = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(ToolsR.string.tools_other_save_cmd_title),
                            tint = NfcTheme.colors.accentContent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val cardSurfaceColor = NfcTheme.colors.surfaceElevated
                val outlineStrokeColor = NfcTheme.colors.outlineGhost
                val presetsListState = rememberLazyListState()
                LazyColumn(
                    state = presetsListState,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .guardSheetLazyScroll(presetsListState),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = categories,
                        key = { "cat_${it.id}" },
                        contentType = { "preset_category_card" }
                    ) { category ->
                        val isExpanded = category.items.isNotEmpty() && !collapsedCategories.contains(category.id)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardSurfaceColor,
                            border = BorderStroke(1.dp, outlineStrokeColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            collapsedCategories = AccordionCategoryPrefs.toggleCollapsed(
                                                context = context,
                                                key = AccordionCategoryPrefs.KEY_PRESET_COMMANDS,
                                                categoryId = category.id,
                                                currentCollapsed = collapsedCategories
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.textMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        category.items.forEach { preset ->
                                            HorizontalDivider(color = outlineStrokeColor)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        rawCmdInput = preset.hex
                                                        selectedIoClass = preset.ioClass
                                                        showPresetsSheet = false
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Memory,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.textMuted,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = preset.title,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            color = NfcTheme.colors.textPrimary,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = preset.ioClass.label.substringBefore(" "),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = NfcTheme.colors.accentContent
                                                        )
                                                    }
                                                    if (!preset.subtitle.isNullOrBlank()) {
                                                        Text(
                                                            text = preset.subtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = NfcTheme.colors.textMuted
                                                        )
                                                    }
                                                    Text(
                                                        text = preset.hex,
                                                        style = MonoSmall,
                                                        color = NfcTheme.colors.textMuted,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (preset.savedId != null) {
                                                    IconButton(
                                                        onClick = { controller.deleteCustomRawCommand(preset.savedId) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = stringResource(ToolsR.string.tools_other_del_saved_cmd),
                                                            tint = NfcTheme.colors.textMuted,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveCustomSheet) {
        val saveSheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true)
        DismissKeyboardOnSheetHide(saveSheetState)
        NfcModalBottomSheet(
            onDismissRequest = { showSaveCustomSheet = false },
            sheetState = saveSheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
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
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = null,
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(ToolsR.string.tools_other_save_custom_cd),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = customCmdNameInput,
                    onValueChange = { customCmdNameInput = it },
                    label = { Text(stringResource(ToolsR.string.tools_other_cmd_name_label)) },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_cmd_name_ph)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customCmdHexInput,
                    onValueChange = { customCmdHexInput = it },
                    label = { Text(stringResource(ToolsR.string.tools_other_data_hex)) },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_custom_hex_ph)) },
                    textStyle = MonoSmall,
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                var customIoMenuWidthPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { customIoMenuWidthPx = it.size.width }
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
                            .clickable { showCustomIoMenu = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(ToolsR.string.tools_other_io_class_value, customCmdIoClass.label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = NfcTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    ToolsStyledDropdownMenu(
                        expanded = showCustomIoMenu,
                        onDismissRequest = { showCustomIoMenu = false },
                        matchWidthPx = customIoMenuWidthPx
                    ) {
                        NfcIoClass.entries.forEach { ioClass ->
                            ToolsStyledDropdownItem(
                                text = ioClass.label,
                                selected = ioClass == customCmdIoClass,
                                onClick = {
                                    customCmdIoClass = ioClass
                                    showCustomIoMenu = false
                                }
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
                        onClick = { showSaveCustomSheet = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_cancel))
                    }
                    Button(
                        onClick = {
                            if (customCmdNameInput.isBlank()) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_cmd_name_empty), Toast.LENGTH_SHORT).show()
                            } else if (NdefCodec.parseHexCommandSequence(customCmdHexInput).isEmpty()) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_hex_invalid_short), Toast.LENGTH_SHORT).show()
                            } else {
                                controller.saveCustomRawCommand(
                                    name = customCmdNameInput,
                                    hex = customCmdHexInput,
                                    ioClass = customCmdIoClass
                                )
                                collapsedCategories = AccordionCategoryPrefs.ensureExpanded(
                                    context = context,
                                    key = AccordionCategoryPrefs.KEY_PRESET_COMMANDS,
                                    categoryId = "custom",
                                    currentCollapsed = collapsedCategories
                                )
                                showSaveCustomSheet = false
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_cmd_saved), Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = NfcTheme.filledButtonBorder(),
                        colors = NfcTheme.filledButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_save), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
