package com.tools.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tools.app.core.DashboardManager;
import com.tools.app.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/** Painel principal: dashboard com estado real dos módulos + navegação por cards. */
public class MainActivity extends Activity {
    private static final String LOGO =
            " _____ ___   ___  _    ____\n"
          + "|_   _/ _ \\ / _ \\| |  / ___|\n"
          + "  | || | | | | | | |  \\___ \\\n"
          + "  | || |_| | |_| | |___ ___) |\n"
          + "  |_| \\___/ \\___/|_____|____/";

    private LinearLayout body;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean booted = false;
    private View dot;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        body = Ui.page(this, "TOOLS");
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
        if (dot != null) dot.clearAnimation();
    }

    private void render() {
        handler.removeCallbacksAndMessages(null);
        body.removeAllViews();
        DashboardManager.Snapshot s = new DashboardManager(this).read();

        body.addView(Ui.text(this, LOGO, 11, Ui.GREEN, true));

        // indicador de status do sistema
        LinearLayout st = Ui.row(this);
        st.setGravity(Gravity.CENTER_VERTICAL);
        dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(s.connected ? Ui.GREEN : Ui.RED);
        dot.setBackground(g);
        st.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10)));
        AlphaAnimation pulse = new AlphaAnimation(1f, 0.25f);
        pulse.setDuration(900);
        pulse.setRepeatMode(Animation.REVERSE);
        pulse.setRepeatCount(Animation.INFINITE);
        dot.startAnimation(pulse);

        TextView statusText = Ui.text(this, "", 12, s.connected ? Ui.GREEN : Ui.RED, true);
        statusText.setPadding(Ui.dp(this, 8), 0, 0, 0);
        st.addView(statusText);
        LinearLayout.LayoutParams stp = Ui.margin(this, 0, 10, 0, 10);
        body.addView(st, stp);

        String line = (s.connected ? "SYSTEM ONLINE" : "SYSTEM OFFLINE") + " | " + s.system;
        if (booted) {
            statusText.setText(line + " _");
        } else {
            type(statusText, line, 0);
            booted = true;
        }

        // dashboard
        LinearLayout dash = Ui.card(this);
        dash.addView(Ui.text(this, "[ DASHBOARD ]", 13, Ui.GREEN, true));
        addRow(dash, "REDE", s.connection, s.connected);
        addRow(dash, "BROWSER", s.browser, s.browserOk);
        addRow(dash, "TERMUX", s.termux, s.termuxOk);
        addRow(dash, "PROXY", s.proxy, s.proxyOn);
        addRow(dash, "ATALHOS", String.valueOf(s.shortcuts), true);
        addRow(dash, "FERRAMENTAS", s.toolsAvailable + "/" + s.toolsTotal + " (" + s.toolsNames + ")", true);
        body.addView(dash, Ui.margin(this, 0, 0, 0, 12));

        // módulos
        List<View> cards = new ArrayList<View>();
        cards.add(module("[ BROWSER ]", "Navegador com abas, HTTPS estrito, favoritos, histórico e modo privado.", BrowserActivity.class));
        cards.add(module("[ TERMINAL ]", "Integração com o Termux: abrir, comandos favoritos e envio autorizado.", TerminalActivity.class));
        cards.add(module("[ PRIVACY ]", "IP público, estado da conexão e proxy HTTP/SOCKS5.", PrivacyActivity.class));
        cards.add(module("[ SHORTCUTS ]", "Atalhos para sites, comandos do Termux e apps instalados.", ShortcutsActivity.class));
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        addGrid(cards, land ? 2 : 1);
    }

    private void type(final TextView tv, final String full, final int idx) {
        if (idx > full.length()) {
            tv.setText(full + " _");
            return;
        }
        tv.setText(full.substring(0, idx) + "█");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                type(tv, full, idx + 1);
            }
        }, 18);
    }

    private void addRow(LinearLayout parent, String k, String v, boolean ok) {
        LinearLayout r = Ui.row(this);
        TextView key = Ui.text(this, (ok ? "● " : "○ ") + k, 12, ok ? Ui.GREEN : Ui.AMBER, true);
        TextView val = Ui.text(this, v, 12, Ui.TEXT, false);
        r.addView(key, new LinearLayout.LayoutParams(Ui.dp(this, 130), Ui.WRAP));
        r.addView(val, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        parent.addView(r, Ui.margin(this, 0, 6, 0, 0));
    }

    private View module(String title, String desc, final Class<?> target) {
        LinearLayout c = Ui.card(this);
        c.setBackground(Ui.box(this, Ui.PANEL, Ui.DIM, 4));
        c.addView(Ui.text(this, title, 15, Ui.GREEN, true));
        TextView d = Ui.text(this, desc, 12, Ui.TEXT, false);
        d.setPadding(0, Ui.dp(this, 6), 0, 0);
        c.addView(d);
        c.setClickable(true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, target));
            }
        });
        return c;
    }

    private void addGrid(List<View> views, int cols) {
        LinearLayout row = null;
        for (int i = 0; i < views.size(); i++) {
            if (i % cols == 0) {
                row = Ui.row(this);
                body.addView(row, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
            p.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            row.addView(views.get(i), p);
        }
        int rem = views.size() % cols;
        if (rem != 0 && row != null) {
            for (int i = rem; i < cols; i++) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
        }
    }
}
