# Jim Praise Instru

Application Android (Kotlin + Jetpack Compose) pour lire les instrus (playback) de Jim Praise.

## Fonctions
- Protection par code PIN (4 à 8 chiffres, haché PBKDF2) + empreinte digitale, verrouillage automatique, blocage après trop d'essais
- Import d'audios MP3 / WAV (copiés dans le stockage privé de l'application)
- Lecteur complet (notification + écran verrouillé, lecture en arrière-plan) : lecture/pause, suivant/précédent, aléatoire, répétition
- Outils musicien : transposition de tonalité (-6 / +6 demi-tons), tempo 0.5x-1.5x sans changer la hauteur, boucle A-B, minuterie de sommeil
- Chaque morceau mémorise sa tonalité et son tempo
- Bibliothèque : recherche, favoris, renommer, supprimer
- Drawer + paramètres : thème, verrouillage, captures d'écran, écran allumé

## Compilation
Le workflow `.github/workflows/build.yml` compile l'APK à chaque push sur `main`.
- APK téléchargeable depuis la page **Releases** du dépôt (release `latest`)
- ou depuis l'onglet **Actions** > dernier run > Artifacts
