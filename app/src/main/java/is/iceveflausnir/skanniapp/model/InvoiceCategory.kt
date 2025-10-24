package `is`.iceveflausnir.skanniapp.model

/**
 * Predefined invoice categories for Icelandic businesses
 * Used for better organization and accounting integration
 */
enum class InvoiceCategory(
    val displayName: String,
    val icon: String,
    val description: String
) {
    GROCERIES(
        displayName = "Matvörur",
        icon = "🛒",
        description = "Matvöruverslanir (Bónus, Krónan, Hagkaup)"
    ),
    RESTAURANTS(
        displayName = "Veitingar",
        icon = "🍽️",
        description = "Veitingastaðir og kaffihús"
    ),
    FUEL(
        displayName = "Bensín",
        icon = "⛽",
        description = "Bensínstöðvar (N1, Orkan, Olís)"
    ),
    OFFICE_SUPPLIES(
        displayName = "Skrifstofa",
        icon = "🖊️",
        description = "Skrifstofuvörur og búnaður"
    ),
    MAINTENANCE(
        displayName = "Viðhald",
        icon = "🔧",
        description = "Viðhald og viðgerðir"
    ),
    TRAVEL(
        displayName = "Ferðakostnaður",
        icon = "✈️",
        description = "Ferðir, gisting og flug"
    ),
    UTILITIES(
        displayName = "Veitur",
        icon = "💡",
        description = "Rafmagn, hiti, vatn"
    ),
    INSURANCE(
        displayName = "Tryggingar",
        icon = "🛡️",
        description = "Tryggingar og ábyrgðir"
    ),
    MARKETING(
        displayName = "Markaðssetning",
        icon = "📢",
        description = "Auglýsingar og markaðsefni"
    ),
    PROFESSIONAL_SERVICES(
        displayName = "Þjónusta",
        icon = "👔",
        description = "Lögfræði, bókhald, ráðgjöf"
    ),
    EQUIPMENT(
        displayName = "Tæki og búnaður",
        icon = "🖥️",
        description = "Tölvur, vélar og tæki"
    ),
    OTHER(
        displayName = "Annað",
        icon = "📦",
        description = "Önnur útgjöld"
    ),
    UNCATEGORIZED(
        displayName = "Óflokkaður",
        icon = "❓",
        description = "Hefur ekki verið flokkaður"
    );

    companion object {
        /**
         * Get category from display name (case-insensitive)
         */
        fun fromDisplayName(name: String?): InvoiceCategory {
            if (name.isNullOrBlank()) return UNCATEGORIZED
            return values().find { 
                it.displayName.equals(name, ignoreCase = true) 
            } ?: UNCATEGORIZED
        }

        /**
         * Auto-suggest category based on vendor name
         * Uses simple keyword matching
         */
        fun suggestCategory(vendor: String): InvoiceCategory {
            val vendorLower = vendor.lowercase().trim()
            
            return when {
                // Groceries
                vendorLower.contains("bónus") ||
                vendorLower.contains("bonus") ||
                vendorLower.contains("krónan") ||
                vendorLower.contains("kronan") ||
                vendorLower.contains("hagkaup") ||
                vendorLower.contains("nettó") ||
                vendorLower.contains("netto") ||
                vendorLower.contains("samkaup") ||
                vendorLower.contains("kostur") -> GROCERIES

                // Restaurants & Cafes
                vendorLower.contains("subway") ||
                vendorLower.contains("domino") ||
                vendorLower.contains("kfc") ||
                vendorLower.contains("mcdonald") ||
                vendorLower.contains("café") ||
                vendorLower.contains("cafe") ||
                vendorLower.contains("kaffi") ||
                vendorLower.contains("veitingahús") ||
                vendorLower.contains("restaurant") -> RESTAURANTS

                // Fuel stations
                vendorLower.contains("n1") ||
                vendorLower.contains("orkan") ||
                vendorLower.contains("olís") ||
                vendorLower.contains("olis") ||
                vendorLower.contains("ob") ||
                vendorLower.contains("atlantsolía") ||
                vendorLower.contains("atlantsolia") -> FUEL

                // Office supplies
                vendorLower.contains("penninn") ||
                vendorLower.contains("eymundsson") -> OFFICE_SUPPLIES
                
                // Maintenance & Repairs
                vendorLower.contains("byko") ||
                vendorLower.contains("húsasmiðjan") ||
                vendorLower.contains("husasmidjan") -> MAINTENANCE
                
                // Equipment
                vendorLower.contains("elko") ||
                vendorLower.contains("tölvutek") ||
                vendorLower.contains("tolvutek") -> EQUIPMENT

                // Travel
                vendorLower.contains("icelandair") ||
                vendorLower.contains("wow") ||
                vendorLower.contains("booking") ||
                vendorLower.contains("hotel") ||
                vendorLower.contains("hótel") -> TRAVEL

                // Utilities
                vendorLower.contains("veitur") ||
                vendorLower.contains("orkuveita") ||
                vendorLower.contains("rafmagn") -> UTILITIES

                // Professional services
                vendorLower.contains("lögmannsstofa") ||
                vendorLower.contains("lögfræði") ||
                vendorLower.contains("bókhald") ||
                vendorLower.contains("ráðgjöf") -> PROFESSIONAL_SERVICES

                // Default to uncategorized
                else -> UNCATEGORIZED
            }
        }

        /**
         * Get all categories except UNCATEGORIZED
         * For dropdown selection
         */
        fun selectableCategories(): List<InvoiceCategory> {
            return values().filter { it != UNCATEGORIZED }
        }
    }
}
