package com.tools.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

/** Armazenamento local (SharedPreferences privadas do app) de listas JSON. */
public final class Store {
    private static final String PREF = "tools_store";

    private Store() { }

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static JSONArray getArray(Context c, String key) {
        try {
            return new JSONArray(prefs(c).getString(key, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public static void putArray(Context c, String key, JSONArray a) {
        prefs(c).edit().putString(key, a.toString()).commit();
    }
}
