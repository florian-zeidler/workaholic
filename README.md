# workaholic

## Entwicklung

Das Projekt verwendet Java mit Maven.

### Voraussetzungen

- JDK (Version entsprechend der Konfiguration in der `pom.xml`)
- Apache Maven 3.x

### Installation

```bash
mvn clean install
```

Lädt die Abhängigkeiten herunter, kompiliert das Projekt und führt die Tests aus. Mit `-DskipTests` können die Tests übersprungen werden.

### Start

```bash
mvn compile exec:java
```

Der Befehl setzt voraus, dass in der `pom.xml` das `exec-maven-plugin` samt `mainClass` konfiguriert ist. Bei einem Spring-Boot-Projekt stattdessen `mvn spring-boot:run` verwenden.

### Tests

```bash
mvn test
```
