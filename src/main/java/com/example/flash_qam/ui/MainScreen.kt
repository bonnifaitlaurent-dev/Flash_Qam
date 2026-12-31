package com.example.flash_qam.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import kotlin.system.exitProcess
import com.example.flash_qam.BuildConfig
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import com.example.flash_qam.model.AcquisitionMetadata
import com.example.flash_qam.model.AppScreen
import com.example.flash_qam.model.CalibrationData
import com.example.flash_qam.model.RecordingUiState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current

    val dummyFocusRequester = remember { FocusRequester() }

    fun closeKeyboardSoft() {
        try {
            dummyFocusRequester.requestFocus()
        } catch (_: Exception) {}
        focusManager.clearFocus(force = true)
        keyboardController?.hide()

        try {
            val activity = context as? Activity
            val currentFocus = activity?.currentFocus
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            if (currentFocus != null) {
                imm?.hideSoftInputFromWindow(currentFocus.windowToken, 0)
            }
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
            imm?.hideSoftInputFromWindow(view.applicationWindowToken, 0)
        } catch (_: Exception) {}
    }

    val currentScreen by viewModel.currentScreen.collectAsState()
    val uiState by viewModel.recordingUiState.collectAsState()
    val liveOrientation by viewModel.sensorManager.currentOrientation.collectAsState()
    val opticsParams by viewModel.cameraController.opticsParams.collectAsState()
    val liveFovResult by viewModel.liveFovResult.collectAsState()
    val calibrationData by viewModel.calibrationData.collectAsState()

    var showAboutDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by remember { mutableStateOf(false) }
    var showRecalculateSelectionDialog by remember { mutableStateOf(false) }
    var selectedMetadataForEdit by remember { mutableStateOf<AcquisitionMetadata?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val hasCalibration = calibrationData != null

    BackHandler(enabled = currentScreen != AppScreen.HOME) {
        if (currentScreen == AppScreen.CALIBRATION) {
            viewModel.cleanUpCalibrationTempData(null, null)
        }
        viewModel.navigateTo(AppScreen.HOME)
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is RecordingUiState.Finished -> {
                snackbarHostState.showSnackbar("Fichiers enregistrés : ${state.finalFileName}, -MD.txt , -GRP.dat")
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
                    text = "Flash_Qam v${BuildConfig.VERSION_NAME}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Acquisition vidéo en vue d’une analyse vélocimétrique avec le logiciel Fudaa-LSPIV",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Cette application enregistre des séquences vidéo 16:9 et calcule les projections xyz (GRP) nécessaires à l’exploitation avec le logiciel Fudaa-LSPIV.",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://forms.gle/sgywWncabYKCF2kc7")
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signaler un bug / Faire un retour")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/bonnifaitlaurent-dev/Flash_Qam/releases")
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Télécharger la dernière version (fichier .apk)")
                    }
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
        val tutorialScrollState = rememberScrollState()

        LaunchedEffect(currentTutorialPage) {
            tutorialScrollState.scrollTo(0)
        }

        val pageTitle = when (currentTutorialPage) {
            1 -> "1. A propos de Flash_Qam"
            2 -> "2. Calibration optique"
            3 -> "3. Acquisition Vidéo"
            else -> "4. Exploitation dans Fudaa-LSPIV"
        }

        val pageText = when (currentTutorialPage) {
            1 -> """
Flash Qam est une application mobile d'acquisition vidéo dédiée à la vélocimétrie de surface par analyse d'images (LSPIV).

Elle permet d'enregistrer des séquences vidéo au format paysage 16:9 et de mesurer simultanément les angles d'inclinaison (Tangage et Roulis) du smartphone. Flash_Qam génère automatiquement 3 fichiers (dont les noms commencent tous par l'horodatage aaaammjj-HHMMSS) :
  • Fichier vidéo (-VID.mp4)
  • Fichier de projection géométrique 3D (-GRP.dat) directement compatible avec le logiciel Fudaa-LSPIV pour le calcul de débits et vitesses d'écoulement d'eau.
  • Fichier de métadonnées (-MD.txt) contenant les informations enregistrées lors de la prise de vue.

L’exploitation de Flash Qam se fait en trois étapes :
  • Calibration (calcul des angles d’ouverture, à faire une seule fois)
  • Acquisition d’une vidéo
  • Import sous Fudaa-LSPIV
            """.trimMargin()
            2 -> """
La calibration consiste à calculer les angles de vision horizontal et vertical du smartphone. Cet étalonnage optique n’est à faire qu’une seule fois, obligatoirement avant la première acquisition.

1. Fixez une feuille A4 blanche en mode paysage sur un mur vertical non blanc (un contraste avec la feuille blanche est nécessaire).
2. Positionnez le smartphone en paysage face à la feuille (l’utilisation d’un trépied est recommandée). La feuille A4 doit occuper la quasi-totalité de la largeur de l'image, en conservant une fine marge à gauche et à droite de l’image.
3. Lancez la calibration (durée fixée à 1,5 s). Deux barres vertes verticales se positionnent sur les bords droit et gauche de la feuille (distance de 297 mm).
4. Indiquez la distance capteur-mur en cm.
5. Validez : les angles d'ouverture FOV_H et FOV_V sont calculés et mémorisés.
            """.trimMargin()
            3 -> """
1. De préférence, placez le smartphone sur un trépied avec tête orientable. Inclinez le smartphone vers la zone d’intérêt avec un angle de tangage le plus grand possible (cela réduit l’incertitude de l’orthorectification). Essayez d’avoir un angle de Roulis proche de zéro. Depuis un pont, viser de préférence dans l'axe de l'écoulement, vers l'écoulement le plus "propre" entre l'amont et l'aval. Depuis la berge, visez de préférence perpendiculairement au sens d'écoulement.
2. Appuyez sur ACQUISITION pour démarrer l'enregistrement vidéo.
3. À T0 + 2 secondes, l'application enregistre automatiquement les angles d’inclinaison.
4. Appuyez sur STOP pour arrêter la vidéo.
5. Renseignez la distance verticale capteur-eau (m), la hauteur d'eau (m) et vos commentaires optionnels, puis validez.
6. Les 3 fichiers (-VID.mp4, -GRP.dat, -MD.txt) sont sauvegardés ensemble dans le dossier Download/Flash_Qam (Téléchargement/Flash_Qam).
            """.trimMargin()
            else -> """
1. Importer la vidéo : Chargez le fichier vidéo YYYYMMDD_HHMMSS-VID.mp4.
2. Importer les GRP (points de contrôle) : dans le menu Orthorectification / Points de référence / Importer, choisir le fichier YYYYMMDD_HHMMSS-GRP.dat. Les 4 points de l’images géolocalisés sur le plan d'eau sont automatiquement reconnus sans saisie manuelle. Si besoin, vous pouvez modifier dans Fudaa-LSPIV la coordonnée Z des GRP (hauteur du plan d’eau dans le repère altimétrique du profil en travers).
3. Procédez à l'orthorectification.
4. Analyse LSPIV : Lancez le calcul des champs de vitesse et d'estimation de débit.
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
                Column {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(tutorialScrollState)
                    ) {
                        Text(
                            text = pageText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }

                    if (tutorialScrollState.canScrollForward) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Défiler vers le bas",
                                tint = Color(0xFF1976D2),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentTutorialPage > 1) {
                        TextButton(onClick = { currentTutorialPage-- }) {
                            Text("PRÉCÉDENT")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(80.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (p in 1..4) {
                            Text(
                                text = if (p == currentTutorialPage) "● " else "○ ",
                                color = if (p == currentTutorialPage) Color(0xFF1976D2) else Color.Gray,
                                fontSize = 14.sp
                            )
                        }
                    }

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
                            Text("FERMER", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            dismissButton = null
        )
    }

    if (showRecalculateSelectionDialog) {
        val savedList by viewModel.savedAcquisitions.collectAsState()

        AlertDialog(
            onDismissRequest = { showRecalculateSelectionDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            title = {
                Text(
                    text = "Sélectionner une acquisition à recalculer",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color(0xFF1976D2)
                )
            },
            text = {
                if (savedList.isEmpty()) {
                    Text(
                        text = "Aucun fichier de métadonnées (-MD.txt) trouvé dans le dossier Download/Flash_Qam.",
                        fontSize = 13.sp
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        savedList.forEach { item ->
                            Card(
                                onClick = {
                                    selectedMetadataForEdit = item
                                    showRecalculateSelectionDialog = false
                                },
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = item.mdFileName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Vidéo : ${item.videoFileName}",
                                        fontSize = 11.sp,
                                        color = Color.DarkGray
                                    )
                                    Text(
                                        text = "Dist. eau: ${item.waterDistanceMeters}m | Haut.: ${item.waterHeightMeters}m | ${item.timestampStr}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF1976D2)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecalculateSelectionDialog = false }) {
                    Text("FERMER")
                }
            }
        )
    }

    if (selectedMetadataForEdit != null) {
        val item = selectedMetadataForEdit!!

        var waterDistanceInputText by remember(item) { mutableStateOf(item.waterDistanceMeters.toString()) }
        var waterHeightInputText by remember(item) { mutableStateOf(item.waterHeightMeters.toString()) }
        var commentInputText by remember(item) { mutableStateOf(if (item.comment == "Aucun") "" else item.comment) }

        val nextVersionStr = viewModel.videoRepository.getNextVersionSuffix(item.baseName)
        val targetName = "${item.baseName}$nextVersionStr"

        AlertDialog(
            onDismissRequest = { selectedMetadataForEdit = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            title = {
                Text(
                    text = "Recalcul GRP : $targetName",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color(0xFF1976D2)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                closeKeyboardSoft()
                            }
                        }
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(
                        modifier = Modifier
                            .size(1.dp)
                            .focusRequester(dummyFocusRequester)
                            .focusable()
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Vidéo source : ${item.videoFileName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            val pitchStr = item.pitchDeg?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "NA"
                            val rollStr = item.rollDeg?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "NA"
                            val hFovStr = item.fovHDegrees?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "NA"
                            val vFovStr = item.fovVDegrees?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "NA"

                            Text(
                                text = "Tangage: $pitchStr | Roulis: $rollStr | FOV: H $hFovStr / V $vFovStr",
                                fontSize = 12.sp,
                                color = Color.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Distance verticale capteur - eau (m)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedTextField(
                        value = waterDistanceInputText,
                        onValueChange = { waterDistanceInputText = it },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Hauteur d'eau (m)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedTextField(
                        value = waterHeightInputText,
                        onValueChange = { waterHeightInputText = it },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Commentaires (optionnel)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1976D2)
                        )
                        Row(
                            modifier = Modifier
                                .clickable { closeKeyboardSoft() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardHide,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF1976D2)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Masquer le clavier",
                                fontSize = 11.sp,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    OutlinedTextField(
                        value = commentInputText,
                        onValueChange = { commentInputText = it },
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Default
                        ),
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                    )

                    Spacer(modifier = Modifier.height(200.dp))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        closeKeyboardSoft()
                        val distanceMeters = waterDistanceInputText.replace(',', '.').toFloatOrNull() ?: item.waterDistanceMeters
                        val waterHeightMeters = waterHeightInputText.replace(',', '.').toFloatOrNull() ?: item.waterHeightMeters
                        viewModel.recalculateAndSaveGrp(
                            metadata = item,
                            newDistanceMeters = distanceMeters,
                            newWaterHeightMeters = waterHeightMeters,
                            newComment = commentInputText
                        )
                        selectedMetadataForEdit = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                ) {
                    Text("RECALCULER ET ENREGISTRER LES GRP", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMetadataForEdit = null }) {
                    Text("ANNULER", color = Color.Gray)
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
                        .pointerInput(Unit) {
                            detectTapGestures {
                                closeKeyboardSoft()
                            }
                        }
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(
                        modifier = Modifier
                            .size(1.dp)
                            .focusRequester(dummyFocusRequester)
                            .focusable()
                    )
                    Text(
                        text = "Distance verticale capteur - eau (m)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedTextField(
                        value = waterDistanceInputText,
                        onValueChange = { waterDistanceInputText = it },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color(0xFF1976D2),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Hauteur d'eau (m)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1976D2)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedTextField(
                        value = waterHeightInputText,
                        onValueChange = { waterHeightInputText = it },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color(0xFF1976D2),
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Commentaires (optionnel)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1976D2)
                        )
                        Row(
                            modifier = Modifier
                                .clickable { closeKeyboardSoft() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardHide,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF1976D2)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Masquer le clavier",
                                fontSize = 11.sp,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    OutlinedTextField(
                        value = commentInputText,
                        onValueChange = { commentInputText = it },
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Default
                        ),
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

                    Spacer(modifier = Modifier.height(200.dp))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        closeKeyboardSoft()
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

    when (currentScreen) {
        AppScreen.HOME -> {
            HomeScreen(
                calibrationData = calibrationData,
                onNavigateToAcquisition = { viewModel.navigateTo(AppScreen.ACQUISITION) },
                onNavigateToCalibration = { viewModel.navigateTo(AppScreen.CALIBRATION) },
                onOpenRecalculateDialog = {
                    viewModel.loadSavedAcquisitions()
                    showRecalculateSelectionDialog = true
                },
                onOpenAboutDialog = { showAboutDialog = true },
                onCloseApp = {
                    val activity = context as? Activity
                    activity?.finishAndRemoveTask()
                    exitProcess(0)
                }
            )
        }
        AppScreen.CALIBRATION -> {
            CalibrationScreen(
                viewModel = viewModel,
                onCalibrationFinished = {
                    viewModel.navigateTo(AppScreen.HOME)
                },
                onCancel = {
                    viewModel.navigateTo(AppScreen.HOME)
                }
            )
        }
        AppScreen.ACQUISITION -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { paddingValues ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .background(Color.Black)
                ) {
                    val videoWidth = minOf(this.maxWidth, this.maxHeight * (16f / 9f))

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
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Status Banner with Home Back Button & Help Button Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.navigateTo(AppScreen.HOME) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Accueil",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                StatusBanner(uiState)
                            }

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

                        Spacer(modifier = Modifier.height(4.dp))

                        // Telemetry Card (placed right below status banner & "?" button, width strictly limited to 16:9 video frame)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x99000000)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .width(videoWidth)
                                .padding(horizontal = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                // Line 1 (Haut): "Angles d'ouverture" (VERT) à gauche, FOV à droite
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Angles d'ouverture",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    val fovText = if (hasCalibration && liveFovResult != null) {
                                        val hStr = String.format(java.util.Locale.US, "%.1f°", liveFovResult!!.fovHDegrees)
                                        val vStr = String.format(java.util.Locale.US, "%.1f°", liveFovResult!!.fovVDegrees)
                                        "H: $hStr / V: $vStr"
                                    } else {
                                        "H: NA / V: NA"
                                    }

                                    Text(
                                        text = fovText,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Line 2 (Bas): "Angles d'inclinaison" (BLANC) à gauche, Tangage & Roulis à droite
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Angles d'inclinaison",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    val pitchVal = liveOrientation.pitch
                                    val pitchValRounded = pitchVal.roundToInt()
                                    val rollValRounded = liveOrientation.roll.roundToInt()

                                    val pitchValStr = if (liveOrientation.isAvailable) "${pitchValRounded}°" else "--"
                                    val rollValStr = if (liveOrientation.isAvailable) "${rollValRounded}°" else "--"

                                    // Couleur dynamique pour Tangage: ROUGE (#FF5252) si étalonné ET Tangage < FOV_V, sinon BLANC (#FFFFFF)
                                    val pitchColor = if (hasCalibration && liveFovResult != null && liveOrientation.isAvailable && (pitchVal < liveFovResult!!.fovVDegrees)) {
                                        Color(0xFFFF5252)
                                    } else {
                                        Color.White
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Tangage: ",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = pitchValStr,
                                            color = pitchColor,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = " / Roulis: $rollValStr",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (!liveOrientation.isAvailable) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "⚠️ Capteurs gyroscopiques absents ou inactifs sur ce smartphone.",
                                        color = Color(0xFFFF5252),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (!hasCalibration) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "⚠️ Calibration requise",
                                        color = Color(0xFFFF9800),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Controls Section (3 Buttons: ACCUEIL, RECALCULER GRP, Video Acquisition)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isRecordingState = uiState is RecordingUiState.Recording || uiState is RecordingUiState.Measuring

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Button 1: ACCUEIL
                            Button(
                                onClick = { viewModel.navigateTo(AppScreen.HOME) },
                                enabled = !isRecordingState,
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

                            // Button 2: ACQUISITION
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
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Icon(
                                    imageVector = if (!hasCalibration) Icons.Default.Lock else Icons.Default.Videocam,
                                    contentDescription = if (isRecordingState) "STOP" else "Acquisition",
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isRecordingState) "STOP" else if (!hasCalibration) "VERR." else "ACQUISITION",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    calibrationData: CalibrationData?,
    onNavigateToAcquisition: () -> Unit,
    onNavigateToCalibration: () -> Unit,
    onOpenRecalculateDialog: () -> Unit,
    onOpenAboutDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    var showCalibrationRequiredDialog by remember { mutableStateOf(false) }

    if (showCalibrationRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showCalibrationRequiredDialog = false },
            title = {
                Text(
                    text = "Calibration A4 requise",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFFD32F2F)
                )
            },
            text = {
                Text(
                    text = "L'acquisition vidéo et le calcul des projections 3D GRP nécessitent un étalonnage optique préalable.\n\nVeuillez effectuer la calibration A4 sur une feuille A4 verticale.",
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCalibrationRequiredDialog = false
                        onNavigateToCalibration()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
                ) {
                    Text("LANCER LA CALIBRATION", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalibrationRequiredDialog = false }) {
                    Text("ANNULER", color = Color.Gray)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101729))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 8.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Flash_Qam v${BuildConfig.VERSION_NAME}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Acquisition vidéo & Télémétrie 3D pour LSPIV",
                            color = Color(0xFF90CAF9),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    IconButton(
                        onClick = onOpenAboutDialog,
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

                Spacer(modifier = Modifier.height(16.dp))

                // Calibration Status Banner
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (calibrationData != null) Color(0x334CAF50) else Color(0x33FF9800)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (calibrationData != null) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (calibrationData != null) Color(0xFF4CAF50) else Color(0xFFFF9800),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (calibrationData != null) "Calibration optique active" else "⚠️ Calibration A4 requise",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            val fovStr = if (calibrationData != null) {
                                val hStr = String.format(java.util.Locale.US, "%.1f°", calibrationData.fovHDegrees)
                                val vStr = String.format(java.util.Locale.US, "%.1f°", calibrationData.fovVDegrees)
                                "FOV_H: $hStr | FOV_V: $vStr "
                            } else {
                                "À effectuer 1 seule fois avant la première acquisition"
                            }
                            Text(
                                text = fovStr,
                                color = Color(0xFFE0E0E0),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Main 4 Action Buttons in 2x2 Grid Layout
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ROW 1: Left = Calibration, Right = Acquisition
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Button 1 (Top-Left): CALIBRATION OPTIQUE (A4)
                    Button(
                        onClick = onNavigateToCalibration,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C)),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CALIBRATION (A4)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }

                    // Button 2 (Top-Right): ACQUISITION VIDÉO & GRP
                    Button(
                        onClick = {
                            if (calibrationData != null) {
                                onNavigateToAcquisition()
                            } else {
                                showCalibrationRequiredDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (calibrationData != null) Color(0xFF1976D2) else Color(0xAA1976D2)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Icon(
                            imageVector = if (calibrationData != null) Icons.Default.Videocam else Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (calibrationData != null) "ACQUISITION VIDÉO" else "ACQUISITION (VERR.)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }

                // ROW 2: Left = Recalculer GRP, Right = Fermer L'application
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Button 3 (Bottom-Left): RECALCULER FICHIERS GRP
                    Button(
                        onClick = onOpenRecalculateDialog,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "RECALCULER GRP",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }

                    // Button 4 (Bottom-Right): FERMER L'APPLICATION
                    Button(
                        onClick = onCloseApp,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "FERMER L'APPLICATION",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footer info
            Text(
                text = "Flash_Qam - Acquisition vidéo pour Fudaa-LSPIV",
                color = Color.Gray,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun StatusBanner(uiState: RecordingUiState) {
    val (statusText, badgeColor) = when (uiState) {
        is RecordingUiState.Idle, is RecordingUiState.Finished -> Pair("PRÊT", Color(0xFF4CAF50))
        is RecordingUiState.Recording -> Pair("ENREGISTREMENT (${uiState.durationMs / 1000}s)...", Color.Red)
        is RecordingUiState.Measuring -> Pair("📸 MESURE T0+2s EFFECTUÉE (${uiState.durationMs / 1000}s)", Color(0xFFFF9800))
        is RecordingUiState.PendingWaterDistance -> Pair("SAISIE DISTANCE EAU...", Color(0xFF9C27B0))
        is RecordingUiState.Finalizing -> Pair(uiState.info, Color(0xFF2196F3))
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
