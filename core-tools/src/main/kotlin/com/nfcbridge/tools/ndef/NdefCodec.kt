package com.nfcbridge.tools.ndef

import android.content.Context
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.ParsedNdefRecord
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Codificador y decodificador binario NDEF completo (RTD, URI, MIME, AAR,
 * Wi-Fi WSC TLV, Bluetooth OOB y helpers para todas las categorías de NFC Tools).
 *
 * Implementado en Kotlin puro sobre bytes NDEF estándar (NFC Forum TS) para
 * poder validarlo con tests unitarios en JVM y reutilizarlo directamente en
 * escrituras Android `Ndef` o en bloque Type-2 TLV.
 */
object NdefCodec {

    const val TNF_EMPTY: Short = 0x00
    const val TNF_WELL_KNOWN: Short = 0x01
    const val TNF_MIME_MEDIA: Short = 0x02
    const val TNF_ABSOLUTE_URI: Short = 0x03
    const val TNF_EXTERNAL_TYPE: Short = 0x04
    const val TNF_UNKNOWN: Short = 0x05
    const val TNF_UNCHANGED: Short = 0x06

    private val URI_PREFIXES = listOf(
        "",
        "http://www.",
        "https://www.",
        "http://",
        "https://",
        "tel:",
        "mailto:",
        "ftp://anonymous:anonymous@",
        "ftp://ftp.",
        "ftps://",
        "sftp://",
        "smb://",
        "nfs://",
        "ftp://",
        "dav://",
        "news:",
        "telnet://",
        "imap:",
        "rtsp://",
        "urn:",
        "pop:",
        "sip:",
        "sips:",
        "tftp:",
        "btspp://",
        "btl2cap://",
        "btgoep://",
        "tcpobex://",
        "irdaobex://",
        "file://",
        "urn:epc:id:",
        "urn:epc:tag:",
        "urn:epc:pat:",
        "urn:epc:raw:",
        "urn:epc:",
        "urn:nfc:"
    )

    data class RawRecord(
        val tnf: Short,
        val type: ByteArray,
        val id: ByteArray,
        val payload: ByteArray
    ) {
        fun serializedLength(): Int {
            val shortRec = payload.size <= 255
            val hasId = id.isNotEmpty()
            return 1 + 1 + (if (shortRec) 1 else 4) + (if (hasId) 1 else 0) +
                type.size + id.size + payload.size
        }
    }

    fun calculateMessageByteSize(specs: List<NdefRecordSpec>): Int =
        buildRawRecords(specs).sumOf { it.serializedLength() }

    fun buildRawRecords(specs: List<NdefRecordSpec>): List<RawRecord> =
        specs.map { specToRawRecord(it) }

    fun encodeMessageBytes(specs: List<NdefRecordSpec>): ByteArray {
        val raw = buildRawRecords(specs)
        if (raw.isEmpty()) return ByteArray(0)
        return encodeRawRecords(raw)
    }

    fun encodeRawRecords(records: List<RawRecord>): ByteArray {
        if (records.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream()
        records.forEachIndexed { index, rec ->
            val mb = if (index == 0) 0x80 else 0x00
            val me = if (index == records.lastIndex) 0x40 else 0x00
            val sr = if (rec.payload.size <= 255) 0x10 else 0x00
            val il = if (rec.id.isNotEmpty()) 0x08 else 0x00
            val flags = mb or me or sr or il or (rec.tnf.toInt() and 0x07)
            out.write(flags)
            out.write(rec.type.size and 0xFF)
            if (sr != 0) {
                out.write(rec.payload.size and 0xFF)
            } else {
                val len = rec.payload.size
                out.write((len ushr 24) and 0xFF)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
            if (il != 0) {
                out.write(rec.id.size and 0xFF)
            }
            out.write(rec.type)
            if (il != 0) out.write(rec.id)
            out.write(rec.payload)
        }
        return out.toByteArray()
    }

    fun decodeRawRecords(bytes: ByteArray): List<RawRecord> {
        if (bytes.isEmpty()) return emptyList()
        val result = mutableListOf<RawRecord>()
        var offset = 0
        while (offset < bytes.size) {
            val flags = bytes[offset++].toInt() and 0xFF
            val me = (flags and 0x40) != 0
            val cf = (flags and 0x20) != 0
            val sr = (flags and 0x10) != 0
            val il = (flags and 0x08) != 0
            val tnf = (flags and 0x07).toShort()

            if (offset >= bytes.size) break
            val typeLen = bytes[offset++].toInt() and 0xFF

            val payloadLen = if (sr) {
                if (offset >= bytes.size) break
                bytes[offset++].toInt() and 0xFF
            } else {
                if (offset + 4 > bytes.size) break
                val l = ((bytes[offset].toInt() and 0xFF) shl 24) or
                    ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 3].toInt() and 0xFF)
                offset += 4
                l.coerceAtLeast(0)
            }

            val idLen = if (il) {
                if (offset >= bytes.size) break
                bytes[offset++].toInt() and 0xFF
            } else 0

            if (offset + typeLen + idLen + payloadLen > bytes.size) break
            val type = bytes.copyOfRange(offset, offset + typeLen)
            offset += typeLen
            val id = bytes.copyOfRange(offset, offset + idLen)
            offset += idLen
            val payload = bytes.copyOfRange(offset, offset + payloadLen)
            offset += payloadLen

            if (!cf) {
                result.add(RawRecord(tnf, type, id, payload))
            }
            if (me) break
        }
        return result
    }

    fun decodeMessageBytes(bytes: ByteArray, context: Context? = null): List<ParsedNdefRecord> {
        return decodeRawRecords(bytes).mapIndexed { index, rec ->
            parseRawRecord(index, rec, context)
        }
    }

    private val FILAMENT_FIELD_TO_JSON = listOf(
        "standard" to "standard",
        "materialType" to "type",
        "material" to "material",
        "brand" to "brand",
        "colorHex" to "color",
        "nozzleTemp" to "nozzle",
        "nozzleTempMax" to "nozzleMax",
        "bedTemp" to "bed",
        "bedTempMax" to "bedMax",
        "diameter" to "diameter",
        "density" to "density",
        "weight" to "weight",
        "color2Hex" to "color2",
        "color3Hex" to "color3",
        "color4Hex" to "color4",
        "ral" to "ral",
        "preheatTemp" to "preheat",
        "chamberTemp" to "chamber",
        "chamberTempMin" to "chamberMin",
        "chamberTempMax" to "chamberMax",
        "dryingTemp" to "dryingTemp",
        "dryingTime" to "dryingTime",
        "minNozzleDiameter" to "minNozzle",
        "tdHueForge" to "td",
        "shoreA" to "shoreA",
        "shoreD" to "shoreD",
        "measuredWeight" to "measuredWeight",
        "emptySpoolWeight" to "emptySpool",
        "nominalLength" to "nominalLength",
        "measuredLength" to "measuredLength",
        "coreDiameter" to "coreDiam",
        "spoolWidth" to "spoolWidth",
        "outerDiameter" to "outerDiam",
        "hubDiameter" to "hubDiam",
        "tags" to "tags",
        "certifications" to "certs",
        "abbreviation" to "abbr",
        "country" to "country",
        "gtin" to "gtin",
        "unitId" to "unitId",
        "productId" to "productId",
        "materialId" to "materialId",
        "manufactureDate" to "mfgDate",
        "expirationDate" to "expDate"
    )

    fun wrapType2NdefTlv(ndefBytes: ByteArray, padToMultipleOf4: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x03)
        if (ndefBytes.size < 0xFF) {
            out.write(ndefBytes.size)
        } else {
            out.write(0xFF)
            out.write((ndefBytes.size ushr 8) and 0xFF)
            out.write(ndefBytes.size and 0xFF)
        }
        out.write(ndefBytes)
        out.write(0xFE)
        if (padToMultipleOf4) {
            while (out.size() % 4 != 0) {
                out.write(0x00)
            }
        }
        return out.toByteArray()
    }

    fun extractNdefFromType2UserMemory(userBytes: ByteArray): ByteArray? {
        var i = 0
        while (i < userBytes.size) {
            val tag = userBytes[i++].toInt() and 0xFF
            when (tag) {
                0x00 -> continue
                0xFE -> return null
                else -> {
                    if (i >= userBytes.size) return null
                    val lenByte = userBytes[i++].toInt() and 0xFF
                    val len = if (lenByte == 0xFF) {
                        if (i + 2 > userBytes.size) return null
                        val l = ((userBytes[i].toInt() and 0xFF) shl 8) or (userBytes[i + 1].toInt() and 0xFF)
                        i += 2
                        l
                    } else {
                        lenByte
                    }
                    if (i + len > userBytes.size) return null
                    if (tag == 0x03) {
                        return userBytes.copyOfRange(i, i + len)
                    }
                    i += len
                }
            }
        }
        return null
    }

    fun specToRawRecord(spec: NdefRecordSpec): RawRecord {
        val f = spec.fields
        return when (spec.type) {
            NdefRecordType.TEXT -> {
                val lang = f["lang"].orEmpty().ifBlank { "es" }.take(31)
                val text = f["text"].orEmpty()
                buildTextRawRecord(text, lang)
            }
            NdefRecordType.VIDEO -> {
                val rawUrl = f["url"].orEmpty().trim()
                val normalized = when {
                    rawUrl.isEmpty() -> ""
                    rawUrl.contains("://") -> rawUrl
                    else -> "https://$rawUrl"
                }
                buildUriRawRecord(normalized)
            }
            NdefRecordType.URI,
            NdefRecordType.CUSTOM_URI,
            NdefRecordType.MULTI_LINK,
            NdefRecordType.FILE_LINK -> {
                val url = f["url"].orEmpty().trim()
                buildUriRawRecord(url)
            }
            NdefRecordType.PAYMENT_LINK -> {
                val legacyUrl = f["url"].orEmpty().trim()
                val provider = f["provider"].orEmpty().trim()
                val recipient = f["recipient"].orEmpty().trim()
                val amount = f["amount"].orEmpty().trim()
                val currency = f["currency"].orEmpty().trim()
                val target = if (recipient.isNotEmpty()) recipient else legacyUrl
                val url = when {
                    target.isEmpty() -> ""
                    target.contains("://") || target.startsWith("bitcoin:", true) || target.startsWith("ethereum:", true) || target.startsWith("lightning:", true) -> target
                    provider.equals("PayPal", ignoreCase = true) -> {
                        val base = "https://www.paypal.com/paypalme/${target.trimStart('@', '/')}"
                        if (amount.isNotEmpty()) "$base/${amount}${currency.uppercase()}" else base
                    }
                    provider.equals("Cash App", ignoreCase = true) -> {
                        val handle = target.trimStart('$', '@', '/')
                        if (amount.isNotEmpty()) "https://cash.app/\$$handle/$amount" else "https://cash.app/\$$handle"
                    }
                    provider.equals("Venmo", ignoreCase = true) -> {
                        val handle = target.trimStart('@', '/')
                        if (amount.isNotEmpty()) "https://venmo.com/$handle?txn=pay&amount=${urlEncodeSpaceSafe(amount)}" else "https://venmo.com/$handle"
                    }
                    provider.equals("Revolut", ignoreCase = true) -> "https://revolut.me/${target.trimStart('@', '/')}"
                    provider.equals("Wise", ignoreCase = true) -> "https://wise.com/pay/me/${target.trimStart('@', '/')}"
                    provider.equals("Monzo", ignoreCase = true) -> "https://monzo.me/${target.trimStart('@', '/')}"
                    provider.equals("Lydia", ignoreCase = true) -> "https://lydia-app.com/collect/${target.trimStart('@', '/')}"
                    provider.equals("Ko-fi", ignoreCase = true) -> "https://ko-fi.com/${target.trimStart('@', '/')}"
                    provider.equals("Buy Me a Coffee", ignoreCase = true) -> "https://www.buymeacoffee.com/${target.trimStart('@', '/')}"
                    provider.equals("Liberapay", ignoreCase = true) -> "https://liberapay.com/${target.trimStart('@', '/')}"
                    provider.equals("Patreon", ignoreCase = true) -> "https://www.patreon.com/${target.trimStart('@', '/')}"
                    provider.equals("Tipeee", ignoreCase = true) -> "https://en.tipeee.com/${target.trimStart('@', '/')}"
                    provider.equals("GitHub Sponsors", ignoreCase = true) -> "https://github.com/sponsors/${target.trimStart('@', '/')}"
                    provider.equals("Bitcoin", ignoreCase = true) -> {
                        if (amount.isNotEmpty()) "bitcoin:$target?amount=${urlEncodeSpaceSafe(amount)}" else "bitcoin:$target"
                    }
                    provider.equals("Ethereum", ignoreCase = true) -> {
                        if (amount.isNotEmpty()) "ethereum:$target?value=${urlEncodeSpaceSafe(amount)}" else "ethereum:$target"
                    }
                    provider.equals("Lightning", ignoreCase = true) -> "lightning:$target"
                    else -> "https://$target"
                }
                buildUriRawRecord(url)
            }
            NdefRecordType.SEARCH -> {
                val query = f["query"].orEmpty().trim()
                val rawEngine = f["engine"].orEmpty().ifBlank { "google" }.trim()
                val engine = rawEngine.lowercase()
                val url = if (query.startsWith("http://", true) || query.startsWith("https://", true)) {
                    query
                } else {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val pathEncoded = urlEncodeSpaceSafe(query)
                    when {
                        engine.contains("://") -> {
                            val base = rawEngine.trim()
                            when {
                                base.contains("{q}") -> base.replace("{q}", encoded)
                                base.endsWith("=") || base.endsWith("/") || base.endsWith("?") -> "$base$encoded"
                                base.contains("?") -> "$base&q=$encoded"
                                else -> "$base?q=$encoded"
                            }
                        }
                        engine == "amazon" || engine == "amazon.com" -> "https://www.amazon.com/s?k=$encoded"
                        engine == "aol" || engine == "search.aol.com" -> "https://search.aol.com/aol/search?q=$encoded"
                        engine == "archive" || engine == "archive.org" -> "https://archive.org/search?query=$encoded"
                        engine == "ask" || engine == "ask.com" -> "https://www.ask.com/web?q=$encoded"
                        engine == "baidu" || engine == "baidu.com" -> "https://www.baidu.com/s?wd=$encoded"
                        engine == "bing" || engine == "bing.com" -> "https://www.bing.com/search?q=$encoded"
                        engine == "boardreader" || engine == "boardreader.com" -> "https://boardreader.com/s/$pathEncoded.html"
                        engine == "dogpile" || engine == "dogpile.com" -> "https://www.dogpile.com/serp?q=$encoded"
                        engine == "duckduckgo" || engine == "duckduckgo.com" -> "https://duckduckgo.com/?q=$encoded"
                        engine == "ebay" || engine == "ebay.com" -> "https://www.ebay.com/sch/i.html?_nkw=$encoded"
                        engine == "ecosia" || engine == "ecosia.org" -> "https://www.ecosia.org/search?q=$encoded"
                        engine == "ekoru" || engine == "ekoru.org" -> "https://ekoru.org/?q=$encoded"
                        engine == "excite" || engine == "excite.com" -> "https://results.excite.com/serp?q=$encoded"
                        engine == "github" || engine == "github.com" -> "https://github.com/search?q=$encoded"
                        engine == "gmx" || engine == "suche.gmx.net" -> "https://suche.gmx.net/web?q=$encoded"
                        engine == "google_images" || engine == "google images" || engine == "images.google.com" ->
                            "https://www.google.com/search?tbm=isch&q=$encoded"
                        engine == "google_news" || engine == "google news" || engine == "news.google.com" ->
                            "https://news.google.com/search?q=$encoded"
                        engine == "google_videos" || engine == "google videos" || engine == "video.google.com" ->
                            "https://www.google.com/search?tbm=vid&q=$encoded"
                        engine == "imdb" || engine == "imdb.com" -> "https://www.imdb.com/find/?q=$encoded"
                        engine == "lycos" || engine == "search.lycos.com" -> "https://search.lycos.com/web/?q=$encoded"
                        engine == "naver" || engine == "search.naver.com" -> "https://search.naver.com/search.naver?query=$encoded"
                        engine == "qwant" || engine == "qwant.com" -> "https://www.qwant.com/?q=$encoded"
                        engine == "reddit" || engine == "reddit.com" -> "https://www.reddit.com/search/?q=$encoded"
                        engine == "seznam" || engine == "search.seznam.cz" -> "https://search.seznam.cz/?q=$encoded"
                        engine == "slideshare" || engine == "slideshare.net" -> "https://www.slideshare.net/search/slideshow?q=$encoded"
                        engine == "so" || engine == "so.com" -> "https://www.so.com/s?q=$encoded"
                        engine == "sogou" || engine == "sogou.com" -> "https://www.sogou.com/web?query=$encoded"
                        engine == "steam" || engine == "store.steampowered.com" -> "https://store.steampowered.com/search/?term=$encoded"
                        engine == "swisscows" || engine == "swisscows.com" -> "https://swisscows.com/en/web?query=$encoded"
                        engine == "wikipedia" || engine == "wikipedia.org" -> "https://es.wikipedia.org/wiki/Special:Search?search=$encoded"
                        engine == "wolframalpha" || engine == "wolframalpha.com" -> "https://www.wolframalpha.com/input?i=$encoded"
                        engine == "x" || engine == "x.com" -> "https://x.com/search?q=$encoded"
                        engine == "yahoo" || engine == "search.yahoo.com" -> "https://search.yahoo.com/search?p=$encoded"
                        engine == "yandex" || engine == "yandex.com" -> "https://yandex.com/search/?text=$encoded"
                        engine == "youtube" || engine == "youtube.com" -> "https://www.youtube.com/results?search_query=$encoded"
                        engine.contains("brave") -> "https://search.brave.com/search?q=$encoded"
                        engine.contains("startpage") -> "https://www.startpage.com/sp/search?query=$encoded"
                        engine.contains(".") && !engine.contains("google.com") -> "https://${rawEngine.trimEnd('/')}/?q=$encoded"
                        else -> "https://www.google.com/search?q=$encoded"
                    }
                }
                buildUriRawRecord(url)
            }
            NdefRecordType.SOCIAL -> {
                val network = f["network"].orEmpty().trim()
                val rawHandle = f["handle"].orEmpty().trim()
                val cleanHandle = rawHandle.removePrefix("@")
                val url = when {
                    rawHandle.startsWith("http://", ignoreCase = true) ||
                        rawHandle.startsWith("https://", ignoreCase = true) -> rawHandle
                    network.contains("://") -> {
                        val trimmedNet = network.trim()
                        when {
                            trimmedNet.endsWith("@") || trimmedNet.endsWith("/") || trimmedNet.endsWith("?") ->
                                trimmedNet + cleanHandle
                            else -> "$trimmedNet/$cleanHandle"
                        }
                    }
                    network.contains(".") -> "https://${network.trimEnd('/')}/$cleanHandle"
                    else -> when (network.lowercase()) {
                        "x", "twitter" -> "https://x.com/$cleanHandle"
                        "youtube" -> "https://www.youtube.com/@$cleanHandle"
                        "tiktok" -> "https://www.tiktok.com/@$cleanHandle"
                        "github" -> "https://github.com/$cleanHandle"
                        "linkedin" -> "https://www.linkedin.com/in/$cleanHandle"
                        "facebook" -> "https://www.facebook.com/$cleanHandle"
                        "steam" -> "https://steamcommunity.com/id/$cleanHandle"
                        "telegram" -> "https://t.me/$cleanHandle"
                        "twitch" -> "https://www.twitch.tv/$cleanHandle"
                        "reddit" -> "https://www.reddit.com/user/$cleanHandle"
                        "discord" -> "https://discord.com/users/$cleanHandle"
                        else -> "https://www.instagram.com/$cleanHandle"
                    }
                }
                buildUriRawRecord(url)
            }
            NdefRecordType.APPLICATION -> {
                val pkg = f["package"].orEmpty().trim()
                RawRecord(
                    tnf = TNF_EXTERNAL_TYPE,
                    type = "android.com:pkg".toByteArray(StandardCharsets.US_ASCII),
                    id = ByteArray(0),
                    payload = pkg.toByteArray(StandardCharsets.UTF_8)
                )
            }
            NdefRecordType.EMAIL -> {
                val to = f["to"].orEmpty().trim()
                val subject = f["subject"].orEmpty().trim()
                val body = f["body"].orEmpty().trim()
                val params = buildList {
                    if (subject.isNotEmpty()) add("subject=${urlEncodeSpaceSafe(subject)}")
                    if (body.isNotEmpty()) add("body=${urlEncodeSpaceSafe(body)}")
                }
                val uri = if (params.isEmpty()) "mailto:$to" else "mailto:$to?${params.joinToString("&")}"
                buildUriRawRecord(uri)
            }
            NdefRecordType.VCARD -> {
                val name = f["name"].orEmpty().trim()
                val org = f["org"].orEmpty().trim()
                val phone = f["phone"].orEmpty().trim()
                val email = f["email"].orEmpty().trim()
                val address = f["address"].orEmpty().trim()
                val website = f["website"].orEmpty().trim()
                val vcard = buildString {
                    appendLine("BEGIN:VCARD")
                    appendLine("VERSION:3.0")
                    if (name.isNotEmpty()) appendLine("FN:$name")
                    if (org.isNotEmpty()) appendLine("ORG:$org")
                    if (phone.isNotEmpty()) appendLine("TEL;TYPE=CELL:$phone")
                    if (email.isNotEmpty()) appendLine("EMAIL:$email")
                    if (address.isNotEmpty()) appendLine("ADR:;;$address")
                    if (website.isNotEmpty()) appendLine("URL:$website")
                    append("END:VCARD")
                }
                RawRecord(
                    tnf = TNF_MIME_MEDIA,
                    type = "text/vcard".toByteArray(StandardCharsets.US_ASCII),
                    id = ByteArray(0),
                    payload = vcard.toByteArray(StandardCharsets.UTF_8)
                )
            }
            NdefRecordType.PHONE -> buildUriRawRecord("tel:${f["phone"].orEmpty().trim()}")
            NdefRecordType.SMS -> {
                val phone = f["phone"].orEmpty().trim()
                val msg = f["message"].orEmpty().trim()
                val uri = if (msg.isEmpty()) "sms:$phone" else "sms:$phone?body=${urlEncodeSpaceSafe(msg)}"
                buildUriRawRecord(uri)
            }
            NdefRecordType.EMERGENCY -> {
                val langSelection = f["lang"].orEmpty().trim()
                val isoLang = when {
                    langSelection.startsWith("Esp", ignoreCase = true) || langSelection.equals("es", true) -> "es"
                    langSelection.startsWith("Fra", ignoreCase = true) || langSelection.equals("fr", true) -> "fr"
                    langSelection.startsWith("Ale", ignoreCase = true) || langSelection.equals("de", true) -> "de"
                    else -> "en"
                }
                val labels = when (isoLang) {
                    "es" -> arrayOf("Nombre", "Nacimiento", "Dirección", "Alergias/Condiciones", "Grupo sanguíneo", "Donante de órganos", "Notas", "Contacto ICE")
                    "fr" -> arrayOf("Nom", "Naissance", "Adresse", "Allergies", "Groupe sanguin", "Donneur d'organes", "Infos", "Contact d'urgence")
                    "de" -> arrayOf("Name", "Geburtsdatum", "Adresse", "Allergien", "Blutgruppe", "Organspender", "Hinweise", "Notfallkontakt")
                    else -> arrayOf("Name", "Birth date", "Address", "Allergies/Conditions", "Blood type", "Organ donor", "Notes", "Emergency contact")
                }
                val lblName = labels[0]
                val lblBirth = labels[1]
                val lblAddr = labels[2]
                val lblAllergies = labels[3]
                val lblBlood = labels[4]
                val lblDonor = labels[5]
                val lblNotes = labels[6]
                val lblIce = labels[7]
                val name = f["name"].orEmpty().trim()
                val birthDate = f["birthDate"].orEmpty().trim()
                val address = f["address"].orEmpty().trim()
                val allergies = f["allergies"].orEmpty().trim()
                val blood = f["bloodType"].orEmpty().trim()
                val donorRaw = f["organDonor"].orEmpty().trim()
                val donor = when (donorRaw.lowercase()) {
                    "yes", "sí", "si" -> when (isoLang) {
                        "es" -> "Sí"
                        "fr" -> "Oui"
                        "de" -> "Ja"
                        else -> "Yes"
                    }
                    "no" -> when (isoLang) {
                        "fr" -> "Non"
                        "de" -> "Nein"
                        else -> "No"
                    }
                    else -> donorRaw
                }
                val notes = f["notes"].orEmpty().trim()
                val contactName = f["contactName"].orEmpty().trim()
                val contactPhone = f["contactPhone"].orEmpty().trim().ifBlank { f["contact"].orEmpty().trim() }

                val text = buildString {
                    appendLine("ICE")
                    if (name.isNotEmpty()) appendLine("$lblName: $name")
                    if (birthDate.isNotEmpty()) appendLine("$lblBirth: $birthDate")
                    if (address.isNotEmpty()) appendLine("$lblAddr: $address")
                    if (allergies.isNotEmpty()) appendLine("$lblAllergies: $allergies")
                    if (blood.isNotEmpty() && !blood.equals("unknown", true) && !blood.equals("Desconocido", true)) {
                        appendLine("$lblBlood: $blood")
                    }
                    if (donor.isNotEmpty() && !donorRaw.equals("unspecified", true) && !donorRaw.equals("No especificado", true)) {
                        appendLine("$lblDonor: $donor")
                    }
                    if (notes.isNotEmpty()) appendLine("$lblNotes: $notes")
                    val iceValue = listOfNotNull(
                        contactName.takeIf { it.isNotEmpty() },
                        contactPhone.takeIf { it.isNotEmpty() }
                    ).joinToString(" - ")
                    if (iceValue.isNotEmpty()) appendLine("$lblIce: $iceValue")
                }.trimEnd()
                buildTextRawRecord(text, isoLang)
            }
            NdefRecordType.LOCATION,
            NdefRecordType.CUSTOM_LOCATION -> {
                val lat = f["lat"].orEmpty().trim().ifBlank { "0.0" }
                val lon = f["lon"].orEmpty().trim().ifBlank { "0.0" }
                val label = f["label"].orEmpty().trim()
                val uri = if (label.isNotEmpty()) {
                    "geo:$lat,$lon?q=$lat,$lon(${urlEncodeSpaceSafe(label)})"
                } else {
                    "geo:$lat,$lon"
                }
                buildUriRawRecord(uri)
            }
            NdefRecordType.ADDRESS -> {
                val addr = f["address"].orEmpty().trim()
                buildUriRawRecord("geo:0,0?q=${urlEncodeSpaceSafe(addr)}")
            }
            NdefRecordType.DESTINATION_ADDRESS -> {
                val dest = f["address"].orEmpty().trim()
                buildUriRawRecord("https://www.google.com/maps/dir/?api=1&destination=${urlEncodeSpaceSafe(dest)}")
            }
            NdefRecordType.PROXIMITY_SEARCH -> {
                val query = f["query"].orEmpty().trim()
                val lat = f["lat"].orEmpty().trim()
                val lon = f["lon"].orEmpty().trim()
                val uri = if (lat.isNotEmpty() && lon.isNotEmpty()) {
                    "geo:$lat,$lon?q=${urlEncodeSpaceSafe(query)}"
                } else {
                    "geo:0,0?q=${urlEncodeSpaceSafe(query)}"
                }
                buildUriRawRecord(uri)
            }
            NdefRecordType.STREET_VIEW -> {
                val lat = f["lat"].orEmpty().trim().ifBlank { "0.0" }
                val lon = f["lon"].orEmpty().trim().ifBlank { "0.0" }
                buildUriRawRecord("https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=$lat,$lon")
            }
            NdefRecordType.BLUETOOTH_OOB -> buildBluetoothOobRawRecord(
                macAddress = f["mac"].orEmpty().trim(),
                deviceName = f["name"].orEmpty().trim()
            )
            NdefRecordType.WIFI_WSC -> buildWifiWscRawRecord(
                ssid = f["ssid"].orEmpty(),
                password = f["password"].orEmpty(),
                authMode = f["auth"].orEmpty().ifBlank { "WPA/WPA2-Personal" },
                encMode = f["enc"].orEmpty(),
                hidden = f["hidden"].equals("true", ignoreCase = true)
            )
            NdefRecordType.PRINT_3D_FILAMENT -> {
                val entries = buildList {
                    add(""""nfc_filament":1""")
                    FILAMENT_FIELD_TO_JSON.forEach { (fieldKey, jsonKey) ->
                        val rawVal = f[fieldKey].orEmpty().trim()
                        val skipDefault = fieldKey == "materialType" &&
                            (rawVal.equals("none", ignoreCase = true) || rawVal.equals("Ninguno", ignoreCase = true))
                        if (rawVal.isNotEmpty() && !skipDefault) {
                            add(""""$jsonKey":"${escapeJson(rawVal)}"""")
                        }
                    }
                }
                val json = entries.joinToString(prefix = "{", postfix = "}", separator = ",")
                RawRecord(
                    tnf = TNF_MIME_MEDIA,
                    type = "application/vnd.nfcbridge.filament+json".toByteArray(StandardCharsets.US_ASCII),
                    id = ByteArray(0),
                    payload = json.toByteArray(StandardCharsets.UTF_8)
                )
            }
            NdefRecordType.MIME_CUSTOM -> {
                val mime = f["mime"].orEmpty().trim().ifBlank { "text/plain" }
                val dataBytes = if (spec.rawPayloadHex.isNotBlank()) {
                    hexToBytes(spec.rawPayloadHex)
                } else {
                    f["data"].orEmpty().toByteArray(StandardCharsets.UTF_8)
                }
                RawRecord(
                    tnf = TNF_MIME_MEDIA,
                    type = mime.toByteArray(StandardCharsets.US_ASCII),
                    id = ByteArray(0),
                    payload = dataBytes
                )
            }
            NdefRecordType.EXTERNAL_TYPE -> {
                val domainType = f["domainType"].orEmpty().trim().ifBlank { "nfcbridge.com:custom" }
                val dataBytes = if (spec.rawPayloadHex.isNotBlank()) {
                    hexToBytes(spec.rawPayloadHex)
                } else {
                    f["data"].orEmpty().toByteArray(StandardCharsets.UTF_8)
                }
                RawRecord(
                    tnf = TNF_EXTERNAL_TYPE,
                    type = domainType.toByteArray(StandardCharsets.US_ASCII),
                    id = ByteArray(0),
                    payload = dataBytes
                )
            }
            NdefRecordType.SMART_POSTER,
            NdefRecordType.UNKNOWN_RAW -> {
                RawRecord(
                    tnf = TNF_UNKNOWN,
                    type = ByteArray(0),
                    id = ByteArray(0),
                    payload = hexToBytes(spec.rawPayloadHex)
                )
            }
        }
    }

    fun buildTextRawRecord(text: String, languageCode: String = "es"): RawRecord {
        val langBytes = languageCode.toByteArray(StandardCharsets.US_ASCII)
        val textBytes = text.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + langBytes.size + textBytes.size)
        payload[0] = (langBytes.size and 0x3F).toByte()
        System.arraycopy(langBytes, 0, payload, 1, langBytes.size)
        System.arraycopy(textBytes, 0, payload, 1 + langBytes.size, textBytes.size)
        return RawRecord(
            tnf = TNF_WELL_KNOWN,
            type = byteArrayOf('T'.code.toByte()),
            id = ByteArray(0),
            payload = payload
        )
    }

    fun buildUriRawRecord(uri: String): RawRecord {
        var prefixCode = 0
        var stripped = uri
        for (idx in 1 until URI_PREFIXES.size) {
            val prefix = URI_PREFIXES[idx]
            if (uri.startsWith(prefix)) {
                prefixCode = idx
                stripped = uri.substring(prefix.length)
                break
            }
        }
        val uriBytes = stripped.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + uriBytes.size)
        payload[0] = prefixCode.toByte()
        System.arraycopy(uriBytes, 0, payload, 1, uriBytes.size)
        return RawRecord(
            tnf = TNF_WELL_KNOWN,
            type = byteArrayOf('U'.code.toByte()),
            id = ByteArray(0),
            payload = payload
        )
    }

    fun buildBluetoothOobRawRecord(macAddress: String, deviceName: String): RawRecord {
        val cleanHex = macAddress.replace(":", "").replace("-", "").trim()
        val macBytes = if (cleanHex.length == 12) hexToBytes(cleanHex).reversedArray() else ByteArray(6)
        val nameBytes = deviceName.toByteArray(StandardCharsets.UTF_8)
        val eir = if (nameBytes.isNotEmpty()) {
            byteArrayOf((nameBytes.size + 1).toByte(), 0x09) + nameBytes
        } else {
            ByteArray(0)
        }
        val totalLen = 2 + 6 + eir.size
        val out = ByteArrayOutputStream()
        out.write(totalLen and 0xFF)
        out.write((totalLen ushr 8) and 0xFF)
        out.write(macBytes)
        out.write(eir)
        return RawRecord(
            tnf = TNF_MIME_MEDIA,
            type = "application/vnd.bluetooth.ep.oob".toByteArray(StandardCharsets.US_ASCII),
            id = ByteArray(0),
            payload = out.toByteArray()
        )
    }

    fun buildWifiWscRawRecord(
        ssid: String,
        password: String,
        authMode: String = "WPA/WPA2-Personal",
        encMode: String = "",
        hidden: Boolean = false
    ): RawRecord {
        val authCode = when (authMode.trim().uppercase()) {
            "OPEN", "NONE" -> 0x0001
            "WPA", "WPA_PSK", "WPA-PERSONAL" -> 0x0002
            "SHARED" -> 0x0004
            "WPA-ENTERPRISE", "WPA_ENTERPRISE" -> 0x0008
            "WPA2-ENTERPRISE", "WPA2_ENTERPRISE" -> 0x0010
            "WPA2", "WPA2_PSK", "WPA2-PERSONAL", "WPA3" -> 0x0020
            "WPA/WPA2-PERSONAL", "WPA_WPA2_PERSONAL", "WPA/WPA2" -> 0x0022
            else -> 0x0022
        }
        val encCode = when (encMode.trim().uppercase()) {
            "NONE" -> 0x0001
            "WEP" -> 0x0002
            "TKIP" -> 0x0004
            "AES" -> 0x0008
            "AES/TKIP", "TKIP/AES" -> 0x000C
            else -> if (authCode == 0x0001 || password.isEmpty()) 0x0001 else 0x000C
        }

        fun writeTlv(buf: ByteArrayOutputStream, id: Int, value: ByteArray) {
            buf.write((id ushr 8) and 0xFF)
            buf.write(id and 0xFF)
            buf.write((value.size ushr 8) and 0xFF)
            buf.write(value.size and 0xFF)
            buf.write(value)
        }

        val cred = ByteArrayOutputStream()
        writeTlv(cred, 0x1026, byteArrayOf(0x01)) // Network Index
        writeTlv(cred, 0x1045, ssid.toByteArray(StandardCharsets.UTF_8)) // SSID
        writeTlv(cred, 0x1003, byteArrayOf((authCode ushr 8).toByte(), authCode.toByte())) // Auth Type
        writeTlv(cred, 0x100F, byteArrayOf((encCode ushr 8).toByte(), encCode.toByte())) // Encryption Type
        writeTlv(cred, 0x1027, password.toByteArray(StandardCharsets.UTF_8)) // Network Key
        if (hidden) {
            writeTlv(cred, 0x1020, byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))
        }

        val credentialWrapped = ByteArrayOutputStream()
        writeTlv(credentialWrapped, 0x100E, cred.toByteArray())
        return RawRecord(
            tnf = TNF_MIME_MEDIA,
            type = "application/vnd.wfa.wsc".toByteArray(StandardCharsets.US_ASCII),
            id = ByteArray(0),
            payload = credentialWrapped.toByteArray()
        )
    }

    fun parseRawRecord(index: Int, rec: RawRecord, context: Context? = null): ParsedNdefRecord {
        val typeStr = String(rec.type, StandardCharsets.US_ASCII)
        val rawHex = bytesToHex(rec.payload)
        val totalBytes = rec.serializedLength()

        return when (rec.tnf) {
            TNF_WELL_KNOWN -> when (typeStr) {
                "T" -> {
                    val status = rec.payload.firstOrNull()?.toInt() ?: 0
                    val isUtf16 = (status and 0x80) != 0
                    val langLen = (status and 0x3F).coerceAtMost((rec.payload.size - 1).coerceAtLeast(0))
                    val lang = if (rec.payload.size > 1) {
                        String(rec.payload, 1, langLen, StandardCharsets.US_ASCII)
                    } else ""
                    val textOffset = 1 + langLen
                    val text = if (textOffset < rec.payload.size) {
                        val charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
                        String(rec.payload, textOffset, rec.payload.size - textOffset, charset)
                    } else ""
                    val isEmergency = text.startsWith("ICE |") || text.startsWith("ICE\n") || text.startsWith("ICE\r\n")
                    ParsedNdefRecord(
                        index = index,
                        type = if (isEmergency) NdefRecordType.EMERGENCY else NdefRecordType.TEXT,
                        tnf = rec.tnf,
                        typeLabel = if (isEmergency) {
                            context?.getString(R.string.tools_codec_ice_type) ?: "ICE / Emergency"
                        } else {
                            context?.getString(R.string.tools_codec_text_type, lang) ?: "Text ($lang)"
                        },
                        summary = text,
                        detailLines = listOf(
                            context?.getString(R.string.tools_codec_lang, lang.ifBlank { "-" }) ?: "Language: ${lang.ifBlank { "-" }}",
                            context?.getString(R.string.tools_codec_text, text) ?: "Text: $text"
                        ),
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes,
                        editableSpec = NdefRecordSpec(
                            type = NdefRecordType.TEXT,
                            fields = mapOf("lang" to lang, "text" to text)
                        )
                    )
                }
                "U" -> {
                    val prefixIdx = rec.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                    val prefix = URI_PREFIXES.getOrElse(prefixIdx) { "" }
                    val rest = if (rec.payload.size > 1) {
                        String(rec.payload, 1, rec.payload.size - 1, StandardCharsets.UTF_8)
                    } else ""
                    val fullUri = prefix + rest
                    val inferredType = classifyUriType(fullUri)
                    ParsedNdefRecord(
                        index = index,
                        type = inferredType,
                        tnf = rec.tnf,
                        typeLabel = context?.getString(R.string.tools_codec_uri_type, inferredType.name) ?: "URI ($inferredType)",
                        summary = fullUri,
                        detailLines = listOf("URL / URI: $fullUri"),
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes,
                        editableSpec = NdefRecordSpec(
                            type = NdefRecordType.URI,
                            fields = mapOf("url" to fullUri)
                        )
                    )
                }
                "Sp" -> {
                    val children = decodeMessageBytes(rec.payload, context)
                    val summary = children.joinToString(" • ") { it.summary }.ifBlank { "Smart Poster (${rec.payload.size}B)" }
                    ParsedNdefRecord(
                        index = index,
                        type = NdefRecordType.SMART_POSTER,
                        tnf = rec.tnf,
                        typeLabel = "Smart Poster (Sp)",
                        summary = summary,
                        detailLines = children.flatMap { it.detailLines },
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes
                    )
                }
                else -> ParsedNdefRecord(
                    index = index,
                    type = NdefRecordType.UNKNOWN_RAW,
                    tnf = rec.tnf,
                    typeLabel = context?.getString(R.string.tools_codec_well_known, typeStr) ?: "Well-Known: $typeStr",
                    summary = "${rec.payload.size} bytes",
                    rawPayloadHex = rawHex,
                    totalByteSize = totalBytes
                )
            }
            TNF_MIME_MEDIA -> when (typeStr.lowercase()) {
                "application/vnd.wfa.wsc" -> parseWifiWsc(index, rec.payload, rawHex, totalBytes, context)
                "application/vnd.bluetooth.ep.oob" -> parseBluetoothOob(index, rec.payload, rawHex, totalBytes, context)
                "text/vcard", "text/x-vcard" -> {
                    val body = String(rec.payload, StandardCharsets.UTF_8)
                    val fn = body.lines().firstOrNull { it.startsWith("FN:") }?.removePrefix("FN:")?.trim().orEmpty()
                    ParsedNdefRecord(
                        index = index,
                        type = NdefRecordType.VCARD,
                        tnf = rec.tnf,
                        typeLabel = context?.getString(R.string.tools_codec_vcard) ?: "Contact (vCard)",
                        summary = fn.ifBlank { "vCard (${rec.payload.size}B)" },
                        detailLines = body.lines().filter { it.isNotBlank() },
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes,
                        editableSpec = NdefRecordSpec(
                            type = NdefRecordType.VCARD,
                            fields = mapOf("name" to fn)
                        )
                    )
                }
                "application/vnd.nfcbridge.filament+json" -> {
                    val body = String(rec.payload, StandardCharsets.UTF_8)
                    val jsonMap = parseFlatJsonStringMap(body)
                    val restoredFields = buildMap {
                        FILAMENT_FIELD_TO_JSON.forEach { (fKey, jKey) ->
                            jsonMap[jKey]?.takeIf { it.isNotBlank() }?.let { put(fKey, it) }
                        }
                    }
                    val matLabel = restoredFields["material"]?.ifBlank { null }
                        ?: restoredFields["materialType"]?.takeUnless { it.equals("none", true) || it.equals("Ninguno", true) }
                        ?: context?.getString(R.string.tools_codec_3d_default_name)
                        ?: "3D Filament"
                    val summaryText = listOfNotNull(
                        matLabel,
                        restoredFields["brand"]?.takeIf { it.isNotBlank() },
                        restoredFields["colorHex"]?.takeIf { it.isNotBlank() }?.let { "#${it.removePrefix("#")}" }
                    ).joinToString(" • ")
                    ParsedNdefRecord(
                        index = index,
                        type = NdefRecordType.PRINT_3D_FILAMENT,
                        tnf = rec.tnf,
                        typeLabel = context?.getString(R.string.tools_codec_3d_type) ?: "3D Print",
                        summary = summaryText.ifBlank { body },
                        detailLines = listOf(body),
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes,
                        editableSpec = NdefRecordSpec(
                            type = NdefRecordType.PRINT_3D_FILAMENT,
                            fields = restoredFields
                        )
                    )
                }
                else -> {
                    val preview = String(rec.payload, StandardCharsets.UTF_8)
                    ParsedNdefRecord(
                        index = index,
                        type = NdefRecordType.MIME_CUSTOM,
                        tnf = rec.tnf,
                        typeLabel = context?.getString(R.string.tools_codec_mime_type, typeStr) ?: "MIME: $typeStr",
                        summary = preview.take(120),
                        detailLines = listOf(
                            context?.getString(R.string.tools_codec_mime_type, typeStr) ?: "MIME: $typeStr",
                            context?.getString(R.string.tools_codec_size, rec.payload.size) ?: "Size: ${rec.payload.size} B"
                        ),
                        rawPayloadHex = rawHex,
                        totalByteSize = totalBytes,
                        editableSpec = NdefRecordSpec(
                            type = NdefRecordType.MIME_CUSTOM,
                            fields = mapOf("mime" to typeStr, "data" to preview),
                            rawPayloadHex = rawHex
                        )
                    )
                }
            }
            TNF_EXTERNAL_TYPE -> {
                val body = String(rec.payload, StandardCharsets.UTF_8)
                val isAar = typeStr == "android.com:pkg"
                ParsedNdefRecord(
                    index = index,
                    type = if (isAar) NdefRecordType.APPLICATION else NdefRecordType.EXTERNAL_TYPE,
                    tnf = rec.tnf,
                    typeLabel = if (isAar) {
                        context?.getString(R.string.tools_codec_ext_app) ?: "Android App (AAR)"
                    } else {
                        context?.getString(R.string.tools_codec_ext_type, typeStr) ?: "External: $typeStr"
                    },
                    summary = body,
                    detailLines = listOf(
                        context?.getString(R.string.tools_codec_field_type, typeStr) ?: "Type: $typeStr",
                        context?.getString(R.string.tools_codec_field_value, body) ?: "Value: $body"
                    ),
                    rawPayloadHex = rawHex,
                    totalByteSize = totalBytes,
                    editableSpec = NdefRecordSpec(
                        type = if (isAar) NdefRecordType.APPLICATION else NdefRecordType.EXTERNAL_TYPE,
                        fields = if (isAar) mapOf("package" to body) else mapOf("domainType" to typeStr, "data" to body)
                    )
                )
            }
            TNF_ABSOLUTE_URI -> {
                val uri = String(rec.type, StandardCharsets.UTF_8)
                ParsedNdefRecord(
                    index = index,
                    type = classifyUriType(uri),
                    tnf = rec.tnf,
                    typeLabel = context?.getString(R.string.tools_codec_abs_uri) ?: "Absolute URI",
                    summary = uri,
                    rawPayloadHex = rawHex,
                    totalByteSize = totalBytes,
                    editableSpec = NdefRecordSpec(type = NdefRecordType.URI, fields = mapOf("url" to uri))
                )
            }
            else -> ParsedNdefRecord(
                index = index,
                type = NdefRecordType.UNKNOWN_RAW,
                tnf = rec.tnf,
                typeLabel = "TNF ${rec.tnf} ($typeStr)",
                summary = "${rec.payload.size} bytes",
                rawPayloadHex = rawHex,
                totalByteSize = totalBytes
            )
        }
    }

    private fun parseWifiWsc(
        index: Int,
        payload: ByteArray,
        rawHex: String,
        totalBytes: Int,
        context: Context? = null
    ): ParsedNdefRecord {
        var ssid = ""
        var key = ""
        var authLabel = "WPA/WPA2-Personal"
        var encLabel = "AES/TKIP"

        fun walkTlv(data: ByteArray, start: Int, end: Int) {
            var pos = start
            while (pos + 4 <= end) {
                val id = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
                val len = ((data[pos + 2].toInt() and 0xFF) shl 8) or (data[pos + 3].toInt() and 0xFF)
                pos += 4
                if (pos + len > end) break
                val slice = data.copyOfRange(pos, pos + len)
                when (id) {
                    0x100E -> walkTlv(slice, 0, slice.size)
                    0x1045 -> ssid = String(slice, StandardCharsets.UTF_8)
                    0x1027 -> key = String(slice, StandardCharsets.UTF_8)
                    0x1003 -> if (slice.size >= 2) {
                        val code = ((slice[0].toInt() and 0xFF) shl 8) or (slice[1].toInt() and 0xFF)
                        authLabel = when (code) {
                            0x0001 -> "Open"
                            0x0002 -> "WPA-Personal"
                            0x0004 -> "Shared"
                            0x0008 -> "WPA-Enterprise"
                            0x0010 -> "WPA2-Enterprise"
                            0x0020 -> "WPA2-Personal"
                            0x0022 -> "WPA/WPA2-Personal"
                            else -> "WPA/WPA2-Personal"
                        }
                    }
                    0x100F -> if (slice.size >= 2) {
                        val code = ((slice[0].toInt() and 0xFF) shl 8) or (slice[1].toInt() and 0xFF)
                        encLabel = when (code) {
                            0x0001 -> "None"
                            0x0002 -> "WEP"
                            0x0004 -> "TKIP"
                            0x0008 -> "AES"
                            0x000C -> "AES/TKIP"
                            else -> "AES/TKIP"
                        }
                    }
                }
                pos += len
            }
        }
        walkTlv(payload, 0, payload.size)
        val pwdDisplay = if (key.isBlank()) (context?.getString(R.string.tools_codec_pwd_none) ?: "(empty)") else key

        return ParsedNdefRecord(
            index = index,
            type = NdefRecordType.WIFI_WSC,
            tnf = TNF_MIME_MEDIA,
            typeLabel = context?.getString(R.string.tools_codec_wifi_type, authLabel) ?: "Wi-Fi ($authLabel)",
            summary = "SSID: $ssid",
            detailLines = listOf(
                "SSID: $ssid",
                context?.getString(R.string.tools_codec_auth, authLabel) ?: "Authentication: $authLabel",
                context?.getString(R.string.tools_codec_enc, encLabel) ?: "Encryption: $encLabel",
                context?.getString(R.string.tools_codec_pwd_empty, pwdDisplay) ?: "Password: $pwdDisplay"
            ),
            rawPayloadHex = rawHex,
            totalByteSize = totalBytes,
            editableSpec = NdefRecordSpec(
                type = NdefRecordType.WIFI_WSC,
                fields = mapOf(
                    "ssid" to ssid,
                    "password" to key,
                    "auth" to authLabel,
                    "enc" to encLabel
                )
            )
        )
    }

    private fun parseBluetoothOob(
        index: Int,
        payload: ByteArray,
        rawHex: String,
        totalBytes: Int,
        context: Context? = null
    ): ParsedNdefRecord {
        val mac = if (payload.size >= 8) {
            payload.copyOfRange(2, 8).reversedArray().joinToString(":") { "%02X".format(it) }
        } else ""
        var name = ""
        var pos = 8
        while (pos + 2 <= payload.size) {
            val eirLen = payload[pos].toInt() and 0xFF
            if (eirLen <= 1 || pos + 1 + eirLen > payload.size) break
            val eirType = payload[pos + 1].toInt() and 0xFF
            if (eirType == 0x09 || eirType == 0x08) {
                name = String(payload, pos + 2, eirLen - 1, StandardCharsets.UTF_8)
                break
            }
            pos += 1 + eirLen
        }
        val nameDisplay = name.ifBlank { "-" }
        return ParsedNdefRecord(
            index = index,
            type = NdefRecordType.BLUETOOTH_OOB,
            tnf = TNF_MIME_MEDIA,
            typeLabel = "Bluetooth OOB",
            summary = if (name.isNotBlank()) "$name ($mac)" else mac,
            detailLines = listOf(
                "MAC: $mac",
                context?.getString(R.string.tools_codec_name, nameDisplay) ?: "Name: $nameDisplay"
            ),
            rawPayloadHex = rawHex,
            totalByteSize = totalBytes,
            editableSpec = NdefRecordSpec(
                type = NdefRecordType.BLUETOOTH_OOB,
                fields = mapOf("mac" to mac, "name" to name)
            )
        )
    }

    private fun classifyUriType(uri: String): NdefRecordType = when {
        uri.startsWith("mailto:", ignoreCase = true) -> NdefRecordType.EMAIL
        uri.startsWith("tel:", ignoreCase = true) -> NdefRecordType.PHONE
        uri.startsWith("sms:", ignoreCase = true) -> NdefRecordType.SMS
        uri.startsWith("geo:", ignoreCase = true) -> NdefRecordType.LOCATION
        uri.contains("map_action=pano", ignoreCase = true) -> NdefRecordType.STREET_VIEW
        uri.contains("maps/dir", ignoreCase = true) -> NdefRecordType.DESTINATION_ADDRESS
        else -> NdefRecordType.URI
    }

    private fun urlEncodeSpaceSafe(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun parseFlatJsonStringMap(json: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val pairRegex = Regex(""""((?:\\.|[^"\\])*)"\s*:\s*"((?:\\.|[^"\\])*)"""")
        pairRegex.findAll(json).forEach { match ->
            val key = unescapeJson(match.groupValues[1])
            val value = unescapeJson(match.groupValues[2])
            result[key] = value
        }
        return result
    }

    private fun unescapeJson(value: String): String =
        value.replace("\\\"", "\"").replace("\\\\", "\\")

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02X".format(it) }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "").replace(":", "").replace("-", "").trim()
        if (clean.isEmpty() || clean.length % 2 != 0) return ByteArray(0)
        if (!clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return ByteArray(0)
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    /**
     * Analiza una secuencia de comandos hex separados opcionalmente por comas `,`
     * (por ejemplo `00:A4:04:00...,90:3C:00:00:01:00:00`).
     * Devuelve lista vacía si no hay comandos válidos o alguno es inválido.
     */
    fun parseHexCommandSequence(input: String): List<ByteArray> {
        val parts = input.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val decoded = parts.map { hexToBytes(it) }
        return if (decoded.any { it.isEmpty() }) emptyList() else decoded
    }
}
