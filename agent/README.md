# Issue-Fixer Agent

Ein Mistral Workflow-Worker mit zwei Workflows, die auf GitHub-Issues des Repos
`jin-gonzu/Sodoku-App` arbeiten. GitHub-Zugriff läuft über den `github_app`
Connector; es liegt kein Secret im Code.

## Workflows

### 1. `propose-issue-fix`

Input: `{"issue_number": <n>, "owner": "jin-gonzu", "repo": "Sodoku-App"}`

Liest Issue und Kommentare, lässt das Modell einen minimalen Fix-Plan erstellen
und postet diesen als Kommentar. Am Repo wird nichts geändert.

### 2. `apply-issue-fix`

Input: identisch zu oben.

Prüft zuerst, ob der Repo-Owner den Plan-Kommentar mit **approve** (oder
`approved`, `freigabe`, `freigegeben`, `lgtm`) beantwortet hat. Nur dann:

1. Dateien des Repos listen, relevante Dateien auswählen und laden
2. Modell schreibt die vollständigen neuen Dateiinhalte
3. Branch `issue-fixer/<nr>-<timestamp>`, Commit, **Draft-Pull-Request**

Ohne Freigabe bricht der Workflow ab und begründet das.

## Sicherheit

- Jede Änderung am Repo passiert erst **nach** der Freigabe per Kommentar.
- Der PR wird immer als Draft geöffnet; nichts wird gemergt.
- Der Workflow prüft nur Kommentare des Repo-Owners als Freigabe.
