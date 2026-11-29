package no.aura.plugins.aurastreams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Fargepalett for AuraStreams tilpasset mørk nordisk TV-estetikk.
 */
object AuraStreamsTheme {
    val CanvasBackground = Color(0xFF0B0D12)
    val CardBackground = Color(0xFF161B22)
    val AccentOrange = Color(0xFFFF7A00)
    val ConnectedGreen = Color(0xFF22C55E)
    val PillInactive = Color(0xFF2B2D2F)
    val TextPrimary = Color(0xFFEEF3F5)
    val TextSecondary = Color(0xFF8A9BA1)
    val BorderSubtle = Color(0xFF262D38)
}

/**
 * D-pad-vennlig innstillingsskjerm for AuraStreams på Android TV / Google TV.
 */
@Composable
fun AuraStreamsSettingsScreen(
    storage: AuraStreamsStorage,
    repository: AuraStreamsRepository,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(AuraStreamsConfig()) }
    var isLoading by remember { mutableStateOf(true) }

    // Tilstand for innlegging av ny Debrid-nøkkel
    var inputApiKey by remember { mutableStateOf("") }
    var isEditingKey by remember { mutableStateOf(false) }
    var validationStatus by remember { mutableStateOf<String?>(null) }
    var isCheckingKey by remember { mutableStateOf(false) }

    // Tilstand for ny leverandør-URL
    var inputProviderName by remember { mutableStateOf("") }
    var inputProviderUrl by remember { mutableStateOf("") }
    var isAddingProvider by remember { mutableStateOf(false) }

    // Tilstand for hurtigtest
    var testStatus by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    // Last konfigurasjon ved oppstart
    LaunchedEffect(Unit) {
        config = storage.loadConfig()
        isLoading = false
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AuraStreamsTheme.CanvasBackground)
            .padding(horizontal = 48.dp, vertical = 32.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "AuraStreams",
                        color = AuraStreamsTheme.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .background(AuraStreamsTheme.AccentOrange, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "PLUGIN",
                            color = Color(0xFF0D1518),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "Modulær strømmeløser, debrid-akselerator og bildeoptimalisering for film og serier",
                    color = AuraStreamsTheme.TextSecondary,
                    fontSize = 14.sp
                )
            }

            TvButton(
                text = "Tilbake",
                onClick = onBack,
                modifier = Modifier.width(120.dp)
            )
        }

        HorizontalDivider(color = AuraStreamsTheme.BorderSubtle, thickness = 1.dp)

        // SEKSJON 1: DEBRID API-NØKLER
        SectionCard(title = "Debrid-sky & Autentisering", subtitle = "Akselererer strømmer direkte fra usensurerte høyhastighets buffere.") {
            val currentAccount = config.debridAccounts.firstOrNull()

            if (currentAccount != null && currentAccount.apiKey.isNotBlank() && !isEditingKey) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(AuraStreamsTheme.ConnectedGreen, CircleShape)
                            )
                            Text(
                                text = "Aktiv API-nøkkel: ${currentAccount.maskedApiKey}",
                                color = AuraStreamsTheme.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = if (currentAccount.isValidated) "Tilkoblet og bekreftet aktiv." else "Lagret lokalt (ikke verifisert).",
                            color = AuraStreamsTheme.TextSecondary,
                            fontSize = 13.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvButton(
                            text = if (isCheckingKey) "Verifiserer …" else "Valider",
                            onClick = {
                                scope.launch {
                                    isCheckingKey = true
                                    val res = repository.validateConfig(mapOf("debrid_api_key" to currentAccount.apiKey))
                                    validationStatus = if (res.isValid) "Tilkobling godkjent!" else "Feil: ${res.message}"
                                    isCheckingKey = false
                                }
                            }
                        )
                        TvButton(
                            text = "Endre",
                            onClick = {
                                inputApiKey = currentAccount.apiKey
                                isEditingKey = true
                            }
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Legg inn din Debrid API-nøkkel (f.eks. fra din personlige konto):",
                        color = AuraStreamsTheme.TextSecondary,
                        fontSize = 14.sp
                    )

                    TvInputField(
                        value = inputApiKey,
                        onValueChange = { inputApiKey = it },
                        placeholder = "Lim inn API-nøkkel her …"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvButton(
                            text = "Lagre nøkkel",
                            isPrimary = true,
                            onClick = {
                                if (inputApiKey.isNotBlank()) {
                                    scope.launch {
                                        storage.saveApiKey("debrid_main", "Debrid", inputApiKey.trim())
                                        config = storage.loadConfig()
                                        isEditingKey = false
                                        validationStatus = "Nøkkel lagret trygt."
                                    }
                                }
                            }
                        )
                        if (isEditingKey) {
                            TvButton(
                                text = "Avbryt",
                                onClick = { isEditingKey = false }
                            )
                        }
                    }
                }
            }

            validationStatus?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = it, color = AuraStreamsTheme.AccentOrange, fontSize = 13.sp)
            }
        }

        // SEKSJON 2: FIL-LEVERANDØRER (SCRAPERS & INDEKSØRER)
        SectionCard(
            title = "Strømmeleverandører (URL-er)",
            subtitle = "Kildeløsere som forespørres parallelt med 7 sekunders tidsavbrudd."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (config.providers.isEmpty()) {
                    Text(
                        text = "Ingen egendefinerte leverandører lagt til enda.",
                        color = AuraStreamsTheme.TextSecondary,
                        fontSize = 14.sp
                    )
                } else {
                    config.providers.forEach { provider ->
                        ProviderItemRow(
                            provider = provider,
                            onToggle = { enabled ->
                                scope.launch {
                                    storage.setProviderEnabled(provider.id, enabled)
                                    config = storage.loadConfig()
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    storage.removeProvider(provider.id)
                                    config = storage.loadConfig()
                                }
                            }
                        )
                    }
                }

                if (!isAddingProvider) {
                    TvButton(
                        text = "+ Legg til leverandør-URL",
                        onClick = { isAddingProvider = true }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F141C), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Ny leverandør:", color = AuraStreamsTheme.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)

                        TvInputField(
                            value = inputProviderName,
                            onValueChange = { inputProviderName = it },
                            placeholder = "Navn (f.eks. MinKilde)"
                        )

                        TvInputField(
                            value = inputProviderUrl,
                            onValueChange = { inputProviderUrl = it },
                            placeholder = "https://eksempel.com/manifest.json"
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvButton(
                                text = "Lagre kilde",
                                isPrimary = true,
                                onClick = {
                                    if (inputProviderUrl.isNotBlank()) {
                                        val name = inputProviderName.ifBlank { "Leverandør ${config.providers.size + 1}" }
                                        val newP = StreamProviderConfig(
                                            id = "p_${System.currentTimeMillis()}",
                                            name = name,
                                            url = inputProviderUrl.trim(),
                                            isEnabled = true
                                        )
                                        scope.launch {
                                            storage.addProvider(newP)
                                            config = storage.loadConfig()
                                            inputProviderName = ""
                                            inputProviderUrl = ""
                                            isAddingProvider = false
                                        }
                                    }
                                }
                            )
                            TvButton(
                                text = "Avbryt",
                                onClick = { isAddingProvider = false }
                            )
                        }
                    }
                }
            }
        }

        // SEKSJON 3: SORTERING & BILDEINNSTILLINGER
        SectionCard(
            title = "Sortering og TV-bildeoptimering",
            subtitle = "Styr hvordan kilder prioriteres og tilpasses din skjerm."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Toggle: Cached først
                SettingToggleRow(
                    title = "Prioriter bufret innhold (Cached først)",
                    description = "Plasserer ferdig lastede ⚡ debrid-strømmer øverst for umiddelbar start uten ventetid.",
                    checked = config.cachedFirst,
                    onCheckedChange = { checked ->
                        scope.launch {
                            val updated = config.copy(cachedFirst = checked)
                            storage.saveConfig(updated)
                            config = updated
                        }
                    }
                )

                HorizontalDivider(color = AuraStreamsTheme.BorderSubtle, thickness = 0.5.dp)

                // Toggle: Samsung TV fargetilpasning (Dolby Vision grå letterbox fiks)
                SettingToggleRow(
                    title = "Samsung TV fargetilpasning (Prioriter HDR10 fremfor DV profil 5)",
                    description = "Forhindrer grått slør og grå letterbox-striper på TV-er som ikke har Dolby Vision-støtte.",
                    checked = config.preferHdr10OnSamsung,
                    onCheckedChange = { checked ->
                        scope.launch {
                            val updated = config.copy(preferHdr10OnSamsung = checked)
                            storage.saveConfig(updated)
                            config = updated
                        }
                    }
                )

                HorizontalDivider(color = AuraStreamsTheme.BorderSubtle, thickness = 0.5.dp)

                // Oppløsningsvelger
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Foretrukket standardoppløsning:",
                        color = AuraStreamsTheme.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ResolutionPill(
                            label = "4K UHD (2160p)",
                            isSelected = config.preferredResolution == StreamResolution.R2160P,
                            onClick = {
                                scope.launch {
                                    val updated = config.copy(preferredResolution = StreamResolution.R2160P)
                                    storage.saveConfig(updated)
                                    config = updated
                                }
                            }
                        )
                        ResolutionPill(
                            label = "1080p Full HD",
                            isSelected = config.preferredResolution == StreamResolution.R1080P,
                            onClick = {
                                scope.launch {
                                    val updated = config.copy(preferredResolution = StreamResolution.R1080P)
                                    storage.saveConfig(updated)
                                    config = updated
                                }
                            }
                        )
                        ResolutionPill(
                            label = "720p HD",
                            isSelected = config.preferredResolution == StreamResolution.R720P,
                            onClick = {
                                scope.launch {
                                    val updated = config.copy(preferredResolution = StreamResolution.R720P)
                                    storage.saveConfig(updated)
                                    config = updated
                                }
                            }
                        )
                    }
                }
            }
        }

        // SEKSJON 4: HURTIGTEST / DIAGNOSTIKK
        SectionCard(title = "Diagnostikk & Kildetesting", subtitle = "Verifiser at dine kilder svarer innen 7-sekunders grensen.") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isTesting) "Kjører testsøk …" else "Kjør et kontrollsøk mot dine aktive leverandører.",
                        color = AuraStreamsTheme.TextPrimary,
                        fontSize = 14.sp
                    )
                    testStatus?.let {
                        Text(text = it, color = AuraStreamsTheme.TextSecondary, fontSize = 13.sp)
                    }
                }

                TvButton(
                    text = if (isTesting) "Tester …" else "Test oppslag nå",
                    isPrimary = true,
                    onClick = {
                        scope.launch {
                            isTesting = true
                            val start = System.currentTimeMillis()
                            val testReq = StreamRequest(
                                type = StreamRequestType.MOVIE,
                                imdbId = "tt0111161", // The Shawshank Redemption som standard referansetest
                                title = "The Shawshank Redemption",
                                year = 1994
                            )
                            val res = repository.resolveStreams(testReq)
                            val duration = System.currentTimeMillis() - start
                            res.onSuccess { list ->
                                testStatus = "${list.size} kilder funnet på ${duration}ms (${list.count { it.isCached }} cached)."
                            }.onFailure { err ->
                                testStatus = "Feil under søk: ${err.message}"
                            }
                            isTesting = false
                        }
                    }
                )
            }
        }
    }
}

// ============================================================================
// TV UI ELEMENTER & HJELPEKOMPONENTER
// ============================================================================

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AuraStreamsTheme.CardBackground, shape)
            .border(1.dp, AuraStreamsTheme.BorderSubtle, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = AuraStreamsTheme.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            subtitle?.let {
                Text(
                    text = it,
                    color = AuraStreamsTheme.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        content()
    }
}

@Composable
private fun ProviderItemRow(
    provider: StreamProviderConfig,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF0F141C))
            .border(2.dp, if (isFocused) AuraStreamsTheme.AccentOrange else Color.Transparent, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = provider.name, color = AuraStreamsTheme.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(text = provider.url, color = AuraStreamsTheme.TextSecondary, fontSize = 12.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(
                checked = provider.isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AuraStreamsTheme.AccentOrange,
                    uncheckedThumbColor = Color.LightGray,
                    uncheckedTrackColor = AuraStreamsTheme.PillInactive
                )
            )

            TvButton(
                text = "Fjern",
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, if (isFocused) AuraStreamsTheme.AccentOrange else Color.Transparent, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, color = AuraStreamsTheme.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = description, color = AuraStreamsTheme.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AuraStreamsTheme.AccentOrange,
                uncheckedThumbColor = Color.LightGray,
                uncheckedTrackColor = AuraStreamsTheme.PillInactive
            )
        )
    }
}

@Composable
private fun ResolutionPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    val bgColor = when {
        isSelected -> AuraStreamsTheme.AccentOrange
        else -> AuraStreamsTheme.PillInactive
    }
    val textColor = when {
        isSelected -> Color(0xFF0D1518)
        else -> AuraStreamsTheme.TextPrimary
    }

    Box(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(2.dp, if (isFocused) Color.White else Color.Transparent, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)

    val bgColor = when {
        isPrimary -> AuraStreamsTheme.AccentOrange
        else -> AuraStreamsTheme.PillInactive
    }
    val textColor = when {
        isPrimary -> Color(0xFF0D1518)
        else -> AuraStreamsTheme.TextPrimary
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(2.dp, if (isFocused) Color.White else Color.Transparent, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TvInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF0F141C))
            .border(2.dp, if (isFocused) AuraStreamsTheme.AccentOrange else AuraStreamsTheme.BorderSubtle, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = Color.Gray, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = AuraStreamsTheme.TextPrimary, fontSize = 14.sp),
            cursorBrush = SolidColor(AuraStreamsTheme.AccentOrange),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
