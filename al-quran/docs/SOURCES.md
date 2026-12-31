# Sources, vérifications et licences

Aucun verset, hadith ni invocation n'a été généré. Les explications sont rédigées pour l'application. Le programme `pipeline/build.py` assemble des fichiers publiés par des éditeurs identifiés et s'arrête si un contrôle obligatoire échoue.

| Contenu | Source | Dans l'application | Conditions |
| --- | --- | --- | --- |
| Coran, graphie uthmanienne, Hafs | Tanzil 1.1 | hors connexion | CC BY 3.0, copie à l'identique, lien vers tanzil.net |
| Phonétique du Coran | Tanzil, `en.transliteration` | hors connexion | usage non commercial indiqué par Tanzil |
| Traduction de Rachid Maach | QuranEnc 1.0.6 | hors connexion | republication sans modification, source et version mentionnées |
| Traduction du Noor International Center | QuranEnc 1.0.0 | hors connexion | idem |
| Al-Mukhtasar en français | QuranEnc 1.0.0 | hors connexion | idem |
| As-Sa'di, Al-Wahidi, sens des mots Al-Muyassar | tafsir_api 1.4.1 | hors connexion, en arabe | numérisation sous licence MIT |
| Ibn Kathir, At-Tabari, Al-Qurtubi | tafsir_api 1.4.1 | en ligne ou téléchargés, en arabe | numérisation sous licence MIT |
| Invocations | La Citadelle du Musulman, IslamHouse et hisnmuslim.com | hors connexion | diffusion gratuite |
| Hadiths | HadeethEnc | hors connexion | republication sans modification, source mentionnée |
| Citations du guide, texte arabe des six recueils | hadith-api, édition 1 | hors connexion | domaine public (Unlicense) |
| Avis des quatre écoles | al-Jazîrî, Le fiqh selon les quatre écoles, tome 1 | résumés en français avec la page | ouvrage consulté, texte non reproduit |
| Prix de l'or et de l'argent | currency-api | en ligne, dernier prix conservé | CC0, à titre indicatif |
| Récitations | EveryAyah | en ligne ou téléchargées | conditions non précisées |
| Villes | GeoNames | hors connexion | CC BY 4.0 |
| Noms des sourates en français | Quran.com | hors connexion | libellés de navigation |
| Polices Amiri, EB Garamond, IBM Plex | leurs auteurs | hors connexion | SIL OFL, copies dans `licences/` |

## Contrôles effectués

- 114 sourates, 6236 versets, 30 juz, 240 quarts de hizb, 604 pages, 15 prosternations.
- Squelette consonantique comparé verset par verset avec l'édition du Complexe du Roi Fahd : aucun écart. Une différence de codage de hamza, sans effet sur la lecture, est signalée en 56:23.
- Empreinte SHA-256 du texte : `76781116345a687997d203ae154d64ceae9d06722139cd0e454c0d446f6da1d8`.
- Traductions et Al-Mukhtasar : une entrée pour chacun des 6236 versets.
- Invocations : l'arabe de deux éditions est comparé. 194 sont retenues, 12 sont écartées faute de concordance suffisante.
- Hadiths : 1764 retenus, 26 écartés parce que le degré d'authenticité n'était pas normalisé ou que la traduction ne correspondait pas à l'arabe.
- Sujets : chaque référence citée doit exister dans la base. Les 290 références sont listées dans `controle/controle_references.txt`.

- Guide : 113 étapes, chacune avec au moins une référence. Les 66 citations sont comparées au texte arabe du recueil et au numéro indiqués.

Les détails sont dans `controle/rapport.txt`.

## Ce que ces contrôles ne garantissent pas

Une vérification automatique ne remplace pas une relecture savante. Restent à relire par une personne qualifiée : les 113 étapes du guide pratique, ses 59 comparaisons entre écoles et ses 124 questions, les présentations et enseignements des 101 sujets, leur classement entre énoncé direct et interprétation, les équivalents français des 64 mots de vocabulaire et le choix des catégories d'invocations. Les fichiers sont dans `pipeline/editorial/`.

As-Sa'di commente parfois plusieurs versets ensemble : l'application l'indique. Al-Wahidi ne rapporte une circonstance que pour 564 versets : l'absence est dite clairement.

## À régler avant une diffusion commerciale

1. Obtenir une autorisation écrite pour les récitations, ou choisir une source dont la licence est explicite.
2. Remplacer la phonétique de Tanzil, réservée à un usage non commercial, ou obtenir une autorisation.
3. Faire confirmer par les éditeurs les droits des numérisations de tafsirs.

## Reconstruire la base

```
cd pipeline
python3 fetch.py DOSSIER_SOURCES
python3 build.py DOSSIER_SOURCES ../android/core/data/schemas/com.alquran.data.content.ContentDatabase/2.json content.db
```

Le script de téléchargement a été assemblé à partir des commandes utilisées, mais n'a pas été rejoué d'un seul tenant. Le script de construction l'a été.
