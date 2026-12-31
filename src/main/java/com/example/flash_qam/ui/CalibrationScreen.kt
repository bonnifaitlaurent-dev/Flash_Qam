package com.example.flash_qam.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.flash_qam.camera.FrameExtractor
import com.example.flash_qam.model.CalibrationData
import com.example.flash_qam.model.RecordingUiState
import com.example.flash_qam.optics.A4Detector
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CalibrationScreen(
    viewModel: MainViewModel,
    onCalibrationFinished: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.recordingUiState.collectAsState()
    val liveOrientation by viewModel.sensorManager.currentOrientation.collectAsState()

    var extractedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentCalibUri by remember { mutableStateOf<Uri?>(null) }
    var xLeftPx by remember { mutableFloatStateOf(0f) }
    var xRightPx by remember { mutableFloatStateOf(0f) }
    var distanceInputText by remember { mutableStateOf("150") }

    val isAligned = abs(liveOrientation.pitch) <= 2.0 && abs(liveOrientation.roll) <= 2.0

    // Handle video recording completion & frame extraction
    LaunchedEffect(uiState) {
        if (uiState is RecordingUiState.Finished) {
            val finishedState = uiState as RecordingUiState.Finished
            val uri = finishedState.fileUri
            if (uri != null) {
                currentCalibUri = uri
                val bitmap = FrameExtractor.extractLastFrame(context, uri)
                if (bitmap != null) {
                    extractedBitmap = bitmap
                    val (detectedLeft, detectedRight) = A4Detector.detectA4Edges(bitmap)
                    xLeftPx = detectedLeft
                    xRightPx = detectedRight
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (extractedBitmap == null) {
            // PHASE 1: Live Camera Preview (FIT_CENTER - 100% of recorded 16:9 video frame visible)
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

            // Top Instruction Banner & Level Indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        viewModel.cleanUpCalibrationTempData(currentCalibUri, extractedBitmap)
                        extractedBitmap = null
                        currentCalibUri = null
                        onCancel()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "CALIBRATION A4 (Largeur 297 mm)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xCC000000)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Placez le smartphone en paysage face à une feuille A4 blanche en paysage sur un mur vertical. La feuille A4 doit occuper la quasi totalité de la largeur de l'image, en conservant une fine marge à gauche et à droite.",
                            color = Color.White,
                            fontSize = 13.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (!liveOrientation.isAvailable) Icons.Default.Warning else if (isAligned) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (!liveOrientation.isAvailable) Color(0xFFFF5252) else if (isAligned) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (!liveOrientation.isAvailable) "⚠️ Capteurs gyroscopiques absents ou inactifs. Tangage: --, Roulis: --" else "Niveau indicatif : Tangage ${liveOrientation.pitch.roundToInt()}°, Roulis ${liveOrientation.roll.roundToInt()}°",
                                color = if (!liveOrientation.isAvailable) Color(0xFFFF5252) else if (isAligned) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Bottom Calibration Trigger Button (Always Enabled & Auto-Stop 1.5s)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val isRecording = uiState is RecordingUiState.Recording || uiState is RecordingUiState.Measuring

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Button 1: ACCUEIL
                    Button(
                        onClick = {
                            viewModel.cleanUpCalibrationTempData(currentCalibUri, extractedBitmap)
                            extractedBitmap = null
                            currentCalibUri = null
                            onCancel()
                        },
                        enabled = !isRecording,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF616161),
                            disabledContainerColor = Color(0x66616161)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Accueil",
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ACCUEIL",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }

                    // Button 2: CALIBRATION
                    Button(
                        onClick = {
                            if (!isRecording) {
                                viewModel.startCalibrationRecording()
                            }
                        },
                        enabled = !isRecording,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color.Red else Color(0xFF4CAF50)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Calibration",
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRecording) "ENREG. (1.5s)..." else "CALIBRATION (1.5s)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

        } else {
            // PHASE 2: Extracted Frame Display with FIT_CENTER Geometry & Vertical Green Lines
            val bitmap = extractedBitmap!!

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val displayWidth = this.constraints.maxWidth.toFloat()
                val displayHeight = this.constraints.maxHeight.toFloat()

                val bitmapW = bitmap.width.toFloat()
                val bitmapH = bitmap.height.toFloat()

                // Calculate FIT_CENTER inner content rect and scaling
                val bitmapAspect = bitmapW / bitmapH
                val displayAspect = displayWidth / displayHeight

                val (contentW, contentH, contentLeft, contentTop) = if (displayAspect > bitmapAspect) {
                    val cH = displayHeight
                    val cW = cH * bitmapAspect
                    val cL = (displayWidth - cW) / 2f
                    val cT = 0f
                    Quad(cW, cH, cL, cT)
                } else {
                    val cW = displayWidth
                    val cH = cW / bitmapAspect
                    val cL = 0f
                    val cT = (displayHeight - cH) / 2f
                    Quad(cW, cH, cL, cT)
                }

                val scale = contentW / bitmapW

                Box(modifier = Modifier.fillMaxSize()) {
                    // Extracted Frame Display (ContentScale.Fit)
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Image extraite 16:9",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Interactive Vertical Green Edge Lines Overlay Canvas
                    var activeDragLine by remember { mutableStateOf<Int?>(null) } // 0 = Left line, 1 = Right line

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(xLeftPx, xRightPx, contentLeft, scale) {
                                detectDragGestures(
                                    onDragStart = { touchOffset ->
                                        val screenLeftX = contentLeft + xLeftPx * scale
                                        val screenRightX = contentLeft + xRightPx * scale
                                        val touchRadius = 50.dp.toPx()

                                        val distLeft = abs(touchOffset.x - screenLeftX)
                                        val distRight = abs(touchOffset.x - screenRightX)

                                        activeDragLine = when {
                                            distLeft <= touchRadius && distLeft <= distRight -> 0
                                            distRight <= touchRadius -> 1
                                            else -> null
                                        }
                                    },
                                    onDragEnd = { activeDragLine = null },
                                    onDragCancel = { activeDragLine = null },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        when (activeDragLine) {
                                            0 -> { // Dragging Left edge line
                                                val newX = (xLeftPx + dragAmount.x / scale).coerceIn(0f, xRightPx - 10f)
                                                xLeftPx = newX
                                            }
                                            1 -> { // Dragging Right edge line
                                                val newX = (xRightPx + dragAmount.x / scale).coerceIn(xLeftPx + 10f, bitmapW)
                                                xRightPx = newX
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        val screenLeftX = contentLeft + xLeftPx * scale
                        val screenRightX = contentLeft + xRightPx * scale

                        // Draw Left vertical green line within content bounds
                        drawLine(
                            color = Color(0xFF00FF00),
                            start = Offset(screenLeftX, contentTop),
                            end = Offset(screenLeftX, contentTop + contentH),
                            strokeWidth = 4.dp.toPx()
                        )
                        // Draw Left touch handle (center handle)
                        drawCircle(color = Color(0xFF00FF00), radius = 18.dp.toPx(), center = Offset(screenLeftX, contentTop + contentH * 0.5f))
                        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(screenLeftX, contentTop + contentH * 0.5f))

                        // Draw Right vertical green line within content bounds
                        drawLine(
                            color = Color(0xFF00FF00),
                            start = Offset(screenRightX, contentTop),
                            end = Offset(screenRightX, contentTop + contentH),
                            strokeWidth = 4.dp.toPx()
                        )
                        // Draw Right touch handle (center handle)
                        drawCircle(color = Color(0xFF00FF00), radius = 18.dp.toPx(), center = Offset(screenRightX, contentTop + contentH * 0.5f))
                        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(screenRightX, contentTop + contentH * 0.5f))
                    }

                    // Top Instruction Box & Distance Input
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xDD000000)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "POSITIONNEMENT DES BORDS GAUCHE ET DROIT",
                                    color = Color(0xFF64B5F6),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Les deux lignes vertes encadrent-elles exactement la largeur de la feuille A4 (297 mm) ? Ajustez les lignes latéralement si nécessaire.",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = distanceInputText,
                                    onValueChange = { distanceInputText = it },
                                    label = { Text("Distance capteur-mur (en cm)", color = Color.White) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF64B5F6),
                                        unfocusedBorderColor = Color.White,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Bottom Action Buttons: Recommencer vs Valider & Enregistrer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Recommencer Button
                            Button(
                                onClick = {
                                    viewModel.cleanUpCalibrationTempData(currentCalibUri, extractedBitmap)
                                    extractedBitmap = null
                                    currentCalibUri = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .padding(end = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Recommencer",
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "RECOMMENCER",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }

                            // Valider & Enregistrer Button
                            Button(
                                onClick = {
                                    val distanceCm = distanceInputText.replace(',', '.').toFloatOrNull() ?: 150f
                                    val a4WidthPx = abs(xRightPx - xLeftPx)
                                    val (fovH, fovV) = A4Detector.calculateCalibratedFovFromWidth(
                                        a4WidthPx = a4WidthPx,
                                        frameWidthPx = bitmap.width,
                                        frameHeightPx = bitmap.height,
                                        distanceCm = distanceCm
                                    )

                                    val calibrationData = CalibrationData(
                                        fovHDegrees = fovH,
                                        fovVDegrees = fovV,
                                        distanceCm = distanceCm,
                                        a4WidthPx = a4WidthPx,
                                        a4HeightPx = 0f,
                                        frameWidthPx = bitmap.width,
                                        frameHeightPx = bitmap.height,
                                        timestampMs = System.currentTimeMillis()
                                    )

                                    viewModel.saveCalibration(calibrationData)
                                    viewModel.cleanUpCalibrationTempData(currentCalibUri, extractedBitmap)
                                    extractedBitmap = null
                                    currentCalibUri = null
                                    onCalibrationFinished()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(56.dp)
                                    .padding(start = 6.dp)
                            ) {
                                Text(
                                    text = "VALIDER & ENREGISTRER",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quad(val w: Float, val h: Float, val left: Float, val top: Float)
