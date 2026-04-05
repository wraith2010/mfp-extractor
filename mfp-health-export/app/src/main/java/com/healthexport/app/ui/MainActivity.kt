package com.healthexport.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.healthexport.app.data.HealthConnectManager
import com.healthexport.app.util.CsvExporter
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Color theme
private val GreenPrimary = Color(0xFF2E7D32)
private val GreenLight = Color(0xFF66BB6A)
private val GreenDark = Color(0xFF1B5E20)
private val GreenBg = Color(0xFFF1F8E9)
private val CardBg = Color.White

class MainActivity : ComponentActivity() {

    private lateinit var healthManager: HealthConnectManager
    private var hasPermissions = mutableStateOf(false)
    private var isAvailable = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        healthManager = HealthConnectManager(this)

        // Register permissions launcher
        val permissionsLauncher = registerForActivityResult(
            PermissionController.createRequestPermissionResultContract()
        ) { granted ->
            lifecycleScope.launch {
                hasPermissions.value = healthManager.hasAllPermissions()
            }
        }

        // Re-check permissions on resume (in case user changed them in settings)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lifecycleScope.launch {
                    isAvailable.value = healthManager.isAvailable()
                    if (isAvailable.value) {
                        hasPermissions.value = healthManager.hasAllPermissions()
                    }
                }
            }
        })

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = GreenPrimary,
                    secondary = GreenLight,
                    surface = CardBg,
                    background = GreenBg
                )
            ) {
                HealthExportApp(
                    healthManager = healthManager,
                    isAvailable = isAvailable.value,
                    hasPermissions = hasPermissions.value,
                    onRequestPermissions = {
                        permissionsLauncher.launch(healthManager.permissions)
                    },
                    context = this
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthExportApp(
    healthManager: HealthConnectManager,
    isAvailable: Boolean,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    context: ComponentActivity
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Local UI State
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var exportedFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var permissionsState by remember(hasPermissions) { mutableStateOf(hasPermissions) }

    // Date range (default: last 30 days)
    var startDate by remember { mutableStateOf(LocalDate.now().minusDays(30)) }
    var endDate by remember { mutableStateOf(LocalDate.now()) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    // Data counts
    var nutritionCount by remember { mutableIntStateOf(0) }
    var exerciseCount by remember { mutableIntStateOf(0) }
    var weightCount by remember { mutableIntStateOf(0) }
    var caloriesCount by remember { mutableIntStateOf(0) }

    val dateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

    // Date Picker Dialogs
    if (showStartPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.toEpochDay() * 86400000
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        startDate = LocalDate.ofEpochDay(it / 86400000)
                    }
                    showStartPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEndPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = endDate.toEpochDay() * 86400000
        )
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        endDate = LocalDate.ofEpochDay(it / 86400000)
                    }
                    showEndPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Main UI
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenBg)
            .verticalScroll(scrollState)
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(GreenDark, GreenPrimary)
                    )
                )
                .padding(24.dp)
        ) {
            Column {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Health Export",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Export MyFitnessPal data to CSV",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {

            // Health Connect Not Available Warning
            if (!isAvailable) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFE65100)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Health Connect is not available. Please install it from the Google Play Store.",
                            color = Color(0xFFE65100)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Permissions Card
            if (isAvailable && !hasPermissions) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.HealthAndSafety,
                            contentDescription = null,
                            tint = GreenPrimary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Health Connect Access Needed",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Grant permission to read your nutrition, exercise, and weight data.",
                            textAlign = TextAlign.Center,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { onRequestPermissions() },
                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Grant Permissions", modifier = Modifier.padding(8.dp))
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                val intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
                                context.startActivity(intent)
                            }
                        ) {
                            Text("Open Health Connect Settings", color = GreenPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Date Range Selection
            if (isAvailable) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Date Range",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Start date
                            DateButton(
                                label = "From",
                                date = startDate.format(dateFormatter),
                                onClick = { showStartPicker = true },
                                modifier = Modifier.weight(1f)
                            )

                            // End date
                            DateButton(
                                label = "To",
                                date = endDate.format(dateFormatter),
                                onClick = { showEndPicker = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Quick select buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickDateChip("7 days") {
                                startDate = LocalDate.now().minusDays(7)
                                endDate = LocalDate.now()
                            }
                            QuickDateChip("30 days") {
                                startDate = LocalDate.now().minusDays(30)
                                endDate = LocalDate.now()
                            }
                            QuickDateChip("90 days") {
                                startDate = LocalDate.now().minusDays(90)
                                endDate = LocalDate.now()
                            }
                            QuickDateChip("1 year") {
                                startDate = LocalDate.now().minusYears(1)
                                endDate = LocalDate.now()
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Export Button
                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            statusMessage = ""
                            exportedFiles = emptyList()

                            try {
                                // Re-check permissions
                                if (!healthManager.hasAllPermissions()) {
                                    statusMessage = "⚠️ Please grant Health Connect permissions first."
                                    isLoading = false
                                    return@launch
                                }

                                val exporter = CsvExporter(context)
                                val files = mutableListOf<String>()

                                // Read & export nutrition
                                statusMessage = "Reading nutrition data..."
                                val nutrition = healthManager.readNutrition(startDate, endDate)
                                nutritionCount = nutrition.size
                                if (nutrition.isNotEmpty()) {
                                    files.add(exporter.exportNutrition(nutrition))
                                }

                                // Read & export exercise
                                statusMessage = "Reading exercise data..."
                                val exercise = healthManager.readExercise(startDate, endDate)
                                exerciseCount = exercise.size
                                if (exercise.isNotEmpty()) {
                                    files.add(exporter.exportExercise(exercise))
                                }

                                // Read & export weight
                                statusMessage = "Reading weight data..."
                                val weight = healthManager.readWeight(startDate, endDate)
                                weightCount = weight.size
                                if (weight.isNotEmpty()) {
                                    files.add(exporter.exportWeight(weight))
                                }

                                // Read & export daily calories
                                statusMessage = "Reading calorie data..."
                                val calories = healthManager.readDailyCalories(startDate, endDate)
                                caloriesCount = calories.size
                                if (calories.isNotEmpty()) {
                                    files.add(exporter.exportDailyCalories(calories))
                                }

                                exportedFiles = files

                                if (files.isEmpty()) {
                                    statusMessage = "No data found for the selected date range. Make sure MyFitnessPal is synced to Health Connect."
                                } else {
                                    statusMessage = "✅ Export complete! Files saved to Downloads."
                                }

                            } catch (e: Exception) {
                                statusMessage = "❌ Error: ${e.message}"
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    enabled = isAvailable && !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Exporting...")
                    } else {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export to CSV", fontSize = 16.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Status & Results
                if (statusMessage.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = statusMessage,
                                fontSize = 14.sp
                            )

                            if (exportedFiles.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Divider()
                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = "Data Summary",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                DataSummaryRow(
                                    icon = Icons.Default.Restaurant,
                                    label = "Nutrition days",
                                    count = nutritionCount
                                )
                                DataSummaryRow(
                                    icon = Icons.Default.FitnessCenter,
                                    label = "Exercise sessions",
                                    count = exerciseCount
                                )
                                DataSummaryRow(
                                    icon = Icons.Default.MonitorWeight,
                                    label = "Weight entries",
                                    count = weightCount
                                )
                                DataSummaryRow(
                                    icon = Icons.Default.LocalFireDepartment,
                                    label = "Daily calorie records",
                                    count = caloriesCount
                                )

                                Spacer(modifier = Modifier.height(16.dp))
                                Divider()
                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = "Saved Files (in Downloads):",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                exportedFiles.forEach { fileName ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Description,
                                            contentDescription = null,
                                            tint = GreenPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = fileName,
                                            fontSize = 13.sp,
                                            color = GreenDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Info footer
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "💡 Tips",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "• Make sure MyFitnessPal is synced to Health Connect\n" +
                                    "• Open MyFitnessPal → Settings → Sharing & Privacy → Health Connect\n" +
                                    "• CSV files can be opened in Excel, Google Sheets, or Numbers\n" +
                                    "• Weight is exported in both kg and lbs",
                            fontSize = 13.sp,
                            color = Color(0xFF33691E),
                            lineHeight = 20.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
fun DateButton(
    label: String,
    date: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(GreenBg)
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Text(text = label, fontSize = 12.sp, color = Color.Gray)
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = GreenPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = date,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = GreenDark
            )
        }
    }
}

@Composable
fun QuickDateChip(label: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = Color.Transparent,
            labelColor = GreenPrimary
        )
    )
}

@Composable
fun DataSummaryRow(icon: ImageVector, label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = label, modifier = Modifier.weight(1f))
        Text(
            text = count.toString(),
            fontWeight = FontWeight.Bold,
            color = GreenDark,
            fontSize = 16.sp
        )
    }
}
