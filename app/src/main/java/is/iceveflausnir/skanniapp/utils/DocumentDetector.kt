package `is`.iceveflausnir.skanniapp.utils

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Document edge detection and perspective correction using OpenCV
 */
class DocumentDetector {
    
    companion object {
        private const val TAG = "DocumentDetector"
        
        // Minimum contour area to be considered a document (percentage of image)
        private const val MIN_CONTOUR_AREA_PERCENT = 0.2
        
        // Maximum number of corners for a valid document
        private const val MAX_CORNERS = 4
    }
    
    data class DocumentCorners(
        val topLeft: Point,
        val topRight: Point,
        val bottomRight: Point,
        val bottomLeft: Point,
        val confidence: Float
    )
    
    /**
     * Detect document edges in the image
     * Returns corners if found, null otherwise
     */
    fun detectDocument(bitmap: Bitmap): DocumentCorners? {
        return try {
            val mat = Mat()
            Utils.bitmapToMat(bitmap, mat)
            
            // Convert to grayscale
            val gray = Mat()
            Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            
            // Apply Gaussian blur to reduce noise
            val blurred = Mat()
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
            
            // Adaptive threshold for better edge detection in varying lighting
            val thresh = Mat()
            Imgproc.adaptiveThreshold(
                blurred,
                thresh,
                255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY,
                11,
                2.0
            )
            
            // Edge detection using Canny
            val edges = Mat()
            Imgproc.Canny(thresh, edges, 50.0, 150.0)
            
            // Dilate to connect nearby edges
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
            Imgproc.dilate(edges, edges, kernel)
            
            // Find contours
            val contours = mutableListOf<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(
                edges,
                contours,
                hierarchy,
                Imgproc.RETR_EXTERNAL,
                Imgproc.CHAIN_APPROX_SIMPLE
            )
            
            // Sort contours by area (largest first)
            val minArea = mat.size().area() * MIN_CONTOUR_AREA_PERCENT
            val validContours = contours
                .filter { Imgproc.contourArea(it) > minArea }
                .sortedByDescending { Imgproc.contourArea(it) }
            
            // Find the best quadrilateral
            for (contour in validContours) {
                val peri = Imgproc.arcLength(MatOfPoint2f(*contour.toArray()), true)
                val approx = MatOfPoint2f()
                Imgproc.approxPolyDP(MatOfPoint2f(*contour.toArray()), approx, 0.02 * peri, true)
                
                if (approx.rows() == MAX_CORNERS) {
                    val corners = orderCorners(approx.toArray())
                    val confidence = calculateConfidence(corners, mat.size())
                    
                    if (confidence > 0.5f) {
                        Log.d(TAG, "Document detected with confidence: $confidence")
                        
                        // Clean up
                        mat.release()
                        gray.release()
                        blurred.release()
                        thresh.release()
                        edges.release()
                        hierarchy.release()
                        
                        return DocumentCorners(
                            topLeft = corners[0],
                            topRight = corners[1],
                            bottomRight = corners[2],
                            bottomLeft = corners[3],
                            confidence = confidence
                        )
                    }
                }
            }
            
            // Clean up
            mat.release()
            gray.release()
            blurred.release()
            thresh.release()
            edges.release()
            hierarchy.release()
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error detecting document", e)
            null
        }
    }
    
    /**
     * Apply perspective transformation to correct document skew
     */
    fun applyPerspectiveCorrection(bitmap: Bitmap, corners: DocumentCorners): Bitmap? {
        return try {
            val srcMat = Mat()
            Utils.bitmapToMat(bitmap, srcMat)
            
            // Source points (detected corners)
            val srcPoints = MatOfPoint2f(
                corners.topLeft,
                corners.topRight,
                corners.bottomRight,
                corners.bottomLeft
            )
            
            // Calculate destination size
            val width = max(
                distance(corners.topLeft, corners.topRight),
                distance(corners.bottomLeft, corners.bottomRight)
            ).toInt()
            
            val height = max(
                distance(corners.topLeft, corners.bottomLeft),
                distance(corners.topRight, corners.bottomRight)
            ).toInt()
            
            // Destination points (rectangle)
            val dstPoints = MatOfPoint2f(
                Point(0.0, 0.0),
                Point(width.toDouble(), 0.0),
                Point(width.toDouble(), height.toDouble()),
                Point(0.0, height.toDouble())
            )
            
            // Get perspective transform matrix
            val transformMatrix = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
            
            // Apply transformation
            val dstMat = Mat()
            Imgproc.warpPerspective(
                srcMat,
                dstMat,
                transformMatrix,
                Size(width.toDouble(), height.toDouble())
            )
            
            // Convert back to bitmap
            val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dstMat, result)
            
            // Clean up
            srcMat.release()
            dstMat.release()
            transformMatrix.release()
            
            Log.d(TAG, "Perspective correction applied: ${width}x${height}")
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error applying perspective correction", e)
            null
        }
    }
    
    /**
     * Normalize contrast and brightness
     */
    fun normalizeImage(bitmap: Bitmap): Bitmap {
        return try {
            val mat = Mat()
            Utils.bitmapToMat(bitmap, mat)
            
            // Convert to LAB color space
            val lab = Mat()
            Imgproc.cvtColor(mat, lab, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(lab, lab, Imgproc.COLOR_RGB2Lab)
            
            // Split channels
            val channels = mutableListOf<Mat>()
            Core.split(lab, channels)
            
            // Apply CLAHE (Contrast Limited Adaptive Histogram Equalization) to L channel
            val clahe = Imgproc.createCLAHE(2.0, Size(8.0, 8.0))
            clahe.apply(channels[0], channels[0])
            
            // Merge channels back
            Core.merge(channels, lab)
            
            // Convert back to RGB
            val result = Mat()
            Imgproc.cvtColor(lab, result, Imgproc.COLOR_Lab2RGB)
            Imgproc.cvtColor(result, result, Imgproc.COLOR_RGB2RGBA)
            
            // Convert to bitmap
            val normalizedBitmap = Bitmap.createBitmap(
                bitmap.width,
                bitmap.height,
                Bitmap.Config.ARGB_8888
            )
            Utils.matToBitmap(result, normalizedBitmap)
            
            // Clean up
            mat.release()
            lab.release()
            result.release()
            channels.forEach { it.release() }
            
            Log.d(TAG, "Image normalized with CLAHE")
            normalizedBitmap
        } catch (e: Exception) {
            Log.e(TAG, "Error normalizing image", e)
            bitmap
        }
    }
    
    /**
     * Order corners: top-left, top-right, bottom-right, bottom-left
     */
    private fun orderCorners(points: Array<Point>): Array<Point> {
        val sorted = points.sortedWith(compareBy({ it.y }, { it.x }))
        
        val top = sorted.take(2).sortedBy { it.x }
        val bottom = sorted.takeLast(2).sortedBy { it.x }
        
        return arrayOf(
            top[0],      // top-left
            top[1],      // top-right
            bottom[1],   // bottom-right
            bottom[0]    // bottom-left
        )
    }
    
    /**
     * Calculate confidence based on corner positions
     */
    private fun calculateConfidence(corners: Array<Point>, imageSize: Size): Float {
        // Check if corners form a reasonable quadrilateral
        val width = imageSize.width
        val height = imageSize.height
        
        // Corners should be within image bounds
        val inBounds = corners.all { 
            it.x >= 0 && it.x <= width && it.y >= 0 && it.y <= height 
        }
        if (!inBounds) return 0f
        
        // Calculate area ratio
        val contourArea = Imgproc.contourArea(MatOfPoint(*corners))
        val imageArea = imageSize.area()
        val areaRatio = (contourArea / imageArea).toFloat()
        
        // Document should cover significant portion of image
        if (areaRatio < 0.2f || areaRatio > 0.95f) return 0f
        
        // Check aspect ratio (receipts are usually taller than wide, but not extreme)
        val w = max(
            distance(corners[0], corners[1]),
            distance(corners[3], corners[2])
        )
        val h = max(
            distance(corners[0], corners[3]),
            distance(corners[1], corners[2])
        )
        val aspectRatio = if (w > h) w / h else h / w
        
        // Most receipts have aspect ratio between 1.2 and 3.0
        val aspectScore = when {
            aspectRatio < 1.2 -> 0.5f
            aspectRatio > 3.0 -> 0.7f
            else -> 1.0f
        }
        
        return (areaRatio * 0.6f + aspectScore * 0.4f).coerceIn(0f, 1f)
    }
    
    /**
     * Calculate Euclidean distance between two points
     */
    private fun distance(p1: Point, p2: Point): Double {
        val dx = p1.x - p2.x
        val dy = p1.y - p2.y
        return sqrt(dx * dx + dy * dy)
    }
    
    /**
     * Crop specific regions from image for targeted OCR
     * 
     * Divides the image into logical zones:
     * - TOP (0-25%): Header with vendor, invoice number, date
     * - MIDDLE (25-70%): Line items
     * - BOTTOM (70-100%): Totals, VAT, payment info
     */
    fun extractRegions(bitmap: Bitmap): Map<String, Bitmap> {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            
            val regions = mutableMapOf<String, Bitmap>()
            
            // Top region: Header, invoice #, date (0-25%)
            val topHeight = (height * 0.25).toInt()
            if (topHeight > 0) {
                regions["header"] = Bitmap.createBitmap(bitmap, 0, 0, width, topHeight)
            }
            
            // Upper-middle region: More context for invoice # and date (0-40%)
            val upperMidHeight = (height * 0.4).toInt()
            if (upperMidHeight > 0) {
                regions["upper_context"] = Bitmap.createBitmap(bitmap, 0, 0, width, upperMidHeight)
            }
            
            // Middle region: Line items (25-70%)
            val middleStart = topHeight
            val middleHeight = (height * 0.45).toInt()
            if (middleStart + middleHeight <= height) {
                regions["line_items"] = Bitmap.createBitmap(bitmap, 0, middleStart, width, middleHeight)
            }
            
            // Bottom region: Totals, VAT (70-100%)
            val bottomStart = (height * 0.7).toInt()
            val bottomHeight = height - bottomStart
            if (bottomStart < height && bottomHeight > 0) {
                regions["totals"] = Bitmap.createBitmap(bitmap, 0, bottomStart, width, bottomHeight)
            }
            
            // Bottom-heavy variant: Last 40% for amounts
            val bottomHeavyStart = (height * 0.6).toInt()
            val bottomHeavyHeight = height - bottomHeavyStart
            if (bottomHeavyStart < height && bottomHeavyHeight > 0) {
                regions["amounts_focused"] = Bitmap.createBitmap(bitmap, 0, bottomHeavyStart, width, bottomHeavyHeight)
            }
            
            Log.d(TAG, "Extracted ${regions.size} regions from ${width}x${height} image")
            regions
            
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting regions", e)
            emptyMap()
        }
    }
    
    /**
     * Apply advanced preprocessing for better OCR results
     * Combines multiple techniques for optimal text recognition
     */
    fun enhanceForOCR(bitmap: Bitmap, aggressive: Boolean = false): Bitmap {
        return try {
            val mat = Mat()
            Utils.bitmapToMat(bitmap, mat)
            
            // Convert to grayscale
            val gray = Mat()
            Imgproc.cvtColor(mat, gray, Imgproc.COLOR_RGBA2GRAY)
            
            // Denoise with bilateral filter (preserves edges)
            val denoised = Mat()
            Imgproc.bilateralFilter(gray, denoised, 9, 75.0, 75.0)
            
            // Apply CLAHE for better contrast
            val clahe = Imgproc.createCLAHE(3.0, Size(8.0, 8.0))
            val enhanced = Mat()
            clahe.apply(denoised, enhanced)
            
            // Sharpen text edges
            val sharpened = Mat()
            val kernel = Mat(3, 3, CvType.CV_32F)
            kernel.put(0, 0, 
                0.0, -1.0, 0.0,
                -1.0, 5.0, -1.0,
                0.0, -1.0, 0.0
            )
            Imgproc.filter2D(enhanced, sharpened, -1, kernel)
            
            val result: Mat
            
            if (aggressive) {
                // For very poor quality images: apply adaptive thresholding
                result = Mat()
                Imgproc.adaptiveThreshold(
                    sharpened,
                    result,
                    255.0,
                    Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                    Imgproc.THRESH_BINARY,
                    15,
                    5.0
                )
            } else {
                result = sharpened
            }
            
            // Convert back to RGBA for bitmap
            val rgba = Mat()
            Imgproc.cvtColor(result, rgba, Imgproc.COLOR_GRAY2RGBA)
            
            // Convert to bitmap
            val enhancedBitmap = Bitmap.createBitmap(
                bitmap.width,
                bitmap.height,
                Bitmap.Config.ARGB_8888
            )
            Utils.matToBitmap(rgba, enhancedBitmap)
            
            // Clean up
            mat.release()
            gray.release()
            denoised.release()
            enhanced.release()
            sharpened.release()
            result.release()
            rgba.release()
            
            Log.d(TAG, "Enhanced image for OCR (aggressive=$aggressive)")
            enhancedBitmap
            
        } catch (e: Exception) {
            Log.e(TAG, "Error enhancing image for OCR", e)
            bitmap
        }
    }
}
