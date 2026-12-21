package com.projectii.Nei.service.utilityService;   // use the same package as AlarmBroadcaster

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Shows a Windows notification (toast) in the notification bar, with a small Nei icon in the system tray.
 * Needs the app to start with java.awt.headless=false (see NeiApplication.main).
 */
@Component
@Slf4j
public class DesktopToast {

    private TrayIcon trayIcon;

    @PostConstruct
    void init() {
        if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) {
            log.warn("Desktop notifications are off (headless={}, traySupportedOnThisOS={}). "
                            + "Start the app with headless(false).",
                    GraphicsEnvironment.isHeadless(), !GraphicsEnvironment.isHeadless() && SystemTray.isSupported());
            return;
        }
        try {
            trayIcon = new TrayIcon(makeIcon(), "Nei");
            trayIcon.setImageAutoSize(true);
            SystemTray.getSystemTray().add(trayIcon);
        } catch (Exception e) {
            log.warn("Could not create the tray icon: {}", e.getMessage());
            trayIcon = null;
        }
    }

    /** Pops a notification in the Windows notification bar. Safe to call even if the tray is unavailable. */
    public void show(String title, String message) {
        if (trayIcon == null) return;
        trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
    }

    @PreDestroy
    void cleanup() {
        if (trayIcon != null) SystemTray.getSystemTray().remove(trayIcon);   // no ghost icon after a restart
    }

    /** Tiny purple dot, matching the app's accent colour. Replace with your logo if you like. */
    private static Image makeIcon() {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xB38CFF));
        g.fillOval(2, 2, 28, 28);
        g.dispose();
        return img;
    }
}