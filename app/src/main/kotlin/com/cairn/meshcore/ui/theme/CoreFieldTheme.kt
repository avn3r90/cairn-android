package com.cairn.meshcore.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairn.meshcore.R

enum class HomeLayoutStyle(
    val id: String,
    val displayNamePl: String,
    val displayNameEn: String,
    val descPl: String,
    val descEn: String
) {
    HUD(
        id = "hud",
        displayNamePl = "Tactical Field HUD",
        displayNameEn = "Tactical Field HUD",
        descPl = "Karta radia + 3 pigułki + Wzmianki + szeroki log",
        descEn = "Hero radio card + 3 pills + Mentions + wide feed"
    ),
    BENTO(
        id = "bento",
        displayNamePl = "Bento Command Deck",
        displayNameEn = "Bento Command Deck",
        descPl = "Asymetryczny układ Bento z pierścieniem węzłów i zakładkami",
        descEn = "Asymmetric Bento grid with node gauge & feed tabs"
    ),
    FEED(
        id = "feed",
        displayNamePl = "Telemetry Feed First",
        displayNameEn = "Telemetry Feed First",
        descPl = "Kompaktowy pasek statusu i dominujący strumień sieci",
        descEn = "Compact status chips & dominant live mesh feed"
    );

    companion object {
        fun fromId(id: String): HomeLayoutStyle = entries.firstOrNull { it.id == id } ?: HUD
    }
}

enum class CairnThemeId(val id: String, val displayName: String, val subtitleEn: String, val subtitlePl: String) {
    COREFIELD_OBSIDIAN("corefield_obsidian", "CoreField Obsidian", "Tactical HUD", "Taktyczny HUD"),
    COREFIELD_BENTO("corefield_bento", "CoreField Bento", "Slate & Amber", "Grafit i bursztyn"),
    COREFIELD_COCKPIT("corefield_cockpit", "CoreField Cockpit", "High-contrast", "Wysoki kontrast"),
    DARK("dark", "Dark", "Standard", "Standardowy"),
    NEON("neon", "Neon", "Glowing", "Neonowy"),
    LIGHT("light", "Light", "On white", "Jasny"),
    SUNLIGHT("sunlight", "Sunlight", "Outdoors", "W pełnym słońcu"),
    OCEAN("ocean", "Ocean", "Deep blue", "Głęboki błękit"),
    CARTOON("cartoon", "Cartoon", "Bold lines", "Wyraziste linie"),
    RED_RADAR("red_radar", "Red Radar", "Red scope", "Czerwony radar"),
    GREEN_RADAR("green_radar", "Green Radar", "Phosphor", "Zielony fosfor"),
    NIGHT("night", "Night", "Dim reds", "Nocny (czerwony)");

    companion object {
        fun fromId(id: String): CairnThemeId = entries.firstOrNull { it.id == id } ?: DARK
    }
}

@Immutable
data class CairnColors(
    val themeId: CairnThemeId,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val borderWidth: Dp,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDim: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val tabHome: Color,
    val tabChats: Color,
    val tabNodes: Color,
    val tabRadio: Color,
    val tabMap: Color,
    val tabSettings: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val magenta: Color,
    val navBarBg: Color
)

object CairnPalettes {
    fun forId(id: CairnThemeId): CairnColors = when (id) {
        CairnThemeId.COREFIELD_OBSIDIAN -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF0B1018),
            surface = Color(0xFF131B26),
            surfaceAlt = Color(0xFF192332),
            border = Color(0xFF263448),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            textDim = Color(0xFF64748B),
            accent = Color(0xFF38BDF8),
            accentSoft = Color(0xFF0E344D),
            onAccent = Color(0xFF041724),
            tabHome = Color(0xFF38BDF8),
            tabChats = Color(0xFF3B82F6),
            tabNodes = Color(0xFFA78BFA),
            tabRadio = Color(0xFFF59E0B),
            tabMap = Color(0xFF22C55E),
            tabSettings = Color(0xFF94A3B8),
            ok = Color(0xFF22C55E),
            warn = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            magenta = Color(0xFFF472B6),
            navBarBg = Color(0xFF080C13)
        )
        CairnThemeId.COREFIELD_BENTO -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF0E1116),
            surface = Color(0xFF161B22),
            surfaceAlt = Color(0xFF1F2630),
            border = Color(0xFF2D3643),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFF3F4F6),
            textSecondary = Color(0xFF9CA3AF),
            textDim = Color(0xFF6B7280),
            accent = Color(0xFF06B6D4),
            accentSoft = Color(0xFF0D3842),
            onAccent = Color(0xFF04181D),
            tabHome = Color(0xFF06B6D4),
            tabChats = Color(0xFF38BDF8),
            tabNodes = Color(0xFF34D399),
            tabRadio = Color(0xFFF59E0B),
            tabMap = Color(0xFF22C55E),
            tabSettings = Color(0xFF9CA3AF),
            ok = Color(0xFF22C55E),
            warn = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            magenta = Color(0xFFEC4899),
            navBarBg = Color(0xFF0A0D12)
        )
        CairnThemeId.COREFIELD_COCKPIT -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF090D12),
            surface = Color(0xFF11161E),
            surfaceAlt = Color(0xFF18202B),
            border = Color(0xFF253040),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            textDim = Color(0xFF64748B),
            accent = Color(0xFF38BDF8),
            accentSoft = Color(0xFF0C2E47),
            onAccent = Color(0xFF04131E),
            tabHome = Color(0xFF38BDF8),
            tabChats = Color(0xFF60A5FA),
            tabNodes = Color(0xFFC084FC),
            tabRadio = Color(0xFFFBBF24),
            tabMap = Color(0xFF10B981),
            tabSettings = Color(0xFF94A3B8),
            ok = Color(0xFF10B981),
            warn = Color(0xFFFBBF24),
            danger = Color(0xFFF87171),
            magenta = Color(0xFFF472B6),
            navBarBg = Color(0xFF06090D)
        )
        CairnThemeId.DARK -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF000000),
            surface = Color(0xFF101010),
            surfaceAlt = Color(0xFF181C20),
            border = Color(0xFF393839),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFF6F2F6),
            textSecondary = Color(0xFF9C999C),
            textDim = Color(0xFF6B696B),
            accent = Color(0xFF00F3DE),
            accentSoft = Color(0xFF004139),
            onAccent = Color(0xFF00201C),
            tabHome = Color(0xFF00F3DE),
            tabChats = Color(0xFF2F8FFF),
            tabNodes = Color(0xFFB87CFF),
            tabRadio = Color(0xFFFFB340),
            tabMap = Color(0xFF34D399),
            tabSettings = Color(0xFF9AA2AD),
            ok = Color(0xFF34D399),
            warn = Color(0xFFFFB340),
            danger = Color(0xFFFF3B30),
            magenta = Color(0xFFE072B0),
            navBarBg = Color(0xFF0A0B0C)
        )
        CairnThemeId.NEON -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF080410),
            surface = Color(0xFF201039),
            surfaceAlt = Color(0xFF291C21),
            border = Color(0xFF6B1C9C),
            borderWidth = 1.5.dp,
            textPrimary = Color(0xFFF7F3FF),
            textSecondary = Color(0xFFBDB6DE),
            textDim = Color(0xFF736194),
            accent = Color(0xFF00F2FF),
            accentSoft = Color(0xFF003B42),
            onAccent = Color(0xFF001C20),
            tabHome = Color(0xFF00F2FF),
            tabChats = Color(0xFF3B9EFF),
            tabNodes = Color(0xFFC084FC),
            tabRadio = Color(0xFFFFD600),
            tabMap = Color(0xFF52FF73),
            tabSettings = Color(0xFFBDB6DE),
            ok = Color(0xFF52FF73),
            warn = Color(0xFFFFD600),
            danger = Color(0xFFFF4D6D),
            magenta = Color(0xFFFF5FA2),
            navBarBg = Color(0xFF0D0618)
        )
        CairnThemeId.LIGHT -> CairnColors(
            themeId = id, isLight = true,
            background = Color(0xFFF4F6F8),
            surface = Color(0xFFFFFFFF),
            surfaceAlt = Color(0xFFEEF2EE),
            border = Color(0xFFC5CAD5),
            borderWidth = 1.dp,
            textPrimary = Color(0xFF101418),
            textSecondary = Color(0xFF41484A),
            textDim = Color(0xFF6B737E),
            accent = Color(0xFF009B8D),
            accentSoft = Color(0xFFD7F5F1),
            onAccent = Color(0xFFFFFFFF),
            tabHome = Color(0xFF009B8D),
            tabChats = Color(0xFF1D74D8),
            tabNodes = Color(0xFF7C4DFF),
            tabRadio = Color(0xFFD97706),
            tabMap = Color(0xFF15803D),
            tabSettings = Color(0xFF41484A),
            ok = Color(0xFF15803D),
            warn = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            magenta = Color(0xFFC026D3),
            navBarBg = Color(0xFFFFFFFF)
        )
        CairnThemeId.SUNLIGHT -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF000000),
            surface = Color(0xFF101010),
            surfaceAlt = Color(0xFF181C18),
            border = Color(0xFF6A696A),
            borderWidth = 1.5.dp,
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFDEDEDE),
            textDim = Color(0xFFACAAAC),
            accent = Color(0xFF00FFE5),
            accentSoft = Color(0xFF004D45),
            onAccent = Color(0xFF000000),
            tabHome = Color(0xFF00FFE5),
            tabChats = Color(0xFF5CB3FF),
            tabNodes = Color(0xFFD4A5FF),
            tabRadio = Color(0xFFFFC845),
            tabMap = Color(0xFF4ADE80),
            tabSettings = Color(0xFFFFFFFF),
            ok = Color(0xFF4ADE80),
            warn = Color(0xFFFFC845),
            danger = Color(0xFFFF453A),
            magenta = Color(0xFFFF6EC7),
            navBarBg = Color(0xFF000000)
        )
        CairnThemeId.OCEAN -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF04121D),
            surface = Color(0xFF082031),
            surfaceAlt = Color(0xFF102839),
            border = Color(0xFF183452),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFE6EEFF),
            textSecondary = Color(0xFFACC2D5),
            textDim = Color(0xFF6E8CA0),
            accent = Color(0xFF4FD8C9),
            accentSoft = Color(0xFF0C3B4E),
            onAccent = Color(0xFF00201C),
            tabHome = Color(0xFF4FD8C9),
            tabChats = Color(0xFF38BDF8),
            tabNodes = Color(0xFFA78BFA),
            tabRadio = Color(0xFFFBBF24),
            tabMap = Color(0xFF34D399),
            tabSettings = Color(0xFFACC2D5),
            ok = Color(0xFF34D399),
            warn = Color(0xFFFBBF24),
            danger = Color(0xFFF87171),
            magenta = Color(0xFFF472B6),
            navBarBg = Color(0xFF061724)
        )
        CairnThemeId.CARTOON -> CairnColors(
            themeId = id, isLight = true,
            background = Color(0xFFF2F4F8),
            surface = Color(0xFFFFFFFF),
            surfaceAlt = Color(0xFFEEEEEE),
            border = Color(0xFF181829),
            borderWidth = 2.5.dp,
            textPrimary = Color(0xFF181829),
            textSecondary = Color(0xFF414052),
            textDim = Color(0xFF524C5A),
            accent = Color(0xFF00B4A2),
            accentSoft = Color(0xFFCCF4EE),
            onAccent = Color(0xFF181829),
            tabHome = Color(0xFF00B4A2),
            tabChats = Color(0xFF1D74D8),
            tabNodes = Color(0xFF7C4DFF),
            tabRadio = Color(0xFFD97706),
            tabMap = Color(0xFF15803D),
            tabSettings = Color(0xFF181829),
            ok = Color(0xFF15803D),
            warn = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            magenta = Color(0xFFC026D3),
            navBarBg = Color(0xFFFFFFFF)
        )
        CairnThemeId.RED_RADAR -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF080000),
            surface = Color(0xFF180000),
            surfaceAlt = Color(0xFF200000),
            border = Color(0xFF4A0400),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFFF3820),
            textSecondary = Color(0xFFD52410),
            textDim = Color(0xFF8A180C),
            accent = Color(0xFFFF3820),
            accentSoft = Color(0xFF3D0600),
            onAccent = Color(0xFF180000),
            tabHome = Color(0xFFFF3820),
            tabChats = Color(0xFFFF3820),
            tabNodes = Color(0xFFFF3820),
            tabRadio = Color(0xFFFF5533),
            tabMap = Color(0xFFFF3820),
            tabSettings = Color(0xFFD52410),
            ok = Color(0xFFFF3820),
            warn = Color(0xFFFF6644),
            danger = Color(0xFFFF1A00),
            magenta = Color(0xFFFF3820),
            navBarBg = Color(0xFF0D0000)
        )
        CairnThemeId.GREEN_RADAR -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF000800),
            surface = Color(0xFF001400),
            surfaceAlt = Color(0xFF002000),
            border = Color(0xFF004410),
            borderWidth = 1.dp,
            textPrimary = Color(0xFF39FF5A),
            textSecondary = Color(0xFF20C239),
            textDim = Color(0xFF147A24),
            accent = Color(0xFF39FF5A),
            accentSoft = Color(0xFF003810),
            onAccent = Color(0xFF001400),
            tabHome = Color(0xFF39FF5A),
            tabChats = Color(0xFF39FF5A),
            tabNodes = Color(0xFF39FF5A),
            tabRadio = Color(0xFF6AFF80),
            tabMap = Color(0xFF39FF5A),
            tabSettings = Color(0xFF20C239),
            ok = Color(0xFF39FF5A),
            warn = Color(0xFF99FF44),
            danger = Color(0xFFFF5533),
            magenta = Color(0xFF39FF5A),
            navBarBg = Color(0xFF000C00)
        )
        CairnThemeId.NIGHT -> CairnColors(
            themeId = id, isLight = false,
            background = Color(0xFF0A0100),
            surface = Color(0xFF200400),
            surfaceAlt = Color(0xFF290800),
            border = Color(0xFF390C08),
            borderWidth = 1.dp,
            textPrimary = Color(0xFFEE5039),
            textSecondary = Color(0xFFCD4839),
            textDim = Color(0xFF8C3022),
            accent = Color(0xFFFF8C42),
            accentSoft = Color(0xFF3D1408),
            onAccent = Color(0xFF1A0400),
            tabHome = Color(0xFFFF8C42),
            tabChats = Color(0xFFEE5039),
            tabNodes = Color(0xFFEE5039),
            tabRadio = Color(0xFFFF8C42),
            tabMap = Color(0xFFEE5039),
            tabSettings = Color(0xFFCD4839),
            ok = Color(0xFFFF8C42),
            warn = Color(0xFFFF8C42),
            danger = Color(0xFFFF3820),
            magenta = Color(0xFFEE5039),
            navBarBg = Color(0xFF100200)
        )
    }
}

val MontserratFamily = FontFamily(
    Font(R.font.montserrat_medium, FontWeight.Medium),
    Font(R.font.montserrat_semibold, FontWeight.SemiBold),
    Font(R.font.montserrat_bold, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val AtkinsonHyperlegibleFamily = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Medium),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold)
)

val FiraSansFamily = FontFamily(
    Font(R.font.fira_sans_regular, FontWeight.Normal),
    Font(R.font.fira_sans_regular, FontWeight.Medium),
    Font(R.font.fira_sans_bold, FontWeight.Bold)
)

val IbmPlexSansFamily = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_regular, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_regular, FontWeight.Bold)
)

val IbmPlexMonoFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_regular, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_bold, FontWeight.Bold)
)

enum class CairnMessageFont(
    val id: String,
    val displayName: String,
    val subtitlePl: String,
    val subtitleEn: String,
    val license: String
) {
    MONTSERRAT("montserrat", "Montserrat", "Domyślny · geometryczny", "Default · geometric", "SIL OFL 1.1"),
    INTER("inter", "Inter", "Nowoczesny · bardzo czytelny", "Modern · crisp", "SIL OFL 1.1"),
    ATKINSON("atkinson", "Atkinson Hyperlegible", "Maksymalna czytelność w terenie", "High legibility outdoors", "SIL OFL 1.1"),
    FIRA_SANS("fira_sans", "Fira Sans", "Humanistyczny · wyraźny", "Humanist · clear", "SIL OFL 1.1"),
    IBM_PLEX_SANS("ibm_plex_sans", "IBM Plex Sans", "Techniczny · precyzyjny", "Technical · precise", "SIL OFL 1.1"),
    IBM_PLEX_MONO("ibm_plex_mono", "IBM Plex Mono", "Monospace · radiowy", "Monospace · radio", "SIL OFL 1.1"),
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono", "Monospace · taktyczny", "Monospace · tactical", "SIL OFL 1.1"),
    SYSTEM("system", "Systemowy", "Czcionka Androida", "Android system font", "System");

    fun fontFamily(): FontFamily = when (this) {
        MONTSERRAT -> MontserratFamily
        INTER -> InterFamily
        ATKINSON -> AtkinsonHyperlegibleFamily
        FIRA_SANS -> FiraSansFamily
        IBM_PLEX_SANS -> IbmPlexSansFamily
        IBM_PLEX_MONO -> IbmPlexMonoFamily
        JETBRAINS_MONO -> JetBrainsMonoFamily
        SYSTEM -> FontFamily.SansSerif
    }

    companion object {
        const val MIN_SIZE_SP = 11
        const val MAX_SIZE_SP = 22
        const val DEFAULT_SIZE_SP = 14

        fun fromId(id: String): CairnMessageFont = entries.firstOrNull { it.id == id } ?: MONTSERRAT
    }
}

@Immutable
data class CairnTypography(
    val displayClock: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.Bold, fontSize = 44.sp,
        fontFeatureSettings = "tnum"
    ),
    val metricLarge: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.Bold, fontSize = 25.sp,
        fontFeatureSettings = "tnum"
    ),
    val titlePage: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp
    ),
    val titleCard: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
    ),
    val body: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp
    ),
    val labelCaps: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
        letterSpacing = 0.8.sp
    ),
    val monoData: TextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
        fontFeatureSettings = "tnum"
    ),
    val messageBody: TextStyle = TextStyle(
        fontFamily = MontserratFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
        lineHeight = 19.sp
    )
)

object CairnRadii {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val pill = 999.dp
}

val LocalCairnColors = staticCompositionLocalOf { CairnPalettes.forId(CairnThemeId.DARK) }
val LocalCairnTypography = staticCompositionLocalOf { CairnTypography() }

@Composable
fun CairnTheme(
    themeId: CairnThemeId = CairnThemeId.DARK,
    messageFontId: String = CairnMessageFont.MONTSERRAT.id,
    messageFontSizeSp: Int = CairnMessageFont.DEFAULT_SIZE_SP,
    content: @Composable () -> Unit
) {
    val colors = CairnPalettes.forId(themeId)
    val msgFont = CairnMessageFont.fromId(messageFontId)
    val msgSize = messageFontSizeSp.coerceIn(CairnMessageFont.MIN_SIZE_SP, CairnMessageFont.MAX_SIZE_SP)
    val msgWeight = if (msgFont == CairnMessageFont.MONTSERRAT) FontWeight.Medium else FontWeight.Normal
    val typography = CairnTypography(
        messageBody = TextStyle(
            fontFamily = msgFont.fontFamily(),
            fontWeight = msgWeight,
            fontSize = msgSize.sp,
            lineHeight = (msgSize * 1.38f).sp
        )
    )
    CompositionLocalProvider(
        LocalCairnColors provides colors,
        LocalCairnTypography provides typography,
        content = content
    )
}
