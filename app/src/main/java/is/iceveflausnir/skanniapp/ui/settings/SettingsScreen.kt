package `is`.iceveflausnir.skanniapp.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `is`.iceveflausnir.skanniapp.utils.SettingsManager
import android.widget.Toast
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onCloudSync: () -> Unit,
    onBackup: () -> Unit,
    syncStatus: String = "Ekki tengt",
    onExportSettings: () -> Unit = {},
    onImportSettings: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onAbout: () -> Unit = {},
    onHelp: () -> Unit = {},
    onThemeChanged: (String) -> Unit = {},
    onLanguageChanged: (String) -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser = FirebaseAuth.getInstance().currentUser
    var showSyncDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var isAutoSyncEnabled by remember { mutableStateOf(true) }
    var isSyncIndicatorVisible by remember { mutableStateOf(true) }
    var selectedLanguage by remember { mutableStateOf(if (SettingsManager.getLanguage(context) == "en") "English" else "Íslenska") }
    var selectedTheme by remember { mutableStateOf(
        when (SettingsManager.getThemeMode(context)) {
            "light" -> "Ljósa þema"
            "dark" -> "Dökkt þema"
            else -> "Kerfissjálfgefið"
        }
    ) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stillingar") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Til baka")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // User Profile Section
            item {
                if (currentUser != null) {
                    SettingsSection(title = "Notandi") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Profile picture or default icon
                                if (currentUser.photoUrl != null) {
                                    AsyncImage(
                                        model = currentUser.photoUrl,
                                        contentDescription = "Notandamynd",
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "Notandi",
                                        modifier = Modifier.size(64.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                
                                Spacer(modifier = Modifier.width(16.dp))
                                
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = currentUser.displayName ?: "Notandi",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = currentUser.email ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                
                                IconButton(
                                    onClick = { showSignOutDialog = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Logout,
                                        contentDescription = "Skrá út",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                } else {
                    SettingsSection(title = "Notandi") {
                        SettingsItem(
                            icon = Icons.Default.AccountCircle,
                            title = "Ekki innskráður",
                            subtitle = "Smelltu til að skrá þig inn"
                        )
                    }
                }
            }
            
            // Cloud & Sync Section
            item {
                SettingsSection(title = "Cloud & Samstilling") {
                    SettingsItem(
                        icon = Icons.Default.Cloud,
                        title = "Cloud Staða",
                        subtitle = syncStatus,
                        trailing = {
                            IconButton(onClick = { showSyncDialog = true }) {
                                Icon(Icons.Default.Sync, contentDescription = "Samstilla")
                            }
                        }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.CloudSync,
                        title = "Sjálfvirk samstilling",
                        subtitle = "Samstilla sjálfkrafa við cloud",
                        trailing = {
                            Switch(
                                checked = isAutoSyncEnabled,
                                onCheckedChange = { isAutoSyncEnabled = it }
                            )
                        }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.Backup,
                        title = "Búa til öryggisafrit",
                        subtitle = "Vista öll gögn í cloud",
                        onClick = onBackup
                    )
                }
            }
            
            // OCR & AI Section
            item {
                SettingsSection(title = "OCR & AI") {
                    SettingsItem(
                        icon = Icons.Default.Psychology,
                        title = "AI Lærdómskerfi",
                        subtitle = "Virkja sjálfvirkan lærdóm úr leiðréttingum",
                        trailing = {
                            Switch(
                                checked = true,
                                onCheckedChange = { }
                            )
                        }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.AutoFixHigh,
                        title = "Sjálfvirkar leiðréttingar",
                        subtitle = "Nota lærðar leiðréttingar sjálfkrafa",
                        trailing = {
                            Switch(
                                checked = true,
                                onCheckedChange = { }
                            )
                        }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.Insights,
                        title = "Sýna gæðamælikvarða",
                        subtitle = "Sýna traust og gæði í rauntíma",
                        trailing = {
                            Switch(
                                checked = isSyncIndicatorVisible,
                                onCheckedChange = { isSyncIndicatorVisible = it }
                            )
                        }
                    )
                }
            }
            
            // Data Management Section
            item {
                SettingsSection(title = "Gagnastjórnun") {
                    SettingsItem(
                        icon = Icons.Default.FileUpload,
                        title = "Flytja út stillingar",
                        subtitle = "Vista stillingar í skrá",
                        onClick = onExportSettings
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.FileDownload,
                        title = "Flytja inn stillingar",
                        subtitle = "Lesa stillingar úr skrá",
                        onClick = onImportSettings
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.CleaningServices,
                        title = "Hreinsa skyndiminni",
                        subtitle = "Eyða tímabundnum skrám",
                        onClick = onClearCache
                    )
                }
            }
            
            // Language & Display Section
            item {
                SettingsSection(title = "Tungumál & Birting") {
                    SettingsItem(
                        icon = Icons.Default.Language,
                        title = "Tungumál",
                        subtitle = selectedLanguage,
                        onClick = {
                            showLanguagePicker = true
                        }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.Palette,
                        title = "Þema",
                        subtitle = selectedTheme,
                        onClick = {
                            showThemePicker = true
                        }
                    )
                }
            }
            
            // About Section
            item {
                SettingsSection(title = "Um appið") {
                    SettingsItem(
                        icon = Icons.Default.Info,
                        title = "Útgáfa",
                        subtitle = "SkanniApp v1.0.31",
                        onClick = onAbout
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.Help,
                        title = "Hjálp & Stuðningur",
                        subtitle = "Opna hjálparskjöl",
                        onClick = onHelp
                    )
                }
            }
        }
    }
    
    // Sync Dialog
    if (showSyncDialog) {
        AlertDialog(
            onDismissRequest = { showSyncDialog = false },
            title = { Text("Cloud Samstilling") },
            text = { Text("Viltu samstilla öll gögn við cloud núna?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCloudSync()
                        showSyncDialog = false
                    }
                ) {
                    Text("Samstilla")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncDialog = false }) {
                    Text("Hætta við")
                }
            }
        )
    }

    // Sign Out Dialog
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Skrá út") },
            text = { 
                Text("Ertu viss um að þú viljir skrá þig út? Gögn sem ekki hafa verið samstillt við cloud gætu tapast.") 
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        FirebaseAuth.getInstance().signOut()
                        onSignOut()
                        showSignOutDialog = false
                        Toast.makeText(context, "Útskráður", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Skrá út")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Hætta við")
                }
            }
        )
    }

    // Theme Picker Dialog
    if (showThemePicker) {
        AlertDialog(
            onDismissRequest = { showThemePicker = false },
            title = { Text("Velja þema") },
            text = {
                Column {
                    ThemeOptionRow(label = "Kerfissjálfgefið", selected = SettingsManager.getThemeMode(context) == "system") {
                        SettingsManager.setThemeMode(context, "system")
                        selectedTheme = "Kerfissjálfgefið"
                        onThemeChanged("system")
                        Toast.makeText(context, "Kerfissjálfgefið þema", Toast.LENGTH_SHORT).show()
                        showThemePicker = false
                    }
                    ThemeOptionRow(label = "Ljósa þema", selected = SettingsManager.getThemeMode(context) == "light") {
                        SettingsManager.setThemeMode(context, "light")
                        selectedTheme = "Ljósa þema"
                        onThemeChanged("light")
                        Toast.makeText(context, "Ljósa þema virkt", Toast.LENGTH_SHORT).show()
                        showThemePicker = false
                    }
                    ThemeOptionRow(label = "Dökkt þema", selected = SettingsManager.getThemeMode(context) == "dark") {
                        SettingsManager.setThemeMode(context, "dark")
                        selectedTheme = "Dökkt þema"
                        onThemeChanged("dark")
                        Toast.makeText(context, "Dökkt þema virkt", Toast.LENGTH_SHORT).show()
                        showThemePicker = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemePicker = false }) { Text("Loka") }
            }
        )
    }

    // Language Picker Dialog
    if (showLanguagePicker) {
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text("Velja tungumál") },
            text = {
                Column {
                    LanguageOptionRow(label = "Íslenska", selected = SettingsManager.getLanguage(context) == "is") {
                        SettingsManager.setLanguage(context, "is")
                        selectedLanguage = "Íslenska"
                        onLanguageChanged("is")
                        Toast.makeText(context, "Íslenska valin", Toast.LENGTH_SHORT).show()
                        showLanguagePicker = false
                    }
                    LanguageOptionRow(label = "English", selected = SettingsManager.getLanguage(context) == "en") {
                        SettingsManager.setLanguage(context, "en")
                        selectedLanguage = "English"
                        onLanguageChanged("en")
                        Toast.makeText(context, "English selected", Toast.LENGTH_SHORT).show()
                        showLanguagePicker = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) { Text("Loka") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        content()
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = { onClick?.invoke() },
        modifier = Modifier.fillMaxWidth(),
        enabled = onClick != null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            
            trailing?.invoke()
        }
    }
}

@Composable
private fun ThemeOptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun LanguageOptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
