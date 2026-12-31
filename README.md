Flash Qam est une application mobile d'acquisition vidéo dédiée à la vélocimétrie de surface par analyse d'images (LSPIV).

Elle permet d'enregistrer des séquences vidéo au format paysage 16:9, et de générer un fichier GRP exploitable dans Fudaa-LSPIV pour l'orthorectification de la vidéo, grâce aux mesures des angles d'inclinaison (tangage et roulis) du smartphone.

Pour chaque prise de vue, Flash_Qam génère 3 fichiers dans Download/Flash_Qam :

    YYYYMMDD_HHMMSS-VID.mp4 (Vidéo 16:9 HD)
    YYYYMMDD_HHMMSS-GRP.dat (Points de référence 3D pour Fudaa-LSPIV)
    YYYYMMDD_HHMMSS-MD.txt (Fichier de métadonnées)

L’exploitation de Flash Qam se fait en trois étapes :

    • Calibration (calcul des angles d’ouverture optique, à faire une seule fois)
    • Acquisition d’une vidéo
    • Import sous Fudaa-LSPIV
