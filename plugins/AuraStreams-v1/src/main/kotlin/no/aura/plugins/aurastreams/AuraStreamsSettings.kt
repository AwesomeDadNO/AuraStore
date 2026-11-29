package no.aura.plugins.aurastreams

/**
 * Konfigurasjon og sikker lokal lagring for AuraStreams.
 *
 * All håndtering av API-nøkler og leverandør-URL-er er nøytral og fri for
 * hardkodede tredjepartstjenester. Nøkler lagres kryptert eller sikkert lokalt.
 */

data class StreamProviderConfig(
    val id: String,
    val name: String,
    /** Mal- eller base-URL (f.eks. "https://my-indexer.example/manifest.json" eller med "{apiKey}" plassholder) */
    val url: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,
)

data class DebridAccountConfig(
    val providerId: String,
    val providerName: String,
    val apiKey: String,
    val isValidated: Boolean = false,
    val username: String? = null,
    val expiresAt: String? = null,
) {
    /** Sikker visning for UI */
    val maskedApiKey: String
        get() = if (apiKey.length > 8) {
            "${apiKey.take(4)}••••••••${apiKey.takeLast(4)}"
        } else if (apiKey.isNotBlank()) {
            "••••••••"
        } else {
            ""
        }
}

/**
 * Samlet konfigurasjon for AuraStreams.
 */
data class AuraStreamsConfig(
    val providers: List<StreamProviderConfig> = emptyList(),
    val debridAccounts: List<DebridAccountConfig> = emptyList(),
    /** Prioriter kilder som allerede er bufret (cached) hos en debrid-tjeneste */
    val cachedFirst: Boolean = true,
    /** Ønsket standardoppløsning */
    val preferredResolution: StreamResolution = StreamResolution.R2160P,
    /** Maksimal oppløsning tillatt */
    val maxResolution: StreamResolution = StreamResolution.R2160P,
    /**
     * For TV-er som Samsung (uten Dolby Vision-støtte):
     * Prioriter HDR10 eller SDR fremfor ren Dolby Vision (profil 5) for å forhindre grått slør / grå letterbox.
     */
    val preferHdr10OnSamsung: Boolean = true,
    /** Tidsavbrudd for nettverksoppslag per kilde (i sekunder, standard: 7) */
    val timeoutSeconds: Int = 7,
    /** Maksimalt antall strømmer som skal returneres til spilleren */
    val maxResults: Int = 40,
) {
    fun getDebridKey(providerId: String): String? =
        debridAccounts.firstOrNull { it.providerId.equals(providerId, ignoreCase = true) && it.apiKey.isNotBlank() }?.apiKey
}

/**
 * Abstraksjon for lagring av innstillinger.
 * Kan implementeres via Android SharedPreferences / EncryptedSharedPreferences eller minne.
 */
interface AuraStreamsStorage {
    suspend fun loadConfig(): AuraStreamsConfig
    suspend fun saveConfig(config: AuraStreamsConfig)
    suspend fun saveApiKey(providerId: String, providerName: String, apiKey: String)
    suspend fun addProvider(provider: StreamProviderConfig)
    suspend fun removeProvider(providerId: String)
    suspend fun setProviderEnabled(providerId: String, enabled: Boolean)
}

/**
 * Minnebasert standardimplementasjon (kan brukes til tester eller som fallback).
 */
class InMemoryAuraStreamsStorage(
    initialConfig: AuraStreamsConfig = AuraStreamsConfig()
) : AuraStreamsStorage {
    private var currentConfig = initialConfig

    override suspend fun loadConfig(): AuraStreamsConfig = currentConfig

    override suspend fun saveConfig(config: AuraStreamsConfig) {
        currentConfig = config
    }

    override suspend fun saveApiKey(providerId: String, providerName: String, apiKey: String) {
        val existing = currentConfig.debridAccounts.filterNot { it.providerId == providerId }
        val updated = existing + DebridAccountConfig(
            providerId = providerId,
            providerName = providerName,
            apiKey = apiKey.trim(),
            isValidated = apiKey.isNotBlank()
        )
        currentConfig = currentConfig.copy(debridAccounts = updated)
    }

    override suspend fun addProvider(provider: StreamProviderConfig) {
        val existing = currentConfig.providers.filterNot { it.id == provider.id }
        currentConfig = currentConfig.copy(providers = existing + provider)
    }

    override suspend fun removeProvider(providerId: String) {
        currentConfig = currentConfig.copy(providers = currentConfig.providers.filterNot { it.id == providerId })
    }

    override suspend fun setProviderEnabled(providerId: String, enabled: Boolean) {
        val updated = currentConfig.providers.map {
            if (it.id == providerId) it.copy(isEnabled = enabled) else it
        }
        currentConfig = currentConfig.copy(providers = updated)
    }
}
