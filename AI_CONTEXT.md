Contexte et spécifications complètes du projet Android "Flash_Qam v1.0" pour prise en charge :

---

### 1. CONFIGURATION ET MÉTAGROUPE
- Nom du projet / App : Flash_Qam (Nom affiché : "Flash_Qam v${BuildConfig.VERSION_NAME}")
- Package Kotlin : com.example.flash_qam
- Versions Gradle : compileSdk = 34, minSdk = 26, versionCode = 1, versionName = "1.0", buildConfig = true
- Répertoire de sauvegarde sur smartphone : `Download/Flash_Qam` (MediaStore.Downloads)
- GitHub Public : https://github.com/bonnifaitlaurent-dev/Flash_Qam.git
- Icône App : Logo officiel `logo.jpeg` dans `@drawable/logo` et icônes adaptatives (`ic_launcher`, `ic_launcher_round`).

---

### 2. ARCHITECTURE ET DÉPENDANCES
- Modèle d'architecture : MVVM réactif avec Coroutines, StateFlow et SharedPreferences.
- UI : Jetpack Compose (BOM 2024.06.00, Material 3, Material Icons Extended).
- Caméra : CameraX 1.4.0 (core, camera2, lifecycle, video, view).
  - Mode vidéo 16:9 homogène visualisé en PreviewView avec ScaleType.FIT_CENTER (100% de la vidéo affichée sans rognage).
  - Gestion stricte de l'objet activeRecording pour éliminer l'erreur Code 8 (ERROR_RECORDING_GARBAGE_COLLECTED).
  - Reconstitution d'enregistrement vidéo silencieux sans échec si la permission micro est refusée ou occupée.
- Capteurs : SensorManager (TYPE_ROTATION_VECTOR / TYPE_GEOMAGNETIC_ROTATION_VECTOR).

---

### 3. CONVENTIONS D'ANGLES ET TÉLÉMÉTRIE
- Nomenclature UI : "Tangage" (Pitch) et "Roulis" (Roll) dans l'interface graphique et l'aide.
- Nomenclature fichiers/code : Conservation stricte des clés `Pitch_deg` et `Roll_deg` dans les fichiers `-MD.txt`.
- Tangage (Inclinaison) :
  - Smartphone posé à plat horizontalement sur sol/bureau => Tangage = 90.0°
  - Smartphone vertical face à l'horizon => Tangage = 0.0°
  - Formule appliquée : Pitch_Flash_Qam = |90.0 - |Pitch_Android||
- Roulis (Roll) : Angle de roulis brut en degrés.
- Lissage T0+2s : Figeage et lissage de la mesure sur une fenêtre glissante de 500 ms autour de T0 + 2s après le lancement de la vidéo.

---

### 4. ÉTALONNAGE A4 ET PROJECTION 3D
- Étalonnage A4 (A4Detector.kt) :
  - Détection Sobel des bords verticaux d'une feuille A4 (297 mm paysage) à une distance connue (en cm).
  - Interface d'ajustement à 2 barres vertes verticales.
  - Calcul et sauvegarde des angles d'ouverture FOV_H et FOV_V dans CalibrationRepository (JSON).
- Moteur de projection 3D (GrpProjectionCalculator.kt) :
  - Origine (0, 0, 0) au Nadir (projection verticale de l'appareil sur la surface de l'eau).
  - Position capteur (0, 0, D) avec D = Distance capteur-eau en mètres.
  - Borne stricte Y dans [-100.00 m, +100.00 m] avec recherche dichotomique de la ligne pixel de substitution j_subst sur les bords i=0 et i=1920.
  - Coordonnée z : Par défaut à -999.00 (ou valeur issue du champ "Hauteur d'eau (m)").

---

### 5. BARRE DE TÉLÉMÉTRIE ET COMMANDES DE L'ÉCRAN PRINCIPAL
- Barre de télémétrie compacte (2 lignes) :
  - Positionnée sous le badge d'état ("PRÊT") et le bouton "?".
  - Centrée horizontalement, largeur strictement égale à l'aperçu vidéo 16:9.
  - Ligne 1 : "Angles d'ouverture" (Blanc) | "H: XX.X° / V: YY.Y°" (ou "H: NA / V: NA").
  - Ligne 2 : "Angles d'inclinaison" (Blanc) | "Tangage: XX° / Roulis: YY°".
  - Couleur dynamique du Tangage : ROUGE (#FF5252) si Tangage < FOV_V (quand étalonné), BLANC (#FFFFFF) sinon.
- Règle de verrouillage d'acquisition :
  - Acquisition refusée si non étalonné (FOV = NA) avec Snackbar "Calibration requise".
- Barre de commandes inférieure (3 boutons de largeur strictement égale `weight(1f)`) :
  1. `CALIBRATION` (Vert)
  2. `RECALCULER GRP` (Bleu)
  3. `ACQUISITION` (Bleu / Rouge)

---

### 6. ÉDITION POST-ACQUISITION ET RECALCUL GRP
- Fonctionnalité de réédition :
  - Bouton `RECALCULER GRP` ouvre la liste des acquisitions passées lues dans `Download/Flash_Qam` via `MetadataParser.kt`.
  - Formulaire pré-rempli pour modifier la distance capteur-eau, la hauteur d'eau et les commentaires (angles en lecture seule).
  - Génération de révisions versionnées (`YYYYMMDD_HHMMSS_v2-MD.txt` et `YYYYMMDD_HHMMSS_v2-GRP.dat`) sans jamais modifier ni dupliquer la vidéo originale (`-VID.mp4`).

---

### 7. ERGONOMIE DES DIALOGUES ET DU GUIDE D'UTILISATION
- Gestion du clavier virtuel :
  - Bouton `[ ⌨️ Masquer le clavier ]` positionné à droite de l'intitulé "Commentaires (optionnel)".
  - Libération forcée du focus via `dummyFocusRequester.requestFocus()` et `InputMethodManager`.
  - Conservation naturelle des sauts de ligne (touche Entrée ↩️) dans le champ Commentaires.
- Boîte de dialogue "À propos" :
  - Lien formulaire de retours : Google Forms (`https://forms.gle/sgywWncabYKCF2kc7`).
  - Lien téléchargement : GitHub Releases (`https://github.com/bonnifaitlaurent-dev/Flash_Qam/releases`).
- Guide d'utilisation (4 étapes) :
  - Navigation regroupée sur 1 seule ligne en bas : `[ PRÉCÉDENT ]` ----- `● ○ ○ ○` ----- `[ SUIVANT / FERMER ]`.
  - Flèche vers le bas (`KeyboardArrowDown`) visible tant qu'il reste du texte non lu.
  - Réinitialisation automatique du défilement au sommet à chaque changement de page.

---

### 8. FICHIERS PRODUITS PAR ACQUISITION
Chaque vidéo génère 3 fichiers dans `Download/Flash_Qam` sous le nom `YYYYMMDD_HHMMSS` :
1. `YYYYMMDD_HHMMSS-VID.mp4` : Fichier vidéo.
2. `YYYYMMDD_HHMMSS-GRP.dat` : Fichier de points 3D (x, y, z, i, j) pour Fudaa-LSPIV.
3. `YYYYMMDD_HHMMSS-MD.txt` : Fichier de métadonnées [GENERAL], [INCLINAISON], [OUVERTURE_OPTIQUE], [MESURE_TERRAIN] et [COMMENTAIRES].
