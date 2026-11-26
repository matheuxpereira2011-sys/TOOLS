package com.tools.app.core;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import com.tools.app.ui.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Integração com o Termux. Não emula terminal: apenas detecta, abre e encaminha comandos
 * ao Termux via RUN_COMMAND (exige permissão + allow-external-apps=true no Termux).
 */
public class TerminalManager {
    public static final String PKG = "com.termux";
    public static final String PERM = "com.termux.permission.RUN_COMMAND";
    public static final int REQ_PERM = 4711;
    private static final String KEY = "termux_favorites";

    /** Comando favorito organizado por categoria. */
    public static class Fav {
        public String id = "";
        public String name = "";
        public String category = "Geral";
        public String command = "";
    }

    private final Context ctx;

    public TerminalManager(Context c) {
        this.ctx = c.getApplicationContext();
    }

    public static boolean isInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(PKG, 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    public static boolean hasRunPermission(Context c) {
        if (Build.VERSION.SDK_INT < 23) {
            return c.getPackageManager().checkPermission(PERM, c.getPackageName())
                    == PackageManager.PERMISSION_GRANTED;
        }
        return c.checkSelfPermission(PERM) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean open(Activity a) {
        Intent i = a.getPackageManager().getLaunchIntentForPackage(PKG);
        if (i == null) return false;
        a.startActivity(i);
        return true;
    }

    public static void requestPermission(Activity a) {
        if (Build.VERSION.SDK_INT >= 23) {
            a.requestPermissions(new String[]{PERM}, REQ_PERM);
        }
    }

    /** Envia o comando ao Termux. Retorna null em sucesso, ou a mensagem de erro/aviso. */
    public static String run(Activity a, String cmd) {
        if (!isInstalled(a)) return "Termux não está instalado.";
        if (!hasRunPermission(a)) {
            if (Build.VERSION.SDK_INT >= 23) {
                requestPermission(a);
                return "Permissão RUN_COMMAND solicitada. Conceda e execute novamente.";
            }
            return "Sem permissão RUN_COMMAND. No Android 5/6 reinstale o TOOLS depois de instalar o Termux.";
        }
        try {
            Intent i = new Intent("com.termux.RUN_COMMAND");
            i.setClassName(PKG, "com.termux.app.RunCommandService");
            i.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
            i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-c", cmd});
            i.putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home");
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            a.startService(i);
            return null;
        } catch (SecurityException e) {
            copy(a, cmd);
            return "Termux recusou (ative allow-external-apps=true). Comando copiado para a área de transferência.";
        } catch (RuntimeException e) {
            copy(a, cmd);
            return "Falha ao enviar ao Termux: " + e.getClass().getSimpleName()
                    + ". Comando copiado para a área de transferência.";
        }
    }

    public static void copy(Context c, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("TOOLS", text));
    }

    /** Mostra o comando exato e só executa mediante autorização explícita do usuário. */
    public static void confirmAndRun(final Activity a, final String cmd) {
        new AlertDialog.Builder(a)
                .setTitle("Autorizar comando no Termux?")
                .setMessage(cmd)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Executar", (d, w) -> {
                    String err = run(a, cmd);
                    if (err != null) Ui.toast(a, err);
                })
                .show();
    }

    // ---- favoritos ----

    public List<Fav> favorites() {
        List<Fav> out = new ArrayList<Fav>();
        JSONArray arr = Store.getArray(ctx, KEY);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Fav f = new Fav();
            f.id = o.optString("id");
            f.name = o.optString("name");
            f.category = o.optString("category", "Geral");
            f.command = o.optString("command");
            out.add(f);
        }
        return out;
    }

    public void addFavorite(String name, String category, String command) {
        List<Fav> all = favorites();
        Fav f = new Fav();
        f.id = UUID.randomUUID().toString();
        f.name = name;
        f.category = category.length() == 0 ? "Geral" : category;
        f.command = command;
        all.add(f);
        writeFavs(all);
    }

    public void deleteFavorite(String id) {
        List<Fav> all = favorites();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
                break;
            }
        }
        writeFavs(all);
    }

    private void writeFavs(List<Fav> all) {
        JSONArray arr = new JSONArray();
        for (Fav f : all) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", f.id);
                o.put("name", f.name);
                o.put("category", f.category);
                o.put("command", f.command);
            } catch (JSONException ignored) {
            }
            arr.put(o);
        }
        Store.putArray(ctx, KEY, arr);
    }
}
