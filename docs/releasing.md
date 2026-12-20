# Releases

Versionen folgen [Semantic Versioning](https://semver.org/lang/de/) (`MAJOR.MINOR.PATCH`).

- Die Version entsteht aus dem Git-Tag `vX.Y.Z`. Der Workflow setzt sie mit
  `versions:set` im Build; die `pom.xml` bleibt bei `X.Y.Z-SNAPSHOT`.
- Solange die Version `0.x` ist, dürfen Änderungen brechen. Ab `1.0.0` gilt SemVer strikt.
- Das Datenformat (`docs/datenformat.md`) gehört zur öffentlichen Schnittstelle:
  Änderung mit Migration = mindestens MINOR, nicht mehr lesbare alte Dateien = MAJOR.

## Ablauf

1. Sicherstellen, dass `main` grün ist (`./mvnw verify`).
2. Tag setzen und pushen: `git tag v0.1.0 && git push origin v0.1.0`
3. Der Release-Workflow baut auf Windows und macOS ein ausführbares JAR
   und hängt es an ein GitHub Release mit automatisch erzeugten Release Notes.
4. Release prüfen.

## Ausführbares JAR

`./mvnw package` erzeugt `target/workaholic-<version>-executable.jar`.
Start: `java -jar workaholic-<version>-executable.jar` (Java 25 nötig).
Die JavaFX-Bibliotheken sind plattformspezifisch, daher gibt es ein JAR je
Betriebssystem (Windows, macOS); es wird jeweils auf dem Zielsystem gebaut.
Kein Release auf Maven Central, keine Signierung.
