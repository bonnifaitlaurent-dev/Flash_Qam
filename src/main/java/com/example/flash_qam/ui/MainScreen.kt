package com.example.flash_qam.ui

import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import com.example.flash_qam.model.RecordingUiState
import kotlin.math.roundToInt

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.recordingUiState.collectAsState()
    val liveOrientation by viewModel.sensorManager.currentOrientation.collectAsState()
    val opticsParams by viewModel.cameraController.opticsParams.collectAsState()
    val liveFovResult by viewModel.liveFovResult.collectAsState()
    val calibrationData by viewModel.calibrationData.collectAsState()

    var showCalibrationScreen by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val hasCalibration = calibrationData != null

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is RecordingUiState.Finished -> {
                snackbarHostState.showSnackbar("Vidéo enregistrée : ${state.finalFileName}")
            }
            is RecordingUiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
            }
            else -> {}
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(16.dp),
            title = {
                Text(
                    text = "Flash_Qam v1.0",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Acquisition vidéo pour un calcul de débit par LSPIV",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Cette application permet d'acquérir des séquences vidéo 16:9 et de calculer les projections 3D sur le plan d'eau pour Fudaa-LSPIV.",
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAboutDialog = false
                        showTutorialDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                ) {
                    Text("GUIDE D'UTILISATION (4 ÉTAPES)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("FERMER", color = Color.Gray)
                }
            }
        )
    }

    if (showTutorialDialog) {
        var currentTutorialPage by remember { mutableIntStateOf(1) }

        val pageTitle = when (currentTutorialPage) {
            1 -> "1. Finalité de Flash_Qam"
            2 -> "2. Étalonnage A4 (Angles d'ouverture)"
            3 -> "3. Phase d'Acquisition Vidéo"
            else -> "4. Exploitation dans Fudaa-LSPIV"
        }

        val pageText = when (currentTutorialPage) {
            1 -> """
                |Flash_Qam est une application mobile d'acquisition vidéo dédiée à la vélocimétrie de surface par analyse d'images (LSPIV).
                |
                |Elle permet d'enregistrer des séquences vidéo au format 16:9 homogène et de mesurer simultanément les angles d'inclinaison (Pitch et Roll) du smartphone.
                |
                |Flash_Qam génère automatiquement les fichiers de projection géométrique 3D (.dat) et de métadonnées (.txt) directement compatibles avec le logiciel Fudaa-LSPIV pour le calcul de débits et vitesses d'écoulement d'eau.
            """.trimMargin()
            2 -> """
                |L'étalonnage optique est obligatoire avant la première acquisition.
                |
                |1. Fixez une feuille A4 blanche en mode paysage sur un mur vertical.
                |2. Positionnez le smartphone en paysage face au mur. La feuille A4 doit occuper la quasi-totalité de la largeur de l'image, en conservant une fine marge à gauche et à droite.
                |3. Lancez l'enregistrement d'étalonnage (1,5 s).
                |4. Ajustez manuellement les 2 barres vertes verticales sur les contours réels de la feuille (297 mm) et indiquez la distance capteur-mur en cm.
                |5. Validez : les angles d'ouverture FOV H et FOV V sont calculés et mémorisés.
            """.trimMargin()
            3 -> """
                |1. Pointez le smartphone vers la surface de l'eau. Vérifiez l'indicateur de niveau Pitch/Roll à l'écran.
                |2. Appuyez sur ACQUISITION pour démarrer l'enregistrement.
                |3. À T0 + 2 secondes, l'application fige automatiquement la mesure d'inclinaison lissée du capteur.
                |4. Appuyez sur STOP pour arrêter la vidéo.
                |5. Renseignez la distance verticale capteur-eau (m), la hauteur d'eau (m) et vos commentaires optionnels, puis validez.
                |
                |Les 3 fichiers (-VID.mp4, -GRP.dat, -MD.txt) sont sauvegardés ensemble dans le dossier Download/Flash_Qam.
            """.trimMargin()
            else -> """
                |Pour exploiter votre acquisition dans le logiciel Fudaa-LSPIV :
                |
                |1. Importer la vidéo : Chargez le fichier vidéo YYYYMMDD_HHMMSS-VID.mp4.
                |2. Orthorectification 3D : Dans le module de géoréférencement / points de repère (GRP), importez directement le fichier YYYYMMDD_HHMMSS-GRP.dat.
                |3. Points de contrôle : Les 4 points de coins géolocalisés sur le plan d'eau sont automatiquement reconnus sans saisie manuelle.
                |4. Analyse LSPIV : Lancez le calcul des champs de vitesse et d'estimation de débit.
            """.trimMargin()
        }

        AlertDialog(
            onDismissRequest = { showTutorialDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            title = {
                Text(
                    text = pageTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color(0xFF1976D2)
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = pageText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (p in 1..4) {
                            Text(
                                text = if (p == currentTutorialPage) "● " else "○ ",
                                color = if (p == currentTutorialPage) Color(0xFF1976D2) else Color.Gray,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (currentTutorialPage < 4) {
                    Button(
                        onClick = { currentTutorialPage++ },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                    ) {
                        Text("SUIVANT", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { showTutorialDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
                    ) {
                        Text("COMPRIS !", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (currentTutorialPage > 1) {
                    TextButton(onClick = { currentTutorialPage-- }) {
                        Text("PRÉCÉDENT")
                    }
                }
            }
        )
    }

    if (uiState is RecordingUiState.PendingWaterDistance) {
        var defaultDistStr = String.format(java.util.Locale.US, "%.2f", viewModel.lastWaterDistanceMeters)
        if (defaultDistStr.contains(".")) {
            defaultDistStr = defaultDistStr.trimEnd('0').trimEnd('.')
        }
        var waterDistanceInputText by remember { mutableStateOf(defaultDistStr) }
        var waterHeightInputText by remember { mutableStateOf("-999") }
        var commentInputText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(horizontal = 16.dp),
            title = {
                Text(
                    text = "Données d'Acquisition",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = waterDistanceInputText,
                        onValueChange = { waterDistanceInputText = it },
                        label = { Text("Distance verticale entre le capteur et l'eau (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedLabelColor = Color(0xFF1976D2),
                            unfocusedLabelColor = Color.DarkGray,
                            focusedBorderColor = Color(0xFF1976D2),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = waterHeightInputText,
                        onValueChange = { waterHeightInputText = it },
                        label = { Text("Hauteur d'eau (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedLabelColor = Color(0xFF1976D2),
                            unfocusedLabelColor = Color.DarkGray,
                            focusedBorderColor = Color(0xFF1976D2),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = commentInputText,
                        onValueChange = { commentInputText = it },
                        label = { Text("Commentaires (optionnel)") },
                        singleLine = false,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedLabelColor = Color(0xFF1976D2),
                            unfocusedLabelColor = Color.DarkGray,
                            focusedBorderColor = Color(0xFF1976D2),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val distanceMeters = waterDistanceInputText.replace(',', '.').toFloatOrNull() ?: viewModel.lastWaterDistanceMeters
                        val waterHeightMeters = waterHeightInputText.replace(',', '.').toFloatOrNull() ?: -999.0f
                        viewModel.submitWaterDistanceAndFinalize(distanceMeters, waterHeightMeters, commentInputText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                ) {
                    Text("VALIDER ET ENREGISTRER", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showCalibrationScreen) {
        CalibrationScreen(
            viewModel = viewModel,
            onCalibrationFinished = {
                showCalibrationScreen = false
            },
            onCancel = {
                showCalibrationScreen = false
            }
        )
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Color.Black)
            ) {
                // Camera Preview View (FIT_CENTER - Displays 100% of the 16:9 recorded video frame)
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { previewView ->
                            previewView.scaleType = PreviewView.ScaleType.FIT_CENTER
                            viewModel.cameraController.bindCameraUseCases(
                                lifecycleOwner = lifecycleOwner,
                                surfaceProvider = previewView.surfaceProvider
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top Status Chip & Live Telemetry Panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(16.dp)
                ) {
                    // Status Banner & Help Button Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBanner(uiState)

                        IconButton(
                            onClick = { showAboutDialog = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HelpOutline,
                                contentDescription = "Aide",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Telemetry Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x99000000)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Angles d'inclinaison",
                                color = if (!liveOrientation.isAvailable) Color(0xFFFF5252) else if (hasCalibration) Color(0xFF4CAF50) else Color(0xFF64B5F6),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val pitchText = if (liveOrientation.isAvailable) "Pitch: ${liveOrientation.pitch.roundToInt()}°" else "Pitch: --"
                                val rollText = if (liveOrientation.isAvailable) "Roll: ${liveOrientation.roll.roundToInt()}°" else "Roll: --"
                                val textColor = if (liveOrientation.isAvailable) Color.White else Color(0xFFFF5252)

                                Text(
                                    text = pitchText,
                                    color = textColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = rollText,
                                    color = textColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val hFovStr = liveFovResult?.let { String.format(java.util.Locale.US, "%.1f°", it.fovHDegrees) } ?: "NA"
                            val vFovStr = liveFovResult?.let { String.format(java.util.Locale.US, "%.1f°", it.fovVDegrees) } ?: "NA"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "FOV: H ${hFovStr} / V ${vFovStr}" + if (hasCalibration) " (Étalonné)" else "",
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }

                            if (!liveOrientation.isAvailable) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xCCD32F2F),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "⚠️ Capteurs gyroscopiques absents ou inactifs sur ce smartphone. Les mesures d'inclinaison sont indisponibles.",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (!hasCalibration) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xCCFF9800),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "⚠️ Calibration préalable obligatoire avant l'acquisition.",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            } else if (opticsParams.isEisActive) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Stabilisation EIS active (recadrage -8%)",
                                    color = Color(0xFFFFB74D),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // Bottom Controls Section (2 Buttons: Video Acquisition & Calibration)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val isRecordingState = uiState is RecordingUiState.Recording || uiState is RecordingUiState.Measuring

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Calibration Button (Locked if !liveOrientation.isAvailable)
                        val isCalibEnabled = liveOrientation.isAvailable
                        Button(
                            onClick = { if (isCalibEnabled) showCalibrationScreen = true },
                            enabled = isCalibEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF388E3C),
                                disabledContainerColor = Color(0x66388E3C)
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (isCalibEnabled) Icons.Default.Build else Icons.Default.Lock,
                                contentDescription = "Calibration",
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCalibEnabled) "CALIBRATION" else "VERROUILLÉ",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        // Video Acquisition Button (Locked/Disabled if !hasCalibration)
                        Button(
                            onClick = {
                                if (hasCalibration) {
                                    viewModel.startStopRecording()
                                }
                            },
                            enabled = hasCalibration || isRecordingState,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingState) Color.Red else Color(0xFF1976D2),
                                disabledContainerColor = Color(0x661976D2)
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .padding(start = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (!hasCalibration) Icons.Default.Lock else Icons.Default.Videocam,
                                contentDescription = if (isRecordingState) "STOP" else "Acquisition",
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecordingState) "STOP" else if (!hasCalibration) "VERROUILLÉ" else "ACQUISITION",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBanner(uiState: RecordingUiState) {
    val (statusText, badgeColor) = when (uiState) {
        is RecordingUiState.Idle -> Pair("PRÊT", Color(0xFF4CAF50))
        is RecordingUiState.Recording -> Pair("ENREGISTREMENT (${uiState.durationMs / 1000}s)...", Color.Red)
        is RecordingUiState.Measuring -> Pair("📸 MESURE T0+2s EFFECTUÉE (${uiState.durationMs / 1000}s)", Color(0xFFFF9800))
        is RecordingUiState.PendingWaterDistance -> Pair("SAISIE DISTANCE EAU...", Color(0xFF9C27B0))
        is RecordingUiState.Finalizing -> Pair(uiState.info, Color(0xFF2196F3))
        is RecordingUiState.Finished -> Pair("RENOMMÉ : ${uiState.finalFileName}", Color(0xFF4CAF50))
        is RecordingUiState.Error -> Pair("ERREUR : ${uiState.message}", Color.Red)
    }

    Surface(
        color = badgeColor,
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = statusText,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
