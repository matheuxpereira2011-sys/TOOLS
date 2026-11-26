package com.tools.app.core;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;

/** Estado da conexão, consulta de IP público e teste de conectividade (sempre via HTTPS). */
public class PrivacyManager {
    private static final String[] IP_ENDPOINTS = {
            "https://api.ipify.org?format=json",
            "https://api64.ipify.org?format=json",
            "https://icanhazip.com"
    };

    public interface Callback {
        void done(boolean ok, String message);
    }

    public static class Conn {
        public boolean connected;
        public String label;
    }

    private final Handler main = new Handler(Looper.getMainLooper());

    @SuppressWarnings("deprecation")
    public static Conn connection(Context c) {
        Conn r = new Conn();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        if (ni != null && ni.isConnected()) {
            r.connected = true;
            r.label = ni.getTypeName() + (ni.getSubtypeName() != null && ni.getSubtypeName().length() > 0
                    ? " (" + ni.getSubtypeName() + ")" : "");
        } else {
            r.connected = false;
            r.label = "sem conexão";
        }
        return r;
    }

    /** Consulta o IP público (thread de fundo). */
    public void fetchPublicIp(final Proxy proxy, final Callback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = "falha";
                for (String ep : IP_ENDPOINTS) {
                    try {
                        String body = get(ep, proxy).trim();
                        String ip = body.startsWith("{") ? new JSONObject(body).optString("ip") : body;
                        if (ip.length() > 0 && ip.length() < 64) {
                            post(cb, true, ip);
                            return;
                        }
                    } catch (Exception e) {
                        err = e.getClass().getSimpleName() + ": " + e.getMessage();
                    }
                }
                post(cb, false, err);
            }
        }).start();
    }

    /** Mede a latência de uma requisição HTTPS (thread de fundo). */
    public void testConnectivity(final Proxy proxy, final Callback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                long t0 = System.currentTimeMillis();
                try {
                    String body = get(IP_ENDPOINTS[0], proxy).trim();
                    String ip = new JSONObject(body).optString("ip");
                    post(cb, true, "OK em " + (System.currentTimeMillis() - t0) + " ms — IP visto: " + ip);
                } catch (Exception e) {
                    post(cb, false, e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }).start();
    }

    private void post(final Callback cb, final boolean ok, final String msg) {
        main.post(new Runnable() {
            @Override
            public void run() {
                cb.done(ok, msg);
            }
        });
    }

    private static String get(String url, Proxy proxy) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(proxy);
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "TOOLS/1.0");
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null && sb.length() < 4096) sb.append(line);
            br.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }
}
