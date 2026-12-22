# Releases

Versionen folgen [Semantic Versioning](https://semver.org/lang/de/) (`MAJOR.MINOR.PATCH`).

- Die Version entsteht aus dem Git-Tag `vX.Y.Z`. Der Workflow setzt sie mit
  `versions:set` im Build; die `pom.xml` bleibt bei `X.Y.Z-SNAPSHOT`.
- Solange die Version `0.x` ist, dürfen Änderungen brechen. Ab `1.0.0` gilt SemVer strikt.
- Das Datenformat (`docs/datenformat.md`) gehört zur öffentlichen Schnittstelle:
  Änderung mit Migration = mindestens MINOR, nicht mehr lesbare alte Dateien = MAJOR.

## Ablauf

1. In ein Ticket schreiben: `@claude Release 0.1.0`. Ohne Versionsnummer schlägt
   Claude eine vor und wartet auf die Bestätigung.
2. Claude prüft `main` und setzt den Tag `v0.1.0`.
3. Der Workflow `release.yml` testet, baut auf Windows und macOS, startet beide
   Pakete zur Probe und legt das GitHub Release mit automatisch erzeugten
   Release Notes an.
4. Release prüfen.

Von Hand geht es genauso: `git tag v0.1.0 origin/main && git push origin v0.1.0`.

Bei PRs, die `release.yml` oder `pom.xml` ändern, läuft ein Probebau ohne
Veröffentlichung.

## Ablauf für Claude

1. Fehlt die Version in der Anfrage, schlag anhand der seit dem letzten Tag
   gemergten PRs und der Regeln oben eine vor. Setz noch keinen Tag und warte auf
   die Bestätigung.
2. Die Version hat die Form `X.Y.Z`, ist höher als das letzte Release, und der Tag
   `vX.Y.Z` existiert noch nicht. Verschiebe oder lösche nie einen Tag.
3. `git fetch origin main`, dann den CI-Lauf für den neuesten Commit auf `main` suchen:
   `gh run list --workflow ci.yml --branch main --limit 1 --json databaseId,headSha,status,conclusion`.
   Läuft er noch, warte in diesem Lauf auf sein Ende:
   `gh run watch <databaseId> --exit-status --interval 20`. Brich deswegen nicht ab.
   Ist er rot, setz keinen Tag und melde, welcher Test auf welchem System fehlschlug.
4. Den Tag auf genau den geprüften Commit setzen und pushen:
   `git tag vX.Y.Z <headSha>`, `git push origin vX.Y.Z`. Wird der Push abgelehnt, melde das mit dem Befehl, den
   Florian selbst ausführen kann.
5. Im Ergebnis-Kommentar die Version und den Lauf des Workflows `Release` verlinken.

## Pakete

| System | Datei | Voraussetzung |
|---|---|---|
| Windows | `workaholic-<version>-windows.jar` | Java 25 |
| macOS (Apple Silicon) | `workaholic-<version>-macos-arm64.zip` | keine, Java ist enthalten |

- **Windows:** Start mit `java -jar workaholic-<version>-windows.jar`.
- **macOS:** ZIP entpacken und `Workaholic.app` starten. Die App ist nicht bei Apple
  beglaubigt. Beim ersten Start blockiert macOS sie deshalb; freigeben unter
  Systemeinstellungen, Datenschutz & Sicherheit, „Dennoch öffnen“.

Die JavaFX-Bibliotheken sind plattformspezifisch, daher wird jedes Paket auf seinem
Zielsystem gebaut. Lokal erzeugt `./mvnw package` das JAR für das eigene System unter
`target/workaholic-<version>-executable.jar`.
Kein Release auf Maven Central, keine Signierung mit Entwicklerzertifikat.
