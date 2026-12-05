package com.projectii.Nei.ui.model;

/** Settings that belong to this computer only (never sync these). */
public class DeviceSettings {
    public boolean launchAtLogin, minimizeToTray = true, reduceMotion;
    public String quickAddShortcut = "Ctrl+Alt+N", sound = "Soft chime";

    public String accent = "#B28DFF";

    // theme system
    public String themeMode = "light";          // "light" | "dark" | "warm"
    public boolean sidebarTransparent = false;
}