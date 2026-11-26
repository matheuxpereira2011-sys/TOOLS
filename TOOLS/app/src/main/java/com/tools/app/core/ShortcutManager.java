package com.tools.app.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.tools.app.BrowserActivity;
import com.tools.app.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** CRUD de atalhos (armazenados localmente) e execução da ação de cada um. */
public class ShortcutManager {
    private static final String KEY = "shortcuts";
    private final Context ctx;

    public ShortcutManager(Context c) {
        this.ctx = c.getApplicationContext();
    }

    public List<Shortcut> list() {
        List<Shortcut> out = new ArrayList<Shortcut>();
        JSONArray a = Store.getArray(ctx, KEY);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(Shortcut.fromJson(o));
        }
        return out;
    }

    public int count() {
        return Store.getArray(ctx, KEY).length();
    }

    /** Insere (id vazio) ou atualiza um atalho. */
    public void save(Shortcut s) {
        List<Shortcut> all = list();
        if (s.id == null || s.id.length() == 0) {
            s.id = UUID.randomUUID().toString();
            all.add(s);
        } else {
            boolean found = false;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id.equals(s.id)) {
                    all.set(i, s);
                    found = true;
                    break;
                }
            }
            if (!found) all.add(s);
        }
        write(all);
    }

    public void delete(String id) {
        List<Shortcut> all = list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
                break;
            }
        }
        write(all);
    }

    private void write(List<Shortcut> all) {
        JSONArray a = new JSONArray();
        for (Shortcut s : all) a.put(s.toJson());
        Store.putArray(ctx, KEY, a);
    }

    /** Executa o atalho. Comandos do Termux sempre pedem confirmação explícita. */
    public void execute(Activity a, Shortcut s) {
        if (Shortcut.LINK.equals(s.type)) {
            Intent i = new Intent(a, BrowserActivity.class);
            i.putExtra(BrowserActivity.EXTRA_URL, s.action);
            a.startActivity(i);
        } else if (Shortcut.TERMUX.equals(s.type)) {
            TerminalManager.confirmAndRun(a, s.action);
        } else if (Shortcut.APP.equals(s.type)) {
            Intent i = a.getPackageManager().getLaunchIntentForPackage(s.action);
            if (i == null) {
                Ui.toast(a, "App não encontrado/instalado: " + s.action);
            } else {
                a.startActivity(i);
            }
        }
    }
}
