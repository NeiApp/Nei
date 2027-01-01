package com.projectii.Nei.service.utilityService;
import org.springframework.stereotype.Component;

import java.awt.*;


/**
 * Shows a Windows notification (toast) in the notification bar, with a small Nei icon in the system tray.
 * Needs the app to start with java.awt.headless=false (see NeiApplication.main).
 */
@Component
public class DesktopToast {
    public void show(String title, String message) {
        System.out.println("NEI_NOTIFY|" + title + "|" + message.replaceAll("[\\r\\n]+", " "));
    }
}