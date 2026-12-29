package com.cairn.meshcore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.session.RadioSessionState
import com.cairn.meshcore.ui.components.CairnCard
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography

private enum class RepeaterSubTab { OVERVIEW, SETTINGS, CLI }

private enum class CliCategory { ALL, GENERAL, GET, SET, GPS, POWER, REGIONS, NEIGHBORS }

private data class CliCatalogEntry(
    val category: CliCategory,
    val command: String,
    val descPl: String,
    val descEn: String
)

private val cliCatalog = listOf(
    CliCatalogEntry(CliCategory.GENERAL, "ver", "Wersja firmware i płyty", "Firmware & board version"),
    CliCatalogEntry(CliCategory.GENERAL, "clock", "Pokaż zegar repeatera", "Show repeater clock"),
    CliCatalogEntry(CliCategory.GENERAL, "clock sync", "Zsynchronizuj zegar z telefonem", "Sync repeater clock"),
    CliCatalogEntry(CliCategory.GENERAL, "advert", "Wyślij advert 0-hop", "Send 0-hop advert"),
    CliCatalogEntry(CliCategory.GENERAL, "advert.zerohop", "Wyślij advert bezpośredni", "Send direct advert"),
    CliCatalogEntry(CliCategory.GENERAL, "reboot", "Restart repeatera", "Reboot repeater"),
    CliCatalogEntry(CliCategory.NEIGHBORS, "neighbors", "Lista słyszanych sąsiadów (SNR/czas)", "List heard neighbors (SNR/time)"),
    CliCatalogEntry(CliCategory.NEIGHBORS, "clear stats", "Wyczyść statystyki pakietów", "Clear packet stats"),
    CliCatalogEntry(CliCategory.GET, "get name", "Pobierz nazwę repeatera", "Get repeater name"),
    CliCatalogEntry(CliCategory.GET, "get radio", "Pobierz parametry LoRa (freq,bw,sf,cr)", "Get LoRa params"),
    CliCatalogEntry(CliCategory.GET, "get txpower", "Pobierz moc TX (dBm)", "Get TX power (dBm)"),
    CliCatalogEntry(CliCategory.GET, "get repeat", "Czy przekazywanie pakietów włączone", "Get packet repeat state"),
    CliCatalogEntry(CliCategory.GET, "get allow.read.only", "Tryb tylko do odczytu (gość)", "Get read-only guest mode"),
    CliCatalogEntry(CliCategory.GET, "get advert.interval", "Interwał advertów (min)", "Advert interval (min)"),
    CliCatalogEntry(CliCategory.GET, "get flood.advert.interval", "Interwał advertów flood (h)", "Flood advert interval (h)"),
    CliCatalogEntry(CliCategory.GET, "get multi.acks", "Tryb Multi-ACK", "Multi-ACK setting"),
    CliCatalogEntry(CliCategory.GET, "get path.hash.mode", "Rozmiar hasha ścieżki (0=1B,1=2B,2=3B)", "Path hash width mode"),
    CliCatalogEntry(CliCategory.GET, "get owner.info", "Informacja o właścicielu", "Owner info"),
    CliCatalogEntry(CliCategory.GET, "get adc.multiplier", "Mnożnik ADC baterii", "Battery ADC multiplier"),
    CliCatalogEntry(CliCategory.SET, "set name {nazwa}", "Ustaw nazwę repeatera", "Set repeater name"),
    CliCatalogEntry(CliCategory.SET, "set radio {freq,bw,sf,cr}", "Ustaw parametry LoRa (wymaga reboot)", "Set LoRa params (needs reboot)"),
    CliCatalogEntry(CliCategory.SET, "set txpower {dBm}", "Ustaw moc nadawania (dBm)", "Set TX power (dBm)"),
    CliCatalogEntry(CliCategory.SET, "set repeat {on|off}", "Włącz/wyłącz przekazywanie pakietów", "Enable/disable packet repeat"),
    CliCatalogEntry(CliCategory.SET, "set allow.read.only {on|off}", "Włącz/wyłącz logowanie gościa", "Enable/disable guest read-only"),
    CliCatalogEntry(CliCategory.SET, "set advert.interval {min}", "Ustaw interwał advertów (0=wył.)", "Set advert interval (min)"),
    CliCatalogEntry(CliCategory.SET, "set flood.advert.interval {h}", "Ustaw interwał advertów flood (h)", "Set flood advert interval (h)"),
    CliCatalogEntry(CliCategory.SET, "set multi.acks {0|1}", "Włącz/wyłącz Multi-ACK", "Enable/disable Multi-ACK"),
    CliCatalogEntry(CliCategory.SET, "set path.hash.mode {0|1|2}", "Ustaw tryb hasha ścieżki (1B/2B/3B)", "Set path hash mode"),
    CliCatalogEntry(CliCategory.SET, "set owner.info {tekst}", "Ustaw opis właściciela", "Set owner info"),
    CliCatalogEntry(CliCategory.SET, "password {nowe_haslo}", "Zmień hasło admina", "Change admin password"),
    CliCatalogEntry(CliCategory.SET, "set guest.password {haslo}", "Zmień hasło gościa", "Change guest password"),
    CliCatalogEntry(CliCategory.GPS, "gps", "Status modułu GPS", "GPS status"),
    CliCatalogEntry(CliCategory.GPS, "gps {on|off}", "Włącz/wyłącz GPS", "Enable/disable GPS"),
    CliCatalogEntry(CliCategory.GPS, "gps sync", "Synchronizuj czas z GPS", "Sync clock from GPS"),
    CliCatalogEntry(CliCategory.GPS, "set lat {szer}", "Ustaw szerokość geograficzną", "Set latitude"),
    CliCatalogEntry(CliCategory.GPS, "set lon {dlug}", "Ustaw długość geograficzną", "Set longitude"),
    CliCatalogEntry(CliCategory.POWER, "get pwrmgt.support", "Obsługa zarządzania energią", "Power management support"),
    CliCatalogEntry(CliCategory.POWER, "get pwrmgt.source", "Źródło zasilania", "Power source"),
    CliCatalogEntry(CliCategory.POWER, "get pwrmgt.bootmv", "Napięcie przy starcie (mV)", "Boot voltage (mV)"),
    CliCatalogEntry(CliCategory.REGIONS, "region", "Lista regionów repeatera", "List repeater regions"),
    CliCatalogEntry(CliCategory.REGIONS, "region allowf {nazwa}", "Zezwól na flood dla regionu", "Allow flood for region"),
    CliCatalogEntry(CliCategory.REGIONS, "region denyf {nazwa}", "Zablokuj flood dla regionu", "Deny flood for region")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepeaterAdminScreen(
    contact: ContactEntity,
    session: RadioSessionState,
    isPolish: Boolean,
    onLogin: (String) -> Unit,
    onRequestStatus: () -> Unit,
    onRequestTelemetry: () -> Unit,
    onSendCli: (String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var password by remember(contact.publicKeyHex) { mutableStateOf("") }
    var subTab by remember { mutableStateOf(RepeaterSubTab.OVERVIEW) }
    var cliInput by remember { mutableStateOf("") }
    var cliSearch by remember { mutableStateOf("") }
    var cliCategory by remember { mutableStateOf(CliCategory.ALL) }
    var showRebootConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header & Auth card
        item {
            val hops = contact.outPathLen and 63
            val hashWidth = ((contact.outPathLen and 0xC0) ushr 6) + 1
            val pathStr = if (contact.outPathLen == 0xFF) "Flood" else if (hops == 0) "0-hop" else "$hops hop · ${hashWidth}B"
            CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.warn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = contact.name, style = t.titlePage, color = c.warn)
                        Text(
                            text = "${contact.prefixHex.uppercase()} · $pathStr",
                            style = t.monoData,
                            color = c.textSecondary
                        )
                    }
                    session.repeaterIsAdmin?.let { isAdmin ->
                        Surface(
                            shape = RoundedCornerShape(CairnRadii.xs),
                            color = if (isAdmin) c.ok.copy(alpha = 0.2f) else c.accentSoft,
                            border = BorderStroke(1.dp, if (isAdmin) c.ok else c.accent)
                        ) {
                            Text(
                                text = if (isAdmin) "ADMIN" else (if (isPolish) "GOŚĆ" else "GUEST"),
                                style = t.monoData.copy(fontWeight = FontWeight.Bold),
                                color = if (isAdmin) c.ok else c.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isPolish) "Hasło (admin lub puste=gość)" else "Password (admin or empty=guest)", style = t.bodySmall) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.warn,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onLogin(password) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.warn, contentColor = c.onAccent),
                        shape = RoundedCornerShape(CairnRadii.sm),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isPolish) "Zaloguj" else "Login", style = t.titleCard)
                    }
                }
            }
        }

        // Sub-tab switcher: Przegląd | Ustawienia RPT | CLI + Polecenia
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    RepeaterSubTab.OVERVIEW to (if (isPolish) "Przegląd" else "Overview"),
                    RepeaterSubTab.SETTINGS to (if (isPolish) "Ustawienia RPT" else "RPT Settings"),
                    RepeaterSubTab.CLI to (if (isPolish) "CLI + Polecenia" else "CLI + Commands")
                )
                tabs.forEach { (tab, label) ->
                    val active = subTab == tab
                    Surface(
                        shape = RoundedCornerShape(CairnRadii.sm),
                        color = if (active) c.warn.copy(alpha = 0.22f) else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (active) c.warn else c.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(CairnRadii.sm))
                            .clickable { subTab = tab }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = t.labelCaps,
                                color = if (active) c.warn else c.textSecondary
                            )
                        }
                    }
                }
            }
        }

        when (subTab) {
            RepeaterSubTab.OVERVIEW -> {
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionPill(if (isPolish) "Status" else "Status", c.accent) { onRequestStatus() }
                        QuickActionPill(if (isPolish) "Telemetria" else "Telemetry", c.tabNodes) { onRequestTelemetry() }
                        QuickActionPill(if (isPolish) "Sąsiedzi" else "Neighbors", c.ok) { onSendCli("neighbors") }
                        QuickActionPill("Advert", c.tabChats) { onSendCli("advert") }
                        QuickActionPill(if (isPolish) "Sync zegara" else "Clock sync", c.accent) { onSendCli("clock sync") }
                        QuickActionPill(if (isPolish) "Wersja" else "Version", c.textPrimary) { onSendCli("ver") }
                        QuickActionPill("Reboot", c.danger) { showRebootConfirm = true }
                    }
                }

                session.repeaterStatus?.let { st ->
                    item {
                        CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.accent) {
                            Text(text = if (isPolish) "STATUS REPEATERA" else "REPEATER STATUS", style = t.labelCaps, color = c.accent)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Bateria: ${st.batteryMv} mV · Uptime: ${st.uptimeSec / 60} min · Noise: ${st.noiseFloorDbm} dBm",
                                style = t.monoData,
                                color = c.textPrimary
                            )
                            Text(
                                text = "Last RSSI: ${st.lastRssiDbm} dBm · Last SNR: ${"%.2f".format(st.lastSnrDb)} dB · Queue: ${st.txQueueLen}",
                                style = t.monoData,
                                color = c.textSecondary
                            )
                            Text(
                                text = "RX: ${st.nbRecv} · TX: ${st.nbSent} · Flood TX/RX: ${st.sentFlood}/${st.recvFlood} · Direct TX/RX: ${st.sentDirect}/${st.recvDirect}",
                                style = t.monoData,
                                color = c.textSecondary
                            )
                        }
                    }
                }

                if (session.repeaterTelemetry.isNotEmpty()) {
                    item {
                        CairnCard(modifier = Modifier.fillMaxWidth(), accentOverride = c.ok) {
                            Text(text = if (isPolish) "TELEMETRIA (CayenneLPP)" else "TELEMETRY (CayenneLPP)", style = t.labelCaps, color = c.ok)
                            Spacer(Modifier.height(6.dp))
                            session.repeaterTelemetry.forEach { r ->
                                Text(
                                    text = "ch${r.channel} ${r.label}: ${r.valueText}".trim(),
                                    style = t.monoData,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }

                val latestReplies = session.repeaterCliHistory.filter { it.first == "<" }.takeLast(4)
                if (latestReplies.isNotEmpty()) {
                    item {
                        CairnCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isPolish) "OSTATNIE ODPOWIEDZI RPT" else "RECENT RPT REPLIES",
                                style = t.labelCaps,
                                color = c.warn
                            )
                            Spacer(Modifier.height(6.dp))
                            latestReplies.forEach { (_, text) ->
                                Text(text = text, style = t.monoData, color = c.textPrimary)
                            }
                        }
                    }
                }
            }

            RepeaterSubTab.SETTINGS -> {
                item {
                    RepeaterSettingFieldCard(
                        title = if (isPolish) "Podstawowe" else "Basic",
                        settings = listOf(
                            RepeaterFieldSpec("name", if (isPolish) "Nazwa węzła" else "Node name"),
                            RepeaterFieldSpec("owner.info", if (isPolish) "Informacja właściciela" else "Owner info"),
                            RepeaterFieldSpec("repeat", if (isPolish) "Przekazywanie pakietów (on/off)" else "Packet repeat (on/off)"),
                            RepeaterFieldSpec("allow.read.only", if (isPolish) "Tryb tylko do odczytu (on/off)" else "Read-only guest mode (on/off)")
                        ),
                        cache = session.repeaterSettingsCache,
                        isPolish = isPolish,
                        onGet = { key -> onSendCli("get $key") },
                        onSet = { key, value -> onSendCli("set $key $value") }
                    )
                }
                item {
                    RepeaterSettingFieldCard(
                        title = if (isPolish) "Radio LoRa" else "LoRa Radio",
                        settings = listOf(
                            RepeaterFieldSpec("radio", if (isPolish) "Radio (freq,bw,sf,cr)" else "Radio (freq,bw,sf,cr)"),
                            RepeaterFieldSpec("txpower", if (isPolish) "Moc TX (dBm)" else "TX power (dBm)"),
                            RepeaterFieldSpec("multi.acks", if (isPolish) "Multi-ACK (0/1)" else "Multi-ACK (0/1)"),
                            RepeaterFieldSpec("path.hash.mode", if (isPolish) "Tryb hasha ścieżki (0=1B,1=2B,2=3B)" else "Path hash mode (0=1B,1=2B,2=3B)")
                        ),
                        cache = session.repeaterSettingsCache,
                        isPolish = isPolish,
                        onGet = { key -> onSendCli("get $key") },
                        onSet = { key, value -> onSendCli("set $key $value") }
                    )
                }
                item {
                    RepeaterSettingFieldCard(
                        title = if (isPolish) "Lokalizacja i Adverty" else "Location & Adverts",
                        settings = listOf(
                            RepeaterFieldSpec("lat", if (isPolish) "Szerokość geo. (lat)" else "Latitude"),
                            RepeaterFieldSpec("lon", if (isPolish) "Długość geo. (lon)" else "Longitude"),
                            RepeaterFieldSpec("advert.interval", if (isPolish) "Interwał advertów (min)" else "Advert interval (min)"),
                            RepeaterFieldSpec("flood.advert.interval", if (isPolish) "Interwał flood advertów (h)" else "Flood advert interval (h)")
                        ),
                        cache = session.repeaterSettingsCache,
                        isPolish = isPolish,
                        onGet = { key -> onSendCli("get $key") },
                        onSet = { key, value -> onSendCli("set $key $value") }
                    )
                }
                item {
                    RepeaterPasswordCard(
                        isPolish = isPolish,
                        onSetAdminPassword = { newPwd -> onSendCli("password $newPwd") },
                        onSetGuestPassword = { newPwd -> onSendCli("set guest.password $newPwd") }
                    )
                }
            }

            RepeaterSubTab.CLI -> {
                item {
                    CairnCard(modifier = Modifier.fillMaxWidth()) {
                        Text(text = if (isPolish) "TERMINAL CLI" else "CLI TERMINAL", style = t.labelCaps, color = c.warn)
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (session.repeaterCliHistory.isEmpty()) {
                                Text(
                                    text = if (isPolish) "Brak historii komend — wybierz z katalogu poniżej lub wpisz własną." else "No CLI history yet.",
                                    style = t.bodySmall,
                                    color = c.textDim
                                )
                            } else {
                                session.repeaterCliHistory.forEach { (dir, msg) ->
                                    val color = when (dir) {
                                        ">" -> c.accent
                                        "!" -> c.danger
                                        else -> c.textPrimary
                                    }
                                    Text(text = "$dir $msg", style = t.monoData, color = color)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = cliInput,
                                onValueChange = { cliInput = it },
                                placeholder = { Text("np. get name", style = t.bodySmall, color = c.textSecondary) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = c.accent,
                                    unfocusedBorderColor = c.border,
                                    focusedTextColor = c.textPrimary,
                                    unfocusedTextColor = c.textPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onSendCli(cliInput)
                                    cliInput = ""
                                },
                                enabled = cliInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                                shape = RoundedCornerShape(CairnRadii.sm),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (isPolish) "Wyślij" else "Send", style = t.titleCard)
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isPolish) "KATALOG GOTOWYCH POLECEŃ" else "COMMAND CATALOG",
                            style = t.labelCaps,
                            color = c.accent
                        )
                        OutlinedTextField(
                            value = cliSearch,
                            onValueChange = { cliSearch = it },
                            placeholder = { Text(if (isPolish) "Szukaj polecenia..." else "Search command...", style = t.bodySmall, color = c.textSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.border,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val cats = listOf(
                                CliCategory.ALL to (if (isPolish) "Wszystkie" else "All"),
                                CliCategory.GENERAL to (if (isPolish) "Ogólne" else "General"),
                                CliCategory.GET to "get",
                                CliCategory.SET to "set",
                                CliCategory.NEIGHBORS to (if (isPolish) "Sąsiedzi" else "Neighbors"),
                                CliCategory.GPS to "GPS",
                                CliCategory.POWER to (if (isPolish) "Zasilanie" else "Power"),
                                CliCategory.REGIONS to (if (isPolish) "Regiony" else "Regions")
                            )
                            cats.forEach { (cat, label) ->
                                val active = cliCategory == cat
                                Surface(
                                    shape = RoundedCornerShape(CairnRadii.sm),
                                    color = if (active) c.accentSoft else c.surfaceAlt,
                                    border = BorderStroke(1.dp, if (active) c.accent else c.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CairnRadii.sm))
                                        .clickable { cliCategory = cat }
                                ) {
                                    Text(
                                        text = label,
                                        style = t.monoData,
                                        color = if (active) c.accent else c.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val q = cliSearch.trim()
                val matchingCmds = cliCatalog.filter { entry ->
                    (cliCategory == CliCategory.ALL || entry.category == cliCategory) &&
                        (q.isEmpty() || entry.command.contains(q, ignoreCase = true) ||
                            entry.descPl.contains(q, ignoreCase = true) ||
                            entry.descEn.contains(q, ignoreCase = true))
                }
                items(matchingCmds, key = { it.command }) { entry ->
                    CairnCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { cliInput = entry.command }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = entry.command, style = t.monoData.copy(fontWeight = FontWeight.Bold), color = c.accent)
                                Text(
                                    text = if (isPolish) entry.descPl else entry.descEn,
                                    style = t.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                            Text(
                                text = if (isPolish) "Wstaw ›" else "Insert ›",
                                style = t.monoData,
                                color = c.warn
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            containerColor = c.surface,
            title = { Text(if (isPolish) "Restart repeatera?" else "Reboot repeater?", style = t.titleCard, color = c.danger) },
            text = { Text(if (isPolish) "Repeater zrestartuje się i rozłączy sesję na kilka sekund." else "Repeater will reboot for a few seconds.", style = t.bodySmall, color = c.textPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootConfirm = false
                        onSendCli("reboot")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = androidx.compose.ui.graphics.Color.White)
                ) {
                    Text("Reboot")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRebootConfirm = false }) {
                    Text(if (isPolish) "Anuluj" else "Cancel", color = c.textSecondary)
                }
            }
        )
    }
}

private data class RepeaterFieldSpec(
    val key: String,
    val label: String
)

@Composable
private fun QuickActionPill(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    Surface(
        shape = RoundedCornerShape(CairnRadii.sm),
        color = c.surfaceAlt,
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f)),
        modifier = Modifier
            .clip(RoundedCornerShape(CairnRadii.sm))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = t.monoData.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun RepeaterSettingFieldCard(
    title: String,
    settings: List<RepeaterFieldSpec>,
    cache: Map<String, String>,
    isPolish: Boolean,
    onGet: (String) -> Unit,
    onSet: (String, String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    CairnCard(modifier = Modifier.fillMaxWidth()) {
        Text(text = title.uppercase(), style = t.labelCaps, color = c.warn)
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            settings.forEach { spec ->
                var draft by remember(spec.key) { mutableStateOf(cache[spec.key] ?: "") }
                val cachedValue = cache[spec.key]
                LaunchedEffect(cachedValue) {
                    if (cachedValue != null) draft = cachedValue
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = spec.label, style = t.bodySmall, color = c.textPrimary)
                        Text(
                            text = if (isPolish) "Pobierz" else "Get",
                            style = t.monoData,
                            color = c.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(CairnRadii.xs))
                                .clickable { onGet(spec.key) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text(spec.key, style = t.monoData, color = c.textDim) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.border,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSet(spec.key, draft.trim()) },
                            enabled = draft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                            shape = RoundedCornerShape(CairnRadii.sm),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (isPolish) "Zapisz" else "Set", style = t.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepeaterPasswordCard(
    isPolish: Boolean,
    onSetAdminPassword: (String) -> Unit,
    onSetGuestPassword: (String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var adminPwd by remember { mutableStateOf("") }
    var guestPwd by remember { mutableStateOf("") }
    CairnCard(modifier = Modifier.fillMaxWidth()) {
        Text(text = if (isPolish) "HASŁA DOSTĘPU" else "ACCESS PASSWORDS", style = t.labelCaps, color = c.danger)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = adminPwd,
                onValueChange = { adminPwd = it },
                label = { Text(if (isPolish) "Nowe hasło admina" else "New admin password", style = t.bodySmall) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.danger,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    onSetAdminPassword(adminPwd)
                    adminPwd = ""
                },
                enabled = adminPwd.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = androidx.compose.ui.graphics.Color.White),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isPolish) "Zmień" else "Set", style = t.bodySmall.copy(fontWeight = FontWeight.Bold))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = guestPwd,
                onValueChange = { guestPwd = it },
                label = { Text(if (isPolish) "Hasło gościa" else "Guest password", style = t.bodySmall) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.warn,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    onSetGuestPassword(guestPwd)
                    guestPwd = ""
                },
                enabled = guestPwd.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.warn, contentColor = c.onAccent),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isPolish) "Zmień" else "Set", style = t.bodySmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
