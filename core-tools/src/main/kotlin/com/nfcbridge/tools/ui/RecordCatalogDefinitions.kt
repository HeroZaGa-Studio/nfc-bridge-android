package com.nfcbridge.tools.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.ui.components.Symbols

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
    val symbol: Char,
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
            symbol = Symbols.TEXT_FIELDS,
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
            symbol = Symbols.LINK,
            fields = listOf(RecordFieldDef("url", "URL or URI", "https://example.com", labelRes = ToolsR.string.rec_field_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.CUSTOM_URI,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Custom URL",
            description = "Custom scheme link or deep link",
            titleRes = ToolsR.string.rec_title_custom_uri,
            descriptionRes = ToolsR.string.rec_desc_custom_uri,
            symbol = Symbols.PUBLIC,
            fields = listOf(RecordFieldDef("url", "Scheme or link", "myapp://open/item", labelRes = ToolsR.string.rec_field_scheme))
        ),
        RecordTypeMeta(
            type = NdefRecordType.MULTI_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Multi-link",
            description = "Share a page with multiple links",
            titleRes = ToolsR.string.rec_title_multi_link,
            descriptionRes = ToolsR.string.rec_desc_multi_link,
            symbol = Symbols.SHARE,
            fields = listOf(RecordFieldDef("url", "Hub link (Unit.Link / Linktree)", "https://linktr.ee/user", labelRes = ToolsR.string.rec_field_hub_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SEARCH,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Search",
            description = "Launch a search on the chosen engine",
            titleRes = ToolsR.string.rec_title_search,
            descriptionRes = ToolsR.string.rec_desc_search,
            symbol = Symbols.SEARCH,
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
            symbol = Symbols.PAYMENT,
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
            symbol = Symbols.GROUPS,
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
            symbol = Symbols.VIDEOCAM,
            fields = listOf(RecordFieldDef("url", "Video link", "https://youtu.be/...", labelRes = ToolsR.string.rec_field_video_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.FILE_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "File",
            description = "Point to a document or local file",
            titleRes = ToolsR.string.rec_title_file,
            descriptionRes = ToolsR.string.rec_desc_file,
            symbol = Symbols.FOLDER_OPEN,
            fields = listOf(RecordFieldDef("url", "File path / URI", "https://.../document.pdf", labelRes = ToolsR.string.rec_field_file_uri))
        ),
        RecordTypeMeta(
            type = NdefRecordType.APPLICATION,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Application (AAR)",
            description = "Launch an installed Android application",
            titleRes = ToolsR.string.rec_title_app,
            descriptionRes = ToolsR.string.rec_desc_app,
            symbol = Symbols.APPS,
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
            symbol = Symbols.ALTERNATE_EMAIL,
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
            symbol = Symbols.CONTACTS,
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
            symbol = Symbols.PHONE,
            fields = listOf(RecordFieldDef("phone", "Phone", "+1555010999", labelRes = ToolsR.string.rec_field_phone))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SMS,
            category = NdefRecordCategory.COMMUNICATION,
            title = "SMS",
            description = "Compose a pre-filled SMS message",
            titleRes = ToolsR.string.rec_title_sms,
            descriptionRes = ToolsR.string.rec_desc_sms,
            symbol = Symbols.SMS,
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
            symbol = Symbols.MEDICAL_SERVICES,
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
            symbol = Symbols.LOCATION_ON,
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
            symbol = Symbols.GLOBE_LOCATION_PIN,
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
            symbol = Symbols.FLAG,
            fields = listOf(RecordFieldDef("address", "Postal address", "123 Main St", labelRes = ToolsR.string.rec_field_postal_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.DESTINATION_ADDRESS,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Destination address (Maps)",
            description = "Start GPS navigation toward a destination",
            titleRes = ToolsR.string.rec_title_destination,
            descriptionRes = ToolsR.string.rec_desc_destination,
            symbol = Symbols.DIRECTIONS,
            fields = listOf(RecordFieldDef("address", "Destination or coordinates", "Central Airport", labelRes = ToolsR.string.rec_field_dest_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.PROXIMITY_SEARCH,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Proximity search",
            description = "Find nearby places from coordinates",
            titleRes = ToolsR.string.rec_title_proximity,
            descriptionRes = ToolsR.string.rec_desc_proximity,
            symbol = Symbols.MAP,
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
            symbol = Symbols.STREETVIEW,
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
            symbol = Symbols.BLUETOOTH,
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
            symbol = Symbols.WIFI,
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
            symbol = Symbols.VIEW_IN_AR,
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
            symbol = Symbols.DESCRIPTION,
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
            symbol = Symbols.CODE,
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
