package `is`.iceveflausnir.skanniapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    onBack: () -> Unit,
    onViewOverview: () -> Unit = {},
    onViewNotes: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onExportCsv: () -> Unit = {},
    onSendEmail: () -> Unit = {},
    onNavigateToHelp: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF4CAF50),
                        Color(0xFF2E7D32),
                        Color(0xFF1B5E20)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                
                Text(
                    "Valmynd",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Menu Items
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
                        "Valmöguleikar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                    
                    MenuItemButton(
                        text = "Yfirlit",
                        icon = Icons.Default.Assessment,
                        onClick = onViewOverview
                    )
                    
                    MenuItemButton(
                        text = "Mínir reikningar",
                        icon = Icons.Default.Note,
                        onClick = onViewNotes
                    )
                    
                    MenuItemButton(
                        text = "Skanna",
                        icon = Icons.Default.Camera,
                        onClick = onOpenScanner
                    )
                    
                    MenuItemButton(
                        text = "Útflutningur",
                        icon = Icons.Default.FileUpload,
                        onClick = onExportCsv
                    )
                    
                    MenuItemButton(
                        text = "Senda tölvupóst",
                        icon = Icons.Default.Email,
                        onClick = onSendEmail
                    )
                    
                    MenuItemButton(
                        text = "Hjálp",
                        icon = Icons.Default.Help,
                        onClick = onNavigateToHelp
                    )
                    
                    MenuItemButton(
                        text = "Um appið",
                        icon = Icons.Default.Info,
                        onClick = onNavigateToAbout
                    )
                    
                    Divider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = Color(0xFF2E7D32).copy(alpha = 0.2f)
                    )
                    
                    MenuItemButton(
                        text = "Skrá út",
                        icon = Icons.Default.Logout,
                        onClick = onSignOut,
                        isDestructive = true
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuItemButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (isDestructive) Color.Red else Color(0xFF2E7D32)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
