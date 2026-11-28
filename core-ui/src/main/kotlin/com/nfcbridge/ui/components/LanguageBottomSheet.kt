package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.OutlineGhost
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.SurfaceElevated
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

data class LanguageOption(
    val code: String,
    val title: String,
    val subtitle: String,
    val iconVector: ImageVector? = null,
    val textBadge: String? = null
)

/**
 * Panel inferior (BottomSheet) para la selección de idioma de la aplicación.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageBottomSheet(
    currentLanguageCode: String,
    onLanguageSelected: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        val baseContext = LocalContext.current
        val baseConfig = LocalConfiguration.current
        val sheetLocalizedContext = androidx.compose.runtime.remember(currentLanguageCode, baseContext, baseConfig) {
            val targetLocale = when (currentLanguageCode) {
                "es" -> java.util.Locale("es")
                "en" -> java.util.Locale("en")
                else -> {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                        android.content.res.Resources.getSystem().configuration.locales[0]
                    } else {
                        @Suppress("DEPRECATION")
                        android.content.res.Resources.getSystem().configuration.locale
                    }
                }
            }
            val cfg = android.content.res.Configuration(baseConfig).apply {
                setLocale(targetLocale)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    setLocales(android.os.LocaleList(targetLocale))
                }
            }
            baseContext.createConfigurationContext(cfg)
        }
        val sheetLocalizedConfig = androidx.compose.runtime.remember(sheetLocalizedContext) {
            sheetLocalizedContext.resources.configuration
        }

        CompositionLocalProvider(
            LocalConfiguration provides sheetLocalizedConfig,
            LocalContext provides sheetLocalizedContext
        ) {
            androidx.compose.runtime.key(currentLanguageCode) {
                val res = sheetLocalizedContext.resources
                val availableLanguages = listOf(
                    LanguageOption(
                        code = "system",
                        title = res.getString(R.string.language_system),
                        subtitle = res.getString(R.string.language_system_desc),
                        iconVector = Icons.Outlined.Settings
                    ),
                    LanguageOption(
                        code = "en",
                        title = res.getString(R.string.language_english),
                        subtitle = res.getString(R.string.language_english_desc),
                        textBadge = "EN"
                    ),
                    LanguageOption(
                        code = "es",
                        title = res.getString(R.string.language_spanish),
                        subtitle = res.getString(R.string.language_spanish_desc),
                        textBadge = "ES"
                    )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Encabezado
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = res.getString(R.string.language_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = res.getString(R.string.language_sheet_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NfcTheme.colors.textMuted,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Lista de opciones
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        availableLanguages.forEach { option ->
                            val isSelected = option.code.equals(currentLanguageCode, ignoreCase = true)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onLanguageSelected(option.code)
                                    },
                                color = if (isSelected) NfcTheme.colors.accent.copy(alpha = 0.12f) else NfcTheme.colors.surfaceCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.outlineGhost
                                )
                            ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f).padding(end = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) NfcTheme.colors.accent.copy(alpha = 0.2f) else NfcTheme.colors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (option.iconVector != null) {
                                        Icon(
                                            imageVector = option.iconVector,
                                            contentDescription = null,
                                            tint = if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else if (!option.textBadge.isNullOrBlank()) {
                                        Text(
                                            text = option.textBadge,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.textPrimary
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NfcTheme.colors.textMuted,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(NfcTheme.colors.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = stringResource(R.string.selected_label),
                                        tint = NfcTheme.colors.onAccent,
                                        modifier = Modifier.size(16.dp)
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

