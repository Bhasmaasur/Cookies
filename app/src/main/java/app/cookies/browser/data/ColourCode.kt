package app.cookies.browser.data

/** Store opaque sRGB colours as #RRGGBB. Legacy keys are read only for old settings and backups. */
internal object ColourCode {
    const val DEFAULT_ACCENT = "caramel"
    private val hex = Regex("#[a-fA-F0-9]{6}")
    private val legacy = mapOf(
        "caramel" to 0xFFC05308.toInt(),
        "crimson" to 0xFFBE354D.toInt(),
        "terracotta" to 0xFFD97757.toInt(),
        "apricot" to 0xFFF39C56.toInt(),
        "honey" to 0xFFC8912F.toInt(),
        "lemon" to 0xFFF0CC47.toInt(),
        "olive" to 0xFF909A39.toInt(),
        "sage" to 0xFF6E9168.toInt(),
        "forest" to 0xFF237454.toInt(),
        "mint" to 0xFF44B899.toInt(),
        "lagoon" to 0xFF3F8C9A.toInt(),
        "sky" to 0xFF58B6E8.toInt(),
        "ocean" to 0xFF1476C4.toInt(),
        "cobalt" to 0xFF4759CD.toInt(),
        "iris" to 0xFF7A6FBF.toInt(),
        "violet" to 0xFF9444CE.toInt(),
        "orchid" to 0xFFC347A0.toInt(),
        "rose" to 0xFFC2607A.toInt(),
        "mocha" to 0xFF98654F.toInt(),
        "graphite" to 0xFF6B6A65.toInt(),
        "white" to 0xFFF4F4F1.toInt(),
    )

    fun parse(s: String): Int? = if (hex.matches(s)) s.substring(1).toInt(16) or 0xFF000000.toInt() else null
    fun format(argb: Int) = "#" + (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
    fun validAccent(s: String) = s in legacy || hex.matches(s)
    fun validBackground(s: String) = hex.matches(s) || BackgroundTone.entries.any { it.name == s }
    fun accent(s: String) = parse(s) ?: legacy[s] ?: legacy.getValue(DEFAULT_ACCENT)
}
