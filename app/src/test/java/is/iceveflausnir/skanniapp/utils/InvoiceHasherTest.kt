package `is`.iceveflausnir.skanniapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.junit.MockitoJUnitRunner
import java.util.*

/**
 * Unit tests for InvoiceHasher
 * Tests dHash algorithm, metadata hashing, and similarity calculations
 */
@RunWith(MockitoJUnitRunner::class)
class InvoiceHasherTest {
    
    private lateinit var hasher: InvoiceHasher
    
    @Mock
    private lateinit var mockContext: Context
    
    @Before
    fun setUp() {
        hasher = InvoiceHasher()
    }
    
    @Test
    fun `hashMetadata generates consistent hash for same data`() {
        val vendor = "Bónus"
        val date = Date(1729756800000L) // Fixed timestamp
        val amount = 1234.56
        
        val hash1 = hasher.hashMetadata(vendor, date, amount)
        val hash2 = hasher.hashMetadata(vendor, date, amount)
        
        assertEquals("Metadata hash should be consistent", hash1, hash2)
    }
    
    @Test
    fun `hashMetadata normalizes vendor name`() {
        val date = Date(1729756800000L)
        val amount = 1234.56
        
        val hash1 = hasher.hashMetadata("Bónus", date, amount)
        val hash2 = hasher.hashMetadata("BÓNUS", date, amount)
        val hash3 = hasher.hashMetadata("  bónus  ", date, amount)
        
        assertEquals("Should normalize case", hash1, hash2)
        assertEquals("Should normalize whitespace", hash1, hash3)
    }
    
    @Test
    fun `hashMetadata different for different data`() {
        val date = Date(1729756800000L)
        
        val hash1 = hasher.hashMetadata("Bónus", date, 100.0)
        val hash2 = hasher.hashMetadata("Krónan", date, 100.0)
        val hash3 = hasher.hashMetadata("Bónus", date, 200.0)
        
        assertNotEquals("Different vendors should produce different hashes", hash1, hash2)
        assertNotEquals("Different amounts should produce different hashes", hash1, hash3)
    }
    
    @Test
    fun `calculateHammingDistance returns 0 for identical hashes`() {
        val hash = "1010101010101010101010101010101010101010101010101010101010101010"
        
        val distance = hasher.calculateHammingDistance(hash, hash)
        
        assertEquals("Identical hashes should have distance 0", 0, distance)
    }
    
    @Test
    fun `calculateHammingDistance returns correct distance`() {
        val hash1 = "1010101010101010101010101010101010101010101010101010101010101010"
        val hash2 = "1010101010101010101010101010101010101010101010101010101010101011"
        
        val distance = hasher.calculateHammingDistance(hash1, hash2)
        
        assertEquals("Should differ by 1 bit", 1, distance)
    }
    
    @Test
    fun `calculateHammingDistance returns max for completely different hashes`() {
        val hash1 = "0000000000000000000000000000000000000000000000000000000000000000"
        val hash2 = "1111111111111111111111111111111111111111111111111111111111111111"
        
        val distance = hasher.calculateHammingDistance(hash1, hash2)
        
        assertEquals("All bits different should return 64", 64, distance)
    }
    
    @Test
    fun `calculateImageSimilarity returns 100 for identical hashes`() {
        val hash = "1010101010101010101010101010101010101010101010101010101010101010"
        
        val similarity = hasher.calculateImageSimilarity(hash, hash)
        
        assertEquals(100.0, similarity, 0.01)
    }
    
    @Test
    fun `calculateImageSimilarity returns 0 for completely different hashes`() {
        val hash1 = "0000000000000000000000000000000000000000000000000000000000000000"
        val hash2 = "1111111111111111111111111111111111111111111111111111111111111111"
        
        val similarity = hasher.calculateImageSimilarity(hash1, hash2)
        
        assertEquals(0.0, similarity, 0.01)
    }
    
    @Test
    fun `calculateImageSimilarity returns correct percentage`() {
        // Hashes that differ by 6 bits out of 64 = ~90.625% similar
        val hash1 = "1010101010101010101010101010101010101010101010101010101010101010"
        val hash2 = "1010101010101010101010101010101010101010101010101010101010000000"
        
        val similarity = hasher.calculateImageSimilarity(hash1, hash2)
        
        assertTrue("Should be around 90% similar", similarity > 89.0 && similarity < 91.0)
    }
    
    @Test
    fun `areSimilar returns true when above threshold`() {
        // 95% similar (3 bits different out of 64)
        val hash1 = "1010101010101010101010101010101010101010101010101010101010101010"
        val hash2 = "1010101010101010101010101010101010101010101010101010101010101000"
        
        val result = hasher.areSimilar(hash1, hash2, threshold = 90.0)
        
        assertTrue("Should be similar with 90% threshold", result)
    }
    
    @Test
    fun `areSimilar returns false when below threshold`() {
        // 75% similar (16 bits different out of 64)
        val hash1 = "1010101010101010101010101010101010101010101010101010101010101010"
        val hash2 = "1010101010101010101010101010101010101010101010100000000000000000"
        
        val result = hasher.areSimilar(hash1, hash2, threshold = 90.0)
        
        assertFalse("Should not be similar with 90% threshold", result)
    }
    
    @Test
    fun `isValidHash returns true for valid 64-bit binary hash`() {
        val validHash = "1010101010101010101010101010101010101010101010101010101010101010"
        
        assertTrue("Valid hash should pass validation", hasher.isValidHash(validHash))
    }
    
    @Test
    fun `isValidHash returns false for invalid length`() {
        val shortHash = "101010"
        val longHash = "10101010101010101010101010101010101010101010101010101010101010101"
        
        assertFalse("Short hash should fail", hasher.isValidHash(shortHash))
        assertFalse("Long hash should fail", hasher.isValidHash(longHash))
    }
    
    @Test
    fun `isValidHash returns false for non-binary characters`() {
        val invalidHash = "101010101010101010101010101010101010101010101010101010101010101X"
        
        assertFalse("Hash with non-binary char should fail", hasher.isValidHash(invalidHash))
    }
    
    @Test
    fun `calculateImageSimilarity handles invalid hashes gracefully`() {
        val validHash = "1010101010101010101010101010101010101010101010101010101010101010"
        val invalidHash = "invalid"
        
        val similarity = hasher.calculateImageSimilarity(validHash, invalidHash)
        
        assertEquals("Invalid hash should return 0% similarity", 0.0, similarity, 0.01)
    }
}

