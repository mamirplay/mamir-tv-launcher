package com.mamir.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.ByteArrayOutputStream;

import org.json.JSONObject;
import org.json.JSONArray;

public class MainActivity extends Activity {

    private WebView web;
    private SharedPreferences prefs;
    private int choosingSlot = -1;
    private static final int PICK_VIDEO = 40;
    private boolean weatherLoading = false;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        getWindow().addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );

        prefs = getSharedPreferences("mamir", MODE_PRIVATE);

        web = new WebView(this);
        web.setBackgroundColor(0xff260b0e);

        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setAllowFileAccessFromFileURLs(false);
        web.getSettings().setAllowUniversalAccessFromFileURLs(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(true);

        web.addJavascriptInterface(new Bridge(), "Mamir");

        web.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView v, WebResourceRequest r
            ) {
                return !r.getUrl().toString()
                    .startsWith("file:///android_asset/");
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView v, String url
            ) {
                return !url.startsWith(
                    "file:///android_asset/"
                );
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                refreshSlots();
                refreshShortcuts();
                // Yeni HTML, hava ve spor verisini kendi zamanlayıcılarıyla ister.
            }
        });

        setContentView(web);
        hideBars();

        web.loadUrl("file:///android_asset/index.html");
        web.requestFocus();
    }

    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }

        web.evaluateJavascript(
            "window.closeSettingsIfOpen && window.closeSettingsIfOpen()",
            value -> {
                if (!"true".equals(value)) {
                    super.onBackPressed();
                }
            }
        );
    }

    private void say(String msg) {
        Toast.makeText(
            this, msg, Toast.LENGTH_LONG
        ).show();
    }

    private void startSafe(Intent i, String fail) {
        try {
            startActivity(i);
        } catch (Exception e) {
            say(fail);
        }
    }

    private void sendToWeb(String function, String json) {
        runOnUiThread(() -> {
            if (web == null || isFinishing()) return;

            web.evaluateJavascript(
                "if(typeof window." + function +
                "==='function'){window." +
                function + "(" + json + ");}",
                null
            );
        });
    }

    private boolean openPackages(String... packages) {

        for (String p : packages) {

            Intent i = getPackageManager()
                .getLeanbackLaunchIntentForPackage(p);

            if (i == null) {
                i = getPackageManager()
                    .getLaunchIntentForPackage(p);
            }

            if (i != null) {
                try {
                    startActivity(i);
                    return true;
                } catch (Exception ignored) {}
            }
        }

        return false;
    }

    private void openApp(String name) {

        boolean ok = false;

        switch (name) {

            case "YouTube":
                ok = openPackages(
                    "com.google.android.youtube.tv",
                    "com.google.android.youtube"
                );
                break;

            case "Netflix":
                ok = openPackages(
                    "com.netflix.ninja",
                    "com.netflix.mediaclient"
                );
                break;

            case "Prime Video":
                ok = openPackages(
                    "com.amazon.amazonvideo.livingroom",
                    "com.amazon.avod.thirdpartyclient"
                );
                break;

            case "Disney+":
                ok = openPackages(
                    "com.disney.disneyplus"
                );
                break;

            case "Spotify":
                ok = openPackages(
                    "com.spotify.tv.android",
                    "com.spotify.music"
                );
                break;

            case "Tarayıcı":
                startSafe(
                    new Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com")
                    ),
                    "Tarayıcı bulunamadı."
                );
                return;

            default:
                ok = openPackages(name);
                break;
        }

        if (!ok) {
            say("Uygulama açılamadı.");
        }
    }

    private String appIcon(String packageName) {

        try {
            Drawable icon = getPackageManager()
                .getApplicationIcon(packageName);

            Bitmap bitmap = Bitmap.createBitmap(
                96, 96, Bitmap.Config.ARGB_8888
            );

            Canvas canvas = new Canvas(bitmap);

            icon.setBounds(0, 0, 96, 96);
            icon.draw(canvas);

            ByteArrayOutputStream out =
                new ByteArrayOutputStream();

            bitmap.compress(
                Bitmap.CompressFormat.PNG, 100, out
            );

            return "data:image/png;base64," +
                Base64.encodeToString(
                    out.toByteArray(),
                    Base64.NO_WRAP
                );

        } catch (Exception e) {
            return "";
        }
    }

    private void listApps() {

        new Thread(() -> {

            JSONArray result = new JSONArray();

            try {
                ArrayList<ResolveInfo> apps =
                    new ArrayList<>();

                Intent tv = new Intent(Intent.ACTION_MAIN);
                tv.addCategory(
                    Intent.CATEGORY_LEANBACK_LAUNCHER
                );

                Intent normal =
                    new Intent(Intent.ACTION_MAIN);

                normal.addCategory(
                    Intent.CATEGORY_LAUNCHER
                );

                apps.addAll(
                    getPackageManager()
                        .queryIntentActivities(tv, 0)
                );

                apps.addAll(
                    getPackageManager()
                        .queryIntentActivities(normal, 0)
                );

                apps.sort(Comparator.comparing(
                    a -> a.loadLabel(
                        getPackageManager()
                    ).toString()
                ));

                HashSet<String> seen = new HashSet<>();

                for (ResolveInfo app : apps) {

                    String pkg =
                        app.activityInfo.packageName;

                    if (pkg.equals(getPackageName())) {
                        continue;
                    }

                    if (!seen.add(pkg)) continue;

                    JSONObject item = new JSONObject();

                    item.put("package", pkg);
                    item.put("pkg", pkg);

                    item.put(
                        "name",
                        app.loadLabel(
                            getPackageManager()
                        ).toString()
                    );

                    item.put("icon", appIcon(pkg));

                    result.put(item);
                }

            } catch (Exception ignored) {}

            sendToWeb("receiveApps", result.toString());
            sendToWeb("MamirInstalledApps", result.toString());

        }).start();
    }

    private void saveApp(
        int slot, String pkg, String name
    ) {

        if (slot < 0 || slot >= 6) return;

        prefs.edit()
            .putString("app_pkg_" + slot, pkg)
            .putString("app_name_" + slot, name)
            .apply();

        refreshShortcuts();

        say("Uygulama kısayolu kaydedildi.");
    }

    private void openAppSlot(int slot) {

        if (slot < 0 || slot >= 6) return;

        String pkg = prefs.getString(
            "app_pkg_" + slot, ""
        );

        if (!pkg.isEmpty()) {
            openApp(pkg);
            return;
        }

        String[] defaults = {
            "YouTube",
            "Netflix",
            "Prime Video",
            "Disney+",
            "Spotify",
            "Tarayıcı"
        };

        openApp(defaults[slot]);
    }

    private void listInputs() {

        JSONArray result = new JSONArray();

        try {
            TvInputManager manager =
                (TvInputManager)
                    getSystemService(TV_INPUT_SERVICE);

            if (manager != null) {

                for (TvInputInfo input :
                    manager.getTvInputList()) {

                    if (
                        input.getType() !=
                            TvInputInfo.TYPE_HDMI &&
                        input.getType() !=
                            TvInputInfo.TYPE_TUNER
                    ) continue;

                    JSONObject item = new JSONObject();

                    item.put("id", input.getId());

                    item.put(
                        "name",
                        input.loadLabel(this).toString()
                    );

                    item.put("type", input.getType());

                    result.put(item);
                }
            }

        } catch (Exception ignored) {}

        sendToWeb(
            "receiveInputs",
            result.toString()
        );
    }

    private void saveInput(
        int slot, String id, String name
    ) {

        if (slot < 0 || slot >= 5) return;

        prefs.edit()
            .putString("input_id_" + slot, id)
            .putString("input_name_" + slot, name)
            .apply();

        refreshShortcuts();

        say("Giriş ayarı kaydedildi.");
    }

    private void selectInput(int index) {

        if (index < 0 || index >= 5) return;

        try {
            TvInputManager manager =
                (TvInputManager)
                    getSystemService(TV_INPUT_SERVICE);

            if (manager == null) {
                say("TV girişleri bulunamadı.");
                return;
            }

            String selected = prefs.getString(
                "input_id_" + index, ""
            );

            if (!selected.isEmpty()) {

                for (TvInputInfo input :
                    manager.getTvInputList()) {

                    if (!selected.equals(input.getId())) {
                        continue;
                    }

                    if (input.isPassthroughInput()) {

                        startSafe(
                            new Intent(
                                Intent.ACTION_VIEW,
                                TvContract
                                    .buildChannelUriForPassthroughInput(
                                        input.getId()
                                    )
                            ),
                            "Bu giriş açılamadı."
                        );

                    } else {

                        startSafe(
                            new Intent(
                                Intent.ACTION_VIEW,
                                TvContract.Channels.CONTENT_URI
                            ),
                            "Uydu girişi açılamadı."
                        );
                    }

                    return;
                }
            }

            ArrayList<TvInputInfo> ports =
                new ArrayList<>();

            for (TvInputInfo input :
                manager.getTvInputList()) {

                if (
                    index == 0 &&
                    input.getType() ==
                        TvInputInfo.TYPE_TUNER
                ) {

                    startSafe(
                        new Intent(
                            Intent.ACTION_VIEW,
                            TvContract.Channels.CONTENT_URI
                        ),
                        "Uydu girişini kumandadan seçin."
                    );

                    return;
                }

                if (
                    input.getType() ==
                        TvInputInfo.TYPE_HDMI &&
                    input.isPassthroughInput()
                ) {
                    ports.add(input);
                }
            }

            ports.sort(Comparator.comparing(
                a -> a.loadLabel(this).toString()
            ));

            if (
                index > 0 &&
                index <= ports.size()
            ) {

                startSafe(
                    new Intent(
                        Intent.ACTION_VIEW,
                        TvContract
                            .buildChannelUriForPassthroughInput(
                                ports.get(index - 1).getId()
                            )
                    ),
                    "Bu HDMI girişi açılamadı."
                );

                return;
            }

        } catch (Exception ignored) {}

        say("Giriş seçimi TV kumandasından yapılmalıdır.");
    }

    private void refreshShortcuts() {

        JSONArray apps = new JSONArray();
        JSONArray inputs = new JSONArray();

        String[] defaultApps = {
            "YouTube",
            "Netflix",
            "Prime Video",
            "Disney+",
            "Spotify",
            "Tarayıcı"
        };

        String[] defaultInputs = {
            "Uydu",
            "HDMI 1",
            "HDMI 2",
            "HDMI 3",
            "HDMI 4"
        };

        try {

            for (int i = 0; i < 6; i++) {

                JSONObject item = new JSONObject();

                String pkg = prefs.getString(
                    "app_pkg_" + i, ""
                );

                item.put("slot", i);
                item.put("package", pkg);

                item.put(
                    "name",
                    prefs.getString(
                        "app_name_" + i,
                        defaultApps[i]
                    )
                );

                item.put(
                    "icon",
                    pkg.isEmpty() ? "" : appIcon(pkg)
                );

                apps.put(item);
            }

            for (int i = 0; i < 5; i++) {

                JSONObject item = new JSONObject();

                item.put("slot", i);

                item.put(
                    "id",
                    prefs.getString(
                        "input_id_" + i, ""
                    )
                );

                item.put(
                    "name",
                    prefs.getString(
                        "input_name_" + i,
                        defaultInputs[i]
                    )
                );

                inputs.put(item);
            }

        } catch (Exception ignored) {}

        sendToWeb(
            "receiveAppShortcuts",
            apps.toString()
        );

        sendToWeb(
            "receiveInputShortcuts",
            inputs.toString()
        );
    }

    private void chooseVideo(int slot) {

        choosingSlot = slot;

        Intent i = new Intent(
            Intent.ACTION_OPEN_DOCUMENT
        );

        i.setType("video/*");

        i.addCategory(
            Intent.CATEGORY_OPENABLE
        );

        i.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION |
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        );

        try {
            startActivityForResult(i, PICK_VIDEO);
        } catch (Exception e) {
            say("Dosya seçici bulunamadı.");
        }
    }

    private void playVideo(int slot) {

        String saved = prefs.getString(
            "video" + slot, null
        );

        if (saved == null) {
            chooseVideo(slot);
            return;
        }

        Intent i = new Intent(Intent.ACTION_VIEW);

        i.setDataAndType(
            Uri.parse(saved), "video/*"
        );

        i.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        );

        startSafe(i, "Video açılamadı.");
    }

    @Override
    protected void onActivityResult(
        int req, int result, Intent data
    ) {

        super.onActivityResult(req, result, data);

        if (
            req == PICK_VIDEO &&
            result == RESULT_OK &&
            data != null &&
            data.getData() != null &&
            choosingSlot >= 0 &&
            choosingSlot < 4
        ) {

            Uri u = data.getData();

            try {
                getContentResolver()
                    .takePersistableUriPermission(
                        u,
                        data.getFlags() &
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );
            } catch (Exception ignored) {}

            prefs.edit()
                .putString(
                    "video" + choosingSlot,
                    u.toString()
                )
                .apply();

            choosingSlot = -1;

            refreshSlots();

            say("Video kısayolu kaydedildi.");
        }
    }

    private void refreshSlots() {

        if (web == null) return;

        for (int x = 0; x < 4; x++) {

            boolean saved = prefs.contains(
                "video" + x
            );

            web.evaluateJavascript(
                "window.setVideoSlot && window.setVideoSlot("
                + x + "," + saved + ")",
                null
            );
        }
    }

    private void updateWeather() {

        if (weatherLoading) return;

        weatherLoading = true;

        new Thread(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(
                    "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=36.27"
                    + "&longitude=36.57"
                    + "&current=temperature_2m,weather_code"
                    + "&timezone=Europe%2FIstanbul"
                );

                connection =
                    (HttpURLConnection)
                        url.openConnection();

                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                if (connection.getResponseCode() != 200) {
                    throw new Exception();
                }

                StringBuilder result =
                    new StringBuilder();

                try (
                    BufferedReader reader =
                        new BufferedReader(
                            new InputStreamReader(
                                connection.getInputStream(),
                                "UTF-8"
                            )
                        )
                ) {

                    String line;

                    while (
                        (line = reader.readLine()) != null
                    ) {
                        result.append(line);
                    }
                }

                JSONObject current =
                    new JSONObject(result.toString())
                        .getJSONObject("current");

                int temp = (int) Math.round(
                    current.getDouble("temperature_2m")
                );

                int code =
                    current.getInt("weather_code");

                String icon;
                String description;

                if (code == 0) {
                    icon = "☀";
                    description = "Açık";
                } else if (code <= 2) {
                    icon = "⛅";
                    description = "Parçalı bulutlu";
                } else if (code == 3) {
                    icon = "☁";
                    description = "Bulutlu";
                } else if (code == 45 || code == 48) {
                    icon = "🌫";
                    description = "Sisli";
                } else if (code >= 95) {
                    icon = "⛈";
                    description = "Gök gürültülü";
                } else if (
                    (code >= 71 && code <= 77) ||
                    code == 85 || code == 86
                ) {
                    icon = "❄";
                    description = "Karlı";
                } else {
                    icon = "🌧";
                    description = "Yağışlı";
                }

                String value = icon + " " + temp + "°";

                prefs.edit()
                    .putString("weather_value", value)
                    .putString("weather_detail", description)
                    .apply();

                showWeather(value, description);

            } catch (Exception e) {

                showWeather(
                    prefs.getString(
                        "weather_value", "—°"
                    ),
                    "Güncel veri alınamadı"
                );

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }

                runOnUiThread(() ->
                    weatherLoading = false
                );
            }

        }).start();
    }

    private void showWeather(
        String value, String detail
    ) {

        runOnUiThread(() -> {

            if (web == null || isFinishing()) return;

            web.evaluateJavascript(
                "(function(){"
                + "var v=document.getElementById('weatherValue');"
                + "var s=document.getElementById('weatherSmall');"
                + "if(v)v.textContent="
                + JSONObject.quote(value) + ";"
                + "if(s)s.textContent="
                + JSONObject.quote(detail) + ";"
                + "})();",
                null
            );
        });
    }

    private static final String SPORTS_URL =
        "https://raw.githubusercontent.com/mamirplay/mamir-tv-launcher/sports-data/mamir-sports.json";
    private static final String WEATHER_URL =
        "https://api.open-meteo.com/v1/forecast?latitude=36.26791&longitude=36.56747"
        + "&current=temperature_2m,weather_code"
        + "&daily=temperature_2m_max,temperature_2m_min"
        + "&timezone=Europe%2FIstanbul&forecast_days=1";

    private String fetchJson(String endpoint) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setUseCaches(false);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Accept", "application/json");
            if (conn.getResponseCode() != 200) {
                throw new Exception("HTTP " + conn.getResponseCode());
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                char[] buf = new char[4096];
                int n;
                while ((n = reader.read(buf)) != -1) {
                    body.append(buf, 0, n);
                    if (body.length() > 2000000) throw new Exception("Veri çok büyük");
                }
            }
            String raw = body.toString();
            new JSONObject(raw);
            return raw;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void fetchSports(String requestedUrl) {
        if (!SPORTS_URL.equals(requestedUrl)) {
            sendToWeb("MamirSportsError", "null");
            return;
        }
        new Thread(() -> {
            try {
                String raw = fetchJson(SPORTS_URL);
                sendToWeb("MamirSportsReceive", JSONObject.quote(raw));
            } catch (Exception e) {
                sendToWeb("MamirSportsError", "null");
            }
        }).start();
    }

    private void fetchWeather() {
        new Thread(() -> {
            try {
                String raw = fetchJson(WEATHER_URL);
                sendToWeb("MamirWeatherReceive", JSONObject.quote(raw));
            } catch (Exception ignored) {
                // HTML'nin son başarılı hava durumu önbelleği korunur.
            }
        }).start();
    }

    private void chooseHomeLauncher() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e) {
            startSafe(new Intent(Settings.ACTION_SETTINGS),
                "Ana ekran ayarları açılamadı.");
        }
    }

    public class Bridge {

        @JavascriptInterface
        public void listInstalledApps() {
            listApps();
        }

        @JavascriptInterface
        public void launchInstalledApp(String pkg) {
            runOnUiThread(() -> {
                if (pkg == null || pkg.equals(getPackageName()) || !openPackages(pkg)) {
                    say("Uygulama açılamadı.");
                }
            });
        }

        @JavascriptInterface
        public void sportsFeed(String url) {
            fetchSports(url);
        }

        @JavascriptInterface
        public void weatherFeed() {
            fetchWeather();
        }

        @JavascriptInterface
        public void setHomeLauncher() {
            runOnUiThread(() -> chooseHomeLauncher());
        }

        @JavascriptInterface
        public void app(String s) {
            runOnUiThread(() -> openApp(s));
        }

        @JavascriptInterface
        public void appSlot(int i) {
            runOnUiThread(() -> openAppSlot(i));
        }

        @JavascriptInterface
        public void getApps() {
            listApps();
        }

        @JavascriptInterface
        public void setApp(
            int slot, String pkg, String name
        ) {
            runOnUiThread(() ->
                saveApp(slot, pkg, name)
            );
        }

        @JavascriptInterface
        public void getInputs() {
            runOnUiThread(() -> listInputs());
        }

        @JavascriptInterface
        public void setInput(
            int slot, String id, String name
        ) {
            runOnUiThread(() ->
                saveInput(slot, id, name)
            );
        }

        @JavascriptInterface
        public void getShortcuts() {
            runOnUiThread(() -> refreshShortcuts());
        }

        @JavascriptInterface
        public void search(String s) {

            runOnUiThread(() -> startSafe(
                new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "https://www.google.com/search?q="
                        + Uri.encode(s)
                    )
                ),
                "Tarayıcı bulunamadı."
            ));
        }

        @JavascriptInterface
        public void input(int i) {
            runOnUiThread(() -> selectInput(i));
        }

        @JavascriptInterface
        public void settings() {

            runOnUiThread(() -> startSafe(
                new Intent(Settings.ACTION_SETTINGS),
                "TV ayarları açılamadı."
            ));
        }

        @JavascriptInterface
        public void video(int i) {

            if (i >= 0 && i < 4) {
                runOnUiThread(() -> playVideo(i));
            }
        }

        @JavascriptInterface
        public void replaceVideo(int i) {
            if (i >= 0 && i < 4) {
                runOnUiThread(() -> chooseVideo(i));
            }
        }

        @JavascriptInterface
        public void weather() {
            runOnUiThread(() -> updateWeather());
        }
    }
}
