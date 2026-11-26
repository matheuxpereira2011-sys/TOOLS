package com.tools.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.tools.app.core.BrowserData;
import com.tools.app.core.ProxyManager;
import com.tools.app.core.Store;
import com.tools.app.ui.Ui;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Navegador integrado (WebView).
 * Segurança: somente HTTPS; erros de certificado SEMPRE cancelam a conexão (nunca proceed());
 * conteúdo misto bloqueado; acesso a arquivos desativado.
 */
public class BrowserActivity extends Activity {
    public static final String EXTRA_URL = "url";
    private static final String SEARCH = "https://duckduckgo.com/?q=";

    private static class Tab {
        WebView web;
        String title = "Nova aba";
        String sslMsg;
    }

    private final List<Tab> tabs = new ArrayList<Tab>();
    private int cur = -1;

    private FrameLayout content;
    private LinearLayout tabBar;
    private EditText urlIn;
    private ProgressBar progress;
    private Button favBtn;
    private TextView privLabel;

    private BrowserData data;
    private ProxyManager proxy;
    private boolean privateMode = false;
    private boolean blocked = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.style(this);
        data = new BrowserData(this);
        proxy = new ProxyManager(this);
        buildUi();

        final String startUrl = getIntent().getStringExtra(EXTRA_URL);
        // O proxy precisa estar aplicado ANTES da primeira requisição (fail-closed).
        proxy.applyToWebView(new ProxyManager.Done() {
            @Override
            public void run(boolean ok) {
                if (!ok) {
                    blocked = true;
                    TextView t = Ui.text(BrowserActivity.this,
                            "NAVEGADOR BLOQUEADO\n\nO proxy está ativo, mas o WebView deste aparelho não suporta "
                            + "override de proxy. Para não navegar fora do proxy sem você saber, o navegador foi bloqueado.\n\n"
                            + "Desative o proxy em PRIVACY ou atualize o Android System WebView / Chrome.",
                            13, Ui.RED, true);
                    t.setPadding(Ui.dp(BrowserActivity.this, 16), Ui.dp(BrowserActivity.this, 16),
                            Ui.dp(BrowserActivity.this, 16), 0);
                    content.addView(t);
                } else {
                    newTab(startUrl);
                }
            }
        });
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout top = Ui.row(this);
        top.setBackgroundColor(Ui.PANEL);
        int pd = Ui.dp(this, 4);
        top.setPadding(pd, pd, pd, pd);
        top.addView(navBtn("<", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Tab t = current();
                if (t != null && t.web.canGoBack()) t.web.goBack();
            }
        }));
        top.addView(navBtn(">", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Tab t = current();
                if (t != null && t.web.canGoForward()) t.web.goForward();
            }
        }));
        top.addView(navBtn("R", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Tab t = current();
                if (t != null) t.web.reload();
            }
        }));
        urlIn = Ui.input(this, "URL ou pesquisa");
        urlIn.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        urlIn.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlIn.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent e) {
                navigate(urlIn.getText().toString());
                return true;
            }
        });
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        up.setMargins(pd, 0, pd, 0);
        top.addView(urlIn, up);
        top.addView(navBtn("GO", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigate(urlIn.getText().toString());
            }
        }));
        root.addView(top, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.getProgressDrawable().setColorFilter(Ui.GREEN, PorterDuff.Mode.SRC_IN);
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 3)));

        LinearLayout tabRow = Ui.row(this);
        tabRow.setBackgroundColor(Ui.BG);
        privLabel = Ui.text(this, "[PRIVADO]", 11, Ui.AMBER, true);
        privLabel.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        privLabel.setGravity(android.view.Gravity.CENTER_VERTICAL);
        privLabel.setVisibility(View.GONE);
        tabRow.addView(privLabel, new LinearLayout.LayoutParams(Ui.WRAP, Ui.dp(this, 40)));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tabBar = Ui.row(this);
        hs.addView(tabBar);
        tabRow.addView(hs, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        root.addView(tabRow, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        LinearLayout bottom = Ui.row(this);
        bottom.setBackgroundColor(Ui.PANEL);
        favBtn = Ui.button(this, "[+FAV]", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleBookmark();
            }
        });
        bottom.addView(favBtn, Ui.lp(0, Ui.WRAP, 1f));
        bottom.addView(Ui.button(this, "[FAVS]", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showBookmarks();
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        bottom.addView(Ui.button(this, "[HIST]", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistory();
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        bottom.addView(Ui.button(this, "[MENU]", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        root.addView(bottom, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        setContentView(root);
    }

    private Button navBtn(String label, View.OnClickListener l) {
        Button b = Ui.button(this, label, l);
        b.setMinWidth(Ui.dp(this, 40));
        b.setMinimumWidth(Ui.dp(this, 40));
        return b;
    }

    private void rebuildTabs() {
        tabBar.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            String t = tabs.get(i).title;
            if (t == null || t.length() == 0) t = "aba";
            if (t.length() > 14) t = t.substring(0, 14) + "…";
            Button b = Ui.button(this, (i + 1) + ":" + t, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchTo(idx);
                }
            });
            b.setMinHeight(Ui.dp(this, 36));
            b.setMinimumHeight(Ui.dp(this, 36));
            b.setTextSize(11);
            if (i == cur) b.setBackground(Ui.box(this, Ui.GRID, Ui.GREEN, 3));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.WRAP, Ui.dp(this, 36));
            p.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
            tabBar.addView(b, p);
        }
        Button plus = Ui.button(this, "+", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newTab(null);
            }
        });
        plus.setMinHeight(Ui.dp(this, 36));
        plus.setMinimumHeight(Ui.dp(this, 36));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 36));
        pp.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        tabBar.addView(plus, pp);
    }

    // ---------------------------------------------------------------- tabs

    private Tab current() {
        return cur >= 0 && cur < tabs.size() ? tabs.get(cur) : null;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private Tab createTab() {
        final Tab tab = new Tab();
        WebView w = new WebView(this);
        w.setBackgroundColor(Ui.BG);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);          // necessário para sites modernos
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setGeolocationEnabled(false);
        s.setSaveFormData(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(privateMode ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(cookiesEnabled());
        cm.setAcceptThirdPartyCookies(w, false);

        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                String l = url.toLowerCase();
                if (l.startsWith("https://")) return false;
                if (l.startsWith("http://")) {
                    showPage(tab, "Conexão HTTP bloqueada",
                            "O TOOLS só navega por HTTPS.\n\n" + url, true);
                } else {
                    Ui.toast(BrowserActivity.this, "Esquema bloqueado: " + url);
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap f) {
                if (tab == current()) setUrlText(url);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (url != null && url.startsWith("https://") && !privateMode) {
                    String t = v.getTitle();
                    data.addHistory(t == null || t.length() == 0 ? url : t, url);
                }
                if (tab == current()) {
                    setUrlText(url);
                    updateFav();
                }
            }

            @Override
            public void onReceivedSslError(WebView v, SslErrorHandler handler, SslError error) {
                handler.cancel(); // NUNCA handler.proceed(): certificado inválido = conexão bloqueada
                tab.sslMsg = describeSsl(error);
                showPage(tab, "Certificado inválido — conexão bloqueada",
                        tab.sslMsg + "\n\n" + error.getUrl()
                        + "\n\nO TOOLS não permite continuar com certificados que o sistema não valida.", true);
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView v, int code, String desc, String failingUrl) {
                if (tab.sslMsg != null) return; // já exibimos a página de erro de certificado
                if (failingUrl != null && failingUrl.startsWith("http")) {
                    showPage(tab, "Falha ao carregar", desc + " (" + code + ")\n\n" + failingUrl, true);
                }
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                if (tab != current()) return;
                progress.setProgress(p);
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onReceivedTitle(WebView v, String title) {
                if (title != null && title.length() > 0 && !title.startsWith("data:")) {
                    tab.title = title;
                    rebuildTabs();
                }
            }
        });
        tab.web = w;
        return tab;
    }

    private void newTab(String url) {
        Tab t = createTab();
        tabs.add(t);
        switchTo(tabs.size() - 1);
        if (url != null && url.length() > 0) navigate(url);
        else showStart(t);
    }

    private void switchTo(int i) {
        if (i < 0 || i >= tabs.size()) return;
        content.removeAllViews();
        cur = i;
        Tab t = tabs.get(i);
        content.addView(t.web, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        progress.setVisibility(View.GONE);
        String u = t.web.getUrl();
        urlIn.setText(u != null && u.startsWith("http") ? u : "");
        rebuildTabs();
        updateFav();
    }

    private void closeTab(int i) {
        if (i < 0 || i >= tabs.size()) return;
        Tab t = tabs.remove(i);
        content.removeView(t.web);
        t.web.destroy();
        if (tabs.isEmpty()) {
            cur = -1;
            newTab(null);
        } else {
            switchTo(Math.min(i, tabs.size() - 1));
        }
    }

    // ---------------------------------------------------------- navegação

    private static String normalize(String in) {
        in = in.trim();
        if (in.length() == 0) return null;
        if (in.matches("^[A-Za-z][A-Za-z0-9+.\\-]*://.*")) return in;
        if (!in.contains(" ") && (in.contains(".") || in.startsWith("localhost"))) return "https://" + in;
        try {
            return SEARCH + URLEncoder.encode(in, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return null;
        }
    }

    private void navigate(String input) {
        if (blocked) return;
        Tab t = current();
        if (t == null) return;
        String u = normalize(input);
        if (u == null) return;
        String scheme = Uri.parse(u).getScheme();
        scheme = scheme == null ? "" : scheme.toLowerCase();
        t.sslMsg = null;
        if (scheme.equals("https")) {
            t.web.loadUrl(u);
            urlIn.clearFocus();
        } else if (scheme.equals("http")) {
            showPage(t, "Conexão HTTP bloqueada", "O TOOLS só navega por HTTPS.\n\n" + u, true);
        } else {
            Ui.toast(this, "Esquema não permitido: " + scheme);
        }
    }

    private void setUrlText(String url) {
        if (url != null && url.startsWith("http") && !urlIn.hasFocus()) urlIn.setText(url);
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void showPage(final Tab t, String title, String msg, boolean bad) {
        final String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{background:#000;color:#b6ffc8;font-family:monospace;padding:20px}"
                + "h1{color:" + (bad ? "#ff4d4d" : "#00ff41") + ";font-size:18px}"
                + "pre{white-space:pre-wrap;word-break:break-all;color:#2ba84a}</style></head><body><h1>"
                + esc(title) + "</h1><pre>" + esc(msg) + "</pre></body></html>";
        t.web.post(new Runnable() {
            @Override
            public void run() {
                t.web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
            }
        });
    }

    private void showStart(Tab t) {
        showPage(t, "TOOLS // BROWSER",
                "Digite uma URL (HTTPS) ou uma pesquisa na barra acima.\n"
                + (privateMode ? "\nModo privado: ligado." : ""), false);
    }

    private static String describeSsl(SslError e) {
        switch (e.getPrimaryError()) {
            case SslError.SSL_UNTRUSTED: return "Autoridade certificadora não confiável.";
            case SslError.SSL_EXPIRED: return "Certificado expirado.";
            case SslError.SSL_IDMISMATCH: return "O nome do host não confere com o certificado.";
            case SslError.SSL_NOTYETVALID: return "Certificado ainda não é válido.";
            case SslError.SSL_DATE_INVALID: return "Data do certificado inválida.";
            default: return "Certificado inválido.";
        }
    }

    // ----------------------------------------------- favoritos / histórico

    private void updateFav() {
        Tab t = current();
        String u = t == null ? null : t.web.getUrl();
        boolean on = u != null && data.isBookmarked(u);
        favBtn.setText(on ? "[-FAV]" : "[+FAV]");
    }

    private void toggleBookmark() {
        Tab t = current();
        String u = t == null ? null : t.web.getUrl();
        if (u == null || !u.startsWith("https://")) {
            Ui.toast(this, "Abra uma página HTTPS para favoritar.");
            return;
        }
        if (data.isBookmarked(u)) {
            data.removeBookmark(u);
        } else {
            String title = t.web.getTitle();
            data.addBookmark(title == null || title.length() == 0 ? u : title, u);
        }
        updateFav();
    }

    private CharSequence[] labels(List<BrowserData.Entry> list, int max) {
        int n = Math.min(list.size(), max);
        CharSequence[] out = new CharSequence[n];
        for (int i = 0; i < n; i++) {
            BrowserData.Entry e = list.get(i);
            out[i] = e.title + "\n" + e.url;
        }
        return out;
    }

    private void showHistory() {
        final List<BrowserData.Entry> h = data.history();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Histórico");
        if (h.isEmpty()) {
            b.setMessage("Histórico vazio.");
        } else {
            b.setItems(labels(h, 100), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    navigate(h.get(which).url);
                }
            });
            b.setNeutralButton("Limpar", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    data.clearHistory();
                    Ui.toast(BrowserActivity.this, "Histórico apagado.");
                }
            });
        }
        b.setNegativeButton("Fechar", null);
        b.show();
    }

    private void showBookmarks() {
        final List<BrowserData.Entry> f = data.bookmarks();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Favoritos (segure para remover)");
        if (f.isEmpty()) {
            b.setMessage("Nenhum favorito.").setNegativeButton("Fechar", null).show();
            return;
        }
        final AlertDialog[] holder = new AlertDialog[1];
        b.setItems(labels(f, 200), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                navigate(f.get(which).url);
            }
        });
        b.setNegativeButton("Fechar", null);
        holder[0] = b.create();
        holder[0].show();
        holder[0].getListView().setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                data.removeBookmark(f.get(pos).url);
                holder[0].dismiss();
                updateFav();
                showBookmarks();
                return true;
            }
        });
    }

    // ------------------------------------------------------------- menu

    private boolean cookiesEnabled() {
        return Store.prefs(this).getBoolean("cookies_enabled", true);
    }

    private void showMenu() {
        String[] items = {
                "Nova aba",
                "Fechar aba atual",
                "Modo privado: " + (privateMode ? "LIGADO" : "desligado"),
                "Cookies: " + (cookiesEnabled() ? "aceitando" : "bloqueados"),
                "Limpar cookies",
                "Limpar dados de navegação (cookies, cache, histórico)"
        };
        new AlertDialog.Builder(this).setTitle("Menu").setItems(items, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                switch (which) {
                    case 0: newTab(null); break;
                    case 1: closeTab(cur); break;
                    case 2: setPrivate(!privateMode); break;
                    case 3: toggleCookies(); break;
                    case 4:
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        Ui.toast(BrowserActivity.this, "Cookies apagados.");
                        break;
                    case 5:
                        wipeSession();
                        data.clearHistory();
                        Ui.toast(BrowserActivity.this, "Dados de navegação apagados.");
                        break;
                    default: break;
                }
            }
        }).setNegativeButton("Fechar", null).show();
    }

    private void toggleCookies() {
        boolean on = !cookiesEnabled();
        Store.prefs(this).edit().putBoolean("cookies_enabled", on).commit();
        CookieManager.getInstance().setAcceptCookie(on);
        Ui.toast(this, on ? "Cookies aceitos." : "Cookies bloqueados (recarregue a página).");
    }

    /**
     * Modo privado: não grava histórico e desativa cache. O WebView do Android 5.0 não tem perfis
     * separados; por isso, ao sair do modo privado (ou fechar o navegador) cookies, cache e
     * armazenamento web são apagados — inclusive os da navegação normal.
     */
    private void setPrivate(boolean on) {
        privateMode = on;
        for (Tab t : tabs) {
            t.web.getSettings().setCacheMode(on ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        }
        privLabel.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) wipeSession();
        Ui.toast(this, on ? "Modo privado ligado: sem histórico e sem cache."
                : "Modo privado desligado: dados da sessão apagados.");
    }

    private void wipeSession() {
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
        WebStorage.getInstance().deleteAllData();
        for (Tab t : tabs) {
            t.web.clearCache(true);
            t.web.clearFormData();
        }
    }

    // --------------------------------------------------------- lifecycle

    @Override
    public void onBackPressed() {
        Tab t = current();
        if (t != null && t.web.canGoBack()) {
            t.web.goBack();
        } else if (tabs.size() > 1) {
            closeTab(cur);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        for (Tab t : tabs) t.web.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onResume() {
        super.onResume();
        for (Tab t : tabs) t.web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (privateMode) wipeSession();
        content.removeAllViews();
        for (Tab t : tabs) t.web.destroy();
        tabs.clear();
        super.onDestroy();
    }
}
