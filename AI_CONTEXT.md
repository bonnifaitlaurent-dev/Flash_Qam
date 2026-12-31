Contexte et spécifications complètes du projet Android "Flash_Qam v1.1-beta" pour prise en charge :

---

### 1. CONFIGURATION ET MÉTAGROUPE
- Nom du projet / App : Flash_Qam (Nom affiché : "Flash_Qam v${BuildConfig.VERSION_NAME}")
- Package Kotlin : com.example.flash_qam
- Versions Gradle : compileSdk = 34, minSdk = 26, versionCode = 2, versionName = "1.1-beta", buildConfig = true
- Répertoire de sauvegarde sur smartphone : `Download/Flash_Qam` (MediaStore.Downloads)
- GitHub Public : https://github.com/bonnifaitlaurent-dev/Flash_Qam.git
- Icône App : Logo officiel `logo.jpeg` dans `@drawable/logo` et icônes adaptatives (`ic_launcher`, `ic_launcher_round`).

---

### 2. ARCHITECTURE, NAVIGATION ET ÉCONOMIE DE BATTERIE
- Modèle d'architecture : MVVM réactif avec Coroutines, StateFlow et SharedPreferences.
- UI : Jetpack Compose (BOM 2024.06.00, Material 3, Material Icons Extended).
- Navigation Principale (`AppScreen`) :
  - **`AppScreen.HOME` (Écran d'Accueil)** :
    - Grille 2x2 de 4 grands boutons d'action :
      - Haut-Gauche : `CALIBRATION OPTIQUE (A4)` (Vert)
      - Haut-Droite : `ACQUISITION VIDÉO & GRP` (Bleu - cadenas/alerte si non étalonné)
      - Bas-Gauche : `RECALCULER FICHIERS GRP` (Bleu clair)
      - Bas-Droite : `FERMER L'APPLICATION` (Rouge)
    - Bandeau d'état de calibration et bouton d'aide `?` en haut.
    - **Économie de batterie & processeur** : La caméra (`CameraX`) est complètement libérée (`cameraController.unbindCamera()`) sur la page d'Accueil.
  - **`AppScreen.CALIBRATION` (Écran de Calibration A4)** :
    - Mode visée dynamique A4 et ajustement des lignes vertes.
    - Boutons d'action inférieurs : `ACCUEIL` et `CALIBRATION (1.5s)` / `VALIDER & ENREGISTRER`.
  - **`AppScreen.ACQUISITION` (Écran de Prise de vue Vidéo)** :
    - Mode caméra 16:9 avec télémétrie en temps réel.
    - Boutons d'action inférieurs : `ACCUEIL` et `ACQUISITION` / `STOP`.
    - Bouton `[ < Accueil ]` également présent dans la barre supérieure de télémétrie.
  - **Gestion du bouton Retour Android (`BackHandler`)** :
    - Depuis *Acquisition* ou *Calibration* -> Retour au Menu d'Accueil.
    - Depuis le *Menu d'Accueil* -> Quitter l'application.

---

### 3. CONVENTIONS D'ANGLES ET TÉLÉMÉTRIE MATÉRIELLE
- Capteurs : `Sensor.TYPE_GRAVITY` (fallback `Sensor.TYPE_ACCELEROMETER`), **100% insensible aux perturbations magnétiques et aux métaux**.
- Écoute continue : `sensorManager.startListening()` est activé dès l'initialisation du ViewModel pour garantir une stabilisation instantanée sans délai de réchauffement.
- Formules pures du vecteur gravité $\vec{g} = (g_x, g_y, g_z)$ en mode Paysage 16:9 :
  - **Tangage (Pitch / Inclinaison)** :
    - Formule : `pitchDeg = Math.toDegrees(atan2(abs(gz), sqrt(gx * gx + gy * gy)))`
    - Smartphone vertical face à un mur en mode Paysage => **Tangage = 0.0°**
    - Smartphone posé à plat sur une table (visant le sol) => **Tangage = 90.0°**
    - Smartphone incliné vers la rivière (ex: 45°) => **Tangage = 45.0°**
  - **Roulis (Roll / Inclinaison latérale)** :
    - Formule : `rollDeg = Math.toDegrees(atan2(gy, abs(gx))) * cos(Math.toRadians(pitchDeg))`
    - Smartphone horizontal de niveau en mode Paysage => **Roulis = 0.0°**
    - Smartphone penché de 45° vers la droite => **Roulis = +45.0°** (exact)
    - **Amortissement progressif par $\cos(\text{Pitch})$** : Lorsque le Tangage approche de $90^\circ$ (posé à plat), le Roulis converge naturellement vers $0.0^\circ$, éliminant la division par zéro et les bruits de saut de singularité.
- Lissage T0+2s : Figeage et lissage de la mesure sur une fenêtre glissante de 500 ms autour de T0 + 2s après le lancement de la vidéo.

---

### 4. ÉTALONNAGE A4 ET PROJECTION 3D
- Étalonnage A4 (A4Detector.kt) :
  - Détection Sobel vectorisée en mémoire vive (`getPixels()`) des bords verticaux d'une feuille A4 (297 mm paysage) à une distance connue (en cm).
  - Interface d'ajustement à 2 barres vertes verticales.
  - Calcul et sauvegarde des angles d'ouverture FOV_H et FOV_V dans CalibrationRepository (JSON).
- Moteur de projection 3D (GrpProjectionCalculator.kt) :
  - Origine (0, 0, 0) au Nadir (projection verticale de l'appareil sur la surface de l'eau).
  - Position capteur (0, 0, D) avec D = Distance capteur-eau en mètres.
  - Direction optique $cy = v \cdot \tan(FOV_V / 2)$ sans signe négatif inverse, garantissant une orthorectification vidéo à l'endroit dans Fudaa-LSPIV.
  - Borne stricte Y dans [-100.00 m, +100.00 m] avec recherche dichotomique de la ligne pixel de substitution j_subst sur les bords i=0 et i=1920.
  - Coordonnée z : Par défaut à -999.00 (ou valeur issue du champ "Hauteur d'eau (m)").

---

### 5. BARRE DE TÉLÉMÉTRIE ET COMMANDES DE L'ÉCRAN D'ACQUISITION
- Barre de télémétrie compacte (2 lignes) :
  - Positionnée sous le badge d'état ("PRÊT") et le bouton "?".
  - Centrée horizontalement, largeur strictly égale à l'aperçu vidéo 16:9.
  - Ligne 1 : "Angles d'ouverture" (Blanc) | "H: XX.X° / V: YY.Y°" (ou "H: NA / V: NA").
  - Ligne 2 : "Angles d'inclinaison" (Blanc) | "Tangage: XX° / Roulis: YY°".
  - Couleur dynamique du Tangage : ROUGE (#FF5252) si Tangage < FOV_V (quand étalonné), BLANC (#FFFFFF) sinon.
- Règle de verrouillage d'acquisition :
  - Acquisition refusée si non étalonné (FOV = NA) avec avertissement/dialogue.
- Barre de commandes inférieure (2 boutons de largeur strictement égale `weight(1f)`) :
  1. `ACCUEIL` (Gris) -> Retour au menu principal avec libération de la caméra.
  2. `ACQUISITION` (Bleu / Rouge) -> Démarrer / Arrêter la vidéo.

---

### 6. RECALCUL ET LISTING DES FICHIERS GRP
- Listing global et tolérant (`VideoRepository.kt`) :
  - Balayage direct des dossiers du stockage et requêtes `MediaStore.Downloads` / `MediaStore.Video.Media` sans filtre SQL joker `LIKE ?` (filtrage direct en Kotlin).
  - Reconstitution automatique d'entrées d'acquisition temporaires si un fichier `.dat` ou `.mp4` est présent sans son fichier `-MD.txt`.
- Fonctionnalité de réédition :
  - Bouton `RECALCULER GRP` ouvre la liste des acquisitions passées lues dans `Download/Flash_Qam`.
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
1. `YYYYMMDD_HHMMSS-VID.mp4` : Fichier vidéo 16:9 HD.
2. `YYYYMMDD_HHMMSS-GRP.dat` : Fichier de points 3D (x, y, z, i, j) pour Fudaa-LSPIV.
3. `YYYYMMDD_HHMMSS-MD.txt` : Fichier de métadonnées [GENERAL], [INCLINAISON], [OUVERTURE_OPTIQUE], [MESURE_TERRAIN] et [COMMENTAIRES].
