package `is`.iceveflausnir.skanniapp.model

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for InvoiceCategory
 * Tests category auto-suggest logic and category selection
 */
class InvoiceCategoryTest {
    
    @Test
    fun `fromDisplayName returns correct category`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.fromDisplayName("Matvörur"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.fromDisplayName("Veitingar"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.fromDisplayName("Bensín"))
        assertEquals(InvoiceCategory.OFFICE_SUPPLIES, InvoiceCategory.fromDisplayName("Skrifstofa"))
    }
    
    @Test
    fun `fromDisplayName returns UNCATEGORIZED for unknown name`() {
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.fromDisplayName("Unknown"))
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.fromDisplayName(""))
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.fromDisplayName(null))
    }
    
    @Test
    fun `suggestCategory returns GROCERIES for Bónus`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("Bónus"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("BÓNUS"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("bonus"))
    }
    
    @Test
    fun `suggestCategory returns GROCERIES for Krónan`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("Krónan"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("KRÓNAN"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("kronan"))
    }
    
    @Test
    fun `suggestCategory returns GROCERIES for Hagkaup`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("Hagkaup"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("HAGKAUP"))
    }
    
    @Test
    fun `suggestCategory returns GROCERIES for Nettó`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("Nettó"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("NETTÓ"))
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("netto"))
    }
    
    @Test
    fun `suggestCategory returns FUEL for N1`() {
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("N1"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("n1"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("N1 Akureyri"))
    }
    
    @Test
    fun `suggestCategory returns FUEL for Olís`() {
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("Olís"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("OLÍS"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("olis"))
    }
    
    @Test
    fun `suggestCategory returns FUEL for Orkan`() {
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("Orkan"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("ORKAN"))
    }
    
    @Test
    fun `suggestCategory returns FUEL for Atlantsolía`() {
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("Atlantsolía"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("atlantsolia"))
    }
    
    @Test
    fun `suggestCategory returns RESTAURANTS for Subway`() {
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("Subway"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("SUBWAY"))
    }
    
    @Test
    fun `suggestCategory returns RESTAURANTS for KFC`() {
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("KFC"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("kfc"))
    }
    
    @Test
    fun `suggestCategory returns RESTAURANTS for Dominos`() {
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("Domino's"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("dominos"))
    }
    
    @Test
    fun `suggestCategory returns RESTAURANTS for McDonalds`() {
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("McDonald's"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("mcdonalds"))
    }
    
    @Test
    fun `suggestCategory returns OFFICE_SUPPLIES for Penninn`() {
        assertEquals(InvoiceCategory.OFFICE_SUPPLIES, InvoiceCategory.suggestCategory("Penninn"))
        assertEquals(InvoiceCategory.OFFICE_SUPPLIES, InvoiceCategory.suggestCategory("PENNINN"))
    }
    
    @Test
    fun `suggestCategory returns MAINTENANCE for Byko`() {
        assertEquals(InvoiceCategory.MAINTENANCE, InvoiceCategory.suggestCategory("Byko"))
        assertEquals(InvoiceCategory.MAINTENANCE, InvoiceCategory.suggestCategory("BYKO"))
    }
    
    @Test
    fun `suggestCategory returns MAINTENANCE for Húsasmiðjan`() {
        assertEquals(InvoiceCategory.MAINTENANCE, InvoiceCategory.suggestCategory("Húsasmiðjan"))
        assertEquals(InvoiceCategory.MAINTENANCE, InvoiceCategory.suggestCategory("husasmidjan"))
    }
    
    @Test
    fun `suggestCategory returns EQUIPMENT for Elko`() {
        assertEquals(InvoiceCategory.EQUIPMENT, InvoiceCategory.suggestCategory("Elko"))
        assertEquals(InvoiceCategory.EQUIPMENT, InvoiceCategory.suggestCategory("ELKO"))
    }
    
    @Test
    fun `suggestCategory returns EQUIPMENT for Tölvutek`() {
        assertEquals(InvoiceCategory.EQUIPMENT, InvoiceCategory.suggestCategory("Tölvutek"))
        assertEquals(InvoiceCategory.EQUIPMENT, InvoiceCategory.suggestCategory("tolvutek"))
    }
    
    @Test
    fun `suggestCategory returns UNCATEGORIZED for unknown vendor`() {
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.suggestCategory("Unknown Vendor"))
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.suggestCategory("RandomStore"))
        assertEquals(InvoiceCategory.UNCATEGORIZED, InvoiceCategory.suggestCategory(""))
    }
    
    @Test
    fun `suggestCategory is case-insensitive`() {
        assertEquals(
            InvoiceCategory.suggestCategory("bónus"),
            InvoiceCategory.suggestCategory("BÓNUS")
        )
        assertEquals(
            InvoiceCategory.suggestCategory("subway"),
            InvoiceCategory.suggestCategory("SUBWAY")
        )
        assertEquals(
            InvoiceCategory.suggestCategory("n1"),
            InvoiceCategory.suggestCategory("N1")
        )
    }
    
    @Test
    fun `suggestCategory handles vendor name with extra text`() {
        assertEquals(InvoiceCategory.GROCERIES, InvoiceCategory.suggestCategory("Bónus Akureyri"))
        assertEquals(InvoiceCategory.FUEL, InvoiceCategory.suggestCategory("N1 Selfoss"))
        assertEquals(InvoiceCategory.RESTAURANTS, InvoiceCategory.suggestCategory("Subway Reykjavík"))
    }
    
    @Test
    fun `selectableCategories excludes UNCATEGORIZED`() {
        val selectable = InvoiceCategory.selectableCategories()
        
        assertFalse("UNCATEGORIZED should not be in selectable list", 
            selectable.contains(InvoiceCategory.UNCATEGORIZED))
    }
    
    @Test
    fun `selectableCategories includes all other categories`() {
        val selectable = InvoiceCategory.selectableCategories()
        
        assertTrue(selectable.contains(InvoiceCategory.GROCERIES))
        assertTrue(selectable.contains(InvoiceCategory.RESTAURANTS))
        assertTrue(selectable.contains(InvoiceCategory.FUEL))
        assertTrue(selectable.contains(InvoiceCategory.OFFICE_SUPPLIES))
        assertTrue(selectable.contains(InvoiceCategory.MAINTENANCE))
        assertTrue(selectable.contains(InvoiceCategory.TRAVEL))
        assertTrue(selectable.contains(InvoiceCategory.UTILITIES))
        assertTrue(selectable.contains(InvoiceCategory.INSURANCE))
        assertTrue(selectable.contains(InvoiceCategory.MARKETING))
        assertTrue(selectable.contains(InvoiceCategory.PROFESSIONAL_SERVICES))
        assertTrue(selectable.contains(InvoiceCategory.EQUIPMENT))
        assertTrue(selectable.contains(InvoiceCategory.OTHER))
    }
    
    @Test
    fun `all categories have non-empty display names`() {
        InvoiceCategory.values().forEach { category ->
            assertFalse("Category ${category.name} should have display name", 
                category.displayName.isEmpty())
        }
    }
    
    @Test
    fun `all categories have icons`() {
        InvoiceCategory.values().forEach { category ->
            assertFalse("Category ${category.name} should have icon", 
                category.icon.isEmpty())
        }
    }
    
    @Test
    fun `all categories have descriptions`() {
        InvoiceCategory.values().forEach { category ->
            assertFalse("Category ${category.name} should have description", 
                category.description.isEmpty())
        }
    }
}
