package com.tools.app.core;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Histórico e favoritos do navegador (armazenamento local). */
public class BrowserData {
    public static class Entry {
        public String title;
        public String url;
    }

    private static final String HIST = "browser_history";
    private static final String FAVS = "browser_bookmarks";
    private static final int MAX_HISTORY = 500;
    private final Context ctx;

    public BrowserData(Context c) {
        this.ctx = c.getApplicationContext();
    }

    private List<Entry> read(String key) {
        List<Entry> out = new ArrayList<Entry>();
        JSONArray a = Store.getArray(ctx, key);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Entry e = new Entry();
            e.title = o.optString("title");
            e.url = o.optString("url");
            out.add(e);
        }
        return out;
    }

    private void write(String key, List<Entry> list) {
        JSONArray a = new JSONArray();
        for (Entry e : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("title", e.title);
                o.put("url", e.url);
            } catch (JSONException ignored) {
            }
            a.put(o);
        }
        Store.putArray(ctx, key, a);
    }

    /** Mais recente primeiro. */
    public List<Entry> history() {
        return read(HIST);
    }

    public void addHistory(String title, String url) {
        List<Entry> h = read(HIST);
        if (!h.isEmpty() && h.get(0).url.equals(url)) {
            h.get(0).title = title;
        } else {
            Entry e = new Entry();
            e.title = title;
            e.url = url;
            h.add(0, e);
        }
        while (h.size() > MAX_HISTORY) h.remove(h.size() - 1);
        write(HIST, h);
    }

    public void clearHistory() {
        write(HIST, new ArrayList<Entry>());
    }

    public List<Entry> bookmarks() {
        return read(FAVS);
    }

    public boolean isBookmarked(String url) {
        for (Entry e : read(FAVS)) if (e.url.equals(url)) return true;
        return false;
    }

    public void addBookmark(String title, String url) {
        if (isBookmarked(url)) return;
        List<Entry> b = read(FAVS);
        Entry e = new Entry();
        e.title = title;
        e.url = url;
        b.add(0, e);
        write(FAVS, b);
    }

    public void removeBookmark(String url) {
        List<Entry> b = read(FAVS);
        for (int i = 0; i < b.size(); i++) {
            if (b.get(i).url.equals(url)) {
                b.remove(i);
                break;
            }
        }
        write(FAVS, b);
    }
}
