package `is`.iceveflausnir.skanniapp.model

data class InvoiceRecord(
    val id: Long,
    val date: String,        // ISO yyyy-MM-dd
    val monthKey: String,    // yyyy-MM
    val vendor: String,
    val amount: Double,
    val vat: Double = 0.0,         // VAT amount (not percent)
    val vat24: Double = 0.0,       // VSK 24% breakdown
    val vat11: Double = 0.0,       // VSK 11% breakdown
    val imagePath: String? = null,   // absolute path in internal or cloud URL
    val invoiceNumber: String? = null,
    val categoryId: String? = null,  // Smart categorization (name)
    val description: String? = null,
    val itemsSummary: String? = null,  // Short summary of purchased items (v1.0.42)
    val ocrText: String? = null,     // Full OCR text for ML analysis
    val isManuallyClassified: Boolean = false,  // User manually changed category
    val classificationConfidence: Double = 0.0,  // ML confidence score
    val cloudImageUrl: String? = null,  // Firebase Storage download URL
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.NOT_SYNCED  // Sync status
)

enum class CloudSyncStatus {
    NOT_SYNCED,     // Local only, not uploaded to cloud
    SYNCING,        // Upload in progress
    SYNCED,         // Successfully uploaded and synced
    SYNC_FAILED     // Upload failed, will retry
}
