package com.nfcbridge.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.nfcbridge.ui.R

@Volatile
private var cachedSymbolsTypeface: Typeface? = null

@Composable
private fun rememberMaterialSymbolsTypeface(): Typeface? {
    cachedSymbolsTypeface?.let { return it }
    val context = LocalContext.current
    return remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.material_symbols_outlined) }
            .getOrNull()
            ?.also { cachedSymbolsTypeface = it }
    }
}

val MaterialSymbolsFontFamily: FontFamily = FontFamily(
    Font(R.font.material_symbols_outlined),
)

/**
 * Official Material Symbols Outlined (FILL=0, wght=400, GRAD=0, opsz=24) codepoints
 * backed by `res/font/material_symbols_outlined.ttf`.
 */
object Symbols {
    const val ACCOUNT_BALANCE_WALLET: Char = '\uE850'
    const val ADD: Char = '\uE145'
    const val ALL_INCLUSIVE: Char = '\uEB3D'
    const val ALTERNATE_EMAIL: Char = '\uE0E6'
    const val APPS: Char = '\uE5C3'
    const val ARROW_BACK: Char = '\uE5C4'
    const val ARROW_DOWNWARD: Char = '\uE5DB'
    const val ARROW_DROP_DOWN: Char = '\uE5C5'
    const val ARROW_UPWARD: Char = '\uE5D8'
    const val AUDIO_FILE: Char = '\uEB82'
    const val BEDTIME: Char = '\uF159'
    const val BLUETOOTH: Char = '\uE1A7'
    const val BLUETOOTH_DISABLED: Char = '\uE1A9'
    const val BLUETOOTH_SEARCHING: Char = '\uE60F'
    const val BOLT: Char = '\uEA0B'
    const val BOOKMARKS: Char = '\uE98B'
    const val BOOKMARK_ADD: Char = '\uE598'
    const val BRIGHTNESS_6: Char = '\uE3AB'
    const val BRIGHTNESS_AUTO: Char = '\uE1AB'
    const val BUILD: Char = '\uF8CD'
    const val CABLE: Char = '\uEFE6'
    const val CALENDAR_MONTH: Char = '\uEBCC'
    const val CHECK: Char = '\uE668'
    const val CHECK_CIRCLE: Char = '\uF0BE'
    const val CHEVRON_RIGHT: Char = '\uE5CC'
    const val CLEANING_SERVICES: Char = '\uF0FF'
    const val CLOSE: Char = '\uE5CD'
    const val CODE: Char = '\uE86F'
    const val COLORIZE: Char = '\uE3B8'
    const val COMPUTER: Char = '\uE31E'
    const val CONTACTLESS: Char = '\uEA71'
    const val CONTACTS: Char = '\uE0BA'
    const val CONTACT_PAGE: Char = '\uF22E'
    const val CONTENT_COPY: Char = '\uE14D'
    const val CONTRAST: Char = '\uEB37'
    const val DARK_MODE: Char = '\uE51C'
    const val DATABASE_SEARCH: Char = '\uF38E'
    const val DELETE: Char = '\uE92E'
    const val DELETE_HISTORY: Char = '\uF518'
    const val DELETE_SWEEP: Char = '\uE16C'
    const val DESCRIPTION: Char = '\uE873'
    const val DEVICES: Char = '\uE326'
    const val DIRECTIONS: Char = '\uE52E'
    const val DOCK_TO_LEFT: Char = '\uF7E5'
    const val DOCUMENT_SEARCH: Char = '\uF385'
    const val DOWNLOAD: Char = '\uF090'
    const val DRAG_INDICATOR: Char = '\uE945'
    const val EDIT: Char = '\uF097'
    const val EDIT_OFF: Char = '\uE950'
    const val ERROR: Char = '\uF8B6'
    const val EXTENSION: Char = '\uE87B'
    const val FILE_EXPORT: Char = '\uF3B2'
    const val FLAG: Char = '\uF0C6'
    const val FOLDER_OPEN: Char = '\uE2C8'
    const val FOLDER_ZIP: Char = '\uEB2C'
    const val GLOBE_LOCATION_PIN: Char = '\uF35D'
    const val GROUPS: Char = '\uF233'
    const val GROUP_SEARCH: Char = '\uF3CE'
    const val HISTORY: Char = '\uE8B3'
    const val HTTP: Char = '\uE902'
    const val IMAGE: Char = '\uE3F4'
    const val INFO: Char = '\uE88E'
    const val INK_ERASER: Char = '\uE6D0'
    const val KEY: Char = '\uE73C'
    const val KEYBOARD_ARROW_DOWN: Char = '\uE313'
    const val KEYBOARD_ARROW_UP: Char = '\uE316'
    const val KEY_OFF: Char = '\uEB84'
    const val LAN: Char = '\uEB2F'
    const val LIGHT_MODE: Char = '\uE518'
    const val LINK: Char = '\uE250'
    const val LINK_OFF: Char = '\uE16F'
    const val LOCAL_FLORIST: Char = '\uE545'
    const val LOCATION_ON: Char = '\uF1DB'
    const val LOCK: Char = '\uE899'
    const val LOCK_OPEN: Char = '\uE898'
    const val MAP: Char = '\uE55B'
    const val MAP_PIN_HEART: Char = '\uF298'
    const val MEDICAL_SERVICES: Char = '\uF109'
    const val MEMORY: Char = '\uE322'
    const val MONEY: Char = '\uE57D'
    const val MY_LOCATION: Char = '\uE55C'
    const val NFC: Char = '\uE1BB'
    const val NFC_OFF: Char = '\uF369'
    const val NOTIFICATIONS: Char = '\uE7F5'
    const val OPEN_IN_BROWSER: Char = '\uE89D'
    const val PALETTE: Char = '\uE40A'
    const val PAUSE: Char = '\uE034'
    const val PAYMENT: Char = '\uE8A1'
    const val PERSON: Char = '\uF0D3'
    const val PERSON_SEARCH: Char = '\uF106'
    const val PHONE: Char = '\uF0D4'
    const val PHONELINK_OFF: Char = '\uF7A5'
    const val PLAY_ARROW: Char = '\uE037'
    const val POWER_SETTINGS_NEW: Char = '\uF8C7'
    const val PUBLIC: Char = '\uE80B'
    const val QR_CODE: Char = '\uEF6B'
    const val QR_CODE_SCANNER: Char = '\uF206'
    const val REFRESH: Char = '\uE5D5'
    const val REMOVE: Char = '\uE15B'
    const val SEARCH: Char = '\uEF7A'
    const val SELL: Char = '\uF05B'
    const val SETTINGS: Char = '\uE8B8'
    const val SHARE: Char = '\uE80D'
    const val SHIELD: Char = '\uE9E0'
    const val SMARTPHONE: Char = '\uE7BA'
    const val SMS: Char = '\uE625'
    const val STREETVIEW: Char = '\uE56E'
    const val SWAP_HORIZ: Char = '\uE8D4'
    const val SYNC: Char = '\uE627'
    const val SYNC_DISABLED: Char = '\uE628'
    const val SYSTEM_UPDATE: Char = '\uF2CD'
    const val SYSTEM_UPDATE_ALT: Char = '\uE8D7'
    const val TABLE_CHART: Char = '\uE265'
    const val TASK_ALT: Char = '\uE2E6'
    const val TERMINAL: Char = '\uEB8E'
    const val TEXT_FIELDS: Char = '\uE262'
    const val TRANSLATE: Char = '\uE8E2'
    const val TRAVEL_EXPLORE: Char = '\uE2DB'
    const val TUNE: Char = '\uE429'
    const val UPLOAD_2: Char = '\uF521'
    const val USB: Char = '\uE1E0'
    const val USB_OFF: Char = '\uE4FA'
    const val VERIFIED: Char = '\uEF76'
    const val VIDEOCAM: Char = '\uE04B'
    const val VIDEO_FILE: Char = '\uEB87'
    const val VIDEO_SEARCH: Char = '\uEFC6'
    const val VIEW_IN_AR: Char = '\uEFC9'
    const val VISIBILITY: Char = '\uE8F4'
    const val VISIBILITY_OFF: Char = '\uE8F5'
    const val VOLUNTEER_ACTIVISM: Char = '\uEA70'
    const val VOLUME_UP: Char = '\uE050'
    const val WARNING: Char = '\uF083'
    const val WIFI: Char = '\uE63E'
    const val WIFI_FIND: Char = '\uEB31'
    const val WIFI_OFF: Char = '\uE648'
    const val WIFI_TETHERING: Char = '\uE1E2'
}

@Composable
fun SymbolIcon(
    symbol: Char,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
) {
    val resolvedTint = tint.takeOrElse { LocalContentColor.current }
    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        modifier
    }

    val glyphText = remember(symbol) { symbol.toString() }
    val typeface = rememberMaterialSymbolsTypeface()
    if (typeface != null) {
        val paint = remember(typeface) {
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                this.typeface = typeface
                this.textAlign = Paint.Align.CENTER
            }
        }
        Canvas(modifier = semanticsModifier.size(size)) {
            val glyphPx = size.toPx()
            paint.color = resolvedTint.toArgb()
            paint.textSize = glyphPx
            drawIntoCanvas { canvas ->
                // En Material Symbols Outlined (UPM=960), el centro vertical óptico de la caja EM está en y=+480 (0.5 * textSize sobre baseline).
                canvas.nativeCanvas.drawText(
                    glyphText,
                    this.size.width * 0.5f,
                    this.size.height * 0.5f + glyphPx * 0.5f,
                    paint,
                )
            }
        }
    } else {
        val glyphSp = with(LocalDensity.current) { size.toSp() }
        Box(
            modifier = semanticsModifier
                .size(size)
                .wrapContentSize(align = Alignment.Center, unbounded = true),
            contentAlignment = Alignment.Center,
        ) {
            @Suppress("DEPRECATION")
            BasicText(
                text = glyphText,
                style = TextStyle(
                    color = resolvedTint,
                    fontFamily = MaterialSymbolsFontFamily,
                    fontSize = glyphSp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
