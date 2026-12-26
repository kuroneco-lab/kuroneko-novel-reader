package jp.nonaka.novelreader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private EditText urlInput;
    private EditText searchInput;
    private TextView status;
    private ListView listView;
    private ListView resultView;
    private ArrayAdapter<String> resultAdapter;
    private int selectedResult = -1;
    private File lastDownloaded;
    private Button readBtn;
    private ScrollView importScroll;
    private final List<String> resultUrls = new ArrayList<>();
    private final List<String> resultTitles = new ArrayList<>();
    private final List<File> books = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private volatile boolean running = false;
    private android.os.PowerManager.WakeLock wakeLock;
    private View topScreen, importScreen, libraryScreen, currentScreen;
    private android.widget.FrameLayout screenContainer;
    private Button[] bottomBtns;
    private LinearLayout categoryBar;
    private final List<String> categories = new ArrayList<>();
    private String selectedCategory = "新着";
    // 検索条件（タップで切替）
    private int orderIdx = 0, genreIdx = 0, statusIdx = 0;
    private static final String[] ORDER_LABELS = {"並び順：人気・評価順", "並び順：新着・更新順", "並び順：関連順"};
    private static final String[] ORDER_NAROU = {"hyoka", "new", ""};
    private static final String[] ORDER_KAKU = {"popular", "recent", ""};
    private static final String[] GENRE_LABELS = {"ジャンル：指定なし", "ジャンル：ファンタジー", "ジャンル：恋愛",
        "ジャンル：SF", "ジャンル：文芸・ドラマ", "ジャンル：アクション", "ジャンル：ホラー", "ジャンル：ミステリー"};
    private static final String[] GENRE_NAROU = {"", "biggenre=2", "biggenre=1", "biggenre=4", "biggenre=3",
        "genre=306", "genre=305", "genre=304"};
    private static final String[] GENRE_KAKU = {"", "fantasy", "romance", "sf", "drama", "action", "horror", "mystery"};
    private static final String[] STATUS_LABELS = {"状態：指定なし", "状態：完結のみ", "状態：連載中のみ"};
    private static final String[] STATUS_NAROU = {"", "er", "r"};
    private static final String[] STATUS_KAKU = {"", "completed", "running"};

    // ---- 電子ペーパー（モノクロ）向けUI部品 ----
    private android.graphics.drawable.GradientDrawable box(int fill, int stroke, int strokeDp) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(strokeDp), stroke);
        g.setCornerRadius(dp(4));
        return g;
    }

    private LinearLayout.LayoutParams lp(int topDp, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp); p.bottomMargin = dp(bottomDp);
        return p;
    }

    private TextView section(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(17); t.setTextColor(0xFFFFFFFF);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setBackgroundColor(0xFF000000);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setLayoutParams(lp(14, 8));
        return t;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15); t.setTextColor(0xFF000000);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setLayoutParams(lp(8, 4));
        return t;
    }

    private void styleInput(EditText e) {
        e.setBackground(box(0xFFFFFFFF, 0xFF000000, 2));
        e.setTextColor(0xFF000000);
        e.setHintTextColor(0xFF666666);
        e.setTextSize(17);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setLayoutParams(lp(0, 4));
    }

    private void styleButton(Button btn) {
        btn.setBackground(box(0xFF000000, 0xFF000000, 2));
        btn.setTextColor(0xFFFFFFFF);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(17);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(56));
        btn.setPadding(dp(8), dp(10), dp(8), dp(10));
    }

    private Button conditionButton(String[] labels, java.util.function.IntConsumer onChange) {
        Button btn = new Button(this);
        btn.setBackground(box(0xFFFFFFFF, 0xFF000000, 2));
        btn.setTextColor(0xFF000000);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(15);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(48));
        btn.setPadding(dp(6), dp(8), dp(6), dp(8));
        final int[] idx = {0};
        btn.setText(labels[0] + "  ▽");
        btn.setOnClickListener(v -> {
            idx[0] = (idx[0] + 1) % labels.length;
            btn.setText(labels[idx[0]] + "  ▽");
            onChange.accept(idx[0]);
        });
        return btn;
    }

    private ArrayAdapter<String> einkAdapter() {
        return new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int pos, View convert, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextColor(0xFF000000);
                tv.setTextSize(16);
                tv.setBackgroundColor(0xFFFFFFFF);
                tv.setPadding(dp(12), dp(10), dp(12), dp(10));
                return tv;
            }
        };
    }

    private void styleList(ListView lv) {
        lv.setBackground(box(0xFFFFFFFF, 0xFF000000, 2));
        lv.setDivider(new android.graphics.drawable.ColorDrawable(0xFF000000));
        lv.setDividerHeight(dp(1));
        lv.setPadding(dp(2), dp(2), dp(2), dp(2));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        loadCategories();
        topScreen = buildTopScreen();
        importScreen = buildImportScreen();
        libraryScreen = buildLibraryScreen();
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setBackgroundColor(0xFFFFFFFF);
        screenContainer = new android.widget.FrameLayout(this);
        frame.addView(screenContainer, new android.widget.FrameLayout.LayoutParams(-1, -1));
        frame.addView(buildBottomMenu(), bottomMenuParams());
        setContentView(frame);
        showScreen(topScreen);
        refreshList();
    }

    private void showScreen(View v) {
        currentScreen = v;
        screenContainer.removeAllViews();
        screenContainer.addView(v, new android.widget.FrameLayout.LayoutParams(-1, -1));
        if (bottomBtns != null) {
            View[] screens = {topScreen, importScreen, libraryScreen};
            for (int i = 0; i < 3; i++) {
                boolean sel = screens[i] == v;
                bottomBtns[i].setBackgroundColor(sel ? 0xFFFFFFFF : 0xFF000000);
                bottomBtns[i].setTextColor(sel ? 0xFF000000 : 0xFFFFFFFF);
            }
        }
        if (v == libraryScreen) refreshList();
    }

    private android.widget.FrameLayout.LayoutParams bottomMenuParams() {
        android.widget.FrameLayout.LayoutParams p =
            new android.widget.FrameLayout.LayoutParams(-1, dp(64));
        p.gravity = android.view.Gravity.BOTTOM;
        return p;
    }

    private View buildBottomMenu() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF000000);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] labels = {"トップ", "小説取り込み", "書庫"};
        bottomBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            Button btn = new Button(this);
            btn.setText(labels[i]);
            btn.setTextSize(17);
            btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            btn.setAllCaps(false);
            final int idx = i;
            btn.setOnClickListener(v -> showScreen(
                idx == 0 ? topScreen : idx == 1 ? importScreen : libraryScreen));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -1, 1);
            lp2.leftMargin = dp(2); lp2.rightMargin = dp(2);
            bar.addView(btn, lp2);
            bottomBtns[i] = btn;
        }
        return bar;
    }

    @Override public void onBackPressed() {
        if (currentScreen != topScreen) showScreen(topScreen);
        else super.onBackPressed();
    }

    private LinearLayout screenRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16); root.setPadding(pad, pad, pad, dp(84));
        root.setBackgroundColor(0xFFFFFFFF);
        return root;
    }

    private Button menuButton(String text, String sub) {
        Button btn = new Button(this);
        btn.setText(text + "\n" + sub);
        btn.setBackground(box(0xFF000000, 0xFF000000, 2));
        btn.setTextColor(0xFFFFFFFF);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(22);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(110));
        btn.setPadding(dp(12), dp(16), dp(12), dp(16));
        LinearLayout.LayoutParams mp = lp(12, 12);
        mp.leftMargin = dp(40); mp.rightMargin = dp(40);
        btn.setLayoutParams(mp);
        return btn;
    }

    private Button backButton() {
        Button btn = new Button(this);
        btn.setText("← トップへ戻る");
        btn.setBackground(box(0xFFFFFFFF, 0xFF000000, 2));
        btn.setTextColor(0xFF000000);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(16);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(52));
        btn.setLayoutParams(lp(0, 8));
        btn.setOnClickListener(v -> showScreen(topScreen));
        return btn;
    }

    private View buildTopScreen() {
        LinearLayout root = screenRoot();
        android.widget.ImageView icon = new android.widget.ImageView(this);
        int iconId = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
        if (iconId != 0) icon.setImageResource(iconId);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(180), dp(180));
        ip.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        ip.topMargin = dp(24); ip.bottomMargin = dp(8);
        root.addView(icon, ip);

        TextView title = new TextView(this);
        title.setText("黒猫小説リーダー");
        title.setTextSize(30); title.setTextColor(0xFF000000);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setGravity(android.view.Gravity.CENTER);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("なろう／カクヨムの小説を、縦書きEPUBで読もう");
        desc.setTextSize(15); desc.setTextColor(0xFF222222);
        desc.setGravity(android.view.Gravity.CENTER);
        desc.setLayoutParams(lp(4, 16));
        root.addView(desc);

        Button importBtn = menuButton("小説取り込み", "検索してダウンロード");
        importBtn.setOnClickListener(v -> showScreen(importScreen));
        root.addView(importBtn);

        Button libraryBtn = menuButton("書庫", "保存済みEPUBを読む");
        libraryBtn.setOnClickListener(v -> showScreen(libraryScreen));
        root.addView(libraryBtn);

        TextView ver = new TextView(this);
        try {
            ver.setText("バージョン " + getPackageManager()
                .getPackageInfo(getPackageName(), 0).versionName);
        } catch (Exception e) { ver.setText(""); }
        ver.setTextSize(14);
        ver.setTextColor(0xFF000000);
        ver.setGravity(android.view.Gravity.CENTER);
        ver.setPadding(0, dp(18), 0, 0);
        root.addView(ver);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFFFFFFF);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        return scroll;
    }

    private View buildLibraryScreen() {
        LinearLayout root = screenRoot();
        root.addView(section("書庫（タップで開く／長押しでカテゴリ移動）"));
        android.widget.HorizontalScrollView catScroll = new android.widget.HorizontalScrollView(this);
        categoryBar = new LinearLayout(this);
        categoryBar.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(categoryBar);
        catScroll.setLayoutParams(lp(0, 8));
        root.addView(catScroll);
        listView = new ListView(this);
        adapter = einkAdapter();
        listView.setAdapter(adapter);
        styleList(listView);
        listView.setOnItemClickListener((p, v, pos, id) -> { if (pos < books.size()) openBook(books.get(pos)); });
        listView.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < books.size()) showMoveDialog(books.get(pos));
            return true;
        });
        root.addView(listView, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    private View buildImportScreen() {
        LinearLayout root = screenRoot();

        root.addView(section("① 作品をさがす"));
        root.addView(label("検索キーワード"));
        searchInput = new EditText(this);
        searchInput.setHint("例：無能探索者");
        styleInput(searchInput);
        root.addView(searchInput);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setLayoutParams(lp(6, 4));
        Button narouBtn = new Button(this);
        narouBtn.setText("なろう検索");
        styleButton(narouBtn);
        narouBtn.setOnClickListener(v -> startSearch(true));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
        np.rightMargin = dp(6);
        searchRow.addView(narouBtn, np);
        Button kakuBtn = new Button(this);
        kakuBtn.setText("カクヨム検索");
        styleButton(kakuBtn);
        kakuBtn.setOnClickListener(v -> startSearch(false));
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, -2, 1);
        kp.leftMargin = dp(6);
        searchRow.addView(kakuBtn, kp);
        root.addView(searchRow);

        root.addView(label("検索条件（タップで切替）"));
        LinearLayout condRow = new LinearLayout(this);
        condRow.setOrientation(LinearLayout.HORIZONTAL);
        condRow.setLayoutParams(lp(0, 4));
        Button orderBtn = conditionButton(ORDER_LABELS, i -> orderIdx = i);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(0, -2, 1);
        op.rightMargin = dp(6);
        condRow.addView(orderBtn, op);
        Button statusBtn = conditionButton(STATUS_LABELS, i -> statusIdx = i);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1);
        sp.leftMargin = dp(6);
        condRow.addView(statusBtn, sp);
        root.addView(condRow);
        Button genreBtn = conditionButton(GENRE_LABELS, i -> genreIdx = i);
        genreBtn.setLayoutParams(lp(0, 4));
        root.addView(genreBtn);

        root.addView(label("検索結果（タップで作品URLに入ります）"));
        resultView = new ListView(this);
        resultAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int pos, View convert, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextColor(0xFF000000);
                tv.setTextSize(16);
                tv.setBackgroundColor(pos == selectedResult ? 0xFFBBBBBB : 0xFFFFFFFF);
                tv.setTypeface(null, pos == selectedResult
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                tv.setPadding(dp(12), dp(10), dp(12), dp(10));
                return tv;
            }
        };
        resultView.setAdapter(resultAdapter);
        styleList(resultView);
        resultView.setOnItemClickListener((p, v, pos, id) -> {
            selectedResult = pos;
            resultAdapter.notifyDataSetChanged();
            urlInput.setText(resultUrls.get(pos));
            if (importScroll != null)
                importScroll.post(() -> importScroll.smoothScrollBy(0, dp(260)));
            setStatus("選択: " + resultTitles.get(pos) + "\n「ダウンロードしてEPUB保存」を押してください（全話取得します）");
        });
        resultView.setOnTouchListener((v, ev) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });
        root.addView(resultView, new LinearLayout.LayoutParams(-1, dp(200)));

        root.addView(section("② ダウンロード"));
        root.addView(label("作品URL"));
        urlInput = new EditText(this);
        urlInput.setHint("https://ncode.syosetu.com/…");
        styleInput(urlInput);
        root.addView(urlInput);

        Button dl = new Button(this);
        dl.setText("ダウンロードしてEPUB保存");
        styleButton(dl);
        dl.setTextSize(18);
        dl.setLayoutParams(lp(8, 4));
        dl.setOnClickListener(v -> startDownload());
        root.addView(dl);

        readBtn = new Button(this);
        readBtn.setText("ダウンロードした本を読む");
        styleButton(readBtn);
        readBtn.setTextSize(18);
        readBtn.setLayoutParams(lp(4, 4));
        readBtn.setEnabled(false);
        readBtn.setAlpha(0.35f);
        readBtn.setOnClickListener(v -> { if (lastDownloaded != null) openBook(lastDownloaded); });
        root.addView(readBtn);

        status = new TextView(this);
        status.setText("待機中");
        status.setTextSize(15); status.setTextColor(0xFF000000);
        status.setBackground(box(0xFFEEEEEE, 0xFF000000, 1));
        status.setPadding(dp(10), dp(8), dp(10), dp(8));
        status.setLayoutParams(lp(6, 4));
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFFFFFFF);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        importScroll = scroll;
        return scroll;
    }

    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density); }

    private File bookDir() {
        File d = new File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "NovelReader");
        if (!d.exists()) d.mkdirs();
        return d;
    }


    // ---- カテゴリ（新着／既読ほか、追加・名前変更・削除・移動） ----
    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("novelreader", MODE_PRIVATE);
    }

    private void loadCategories() {
        categories.clear();
        try {
            org.json.JSONArray arr = new org.json.JSONArray(
                prefs().getString("categories", "[\"新着\",\"既読\"]"));
            for (int i = 0; i < arr.length(); i++) categories.add(arr.getString(i));
        } catch (Exception ignored) {}
        if (categories.isEmpty()) { categories.add("新着"); categories.add("既読"); }
        if (!categories.contains(selectedCategory)) selectedCategory = categories.get(0);
    }

    private void saveCategories() {
        try {
            prefs().edit().putString("categories",
                new org.json.JSONArray(categories).toString()).apply();
        } catch (Exception ignored) {}
    }

    private org.json.JSONObject loadAssignments() {
        try { return new org.json.JSONObject(prefs().getString("assignments", "{}")); }
        catch (Exception e) { return new org.json.JSONObject(); }
    }

    private String categoryOf(File f) {
        String c = loadAssignments().optString(f.getName(), "");
        return categories.contains(c) ? c : categories.get(0);
    }

    private void setCategory(File f, String cat) {
        try {
            org.json.JSONObject o = loadAssignments();
            o.put(f.getName(), cat);
            prefs().edit().putString("assignments", o.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void rebuildCategoryBar(java.util.Map<String, Integer> counts) {
        if (categoryBar == null) return;
        categoryBar.removeAllViews();
        for (String cat : categories) {
            Button chip = new Button(this);
            int n = counts == null ? 0 : counts.getOrDefault(cat, 0);
            chip.setText(cat + "（" + n + "）");
            boolean sel = cat.equals(selectedCategory);
            chip.setBackground(box(sel ? 0xFF000000 : 0xFFFFFFFF, 0xFF000000, 2));
            chip.setTextColor(sel ? 0xFFFFFFFF : 0xFF000000);
            chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            chip.setTextSize(16);
            chip.setAllCaps(false);
            chip.setMinHeight(dp(52));
            chip.setPadding(dp(16), dp(8), dp(16), dp(8));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
            cp.rightMargin = dp(8);
            chip.setLayoutParams(cp);
            chip.setOnClickListener(v -> { selectedCategory = cat; refreshList(); });
            chip.setOnLongClickListener(v -> { showCategoryMenu(cat); return true; });
            categoryBar.addView(chip);
        }
        Button add = new Button(this);
        add.setText("＋ カテゴリ追加");
        add.setBackground(box(0xFFFFFFFF, 0xFF000000, 2));
        add.setTextColor(0xFF000000);
        add.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        add.setTextSize(16);
        add.setAllCaps(false);
        add.setMinHeight(dp(52));
        add.setPadding(dp(16), dp(8), dp(16), dp(8));
        add.setOnClickListener(v -> showCategoryEditDialog(null));
        categoryBar.addView(add);
    }

    private void showCategoryMenu(String cat) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリ「" + cat + "」")
            .setItems(new String[]{"名前を変更", "削除"}, (d, which) -> {
                if (which == 0) showCategoryEditDialog(cat);
                else deleteCategory(cat);
            }).show();
    }

    private void showCategoryEditDialog(String existing) {
        EditText input = new EditText(this);
        input.setHint("カテゴリ名");
        if (existing != null) input.setText(existing);
        styleInput(input);
        new android.app.AlertDialog.Builder(this)
            .setTitle(existing == null ? "カテゴリ追加" : "カテゴリ名を変更")
            .setView(input)
            .setPositiveButton("保存", (d, w) -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) return;
                if (existing == null) {
                    if (!categories.contains(name)) categories.add(name);
                    selectedCategory = name;
                } else if (!name.equals(existing) && !categories.contains(name)) {
                    categories.set(categories.indexOf(existing), name);
                    try {
                        org.json.JSONObject o = loadAssignments();
                        java.util.Iterator<String> keys = o.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            if (existing.equals(o.optString(k))) o.put(k, name);
                        }
                        prefs().edit().putString("assignments", o.toString()).apply();
                    } catch (Exception ignored) {}
                    if (selectedCategory.equals(existing)) selectedCategory = name;
                }
                saveCategories();
                refreshList();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    private void deleteCategory(String cat) {
        if (categories.size() <= 1) {
            Toast.makeText(this, "カテゴリは1つ以上必要です", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリ「" + cat + "」を削除しますか？")
            .setMessage("中の小説は「" + categories.get(categories.get(0).equals(cat) ? 1 : 0) + "」へ移動します。")
            .setPositiveButton("削除", (d, w) -> {
                categories.remove(cat);
                try {
                    org.json.JSONObject o = loadAssignments();
                    java.util.Iterator<String> keys = o.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        if (cat.equals(o.optString(k))) o.put(k, categories.get(0));
                    }
                    prefs().edit().putString("assignments", o.toString()).apply();
                } catch (Exception ignored) {}
                if (selectedCategory.equals(cat)) selectedCategory = categories.get(0);
                saveCategories();
                refreshList();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    private void showMoveDialog(File f) {
        String[] items = categories.toArray(new String[0]);
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリへ移動")
            .setItems(items, (d, which) -> {
                setCategory(f, items[which]);
                Toast.makeText(this, "「" + items[which] + "」へ移動しました", Toast.LENGTH_SHORT).show();
                refreshList();
            }).show();
    }

    private void refreshList() {
        new Thread(() -> {
            File[] fs = bookDir().listFiles((d, n) -> n.toLowerCase().endsWith(".epub"));
            List<File> found = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            java.util.Map<String, Integer> counts = new java.util.HashMap<>();
            if (fs != null) {
                java.util.Arrays.sort(fs, (a, c) -> Long.compare(c.lastModified(), a.lastModified()));
                for (File f : fs) {
                    String cat = categoryOf(f);
                    counts.put(cat, counts.getOrDefault(cat, 0) + 1);
                    if (cat.equals(selectedCategory)) { found.add(f); labels.add(bookLabel(f)); }
                }
            }
            runOnUiThread(() -> {
                books.clear(); books.addAll(found);
                adapter.clear();
                for (String l : labels) adapter.add(l);
                if (labels.isEmpty()) adapter.add("このカテゴリにはまだ小説がありません");
                adapter.notifyDataSetChanged();
                rebuildCategoryBar(counts);
            });
        }).start();
    }

    /** 書庫の1行表示: タイトル + 属性（作者・サイト・話数・推定ページ数・サイズ・保存日） */
    private String bookLabel(File f) {
        String title = f.getName().replaceAll("(?i)\\.epub$", "");
        String author = "", site = "";
        long episodes = 0, chars = 0;
        File meta = new File(f.getParentFile(), f.getName() + ".json");
        try {
            if (meta.exists()) {
                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                org.json.JSONObject o = new org.json.JSONObject(json);
                author = o.optString("author", "");
                site = o.optString("site", "");
                episodes = o.optLong("episodes", 0);
                chars = o.optLong("chars", 0);
            }
        } catch (Exception ignored) {}
        if (episodes == 0) {
            // 既存EPUBは中身から話数・文字数を数える
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(f)) {
                java.util.Enumeration<? extends ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    if (e.getName().matches("OEBPS/ep\\d+\\.xhtml")) {
                        episodes++;
                        try (InputStream in = z.getInputStream(e)) {
                            String x = new String(readAll(in), StandardCharsets.UTF_8);
                            chars += stripTags(x).replaceAll("\\s", "").length();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        StringBuilder sb = new StringBuilder(title);
        StringBuilder attr = new StringBuilder();
        if (!author.isEmpty()) attr.append(author).append(" ・ ");
        if (!site.isEmpty()) attr.append(site).append(" ・ ");
        if (episodes > 0) attr.append("全").append(episodes).append("話 ・ ");
        if (chars > 0) attr.append("約").append(String.format("%,d", Math.max(1, chars / 400))).append("ページ ・ ");
        attr.append(String.format("%.1fMB", f.length() / 1048576.0)).append(" ・ ");
        attr.append(new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.JAPAN)
            .format(new java.util.Date(f.lastModified()))).append("保存");
        sb.append("\n").append(attr);
        return sb.toString();
    }

    private byte[] readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    /** 保存したEPUBを読み直して、中身が揃っているか検証する */
    private String verifyEpub(File epub, int expectedEpisodes) {
        try {
            if (!epub.exists() || epub.length() == 0) return "検証NG: ファイルがありません";
            java.util.zip.ZipFile zip = new java.util.zip.ZipFile(epub);
            boolean mimetype = zip.getEntry("mimetype") != null;
            boolean container = zip.getEntry("META-INF/container.xml") != null;
            boolean opf = zip.getEntry("OEBPS/content.opf") != null;
            boolean titlepage = zip.getEntry("OEBPS/titlepage.xhtml") != null;
            int eps = 0;
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.matches("OEBPS/ep\\d+\\.xhtml")) eps++;
            }
            boolean verOk = false;
            try {
                String cur = "（v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName + "）";
                java.util.zip.ZipEntry tp = zip.getEntry("OEBPS/titlepage.xhtml");
                if (tp != null) {
                    java.io.InputStream in = zip.getInputStream(tp);
                    byte[] buf = new byte[65536];
                    int n = in.read(buf);
                    in.close();
                    String text = n > 0 ? new String(buf, 0, n, "UTF-8") : "";
                    verOk = text.contains(cur);
                }
            } catch (Exception ignored) {}
            zip.close();
            boolean meta = new File(epub.getAbsolutePath() + ".json").exists();
            String size = String.format(java.util.Locale.JAPAN, "%.1fMB", epub.length() / 1048576.0);
            if (mimetype && container && opf && titlepage && eps == expectedEpisodes && meta && verOk)
                return "検証OK: EPUB登録確認済み（" + eps + "話・" + size + "）";
            return "検証NG: mimetype=" + mimetype + " container=" + container
                + " opf=" + opf + " 書名ページ=" + titlepage
                + " 話数=" + eps + "/" + expectedEpisodes + " 属性=" + meta
                + " バージョン一致=" + verOk;
        } catch (Exception e) {
            return "検証NG: 読み直しに失敗（" + e.getMessage() + "）";
        }
    }

    private void writeMeta(Novel novel, File epub) {
        try {
            long chars = 0;
            for (Episode ep : novel.episodes) chars += ep.chars;
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("title", novel.title);
            o.put("author", novel.author);
            o.put("site", novel.site);
            o.put("url", novel.sourceUrl);
            o.put("episodes", novel.episodes.size());
            o.put("chars", chars);
            o.put("savedAt", System.currentTimeMillis());
            File meta = new File(epub.getParentFile(), epub.getName() + ".json");
            try (FileOutputStream fos = new FileOutputStream(meta)) {
                fos.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private void openBook(File f) {
        try {
            Uri uri = new Uri.Builder().scheme("content").authority(getPackageName()+".provider").appendPath(f.getName()).build();
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/epub+zip");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            // NeoReaderがあれば直接起動（選択画面を出さない）
            android.content.pm.PackageManager pm = getPackageManager();
            for (android.content.pm.ResolveInfo ri :
                    pm.queryIntentActivities(i, android.content.pm.PackageManager.MATCH_ALL)) {
                String pkg = ri.activityInfo.packageName;
                String label = String.valueOf(ri.loadLabel(pm));
                if (pkg.contains("onyx") || label.toLowerCase().contains("neo")) {
                    i.setComponent(new android.content.ComponentName(pkg, ri.activityInfo.name));
                    startActivity(i);
                    return;
                }
            }
            startActivity(Intent.createChooser(i, "EPUBを開く"));
        } catch (Exception e) {
            Toast.makeText(this, "開けません: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }

    private void startDownload() {
        if (running) { Toast.makeText(this, "ダウンロード中です", Toast.LENGTH_SHORT).show(); return; }
        String url = urlInput.getText().toString().trim();
        if (url.isEmpty()) { Toast.makeText(this, "URLを入力してください", Toast.LENGTH_SHORT).show(); return; }
        final int maxEp = 0; // 常に全話取得
        running = true;
        // ダウンロード中は画面を消さず、BOOXのフリーズ対象になりにくくする
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "NovelReader:download");
            wakeLock.acquire(60 * 60 * 1000L);
        } catch (Exception ignored) {}
        new Thread(() -> {
            try {
                Novel novel = downloadNovel(url, maxEp);
                // NeoReaderが同じパスのEPUBをキャッシュするため、保存ごとに新しいファイル名にする
                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.JAPAN)
                    .format(new java.util.Date());
                String base = sanitize(novel.title);
                File out = new File(bookDir(), base + "_" + stamp + ".epub");
                File[] olds = bookDir().listFiles((d, n) ->
                    n.equals(base + ".epub") || (n.startsWith(base + "_") && n.endsWith(".epub")));
                boolean existed = olds != null && olds.length > 0;
                String oldCategory = null;
                if (existed) {
                    String c = loadAssignments().optString(olds[0].getName(), "");
                    if (categories.contains(c)) oldCategory = c;
                }
                File tmpOut = new File(bookDir(), base + ".epub.tmp");
                writeEpub(novel, tmpOut);
                if (!tmpOut.renameTo(out))
                    throw new Exception("EPUBの保存に失敗しました");
                if (olds != null) for (File f : olds) {
                    f.delete();
                    new File(f.getAbsolutePath() + ".json").delete();
                }
                if (oldCategory != null) setCategory(out, oldCategory);
                writeMeta(novel, out);
                String verify = verifyEpub(out, novel.episodes.size());
                lastDownloaded = out;
                setStatus("完了: " + novel.title + "（" + novel.episodes.size() + "話）"
                    + (existed ? "\n同じタイトルがあったので上書き保存しました" : "")
                    + "\n" + verify
                    + "\n「ダウンロードした本を読む」か書庫から開けます");
                runOnUiThread(() -> {
                    refreshList();
                    if (importScroll != null)
                        importScroll.post(() -> importScroll.smoothScrollBy(0, dp(220)));
                    readBtn.setEnabled(true);
                    readBtn.setAlpha(1f);
                    readBtn.setText("読む：" + novel.title);
                });
            } catch (OutOfMemoryError e) {
                setStatus("失敗: メモリ不足です。話数が多い作品で起きることがあります。もう一度お試しください");
            } catch (Exception e) {
                setStatus("失敗: " + e.getMessage());
            } finally {
                running = false;
                runOnUiThread(() -> getWindow().clearFlags(
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
                try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
                catch (Exception ignored) {}
                if (tmpDir != null) {
                    File[] fs = tmpDir.listFiles();
                    if (fs != null) for (File f : fs) f.delete();
                }
            }
        }).start();
    }

    private void startSearch(boolean narou) {
        String kw = searchInput.getText().toString().trim();
        if (kw.isEmpty()) { Toast.makeText(this, "キーワードを入力してください", Toast.LENGTH_SHORT).show(); return; }
        setStatus((narou ? "なろう" : "カクヨム") + "で検索中…");
        new Thread(() -> {
            try {
                List<String[]> results = narou ? searchNarou(kw) : searchKakuyomu(kw);
                runOnUiThread(() -> {
                    resultUrls.clear(); resultTitles.clear(); resultAdapter.clear(); selectedResult = -1;
                    for (String[] r : results) {
                        resultTitles.add(r[0]); resultUrls.add(r[1]);
                        resultAdapter.add(r[0]);
                    }
                    resultAdapter.notifyDataSetChanged();
                    setStatus(results.isEmpty() ? "見つかりませんでした" :
                        results.size() + "件見つかりました。作品をタップしてください");
                });
            } catch (Exception e) {
                setStatus("検索失敗: " + e.getMessage());
            }
        }).start();
    }

    /** なろう公式APIで検索（評価順、上位20件）。戻り値: [表示名, 作品URL] のリスト */
    private List<String[]> searchNarou(String kw) throws Exception {
        String q = java.net.URLEncoder.encode(kw, "UTF-8");
        StringBuilder u = new StringBuilder("https://api.syosetu.com/novelapi/api/?out=json&lim=20&of=t-n-w-ga&word=").append(q);
        if (!ORDER_NAROU[orderIdx].isEmpty()) u.append("&order=").append(ORDER_NAROU[orderIdx]);
        if (!GENRE_NAROU[genreIdx].isEmpty()) u.append("&").append(GENRE_NAROU[genreIdx]);
        if (!STATUS_NAROU[statusIdx].isEmpty()) u.append("&type=").append(STATUS_NAROU[statusIdx]);
        String json = fetch(u.toString());
        List<String[]> out = new ArrayList<>();
        org.json.JSONArray arr = new org.json.JSONArray(json);
        for (int i = 1; i < arr.length(); i++) { // 先頭は件数情報
            org.json.JSONObject o = arr.getJSONObject(i);
            String t = o.optString("title", "無題");
            String ncode = o.optString("ncode", "").toLowerCase();
            String w = o.optString("writer", "");
            int all = o.optInt("general_all_no", 0);
            if (ncode.isEmpty()) continue;
            out.add(new String[]{t + "\n" + w + "（全" + all + "話）",
                "https://ncode.syosetu.com/" + ncode + "/"});
        }
        return out;
    }

    /** カクヨム検索ページを解析（公式APIなし）。戻り値: [表示名, 作品URL] のリスト */
    private List<String[]> searchKakuyomu(String kw) throws Exception {
        String q = java.net.URLEncoder.encode(kw, "UTF-8");
        StringBuilder u = new StringBuilder("https://kakuyomu.jp/search?q=").append(q);
        if (!ORDER_KAKU[orderIdx].isEmpty()) u.append("&order=").append(ORDER_KAKU[orderIdx]);
        if (!GENRE_KAKU[genreIdx].isEmpty()) u.append("&genre_name=").append(GENRE_KAKU[genreIdx]);
        if (!STATUS_KAKU[statusIdx].isEmpty()) u.append("&serial_status=").append(STATUS_KAKU[statusIdx]);
        String page = fetch(u.toString());
        List<String[]> out = new ArrayList<>();
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        Matcher m = Pattern.compile(
            "href=\"/works/(\\d+)\" class=\"[^\"]*hoverblue[^\"]*\">([^<]+)</a>").matcher(page);
        while (m.find() && out.size() < 20) {
            String id = m.group(1);
            String t = unescape(m.group(2)).trim();
            if (t.isEmpty() || !seen.add(id)) continue;
            out.add(new String[]{t, "https://kakuyomu.jp/works/" + id});
        }
        return out;
    }

    private String unescape(String s) {
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ");
    }

    static class Episode { String title; String html; File tmp; long chars; }
    static class Novel { String title = "無題"; String author = ""; String site = ""; String sourceUrl = ""; List<Episode> episodes = new ArrayList<>(); }

    private File tmpDir;
    private void offload(Episode ep) throws Exception {
        ep.chars = stripTags(ep.html).replaceAll("\\s", "").length();
        if (tmpDir == null) {
            tmpDir = new File(getCacheDir(), "episodes");
            tmpDir.mkdirs();
        }
        File f = File.createTempFile("episode", ".html", tmpDir);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(ep.html.getBytes(StandardCharsets.UTF_8));
        }
        f.deleteOnExit();
        ep.tmp = f;
        ep.html = null;
    }

    private Novel downloadNovel(String url, int maxEp) throws Exception {
        if (url.contains("syosetu.com")) return downloadNarou(url, maxEp);
        if (url.contains("kakuyomu.jp")) return downloadKakuyomu(url, maxEp);
        throw new Exception("なろう／カクヨムのURLを入力してください");
    }

    private Novel downloadNarou(String url, int maxEp) throws Exception {
        Matcher m = Pattern.compile("syosetu\\.com/(n[0-9a-z]+)", Pattern.CASE_INSENSITIVE).matcher(url);
        if (!m.find()) throw new Exception("なろうの作品URLが読み取れません");
        String ncode = m.group(1).toLowerCase();
        String host = url.contains("novel18") ? "https://novel18.syosetu.com" : "https://ncode.syosetu.com";
        setStatus("目次を取得中…");
        String index = fetch(host + "/" + ncode + "/");
        Novel novel = new Novel();
        novel.site = "なろう";
        novel.sourceUrl = host + "/" + ncode + "/";
        novel.title = firstGroup(index, "<title>([^<]+)</title>", "無題").trim();
        novel.author = stripTags(firstGroup(index, "作者：<a[^>]*>([^<]+)</a>", "")).trim();
        if (novel.author.isEmpty())
            novel.author = stripTags(firstGroup(index, "href=\"/mypage/\\d+/\"[^>]*>([^<]+)</a>", "")).trim();
        LinkedHashSet<String> links = new LinkedHashSet<>();
        // 目次は100話ごとにページ分割されるので、全ページをたどる
        for (int pg = 1; pg <= 200; pg++) {
            String toc;
            if (pg == 1) { toc = index; }
            else {
                try { toc = fetch(host + "/" + ncode + "/?p=" + pg); }
                catch (Exception e) { break; } // 最終ページの次は404になる
            }
            int before = links.size();
            Matcher lm = Pattern.compile("href=\"/" + ncode + "/(\\d+)/\"").matcher(toc);
            while (lm.find()) links.add(lm.group(1));
            if (links.size() == before) break;
            setStatus("目次を取得中… " + links.size() + "話");
        }
        if (links.isEmpty()) {
            // short story: body on index page
            Episode ep = new Episode(); ep.title = novel.title;
            ep.html = extractNarouBody(index);
            offload(ep);
            novel.episodes.add(ep);
            return novel;
        }
        List<String> nums = new ArrayList<>(links);
        nums.sort((a, b) -> Integer.compare(Integer.parseInt(a), Integer.parseInt(b)));
        if (maxEp > 0 && nums.size() > maxEp) nums = nums.subList(0, maxEp);
        int i = 0;
        for (String num : nums) {
            i++;
            setStatus("取得中 " + i + " / " + nums.size() + " 話");
            String page = fetch(host + "/" + ncode + "/" + num + "/");
            Episode ep = new Episode();
            ep.title = stripTags(firstGroup(page, "p-novel__title[^>]*>(.*?)</", "第" + num + "話")).trim();
            if (ep.title.isEmpty()) ep.title = "第" + num + "話";
            ep.html = extractNarouBody(page);
            offload(ep);
            novel.episodes.add(ep);
            Thread.sleep(300);
        }
        return novel;
    }

    private String extractNarouBody(String page) {
        String body = firstGroup(page, "(?s)p-novel__text[^>]*>(.*?)</div>", null);
        if (body == null) body = firstGroup(page, "(?s)p-novel__body[^>]*>(.*?)</div>", "");
        return cleanHtml(body);
    }

    private Novel downloadKakuyomu(String url, int maxEp) throws Exception {
        Matcher m = Pattern.compile("kakuyomu\\.jp/works/(\\d+)").matcher(url);
        if (!m.find()) throw new Exception("カクヨムの作品URLが読み取れません");
        String workId = m.group(1);
        setStatus("目次を取得中…");
        String index = fetch("https://kakuyomu.jp/works/" + workId);
        Novel novel = new Novel();
        novel.site = "カクヨム";
        novel.sourceUrl = "https://kakuyomu.jp/works/" + workId;
        String authorId = firstGroup(index, "\"author\":\\{\"__ref\":\"UserAccount:(\\d+)\"", "");
        if (!authorId.isEmpty()) {
            String name = firstGroup(index,
                "\"UserAccount:" + authorId + "\":\\{[^}]*\"name\":\"([^\"]+)\"", "");
            try {
                novel.author = new org.json.JSONObject("{\"n\":\"" + name + "\"}").optString("n", name);
            } catch (Exception e) { novel.author = name; }
        }
        String og = firstGroup(index, "property=\"og:title\" content=\"([^\"]+)\"", "無題");
        novel.title = og.replaceAll("\\s*-\\s*カクヨム$", "").replaceAll("（[^）]*）$", "").trim();
        LinkedHashSet<String> links = new LinkedHashSet<>();
        Matcher em = Pattern.compile("\"Episode:(\\d+)\":\\{\"__typename\":\"Episode\"").matcher(index);
        while (em.find()) links.add(em.group(1));
        if (links.isEmpty()) {
            Matcher lm = Pattern.compile("href=\"/works/" + workId + "/episodes/(\\d+)\"").matcher(index);
            while (lm.find()) links.add(lm.group(1));
        }
        if (links.isEmpty()) throw new Exception("エピソードが見つかりません");
        List<String> ids = new ArrayList<>(links);
        if (maxEp > 0 && ids.size() > maxEp) ids = ids.subList(0, maxEp);
        int i = 0;
        for (String id : ids) {
            i++;
            setStatus("取得中 " + i + " / " + ids.size() + " 話");
            String page = fetch("https://kakuyomu.jp/works/" + workId + "/episodes/" + id);
            Episode ep = new Episode();
            ep.title = stripTags(firstGroup(page, "widget-episodeTitle[^>]*>(.*?)</", "第" + i + "話")).trim();
            if (ep.title.isEmpty()) ep.title = "第" + i + "話";
            String body = firstGroup(page, "(?s)widget-episodeBody[^>]*>(.*?)</div>\\s*</div>", "");
            ep.html = cleanHtml(body);
            offload(ep);
            novel.episodes.add(ep);
            Thread.sleep(300);
        }
        return novel;
    }

    private String fetch(String url) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) NovelReader/0.1");
                c.setConnectTimeout(15000); c.setReadTimeout(30000);
                int code = c.getResponseCode();
                if (code >= 400) throw new Exception("HTTP " + code + " " + url);
                try (InputStream in = c.getInputStream();
                     BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder(); String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                    return sb.toString();
                }
            } catch (Exception e) {
                last = e;
                if (attempt < 3) { setStatus("再試行 " + attempt + "/3 …"); Thread.sleep(1500L * attempt); }
            }
        }
        throw last;
    }

    private String firstGroup(String s, String regex, String def) {
        Matcher m = Pattern.compile(regex, Pattern.DOTALL).matcher(s);
        return m.find() ? m.group(1) : def;
    }
    private String stripTags(String s) { return s == null ? "" : s.replaceAll("<[^>]+>", ""); }
    private String sanitize(String s) { return s.replaceAll("[\\\\/:*?\"<>|]", "_"); }

    private String cleanHtml(String html) {
        if (html == null) return "<p></p>";
        String h = html;
        h = h.replaceAll("(?is)<script.*?</script>", "");
        h = h.replaceAll("(?is)<style.*?</style>", "");
        h = h.replaceAll("<p[^>]*id=\"L\\d+\"[^>]*>", "<p>");
        h = h.replaceAll("<p[^>]*>", "<p>");
        h = h.replaceAll("<br[^>]*>", "<br/>");
        h = h.replaceAll("<ruby[^>]*>", "<ruby>").replaceAll("<rt[^>]*>", "<rt>").replaceAll("<rb[^>]*>", "<rb>");
        // strip other tags but keep p, br, ruby, rt, rb
        h = h.replaceAll("<(?!/?(p|br|ruby|rt|rb)\\b)[^>]+>", "");
        h = h.replace("&nbsp;", "　");
        // 全角空白は入れない。字下げはCSSのtext-indentで行う（会話文は字下げなし）
        h = h.replaceAll("<p>[\\s　]+", "<p>");
        h = h.replaceAll("<br/>[\\s　]+", "<br/>");
        h = h.replaceAll("<p>[\\s　]*</p>", "<p>　</p>");
        if (!h.contains("<p>") && !h.contains("<p ")) h = "<p>" + h + "</p>";
        h = h.replaceAll("<p>(?=[「『（【])",
            "<p style=\"text-indent:0;margin:0;padding:0;\">");
        h = h.replace("<p>", "<p style=\"text-indent:1em;margin:0;padding:0;\">");
        return fullwidthDigits(h);
    }

    /** 半角数字を全角に（縦書きで横倒しにならないように） */
    private String fullwidthDigits(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray())
            sb.append(c >= '0' && c <= '9' ? (char) ('０' + (c - '0')) : c);
        return sb.toString();
    }

    private String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void writeEpub(Novel novel, File out) throws Exception {
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            byte[] mime = "application/epub+zip".getBytes(StandardCharsets.US_ASCII);
            ZipEntry me = new ZipEntry("mimetype");
            me.setMethod(ZipEntry.STORED); me.setSize(mime.length);
            CRC32 crc = new CRC32(); crc.update(mime); me.setCrc(crc.getValue());
            z.putNextEntry(me); z.write(mime); z.closeEntry();

            put(z, "META-INF/container.xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\"><rootfiles><rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>");

            put(z, "OEBPS/style.css",
                "html,body{writing-mode:vertical-rl;-epub-writing-mode:vertical-rl;-webkit-writing-mode:vertical-rl;text-orientation:upright;}"
                + "html{padding:0;box-sizing:border-box;}"
                + "body{font-family:serif;line-height:1.65;margin:1em 0.5em;padding:0;}"
                + "p.blank{text-indent:0;}"
                + "h1{font-size:1.4em;margin:0.6em 0 0 1em;padding-top:0.6em;}"
                + "p{text-indent:0;margin:0;padding:0;}"
                + ".tocitem{margin:0 0 0 0.9em;text-indent:0;}"
                + "nav a{text-decoration:none;color:#000000;}"
                + ".titlepage{margin:2em 1em;}.booktitle{font-size:1.9em;line-height:1.6;margin:0 0 0 1.2em;}"
                + ".bookauthor{font-size:1.3em;text-indent:0;margin:0 0 0 1em;}"
                + ".bookmeta{font-size:0.95em;text-indent:0;color:#333333;margin:0 0 0 0.8em;}");

            StringBuilder manifest = new StringBuilder();
            StringBuilder spine = new StringBuilder();
            StringBuilder nav = new StringBuilder();
            for (int i = 0; i < novel.episodes.size(); i++) {
                Episode ep = novel.episodes.get(i);
                String name = "ep" + (i + 1) + ".xhtml";
                manifest.append("<item id=\"ep").append(i + 1).append("\" href=\"").append(name).append("\" media-type=\"application/xhtml+xml\"/>");
                spine.append("<itemref idref=\"ep").append(i + 1).append("\"/>");
                nav.append("<div class=\"tocitem\"><a href=\"").append(name).append("\">").append(esc(fullwidthDigits(ep.title))).append("</a></div>");
                put(z, "OEBPS/" + name,
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<html xmlns=\"http://www.w3.org/1999/xhtml\" xml:lang=\"ja\"><head><title>" + esc(ep.title) +
                    "</title><link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/></head><body><h1>" + esc(fullwidthDigits(ep.title)) + "</h1>"
                    + (ep.tmp != null ? new String(java.nio.file.Files.readAllBytes(ep.tmp.toPath()), StandardCharsets.UTF_8) : ep.html)
                    + "</body></html>");
            }
            String date = new java.text.SimpleDateFormat("yyyy年M月d日 HH:mm", java.util.Locale.JAPAN)
                .format(new java.util.Date());
            String appVer = "";
            try { appVer = "（v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName + "）"; }
            catch (Exception ignored) {}
            StringBuilder tp = new StringBuilder();
            tp.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
              .append("<html xmlns=\"http://www.w3.org/1999/xhtml\" xml:lang=\"ja\"><head><title>")
              .append(esc(novel.title))
              .append("</title><link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/></head><body>")
              .append("<div class=\"titlepage\">")
              .append("<h1 class=\"booktitle\">").append(esc(fullwidthDigits(novel.title))).append("</h1>");
            if (!novel.author.isEmpty())
                tp.append("<p class=\"bookauthor\">").append(esc(novel.author)).append("</p>");
            tp.append("<p class=\"bookmeta\">");
            if (!novel.site.isEmpty()) tp.append(esc(novel.site)).append("　");
            tp.append("全").append(fullwidthDigits(String.valueOf(novel.episodes.size()))).append("話</p>");
            if (!novel.sourceUrl.isEmpty())
                tp.append("<p class=\"bookmeta\">").append(esc(novel.sourceUrl)).append("</p>");
            tp.append("<p class=\"bookmeta\">").append(date).append("　黒猫小説リーダー").append(appVer).append("で保存</p>")
              .append("</div></body></html>");
            put(z, "OEBPS/titlepage.xhtml", tp.toString());

            put(z, "OEBPS/nav.xhtml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\" xml:lang=\"ja\"><head><title>目次</title><link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/></head><body><nav epub:type=\"toc\"><h1>目次</h1><ol>" + nav + "</ol></nav></body></html>");

            String opf = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<package xmlns=\"http://www.idpf.org/2007/opf\" unique-identifier=\"bookid\" version=\"3.0\" xml:lang=\"ja\" dir=\"rtl\" prefix=\"rendition: http://www.idpf.org/vocab/rendition/#\">" +
                "<metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">" +
                "<dc:identifier id=\"bookid\">urn:uuid:" + java.util.UUID.randomUUID() + "</dc:identifier>" +
                "<dc:title>" + esc(novel.title) + "</dc:title>" +
                (novel.author.isEmpty() ? "" : "<dc:creator>" + esc(novel.author) + "</dc:creator>") +
                "<dc:language>ja</dc:language>" +
                "<meta name=\"primary-writing-mode\" content=\"vertical-rl\"/>" +
                "<meta property=\"rendition:layout\">reflowable</meta>" +
                "<meta property=\"rendition:orientation\">portrait</meta>" +
                "<meta property=\"rendition:spread\">none</meta>" +
                "<meta property=\"dcterms:modified\">" +
                new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
                    .format(new java.util.Date()) + "</meta></metadata>" +
                "<manifest><item id=\"titlepage\" href=\"titlepage.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                "<item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>" +
                "<item id=\"css\" href=\"style.css\" media-type=\"text/css\"/>" + manifest + "</manifest>" +
                "<spine page-progression-direction=\"rtl\"><itemref idref=\"titlepage\"/><itemref idref=\"nav\"/>" + spine + "</spine>" +
                "<guide><reference type=\"title-page\" title=\"書名\" href=\"titlepage.xhtml\"/>" +
                "<reference type=\"toc\" title=\"目次\" href=\"nav.xhtml\"/>" +
                "<reference type=\"text\" title=\"本文\" href=\"ep1.xhtml\"/></guide></package>";
            put(z, "OEBPS/content.opf", opf);
        }
    }

    private void put(ZipOutputStream z, String name, String content) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(content.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
}
