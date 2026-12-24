package com.mamir.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView web;
    private int choosingSlot = -1;
    private SharedPreferences prefs;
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
                return !url.startsWith("file:///android_asset/");
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                refreshSlots();
                updateWeather();
            }
        });

        setContentView(web);
        hideBars();

        web.loadUrl("file:///android_asset/index.html");
        web.requestFocus();
    }

    private void updateWeather() {

        if (weatherLoading) return;

        weatherLoading = true;

        new Thread(() -> {

            HttpURLConnection connection = null;

            try {

                String address =
                    "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=36.27"
                    + "&longitude=36.57"
                    + "&current=temperature_2m,weather_code"
                    + "&timezone=Europe%2FIstanbul";

                URL url = new URL(address);

                connection =
                    (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                if (connection.getResponseCode() != 200) {
                    throw new Exception("Weather HTTP error");
                }

                StringBuilder result = new StringBuilder();

                try (
                    BufferedReader reader =
                        new BufferedReader(
                            new InputStreamReader(
                                connection.getInputStream(), "UTF-8"
                            )
                        )
                ) {
                    String line;

                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                    }
                }

                JSONObject json =
                    new JSONObject(result.toString());

                JSONObject current =
                    json.getJSONObject("current");

                int temperature = (int) Math.round(
                    current.getDouble("temperature_2m")
                );

                int code = current.getInt("weather_code");

                String description;
                String icon;

                if (code == 0) {
                    description = "Açık";
                    icon = "☀";
                } else if (code <= 2) {
                    description = "Parçalı bulutlu";
                    icon = "⛅";
                } else if (code == 3) {
                    description = "Bulutlu";
                    icon = "☁";
                } else if (code == 45 || code == 48) {
                    description = "Sisli";
                    icon = "🌫";
                } else if (code >= 95) {
                    description = "Gök gürültülü";
                    icon = "⛈";
                } else if (
                    (code >= 71 && code <= 77)
                    || code == 85 || code == 86
                ) {
                    description = "Karlı";
                    icon = "❄";
                } else {
                    description = "Yağışlı";
                    icon = "🌧";
                }

                final String value =
                    icon + " " + temperature + "°";

                final String detail = description;

                runOnUiThread(() -> {

                    weatherLoading = false;

                    if (web == null || isFinishing()) return;

                    String js =
                        "(function(){"
                        + "var v=document.getElementById('weatherValue');"
                        + "var s=document.getElementById('weatherSmall');"
                        + "if(v)v.textContent="
                        + JSONObject.quote(value) + ";"
                        + "if(s)s.textContent="
                        + JSONObject.quote(detail) + ";"
                        + "})();";

                    web.evaluateJavascript(js, null);
                });

            } catch (Exception e) {

                runOnUiThread(() -> {

                    weatherLoading = false;

                    if (web == null || isFinishing()) return;

                    web.evaluateJavascript(
                        "(function(){"
                        + "var s=document.getElementById('weatherSmall');"
                        + "if(s)s.textContent='Veri alınamadı';"
                        + "})();",
                        null
                    );
                });

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }

        }).start();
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
        }

        if (!ok) {
            say(name + " bu cihazda yüklü değil veya açılamıyor.");
        }
    }

    private void selectInput(int index) {

        try {

            TvInputManager manager =
                (TvInputManager) getSystemService(TV_INPUT_SERVICE);

            ArrayList<TvInputInfo> ports = new ArrayList<>();

            for (TvInputInfo input : manager.getTvInputList()) {

                if (
                    index == 0 &&
                    input.getType() == TvInputInfo.TYPE_TUNER
                ) {

                    Intent tv = new Intent(
                        Intent.ACTION_VIEW,
                        TvContract.Channels.CONTENT_URI
                    );

                    startSafe(
                        tv,
                        "Uydu girişi üreticinin kumandasından seçilmeli."
                    );

                    return;
                }

                if (
                    input.getType() == TvInputInfo.TYPE_HDMI &&
                    input.isPassthroughInput()
                ) {
                    ports.add(input);
                }
            }

            ports.sort(
                Comparator.comparing(
                    a -> a.loadLabel(this).toString()
                )
            );

            if (index > 0 && index <= ports.size()) {

                startSafe(
                    new Intent(
                        Intent.ACTION_VIEW,
                        TvContract.buildChannelUriForPassthroughInput(
                            ports.get(index - 1).getId()
                        )
                    ),
                    "Bu TV HDMI geçişini uygulamalara açmıyor."
                );

                return;
            }

        } catch (Exception ignored) {}

        say("Bu TV'de giriş seçimi kumandadan yapılmalıdır.");
    }

    private void chooseVideo(int slot) {

        choosingSlot = slot;

        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);

        i.setType("video/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);

        i.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION |
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        );

        startSafeForResult(i);
    }

    private void startSafeForResult(Intent i) {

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

        Uri u = Uri.parse(saved);

        Intent i = new Intent(Intent.ACTION_VIEW);

        i.setDataAndType(u, "video/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        try {
            startActivity(i);
        } catch (Exception e) {
            say("Video açılamadı. Ayarlar'dan yeniden seçin.");
        }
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
            choosingSlot >= 0
        ) {

            Uri u = data.getData();

            try {

                getContentResolver().takePersistableUriPermission(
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

            refreshSlots();

            say("Video kısayolu kaydedildi.");
        }
    }

    private void refreshSlots() {

        if (web == null) return;

        for (int x = 0; x < 4; x++) {

            boolean saved = prefs.contains("video" + x);

            web.evaluateJavascript(
                "window.setVideoSlot && window.setVideoSlot("
                + x + "," + saved + ")",
                null
            );
        }
    }

    public class Bridge {

        @JavascriptInterface
        public void app(String s) {
            runOnUiThread(() -> openApp(s));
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
