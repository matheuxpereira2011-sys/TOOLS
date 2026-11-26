package com.tools.app.core;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/** Lê o estado REAL dos módulos para o painel principal (nada fictício). */
public class DashboardManager {
    public static class Snapshot {
        public boolean connected;
        public String connection;
        public boolean browserOk;
        public String browser;
        public boolean termuxOk;
        public String termux;
        public boolean proxyOn;
        public String proxy;
        public int shortcuts;
        public int toolsAvailable;
        public int toolsTotal = 4;
        public String toolsNames;
        public String system;
    }

    private final Context ctx;

    public DashboardManager(Context c) {
        this.ctx = c;
    }

    public Snapshot read() {
        Snapshot s = new Snapshot();
        PrivacyManager.Conn c = PrivacyManager.connection(ctx);
        s.connected = c.connected;
        s.connection = c.label;

        BrowserData bd = new BrowserData(ctx);
        s.browserOk = ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WEBVIEW);
        s.browser = s.browserOk
                ? "WebView OK · " + bd.bookmarks().size() + " favoritos · " + bd.history().size() + " no histórico"
                : "WebView indisponível";

        boolean tx = TerminalManager.isInstalled(ctx);
        s.termuxOk = tx;
        if (tx) {
            String v = TerminalManager.versionName(ctx);
            s.termux = "instalado" + (v != null ? " v" + v : "")
                    + (TerminalManager.hasRunPermission(ctx) ? " · RUN_COMMAND ok" : " · sem permissão RUN_COMMAND");
        } else {
            s.termux = "não instalado";
        }

        ProxyManager pm = new ProxyManager(ctx);
        s.proxyOn = pm.isEnabled() && pm.isConfigured();
        s.proxy = s.proxyOn ? "ATIVO · " + pm.serverLabel()
                : (pm.isConfigured() ? "desativado · " + pm.serverLabel() : "desativado · sem servidor");

        s.shortcuts = new ShortcutManager(ctx).count();

        StringBuilder names = new StringBuilder();
        int n = 0;
        if (s.browserOk) { n++; names.append("Browser"); }
        if (s.termuxOk) { n++; if (names.length() > 0) names.append(", "); names.append("Terminal"); }
        n++; if (names.length() > 0) names.append(", "); names.append("Privacy");
        n++; names.append(", Shortcuts");
        s.toolsAvailable = n;
        s.toolsNames = names.toString();

        s.system = "Android " + Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT;
        return s;
    }
}
