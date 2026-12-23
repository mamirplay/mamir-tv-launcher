
package com.mamir.tvlauncher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.tv.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.text.*;

public class MainActivity extends Activity {

    private LinearLayout root;
    private LinearLayout calendarPanel;
    private TextView weatherNow;
    private TextView weatherForecast;
    private EditText searchBox;
    private int theme = 0;
    private final Handler handler = new Handler();
    private String weatherText = "Hava durumu yükleniyor...";
    private String forecastText = "";
    private final Locale TR = new Locale("tr", "TR");

    private final String[] themeNames = {
        "Stadyum",
        "Sarı Kırmızı Forma",
        "Siyah Altın Aslan",
        "Beyaz Galatasaray"
    };

    private final int[][] colors = {
        {0xFF490019, 0xFF850C29, 0xFFFFC629, 0xFFFFFFFF},
        {0xFF9B102C, 0xFFD61B39, 0xFFFFBA16, 0xFFFFFFFF},
        {0xFF101010, 0xFF29251E, 0xFFD4AF37, 0xFFFFFFFF},
        {0xFFF5E9D0, 0xFFFFF8EC, 0xFF9F092D, 0xFF4D1427}
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );

        theme = getSharedPreferences("mamir", MODE_PRIVATE)
            .getInt("theme", 0);

        if (theme < 0 || theme > 3) theme = 0;

        fullscreen();
        buildHome();
        loadWeather();

        handler.postDelayed(refreshTask, 60000);
    }

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            if (calendarPanel != null) {
                calendarPanel.removeAllViews();
                fillCalendar();
            }
            handler.postDelayed(this, 60000);
        }
    };

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) fullscreen();
    }

    private void fullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );
    }

    private int dp(float value) {
        return (int)(value *
            getResources().getDisplayMetrics().density + 0.5f);
    }

    private int accent() {
        return colors[theme][2];
    }

    private int ink() {
        return colors[theme][3];
    }

    private GradientDrawable surface(int color, int border) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), border);
        return bg;
    }

    private TextView label(String value, float size, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(size);
        tv.setTextColor(ink());
        tv.setGravity(Gravity.CENTER);
        if (bold) tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return tv;
    }

    private void focusStyle(View view) {
        view.setFocusable(true);
        view.setClickable(true);

        view.setOnFocusChangeListener((v, focused) -> {
            v.setBackground(surface(
                focused ? colors[theme][1] : colors[theme][0],
                focused ? 0xFFFFFFFF : accent()
            ));

            v.setScaleX(focused ? 1.035f : 1f);
            v.setScaleY(focused ? 1.035f : 1f);
        });
    }

    private TextView button(String text, Runnable action) {
        TextView v = label(text, 16, true);
        v.setPadding(dp(5), dp(3), dp(5), dp(3));
        v.setBackground(surface(colors[theme][0], accent()));
        focusStyle(v);
        v.setOnClickListener(w -> action.run());
        return v;
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(6), dp(10), dp(6));
        panel.setBackground(surface(colors[theme][0], accent()));
        return panel;
    }

    private void buildHome() {
        FrameLayout base = new FrameLayout(this);

        base.addView(new ThemeBackground(this),
            new FrameLayout.LayoutParams(-1, -1));

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(10), dp(16), dp(10));

        base.addView(root,
            new FrameLayout.LayoutParams(-1, -1));

        setContentView(base);

        // EN ÜST SABİT MENÜ ÇUBUĞU

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);

        String[] sources = {
            "Uydu", "HDMI 1", "HDMI 2",
            "HDMI 3", "HDMI 4", "Ayarlar"
        };

        for (int i = 0; i < sources.length; i++) {
            final int index = i;

            TextView b = button(sources[i], () -> {
                if (index == 5) showSettings();
                else openInput(index);
            });

            LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(0, -1, 1);

            lp.setMargins(dp(3), 0, dp(3), 0);
            bar.addView(b, lp);
        }

        root.addView(bar,
            new LinearLayout.LayoutParams(-1, 0, 0.95f));

        // TV UYGULAMALARI

        TextView title = label("TV Uygulamaları", 19, true);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setPadding(dp(8), 0, 0, 0);

        root.addView(title,
            new LinearLayout.LayoutParams(-1, 0, 0.65f));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);

        LinearLayout apps = new LinearLayout(this);
        apps.setGravity(Gravity.CENTER_VERTICAL);
        apps.setOrientation(LinearLayout.HORIZONTAL);
        apps.setPadding(dp(4), dp(4), dp(4), dp(4));

        scroll.addView(apps,
            new HorizontalScrollView.LayoutParams(-2, -1));

        fillApps(apps);

        root.addView(scroll,
            new LinearLayout.LayoutParams(-1, 0, 2.6f));

        // EKRANI İKİYE AYIRAN ARAMA ÇUBUĞU

        LinearLayout search = new LinearLayout(this);
        search.setOrientation(LinearLayout.HORIZONTAL);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setBackground(surface(colors[theme][1], accent()));
        search.setPadding(dp(8), dp(2), dp(4), dp(2));

        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(18);
        searchBox.setTextColor(ink());
        searchBox.setHintTextColor(ink());
        searchBox.setHint("İnternette ara");
        searchBox.setBackgroundColor(Color.TRANSPARENT);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        searchBox.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                performSearch();
                return true;
            }
            return false;
        });

        search.addView(searchBox,
            new LinearLayout.LayoutParams(0, -1, 1));

        TextView searchButton = button("⌕", this::performSearch);
        searchButton.setTextSize(27);

        search.addView(searchButton,
            new LinearLayout.LayoutParams(dp(65), -1));

        LinearLayout.LayoutParams searchParams =
            new LinearLayout.LayoutParams(-1, 0, 0.9f);

        searchParams.setMargins(dp(3), dp(3), dp(3), dp(7));
        root.addView(search, searchParams);

        // ALT YARI: ÜÇ EŞİT BÖLÜM

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);

        calendarPanel = panel();
        fillCalendar();

        LinearLayout weatherPanel = panel();
        fillWeather(weatherPanel);

        LinearLayout clockPanel = panel();

        TextView clockTitle = label("24 Saatlik Saat", 16, true);
        clockPanel.addView(clockTitle,
            new LinearLayout.LayoutParams(-1, 0, 0.8f));

        clockPanel.addView(new ClockView(this),
            new LinearLayout.LayoutParams(-1, 0, 5f));

        LinearLayout[] panels = {
            calendarPanel, weatherPanel, clockPanel
        };

        for (LinearLayout p : panels) {
            LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(0, -1, 1);

            lp.setMargins(dp(3), 0, dp(3), 0);
            bottom.addView(p, lp);
        }

        root.addView(bottom,
            new LinearLayout.LayoutParams(-1, 0, 4.9f));

        bar.getChildAt(0).requestFocus();
    }

    // KURULU TV UYGULAMALARINI GÖSTER

    private void fillApps(LinearLayout row) {
        PackageManager pm = getPackageManager();

        Intent tvIntent = new Intent(Intent.ACTION_MAIN);
        tvIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);

        List<ResolveInfo> list = pm.queryIntentActivities(tvIntent, 0);

        if (list.isEmpty()) {
            Intent normal = new Intent(Intent.ACTION_MAIN);
            normal.addCategory(Intent.CATEGORY_LAUNCHER);
            list = pm.queryIntentActivities(normal, 0);
        }

        HashSet<String> added = new HashSet<>();

        int displayWidth =
            getResources().getDisplayMetrics().widthPixels;

        int tileWidth = Math.max(dp(90),
            (displayWidth - dp(90)) / 6);

        for (ResolveInfo info : list) {
            final String pkg = info.activityInfo.packageName;
            final String cls = info.activityInfo.name;

            if (pkg.equals(getPackageName()) ||
                !added.add(pkg)) continue;

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(5), dp(5), dp(5), dp(5));
            tile.setBackground(surface(colors[theme][1], accent()));

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(info.loadIcon(pm));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);

            tile.addView(icon,
                new LinearLayout.LayoutParams(-1, 0, 3));

            TextView name = label(
                info.loadLabel(pm).toString(), 13, true);

            name.setSingleLine(true);

            tile.addView(name,
                new LinearLayout.LayoutParams(-1, 0, 1));

            LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(tileWidth, -1);

            lp.setMargins(dp(4), dp(3), dp(4), dp(3));
            row.addView(tile, lp);

            focusStyle(tile);

            tile.setOnClickListener(v -> {
                try {
                    Intent launch = new Intent();
                    launch.setComponent(new ComponentName(pkg, cls));
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                } catch (Exception e) {
                    toast("Uygulama açılamadı.");
                }
            });
        }

        if (row.getChildCount() == 0) {
            row.addView(label("TV uygulaması bulunamadı.", 16, true));
        }
    }

    // TARAYICI ARAMASI

    private void performSearch() {
        String query = searchBox.getText().toString().trim();

        if (query.isEmpty()) {
            searchBox.requestFocus();
            return;
        }

        try {
            startActivity(new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" +
                    Uri.encode(query))
            ));
        } catch (Exception e) {
            toast("Televizyonda uygun tarayıcı bulunamadı.");
        }
    }

    // CANLI TAKVİM

    private void fillCalendar() {
        Calendar today = Calendar.getInstance();

        Calendar month = (Calendar) today.clone();
        month.set(Calendar.DAY_OF_MONTH, 1);

        String heading =
            new SimpleDateFormat("MMMM yyyy", TR)
            .format(today.getTime()).toUpperCase(TR);

        calendarPanel.addView(label(heading, 17, true),
            new LinearLayout.LayoutParams(-1, 0, 1));

        String[] days = {
            "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"
        };

        LinearLayout heads = new LinearLayout(this);

        for (String d : days) {
            TextView text = label(d, 12, true);
            text.setTextColor(accent());
            heads.addView(text,
                new LinearLayout.LayoutParams(0, -1, 1));
        }

        calendarPanel.addView(heads,
            new LinearLayout.LayoutParams(-1, 0, 0.8f));

        int offset =
            (month.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        int max =
            month.getActualMaximum(Calendar.DAY_OF_MONTH);

        int day = 1 - offset;

        for (int week = 0; week < 6; week++) {
            LinearLayout line = new LinearLayout(this);

            for (int col = 0; col < 7; col++, day++) {
                String value = day >= 1 && day <= max
                    ? String.valueOf(day) : "";

                TextView t = label(value, 13, true);

                if (day == today.get(Calendar.DAY_OF_MONTH)) {
                    t.setBackground(surface(accent(), accent()));
                    t.setTextColor(Color.BLACK);
                }

                LinearLayout.LayoutParams cell =
                    new LinearLayout.LayoutParams(0, -1, 1);

                cell.setMargins(dp(1), dp(1), dp(1), dp(1));
                line.addView(t, cell);
            }

            calendarPanel.addView(line,
                new LinearLayout.LayoutParams(-1, 0, 1));
        }
    }

    // HAVA DURUMU

    private void fillWeather(LinearLayout panel) {

        panel.addView(label("Hava Durumu", 17, true),
            new LinearLayout.LayoutParams(-1, 0, 1));

        weatherNow = label(weatherText, 19, true);

        panel.addView(weatherNow,
            new LinearLayout.LayoutParams(-1, 0, 3));

        weatherForecast = label(forecastText, 13, false);

        panel.addView(weatherForecast,
            new LinearLayout.LayoutParams(-1, 0, 2));

        TextView refresh = button("Yenile", this::loadWeather);

        panel.addView(refresh,
            new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private String weatherSymbol(int code) {
        if (code == 0) return "☀";
        if (code <= 3) return "⛅";
        if (code <= 48) return "☁";
        if (code <= 67) return "🌧";
        if (code <= 77) return "❄";
        if (code >= 95) return "⛈";
        return "🌧";
    }

    private void loadWeather() {
        new Thread(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(
                    "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=36.27&longitude=36.57"
                    + "&current=temperature_2m,weather_code"
                    + "&daily=temperature_2m_max,weather_code"
                    + "&timezone=Europe%2FIstanbul"
                    + "&forecast_days=3"
                );

                connection =
                    (HttpURLConnection) url.openConnection();

                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        connection.getInputStream(), "UTF-8"
                    )
                );

                StringBuilder data = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    data.append(line);
                }

                reader.close();

                JSONObject json = new JSONObject(data.toString());
                JSONObject now = json.getJSONObject("current");

                int temp = (int)Math.round(
                    now.getDouble("temperature_2m")
                );

                int code = now.getInt("weather_code");

                String current = weatherSymbol(code)
                    + "  " + temp + "°C\nReyhanlı";

                JSONObject daily = json.getJSONObject("daily");

                JSONArray temps =
                    daily.getJSONArray("temperature_2m_max");

                JSONArray codes =
                    daily.getJSONArray("weather_code");

                StringBuilder forecasts = new StringBuilder();

                for (int i = 0; i < Math.min(3, temps.length()); i++) {
                    if (i > 0) forecasts.append("   ");

                    forecasts.append(weatherSymbol(codes.getInt(i)))
                        .append(" ")
                        .append(Math.round(temps.getDouble(i)))
                        .append("°");
                }

                final String f = forecasts.toString();

                runOnUiThread(() -> {
                    weatherText = current;
                    forecastText = f;

                    if (weatherNow != null)
                        weatherNow.setText(current);

                    if (weatherForecast != null)
                        weatherForecast.setText(f);
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    weatherText = "Hava durumu alınamadı";
                    if (weatherNow != null)
                        weatherNow.setText(weatherText);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    // 24 SAATLİK ANALOG SAAT

    private class ClockView extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        ClockView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);

            float x = getWidth() / 2f;
            float y = getHeight() / 2f;
            float r = Math.min(x, y) - dp(5);

            if (r <= 0) return;

            p.setStyle(Paint.Style.FILL);
            p.setColor(theme == 3 ? 0xFFFFF1CF : 0xFF171313);
            c.drawCircle(x, y, r, p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(accent());
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);

            for (int i = 0; i < 60; i++) {
                double a = Math.PI * i / 30 - Math.PI / 2;

                float start = i % 5 == 0 ? r * .90f : r * .95f;
                float end = r * .98f;

                p.setColor(accent());
                p.setStrokeWidth(i % 5 == 0 ? dp(2) : dp(1));

                c.drawLine(
                    x + (float)Math.cos(a) * start,
                    y + (float)Math.sin(a) * start,
                    x + (float)Math.cos(a) * end,
                    y + (float)Math.sin(a) * end, p
                );
            }

            p.setTypeface(Typeface.create(
                Typeface.DEFAULT, Typeface.BOLD));

            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(r * 0.13f);
            p.setColor(theme == 3 ? 0xFF222222 : Color.WHITE);

            for (int h = 1; h <= 24; h++) {
                double a = Math.PI * h / 12 - Math.PI / 2;

                float tx = x + (float)Math.cos(a) * r * .78f;
                float ty = y + (float)Math.sin(a) * r * .78f;

                c.drawText(String.valueOf(h),
                    tx,
                    ty - (p.ascent() + p.descent()) / 2,
                    p);
            }

            Calendar time = Calendar.getInstance();

            float sec = time.get(Calendar.SECOND);
            float min = time.get(Calendar.MINUTE) + sec / 60f;
            float hour = time.get(Calendar.HOUR_OF_DAY) + min / 60f;

            drawHand(c, x, y, r * .52f,
                hour / 24f,
                theme == 3 ? 0xFF222222 : Color.WHITE, dp(4));

            drawHand(c, x, y, r * .68f,
                min / 60f, 0xFFFFC629, dp(3));

            drawHand(c, x, y, r * .89f,
                sec / 60f, 0xFFDC1738, dp(1));

            p.setColor(accent());
            c.drawCircle(x, y, dp(4), p);

            postInvalidateDelayed(1000);
        }

        private void drawHand(Canvas c, float x, float y,
                              float length, float turn,
                              int color, float width) {

            double angle = turn * Math.PI * 2 - Math.PI / 2;

            p.setColor(color);
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);

            c.drawLine(x, y,
                x + (float)Math.cos(angle) * length,
                y + (float)Math.sin(angle) * length, p);
        }
    }

    // DÖRT GALATASARAY TEMASI

    private class ThemeBackground extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap image;

        ThemeBackground(Context context) {
            super(context);

            try {
                InputStream stream =
                    getAssets().open("theme" + theme + ".jpg");

                image = BitmapFactory.decodeStream(stream);
                stream.close();

            } catch (Exception ignored) {
            }
        }

        @Override
        protected void onDraw(Canvas c) {

            float w = getWidth();
            float h = getHeight();

            if (image != null) {
                p.setShader(null);
                c.drawBitmap(image, null,
                    new RectF(0, 0, w, h), p);
                return;
            }

            p.setShader(new LinearGradient(
                0, 0, w, h,
                new int[]{
                    colors[theme][0],
                    colors[theme][1],
                    colors[theme][0]
                },
                null,
                Shader.TileMode.CLAMP
            ));

            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            if (theme == 0) {

                p.setColor(0x33FFCC33);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(5));

                for (int i = 0; i < 12; i++) {
                    float d = i * dp(18);

                    c.drawOval(
                        new RectF(-w / 2 + d, -h / 2 + d,
                            w * 1.5f - d, h * .7f - d), p);
                }

                p.setStyle(Paint.Style.FILL);

                for (int i = 0; i < 18; i++) {
                    float x = w * i / 17;

                    p.setColor(0xCCFFF1A0);
                    c.drawCircle(x, h * .12f, dp(3), p);
                }

            } else if (theme == 1) {

                for (int i = -3; i < 9; i++) {
                    Path path = new Path();
                    float x = i * w / 5;

                    path.moveTo(x, 0);
                    path.lineTo(x + w / 8, 0);
                    path.lineTo(x + w * .65f, h);
                    path.lineTo(x + w * .52f, h);
                    path.close();

                    p.setColor(0x66FFBC19);
                    c.drawPath(path, p);
                }

            } else if (theme == 2) {

                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(3));
                p.setColor(0x77D4AF37);

                for (int i = 0; i < 8; i++) {
                    float d = i * dp(15);

                    c.drawLine(w - d, 0,
                        w * .4f - d, h, p);
                }

                p.setStyle(Paint.Style.FILL);

            } else {

                for (int i = 0; i < 6; i++) {
                    p.setColor(i % 2 == 0
                        ? 0x559F092D : 0x55FFBB20);

                    Path path = new Path();
                    float x = w - i * w / 12;

                    path.moveTo(x, 0);
                    path.lineTo(x + w / 10, 0);
                    path.lineTo(x - w * .6f, h);
                    path.lineTo(x - w * .7f, h);
                    path.close();
                    c.drawPath(path, p);
                }
            }
        }
    }

    // AYARLAR VE TEMA SEÇİMİ

    private void showSettings() {

        String[] choices = {
            "Tema değiştir",
            "Hava durumunu yenile",
            "Varsayılan ana ekran ayarı",
            "Televizyon sistem ayarları",
            "Kapat"
        };

        new AlertDialog.Builder(this)
            .setTitle("MAMİR TV Launcher")
            .setItems(choices, (dialog, index) -> {

                if (index == 0) chooseTheme();
                if (index == 1) loadWeather();

                if (index == 2) {
                    openSettings(Settings.ACTION_HOME_SETTINGS);
                }

                if (index == 3) {
                    openSettings(Settings.ACTION_SETTINGS);
                }
            })
            .show();
    }

    private void chooseTheme() {

        new AlertDialog.Builder(this)
            .setTitle("Galatasaray Temaları")
            .setSingleChoiceItems(themeNames, theme,
                (dialog, which) -> {

                    theme = which;

                    getSharedPreferences("mamir", MODE_PRIVATE)
                        .edit()
                        .putInt("theme", theme)
                        .apply();

                    dialog.dismiss();
                    buildHome();
                })
            .setNegativeButton("İptal", null)
            .show();
    }

    private void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            toast("Bu ayar televizyon tarafından desteklenmiyor.");
        }
    }

    // UYDU VE HDMI GİRİŞLERİ

    private void openInput(int index) {

        try {
            TvInputManager manager =
                (TvInputManager) getSystemService(TV_INPUT_SERVICE);

            if (manager == null) {
                toast("TV girişlerine erişilemiyor.");
                return;
            }

            List<TvInputInfo> inputs = manager.getTvInputList();

            for (TvInputInfo input : inputs) {

                String name = input.loadLabel(this)
                    .toString()
                    .toLowerCase(Locale.ROOT);

                if (index == 0 &&
                    input.getType() == TvInputInfo.TYPE_TUNER) {

                    Intent intent = new Intent(
                        Intent.ACTION_VIEW,
                        TvContract.buildChannelsUriForInput(
                            input.getId())
                    );

                    startActivity(intent);
                    return;
                }

                if (index > 0 &&
                    input.getType() == TvInputInfo.TYPE_HDMI) {

                    String clean = name.replaceAll(
                        "[^a-z0-9]", "");

                    if (clean.contains("hdmi" + index)) {

                        Intent intent = new Intent(
                            Intent.ACTION_VIEW,
                            TvContract.buildChannelUriForPassthroughInput(
                                input.getId())
                        );

                        startActivity(intent);
                        return;
                    }
                }
            }

            toast("Bu TV girişine erişim sağlanamadı.");

        } catch (Exception e) {
            toast("Televizyon bu kaynak değiştirme işlemini desteklemiyor.");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
