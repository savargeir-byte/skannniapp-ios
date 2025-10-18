package io.github.saeargeir.skanniapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    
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
                    "Hjálp",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Content Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.95f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "Leiðbeiningar fyrir Skanni App",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                    
                    HelpSection(
                        title = "Hvernig á að skanna reikninga?",
                        icon = Icons.Default.Camera,
                        content = """
                            1. Ýttu á "Skanna" hnappinn á aðalskjánum
                            2. Haltu símanum yfir reikningnum og gangtu úr skugga um að textinn sé læsilegur
                            3. Ýttu á "Taka mynd" hnappinn
                            4. Appið mun sjálfkrafa greina:
                               • Nafn fyrirtækis
                               • Upphæð
                               • Dagsetningu
                               • VSK númer
                            5. Yfirfarðu upplýsingarnar og leiðréttu ef þörf krefur
                            6. Vistaðu reikninginn
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "OCR og AI greining",
                        icon = Icons.Default.Visibility,
                        content = """
                            Skanni notar háþróaða OCR (Optical Character Recognition) tækni:
                            
                            • ML Kit Text Recognition fyrir hraða greiningu
                            • Google Vision API fyrir nákvæma greiningu
                            • OpenAI GPT-4 Vision fyrir flóknar reikninga
                            
                            Kerfið lærir af þínum leiðréttingum og verður nákvæmara með tímanum.
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "Stjórna reikningum",
                        icon = Icons.Default.List,
                        content = """
                            • Skoða alla reikninga: Ýttu á "Mínir reikningar"
                            • Leita: Notaðu leitarstikuna efst
                            • Raða: Eftir dagsetningu, upphæð eða nafni
                            • Breyta: Ýttu á reikning til að opna hann
                            • Eyða: Strjúktu til vinstri á reikningi
                            • Útflutningur: Veldu "Útflutningur" í valmynd
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "Cloud Sync & Backup",
                        icon = Icons.Default.Cloud,
                        content = """
                            Þínir reikningar eru sjálfkrafa vistaðir í skýinu:
                            
                            • Sjálfvirk samstilling við Firebase
                            • Aðgangur frá öllum tækjum
                            • Örugg gagnageymsla
                            • Sjálfvirk backup
                            
                            Kveiktu á "Auto-Sync" í stillingum til að virkja.
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "Útflutningur gagna",
                        icon = Icons.Default.FileUpload,
                        content = """
                            Þú getur flutt út reikninga í eftirfarandi sniðum:
                            
                            • CSV fyrir Excel/Google Sheets
                            • JSON fyrir forritunarhæfni
                            • PDF fyrir prentvæn skjöl
                            
                            Veldu "Útflutningur" í valmynd og veldu tímabil.
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "Stillingar",
                        icon = Icons.Default.Settings,
                        content = """
                            Sérsníddu appið að þínum þörfum:
                            
                            • Þema: Ljóst, dökkt eða sjálfvirkt
                            • Tungumál: Íslenska eða enska
                            • OCR stillingar: Nákvæmni og hraði
                            • Tilkynningar og vibration
                            • Gagnastjórnun og cache hreinsa
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    HelpSection(
                        title = "Algengar spurningar",
                        icon = Icons.Default.Help,
                        content = """
                            Spurning: Hvers vegna greinist reikningurinn ekki rétt?
                            Svar: Gakktu úr skugga um gott ljós og læsilegan texta. Prófaðu að taka nýja mynd.
                            
                            Spurning: Hvernig tek ég afrit af gögnum mínum?
                            Svar: Notaðu "Útflutningur" valmöguleikann í valmynd.
                            
                            Spurning: Eru gögnin mín örugg?
                            Svar: Já, öll gögn eru dulkóðuð og vistuð örugglega í Firebase Cloud.
                        """.trimIndent()
                    )
                    
                    Divider(color = Color(0xFF2E7D32).copy(alpha = 0.2f))
                    
                    // Contact Section
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF2E7D32).copy(alpha = 0.1f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.ContactMail,
                                    contentDescription = "Contact",
                                    tint = Color(0xFF2E7D32)
                                )
                                Text(
                                    "Hafðu samband",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                            
                            Text(
                                "Ef þú þarft frekari hjálp eða vilt senda endurgjöf, hafðu samband við okkur:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1B5E20)
                            )
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Email,
                                    contentDescription = "Email",
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "iceveflausnir@gmail.com",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF1565C0),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HelpSection(
    title: String,
    icon: ImageVector,
    content: String
) {
    Column(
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
                modifier = Modifier.size(24.dp)
            )
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E7D32)
            )
        }
        
        Text(
            content,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF424242),
            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
        )
    }
}
