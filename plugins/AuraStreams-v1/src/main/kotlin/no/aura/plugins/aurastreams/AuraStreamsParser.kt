package no.aura.plugins.aurastreams

import java.util.regex.Pattern

/**
 * Robust og nøytral parser som konverterer rå JSON-strømmedata til standardiserte [StreamSource]-objekter.
 * Håndterer Stremio-kompatible formater, debrid-tagger og egendefinerte JSON-formater uten eksterne tunge avhengigheter.
 */
object AuraStreamsParser {

    private val SIZE_REGEX = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(GB|MB|GiB|MiB)", Pattern.CASE_INSENSITIVE)
    private val SEEDERS_REGEX = Pattern.compile("👤\\s*([0-9]+)|([0-9]+)\\s*seed(?:ers)?", Pattern.CASE_INSENSITIVE)
    private val AUDIO_REGEX = Pattern.compile("\\b(Atmos|TrueHD|DTS-HD(?:\\s*MA)?|DTS|E-?AC-?3|DD\\+?|AC3|AAC|FLAC|PCM|7\\.1|5\\.1)\\b", Pattern.CASE_INSENSITIVE)

    /**
     * Parser en JSON-struktur (Map eller List) til en liste med [StreamSource].
     */
    fun parseStreams(jsonMap: Map<String, Any?>, defaultIndexer: String = "AuraStreams"): List<StreamSource> {
        val streamsList = jsonMap["streams"] as? List<*>
            ?: jsonMap["results"] as? List<*>
            ?: jsonMap["sources"] as? List<*>
            ?: return emptyList()

        return streamsList.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            parseSingleStream(obj, defaultIndexer)
        }
    }

    private fun parseSingleStream(obj: Map<*, *>, defaultIndexer: String): StreamSource? {
        val url = (obj["url"] as? String)?.trim() ?: return null
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return null
        }

        val name = (obj["name"] as? String).orEmpty().replace('\n', ' ').trim()
        val title = (obj["title"] as? String).orEmpty().replace('\n', ' ').trim()
        val description = (obj["description"] as? String).orEmpty().replace('\n', ' ').trim()
        val fullText = "$name $title $description"

        // Ekstraher oppløsning
        val resolution = StreamResolution.detect(fullText)

        // Ekstraher HDR-type
        val hdrType = StreamHdrType.detect(fullText)

        // Ekstraher lydkodek
        val audioCodec = extractAudioCodec(fullText)

        // Ekstraher filstørrelse i bytes
        val fileSizeBytes = extractFileSizeBytes(fullText) ?: (obj["size"] as? Number)?.toLong()

        // Ekstraher om kilden er cached hos Debrid
        val isCached = detectIsCached(fullText, obj)

        // Ekstraher Debrid-leverandør
        val debridProvider = detectDebridProvider(fullText, obj)

        // Ekstraher indekser/kildenavn
        val indexerName = (obj["indexer"] as? String)
            ?: (obj["tracker"] as? String)
            ?: name.takeIf { it.isNotBlank() }
            ?: defaultIndexer

        // Ekstraher seeders
        val seeders = extractSeeders(fullText) ?: (obj["seeders"] as? Number)?.toInt()

        // Ekstraher eventuelle HTTP-headere (f.eks. Stremio behaviorHints.proxyHeaders)
        val headers = extractHeaders(obj)

        val displayTitle = if (title.isNotBlank()) title else if (name.isNotBlank()) name else "Ukjent kilde"

        return StreamSource(
            url = url,
            headers = headers,
            title = displayTitle,
            resolution = resolution,
            hdrType = hdrType,
            audioCodec = audioCodec,
            fileSizeBytes = fileSizeBytes,
            isCached = isCached,
            debridProvider = debridProvider,
            indexerName = indexerName,
            seeders = seeders,
            extraData = buildMap {
                if (name.isNotBlank()) put("rawName", name)
                if (description.isNotBlank()) put("rawDesc", description)
            }
        )
    }

    private fun extractAudioCodec(text: String): String? {
        val matcher = AUDIO_REGEX.matcher(text)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractFileSizeBytes(text: String): Long? {
        val matcher = SIZE_REGEX.matcher(text)
        if (matcher.find()) {
            val amount = matcher.group(1)?.toDoubleOrNull() ?: return null
            val unit = matcher.group(2)?.uppercase() ?: return null
            return when (unit) {
                "GB", "GIB" -> (amount * 1024 * 1024 * 1024).toLong()
                "MB", "MIB" -> (amount * 1024 * 1024).toLong()
                else -> null
            }
        }
        return null
    }

    private fun extractSeeders(text: String): Int? {
        val matcher = SEEDERS_REGEX.matcher(text)
        if (matcher.find()) {
            val count1 = matcher.group(1)?.toIntOrNull()
            val count2 = matcher.group(2)?.toIntOrNull()
            return count1 ?: count2
        }
        return null
    }

    private fun detectIsCached(text: String, obj: Map<*, *>): Boolean {
        // Direkte boolean-felt
        val directCached = obj["cached"] as? Boolean
            ?: obj["isCached"] as? Boolean
        if (directCached != null) return directCached

        // Typiske indikatorer fra Stremio/Debrid addons: [RD+], [AD+], [PM+], [TB+], ⚡, [cached]
        val lower = text.lowercase()
        return lower.contains("[rd+]") ||
                lower.contains("[ad+]") ||
                lower.contains("[pm+]") ||
                lower.contains("[tb+]") ||
                lower.contains("[dl+]") ||
                lower.contains("⚡") ||
                lower.contains("cached") ||
                lower.contains("[cached]") ||
                lower.contains("instant")
    }

    private fun detectDebridProvider(text: String, obj: Map<*, *>): String? {
        val direct = obj["debridProvider"] as? String
        if (!direct.isNullOrBlank()) return direct

        val lower = text.lowercase()
        return when {
            lower.contains("realdebrid") || lower.contains("[rd") || lower.contains("rd+") -> "RealDebrid"
            lower.contains("alldebrid") || lower.contains("[ad") || lower.contains("ad+") -> "AllDebrid"
            lower.contains("premiumize") || lower.contains("[pm") || lower.contains("pm+") -> "Premiumize"
            lower.contains("torbox") || lower.contains("[tb") || lower.contains("tb+") -> "TorBox"
            lower.contains("debridlink") || lower.contains("[dl") || lower.contains("dl+") -> "DebridLink"
            else -> null
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractHeaders(obj: Map<*, *>): Map<String, String> {
        val result = mutableMapOf<String, String>()

        // Direkte headers
        (obj["headers"] as? Map<String, Any?>)?.forEach { (k, v) ->
            if (v != null) result[k] = v.toString()
        }

        // Stremio behaviorHints.proxyHeaders
        val hints = obj["behaviorHints"] as? Map<*, *>
        (hints?.get("proxyHeaders") as? Map<*, *>)?.let { proxy ->
            val request = proxy["request"] as? Map<String, Any?>
            request?.forEach { (k, v) ->
                if (v != null) result[k] = v.toString()
            }
        }

        return result
    }
}
