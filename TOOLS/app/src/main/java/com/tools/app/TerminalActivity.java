package com.tools.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tools.app.core.Shortcut;
import com.tools.app.core.ShortcutManager;
import com.tools.app.core.TerminalManager;
import com.tools.app.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/** Módulo Terminal: integração com o Termux (sem emular terminal). */
public class TerminalActivity extends Activity {
    private LinearLayout body;
    private TerminalManager tm;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        tm = new TerminalManager(this);
        body = Ui.page(this, "terminal");
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        render();
    }

    private void render() {
        body.removeAllViews();
        boolean installed = TerminalManager.isInstalled(this);

        LinearLayout st = Ui.card(this);
        st.addView(Ui.text(this, "[ TERMUX ]", 13, Ui.GREEN, true));
        String v = TerminalManager.versionName(this);
        st.addView(Ui.text(this, installed ? "● instalado" + (v != null ? " (v" + v + ")" : "") : "○ não instalado",
                13, installed ? Ui.GREEN : Ui.AMBER, true), Ui.margin(this, 0, 8, 0, 0));
        st.addView(Ui.text(this, "Este dispositivo: Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")",
                12, Ui.TEXT, false), Ui.margin(this, 0, 4, 0, 0));
        if (Build.VERSION.SDK_INT < 24) {
            st.addView(Ui.text(this,
                    "⚠ As versões atuais do Termux exigem Android 7.0+. No Android 5/6 é preciso uma versão antiga do Termux "
                    + "(releases legadas no GitHub do Termux) — verifique a compatibilidade antes de instalar.",
                    12, Ui.AMBER, false), Ui.margin(this, 0, 6, 0, 0));
        }
        if (installed) {
            st.addView(Ui.button(this, "Abrir Termux", new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    if (!TerminalManager.open(TerminalActivity.this)) Ui.toast(TerminalActivity.this, "Não foi possível abrir o Termux.");
                }
            }), Ui.margin(this, 0, 10, 0, 0));
        }
        body.addView(st, Ui.margin(this, 0, 0, 0, 12));

        if (!installed) {
            LinearLayout help = Ui.card(this);
            help.addView(Ui.text(this, "[ INSTALAÇÃO ]", 13, Ui.AMBER, true));
            help.addView(Ui.text(this,
                    "1. Instale o Termux pelo F-Droid ou pelas releases oficiais do GitHub (a versão da Play Store está desatualizada).\n"
                    + "2. Abra o Termux uma vez para ele inicializar.\n"
                    + "3. Volte ao TOOLS. No Android 5/6, reinstale o TOOLS depois do Termux para a permissão RUN_COMMAND ser concedida.",
                    12, Ui.TEXT, false), Ui.margin(this, 0, 6, 0, 8));
            help.addView(Ui.button(this, "Abrir F-Droid (Termux)", new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    openUrl("https://f-droid.org/packages/com.termux/");
                }
            }));
            help.addView(Ui.button(this, "Abrir releases no GitHub", new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    openUrl("https://github.com/termux/termux-app/releases");
                }
            }), Ui.margin(this, 0, 6, 0, 0));
            body.addView(help, Ui.margin(this, 0, 0, 0, 12));
        } else {
            LinearLayout auth = Ui.card(this);
            auth.addView(Ui.text(this, "[ ENCAMINHAMENTO DE COMANDOS ]", 13, Ui.GREEN, true));
            boolean perm = TerminalManager.hasRunPermission(this);
            auth.addView(Ui.text(this, perm ? "● permissão RUN_COMMAND concedida" : "○ permissão RUN_COMMAND pendente",
                    12, perm ? Ui.GREEN : Ui.AMBER, true), Ui.margin(this, 0, 6, 0, 0));
            auth.addView(Ui.text(this,
                    "Cada comando só é enviado depois que você confirma o texto exato. No Termux, habilite uma vez:\n"
                    + "  echo \"allow-external-apps=true\" >> ~/.termux/termux.properties\n"
                    + "  termux-reload-settings\n"
                    + "Se o Termux recusar, o comando é copiado para a área de transferência.",
                    12, Ui.TEXT, false), Ui.margin(this, 0, 6, 0, 0));
            if (!perm && Build.VERSION.SDK_INT >= 23) {
                auth.addView(Ui.button(this, "Conceder permissão RUN_COMMAND", new View.OnClickListener() {
                    @Override
                    public void onClick(View x) {
                        TerminalManager.requestPermission(TerminalActivity.this);
                    }
                }), Ui.margin(this, 0, 8, 0, 0));
            }
            body.addView(auth, Ui.margin(this, 0, 0, 0, 12));
        }

        // favoritos
        LinearLayout fav = Ui.card(this);
        fav.addView(Ui.text(this, "[ COMANDOS FAVORITOS ]", 13, Ui.GREEN, true));
        fav.addView(Ui.button(this, "+ Adicionar comando", new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                addDialog();
            }
        }), Ui.margin(this, 0, 8, 0, 0));
        List<TerminalManager.Fav> all = tm.favorites();
        if (all.isEmpty()) {
            fav.addView(Ui.text(this, "Nenhum comando salvo.", 12, Ui.DIM, false), Ui.margin(this, 0, 8, 0, 0));
        }
        List<String> cats = new ArrayList<String>();
        for (TerminalManager.Fav f : all) if (!cats.contains(f.category)) cats.add(f.category);
        for (String cat : cats) {
            fav.addView(Ui.text(this, "# " + cat, 12, Ui.AMBER, true), Ui.margin(this, 0, 12, 0, 2));
            for (final TerminalManager.Fav f : all) {
                if (!f.category.equals(cat)) continue;
                fav.addView(favRow(f), Ui.margin(this, 0, 6, 0, 0));
            }
        }
        body.addView(fav);
    }

    private View favRow(final TerminalManager.Fav f) {
        LinearLayout c = Ui.card(this);
        c.setBackground(Ui.box(this, Ui.BG, Ui.GRID, 3));
        c.addView(Ui.text(this, f.name, 13, Ui.GREEN, true));
        c.addView(Ui.text(this, "$ " + f.command, 12, Ui.TEXT, false));
        LinearLayout r = Ui.row(this);
        r.addView(Ui.button(this, "Executar", new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                TerminalManager.confirmAndRun(TerminalActivity.this, f.command);
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        r.addView(Ui.button(this, "Atalho", new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                Shortcut s = new Shortcut();
                s.name = f.name;
                s.category = f.category;
                s.type = Shortcut.TERMUX;
                s.action = f.command;
                s.icon = ">_";
                new ShortcutManager(TerminalActivity.this).save(s);
                Ui.toast(TerminalActivity.this, "Atalho criado em SHORTCUTS.");
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        r.addView(Ui.button(this, "Excluir", new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                tm.deleteFavorite(f.id);
                render();
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        c.addView(r, Ui.margin(this, 0, 8, 0, 0));
        return c;
    }

    private void addDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        form.setPadding(p, p, p, 0);
        final EditText name = Ui.input(this, "nome");
        final EditText cat = Ui.input(this, "categoria (ex.: Rede)");
        final EditText cmd = Ui.input(this, "comando (ex.: pkg update)");
        form.addView(name);
        form.addView(cat, Ui.margin(this, 0, 8, 0, 0));
        form.addView(cmd, Ui.margin(this, 0, 8, 0, 0));
        new AlertDialog.Builder(this)
                .setTitle("Novo comando favorito")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (d, w) -> {
                    String n = name.getText().toString().trim();
                    String c = cmd.getText().toString().trim();
                    if (n.length() == 0 || c.length() == 0) {
                        Ui.toast(this, "Nome e comando são obrigatórios.");
                        return;
                    }
                    tm.addFavorite(n, cat.getText().toString().trim(), c);
                    render();
                })
                .show();
    }

    private void openUrl(String url) {
        Intent i = new Intent(this, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_URL, url);
        startActivity(i);
    }
}
