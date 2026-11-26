package com.tools.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.tools.app.core.Shortcut;
import com.tools.app.core.ShortcutManager;
import com.tools.app.ui.Ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Módulo Shortcuts: gerenciador de atalhos (links, comandos Termux, apps). */
public class ShortcutsActivity extends Activity {
    private static final String[] TYPES = {"Link (site)", "Comando Termux", "App instalado"};
    private static final String[] TYPE_IDS = {Shortcut.LINK, Shortcut.TERMUX, Shortcut.APP};

    private LinearLayout body;
    private ShortcutManager sm;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sm = new ShortcutManager(this);
        body = Ui.page(this, "shortcuts");
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        body.addView(Ui.button(this, "+ Novo atalho", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(null);
            }
        }));
        List<Shortcut> all = sm.list();
        if (all.isEmpty()) {
            body.addView(Ui.text(this, "Nenhum atalho. Toque em \"+ Novo atalho\".", 12, Ui.DIM, false),
                    Ui.margin(this, 0, 12, 0, 0));
            return;
        }
        List<String> cats = new ArrayList<String>();
        for (Shortcut s : all) if (!cats.contains(s.category)) cats.add(s.category);
        Collections.sort(cats);
        for (String cat : cats) {
            body.addView(Ui.text(this, "# " + cat, 13, Ui.AMBER, true), Ui.margin(this, 0, 14, 0, 4));
            for (Shortcut s : all) {
                if (s.category.equals(cat)) body.addView(item(s), Ui.margin(this, 0, 6, 0, 0));
            }
        }
    }

    private View item(final Shortcut s) {
        LinearLayout c = Ui.card(this);
        LinearLayout top = Ui.row(this);
        TextView ic = Ui.text(this, s.icon, 16, Ui.GREEN, true);
        ic.setMinWidth(Ui.dp(this, 44));
        top.addView(ic);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(Ui.text(this, s.name, 14, Ui.GREEN, true));
        if (s.description.length() > 0) info.addView(Ui.text(this, s.description, 12, Ui.TEXT, false));
        info.addView(Ui.text(this, typeLabel(s.type) + " → " + s.action, 11, Ui.DIM, false));
        top.addView(info, Ui.lp(0, Ui.WRAP, 1f));
        c.addView(top);

        LinearLayout r = Ui.row(this);
        r.addView(Ui.button(this, "Executar", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.execute(ShortcutsActivity.this, s);
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        r.addView(Ui.button(this, "Editar", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(s);
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        r.addView(Ui.button(this, "Excluir", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(ShortcutsActivity.this)
                        .setTitle("Excluir atalho?")
                        .setMessage(s.name)
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Excluir", (d, w) -> {
                            sm.delete(s.id);
                            render();
                        })
                        .show();
            }
        }), Ui.lp(0, Ui.WRAP, 1f));
        c.addView(r, Ui.margin(this, 0, 8, 0, 0));
        return c;
    }

    private static String typeLabel(String t) {
        for (int i = 0; i < TYPE_IDS.length; i++) if (TYPE_IDS[i].equals(t)) return TYPES[i];
        return t;
    }

    /** Lista apps com launcher (exceto o próprio TOOLS), ordenados pelo nome. */
    private void loadApps(final List<String> labels, final List<String> pkgs) {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        final List<String[]> tmp = new ArrayList<String[]>();
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            tmp.add(new String[]{String.valueOf(ri.loadLabel(pm)), pkg});
        }
        Collections.sort(tmp, new Comparator<String[]>() {
            @Override
            public int compare(String[] a, String[] b) {
                return a[0].compareToIgnoreCase(b[0]);
            }
        });
        for (String[] t : tmp) {
            labels.add(t[0] + " (" + t[1] + ")");
            pkgs.add(t[1]);
        }
    }

    private void edit(final Shortcut existing) {
        final Shortcut s = existing != null ? existing : new Shortcut();
        ScrollView sv = new ScrollView(this);
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        f.setPadding(p, p, p, 0);
        sv.addView(f);

        final EditText name = Ui.input(this, "nome");
        name.setText(s.name);
        final EditText desc = Ui.input(this, "descrição (opcional)");
        desc.setText(s.description);
        final EditText cat = Ui.input(this, "categoria");
        cat.setText(s.category);
        final Spinner icon = Ui.spinner(this, Shortcut.ICONS);
        for (int i = 0; i < Shortcut.ICONS.length; i++) if (Shortcut.ICONS[i].equals(s.icon)) icon.setSelection(i);
        final Spinner type = Ui.spinner(this, TYPES);
        for (int i = 0; i < TYPE_IDS.length; i++) if (TYPE_IDS[i].equals(s.type)) type.setSelection(i);
        final EditText action = Ui.input(this, "https://site.com");
        final List<String> labels = new ArrayList<String>();
        final List<String> pkgs = new ArrayList<String>();
        loadApps(labels, pkgs);
        final Spinner apps = Ui.spinner(this, labels.toArray(new String[0]));
        if (Shortcut.APP.equals(s.type)) {
            int idx = pkgs.indexOf(s.action);
            if (idx >= 0) apps.setSelection(idx);
        } else {
            action.setText(s.action);
        }

        f.addView(Ui.label(this, "nome"));
        f.addView(name);
        f.addView(Ui.label(this, "descrição"));
        f.addView(desc);
        f.addView(Ui.label(this, "categoria"));
        f.addView(cat);
        f.addView(Ui.label(this, "ícone"));
        f.addView(icon);
        f.addView(Ui.label(this, "tipo de ação"));
        f.addView(type);
        final TextView actionLabel = Ui.label(this, "ação");
        f.addView(actionLabel);
        f.addView(action);
        f.addView(apps);

        type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                boolean isApp = TYPE_IDS[pos].equals(Shortcut.APP);
                apps.setVisibility(isApp ? View.VISIBLE : View.GONE);
                action.setVisibility(isApp ? View.GONE : View.VISIBLE);
                action.setHint(TYPE_IDS[pos].equals(Shortcut.LINK) ? "https://site.com" : "comando (ex.: pkg update)");
                actionLabel.setText(isApp ? "aplicativo" : (TYPE_IDS[pos].equals(Shortcut.LINK) ? "URL" : "comando"));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Novo atalho" : "Editar atalho")
                .setView(sv)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        dlg.show();
        // Sobrescreve o clique para validar sem fechar o diálogo em caso de erro.
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = TYPE_IDS[type.getSelectedItemPosition()];
                String n = name.getText().toString().trim();
                String act;
                if (Shortcut.APP.equals(t)) {
                    int pos = apps.getSelectedItemPosition();
                    act = pos >= 0 && pos < pkgs.size() ? pkgs.get(pos) : "";
                } else {
                    act = action.getText().toString().trim();
                }
                if (n.length() == 0) {
                    Ui.toast(ShortcutsActivity.this, "Informe o nome.");
                    return;
                }
                if (act.length() == 0) {
                    Ui.toast(ShortcutsActivity.this, "Informe a ação.");
                    return;
                }
                if (Shortcut.LINK.equals(t) && !act.matches("^[A-Za-z][A-Za-z0-9+.-]*://.*")) {
                    act = "https://" + act;
                }
                if (Shortcut.LINK.equals(t) && !act.toLowerCase().startsWith("https://")) {
                    Ui.toast(ShortcutsActivity.this, "Só links HTTPS são permitidos.");
                    return;
                }
                s.name = n;
                s.description = desc.getText().toString().trim();
                String c = cat.getText().toString().trim();
                s.category = c.length() == 0 ? "Geral" : c;
                s.icon = Shortcut.ICONS[icon.getSelectedItemPosition()];
                s.type = t;
                s.action = act;
                sm.save(s);
                dlg.dismiss();
                render();
            }
        });
    }
}
