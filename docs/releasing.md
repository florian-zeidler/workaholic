# Releases

Versionen folgen [Semantic Versioning](https://semver.org/lang/de/) (`MAJOR.MINOR.PATCH`).

- Die Version steht in der `pom.xml`, ohne `-SNAPSHOT`. Vor jedem Release hebt ein PR
  sie an. Der Git-Tag heißt `vX.Y.Z`; passt er nicht zur `pom.xml`, bricht der Workflow ab.
- Releases sind nach dem Veröffentlichen unveränderlich: Dateien lassen sich nicht
  nachreichen, und ein Tag lässt sich nicht erneut verwenden. Enthält ein Release einen
  Fehler, folgt die nächste PATCH-Version.
- Solange die Version `0.x` ist, dürfen Änderungen brechen. Ab `1.0.0` gilt SemVer strikt.
- Das Datenformat (`docs/datenformat.md`) gehört zur öffentlichen Schnittstelle:
  Änderung mit Migration = mindestens MINOR, nicht mehr lesbare alte Dateien = MAJOR.

## Ablauf

1. Abhängigkeiten aktualisieren: die offenen
   [PRs von Dependabot](https://github.com/florian-zeidler/workaholic/pulls?q=is%3Apr+is%3Aopen+author%3Aapp%2Fdependabot)
   mergen. Dependabot sucht jeden Montag nach neuen Versionen. Ein Update, das warten
   soll, bleibt offen.
2. Die Version in der `pom.xml` per PR anheben und mergen.
3. In ein Ticket schreiben: `@claude Release 0.1.0`. Ohne Versionsnummer schlägt
   Claude eine vor und wartet auf die Bestätigung.
4. Claude prüft `main` und offene Updates und setzt den Tag `v0.1.0`.
5. Der Workflow `release.yml` testet, baut auf Windows und macOS, startet beide
   Pakete zur Probe und legt das GitHub Release mit automatisch erzeugten
   Release Notes an.
6. Release prüfen.

Von Hand geht es genauso: `git tag v0.1.0 origin/main && git push origin v0.1.0`.
Das Release nicht über die GitHub-Seite anlegen: Es wäre sofort veröffentlicht, und der
Workflow könnte keine Dateien mehr hinzufügen.

Bei PRs, die `release.yml` oder `pom.xml` ändern, läuft ein Probebau ohne
Veröffentlichung.

## Ablauf für Claude

1. Fehlt die Version in der Anfrage, schlag die aus der `pom.xml` vor. Gibt es dazu schon
   ein Release, schlag anhand der seit dem letzten Tag gemergten PRs und der Regeln oben
   eine neue vor. Setz noch keinen Tag und warte auf
   die Bestätigung.
2. Die Version hat die Form `X.Y.Z`, ist höher als das letzte Release, und der Tag
   `vX.Y.Z` existiert noch nicht. Verschiebe oder lösche nie einen Tag. Steht in der
   `pom.xml` auf `main` eine andere Version, setz keinen Tag und melde, dass sie erst per PR
   angehoben werden muss.
3. Offene Updates suchen: `gh pr list --app dependabot --state open --json number,title,url`.
   Gibt es welche, setz noch keinen Tag, liste sie auf und frag, ob das Release ohne sie
   erscheinen soll. Hat Florian das im Ticket schon bestätigt, mach weiter.
4. `git fetch origin main`, dann den CI-Lauf für den neuesten Commit auf `main` suchen:
   `gh run list --workflow ci.yml --branch main --limit 1 --json databaseId,headSha,status,conclusion`.
   Läuft er noch, warte in diesem Lauf auf sein Ende:
   `gh run watch <databaseId> --exit-status --interval 20`. Brich deswegen nicht ab.
   Ist er rot, setz keinen Tag und melde, welcher Test auf welchem System fehlschlug.
5. Den Tag auf genau den geprüften Commit setzen und pushen:
   `git tag vX.Y.Z <headSha>`, `git push origin vX.Y.Z`. Wird der Push abgelehnt, melde das mit dem Befehl, den
   Florian selbst ausführen kann.
6. Im Ergebnis-Kommentar die Version und den Lauf des Workflows `Release` verlinken.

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
