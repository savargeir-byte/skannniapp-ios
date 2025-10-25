package `is`.iceveflausnir.skanniapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import `is`.iceveflausnir.skanniapp.model.InvoiceRecord
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    notes: List<InvoiceRecord>,
    selectedMonth: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    onBack: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit = {},
    onOpenImage: (InvoiceRecord) -> Unit = {},
    onDelete: (InvoiceRecord) -> Unit = {},
    onEdit: (InvoiceRecord) -> Unit = {}
) {
    // var expandedInvoice by remember { mutableStateOf<InvoiceRecord?>(null) } // Fjarlægð tvöföld skilgreining
    var showMenu by remember { mutableStateOf(false) }

    val monthNotes = notes.filter {
        try {
            val ym = YearMonth.parse(it.date.substring(0, 7))
            ym == selectedMonth
        } catch (e: Exception) {
            false
        }
    }
    val totalAmount = monthNotes.sumOf { it.amount }
    val totalVat = monthNotes.sumOf { it.vat ?: 0.0 }
    val totalVat24 = monthNotes.sumOf { it.vat24 ?: 0.0 }
    val totalVat11 = monthNotes.sumOf { it.vat11 ?: 0.0 }

    val sheetState = rememberModalBottomSheetState()
    var showSheet by remember { mutableStateOf(false) }
    var expandedInvoice by remember { mutableStateOf<InvoiceRecord?>(null) }
    var showImageViewer by remember { mutableStateOf(false) }
    var selectedImagePath by remember { mutableStateOf<String?>(null) }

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
        // Top-right menu overlay
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.MoreVert, contentDescription = "Valmynd", tint = Color.White)
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Flytja út CSV") },
                    onClick = { showMenu = false; onExportCsv() },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = { Text("Flytja út JSON") },
                    onClick = { showMenu = false; onExportJson() },
                    leadingIcon = { Icon(Icons.Default.DataObject, contentDescription = null) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header with SkanniApp logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                
                // SkanniApp logo
                Icon(
                    Icons.Default.Receipt,
                    contentDescription = "SkanniApp",
                    modifier = Modifier.size(32.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    "Yfirlit reikninga",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Month selection dropdown
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.95f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                var expanded by remember { mutableStateOf(false) }
                val months = listOf(
                    "2025-01", "2025-02", "2025-03", "2025-04", "2025-05", "2025-06",
                    "2025-07", "2025-08", "2025-09", "2025-10", "2025-11", "2025-12"
                )
                
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Velja mánuð",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = selectedMonth.toString(),
                            onValueChange = { },
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF4CAF50),
                                unfocusedBorderColor = Color(0xFF2E7D32)
                            )
                        )
                        
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            months.forEach { month ->
                                DropdownMenuItem(
                                    text = { Text(month) },
                                    onClick = {
                                        onMonthChange(YearMonth.parse(month))
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Statistics Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.95f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        "Tölfræði fyrir ${selectedMonth}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Statistics in grid layout
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatisticItem(
                                title = "Fjöldi",
                                value = "${monthNotes.size}",
                                icon = Icons.Default.Receipt
                            )
                            
                            StatisticItem(
                                title = "Heildartala",
                                value = "${"%.0f".format(totalAmount)} kr",
                                icon = Icons.Default.AttachMoney
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // VSK breakdown
                        if (totalVat24 > 0 || totalVat11 > 0) {
                            // Show breakdown when we have categorized VAT
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatisticItem(
                                    title = "VSK Alls",
                                    value = "${"%.0f".format(totalVat)} kr",
                                    icon = Icons.Default.Percent
                                )
                                if (totalVat24 > 0) {
                                    StatisticItem(
                                        title = "VSK 24%",
                                        value = "${"%.0f".format(totalVat24)} kr",
                                        icon = Icons.Default.Percent
                                    )
                                }
                            }
                            if (totalVat11 > 0) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    StatisticItem(
                                        title = "VSK 11%",
                                        value = "${"%.0f".format(totalVat11)} kr",
                                        icon = Icons.Default.Percent
                                    )
                                }
                            }
                        } else {
                            // Just show total VSK when no breakdown available
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                StatisticItem(
                                    title = "VSK",
                                    value = "${"%.0f".format(totalVat)} kr",
                                    icon = Icons.Default.Percent
                                )
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Reikningar button
            Button(
                onClick = { showSheet = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8F5E9)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Receipt,
                        contentDescription = null,
                        tint = Color(0xFF2E7D32)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Reikningar (${monthNotes.size})",
                        color = Color(0xFF2E7D32),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Ice Veflausnir logo at bottom
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Powered by",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "ICE Veflausnir",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }
        
        // Bottom Sheet fyrir reikningalista
        if (showSheet) {
            ModalBottomSheet(
                onDismissRequest = { showSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        "Reikningar (${monthNotes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        // Raða eftir ID (timestamp) - nýjasta efst
                        items(monthNotes.sortedByDescending { it.id }) { invoice ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable { expandedInvoice = invoice },
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            invoice.vendor.ifBlank { "Óþekkt seljandi" },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF2E7D32),
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!invoice.invoiceNumber.isNullOrBlank()) {
                                            Text(
                                                "Reikn. nr: ${invoice.invoiceNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF2E7D32).copy(alpha = 0.7f)
                                            )
                                        }
                                        Text(
                                            invoice.date,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF2E7D32).copy(alpha = 0.7f)
                                        )
                                    }
                                    Text(
                                        "${"%.0f".format(invoice.amount)} kr",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF2E7D32),
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                    
                                    // Edit button
                                    IconButton(
                                        onClick = { 
                                            onEdit(invoice)
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Breyta",
                                            tint = Color(0xFF2E7D32)
                                        )
                                    }
                                    
                                    // Delete button
                                    IconButton(
                                        onClick = { 
                                            onDelete(invoice)
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Eyða",
                                            tint = Color.Red
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    
    // Expanded invoice dialog
    expandedInvoice?.let { invoice ->
        ExpandedInvoiceDialog(
            invoice = invoice,
            onDismiss = { expandedInvoice = null },
            onOpenImage = {
                // Opna mynd í ImageViewerDialog í staðinn fyrir Intent
                selectedImagePath = invoice.imagePath
                showImageViewer = true
            },
            onDelete = {
                onDelete(invoice)
                expandedInvoice = null
            }
        )
    }
    
    // Image Viewer Dialog
    if (showImageViewer && selectedImagePath != null) {
        ImageViewerDialog(
            imagePath = selectedImagePath!!,
            onDismiss = {
                showImageViewer = false
                selectedImagePath = null
            }
        )
    }
}

@Composable
private fun StatisticItem(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFF4CAF50),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2E7D32)
        )
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF2E7D32).copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun InvoiceItem(
    invoice: InvoiceRecord,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF4CAF50).copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    invoice.vendor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
                Text(
                    "${"%.0f".format(invoice.amount)} kr",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4CAF50)
                )
            }
            
            Text(
                invoice.date,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF2E7D32).copy(alpha = 0.7f)
            )
            
            // Display items summary if available
            if (!invoice.itemsSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        Icons.Default.ShoppingCart,
                        contentDescription = "Vörur",
                        modifier = Modifier.size(14.dp),
                        tint = Color(0xFF2E7D32).copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        invoice.itemsSummary!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2E7D32).copy(alpha = 0.6f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpandedInvoiceDialog(
    invoice: InvoiceRecord,
    onDismiss: () -> Unit,
    onOpenImage: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.95f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Reiknings upplýsingar",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFF2E7D32),
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Company/Vendor
                DetailRow("Fyrirtæki:", invoice.vendor)
                // Invoice Number
                if (!invoice.invoiceNumber.isNullOrBlank()) {
                    DetailRow("Reikningsnúmer:", invoice.invoiceNumber!!)
                }
                // Date
                DetailRow("Dagsetning:", invoice.date)
                // Amount
                DetailRow("Upphæð:", "${"%.0f".format(invoice.amount)} kr")
                
                // Items summary if available
                if (!invoice.itemsSummary.isNullOrBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        thickness = 1.dp,
                        color = Color(0xFF2E7D32).copy(alpha = 0.2f)
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ShoppingCart,
                                contentDescription = "Vörur",
                                modifier = Modifier.size(18.dp),
                                tint = Color(0xFF2E7D32)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Vörur:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF2E7D32)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            invoice.itemsSummary!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF2E7D32).copy(alpha = 0.8f),
                            modifier = Modifier.padding(start = 26.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        thickness = 1.dp,
                        color = Color(0xFF2E7D32).copy(alpha = 0.2f)
                    )
                }
                
                // VAT with breakdown if available
                if (invoice.vat24 > 0 || invoice.vat11 > 0) {
                    // Show breakdown
                    DetailRow("VSK:", "${"%.0f".format(invoice.vat)} kr")
                    if (invoice.vat24 > 0) {
                        DetailRow("  • VSK 24%:", "${"%.0f".format(invoice.vat24)} kr")
                    }
                    if (invoice.vat11 > 0) {
                        DetailRow("  • VSK 11%:", "${"%.0f".format(invoice.vat11)} kr")
                    }
                } else {
                    // Show total only
                    DetailRow("VSK:", "${"%.0f".format(invoice.vat)} kr")
                }
                
                // Subtotal (derived)
                val netAmount = kotlin.math.max(0.0, kotlin.math.round(invoice.amount - invoice.vat))
                DetailRow("Án VSK:", "${"%.0f".format(netAmount)} kr")
                // Total
                DetailRow(
                    "Heildarupphæð:",
                    "${"%.0f".format(invoice.amount)} kr",
                    isTotal = true
                )

                // Bottom action buttons row (left side): View Image and Delete
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // View Image button
                    FilledTonalIconButton(
                        onClick = onOpenImage,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xFFE8F5E9), // light green bg
                            contentColor = Color(0xFF2E7D32) // green icon
                        )
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Skoða mynd")
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Delete button (red X)
                    FilledIconButton(
                        onClick = { showDeleteConfirm = true },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFFFFEBEE), // light red bg
                            contentColor = Color(0xFFD32F2F) // red icon
                        )
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Eyða")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Color(0xFF4CAF50)
                )
            ) {
                Text("Loka")
            }
        },
        containerColor = Color.White,
        titleContentColor = Color(0xFF2E7D32),
        textContentColor = Color(0xFF2E7D32)
    )

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text("Staðfesting", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
            },
            text = {
                Text("Ertu viss um að þú viljir eyða færslu?", color = Color(0xFF2E7D32))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD32F2F))
                ) {
                    Text("Já!")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF2E7D32))
                ) {
                    Text("Nei!")
                }
            },
            containerColor = Color.White,
            titleContentColor = Color(0xFFD32F2F),
            textContentColor = Color(0xFF2E7D32)
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    isTotal: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal,
            color = Color(0xFF2E7D32)
        )
        Text(
            value,
            style = if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal,
            color = if (isTotal) Color(0xFF4CAF50) else Color(0xFF2E7D32)
        )
    }
}

@Composable
private fun ImageViewerDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Image with Coil - handles both local files and URLs
            AsyncImage(
                model = imagePath,
                contentDescription = "Reikningur",
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onDismiss() },
                contentScale = ContentScale.Fit,
                error = painterResource(android.R.drawable.ic_menu_report_image),
                placeholder = painterResource(android.R.drawable.ic_menu_gallery)
            )
            
            // Close button at top right - þarf að vera EFTIR mynd svo það sé ofan á
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Loka",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
