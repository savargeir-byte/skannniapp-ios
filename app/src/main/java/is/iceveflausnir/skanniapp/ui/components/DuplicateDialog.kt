package `is`.iceveflausnir.skanniapp.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import `is`.iceveflausnir.skanniapp.utils.DuplicateCandidate
import `is`.iceveflausnir.skanniapp.utils.MatchType
import java.text.SimpleDateFormat
import java.util.*

/**
 * Dialog showing potential duplicate invoices with comparison
 */
@Composable
fun DuplicateWarningDialog(
    candidates: List<DuplicateCandidate>,
    onKeepBoth: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
        },
        title = {
            Text(
                text = "Mögulegur tvítekinn reikningur",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Þessi reikningur kann að vera til nú þegar:",
                    style = MaterialTheme.typography.bodyMedium
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Show top 3 candidates
                candidates.take(3).forEach { candidate ->
                    DuplicateCandidateCard(candidate)
                }
                
                if (candidates.size > 3) {
                    Text(
                        text = "... og ${candidates.size - 3} ${if (candidates.size - 3 == 1) "annar" else "aðrir"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Warning message
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tvíteknir reikningar geta valdið villum í bókhaldi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onKeepBoth,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Vista hvort sem er")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Hætta við")
            }
        }
    )
}

/**
 * Card showing details of a duplicate candidate
 */
@Composable
private fun DuplicateCandidateCard(candidate: DuplicateCandidate) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = when {
            candidate.similarity >= 95.0 -> androidx.compose.foundation.BorderStroke(
                2.dp,
                MaterialTheme.colorScheme.error
            )
            candidate.matchType == MatchType.BOTH -> androidx.compose.foundation.BorderStroke(
                2.dp,
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            )
            else -> null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            candidate.invoice.imageUri?.let { uri ->
                AsyncImage(
                    model = uri,
                    contentDescription = "Reikningsm mynd",
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        )
                )
            }
            
            // Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Vendor
                Text(
                    text = candidate.invoice.vendorName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                
                // Amount
                Text(
                    text = "${"%,.0f".format(candidate.invoice.amount)} kr",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                
                // Date
                Text(
                    text = formatDate(candidate.invoice.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Similarity badge
                SimilarityBadge(
                    similarity = candidate.similarity,
                    matchType = candidate.matchType
                )
            }
        }
    }
}

/**
 * Badge showing similarity percentage and match type
 */
@Composable
private fun SimilarityBadge(
    similarity: Double,
    matchType: MatchType
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Similarity chip
        if (similarity > 0.0) {
            AssistChip(
                onClick = { },
                label = {
                    Text(
                        text = "Líkindi: ${similarity.toInt()}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = when {
                        similarity >= 95 -> MaterialTheme.colorScheme.errorContainer
                        similarity >= 90 -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    labelColor = when {
                        similarity >= 90 -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                modifier = Modifier.height(24.dp)
            )
        }
        
        // Match type chip
        val (matchLabel, matchColor) = when (matchType) {
            MatchType.BOTH -> "Mynd + Gögn" to MaterialTheme.colorScheme.error
            MatchType.IMAGE_HASH -> "Mynd" to MaterialTheme.colorScheme.tertiary
            MatchType.METADATA -> "Gögn" to MaterialTheme.colorScheme.secondary
        }
        
        AssistChip(
            onClick = { },
            label = {
                Text(
                    text = matchLabel,
                    style = MaterialTheme.typography.labelSmall
                )
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = matchColor.copy(alpha = 0.2f),
                labelColor = matchColor
            ),
            modifier = Modifier.height(24.dp)
        )
    }
}

/**
 * Format Date to Icelandic date string
 */
private fun formatDate(date: Date): String {
    val format = SimpleDateFormat("d. MMMM yyyy", Locale("is"))
    return format.format(date)
}
