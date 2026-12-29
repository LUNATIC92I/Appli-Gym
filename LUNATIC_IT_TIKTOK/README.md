# LUNATIC-IT, publicité TikTok

| Fichier | Contenu |
|---|---|
| `LUNATIC_IT_TIKTOK_FINAL.mp4` | Vidéo finale, 1080 x 1920, 30 images par seconde, H.264, sous-titres incrustés |
| `LUNATIC_IT_TIKTOK_SANS_MUSIQUE.mp4` | Même vidéo avec la voix et les bruitages, sans musique |
| `LUNATIC_IT_WHATSAPP.mp4` | Version allégée pour le statut WhatsApp, même image et même son |
| `NARRATION_FR.mp3` | Voix off seule |
| `SCRIPT_VOIX_OFF_FR.md` | Script complet et textes à l'écran |
| `SOUS_TITRES_FR.srt` | Sous-titres séparés |
| `MINIATURE_TIKTOK.png` | Couverture 1080 x 1920 |
| `PROJECT/` | Projet source modifiable |

## Origine des éléments et droits
- **Images filmées** : banque Mixkit, plans affichés « Stock Video Free License » à la date de production. Les acteurs ne sont ni des stagiaires ni des salariés de LUNATIC-IT. Les rushes ne sont pas redistribués ici : `PROJECT/rushes.sh` les télécharge. Page d'un plan : `https://mixkit.co/free-stock-video/` suivi de son numéro.
  Numéros : 1730, 28287, 28302, 41169, 41170, 41171, 41176, 41208, 41816, 42643, 42644, 42651, 42655, 42661, 42666, 50601, 50602, 50611, 52196.
- **Logo, couleurs, écrans** : repris du site www.lunatic-it.com. L'icône est « network-wired » de Font Awesome Free (CC BY 4.0). Police IBM Plex (SIL OFL 1.1).
- **Voix** : voix de synthèse créée avec Qwen3-TTS (Apache 2.0), sur ordinateur, sans imiter une personne réelle.
- **Musique et bruitages** : composés et synthétisés pour cette vidéo (`PROJECT/musique.py`).
- **Offres d'emploi et réunion virtuelle** : mises en scène illustratives.

## Modifier et reconstruire
Il faut Node.js, Playwright, FFmpeg, Python avec numpy, scipy, soundfile et faster-whisper.

```sh
cd PROJECT
npm install && ln -sfn ../node_modules/three web/three
sh rushes.sh
sh build.sh
```

- Textes, plans et animations : `web/film.js`. Scènes 3D, dont le prix : `web/gl.js`.
- Voix : remplacer les fichiers `voix/0.wav` à `voix/9.wav` (une phrase par fichier, texte dans `voix/phrases.json`). Le calage se refait seul. Un enregistrement humain peut donc remplacer la voix de synthèse.
- Refaire les prises de synthèse : `voix/casting/`.
