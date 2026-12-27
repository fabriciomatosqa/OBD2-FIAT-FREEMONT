package br.com.aurora.obd2freemont

internal object FreemontManualCatalog {
    const val ROOT_FOLDER = "FREEMONT 2.4 16V DUAL VVT 4-SPEED AUTOMATIC/"
    const val MAX_UNCOMPRESSED_BYTES = 180L * 1024L * 1024L

    enum class Category(val label: String) {
        CONNECTOR("Conector e pinagem"),
        WIRING("Diagrama elétrico / módulo"),
        COMPONENT_LOCATION("Localização de componentes"),
        OWNER_MANUAL("Manual do proprietário"),
        SYSTEM("Descrição de sistema / procedimento")
    }

    fun category(relativePath: String): Category = when {
        relativePath.contains("Conectores PIN Out", true) -> Category.CONNECTOR
        relativePath.contains("Diagramas", true) -> Category.WIRING
        relativePath.contains("Localiza", true) -> Category.COMPONENT_LOCATION
        relativePath.contains("Manual do Proprietário", true) -> Category.OWNER_MANUAL
        else -> Category.SYSTEM
    }

    fun safeRelativePath(entryName: String): String? {
        val normalized = entryName.replace('\\\\', '/').removePrefix("/")
        val relative = normalized.substringAfter(ROOT_FOLDER, normalized)
        val segments = relative.split('/')
        if (relative.isBlank() || segments.any { it == ".." || it.isBlank() }) return null
        if (!relative.lowercase().endsWith(".pdf")) return null
        return relative
    }
}
