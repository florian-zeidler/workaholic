package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Modifier;
import javafx.application.Application;
import org.junit.jupiter.api.Test;

class LauncherTest {

    @Test
    void erbtNichtVonApplication() {
        assertThat(Application.class.isAssignableFrom(Launcher.class)).isFalse();
    }

    @Test
    void hatOeffentlicheMain() throws Exception {
        var main = Launcher.class.getMethod("main", String[].class);
        assertThat(Modifier.isStatic(main.getModifiers())).isTrue();
    }
}
