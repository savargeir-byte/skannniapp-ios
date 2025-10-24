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
        
        // Use real implementation for hashMetadata
        `when`(mockHasher.hashMetadata(any(), any(), any())).thenAnswer { invocation ->
            val vendor = invocation.getArgument<String>(0)
            val date = invocation.getArgument<Date>(1)
            val amount = invocation.getArgument<Double>(2)
            InvoiceHasher().hashMetadata(vendor, date, amount)
        }
        
        // Use real implementation for calculateImageSimilarity
        `when`(mockHasher.calculateImageSimilarity(any(), any())).thenAnswer { invocation ->
            val hash1 = invocation.getArgument<String>(0)
            val hash2 = invocation.getArgument<String>(1)
            InvoiceHasher().calculateImageSimilarity(hash1, hash2)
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
        // Given: Existing invoice with similar image but different metadata
        val date = Date()
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Kronan",
            date = date,
            amount = 500.0,
            vat = 0.0,
            totalAmount = 500.0,
            imageUri = "file:///test.jpg",
            imageHash = SIMILAR_HASH,
            metadataHash = InvoiceHasher().hashMetadata("Kronan", date, 500.0),
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(DEFAULT_HASH)
        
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
        val metadataHash = InvoiceHasher().hashMetadata("Bónus", date, 1000.0)
        
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Bónus",
            date = date,
            amount = 1000.0,
            vat = 0.0,
            totalAmount = 1000.0,
            imageUri = "file:///test.jpg",
            imageHash = DEFAULT_HASH,
            metadataHash = metadataHash,
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(DEFAULT_HASH)
        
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
        val date = Date()
        val existingInvoice = LocalInvoice(
            id = "existing-id",
            vendorName = "Different",
            date = date,
            amount = 500.0,
            vat = 0.0,
            totalAmount = 500.0,
            imageUri = "file:///test.jpg",
            imageHash = DIFFERENT_HASH,
            metadataHash = InvoiceHasher().hashMetadata("Different", date, 500.0),
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(existingInvoice))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(DEFAULT_HASH)
        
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
        val date1 = Date()
        val date2 = Date(date1.time + 1000)
        val date3 = Date(date1.time + 2000)
        
        val hash1 = "1111111111111111111111111111111111111111111111111111111111111111"
        val hash2 = "1010101010101010101010101010101010101010101010101010101010101010"
        val hash3 = "0000000000000000000000000000000000000000000000000000000000000000"
        
        val invoice1 = LocalInvoice(
            id = "id-1",
            vendorName = "Vendor1",
            date = date1,
            amount = 100.0,
            vat = 0.0,
            totalAmount = 100.0,
            imageUri = "file:///test1.jpg",
            imageHash = hash1,
            metadataHash = InvoiceHasher().hashMetadata("Vendor1", date1, 100.0),
            userId = "user123"
        )
        val invoice2 = LocalInvoice(
            id = "id-2",
            vendorName = "Vendor2",
            date = date2,
            amount = 200.0,
            vat = 0.0,
            totalAmount = 200.0,
            imageUri = "file:///test2.jpg",
            imageHash = hash2,
            metadataHash = InvoiceHasher().hashMetadata("Vendor2", date2, 200.0),
            userId = "user123"
        )
        val invoice3 = LocalInvoice(
            id = "id-3",
            vendorName = "Vendor3",
            date = date3,
            amount = 300.0,
            vat = 0.0,
            totalAmount = 300.0,
            imageUri = "file:///test3.jpg",
            imageHash = hash3,
            metadataHash = InvoiceHasher().hashMetadata("Vendor3", date3, 300.0),
            userId = "user123"
        )
        
        `when`(mockInvoiceDao.getAll()).thenReturn(listOf(invoice1, invoice2, invoice3))
        `when`(mockHasher.hashImage(any(), any())).thenReturn(DEFAULT_HASH)
        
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
        
        val highImageCandidate = DuplicateCandidate(
            invoice = createMockInvoice(),
            similarity = 96.0,
            matchType = MatchType.IMAGE_HASH
        )
        
        val metadataCandidate = DuplicateCandidate(
            invoice = createMockInvoice(),
            similarity = 50.0,
            matchType = MatchType.METADATA
        )
        
        assertTrue(
            "High confidence BOTH should suggest it's very likely a duplicate",
            duplicateChecker.getRecommendedAction(highConfCandidate).contains("Mjög líklegt")
        )
        
        assertTrue(
            "High confidence IMAGE_HASH should mention image similarity",
            duplicateChecker.getRecommendedAction(highImageCandidate).contains("Myndin")
        )
        
        assertTrue(
            "METADATA match should mention same information",
            duplicateChecker.getRecommendedAction(metadataCandidate).contains("Sömu upplýsingar")
        )
    }
    
    private fun createMockInvoice(): LocalInvoice {
        val date = Date()
        return LocalInvoice(
            id = "test-id",
            vendorName = "TestVendor",
            date = date,
            amount = 100.0,
            vat = 0.0,
            totalAmount = 100.0,
            imageUri = "file:///test.jpg",
            imageHash = DEFAULT_HASH,
            metadataHash = InvoiceHasher().hashMetadata("TestVendor", date, 100.0),
            userId = "user123"
        )
    }
}

