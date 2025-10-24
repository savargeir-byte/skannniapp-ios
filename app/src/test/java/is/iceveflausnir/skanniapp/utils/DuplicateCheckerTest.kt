package `is`.iceveflausnir.skanniapp.utils

import android.content.Context
import android.net.Uri
import `is`.iceveflausnir.skanniapp.database.dao.InvoiceDao
import `is`.iceveflausnir.skanniapp.database.entities.LocalInvoice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.MockitoJUnitRunner
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import java.util.*

/**
 * Unit tests for DuplicateChecker
 * Tests duplicate detection logic with both image and metadata comparison
 */
@RunWith(MockitoJUnitRunner::class)
class DuplicateCheckerTest {
    
    @Mock
    private lateinit var mockInvoiceDao: InvoiceDao
    
    @Mock
    private lateinit var mockHasher: InvoiceHasher
    
    @Mock
    private lateinit var mockContext: Context
    
    @Mock
    private lateinit var mockUri: Uri
    
    private lateinit var duplicateChecker: DuplicateChecker
    
    @Before
    fun setUp() {
        duplicateChecker = DuplicateChecker(mockInvoiceDao, mockHasher)
        
        // Setup default mock behavior
        `when`(mockHasher.hashImage(any(), any())).thenReturn(DEFAULT_HASH)
        `when`(mockHasher.isValidHash(any())).thenReturn(true)
        `when`(mockHasher.hashMetadata(any(), any(), any())).thenAnswer { invocation ->
            val vendor = invocation.getArgument<String>(0)
            val date = invocation.getArgument<Date>(1)
            val amount = invocation.getArgument<Double>(2)
            // Use real implementation
            InvoiceHasher().hashMetadata(vendor, date, amount)
        }
    }
    
    companion object {
        const val DEFAULT_HASH = "1010101010101010101010101010101010101010101010101010101010101010"
        const val SIMILAR_HASH = "1010101010101010101010101010101010101010101010101010101010101000" // 95% similar
        const val DIFFERENT_HASH = "0000000000000000000000000000000000000000000000000000000000000000"
    }
    
    @Test
    fun `findDuplicates returns empty when no existing invoices`() = runBlocking {
        // Given: No existing invoices
        `when`(mockInvoiceDao.getAll()).thenReturn(emptyList())
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "Bónus",
            amount = 1000.0,
            date = Date(),
            context = mockContext
        )
        
        // Then
        assertFalse("Should not find duplicates when no invoices exist", result.isDuplicate)
        assertTrue("Candidates list should be empty", result.candidates.isEmpty())
    }
    
    @Test
    fun `findDuplicates detects exact metadata match`() = runBlocking {
        // Given: Existing invoice with same metadata but different image
        val date = Date(1729756800000L)
        val metadataHash = InvoiceHasher().hashMetadata("Bónus", date, 1000.0)
        
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Bónus",
            date = date,
            amount = 1000.0,
            vat = 0.0,
            totalAmount = 1000.0,
            imageUri = "file:///test.jpg",
            imageHash = DIFFERENT_HASH, // Different image
            metadataHash = metadataHash, // Same metadata
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "Bónus",
            amount = 1000.0,
            date = date,
            context = mockContext
        )
        
        // Then
        assertTrue("Should detect metadata duplicate", result.isDuplicate)
        assertEquals("Should have 1 candidate", 1, result.candidates.size)
        assertEquals("Match type should be METADATA", MatchType.METADATA, result.candidates[0].matchType)
    }
    
    @Test
    fun `findDuplicates detects high image similarity`() = runBlocking {
        // Given: Existing invoice with similar image
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Kronan",
            date = Date(),
            amount = 500.0,
            vat = 0.0,
            totalAmount = 500.0,
            imageUri = "file:///test.jpg",
            userId = "user123"
        )
        
        val newHash = "1010101010101010101010101010101010101010101010101010101010101010"
        val existingHash = "1010101010101010101010101010101010101010101010101010101010101000" // 95% similar
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(newHash)
        `when`(mockHasher.calculateImageSimilarity(newHash, existingHash)).thenReturn(95.0)
        `when`(mockHasher.hashMetadata(any(), any(), any())).thenReturn("different-metadata")
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "Bónus",
            amount = 1000.0,
            date = Date(),
            context = mockContext
        )
        
        // Then
        assertTrue("Should detect image similarity duplicate", result.isDuplicate)
        assertEquals("Should have 1 candidate", 1, result.candidates.size)
        assertTrue("Similarity should be 95%", result.candidates[0].similarity >= 95.0)
    }
    
    @Test
    fun `findDuplicates detects both image and metadata match`() = runBlocking {
        // Given: Existing invoice with both similar image and matching metadata
        val date = Date(1729756800000L)
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Bónus",
            date = date,
            amount = 1000.0,
            vat = 0.0,
            totalAmount = 1000.0,
            imageUri = "file:///test.jpg",
            userId = "user123"
        )
        
        val hash = "1010101010101010101010101010101010101010101010101010101010101010"
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(hash)
        `when`(mockHasher.calculateImageSimilarity(hash, hash)).thenReturn(100.0)
        `when`(mockHasher.hashMetadata(eq("Bónus"), any(), eq(1000.0)))
            .thenReturn("bonus|2024-10-24|1000.00")
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "Bónus",
            amount = 1000.0,
            date = date,
            context = mockContext
        )
        
        // Then
        assertTrue("Should detect duplicate", result.isDuplicate)
        assertEquals("Should have 1 candidate", 1, result.candidates.size)
        assertEquals("Match type should be BOTH", MatchType.BOTH, result.candidates[0].matchType)
        assertEquals("Similarity should be 100%", 100.0, result.candidates[0].similarity, 0.01)
    }
    
    @Test
    fun `findDuplicates ignores low similarity matches`() = runBlocking {
        // Given: Existing invoice with low image similarity
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Different",
            date = Date(),
            amount = 500.0,
            vat = 0.0,
            totalAmount = 500.0,
            imageUri = "file:///test.jpg",
            userId = "user123"
        )
        
        val newHash = "1111111111111111111111111111111111111111111111111111111111111111"
        val existingHash = "0000000000000000000000000000000000000000000000000000000000000000"
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(newHash)
        `when`(mockHasher.calculateImageSimilarity(newHash, existingHash)).thenReturn(0.0) // 0% similar
        `when`(mockHasher.hashMetadata(any(), any(), any())).thenReturn("different-metadata")
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "Bónus",
            amount = 1000.0,
            date = Date(),
            context = mockContext
        )
        
        // Then
        assertFalse("Should not detect duplicates with 0% similarity", result.isDuplicate)
        assertTrue("Candidates list should be empty", result.candidates.isEmpty())
    }
    
    @Test
    fun `findDuplicates returns top candidates sorted by similarity`() = runBlocking {
        // Given: Multiple existing invoices with varying similarity
        val invoice1 = LocalInvoice(
            id = "id-1",
            vendorName = "Vendor1",
            date = Date(),
            amount = 100.0,
            vat = 0.0,
            totalAmount = 100.0,
            imageUri = "file:///test1.jpg",
            userId = "user123"
        )
        val invoice2 = LocalInvoice(
            id = "id-2",
            vendorName = "Vendor2",
            date = Date(),
            amount = 200.0,
            vat = 0.0,
            totalAmount = 200.0,
            imageUri = "file:///test2.jpg",
            userId = "user123"
        )
        val invoice3 = LocalInvoice(
            id = "id-3",
            vendorName = "Vendor3",
            date = Date(),
            amount = 300.0,
            vat = 0.0,
            totalAmount = 300.0,
            imageUri = "file:///test3.jpg",
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(invoice1, invoice2, invoice3))
        `when`(mockHasher.hashImage(any(), any())).thenReturn("newHash")
        `when`(mockHasher.calculateImageSimilarity(eq("newHash"), any<String>()))
            .thenReturn(92.0, 98.0, 85.0) // Different similarities
        `when`(mockHasher.hashMetadata(any(), any(), any())).thenReturn("different")
        
        // When
        val result = duplicateChecker.findDuplicates(
            imageUri = mockUri,
            vendor = "TestVendor",
            amount = 1000.0,
            date = Date(),
            context = mockContext
        )
        
        // Then
        assertTrue("Should find duplicates", result.isDuplicate)
        assertTrue("Should have candidates", result.candidates.isNotEmpty())
        // Verify sorted by similarity descending
        for (i in 0 until result.candidates.size - 1) {
            assertTrue(
                "Candidates should be sorted by similarity descending",
                result.candidates[i].similarity >= result.candidates[i + 1].similarity
            )
        }
    }
    
    @Test
    fun `getConfidenceDescription returns correct descriptions`() {
        assertEquals("Mjög líklega tvítekinn", duplicateChecker.getConfidenceDescription(97.0))
        assertEquals("Líklega tvítekinn", duplicateChecker.getConfidenceDescription(92.0))
        assertEquals("Kannski tvítekinn", duplicateChecker.getConfidenceDescription(88.0))
    }
    
    @Test
    fun `getRecommendedAction returns correct recommendations`() {
        val highConfCandidate = DuplicateCandidate(
            invoice = createMockInvoice(),
            similarity = 97.0,
            matchType = MatchType.BOTH
        )
        
        val mediumConfCandidate = DuplicateCandidate(
            invoice = createMockInvoice(),
            similarity = 91.0,
            matchType = MatchType.IMAGE_HASH
        )
        
        assertTrue(
            "High confidence should suggest it's very likely a duplicate",
            duplicateChecker.getRecommendedAction(highConfCandidate).contains("Mjög líklegt")
        )
        
        assertTrue(
            "Medium confidence should mention image similarity",
            duplicateChecker.getRecommendedAction(mediumConfCandidate).contains("mynd")
        )
    }
    
    private fun createMockInvoice() = LocalInvoice(
        id = "test-id",
        vendorName = "TestVendor",
        date = Date(),
        amount = 100.0,
        vat = 0.0,
        totalAmount = 100.0,
        imageUri = "file:///test.jpg",
        userId = "user123"
    )
}

