# Plan d'implémentation – UC18 « Exporter les résultats en CSV » (back)

Périmètre : **back-end uniquement** (story QUIZZARD-25, sous-tâche « Dev back » QUIZZARD-206). Spécification : dossier de
conception, §4.15 (définition, cas d'erreur, diagrammes), §5.1.15 (contrat de la route) et §5.2.15 (méthodes). Branche :
`feature/uc18-exporter-resultats-csv`, partie de `develop`.

Hors périmètre : bouton « Exporter en CSV » de E10 (sous-tâche « Dev front » QUIZZARD-194), export d'un classement cumulé
(UC10), envoi vers un ENT.

## 1. Décisions

| # | Décision |
|---|---|
| D1 | Une séance par export, toujours avec tous ses participants (dossier §4.15.1). |
| D2 | Mêmes lectures et même calcul que l'UC17 : le fichier ne peut pas différer de E10. Sans migration. |
| D3 | L'identité, jusqu'ici un seul texte, devient `IdentiteEtudiant` (trois colonnes). `libelle()` garde le texte de l'UC17 : la réponse JSON de `GET …/resultats` ne change pas. |
| D4 | Limite de 60 caractères : les 60 premiers caractères de l'énoncé, puis « … » (le dossier ne dit pas si « … » est compté). |
| D5 | Titre de quiz sans lettre ni chiffre (« ??? ») : `resultats-{date}.csv` (cas absent du dossier). |

## 2. Étapes

- [x] Domaine : `IdentiteEtudiant`, `ExportCsv`.
- [x] Application : `ExporterResultatsUseCase` (`REPEATABLE READ`, action sensible `resultats_exportes`).
- [x] Infrastructure : route `GET /api/sessions/{idSession}/export.csv`, `Content-Disposition` exposé par CORS.
- [x] Tests : mise en forme, cas d'usage, route de bout en bout, journal en panne, correction pendant l'export.
- [x] Documentation : `API.md`, `DESIGN.md`, `ARCHITECTURE.md`, `TODO.md`.
