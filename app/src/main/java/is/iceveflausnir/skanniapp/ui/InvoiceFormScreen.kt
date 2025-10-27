package `is`.iceveflausnir.skanniapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `is`.iceveflausnir.skanniapp.model.InvoiceRecord
import `is`.iceveflausnir.skanniapp.ui.components.CategoryDropdown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceFormScreen(
    invoice: InvoiceRecord? = null,
    onSave: (InvoiceRecord) -> Unit = {},
    onBack: () -> Unit = {},
    onShare: () -> Unit = {},
    onOpenImage: () -> Unit = {},
    onDelete: () -> Unit = {},
    onViewOverview: () -> Unit = {},
    onViewNotes: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onExportCsv: () -> Unit = {},
    onSendEmail: () -> Unit = {},
    onExportJson: () -> Unit = {}
) {
    var seljandi by remember { mutableStateOf(invoice?.vendor ?: "") }
    var reikningsnr by remember { mutableStateOf(invoice?.invoiceNumber ?: "") }
    var dagsetning by remember { mutableStateOf(invoice?.date ?: "") }
    var upphaeð by remember { mutableStateOf(invoice?.amount?.toString() ?: "") }
    var vsk by remember { mutableStateOf(invoice?.vat?.toString() ?: "") }
    var vsk24 by remember { mutableStateOf(invoice?.vat24?.toString() ?: "") }
    var vsk11 by remember { mutableStateOf(invoice?.vat11?.toString() ?: "") }
    var category by remember { mutableStateOf(invoice?.categoryId ?: "Óflokkaður") }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF66BB6A), // Lighter green at center
                        Color(0xFF4CAF50), // Medium green
                        Color(0xFF388E3C), // Darker green
                        Color(0xFF2E7D32), // Even darker
                        Color(0xFF1B5E20)  // Darkest green at edges
                    ),
                    radius = 1200f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Top bar with back button and actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(
                        Color.White.copy(alpha = 0.2f),
                        RoundedCornerShape(12.dp)
                    )
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Til baka",
                        tint = Color.White
                    )
                }

                Text(
                    text = "Breyta reikningi",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenImage,
                        modifier = Modifier.background(
                            Color.White.copy(alpha = 0.2f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = "Skoða mynd",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.background(
                            Color.White.copy(alpha = 0.2f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "Deila",
                            tint = Color.White
                        )
                    }
                }
            }

            // Scrollable content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Invoice Details Card (like OverviewScreen)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.95f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Section header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Receipt,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "Upplýsingar um reikning",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2937)
                            )
                        }

                        HorizontalDivider(color = Color(0xFFE5E7EB))

                        // Form fields
                        ModernFormField(
                            label = "Seljandi",
                            value = seljandi,
                            onValueChange = { seljandi = it },
                            icon = Icons.Default.Store
                        )

                        ModernFormField(
                            label = "Reikningsnúmer",
                            value = reikningsnr,
                            onValueChange = { reikningsnr = it },
                            keyboardType = KeyboardType.Text,
                            icon = Icons.Default.Tag
                        )

                        ModernFormField(
                            label = "Dagsetning",
                            value = dagsetning,
                            onValueChange = { dagsetning = it },
                            icon = Icons.Default.CalendarToday
                        )

                        // Category dropdown
                        CategoryDropdown(
                            selectedCategory = category,
                            onCategorySelected = { category = it },
                            modifier = Modifier.fillMaxWidth()
                        )

                        ModernFormField(
                            label = "Upphæð (kr)",
                            value = upphaeð,
                            onValueChange = { upphaeð = it },
                            keyboardType = KeyboardType.Decimal,
                            icon = Icons.Default.AttachMoney
                        )

                        ModernFormField(
                            label = "VSK samtals (kr)",
                            value = vsk,
                            onValueChange = { vsk = it },
                            keyboardType = KeyboardType.Decimal,
                            icon = Icons.Default.Percent
                        )

                        // VSK breakdown section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ModernFormField(
                                label = "VSK 24% (kr)",
                                value = vsk24,
                                onValueChange = { vsk24 = it },
                                keyboardType = KeyboardType.Decimal,
                                icon = Icons.Default.Percent,
                                modifier = Modifier.weight(1f)
                            )

                            ModernFormField(
                                label = "VSK 11% (kr)",
                                value = vsk11,
                                onValueChange = { vsk11 = it },
                                keyboardType = KeyboardType.Decimal,
                                icon = Icons.Default.Percent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Action Buttons Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.95f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Aðgerðir",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Save button
                        Button(
                            onClick = {
                                invoice?.let { original ->
                                    val updatedInvoice = original.copy(
                                        vendor = seljandi,
                                        invoiceNumber = reikningsnr,
                                        date = dagsetning,
                                        amount = upphaeð.toDoubleOrNull() ?: original.amount,
                                        vat = vsk.toDoubleOrNull() ?: original.vat,
                                        vat24 = vsk24.toDoubleOrNull() ?: original.vat24,
                                        vat11 = vsk11.toDoubleOrNull() ?: original.vat11,
                                        categoryId = category,
                                        isManuallyClassified = true // Mark as manually classified
                                    )
                                    onSave(updatedInvoice)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4CAF50)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Vista breytingar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Delete button
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFEF4444)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                2.dp,
                                Color(0xFFEF4444)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Eyða reikningi",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        // Delete confirmation dialog
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Staðfesta eyðingu") },
                text = { Text("Ertu viss um að þú viljir eyða þessum reikningi?") },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteDialog = false
                            onDelete()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444)
                        )
                    ) {
                        Text("Eyða")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Hætta við")
                    }
                }
            )
        }
    }
}

@Composable
private fun ModernFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color(0xFF2E7D32),
                modifier = Modifier.size(20.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF2E7D32),
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF4CAF50),
                unfocusedBorderColor = Color(0xFF2E7D32).copy(alpha = 0.5f),
                focusedTextColor = Color(0xFF2E7D32),
                unfocusedTextColor = Color(0xFF2E7D32)
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
    }
}
