package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class MessagesTest {

    @Test
    void textWithoutPlaceholders() {
        assertThat(Messages.get("note.new")).isEqualTo("Neue Notiz");
    }

    @Test
    void textWithPlaceholders() {
        assertThat(Messages.get("rename.confirm", 2, 3)).isEqualTo("2 Links in 3 Notizen anpassen?");
    }

    @Test
    void umlautsAndQuotesAreReadCorrectly() {
        assertThat(Messages.get("backlinks.title", 1)).isEqualTo("Rückverweise (1)");
        assertThat(Messages.get("note.created", "A")).isEqualTo("Neue Notiz „A“ angelegt.");
    }

    @Test
    void numbersHaveNoGroupingSeparator() {
        assertThat(Messages.get("backlinks.title", 12345)).isEqualTo("Rückverweise (12345)");
    }

    @Test
    void missingKeyThrowsWithKeyName() {
        assertThatThrownBy(() -> Messages.get("does.not.exist")).hasMessageContaining("does.not.exist");
    }

    @Test
    void englishDefaultLocaleStillGivesGerman() throws Exception {
        Locale old = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);
            // Load the class fresh so that the bundle is looked up under the English default.
            ClassLoader parent = getClass().getClassLoader();
            ClassLoader fresh = new java.net.URLClassLoader(
                    new java.net.URL[] {Messages.class.getProtectionDomain().getCodeSource().getLocation()},
                    parent.getParent()) {
                @Override
                protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                    if (name.equals(Messages.class.getName())) {
                        Class<?> c = findLoadedClass(name);
                        return c != null ? c : findClass(name);
                    }
                    return super.loadClass(name, resolve);
                }

                @Override
                public java.net.URL getResource(String name) {
                    return parent.getResource(name);
                }

                @Override
                public java.io.InputStream getResourceAsStream(String name) {
                    return parent.getResourceAsStream(name);
                }
            };
            Object text = Class.forName(Messages.class.getName(), true, fresh)
                    .getMethod("get", String.class, Object[].class)
                    .invoke(null, "note.new", new Object[0]);
            assertThat(text).isEqualTo("Neue Notiz");
        } finally {
            Locale.setDefault(old);
        }
    }

    @Test
    void everyUsedKeyExistsAndEveryKeyIsUsed() throws IOException {
        Properties props = new Properties();
        try (var in = Files.newBufferedReader(
                Path.of("src/main/resources/de/florianzeidler/workaholic/ui/messages.properties"))) {
            props.load(in);
        }
        Set<String> used = new TreeSet<>();
        Pattern call = Pattern.compile("Messages\\.get\\(\\s*\"([^\"]+)\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = call.matcher(Files.readString(f));
                while (m.find()) {
                    used.add(m.group(1));
                }
            }
        }
        Set<String> defined = new TreeSet<>(props.stringPropertyNames());
        assertThat(used).isEqualTo(defined);
    }
}
