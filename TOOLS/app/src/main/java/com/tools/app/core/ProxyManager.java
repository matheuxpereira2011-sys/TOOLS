package com.tools.app.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.concurrent.Executor;

/**
 * Configuração e aplicação de proxy HTTP/SOCKS5.
 * - Testes do app (IP, conectividade) usam java.net.Proxy: funciona em qualquer versão.
 * - Navegador (WebView) usa ProxyController, que depende do WebView instalado.
 *   Se o WebView não suportar, o navegador é bloqueado enquanto o proxy estiver ativo
 *   (fail-closed: nunca navega achando que está protegido sem estar).
 */
public class ProxyManager {
    public static final String HTTP = "HTTP";
    public static final String SOCKS5 = "SOCKS5";

    private final Context ctx;

    public ProxyManager(Context c) {
        this.ctx = c.getApplicationContext();
    }

    private SharedPreferences p() {
        return Store.prefs(ctx);
    }

    public boolean isEnabled() {
        return p().getBoolean("proxy_enabled", false);
    }

    public String type() {
        return p().getString("proxy_type", HTTP);
    }

    public String host() {
        return p().getString("proxy_host", "");
    }

    public int port() {
        return p().getInt("proxy_port", 0);
    }

    public boolean isConfigured() {
        return host().length() > 0 && port() > 0;
    }

    /** Retorna null se válido, ou a mensagem de erro. */
    public static String validate(String host, String portStr) {
        if (host.length() == 0) return "Informe o host.";
        if (!host.matches("^[A-Za-z0-9._\\-]+$")) return "Host inválido (sem esquema, espaços ou caminho).";
        int port;
        try {
            port = Integer.parseInt(portStr.trim());
        } catch (NumberFormatException e) {
            return "Porta inválida.";
        }
        if (port < 1 || port > 65535) return "Porta fora de 1–65535.";
        return null;
    }

    public void save(String type, String host, int port) {
        p().edit().putString("proxy_type", type).putString("proxy_host", host)
                .putInt("proxy_port", port).commit();
    }

    public void setEnabledFlag(boolean on) {
        p().edit().putBoolean("proxy_enabled", on).commit();
    }

    public String serverLabel() {
        if (!isConfigured()) return "(nenhum servidor configurado)";
        return (SOCKS5.equals(type()) ? "socks5://" : "http://") + host() + ":" + port();
    }

    /** Proxy para HttpURLConnection; NO_PROXY quando desativado. */
    public Proxy javaProxy(boolean useProxy) {
        if (!useProxy || !isConfigured()) return Proxy.NO_PROXY;
        Proxy.Type t = SOCKS5.equals(type()) ? Proxy.Type.SOCKS : Proxy.Type.HTTP;
        return new Proxy(t, InetSocketAddress.createUnresolved(host(), port()));
    }

    public static boolean webViewSupportsProxy() {
        try {
            return WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE);
        } catch (Throwable t) {
            return false;
        }
    }

    private static Executor mainExecutor() {
        final Handler h = new Handler(Looper.getMainLooper());
        return new Executor() {
            @Override
            public void execute(Runnable r) {
                h.post(r);
            }
        };
    }

    /**
     * Aplica (ou remove) o proxy no WebView conforme o estado salvo.
     * Chama done na thread principal ao concluir; ok=false se não foi possível aplicar.
     */
    public void applyToWebView(final Done done) {
        final boolean want = isEnabled() && isConfigured();
        if (!webViewSupportsProxy()) {
            // sem suporte: ok somente se o proxy não é desejado
            done.run(!want);
            return;
        }
        try {
            if (want) {
                String rule = (SOCKS5.equals(type()) ? "socks5://" : "http://") + host() + ":" + port();
                ProxyConfig cfg = new ProxyConfig.Builder().addProxyRule(rule).build();
                ProxyController.getInstance().setProxyOverride(cfg, mainExecutor(), new Runnable() {
                    @Override
                    public void run() {
                        done.run(true);
                    }
                });
            } else {
                ProxyController.getInstance().clearProxyOverride(mainExecutor(), new Runnable() {
                    @Override
                    public void run() {
                        done.run(true);
                    }
                });
            }
        } catch (RuntimeException e) {
            done.run(false);
        }
    }

    public interface Done {
        void run(boolean ok);
    }
}
