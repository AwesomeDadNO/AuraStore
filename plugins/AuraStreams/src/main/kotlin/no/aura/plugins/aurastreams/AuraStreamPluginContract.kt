package no.aura.plugins.aurastreams

/**
 * Kontrakt og felles datamodeller for AuraBox modulære strømme-plugins.
 *
 * Dette grensesnittet definerer en standardisert protokoll mellom AuraBox (kjernen / TV-grensesnittet)
 * og eksterne eller modulære kildeløsere, uten hardkodede referanser til spesifikke tjenester.
 */

// ============================================================================
// 1. PLUGIN MANIFEST & KONFIGURASJONSSKJEMA
// ============================================================================

/**
 * Manifest som beskriver pluginens identitet, kapabiliteter, endepunkter og konfigurasjonsskjema.
 */
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val endpoints: PluginEndpoints,
    val configSchema: List<ConfigField> = emptyList(),
    val author: String? = null,
    val iconUrl: String? = null,
    val documentationUrl: String? = null,
)

/**
 * URL-endepunkter for pluginen (REST/JSON eller lokale ruter).
 */
data class PluginEndpoints(
    val streamEndpoint: String,
    val manifestEndpoint: String? = null,
    val healthEndpoint: String? = null,
    val debridValidationEndpoint: String? = null,
)

/**
 * Skjemadefinisjon for innstillingsfelter.
 * Gjør det mulig for AuraBox å automatisk generere et D-pad-vennlig innstillings-UI
 * uten å kjenne detaljene til de enkelte leverandørene på forhånd.
 */
data class ConfigField(
    val id: String,
    val label: String,
    val type: ConfigFieldType,
    val description: String? = null,
    val defaultValue: String? = null,
    val options: List<ConfigOption> = emptyList(),
    val required: Boolean = false,
    val category: String = "Generelt",
)

/**
 * Støttede felttyper tilpasset TV-interaksjon med fjernkontroll.
 */
enum class ConfigFieldType {
    /** Vanlig tekstfelt (f.eks. vertsadresse eller alias) */
    TEXT,
    /** Passord eller hemmelig token (vises maskert) */
    PASSWORD,
    /** Dedikert API-nøkkel (maskert visning med valideringsknapp) */
    API_KEY,
    /** Av/på-bryter (Switch / Toggle) */
    TOGGLE,
    /** Flervalg fra en liste med alternativer */
    MULTI_SELECT,
    /** Enkeltvalg fra en nedtrekksliste eller radiogruppe */
    SINGLE_SELECT,
}

data class ConfigOption(
    val key: String,
    val label: String,
    val description: String? = null,
)

data class ConfigValidationResult(
    val isValid: Boolean,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

// ============================================================================
// 2. STRØMMEFORESPØRSEL (REQUEST)
// ============================================================================

enum class StreamRequestType {
    MOVIE,
    SERIES,
}

/**
 * Standardisert forespørsel sendt fra AuraBox til pluginen når en tittel skal spilles.
 */
data class StreamRequest(
    val type: StreamRequestType,
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val title: String? = null,
    val year: Int? = null,
) {
    init {
        require(!imdbId.isNullOrBlank() || !tmdbId.isNullOrBlank() || !title.isNullOrBlank()) {
            "StreamRequest må inneholde minst én gyldig identifikator (imdbId, tmdbId eller title)."
        }
        if (type == StreamRequestType.SERIES) {
            require(season != null && season in 0..999) { "Serieforespørsler krever et gyldig sesongnummer." }
            require(episode != null && episode in 0..9999) { "Serieforespørsler krever et gyldig episodenummer." }
        }
    }

    /** Unik nøkkel for caching og oppslag */
    val cacheKey: String
        get() = when (type) {
            StreamRequestType.MOVIE -> "movie:${imdbId ?: tmdbId ?: title}:$year"
            StreamRequestType.SERIES -> "series:${imdbId ?: tmdbId ?: title}:S${season}E$episode"
        }
}

// ============================================================================
// 3. STRØMMEKILDE (SOURCE & METADATA)
// ============================================================================

enum class StreamResolution(val label: String, val height: Int, val weight: Int) {
    R2160P("4K / 2160p", 2160, 400),
    R1080P("1080p FHD", 1080, 300),
    R720P("720p HD", 720, 200),
    R480P("480p SD", 480, 100),
    UNKNOWN("Ukjent", 0, 0);

    companion object {
        fun detect(text: String): StreamResolution {
            val t = text.lowercase()
            return when {
                "2160" in t || "4k" in t || "uhd" in t -> R2160P
                "1080" in t || "fhd" in t -> R1080P
                "720" in t || "hd" in t -> R720P
                "480" in t || "sd" in t -> R480P
                else -> UNKNOWN
            }
        }
    }
}

enum class StreamHdrType(val label: String, val badge: String) {
    DOLBY_VISION("Dolby Vision", "DV"),
    HDR10_PLUS("HDR10+", "HDR10+"),
    HDR10("HDR10", "HDR10"),
    HLG("Hybrid Log-Gamma", "HLG"),
    SDR("Standard Dynamic Range", "SDR");

    companion object {
        fun detect(text: String): StreamHdrType {
            val t = text.lowercase()
            return when {
                "dv" in t || "dovi" in t || "dolby vision" in t || "dolbyvision" in t -> DOLBY_VISION
                "hdr10+" in t || "hdr10plus" in t -> HDR10_PLUS
                "hdr10" in t || "hdr" in t -> HDR10
                "hlg" in t -> HLG
                else -> SDR
            }
        }
    }
}

/**
 * En ferdig parset og strukturert videokilde klar for direkte avspilling i AuraBox ExoPlayer/Media3.
 */
data class StreamSource(
    /** Full avspillings-URL (HTTPS direkte- eller debrid-lenke). Skjult i vanlige logger. */
    val url: String,
    /** HTTP-headere nødvendige for avspilling (f.eks. Authorization, User-Agent, Referer). */
    val headers: Map<String, String> = emptyMap(),
    /** Tittel / filnavn / beskrivelse fra indeksøren */
    val title: String,
    /** Oppløsning */
    val resolution: StreamResolution = StreamResolution.UNKNOWN,
    /** Dynamisk fargerom / HDR-format */
    val hdrType: StreamHdrType = StreamHdrType.SDR,
    /** Lydspor-kodek (f.eks. Atmos, TrueHD, DTS-HD, EAC3 5.1, AAC) */
    val audioCodec: String? = null,
    /** Filstørrelse i bytes, dersom oppgitt av indekseren */
    val fileSizeBytes: Long? = null,
    /** Om kilden er ferdig bufret / cached hos en Debrid-tjeneste for umiddelbar streaming */
    val isCached: Boolean = false,
    /** Debrid-leverandør (f.eks. "RealDebrid", "AllDebrid", "Premiumize", "TorBox", "DebridLink") */
    val debridProvider: String? = null,
    /** Navn på kilde/indekser/torrent-tracker (f.eks. "Torrentio", "KnightCrawler", "MediaFusion") */
    val indexerName: String? = null,
    /** Antall aktive seeders hvis tilgjengelig */
    val seeders: Int? = null,
    /** Ekstra metadata for feilsøking */
    val extraData: Map<String, String> = emptyMap(),
) {
    init {
        require(url.isNotBlank() && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))) {
            "StreamSource må ha en gyldig HTTP eller HTTPS URL."
        }
    }

    /** Formaterer filstørrelse i GB/MB */
    val formattedSize: String?
        get() {
            val bytes = fileSizeBytes ?: return null
            val gb = bytes.toDouble() / (1024 * 1024 * 1024)
            return if (gb >= 1.0) "%.1f GB".format(gb) else "%.0f MB".format(bytes.toDouble() / (1024 * 1024))
        }

    /**
     * Beregner en kvalitets-score for sortering:
     * - Cached status gir en massiv fordel (+10_000)
     * - Høyere oppløsning prioriteres (+weight)
     * - Ekte HDR10/DV gir bonus (+50)
     */
    val sortScore: Long
        get() {
            var score = 0L
            if (isCached) score += 10_000L
            score += resolution.weight
            if (hdrType != StreamHdrType.SDR) score += 50L
            seeders?.let { score += it.coerceAtMost(100) }
            return score
        }

    /** Sikker toString som aldri lekker autentiseringslenker eller tokens i logger */
    override fun toString(): String =
        "StreamSource(title='$title', res=${resolution.label}, hdr=${hdrType.label}, cached=$isCached, provider=$debridProvider, url=[MASKERT])"
}

// ============================================================================
// 4. PLUGIN SERVICE KONTRAKT
// ============================================================================

/**
 * Hovedgrensesnittet som AuraStreams-pluginen eksponerer til AuraBox.
 */
interface AuraStreamPluginContract {
    /** Henter pluginens manifest og skjemadefinisjon */
    val manifest: PluginManifest

    /**
     * Slår opp tilgjengelige strømmekilder for en gitt forespørsel.
     * Skal utføre parallelle oppslag med maksimalt 7 sekunders tidsavbrudd.
     */
    suspend fun resolveStreams(
        request: StreamRequest,
        config: Map<String, Any?> = emptyMap(),
    ): Result<List<StreamSource>>

    /**
     * Validerer brukerens oppgitte konfigurasjon (f.eks. sjekker Debrid API-nøkkel eller leverandør-URL).
     */
    suspend fun validateConfig(
        config: Map<String, Any?>,
    ): ConfigValidationResult
}
