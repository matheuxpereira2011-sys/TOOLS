package com.tools.app.core;

import org.json.JSONException;
import org.json.JSONObject;

/** Modelo de atalho personalizável. */
public class Shortcut {
    public static final String LINK = "LINK";
    public static final String TERMUX = "TERMUX";
    public static final String APP = "APP";
    public static final String[] ICONS = {">_", "WWW", "{ }", "#", "*", "@", "$", "!"};

    public String id = "";
    public String name = "";
    public String description = "";
    public String category = "Geral";
    public String icon = ">_";
    public String type = LINK;
    public String action = "";

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("description", description);
            o.put("category", category);
            o.put("icon", icon);
            o.put("type", type);
            o.put("action", action);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Shortcut fromJson(JSONObject o) {
        Shortcut s = new Shortcut();
        s.id = o.optString("id");
        s.name = o.optString("name");
        s.description = o.optString("description");
        s.category = o.optString("category", "Geral");
        s.icon = o.optString("icon", ">_");
        s.type = o.optString("type", LINK);
        s.action = o.optString("action");
        return s;
    }
}
