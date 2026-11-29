# AuraStreams Plugin for AuraBox

Modulær JSON/API-plugin for **AuraBox** (Kotlin / Jetpack Compose for TV) som håndterer flerkildeinnhenting, Debrid-akselerasjon, og avansert fargetilpasning for TV-skjermer.

---

## 🌟 Arkitektur & Struktur

Pluginen er bygget fullstendig nøytralt og generisk, uten hardkodede tredjeparts-URL-er, faste nøkler eller proprietære API-kall:

```
AuraStreams/
├── manifest.json                               # Standard plugin-manifest for AuraStore/AuraBox
├── README.md
└── src/main/kotlin/no/aura/plugins/aurastreams/
    ├── AuraStreamPluginContract.kt            # Datamodeller & grensesnitt (PluginManifest, ConfigField, StreamRequest, StreamSource)
    ├── AuraStreamsParser.kt                   # Robust parser (Stremio/JSON, regex for oppløsning, HDR, codecs, bytes, cached)
    ├── AuraStreamsJson.kt                     # Frittstående JSON-parser med org.json og fallback
    ├── AuraStreamsSettings.kt                 # Lokal konfigurasjon og sikker lagring av nøkler
    ├── AuraStreamsRepository.kt               # Parallell kildeløser med 7 sekunders timeout og sortering
    └── AuraStreamsSettingsScreen.kt           # TV-innstillingsskjerm i mørk nordisk stil (#0B0D12, #161B22, #FF7A00)
```

---

## 🎯 Hovedfunksjoner

### 1. Ren plugin-kontrakt (`AuraStreamPluginContract`)
- **`PluginManifest`**: Deklarerer id, versjon, kapabiliteter, endepunkter og et dynamisk `configSchema`.
- **`ConfigField`**: Lar AuraBox automatisk generere D-pad-vennlige innstillingsfelter (`TEXT`, `PASSWORD`, `API_KEY`, `TOGGLE`, `SINGLE_SELECT`, `MULTI_SELECT`).
- **`StreamRequest`**: Typet forespørsel for film (`MOVIE`) eller serier (`SERIES`) med IMDb ID, TMDb ID, sesong og episode.
- **`StreamSource`**: Standardisert strømmekilde med URL, headere, tittel, oppløsning (`2160p`, `1080p`, etc.), HDR-type (`DOLBY_VISION`, `HDR10+`, `HDR10`, `HLG`, `SDR`), lydkodek, filstørrelse i bytes, cached-status (`isCached`), leverandør og antall seedere.

### 2. Parallell innhenting med 7-sekunders tidsavbrudd (`AuraStreamsRepository`)
- Henter fra alle aktive leverandører i parallell ved hjelp av `async(Dispatchers.IO)`.
- Strengt håndhevet tidsavbrudd på **7 sekunder** (`withTimeoutOrNull(7_000L)`).
- Resultatene hashes og dedupliseres automatisk på URL.
- Tilbyr adapter-metoden `StreamSource.toAuraBoxItem()` for sømløs integrasjon i AuraBox sin kildevelger.

### 3. TV-tilpasset fargesortering (Samsung TV / Dolby Vision Fix)
- På skjermer som ikke har maskinvaredekoder for Dolby Vision (f.eks. Samsung TV), vil rå Dolby Vision profil 5-strømmer uten HDR10 fallback ofte føre til et hevet sortnivå med grått slør og grå letterbox-striper.
- Ved å aktivere `preferHdr10OnSamsung` i innstillingene, prioriterer AuraStreams automatisk rene HDR10- eller SDR-kilder fremfor rå DV, slik at TV-en opprettholder dypt, ekte sortnivå.

### 4. D-pad TV Innstillingsskjerm (`AuraStreamsSettingsScreen`)
- **Design:** Mørk nordisk palett tilpasset storskjerm:
  - Bakgrunn (Canvas): `#0B0D12`
  - Paneler og kort: `#161B22`
  - Fokusmarkør og aksent: `#FF7A00`
  - Tilkoblet/Aktiv status: `#22C55E`
  - Primærtekst: `#EEF3F5`
  - Sekundærtekst: `#8A9BA1`
- **Funksjonalitet:**
  - Legge til, maskere og validere Debrid API-nøkler med live status-chip.
  - Legge til, aktivere/deaktivere og slette egendefinerte leverandør-URL-er.
  - Bytte sorteringsrekkefølge: "Bufret (Cached) først" og standard oppløsning.
  - "Test oppslag nå"-knapp for direkte testing med responstid i millisekunder.

---

## 🚀 Integrasjon i AuraBox

Eksempel på oppslag fra AuraBox:

```kotlin
val repository = AuraStreamsRepository(storage)

val request = StreamRequest(
    type = StreamRequestType.MOVIE,
    imdbId = "tt0111161",
    title = "The Shawshank Redemption",
    year = 1994
)

val result = repository.resolveStreams(request)
result.onSuccess { sources ->
    // Konverter til AuraBox kilde-elementer
    val uiItems = sources.map { it.toAuraBoxItem() }
    // Vis i kildevelgeren
}
```
