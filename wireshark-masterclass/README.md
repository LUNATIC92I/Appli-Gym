# Wireshark Masterclass : de zéro à héros

Manuel de formation professionnel en français consacré à l'analyse réseau, au Packet Analysis et au Network Forensics avec Wireshark 4.2 et TShark.

Auteur : Hissein Banaye Hassan, Expert certifié en Cybersécurité.

Le document final est `sortie/WIRESHARK_MASTERCLASS_ZERO_TO_HERO.pdf` (177 pages) : douze modules, dix laboratoires, cinq études de cas, un examen final de 100 points avec son corrigé séparé, les corrigés des exercices, un glossaire et une bibliographie.

## Organisation

| Dossier | Contenu |
|---|---|
| `contenu/` | Texte du manuel, un fichier par partie, dans un balisage léger interprété par `src/manuel.py` |
| `src/` | Charte graphique (`charte.py`), schémas vectoriels (`schemas.py`) et moteur de mise en page ReportLab (`manuel.py`) |
| `images/brutes/` | Captures d'écran brutes de Wireshark réalisées dans le laboratoire |
| `images/captures/` | Captures d'écran annotées utilisées dans le manuel |
| `pcaps/` | Les seize captures d'exemple et le fichier de clés TLS |
| `scripts/` | Laboratoire réseau, services simulés, scénarios de capture, captures d'écran, annotation et vérification |
| `ressources/polices/` | Polices IBM Plex (licence SIL Open Font License) |
| `sortie/` | PDF généré |

## Générer le PDF

```bash
pip install reportlab pyphen pillow
python3 build.py
```

## Vérifier le contenu

`scripts/verifier.py` contrôle chaque filtre d'affichage avec `tshark -Y`, chaque filtre de capture avec `dumpcap -d`, exécute les commandes TShark, editcap, mergecap et capinfos citées sur les captures fournies, et recherche les caractères typographiques interdits par la charte éditoriale.

```bash
python3 scripts/verifier.py
```

## Reproduire les captures

Les captures ont été produites dans un laboratoire isolé à base d'espaces de noms réseau Linux. Les adresses, domaines et données sont fictifs (plages de documentation des RFC 5737 et 2606).

```bash
sudo ./scripts/lab_reseau.sh start
sudo python3 scripts/captures.py
sudo ./scripts/lab_reseau.sh stop
```
