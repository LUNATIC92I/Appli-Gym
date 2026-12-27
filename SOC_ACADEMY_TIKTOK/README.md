# SOC ACADEMY : publicité TikTok

- `SOC_ACADEMY_FINAL.mp4` : 1080 × 1920, 52 secondes, 30 images par seconde
- `VOICEOVER_FR.mp3`, `SUBTITLES_FR.srt`, `STORYBOARD.pdf`
- `ASSETS/` : emblème, illustrations 3D, musique, effets sonores, image de couverture
- `PROJECT/` : sources. `sh PROJECT/build.sh` reconstruit la vidéo

## Où modifier

| Élément | Fichier |
|---|---|
| Textes et plans | `PROJECT/web/film.js` |
| Scènes 3D | `PROJECT/web/gl.js` |
| Voix : texte et prises | `PROJECT/voix/` (`phrases.json`, `0.wav` à `8.wav`) |
| Rythme et sous-titres | `PROJECT/calage.py` |
| Musique et effets | `PROJECT/musique.py`, `PROJECT/mixage.sh` |

## Droits

- Rushes : Mixkit, clips 39838, 39839, 41650, 41656, 41658, 50742, 50811, 50812, tous affichés « Stock Video Free License » le 27 décembre 2026. Ils ne sont pas redistribués ici ; `rushes.sh` les télécharge.
- Voix : voix de synthèse créée avec Qwen3-TTS (Apache 2.0). Elle n'imite aucune personne réelle.
- Musique et effets : créations originales, synthétisées par `musique.py`.
- Police : IBM Plex (SIL OFL). Moteur 3D : three.js (MIT). Contours des continents : Natural Earth (domaine public).
- Les alertes, adresses et machines affichées sont fictives.
