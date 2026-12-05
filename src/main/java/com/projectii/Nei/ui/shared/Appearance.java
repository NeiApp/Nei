package com.projectii.Nei.ui.shared;

import com.projectii.Nei.ui.model.DeviceSettings;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;

/**
 * Applies theme mode, sidebar transparency, accent colour and reduce-motion
 * to the whole page by toggling classes / a CSS variable on <html>.
 */
public final class Appearance {

    private Appearance() {
        // utility class — never instantiated
    }

    public static void apply(UI ui, DeviceSettings dev) {
        String mode = dev.themeMode == null ? "light" : dev.themeMode.toLowerCase();
        String accent = dev.accent == null ? "#B28DFF" : dev.accent;
        ui.getPage().executeJs(
                "const el = document.documentElement;"
                        + "el.classList.remove('theme-dark','theme-warm','sidebar-transparent','nei-reduce-motion');"
                        + "if ($0 !== 'light') el.classList.add('theme-' + $0);"
                        + "if ($1) el.classList.add('sidebar-transparent');"
                        + "if ($2) el.classList.add('nei-reduce-motion');"
                        + "el.style.setProperty('--nei-accent', $3);",
                mode, dev.sidebarTransparent, dev.reduceMotion, accent);
    }
}