package com.projectii.Nei.ui.app;

import com.projectii.Nei.service.serviceImpl.AlarmBroadcaster;
import com.projectii.Nei.ui.model.DeviceSettings;
import com.projectii.Nei.ui.service.SettingsUiService;
import com.projectii.Nei.ui.shared.Appearance;
import com.projectii.Nei.ui.welcome.WelcomeView;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.shared.Registration;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * The window frame: just the current page. Navigation lives in the floating pill (desktop shell);
 * Alt+1 ... Alt+7 still jump between pages.
 */
@CssImport("./styles/base.css")
public class MainLayout extends Div implements RouterLayout, BeforeEnterObserver, AfterNavigationObserver {

    private final SettingsUiService settings;
    private final Div content = new Div();
    private final Map<String, Button> railButtons = new HashMap<>();
    private final AlarmBroadcaster broadcaster;
    private Registration alarmReg;

    public MainLayout(SettingsUiService settings, AlarmBroadcaster broadcaster) {
        this.settings = settings;
        this.broadcaster = broadcaster;
        addClassName("nei-app");
        setSizeFull();

        content.addClassName("nei-content");
        Div body = new Div(content);
        body.addClassName("nei-body");
        add(body);

        shortcut(Key.DIGIT_1, "today");
        shortcut(Key.DIGIT_2, "calendar");
        shortcut(Key.DIGIT_3, "notes");
        shortcut(Key.DIGIT_4, "schedule");
        shortcut(Key.DIGIT_5, "review");
        shortcut(Key.DIGIT_6, "settings");
        shortcut(Key.DIGIT_7, "completed");   // NEW
    }

    private void shortcut(Key key, String route) {
        Shortcuts.addShortcutListener(this, () -> getUI().ifPresent(ui -> ui.navigate(route)), key, KeyModifier.ALT);
    }

    /** Put the current page into the content area. */
    @Override
    public void showRouterLayoutContent(HasElement page) {
        content.getElement().removeAllChildren();
        if (page != null) content.getElement().appendChild(page.getElement());
    }

    /** Nobody gets past the welcome screen without a name. */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (settings.account().userName == null) event.forwardTo(WelcomeView.class);
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        String current = event.getLocation().getFirstSegment();
        railButtons.forEach((route, b) -> {
            if (route.equals(current)) b.addClassName("active"); else b.removeClassName("active");
        });

        // the variables the snippet needs
        DeviceSettings dev = settings.device();
        String mode = dev.themeMode == null ? "light" : dev.themeMode.toLowerCase();
        String accent = dev.accent == null ? "#B28DFF" : dev.accent;

        // the snippet you pasted
        getUI().ifPresent(ui -> ui.getPage().executeJs(
                "const el = document.documentElement;"
                        + "el.classList.remove('theme-dark','theme-warm','sidebar-transparent','nei-reduce-motion');"
                        + "if ($0 !== 'light') el.classList.add('theme-' + $0);"
                        + "if ($1) el.classList.add('sidebar-transparent');"
                        + "if ($2) el.classList.add('nei-reduce-motion');"
                        + "el.style.setProperty('--nei-accent', $3);"
                        + "console.log('applied:', el.className, el.style.getPropertyValue('--nei-accent'));",
                mode, dev.sidebarTransparent, dev.reduceMotion, accent));
    }

    @Override
    protected void onAttach(AttachEvent e) {
        UI ui = e.getUI();
        alarmReg = broadcaster.register(n ->
                ui.access(() -> Notification.show(n.message(), 8000, Notification.Position.TOP_END)));
    }

    @Override
    protected void onDetach(DetachEvent e) { if (alarmReg != null) alarmReg.remove(); }
}