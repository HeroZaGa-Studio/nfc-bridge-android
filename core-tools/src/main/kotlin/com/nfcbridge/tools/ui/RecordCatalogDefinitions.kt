package com.nfcbridge.tools.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType

data class RecordFieldDef(
    val key: String,
    val label: String,
    val placeholder: String = "",
    val singleLine: Boolean = true,
    val defaultValue: String = "",
    val options: List<String> = emptyList(),
    @StringRes val labelRes: Int = 0,
    @StringRes val placeholderRes: Int = 0
)

data class RecordTypeMeta(
    val type: NdefRecordType,
    val category: NdefRecordCategory,
    val title: String,
    val icon: ImageVector,
    val fields: List<RecordFieldDef>,
    val description: String = "",
    @StringRes val titleRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
)

@Composable
internal fun RecordTypeMeta.localizedTitle(): String =
    if (titleRes != 0) stringResource(titleRes) else title

@Composable
internal fun RecordTypeMeta.localizedDescription(): String =
    if (descriptionRes != 0) stringResource(descriptionRes) else description

@Composable
internal fun RecordFieldDef.localizedLabel(): String =
    if (labelRes != 0) stringResource(labelRes) else label

@Composable
internal fun RecordFieldDef.localizedPlaceholder(): String =
    if (placeholderRes != 0) stringResource(placeholderRes) else placeholder

@StringRes
internal fun emergencyOptionLabelRes(option: String): Int = when (option) {
    "en", "Inglés (recomendado)" -> ToolsR.string.emg_opt_lang_en
    "es", "Español" -> ToolsR.string.emg_opt_lang_es
    "fr", "Francés" -> ToolsR.string.emg_opt_lang_fr
    "de", "Alemán" -> ToolsR.string.emg_opt_lang_de
    "unknown", "Desconocido" -> ToolsR.string.emg_opt_unknown
    "unspecified", "No especificado" -> ToolsR.string.emg_opt_unspecified
    "yes", "Sí" -> ToolsR.string.emg_opt_yes
    "no", "No" -> ToolsR.string.emg_opt_no
    "none", "Ninguno" -> ToolsR.string.rec_opt_none
    else -> 0
}

@Composable
internal fun localizedOptionLabel(option: String): String {
    val res = emergencyOptionLabelRes(option)
    return if (res != 0) stringResource(res) else option
}

@StringRes
internal fun categoryLabelRes(category: NdefRecordCategory): Int = when (category) {
    NdefRecordCategory.BASICS_WEB -> ToolsR.string.rec_cat_basics
    NdefRecordCategory.COMMUNICATION -> ToolsR.string.rec_cat_comm
    NdefRecordCategory.GEOLOCATION -> ToolsR.string.rec_cat_geo
    NdefRecordCategory.CONNECTIVITY_TECH -> ToolsR.string.rec_cat_tech
}

internal object NfcRecordSymbolIcons {
    val GlobeLocationPin: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlobeLocationPin",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2q1.9 0 3.6.663T18.625 4.5t2.2 2.775t1.1 3.475q-.5-.275-1.05-.45t-1.125-.25q-.475-1.875-1.713-3.3T15 4.6V5q0 .825-.587 1.413T13 7h-2v2q0 .425-.288.713T10 10H8v2h6.5q-.725.8-1.112 1.8T13 15.9q0 1.95.775 3.025t2 2.35q-.9.35-1.85.538T12 22m-1-2.05V18q-.825 0-1.412-.587T9 16v-1l-4.8-4.8q-.075.45-.137.9T4 12q0 3.025 1.988 5.3T11 19.95m9.063-2.887q.437-.438.437-1.063t-.425-1.062t-1.05-.438q-.65 0-1.088.438T17.5 16t.438 1.063T19 17.5t1.063-.437M19 22q-.075 0-.4-.275l-.1-.175q-.55-.95-1.388-1.687T15.676 18.2q-.35-.5-.513-1.088T15 15.9q0-1.65 1.175-2.775T19 12t2.825 1.125T23 15.9q0 .625-.162 1.213t-.513 1.087q-.6.925-1.437 1.663T19.5 21.55l-.1.175q-.05.125-.162.2T19 22"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val MapPinHeart: ImageVector by lazy {
        ImageVector.Builder(
            name = "MapPinHeart",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 14.3q1.35-1.25 2.1-2t1.175-1.25q.4-.5.563-.925T16 9.2q0-.9-.65-1.55T13.8 7q-.525 0-1.013.212T12 7.8q-.3-.375-.775-.587T10.2 7q-.9 0-1.55.65T8 9.2q0 .525.15.925t.55.9q.425.5 1.15 1.25T12 14.3m0 7.7q-4.025-3.425-6.012-6.362T4 10.2q0-3.75 2.413-5.975T12 2t5.588 2.225T20 10.2q0 2.5-1.987 5.438T12 22"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val WifiFind: ImageVector by lazy {
        ImageVector.Builder(
            name = "WifiFind",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 21L0 8.975q2.325-2.325 5.388-3.65T12 4t6.613 1.325T24 8.975l-1.875 1.9Q21.375 9.6 20.063 8.8T17 8q-2.5 0-4.25 1.75T11 14q0 1.725.813 3.063t2.037 2.062zm9.6-1l-2.575-2.55q-.45.275-.95.413T17 18q-1.7 0-2.85-1.15T13 14t1.15-2.85T17 10t2.85 1.15T21 14q0 .575-.137 1.075t-.413.95L23 18.6zm-3.175-4.575Q19 14.85 19 14t-.575-1.425T17 12t-1.425.575T15 14t.575 1.425T17 16t1.425-.575"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val DocumentSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "DocumentSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M16.5 19q1.05 0 1.775-.725T19 16.5t-.725-1.775T16.5 14t-1.775.725T14 16.5t.725 1.775T16.5 19m5.1 4l-2.7-2.675q-.525.325-1.137.5T16.5 21q-1.875 0-3.187-1.312T12 16.5t1.313-3.187T16.5 12t3.188 1.313T21 16.5q0 .675-.187 1.288t-.513 1.137L23 21.6zM5 22q-.825 0-1.412-.587T3 20V4q0-.825.588-1.412T5 2h8l6 6v2.5q-.6-.25-1.225-.375T16.5 10q-3.075 0-4.812 2.038T9.95 16.575q0 1.55.738 3T13.025 22zm7-13h5l-5-5l5 5l-5-5z"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val TravelExplore: ImageVector by lazy {
        ImageVector.Builder(
            name = "TravelExplore",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2q3.65 0 6.388 2.288t3.412 5.737h-2.05q-.475-1.825-1.713-3.262T15 4.6V5q0 .825-.587 1.413T13 7h-2v2q0 .425-.288.713T10 10H8v2h2v3H9l-4.8-4.8q-.075.45-.137.9T4 12q0 3.275 2.3 5.625T12 20zm9.1-.5l-3.2-3.2q-.525.3-1.125.5T15.5 19q-1.875 0-3.187-1.312T11 14.5t1.313-3.187T15.5 10t3.188 1.313T20 14.5q0 .675-.2 1.275t-.5 1.125l3.2 3.2zm-3.825-5.225Q18 15.55 18 14.5t-.725-1.775T15.5 12t-1.775.725T13 14.5t.725 1.775T15.5 17t1.775-.725"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val GroupSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "GroupSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M6.175 10.825Q5 9.65 5 8t1.175-2.825T9 4t2.825 1.175T13 8t-1.175 2.825T9 12t-2.825-1.175M18.413 18.5q.562-.5.587-1.5q.025-.85-.562-1.425T17 15t-1.425.575T15 17t.575 1.425T17 19t1.413-.5M21.6 23l-2.55-2.55q-.45.275-.962.413T17 21q-1.65 0-2.825-1.175T13 17t1.175-2.825T17 13t2.825 1.175T21 17q0 .575-.137 1.088t-.413.962L23 21.6zM1 20v-2.8q0-.85.438-1.562T2.6 14.55q1.55-.775 3.15-1.162T9 13q.8 0 1.613.088t1.612.287q-.6.8-.912 1.725T11 17q0 .8.2 1.563T11.8 20zm16.825-9.175Q16.65 12 15 12q-.275 0-.7-.062t-.7-.138q.675-.8 1.038-1.775T15 8t-.362-2.025T13.6 4.2q.35-.125.7-.163T15 4q1.65 0 2.825 1.175T19 8t-1.175 2.825"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val VideoSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "VideoSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "m19.6 21l-6.3-6.3q-.75.6-1.725.95T9.5 16q-2.725 0-4.612-1.888T3 9.5t1.888-4.612T9.5 3t4.613 1.888T16 9.5q0 1.1-.35 2.075T14.7 13.3l6.3 6.3zM9.5 14q1.875 0 3.188-1.312T14 9.5t-1.312-3.187T9.5 5T6.313 6.313T5 9.5t1.313 3.188T9.5 14M8 12V7l4 2.5z"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val DatabaseSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "DatabaseSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M11.8 21q-1.05-.025-2.562-.238t-2.9-.687t-2.363-1.237T3 17v-2.5q0 .9.713 1.588t1.787 1.15t2.363.75t2.412.412q.225.725.613 1.388T11.8 21m-1.775-5.125q-1.125-.125-2.363-.413T5.389 14.7t-1.713-1.137T3 12V9.5q0 .95.788 1.65t1.95 1.188t2.525.75t2.487.362q-.3.55-.488 1.163t-.237 1.262M12 11q-3.725 0-6.363-1.175T3 7t2.638-2.825T12 3q3.75 0 6.375 1.175T21 7t-2.625 2.825T12 11m9.6 12l-2.7-2.7q-.55.325-1.15.513T16.5 21q-1.875 0-3.187-1.312T12 16.5t1.313-3.187T16.5 12t3.188 1.313T21 16.5q0 .65-.187 1.25T20.3 18.9l2.7 2.7zm-3.325-4.725Q19 17.55 19 16.5t-.725-1.775T16.5 14t-1.775.725T14 16.5t.725 1.775T16.5 19t1.775-.725"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }
}

private val cachedEditableRecordCatalog: List<RecordTypeMeta> by lazy {
    listOf(
        // Basics & Web
        RecordTypeMeta(
            type = NdefRecordType.TEXT,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Text",
            description = "Store plain text with a language code",
            titleRes = ToolsR.string.rec_title_text,
            descriptionRes = ToolsR.string.rec_desc_text,
            icon = Icons.Default.TextFields,
            fields = listOf(
                RecordFieldDef("lang", "Language (ISO)", "en", defaultValue = "en", labelRes = ToolsR.string.rec_field_lang_iso),
                RecordFieldDef("text", "Text content", "Hello world", singleLine = false, labelRes = ToolsR.string.rec_field_text_body, placeholderRes = ToolsR.string.rec_ph_hello)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.URI,
            category = NdefRecordCategory.BASICS_WEB,
            title = "URL / URI",
            description = "Open a web link or standard URI",
            titleRes = ToolsR.string.rec_title_uri,
            descriptionRes = ToolsR.string.rec_desc_uri,
            icon = Icons.Default.Link,
            fields = listOf(RecordFieldDef("url", "URL or URI", "https://example.com", labelRes = ToolsR.string.rec_field_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.CUSTOM_URI,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Custom URL",
            description = "Custom scheme link or deep link",
            titleRes = ToolsR.string.rec_title_custom_uri,
            descriptionRes = ToolsR.string.rec_desc_custom_uri,
            icon = Icons.Default.Public,
            fields = listOf(RecordFieldDef("url", "Scheme or link", "myapp://open/item", labelRes = ToolsR.string.rec_field_scheme))
        ),
        RecordTypeMeta(
            type = NdefRecordType.MULTI_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Multi-link",
            description = "Share a page with multiple links",
            titleRes = ToolsR.string.rec_title_multi_link,
            descriptionRes = ToolsR.string.rec_desc_multi_link,
            icon = Icons.Default.Share,
            fields = listOf(RecordFieldDef("url", "Hub link (Unit.Link / Linktree)", "https://linktr.ee/user", labelRes = ToolsR.string.rec_field_hub_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SEARCH,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Search",
            description = "Launch a search on the chosen engine",
            titleRes = ToolsR.string.rec_title_search,
            descriptionRes = ToolsR.string.rec_desc_search,
            icon = Icons.Default.Search,
            fields = listOf(
                RecordFieldDef("engine", "Search engine", "https://... or select via icon", defaultValue = "", labelRes = ToolsR.string.rec_field_search_engine, placeholderRes = ToolsR.string.rec_ph_engine),
                RecordFieldDef("query", "Search query", "NFC Bridge", labelRes = ToolsR.string.rec_field_search_query)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PAYMENT_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Payment link",
            description = "Request a payment via provider or link",
            titleRes = ToolsR.string.rec_title_payment,
            descriptionRes = ToolsR.string.rec_desc_payment,
            icon = Icons.Default.Payment,
            fields = listOf(
                RecordFieldDef("provider", "Provider", "PayPal or custom URL", defaultValue = "PayPal", labelRes = ToolsR.string.rec_field_payment_provider, placeholderRes = ToolsR.string.rec_ph_provider),
                RecordFieldDef("recipient", "Recipient", "user / email / address", labelRes = ToolsR.string.rec_field_payment_recipient, placeholderRes = ToolsR.string.rec_ph_recipient),
                RecordFieldDef("amount", "Amount", "0.00", labelRes = ToolsR.string.rec_field_payment_amount),
                RecordFieldDef("currency", "Currency", "USD", labelRes = ToolsR.string.rec_field_payment_currency)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.SOCIAL,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Social networks",
            description = "Link a social profile or handle",
            titleRes = ToolsR.string.rec_title_social,
            descriptionRes = ToolsR.string.rec_desc_social,
            icon = Icons.Default.Groups,
            fields = listOf(
                RecordFieldDef("network", "Network", "https://...", defaultValue = "", labelRes = ToolsR.string.rec_field_social_network),
                RecordFieldDef("handle", "Username", "@username", labelRes = ToolsR.string.rec_field_social_handle, placeholderRes = ToolsR.string.rec_ph_user)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.VIDEO,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Video",
            description = "Open a YouTube, Vimeo, or custom video URL",
            titleRes = ToolsR.string.rec_title_video,
            descriptionRes = ToolsR.string.rec_desc_video,
            icon = Icons.Default.Videocam,
            fields = listOf(RecordFieldDef("url", "Video link", "https://youtu.be/...", labelRes = ToolsR.string.rec_field_video_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.FILE_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "File",
            description = "Point to a document or local file",
            titleRes = ToolsR.string.rec_title_file,
            descriptionRes = ToolsR.string.rec_desc_file,
            icon = Icons.Default.FolderOpen,
            fields = listOf(RecordFieldDef("url", "File path / URI", "https://.../document.pdf", labelRes = ToolsR.string.rec_field_file_uri))
        ),
        RecordTypeMeta(
            type = NdefRecordType.APPLICATION,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Application (AAR)",
            description = "Launch an installed Android application",
            titleRes = ToolsR.string.rec_title_app,
            descriptionRes = ToolsR.string.rec_desc_app,
            icon = Icons.Default.Apps,
            fields = listOf(RecordFieldDef("package", "Android Package ID", "com.nfcbridge.lite", labelRes = ToolsR.string.rec_field_app_pkg))
        ),

        // Communication
        RecordTypeMeta(
            type = NdefRecordType.EMAIL,
            category = NdefRecordCategory.COMMUNICATION,
            title = "E-mail",
            description = "Prepare an email with subject and body",
            titleRes = ToolsR.string.rec_title_email,
            descriptionRes = ToolsR.string.rec_desc_email,
            icon = Icons.Default.AlternateEmail,
            fields = listOf(
                RecordFieldDef("to", "Recipient", "mail@domain.com", labelRes = ToolsR.string.rec_field_email_to),
                RecordFieldDef("subject", "Subject", "NFC Contact", labelRes = ToolsR.string.rec_field_email_subject, placeholderRes = ToolsR.string.rec_ph_email_subj),
                RecordFieldDef("body", "Message", "", singleLine = false, labelRes = ToolsR.string.rec_field_email_body)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.VCARD,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Contact (vCard)",
            description = "Share a full contact card",
            titleRes = ToolsR.string.rec_title_vcard,
            descriptionRes = ToolsR.string.rec_desc_vcard,
            icon = Icons.Default.Contacts,
            fields = listOf(
                RecordFieldDef("name", "Full name", "Alex Smith", labelRes = ToolsR.string.rec_field_full_name),
                RecordFieldDef("org", "Company / Organization", "", labelRes = ToolsR.string.rec_field_org),
                RecordFieldDef("phone", "Phone", "+1 555 010 999", labelRes = ToolsR.string.rec_field_phone),
                RecordFieldDef("email", "Email", "alex@example.com", labelRes = ToolsR.string.rec_field_email),
                RecordFieldDef("address", "Address", "", labelRes = ToolsR.string.rec_field_address),
                RecordFieldDef("website", "Website", "", labelRes = ToolsR.string.rec_field_website)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PHONE,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Phone number",
            description = "Dial a phone number on scan",
            titleRes = ToolsR.string.rec_title_phone,
            descriptionRes = ToolsR.string.rec_desc_phone,
            icon = Icons.Default.Phone,
            fields = listOf(RecordFieldDef("phone", "Phone", "+1555010999", labelRes = ToolsR.string.rec_field_phone))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SMS,
            category = NdefRecordCategory.COMMUNICATION,
            title = "SMS",
            description = "Compose a pre-filled SMS message",
            titleRes = ToolsR.string.rec_title_sms,
            descriptionRes = ToolsR.string.rec_desc_sms,
            icon = Icons.Default.Sms,
            fields = listOf(
                RecordFieldDef("phone", "Phone", "+1555010999", labelRes = ToolsR.string.rec_field_phone),
                RecordFieldDef("message", "Message", "Hello from NFC", singleLine = false, labelRes = ToolsR.string.rec_field_sms_body, placeholderRes = ToolsR.string.rec_ph_sms_hello)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.EMERGENCY,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Emergency information",
            description = "Display medical info and ICE contact",
            titleRes = ToolsR.string.rec_title_emergency,
            descriptionRes = ToolsR.string.rec_desc_emergency,
            icon = Icons.Default.MedicalServices,
            fields = listOf(
                RecordFieldDef(
                    key = "lang",
                    label = "Language",
                    defaultValue = "en",
                    options = emergencyLanguageOptions,
                    labelRes = ToolsR.string.rec_field_emg_lang
                ),
                RecordFieldDef("name", "Full name", "", labelRes = ToolsR.string.rec_field_full_name),
                RecordFieldDef("birthDate", "Birth date", "YYYY-MM-DD", labelRes = ToolsR.string.rec_field_emg_birth, placeholderRes = ToolsR.string.rec_ph_date),
                RecordFieldDef("address", "Address", "", labelRes = ToolsR.string.rec_field_address),
                RecordFieldDef("allergies", "Allergies and conditions", "", singleLine = false, labelRes = ToolsR.string.rec_field_emg_allergies),
                RecordFieldDef(
                    key = "bloodType",
                    label = "Blood type",
                    defaultValue = "unknown",
                    options = emergencyBloodTypeOptions,
                    labelRes = ToolsR.string.rec_field_emg_blood
                ),
                RecordFieldDef(
                    key = "organDonor",
                    label = "Organ donor",
                    defaultValue = "unspecified",
                    options = emergencyOrganDonorOptions,
                    labelRes = ToolsR.string.rec_field_emg_donor
                ),
                RecordFieldDef("notes", "Additional info", "", singleLine = false, labelRes = ToolsR.string.rec_field_emg_notes),
                RecordFieldDef("contactName", "Name", "", labelRes = ToolsR.string.rec_field_emg_contact_name),
                RecordFieldDef("contactPhone", "Tel", "", labelRes = ToolsR.string.rec_field_emg_contact_tel)
            )
        ),

        // Geolocation
        RecordTypeMeta(
            type = NdefRecordType.LOCATION,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Location",
            description = "Open GPS coordinates on maps",
            titleRes = ToolsR.string.rec_title_location,
            descriptionRes = ToolsR.string.rec_desc_location,
            icon = Icons.Default.LocationOn,
            fields = listOf(
                RecordFieldDef("lat", "Latitude", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitude", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.CUSTOM_LOCATION,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Custom location",
            description = "GPS coordinates with a custom label",
            titleRes = ToolsR.string.rec_title_custom_location,
            descriptionRes = ToolsR.string.rec_desc_custom_location,
            icon = NfcRecordSymbolIcons.GlobeLocationPin,
            fields = listOf(
                RecordFieldDef("label", "Location name", "", labelRes = ToolsR.string.rec_field_loc_label),
                RecordFieldDef("lat", "Latitude", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitude", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.ADDRESS,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Address",
            description = "Search a postal address on maps",
            titleRes = ToolsR.string.rec_title_address,
            descriptionRes = ToolsR.string.rec_desc_address,
            icon = Icons.Default.Flag,
            fields = listOf(RecordFieldDef("address", "Postal address", "123 Main St", labelRes = ToolsR.string.rec_field_postal_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.DESTINATION_ADDRESS,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Destination address (Maps)",
            description = "Start GPS navigation toward a destination",
            titleRes = ToolsR.string.rec_title_destination,
            descriptionRes = ToolsR.string.rec_desc_destination,
            icon = Icons.Default.Directions,
            fields = listOf(RecordFieldDef("address", "Destination or coordinates", "Central Airport", labelRes = ToolsR.string.rec_field_dest_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.PROXIMITY_SEARCH,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Proximity search",
            description = "Find nearby places from coordinates",
            titleRes = ToolsR.string.rec_title_proximity,
            descriptionRes = ToolsR.string.rec_desc_proximity,
            icon = Icons.Default.Map,
            fields = listOf(
                RecordFieldDef("query", "Search query", "Coffee shop", labelRes = ToolsR.string.rec_field_prox_query, placeholderRes = ToolsR.string.rec_ph_prox_coffee),
                RecordFieldDef("lat", "Latitude (optional)", "", labelRes = ToolsR.string.rec_field_lat_opt),
                RecordFieldDef("lon", "Longitude (optional)", "", labelRes = ToolsR.string.rec_field_lon_opt)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.STREET_VIEW,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Street View",
            description = "Open street imagery in Google Street View",
            titleRes = ToolsR.string.rec_title_street_view,
            descriptionRes = ToolsR.string.rec_desc_street_view,
            icon = Icons.Default.Streetview,
            fields = listOf(
                RecordFieldDef("lat", "Latitude", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitude", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),

        // Connectivity & Technical
        RecordTypeMeta(
            type = NdefRecordType.BLUETOOTH_OOB,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Bluetooth (OOB)",
            description = "Fast Bluetooth pairing via MAC address",
            titleRes = ToolsR.string.rec_title_bluetooth,
            descriptionRes = ToolsR.string.rec_desc_bluetooth,
            icon = Icons.Default.Bluetooth,
            fields = listOf(
                RecordFieldDef("mac", "MAC address", "AA:BB:CC:DD:EE:FF", labelRes = ToolsR.string.rec_field_bt_mac),
                RecordFieldDef("name", "Device name", "NFC Speaker", labelRes = ToolsR.string.rec_field_device_name, placeholderRes = ToolsR.string.rec_ph_bt_speaker)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.WIFI_WSC,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Wi-Fi network (WSC)",
            description = "Share credentials to connect to Wi-Fi",
            titleRes = ToolsR.string.rec_title_wifi,
            descriptionRes = ToolsR.string.rec_desc_wifi,
            icon = Icons.Default.Wifi,
            fields = listOf(
                RecordFieldDef(
                    key = "auth",
                    label = "Authentication",
                    defaultValue = "WPA/WPA2-Personal",
                    options = listOf(
                        "Open",
                        "WPA-Personal",
                        "Shared",
                        "WPA-Enterprise",
                        "WPA2-Enterprise",
                        "WPA2-Personal",
                        "WPA/WPA2-Personal"
                    ),
                    labelRes = ToolsR.string.rec_field_wifi_auth
                ),
                RecordFieldDef(
                    key = "enc",
                    label = "Encryption",
                    defaultValue = "AES/TKIP",
                    options = listOf("None", "WEP", "TKIP", "AES", "AES/TKIP"),
                    labelRes = ToolsR.string.rec_field_wifi_enc
                ),
                RecordFieldDef("ssid", "SSID", "MyWiFi", labelRes = ToolsR.string.rec_field_wifi_ssid),
                RecordFieldDef("password", "Password", "", labelRes = ToolsR.string.rec_field_wifi_pwd)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PRINT_3D_FILAMENT,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "3D Print (Filament)",
            description = "OpenPrintTag filament profile and temperatures",
            titleRes = ToolsR.string.rec_title_print3d,
            descriptionRes = ToolsR.string.rec_desc_print3d,
            icon = Icons.Default.ViewInAr,
            fields = listOf(
                RecordFieldDef("standard", "Standard", defaultValue = "OpenPrintTag", options = openPrintTagStandards, labelRes = ToolsR.string.rec_field_3d_standard),
                RecordFieldDef("materialType", "Type", defaultValue = "none", options = openPrintTagMaterialTypes, labelRes = ToolsR.string.rec_field_3d_type),
                RecordFieldDef("material", "Material name", "PLA Black", labelRes = ToolsR.string.rec_field_3d_material),
                RecordFieldDef("brand", "Brand", "Brand name", labelRes = ToolsR.string.rec_field_3d_brand, placeholderRes = ToolsR.string.rec_ph_3d_brand),
                RecordFieldDef("colorHex", "Color", "FF8800", labelRes = ToolsR.string.rec_field_3d_color),
                RecordFieldDef("nozzleTemp", "Nozzle (min, °C)", "190", labelRes = ToolsR.string.rec_field_3d_nozzle),
                RecordFieldDef("nozzleTempMax", "Nozzle (max, °C)", "230", labelRes = ToolsR.string.rec_field_3d_nozzle_max),
                RecordFieldDef("bedTemp", "Bed (min, °C)", "55", labelRes = ToolsR.string.rec_field_3d_bed),
                RecordFieldDef("bedTempMax", "Bed (max, °C)", "65", labelRes = ToolsR.string.rec_field_3d_bed_max),
                RecordFieldDef("diameter", "Diameter (mm)", "1.75", labelRes = ToolsR.string.rec_field_3d_diameter),
                RecordFieldDef("density", "Density (g/cm³)", "1.24", labelRes = ToolsR.string.rec_field_3d_density),
                RecordFieldDef("weight", "Filament weight (g)", "1000", labelRes = ToolsR.string.rec_field_3d_weight),
                RecordFieldDef("color2Hex", "Color 2", "00AA00", labelRes = ToolsR.string.rec_field_3d_color2),
                RecordFieldDef("color3Hex", "Color 3", "0000AA", labelRes = ToolsR.string.rec_field_3d_color3),
                RecordFieldDef("color4Hex", "Color 4", "AA00AA", labelRes = ToolsR.string.rec_field_3d_color4),
                RecordFieldDef("ral", "RAL", "3020", labelRes = ToolsR.string.rec_field_3d_ral),
                RecordFieldDef("preheatTemp", "Preheat (°C)", "170", labelRes = ToolsR.string.rec_field_3d_preheat),
                RecordFieldDef("chamberTemp", "Chamber (target, °C)", "35", labelRes = ToolsR.string.rec_field_3d_chamber),
                RecordFieldDef("chamberTempMin", "Chamber (min, °C)", "10", labelRes = ToolsR.string.rec_field_3d_chamber_min),
                RecordFieldDef("chamberTempMax", "Chamber (max, °C)", "50", labelRes = ToolsR.string.rec_field_3d_chamber_max),
                RecordFieldDef("dryingTemp", "Drying (°C)", "45", labelRes = ToolsR.string.rec_field_3d_drying_temp),
                RecordFieldDef("dryingTime", "Drying time (min)", "480", labelRes = ToolsR.string.rec_field_3d_drying_time),
                RecordFieldDef("minNozzleDiameter", "Min nozzle Ø (mm)", "0.4", labelRes = ToolsR.string.rec_field_3d_min_nozzle),
                RecordFieldDef("tdHueForge", "TD (HueForge)", "6.6", labelRes = ToolsR.string.rec_field_3d_td),
                RecordFieldDef("shoreA", "Shore A", "95", labelRes = ToolsR.string.rec_field_3d_shore_a),
                RecordFieldDef("shoreD", "Shore D", "63", labelRes = ToolsR.string.rec_field_3d_shore_d),
                RecordFieldDef("measuredWeight", "Measured weight (g)", "1002", labelRes = ToolsR.string.rec_field_3d_measured_weight),
                RecordFieldDef("emptySpoolWeight", "Empty spool weight (g)", "100", labelRes = ToolsR.string.rec_field_3d_empty_spool),
                RecordFieldDef("nominalLength", "Nominal length (m)", "330", labelRes = ToolsR.string.rec_field_3d_nominal_len),
                RecordFieldDef("measuredLength", "Measured length (m)", "336", labelRes = ToolsR.string.rec_field_3d_measured_len),
                RecordFieldDef("coreDiameter", "Core Ø (mm)", "100", labelRes = ToolsR.string.rec_field_3d_core_diam),
                RecordFieldDef("spoolWidth", "Spool width (mm)", "75", labelRes = ToolsR.string.rec_field_3d_spool_width),
                RecordFieldDef("outerDiameter", "Outer spool Ø (mm)", "200", labelRes = ToolsR.string.rec_field_3d_outer_diam),
                RecordFieldDef("hubDiameter", "Center hub Ø (mm)", "52", labelRes = ToolsR.string.rec_field_3d_hub_diam),
                RecordFieldDef("tags", "Tags", "", labelRes = ToolsR.string.rec_field_3d_tags),
                RecordFieldDef("certifications", "Certifications", "", labelRes = ToolsR.string.rec_field_3d_certs),
                RecordFieldDef("abbreviation", "Abbreviation", "PLA-CF", labelRes = ToolsR.string.rec_field_3d_abbr),
                RecordFieldDef("country", "Country (ISO code)", "FR", labelRes = ToolsR.string.rec_field_3d_country),
                RecordFieldDef("gtin", "GTIN", "314159265359", labelRes = ToolsR.string.rec_field_3d_gtin),
                RecordFieldDef("unitId", "Unit ID (manufacturer)", "ID", labelRes = ToolsR.string.rec_field_3d_unit_id),
                RecordFieldDef("productId", "Product ID (manufacturer)", "ID", labelRes = ToolsR.string.rec_field_3d_product_id),
                RecordFieldDef("materialId", "Material ID (manufacturer)", "ID", labelRes = ToolsR.string.rec_field_3d_material_id),
                RecordFieldDef("manufactureDate", "Manufacture date", "YYYY-MM-DD", labelRes = ToolsR.string.rec_field_3d_mfg_date, placeholderRes = ToolsR.string.rec_ph_date_iso),
                RecordFieldDef("expirationDate", "Expiration date", "YYYY-MM-DD", labelRes = ToolsR.string.rec_field_3d_exp_date, placeholderRes = ToolsR.string.rec_ph_date_iso)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.MIME_CUSTOM,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Custom MIME data",
            description = "Store arbitrary data with a MIME type",
            titleRes = ToolsR.string.rec_title_mime,
            descriptionRes = ToolsR.string.rec_desc_mime,
            icon = Icons.Default.Description,
            fields = listOf(
                RecordFieldDef("mime", "MIME type", "application/json", defaultValue = "text/plain", labelRes = ToolsR.string.rec_field_mime_type),
                RecordFieldDef("data", "Content", "", singleLine = false, labelRes = ToolsR.string.rec_field_mime_data)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.EXTERNAL_TYPE,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "External type (TNF 4)",
            description = "Custom payload for an external domain",
            titleRes = ToolsR.string.rec_title_external,
            descriptionRes = ToolsR.string.rec_desc_external,
            icon = Icons.Default.Code,
            fields = listOf(
                RecordFieldDef("domainType", "Domain:type", "nfcbridge.com:tag", defaultValue = "nfcbridge.com:tag", labelRes = ToolsR.string.rec_field_ext_domain),
                RecordFieldDef("data", "Payload", "", singleLine = false, labelRes = ToolsR.string.rec_field_ext_payload)
            )
        )
    )
}

private val cachedMetaByType: Map<NdefRecordType, RecordTypeMeta> by lazy {
    cachedEditableRecordCatalog.associateBy { it.type }
}

fun editableRecordCatalog(): List<RecordTypeMeta> = cachedEditableRecordCatalog

fun metaForRecordType(type: NdefRecordType): RecordTypeMeta =
    cachedMetaByType[type] ?: cachedEditableRecordCatalog.first()

fun summarizeSpec(spec: NdefRecordSpec): String {
    val f = spec.fields
    return when (spec.type) {
        NdefRecordType.TEXT -> f["text"].orEmpty()
        NdefRecordType.URI, NdefRecordType.CUSTOM_URI, NdefRecordType.MULTI_LINK,
        NdefRecordType.VIDEO, NdefRecordType.FILE_LINK -> f["url"].orEmpty()
        NdefRecordType.PAYMENT_LINK -> {
            val rec = f["recipient"].orEmpty().ifBlank { f["url"].orEmpty() }
            val prov = f["provider"].orEmpty()
            val amt = f["amount"].orEmpty()
            val cur = f["currency"].orEmpty()
            buildString {
                if (prov.isNotBlank()) append("$prov: ")
                append(rec)
                if (amt.isNotBlank()) append(" ($amt $cur)".trimEnd())
            }
        }
        NdefRecordType.SEARCH -> "${f["engine"].orEmpty()}: ${f["query"].orEmpty()}"
        NdefRecordType.SOCIAL -> "${f["network"].orEmpty()}: ${f["handle"].orEmpty()}"
        NdefRecordType.APPLICATION -> f["package"].orEmpty()
        NdefRecordType.EMAIL -> f["to"].orEmpty()
        NdefRecordType.VCARD -> f["name"].orEmpty().ifBlank { f["phone"].orEmpty() }
        NdefRecordType.PHONE, NdefRecordType.SMS -> f["phone"].orEmpty()
        NdefRecordType.EMERGENCY -> {
            val name = f["name"].orEmpty()
            val blood = f["bloodType"].orEmpty()
            val phone = f["contactPhone"].orEmpty().ifBlank { f["contact"].orEmpty() }
            listOfNotNull(
                name.takeIf { it.isNotBlank() },
                blood.takeIf { it.isNotBlank() && !it.equals("unknown", true) && !it.equals("Desconocido", true) },
                phone.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
        }
        NdefRecordType.LOCATION, NdefRecordType.CUSTOM_LOCATION, NdefRecordType.STREET_VIEW ->
            "${f["lat"].orEmpty()}, ${f["lon"].orEmpty()}"
        NdefRecordType.ADDRESS, NdefRecordType.DESTINATION_ADDRESS -> f["address"].orEmpty()
        NdefRecordType.PROXIMITY_SEARCH -> f["query"].orEmpty()
        NdefRecordType.BLUETOOTH_OOB -> "${f["name"].orEmpty()} (${f["mac"].orEmpty()})"
        NdefRecordType.WIFI_WSC -> "SSID: ${f["ssid"].orEmpty()} (${f["auth"].orEmpty()})"
        NdefRecordType.PRINT_3D_FILAMENT -> {
            val mat = f["material"].orEmpty().trim().ifBlank {
                f["materialType"].orEmpty().trim()
                    .takeUnless { it.equals("none", true) || it.equals("Ninguno", true) }
                    .orEmpty()
            }
            val brand = f["brand"].orEmpty().trim()
            listOfNotNull(mat.takeIf { it.isNotBlank() }, brand.takeIf { it.isNotBlank() }).joinToString(" • ")
        }
        NdefRecordType.MIME_CUSTOM -> "${f["mime"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        NdefRecordType.EXTERNAL_TYPE -> "${f["domainType"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        else -> spec.rawPayloadHex.take(32)
    }.ifBlank { metaForRecordType(spec.type).title }
}

internal data class FilamentTagDef(
    val id: String,
    val label: String
)

internal data class FilamentTagCategoryDef(
    val id: String,
    @StringRes val titleRes: Int,
    val tags: List<FilamentTagDef>
)

internal data class FilamentCertDef(
    val id: String,
    val label: String
)

internal val openPrintTagStandards = listOf("OpenPrintTag", "OpenTag3D", "OpenSpool")

internal val openPrintTagMaterialTypes = listOf(
    "none",
    "PLA", "PETG", "TPU", "ABS", "ASA", "PC", "PCTG", "PP",
    "PA6", "PA11", "PA12", "PA612", "PA66", "CPE", "TPE", "HIPS",
    "PHA", "PET", "PEI", "PBT", "PVB", "PVA", "PEKK", "PEEK",
    "BVOH", "TPC", "PPS", "PPSU", "PVC", "PEBA", "PVDF", "PPA",
    "PCL", "PES", "PMMA", "POM", "PPE", "PS", "PSU", "TPI",
    "SBS", "OBC", "EVA"
)

internal val openPrintTagTagCategories = listOf(
    FilamentTagCategoryDef(
        id = "biological",
        titleRes = ToolsR.string.tag_cat_biological,
        tags = listOf(
            FilamentTagDef("filtration_recommended", "Filtration recommended"),
            FilamentTagDef("biocompatible", "Biocompatible"),
            FilamentTagDef("home_compostable", "Home compostable"),
            FilamentTagDef("industrially_compostable", "Industrially compostable"),
            FilamentTagDef("bio_based", "Bio-based"),
            FilamentTagDef("antibacterial", "Antibacterial"),
            FilamentTagDef("air_filtering", "Air filtering")
        )
    ),
    FilamentTagCategoryDef(
        id = "physical",
        titleRes = ToolsR.string.tag_cat_physical,
        tags = listOf(
            FilamentTagDef("abrasive", "Abrasive"),
            FilamentTagDef("foaming", "Foaming"),
            FilamentTagDef("castable", "Castable"),
            FilamentTagDef("self_extinguishing", "Self-extinguishing"),
            FilamentTagDef("paramagnetic", "Paramagnetic"),
            FilamentTagDef("radiation_shielding", "Radiation shielding"),
            FilamentTagDef("high_temperature", "High temperature"),
            FilamentTagDef("high_speed", "High speed"),
            FilamentTagDef("uv_resistant", "UV resistant")
        )
    ),
    FilamentTagCategoryDef(
        id = "electrical",
        titleRes = ToolsR.string.tag_cat_electrical,
        tags = listOf(
            FilamentTagDef("esd_safe", "ESD safe"),
            FilamentTagDef("conductive", "Conductive"),
            FilamentTagDef("emi_shielding", "EMI shielding")
        )
    ),
    FilamentTagCategoryDef(
        id = "chemical",
        titleRes = ToolsR.string.tag_cat_chemical,
        tags = listOf(
            FilamentTagDef("blend", "Blend"),
            FilamentTagDef("water_soluble", "Water soluble"),
            FilamentTagDef("ipa_soluble", "IPA soluble"),
            FilamentTagDef("limonene_soluble", "Limonene soluble"),
            FilamentTagDef("acetone_soluble", "Acetone soluble"),
            FilamentTagDef("low_outgassing", "Low outgassing")
        )
    ),
    FilamentTagCategoryDef(
        id = "visual",
        titleRes = ToolsR.string.tag_cat_visual,
        tags = listOf(
            FilamentTagDef("matte", "Matte"),
            FilamentTagDef("silk", "Silk"),
            FilamentTagDef("translucent", "Translucent"),
            FilamentTagDef("transparent", "Transparent"),
            FilamentTagDef("without_pigments", "Without pigments"),
            FilamentTagDef("iridescent", "Iridescent"),
            FilamentTagDef("pearlescent", "Pearlescent"),
            FilamentTagDef("glitter", "Glitter"),
            FilamentTagDef("glow_in_the_dark", "Glow in the dark"),
            FilamentTagDef("neon", "Neon"),
            FilamentTagDef("illuminescent_color_change", "Illuminescent color change"),
            FilamentTagDef("temperature_color_change", "Temperature color change"),
            FilamentTagDef("gradual_color_change", "Gradual color change"),
            FilamentTagDef("coextruded", "Coextruded")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_organic",
        titleRes = ToolsR.string.tag_cat_additives_organic,
        tags = listOf(
            FilamentTagDef("contains_organic_material", "Contains organic material"),
            FilamentTagDef("contains_cork", "Contains cork"),
            FilamentTagDef("contains_wax", "Contains wax"),
            FilamentTagDef("contains_wood", "Contains wood"),
            FilamentTagDef("contains_algae", "Contains algae"),
            FilamentTagDef("contains_bamboo", "Contains bamboo"),
            FilamentTagDef("contains_pine", "Contains pine")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_metal",
        titleRes = ToolsR.string.tag_cat_additives_metal,
        tags = listOf(
            FilamentTagDef("contains_metal", "Contains metal"),
            FilamentTagDef("contains_bronze", "Contains bronze"),
            FilamentTagDef("contains_iron", "Contains iron"),
            FilamentTagDef("contains_steel", "Contains steel"),
            FilamentTagDef("contains_silver", "Contains silver"),
            FilamentTagDef("contains_copper", "Contains copper"),
            FilamentTagDef("contains_aluminium", "Contains aluminium"),
            FilamentTagDef("contains_brass", "Contains brass"),
            FilamentTagDef("contains_tungsten", "Contains tungsten")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_other",
        titleRes = ToolsR.string.tag_cat_additives_other,
        tags = listOf(
            FilamentTagDef("contains_carbon", "Contains carbon"),
            FilamentTagDef("contains_carbon_fiber", "Contains carbon fiber"),
            FilamentTagDef("contains_carbon_nano_tubes", "Contains carbon nano tubes"),
            FilamentTagDef("contains_graphene", "Contains graphene"),
            FilamentTagDef("contains_glass", "Contains glass"),
            FilamentTagDef("contains_glass_fiber", "Contains glass fiber"),
            FilamentTagDef("contains_kevlar", "Contains Kevlar"),
            FilamentTagDef("contains_ptfe", "Contains PTFE"),
            FilamentTagDef("contains_stone", "Contains stone"),
            FilamentTagDef("contains_magnetite", "Contains magnetite"),
            FilamentTagDef("contains_ceramic", "Contains ceramic"),
            FilamentTagDef("contains_boron_carbide", "Contains boron carbide")
        )
    ),
    FilamentTagCategoryDef(
        id = "imitation",
        titleRes = ToolsR.string.tag_cat_imitation,
        tags = listOf(
            FilamentTagDef("imitates_wood", "Imitates wood"),
            FilamentTagDef("imitates_metal", "Imitates metal"),
            FilamentTagDef("imitates_marble", "Imitates marble"),
            FilamentTagDef("imitates_stone", "Imitates stone")
        )
    ),
    FilamentTagCategoryDef(
        id = "other",
        titleRes = ToolsR.string.tag_cat_other,
        tags = listOf(
            FilamentTagDef("lithophane", "Lithophane"),
            FilamentTagDef("recycled", "Recycled"),
            FilamentTagDef("limited_edition", "Limited edition")
        )
    )
)

internal val openPrintTagCertifications = listOf(
    FilamentCertDef("ul_2818", "UL 2818"),
    FilamentCertDef("ul_94_v0", "UL 94 V0"),
    FilamentCertDef("ul_2904", "UL 2904")
)
