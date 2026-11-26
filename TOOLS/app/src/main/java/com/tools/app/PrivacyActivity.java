package com.tools.app;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.tools.app.core.PrivacyManager;
import com.tools.app.core.ProxyManager;
import com.tools.app.ui.Ui;

/** Módulo Privacy / Proxy. */
public class PrivacyActivity extends Activity {
    private ProxyManager proxy;
    private final PrivacyManager privacy = new PrivacyManager();
    private TextView connText, ipText, serverText, stateText, resultText;
    private Spinner typeSpinner;
    private EditText hostIn, portIn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        proxy = new ProxyManager(this);
        LinearLayout body = Ui.page(this, "privacy");

        // --- conexão ---
        LinearLayout c1 = Ui.card(this);
        c1.addView(Ui.text(this, "[ CONEXÃO ]", 13, Ui.GREEN, true));
        connText = Ui.text(this, "", 12, Ui.TEXT, false);
        ipText = Ui.text(this, "IP público: (não consultado)", 12, Ui.TEXT, false);
        c1.addView(connText, Ui.margin(this, 0, 8, 0, 0));
        c1.addView(ipText, Ui.margin(this, 0, 4, 0, 8));
        c1.addView(Ui.button(this, "Consultar IP público (ipify.org via HTTPS)", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchIp();
            }
        }));
        body.addView(c1, Ui.margin(this, 0, 0, 0, 12));

        // --- proxy ---
        LinearLayout c2 = Ui.card(this);
        c2.addView(Ui.text(this, "[ PROXY ]", 13, Ui.GREEN, true));
        stateText = Ui.text(this, "", 12, Ui.TEXT, true);
        serverText = Ui.text(this, "", 12, Ui.TEXT, false);
        c2.addView(stateText, Ui.margin(this, 0, 8, 0, 0));
        c2.addView(serverText, Ui.margin(this, 0, 2, 0, 4));

        c2.addView(Ui.label(this, "tipo"));
        typeSpinner = Ui.spinner(this, new String[]{ProxyManager.HTTP, ProxyManager.SOCKS5});
        typeSpinner.setSelection(ProxyManager.SOCKS5.equals(proxy.type()) ? 1 : 0);
        c2.addView(typeSpinner);
        c2.addView(Ui.label(this, "host"));
        hostIn = Ui.input(this, "ex.: proxy.exemplo.com");
        hostIn.setText(proxy.host());
        hostIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        c2.addView(hostIn);
        c2.addView(Ui.label(this, "porta"));
        portIn = Ui.input(this, "ex.: 1080");
        portIn.setInputType(InputType.TYPE_CLASS_NUMBER);
        portIn.setText(proxy.port() > 0 ? String.valueOf(proxy.port()) : "");
        c2.addView(portIn);

        c2.addView(Ui.button(this, "Salvar servidor", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveServer();
            }
        }), Ui.margin(this, 0, 10, 0, 0));
        c2.addView(Ui.button(this, "Ativar / Desativar proxy", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle();
            }
        }), Ui.margin(this, 0, 6, 0, 0));
        c2.addView(Ui.button(this, "Testar conexão direta", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                test(false);
            }
        }), Ui.margin(this, 0, 6, 0, 0));
        c2.addView(Ui.button(this, "Testar via proxy salvo", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                test(true);
            }
        }), Ui.margin(this, 0, 6, 0, 0));
        resultText = Ui.text(this, "", 12, Ui.TEXT, false);
        c2.addView(resultText, Ui.margin(this, 0, 8, 0, 0));
        body.addView(c2, Ui.margin(this, 0, 0, 0, 12));

        // --- avisos ---
        LinearLayout c3 = Ui.card(this);
        c3.addView(Ui.text(this, "[ AVISOS ]", 13, Ui.AMBER, true));
        c3.addView(Ui.text(this,
                "• Proxy NÃO garante anonimato: o dono do servidor vê seu tráfego (HTTPS protege o conteúdo, não o destino), "
                + "e o IP pode vazar por WebRTC, DNS ou apps fora do TOOLS.\n"
                + "• O proxy vale apenas para o navegador do TOOLS e para os testes deste módulo — não é uma VPN do sistema.\n"
                + "• Proxy com usuário/senha não é suportado. Use apenas servidores em que você confia.\n"
                + "• Se o WebView instalado não suportar override de proxy, o navegador fica bloqueado enquanto o proxy estiver ativo.\n"
                + "• Troca periódica automática de servidores não está implementada (exige lista de servidores autorizada).",
                12, Ui.TEXT, false), Ui.margin(this, 0, 6, 0, 0));
        body.addView(c3);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        PrivacyManager.Conn c = PrivacyManager.connection(this);
        connText.setText("Conexão: " + (c.connected ? "ONLINE · " : "OFFLINE · ") + c.label);
        connText.setTextColor(c.connected ? Ui.GREEN : Ui.RED);
        boolean on = proxy.isEnabled() && proxy.isConfigured();
        stateText.setText("Estado: " + (on ? "ATIVO" : "DESATIVADO"));
        stateText.setTextColor(on ? Ui.GREEN : Ui.AMBER);
        String extra = "";
        if (on && !ProxyManager.webViewSupportsProxy()) {
            extra = "\n⚠ WebView sem suporte a proxy: navegador bloqueado";
        }
        serverText.setText("Servidor: " + proxy.serverLabel() + extra);
    }

    private void saveServer() {
        String host = hostIn.getText().toString().trim();
        String err = ProxyManager.validate(host, portIn.getText().toString());
        if (err != null) {
            Ui.toast(this, err);
            return;
        }
        proxy.save((String) typeSpinner.getSelectedItem(), host, Integer.parseInt(portIn.getText().toString().trim()));
        proxy.applyToWebView(new ProxyManager.Done() {
            @Override
            public void run(boolean ok) {
                refresh();
            }
        });
        Ui.toast(this, "Servidor salvo.");
        refresh();
    }

    private void toggle() {
        if (!proxy.isEnabled()) {
            if (!proxy.isConfigured()) {
                Ui.toast(this, "Salve um servidor antes de ativar.");
                return;
            }
            proxy.setEnabledFlag(true);
        } else {
            proxy.setEnabledFlag(false);
        }
        proxy.applyToWebView(new ProxyManager.Done() {
            @Override
            public void run(boolean ok) {
                if (!ok) {
                    Ui.toast(PrivacyActivity.this,
                            "Este WebView não suporta proxy. Navegador ficará bloqueado com proxy ativo; atualize o WebView/Chrome.");
                } else {
                    Ui.toast(PrivacyActivity.this, proxy.isEnabled() ? "Proxy ativado." : "Proxy desativado.");
                }
                refresh();
            }
        });
        refresh();
    }

    private void fetchIp() {
        boolean viaProxy = proxy.isEnabled() && proxy.isConfigured();
        ipText.setText("IP público: consultando" + (viaProxy ? " (via proxy)" : " (direto)") + "...");
        final String route = viaProxy ? " (via proxy)" : " (direto)";
        privacy.fetchPublicIp(proxy.javaProxy(viaProxy), new PrivacyManager.Callback() {
            @Override
            public void done(boolean ok, String message) {
                ipText.setText(ok ? "IP público: " + message + route : "IP público: falha — " + message);
                ipText.setTextColor(ok ? Ui.GREEN : Ui.RED);
            }
        });
    }

    private void test(boolean viaProxy) {
        if (viaProxy && !proxy.isConfigured()) {
            Ui.toast(this, "Salve um servidor antes de testar.");
            return;
        }
        resultText.setTextColor(Ui.TEXT);
        resultText.setText("Testando" + (viaProxy ? " via proxy" : " direto") + "...");
        privacy.testConnectivity(proxy.javaProxy(viaProxy), new PrivacyManager.Callback() {
            @Override
            public void done(boolean ok, String message) {
                resultText.setText((ok ? "✔ " : "✘ ") + message);
                resultText.setTextColor(ok ? Ui.GREEN : Ui.RED);
            }
        });
    }
}
