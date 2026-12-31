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
    private TextView targetInfo;
    private EditText searchInput;
    private TextView status;
    private ListView listView;
    private ListView resultView;
    private WorkAdapter resultAdapter;
    private int selectedResult = -1;
    private final List<Work> resultWorks = new ArrayList<>();
    private File lastDownloaded;
    private Button readBtn;
    private ScrollView importScroll;
    private final List<String> resultUrls = new ArrayList<>();
    private final List<String> resultTitles = new ArrayList<>();
    private final List<File> books = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private volatile boolean running = false;
    private android.os.PowerManager.WakeLock wakeLock;
    private View topScreen, importScreen, libraryScreen, recommendScreen, historyScreen, settingsScreen, currentScreen, helpScreen;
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
    // ---- v4.0: おすすめ・履歴・AI ----
    private int recStatusIdx = 0;
    private int recSortIdx = 0; // v2.51: おすすめの並び順（0=おすすめ順 1=人気順）
    private TextView[] recSortBtns; // v2.51: 並び替えトグルのボタン（表示の追随用）
    private volatile boolean recRunning = false;
    private WorkAdapter recAdapter;
    private ListView recListView, histListView;
    /** v2.41: 読書一覧の再読み込み（reloadHistory）をまたいで保持するアンカー */
    private ListAnchor pendingHistAnchor;
    private TextView topStats;
    private Button topLibBtn, topHistBtn; // v2.5: 件数をサブラベルに出すトップのボタン
    private Button topLastBtn;
    private File topLastFile;
    private android.widget.ProgressBar dlProgress;
    private volatile boolean dlCancel = false;
    private Button cancelBtn;
    // ---- v2.5: ダウンロードキュー（1件ずつ順番に処理し、処理中も他の操作ができる） ----
    private final java.util.ArrayDeque<Work> dlQueue = new java.util.ArrayDeque<>();
    private Work dlCurrent = null; // 処理中の作品
    private Work dlTarget = null;  // 「選択中」のダウンロード対象（showDownloadTarget で控える）
    private TextView queueInfo = null; // ダウンロード欄のキュー状態表示
    private LinearLayout queueListBox = null; // v2.51: キューの中身の一覧
    private TextView queueCurrentRow = null;   // v2.51: 一覧の「処理中」行（プログレス表示用）
    private int dlProgCur = 0, dlProgTotal = 0; // 処理中作品の話数プログレス
    private final List<Work> recWorks = new ArrayList<>();
    private TextView recInfo, recProfileView, aiProfileView, recStatus;
    private LinearLayout tagBox;
    private EditText aiKeyInput;
    private EditText aiModelInput;
    private Button aiProviderBtn;
    private int aiProvider = 0;
    private static final String[] AI_PROVIDERS = {"Gemini", "OpenAI", "Claude"};
    private ScrollView recScroll;
    // ---- v4.3 さがす統合 ----
    private View findScreen;
    private ScrollView findScroll;
    private LinearLayout searchPanel, recPanel, downloadPanel;
    private Button[] modeBtns;
    private boolean findModeRec = false;
    // ---- v2.1: 表示テーマ（0=モノクロ / 1=カラー） ----
    private int theme = 0;
    private Button[] themeBtns;
    private android.widget.FrameLayout rootFrame;

    // ---- v4.1 ----
    private android.widget.BaseAdapter historyAdapter;
    private final List<Work> historyWorks = new ArrayList<>();
    private final List<Boolean> historyFavs = new ArrayList<>();
    private TextView historyInfo;

    // ---- v4.2 ----
    private int histStatusFilter = -1; // v2.3: -1すべて 0..6=状態（6=保留） 7=アニメ 8=お気に入り
    private String histCatFilter = null; // v2.2: null=すべて ""=未分類 それ以外=カテゴリ名
    // ---- v2.3: 読書一覧の検索・並び替え／更新チェック／チップ端マーク ----
    private String histQuery = "";
    private int histSort = 0; // 0=登録順 1=タイトル順 2=最近変更順
    private EditText histSearchInput;
    private Button histClearBtn;
    private Button findClearBtn; // v2.32: さがすのキーワード欄の一括消去ボタン
    private TextView histHitChip; // v2.5: 「読書一覧にも N件 あります」チップ
    private String lastSearchKw = ""; // v2.5: 直近の検索キーワード（チップの遷移用）
    private TextView histEmptyView, updCheckInfo;
    private Button updCheckBtn;
    private volatile boolean updChecking = false, updCancel = false;
    private java.util.Map<String, Integer> updBadgeMap = null;
    private android.widget.HorizontalScrollView histFavScroll, histGenreScroll;
    private TextView histFavMarkL, histFavMarkR, histGenreMarkL, histGenreMarkR;
    private LinearLayout histFavBar, histGenreBar;
    private LinearLayout ngWordsBar, ngOkBar; // v2.2: 設定の除外カテゴリ節
    private final List<Work> histAllWorks = new ArrayList<>();
    private final List<Boolean> histAllFavs = new ArrayList<>();
    private final List<String> bookLabels = new ArrayList<>();
    private android.widget.BaseAdapter libraryAdapter;

    /** お気に入りキー集合（履歴★＋本棚のお気に入りカテゴリ） */
    private java.util.Set<String> favKeys() {
        java.util.Set<String> out = new java.util.HashSet<>();
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optBoolean("fav", false)) out.add(o.optString("key"));
            }
        } catch (Exception ignored) {}
        for (org.json.JSONObject o : libraryMetas())
            if ("お気に入り".equals(o.optString("_category"))) {
                String k = workKey(o.optString("url"));
                if (!k.isEmpty()) out.add(k);
            }
        return out;
    }

    /** 大きな★トグルボタン（★=お気に入り／☆=通常） */
    private Button starButton(final Work w, final android.widget.BaseAdapter ad) {
        Button b = new Button(this);
        b.setText(w.fav ? "★" : "☆");
        b.setTextSize(24);
        b.setTextColor(cStar());
        b.setBackgroundColor(0x00000000);
        b.setAllCaps(false);
        b.setMinWidth(dp(36)); b.setMinHeight(dp(36));
        b.setPadding(0, 0, 0, 0);
        b.setOnClickListener(v -> onStarToggle(w, ad));
        return b;
    }

    private void onStarToggle(final Work w, final android.widget.BaseAdapter ad) {
        if (w.fav) {
            w.fav = false;
            setHistoryFav(w.key, false);
            Toast.makeText(this, "お気に入りを外しました", Toast.LENGTH_SHORT).show();
        } else {
            w.fav = true;
            addHistory(w, true, "search");
            Toast.makeText(this, "★お気に入りにしました", Toast.LENGTH_SHORT).show();
            if (w.tags.isEmpty() && w.site.equals("カクヨム")) {
                new Thread(() -> {
                    try {
                        Work m = fetchWorkMeta(w.url);
                        if (m != null) { w.tags = m.tags; w.genre = m.genre; w.story = m.story; w.author = m.author; addHistory(w, true, "search"); }
                    } catch (Exception ignored) {}
                }).start();
            }
        }
        if (ad != null) ad.notifyDataSetChanged();
    }

    /** 状態のトグルボタン（指定なし／完結のみ／連載中のみ） */
    private LinearLayout statusToggle(java.util.function.IntConsumer onChange) {
        String[] labels = {"指定なし", "完結のみ", "連載中のみ"};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // v2.40: 切替ピルは中ピル（高さ28dp固定・内寄せなし）
        final TextView[] btns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            TextView b = new TextView(this);
            b.setText(labels[i]);
            b.setTextSize(14);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setGravity(android.view.Gravity.CENTER);
            b.setClickable(true);
            b.setSingleLine(true);
            b.setPadding(dp(10), dp(2), dp(10), dp(2));
            b.setMinHeight(dp(28));
            final int idx = i;
            b.setOnClickListener(v -> {
                for (int j = 0; j < 3; j++) {
                    boolean sel = j == idx;
                    styleToggleBtn(btns[j], sel);
                }
                onChange.accept(idx);
            });
            btns[i] = b;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
            if (i > 0) p.leftMargin = dp(4);
            if (i < 2) p.rightMargin = dp(4);
            row.addView(b, p);
        }
        for (int j = 0; j < 3; j++) styleToggleBtn(btns[j], j == 0);
        return row;
    }

    /** 横並びトグルボタン（汎用） */
    private LinearLayout segmentedToggle(String[] labels, java.util.function.IntConsumer onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // v2.40: 切替ピルは中ピル（高さ28dp固定・内寄せなし）
        final TextView[] btns = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView b = new TextView(this);
            b.setText(labels[i]);
            b.setTextSize(14);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setGravity(android.view.Gravity.CENTER);
            b.setClickable(true);
            b.setSingleLine(true);
            b.setPadding(dp(10), dp(2), dp(10), dp(2));
            b.setMinHeight(dp(28));
            final int idx = i;
            b.setOnClickListener(v -> {
                for (int j = 0; j < btns.length; j++) {
                    boolean sel = j == idx;
                    styleToggleBtn(btns[j], sel);
                }
                onChange.accept(idx);
            });
            btns[i] = b;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
            if (i > 0) p.leftMargin = dp(4);
            if (i < labels.length - 1) p.rightMargin = dp(4);
            row.addView(b, p);
        }
        for (int j = 0; j < btns.length; j++) {
            boolean sel = j == 0;
            styleToggleBtn(btns[j], sel);
        }
        return row;
    }

    /** ジャンルのチップボタン（v2.3: 3列折り返し。並び順・状態と同じ3列グリッド） */
    private LinearLayout genreChips(java.util.function.IntConsumer onChange) {
        String[] labels = {"指定なし", "ファンタジー", "恋愛", "SF", "文芸・ドラマ", "アクション", "ホラー", "ミステリー"};
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        // v2.40: 切替ピルは中ピル（高さ28dp固定・内寄せなし）
        final TextView[] btns = new TextView[labels.length];
        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(lp(0, 4));
                box2.addView(row);
            }
            TextView b = new TextView(this);
            b.setText(labels[i]);
            b.setTextSize(13);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setGravity(android.view.Gravity.CENTER);
            b.setClickable(true);
            b.setSingleLine(true);
            b.setPadding(dp(10), dp(2), dp(10), dp(2));
            b.setMinHeight(dp(28));
            final int idx = i;
            b.setOnClickListener(v -> {
                for (int j = 0; j < btns.length; j++) {
                    boolean sel = j == idx;
                    styleToggleBtn(btns[j], sel);
                }
                onChange.accept(idx);
            });
            btns[i] = b;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
            int col = i % 3;
            if (col > 0) p.leftMargin = dp(4);
            if (col < 2) p.rightMargin = dp(4);
            row.addView(b, p);
        }
        // v2.39: 最終行が3セルに満たないときは空のセルで埋め、全行の列幅をそろえる
        // （重み任せだと最終行のチップだけ横に伸びてしまうため）
        int rem = labels.length % 3;
        if (rem != 0) {
            for (int c = rem; c < 3; c++) {
                View filler = new View(this);
                LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, -2, 1);
                if (c > 0) fp.leftMargin = dp(4);
                if (c < 2) fp.rightMargin = dp(4);
                row.addView(filler, fp);
            }
        }
        for (int j = 0; j < btns.length; j++) {
            boolean sel = j == 0;
            styleToggleBtn(btns[j], sel);
        }
        return box2;
    }

    /** 条件プルダウン */
    private android.widget.Spinner conditionSpinner(String[] labels, java.util.function.IntConsumer onChange) {
        android.widget.Spinner sp = new android.widget.Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
            @Override public View getView(int pos, View convert, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextColor(cText()); tv.setTextSize(15);
                tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                tv.setPadding(dp(10), dp(12), dp(10), dp(12));
                return tv;
            }
            @Override public View getDropDownView(int pos, View convert, android.view.ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(pos, convert, parent);
                tv.setTextColor(cText()); tv.setTextSize(16);
                tv.setBackgroundColor(cCard());
                tv.setPadding(dp(12), dp(14), dp(12), dp(14));
                return tv;
            }
        };
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setBackground(pillOutline(cBorderBtn()));
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { onChange.accept(pos); }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        return sp;
    }

    /** v2.52: さがすの枠内リスト（検索結果・おすすめ）専用。指のスワイプでは
        一覧も画面全体もスクロールさせず、移動はページ送りボタンだけにする。
        dispatchTouchEvent で DOWN の時点で親へ横取り禁止を伝播させ（祖先の
        ScrollView まで効く）、MOVE は消費する。行内のボタン・ピルがタッチの
        受け手でもイベントは必ずこのメソッドを経由するので、どちらの経路でも
        止まる。DOWN/UP は通常配送するので、タップと長押しは従来どおり効く */
    static class NoScrollListView extends ListView {
        NoScrollListView(android.content.Context ctx) { super(ctx); }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
            int a = ev.getAction();
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                if (getParent() != null)
                    getParent().requestDisallowInterceptTouchEvent(true);
                return super.dispatchTouchEvent(ev);
            }
            if (a == android.view.MotionEvent.ACTION_MOVE) {
                return true; // 消費する: 一覧自体も画面全体もスクロールしない
            }
            if (a == android.view.MotionEvent.ACTION_UP
                    || a == android.view.MotionEvent.ACTION_CANCEL) {
                if (getParent() != null)
                    getParent().requestDisallowInterceptTouchEvent(false);
            }
            return super.dispatchTouchEvent(ev);
        }
    }

    static class Work {
        String title = "", author = "", site = "", url = "", key = "";
        String tags = "", genre = "", story = "";
        int episodes = 0, score = 0, aiScore = -1;
        int favCnt = 0; // v2.51: なろうのブックマーク数（人気順用。カクヨム・不明は0）
        int popSeq = 0; // v2.51: おすすめ候補を取得した順番（カクヨムの人気順を保つため）
        String reason = "";
        boolean fav = false;
        // v2.2: 読書一覧の状態（0未読 1予定 2読書中 3既読 4中断 5対象外）・アニメ視聴・一覧カテゴリ・既読経験
        int status = 0;
        boolean anime = false;
        String cat = "";
        boolean everRead = false;
        boolean inLib = false;
        File libFile = null;
        // v2.3: 連載状態（0=不明 1=連載中 2=完結 3=短編）と最終変更日時
        int serial = 0;
        long upd = 0;
        // v2.31: 本棚EPUBのサイドカーに記録された保存話数（-1=不明）。「+n話」バッジの基準
        int libEpisodes = -1;
    }

    /** 検索・おすすめ結果の行（タイトル＋★＋既読ボタン） */
    class WorkAdapter extends android.widget.BaseAdapter {
        final List<Work> items; final boolean searchList;
        WorkAdapter(List<Work> items, boolean searchList) { this.items = items; this.searchList = searchList; }
        public int getCount() { return items.size(); }
        public Object getItem(int p) { return items.get(p); }
        public long getItemId(int p) { return p; }
        public View getView(int pos, View convert, android.view.ViewGroup parent) {
            final Work w = items.get(pos);
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundColor(searchList && pos == selectedResult ? cSelRow() : cCard());
            row.setPadding(dp(10), dp(6), dp(12), dp(6));
            // v2.33: タイトルは1行に固定（長い場合は…で省略）。行高がそろうことでページ送りも安定する
            // v2.37: 理由行はおすすめのみ（タイトル1行＋作者1行＋理由1行）。検索結果は理由が
            // 無いので行自体を出さず、2行＋ボタン行に詰める（リスト内では全行同高を維持）
            // v2.39: リストのタイトルは全画面 16sp に統一（作者行は 15sp のまま）
            TextView tv = new TextView(MainActivity.this);
            tv.setText(w.title);
            tv.setTextColor(cText()); tv.setTextSize(16);
            tv.setMinLines(1); tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (searchList && pos == selectedResult) tv.setTypeface(null, android.graphics.Typeface.BOLD);
            TextView av = new TextView(MainActivity.this);
            StringBuilder a = new StringBuilder();
            if (!w.author.isEmpty()) a.append(w.author).append(" ・ ");
            if (!w.site.isEmpty()) a.append(w.site).append(" ・ ");
            if (w.serial != 0) a.append(serialLabel(w.serial)).append(" ・ ");
            if (w.episodes > 0) a.append("全").append(w.episodes).append("話");
            av.setText(a.toString());
            av.setTextColor(cText()); av.setTextSize(15);
            av.setSingleLine(true);
            av.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (searchList && pos == selectedResult) av.setTypeface(null, android.graphics.Typeface.BOLD);
            TextView rv = new TextView(MainActivity.this);
            rv.setText(w.reason.isEmpty() ? "" : "おすすめ理由: " + w.reason);
            rv.setTextSize(13); rv.setTextColor(cSub());
            rv.setMinLines(1); rv.setMaxLines(1);
            rv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            // v2.2: 行タップでは何もしない（長押し=書籍情報のみ）
            View.OnLongClickListener rowLong = v -> { showWorkInfo(w); return true; };
            tv.setOnLongClickListener(rowLong);
            av.setOnLongClickListener(rowLong);
            rv.setOnLongClickListener(rowLong);
            row.addView(tv, new LinearLayout.LayoutParams(-1, -2));
            row.addView(av, new LinearLayout.LayoutParams(-1, -2));
            // v2.37: 検索結果では理由行を追加しない（おすすめでは従来どおり追加する）
            if (!searchList) row.addView(rv, new LinearLayout.LayoutParams(-1, -2));
            // v2.40: ボタン行は縦中央そろえ（22dp の小ピルが 36dp の★・↓の高さの中央に来るように）
            // 左は「決める系」（状態ピル／✓既読／✕除外。付けると読書一覧に登録され、このリストから外れる）
            LinearLayout flags = new LinearLayout(MainActivity.this);
            flags.setOrientation(LinearLayout.HORIZONTAL);
            flags.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
            flp.topMargin = dp(2);
            flags.setLayoutParams(flp);
            final WorkAdapter self = this;
            TextView stPill = findStatusPill(w);
            stPill.setOnClickListener(v -> showStatusChooser(w, () -> registerAndRemove(w, self)));
            flags.addView(stPill);
            // v2.3: 「✓ 既読」ボタン（1タップで既読として登録）
            TextView doneBtn = actionRect("✓ 既読");
            doneBtn.setOnClickListener(v -> {
                setHistoryStatus(w, 3);
                registerAndRemove(w, self);
                Toast.makeText(MainActivity.this, "既読にしました", Toast.LENGTH_SHORT).show();
            });
            flags.addView(doneBtn);
            // v2.3: 「✕ 除外」ボタン（1タップで対象外にして、次から表示しない）
            TextView ngBtn = actionRect("✕ 除外");
            ngBtn.setOnClickListener(v -> {
                setHistoryStatus(w, 5);
                registerAndRemove(w, self);
                Toast.makeText(MainActivity.this, "対象外にしました。次から表示しません", Toast.LENGTH_SHORT).show();
            });
            flags.addView(ngBtn);
            // 右側グループを右端へ押し出すためのスペーサー
            View spacer = new View(MainActivity.this);
            flags.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
            // v2.3: 右側はトグル系（アニメ／★）と↓をまとめる。
            // アニメはフラグの付け外しだけで、行はリストに残る（外れるのは状態選択と除外のときだけ）
            LinearLayout side = new LinearLayout(MainActivity.this);
            side.setOrientation(LinearLayout.HORIZONTAL);
            side.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView anPill = animePill(w.anime, true);
            anPill.setOnClickListener(v -> {
                setHistoryAnime(w, !w.anime);
                self.notifyDataSetChanged();
                Toast.makeText(MainActivity.this, w.anime
                    ? "アニメ視聴の印を付けました" : "アニメ視聴の印を外しました", Toast.LENGTH_SHORT).show();
            });
            side.addView(anPill);
            side.addView(starButton(w, this));
            // v2.5: ↓ボタンでダウンロードキューへ追加する（登録はしない）
            Button dl = dlCircleButton();
            dl.setOnClickListener(v -> enqueueDownload(w));
            side.addView(dl);
            flags.addView(side);
            row.addView(flags);
            return row;
        }
    }

    private Button smallRowButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        styleOutlineBtn(b);
        b.setMinWidth(dp(44)); b.setMinHeight(dp(46));
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(2);
        b.setLayoutParams(p);
        return b;
    }

    // ---- v2.1: 表示テーマ（モノクロ／カラー）の色と背景 ----
    private boolean colorTheme() { return theme == 1; }
    private int cBg() { return colorTheme() ? 0xFFEFF6FB : 0xFFFFFFFF; }
    private int cCard() { return 0xFFFFFFFF; }
    private int cBorder() { return colorTheme() ? 0xFFD7E5F0 : 0xFF8C8C8C; }
    private int cBorderBtn() { return colorTheme() ? 0xFFC3D5E4 : 0xFF8C8C8C; }
    private int cBorderStrong() { return colorTheme() ? 0xFF8EC3E8 : 0xFF222222; }
    private int cPrimary() { return colorTheme() ? 0xFF2E6DA8 : 0xFF000000; }
    private int cTonal() { return colorTheme() ? 0xFFD6EBF9 : 0xFFFFFFFF; }
    private int cOnTonal() { return colorTheme() ? 0xFF1E4E73 : 0xFF000000; }
    private int cText() { return colorTheme() ? 0xFF1E3446 : 0xFF000000; }
    private int cSub() { return colorTheme() ? 0xFF7A93A6 : 0xFF555555; }
    private int cLabel() { return colorTheme() ? 0xFF7A93A6 : 0xFF444444; }
    private int cStar() { return colorTheme() ? 0xFFE3AC2C : 0xFF000000; }
    private int cSelPill() { return 0xFFCDE9FB; }
    private int cSelRow() { return colorTheme() ? 0xFFD6EBF9 : 0xFFE8E8E8; }

    private android.graphics.drawable.GradientDrawable roundBg(int fill, int stroke, int strokeDp, int radiusDp) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }
    /** カード背景（白地＋テーマ枠2dp＋角丸16dp） */
    private android.graphics.drawable.GradientDrawable cardBg() {
        return roundBg(cCard(), cBorder(), 2, 16);
    }
    /** ピル型の塗り背景 */
    private android.graphics.drawable.GradientDrawable pillBg(int fill) {
        return roundBg(fill, 0, 0, 999);
    }
    /** ピル型の枠線背景（白地＋指定色の枠2dp） */
    private android.graphics.drawable.GradientDrawable pillOutline(int stroke) {
        return roundBg(cCard(), stroke, 2, 999);
    }
    /** トグルボタン（選択=プライマリ塗り／非選択=白地＋枠）の見た目 */
    private void styleToggleBtn(Button b, boolean sel) {
        if (sel) { b.setBackground(pillBg(cPrimary())); b.setTextColor(0xFFFFFFFF); }
        else { b.setBackground(pillOutline(cBorderBtn())); b.setTextColor(cText()); }
    }
    /** トグルボタンの TextView 版（さがすの切替ピル用）。見た目は Button 版と同じ。
        v2.40: 中ピル28dp化に合わせ背景の内寄せを廃止した（ビュー自体の高さ＝28dp） */
    private void styleToggleBtn(TextView b, boolean sel) {
        if (sel) { b.setBackground(pillBg(cPrimary())); b.setTextColor(0xFFFFFFFF); }
        else { b.setBackground(pillOutline(cBorderBtn())); b.setTextColor(cText()); }
    }
    /** プライマリボタン（塗り・ピル型） */
    private void stylePrimaryBtn(Button b) {
        b.setBackground(pillBg(cPrimary()));
        b.setTextColor(0xFFFFFFFF);
    }
    /** 枠線ボタン（白地・ピル型） */
    private void styleOutlineBtn(Button b) {
        b.setBackground(pillOutline(cBorderStrong()));
        b.setTextColor(cText());
    }
    /** サブの塗りボタン（カラー=トーナル／モノクロ=黒枠の白地） */
    private void styleTonalBtn(Button b) {
        if (colorTheme()) { b.setBackground(pillBg(cTonal())); b.setTextColor(cOnTonal()); }
        else { b.setBackground(pillOutline(0xFF000000)); b.setTextColor(0xFF000000); }
    }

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
        t.setTextSize(20); t.setTextColor(cText());
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(dp(2), dp(6), dp(2), dp(2));
        t.setLayoutParams(lp(14, 8));
        return t;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15); t.setTextColor(cLabel());
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setLayoutParams(lp(8, 4));
        return t;
    }

    /** v2.40: さがす画面でピル群の左横に置くラベル（label() と同じ文字スタイル。
        幅52dp固定・高さ28dpでピル行と中心をそろえ、縦マージンは持たせない） */
    private TextView sideLabel(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15); t.setTextColor(cLabel());
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(28)));
        return t;
    }

    private void styleInput(EditText e) {
        e.setBackground(roundBg(cCard(), cBorderBtn(), 2, 14));
        e.setTextColor(cText());
        e.setHintTextColor(cSub());
        e.setTextSize(17);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setLayoutParams(lp(0, 4));
    }

    private void styleButton(Button btn) {
        stylePrimaryBtn(btn);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(17);
        btn.setAllCaps(false);
        // v2.40: サイズ体系（ボタン32dp）に合わせ最小高を 32dp に。縦パディングも
        // (8,5,8,5) に詰める（文字17sp＋縦パディング20dp では 32dp を上回り最小高が効かないため）
        btn.setMinHeight(dp(32));
        btn.setPadding(dp(8), dp(5), dp(8), dp(5));
    }

    private Button conditionButton(String[] labels, java.util.function.IntConsumer onChange) {
        Button btn = new Button(this);
        styleOutlineBtn(btn);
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
                tv.setTextColor(cText());
                tv.setTextSize(16);
                tv.setBackgroundColor(cCard());
                tv.setPadding(dp(12), dp(10), dp(12), dp(10));
                return tv;
            }
        };
    }

    private void styleList(ListView lv) {
        lv.setBackground(cardBg());
        lv.setDivider(new android.graphics.drawable.ColorDrawable(cBorder()));
        lv.setDividerHeight(dp(1));
        lv.setPadding(dp(2), dp(2), dp(2), dp(2));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        loadCategories();
        theme = prefs().getInt("theme", 0);
        topScreen = buildTopScreen();
        importScreen = buildImportScreen();
        recommendScreen = buildRecommendScreen();
        findScreen = buildFindScreen();
        historyScreen = buildHistoryScreen();
        settingsScreen = buildSettingsScreen();
        helpScreen = buildHelpScreen();
        libraryScreen = buildLibraryScreen();
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        rootFrame = frame;
        frame.setBackgroundColor(cBg());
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
            View[] screens = {topScreen, findScreen, historyScreen, libraryScreen, settingsScreen};
            for (int i = 0; i < 5; i++) {
                boolean sel = screens[i] == v;
                if (sel) {
                    bottomBtns[i].setBackground(colorTheme() ? pillBg(cSelPill()) : pillOutline(cBorderStrong()));
                    bottomBtns[i].setTextColor(cText());
                    bottomBtns[i].setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                } else {
                    bottomBtns[i].setBackgroundColor(0x00000000);
                    bottomBtns[i].setTextColor(cSub());
                    bottomBtns[i].setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                }
            }
        }
        if (v == topScreen) refreshTop();
        if (v == libraryScreen) refreshList();
        if (v == findScreen && findModeRec) onShowRecommend();
        if (v == historyScreen) reloadHistory();
    }

    private android.widget.FrameLayout.LayoutParams bottomMenuParams() {
        android.widget.FrameLayout.LayoutParams p =
            new android.widget.FrameLayout.LayoutParams(-1, dp(68));
        p.gravity = android.view.Gravity.BOTTOM;
        return p;
    }

    private View buildBottomMenu() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(cCard());
        bar.setPadding(dp(4), dp(6), dp(4), dp(6));
        String[] labels = {"トップ", "さがす", "読書一覧", "本棚", "設定"};
        bottomBtns = new Button[5];
        for (int i = 0; i < 5; i++) {
            Button btn = new Button(this);
            btn.setText(labels[i]);
            btn.setTextSize(16);
            btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            btn.setAllCaps(false);
            final int idx = i;
            btn.setOnClickListener(v -> showScreen(
                idx == 0 ? topScreen : idx == 1 ? findScreen
                : idx == 2 ? historyScreen : idx == 3 ? libraryScreen : settingsScreen));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -1, 1);
            lp2.leftMargin = dp(3); lp2.rightMargin = dp(3);
            lp2.topMargin = dp(4); lp2.bottomMargin = dp(4);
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
        root.setBackgroundColor(cBg());
        return root;
    }

    private LinearLayout gridRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(lp(0, 5));
        return row;
    }

    /** v2.5: グリッドボタンの文字を組み直す（タイトル行だけ 24sp、補足行はボタン側の文字サイズ） */
    private void setGridText(Button btn, String text, String sub) {
        android.text.SpannableString ss = new android.text.SpannableString(text + "\n" + sub);
        ss.setSpan(new android.text.style.AbsoluteSizeSpan(24, true), 0, text.length(),
            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        btn.setText(ss);
    }

    private Button gridButton(String text, String sub) {
        Button btn = new Button(this);
        // v2.38: タイトル行だけ 24sp に拡大する（補足行は setTextSize(18) のまま）
        setGridText(btn, text, sub);
        btn.setBackground(cardBg());
        btn.setTextColor(cText());
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(18);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(84));
        btn.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -1, 1);
        mp.leftMargin = dp(5); mp.rightMargin = dp(5);
        btn.setLayoutParams(mp);
        return btn;
    }

    private Button menuButton(String text, String sub) {
        Button btn = new Button(this);
        btn.setText(text + "\n" + sub);
        btn.setBackground(cardBg());
        btn.setTextColor(cText());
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
        styleOutlineBtn(btn);
        btn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btn.setTextSize(16);
        btn.setAllCaps(false);
        btn.setMinHeight(dp(52));
        btn.setLayoutParams(lp(0, 8));
        btn.setOnClickListener(v -> showScreen(topScreen));
        return btn;
    }

    /** トップ画面の統計と「前回の本」を更新 */
    private void refreshTop() {
        if (topStats == null) return;
        File[] fs = bookDir().listFiles((d, n) -> n.toLowerCase().endsWith(".epub"));
        int books = fs == null ? 0 : fs.length;
        int fav = 0;
        File latest = null;
        if (fs != null) for (File f : fs) {
            if ("お気に入り".equals(categoryOf(f))) fav++;
            if (latest == null || f.lastModified() > latest.lastModified()) latest = f;
        }
        int hist = 0;
        try { hist = loadHistory().length(); } catch (Exception ignored) {}
        topStats.setText("本棚 " + books + "冊 ・ 読書一覧 " + hist + "件 ・ お気に入り " + fav + "件");
        // v2.5: メニューボタンのサブラベルにも件数を出す（トップが表示されるたびに最新化される）
        if (topLibBtn != null) setGridText(topLibBtn, "本棚", books + "冊");
        if (topHistBtn != null) setGridText(topHistBtn, "読書一覧", hist + "件");
        topLastFile = latest;
        if (topLastBtn != null) {
            if (latest != null) {
                topLastBtn.setEnabled(true); topLastBtn.setAlpha(1f);
                String name = latest.getName().replaceAll("_\\d{8}-\\d{6}\\.epub$", "").replace(".epub", "");
                if (name.length() > 11) name = name.substring(0, 11) + "…";
                topLastBtn.setText("前回の本\n" + name);
            } else {
                topLastBtn.setText("前回の本\nまだありません");
                topLastBtn.setEnabled(false); topLastBtn.setAlpha(0.5f);
            }
        }
    }

    private View buildTopScreen() {
        LinearLayout root = screenRoot();
        android.widget.ImageView icon = new android.widget.ImageView(this);
        int iconId = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
        if (iconId != 0) icon.setImageResource(iconId);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(92), dp(92));
        ip.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        ip.topMargin = dp(12); ip.bottomMargin = dp(4);
        root.addView(icon, ip);

        TextView title = new TextView(this);
        title.setText("黒猫小説リーダー");
        title.setTextSize(26); title.setTextColor(cText());
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setGravity(android.view.Gravity.CENTER);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("なろう／カクヨムの小説を、縦書きEPUBで読もう");
        desc.setTextSize(15); desc.setTextColor(cSub());
        desc.setGravity(android.view.Gravity.CENTER);
        desc.setLayoutParams(lp(2, 8));
        root.addView(desc);

        topStats = new TextView(this);
        topStats.setTextSize(15); topStats.setTextColor(cText());
        topStats.setGravity(android.view.Gravity.CENTER);
        topStats.setBackground(cardBg());
        topStats.setPadding(dp(10), dp(10), dp(10), dp(10));
        topStats.setLayoutParams(lp(0, 8));
        root.addView(topStats);

        // 2列グリッド×2段（さがす／本棚／読書一覧／設定）
        // 「おすすめ」はさがす画面内と下部タブから開けるため、トップには置かない（野中さんの指示で削除）
        LinearLayout grow1 = gridRow();
        Button importBtn = gridButton("さがす", "検索／おすすめ");
        importBtn.setOnClickListener(v -> { setFindMode(false); showScreen(findScreen); });
        grow1.addView(importBtn);
        Button libraryBtn = gridButton("本棚", "保存済みEPUB");
        topLibBtn = libraryBtn;
        libraryBtn.setOnClickListener(v -> showScreen(libraryScreen));
        grow1.addView(libraryBtn);
        // v2.39: カード行は重み伸縮をやめて固定高（104dp）にし、間延びを無くす
        LinearLayout.LayoutParams rp1 = new LinearLayout.LayoutParams(-1, dp(104));
        rp1.topMargin = dp(5); rp1.bottomMargin = dp(5);
        root.addView(grow1, rp1);

        LinearLayout grow2 = gridRow();
        Button histBtn = gridButton("読書一覧", "読んだ本と予定を管理");
        topHistBtn = histBtn;
        histBtn.setOnClickListener(v -> showScreen(historyScreen));
        grow2.addView(histBtn);
        Button setBtn = gridButton("設定", "AI・データ管理");
        setBtn.setOnClickListener(v -> showScreen(settingsScreen));
        grow2.addView(setBtn);
        LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(-1, dp(104));
        rp2.topMargin = dp(5); rp2.bottomMargin = dp(5);
        root.addView(grow2, rp2);

        Button helpBtn = new Button(this);
        helpBtn.setText("使い方");
        styleButton(helpBtn);
        helpBtn.setBackground(cardBg());
        helpBtn.setTextColor(cText());
        helpBtn.setTextSize(18);
        helpBtn.setLayoutParams(lp(8, 4));
        helpBtn.setOnClickListener(v -> showScreen(helpScreen));
        root.addView(helpBtn);

        // v2.37: 以前はここに伸縮スペーサー（weight 1）を置いてバージョン表示を画面下部へ
        // 押し下げていたが、「使い方」との間に大きな空白ができるため外した
        TextView ver = new TextView(this);
        try {
            ver.setText("バージョン " + getPackageManager()
                .getPackageInfo(getPackageName(), 0).versionName);
        } catch (Exception e) { ver.setText(""); }
        ver.setTextSize(14);
        ver.setTextColor(cText());
        ver.setGravity(android.view.Gravity.CENTER);
        ver.setPadding(0, dp(10), 0, 0);
        root.addView(ver);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
        scroll.setFillViewport(true);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -1));
        return scroll;
    }

    private TextView helpText(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15); t.setTextColor(cText());
        t.setLineSpacing(0, 1.3f);
        t.setPadding(dp(4), dp(2), dp(4), dp(8));
        return t;
    }

    private View buildHelpScreen() {
        LinearLayout root = screenRoot();
        root.addView(section("使い方"));
        Button back1 = new Button(this);
        back1.setText("← トップへ戻る");
        styleButton(back1);
        back1.setLayoutParams(lp(4, 4));
        back1.setOnClickListener(v -> showScreen(topScreen));
        root.addView(back1);

        root.addView(section("このアプリでできること"));
        root.addView(helpText("「小説家になろう」と「カクヨム」の小説を全話ダウンロードして、縦書きのEPUBで保存します。保存した本はBOOX標準のリーダーで読めます。お気に入りや既読の記録から好みを学習して、新しい作品をおすすめする機能もあります。"));

        root.addView(section("小説を探して保存する"));
        root.addView(helpText("1. トップの「さがす」を開きます\n2. キーワードを入れて「なろう検索」か「カクヨム検索」を押します\n3. 結果の行にある「↓」ボタンを押すと、ダウンロードのキューに入ります\n4. キューに入った作品は順番に全話を取得してEPUBで保存します。ダウンロード中も検索やおすすめの操作ができます。話数が多いと時間がかかります。終わるまでアプリを閉じないでください\n5. 保存が終わると「読む：○○」ボタンが押せるようになり、押すとリーダーで開きます\n\n作品のURLが分かっているときは、下の「②ダウンロード」にURLを貼って「ダウンロード」を押しても保存できます（キューに入ります）。\nキーワードが読書一覧にある作品にも重なるときは、検索結果の上に「読書一覧にも ○件 あります」と出ます。押すと読書一覧でそのキーワードの絞り込み表示になります。"));

        root.addView(section("結果一覧のボタン"));
        root.addView(helpText("・タップ: 何も起きません\n・長押し: あらすじなどの書籍情報が出ます\n・★／☆: お気に入りの登録と解除（好みの学習に使います）\n・状態ピル: 状態（未読／予定／保留／読書中／既読／中断／対象外）を選ぶと、読書一覧に登録されます\n・既読ボタン: 既読として読書一覧に登録します（行は消えます）\n・アニメピル: アニメで見た作品に印を付けます（行はそのまま残ります）\n・除外ピル: 対象外として登録し、次から表示しません\n・↓: ダウンロードのキューに入れます（順番に保存されます）\n・▲前へ／▼次へ: 一覧を1画面分ずつ送ります"));

        root.addView(section("おすすめの使い方"));
        root.addView(helpText("「さがす」の「おすすめ」モードでは、お気に入り（強い学習）と既読（弱い学習）の作品から好みを読み取り、新しい作品を提案します。なろうとカクヨムの両方から、同じ基準で探します。\n・「おすすめを更新」で最新の候補を探します（Wi-Fiが必要です）\n・好みタグはタップで学習から外せます\n・★や状態を間違えて押したときは、「読書一覧」の画面で直せます"));

        root.addView(section("本棚の使い方"));
        root.addView(helpText("・上の本棚ボタンで本を絞り込めます。本棚は追加・名前の変更・削除ができます\n・本をタップするか、右端の📖を押すとリーダーで開きます\n・本を長押しすると書籍情報が出ます。今入っている本棚も表示され、その中のボタンから別の本棚への移動ができます。「最新化する」ボタンでは、その作品を再ダウンロードして、新しい話や変換の直しを反映できます\n・★／☆で「お気に入り」への登録と解除ができます\n・書籍情報の「この本を削除」から、その本のEPUBを消せます。読書一覧の記録は残るので、あとからまたダウンロードできます"));

        root.addView(section("読書一覧"));
        root.addView(helpText("読んだ本・これから読む本・アニメで見た作品をまとめて管理する場所です。本棚から本を消しても、記録は残ります。\n・状態ピル: 未読／予定／保留／読書中／既読／中断／対象外を切り替えます。既読にした作品に「予定」を付けると「再読予定」になります\n・アニメピル: アニメで見た作品に印を付けます\n・「更新チェック」: 本棚にある連載作品の新しい話をまとめて確認します。増えた作品には「+○話」と表示され、その作品をダウンロードし直すと消えます\n・検索欄でタイトル・作者を絞り込めます。「並び替え」ボタンで登録順／タイトル順／最近変更順を切り替えられます\n・上のチップで状態やカテゴリで絞り込めます。カテゴリは作品の追加時にジャンルから自動で付き、チップの長押しで名前の変更や削除ができます\n・「AIでカテゴリを整理」: AIが全作品に合うカテゴリを提案します。内容を確認してから適用されます（AIキーの設定が必要です）\n・行を長押しすると書籍情報が出て、カテゴリの変更や「一覧から削除」ができます。削除してもEPUBは消えませんが、検索やおすすめに再び出るようになります\n・📖 の本は本棚にあります。⬇ の本は本棚にありません。「さがす」へ移動してダウンロードできます\n・★の付け外しは、本棚の「お気に入り」カテゴリとも連動します"));

        root.addView(section("AIの設定（任意）"));
        root.addView(helpText("AIを使うと、好みの分析とおすすめの並べ替えが賢くなります。使わなくても、他の機能は全部動きます。\n1. 「設定」タブでAIの種類を選びます（Geminiは無料枠があります。OpenAIとClaudeのAPIは有料です）\n2. 各社のサイトでAPIキーを発行し、貼り付けて「APIキー・モデルを保存」を押します。キーはこの端末の中だけに保存されます\n3. 「利用可能なモデルを取得（AIに聞く）」を押すと、今使えるモデルが一覧で出ます。太字の「（おすすめ）」が目安です\n・「AIで好みを抽出」: お気に入りから好みの傾向を文章にします\n・「AI検索」: おすすめの候補をAIが並べ替えます"));

        root.addView(section("除外カテゴリ"));
        root.addView(helpText("「設定」タブの「除外カテゴリ」で、検索結果やおすすめに出したくないジャンル・タグの語を登録できます。初期状態では何も除外されません。\n・除外する語がジャンルかタグに含まれる作品は表示されません\n・例外リストの語が含まれる作品は、除外する語があっても表示されます（例: 「悪役令嬢」を除外しても「冒険」が付いた作品は表示）\n・「AIで除外傾向を分析」: 「対象外」にした作品（3件以上、アニメの印が付いた作品は除く）から、避けている傾向の語をAIが提案します。選んだ語だけが除外リストに追加されます"));

        root.addView(section("画面の配色（表示テーマ）"));
        root.addView(helpText("「設定」タブの「表示テーマ」で、画面の配色を切り替えられます。\n・モノクロ: 白黒の配色です。モノクロの電子ペーパーでも枠線やボタンが見やすいように調整してあります\n・カラー: 明るいブルー基調の配色です。カラー対応のBOOXでは色が付きます（モノクロ機ではグレーの濃淡で表示されます）\n切り替えると、その場で全画面に反映されます。"));

        root.addView(section("困ったとき"));
        root.addView(helpText("・ダウンロードが途中で止まる: BOOXの設定で、このアプリの「フリーズ」を解除し、電池の最適化を外してください\n・AIでエラーが出る: モデルが提供終了になっている可能性があります。「利用可能なモデルを取得」で、太字のおすすめに切り替えてください\n・本の組版が古いまま: EPUBは保存した時点の内容です。新しい表示で読み直したいときは、もう一度ダウンロードしてください\n・「…」「――」「＜＞」が横向きに見える: 古い変換で保存されたEPUBです。もう一度ダウンロードすると、縦書き用の字形で保存し直されます\n・アプリの更新は必ず「上書きインストール」で。アンインストールすると、保存した本が消えてしまいます"));

        Button back2 = new Button(this);
        back2.setText("← トップへ戻る");
        styleButton(back2);
        back2.setLayoutParams(lp(8, 8));
        back2.setOnClickListener(v -> showScreen(topScreen));
        root.addView(back2);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        return scroll;
    }

    private View buildLibraryScreen() {
        LinearLayout root = screenRoot();
        root.addView(section("本棚（タップで開く／長押しで本棚へ移動）"));
        categoryBar = new LinearLayout(this);
        categoryBar.setOrientation(LinearLayout.VERTICAL);
        categoryBar.setLayoutParams(lp(0, 8));
        root.addView(categoryBar);
        listView = new ListView(this);
        libraryAdapter = new android.widget.BaseAdapter() {
            public int getCount() { return bookLabels.size(); }
            public Object getItem(int p) { return bookLabels.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int pos, View convert, android.view.ViewGroup parent) {
                // v2.32: 読書一覧・さがすと同じ形（タイトルは行幅いっぱい、ボタン類は行の下端にそろえる）
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(cCard());
                row.setPadding(dp(10), dp(6), dp(12), dp(6));
                String lbl = bookLabels.get(pos);
                int nl = lbl.indexOf('\n');
                String ttl = nl >= 0 ? lbl.substring(0, nl) : lbl;
                String atr = nl >= 0 ? lbl.substring(nl + 1) : "";
                TextView tv = new TextView(MainActivity.this);
                tv.setText(ttl);
                tv.setTextColor(cText()); tv.setTextSize(16);
                tv.setMinLines(1); tv.setMaxLines(1);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(tv);
                TextView av = new TextView(MainActivity.this);
                av.setText(atr);
                av.setTextColor(cText()); av.setTextSize(14);
                av.setMinLines(2); av.setMaxLines(2);
                av.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(av);
                if (pos < books.size()) {
                    final File f = books.get(pos);
                    final boolean fav = "お気に入り".equals(categoryOf(f));
                    // v2.32: 下端のボタン行（★と📖を右下にそろえる）
                    LinearLayout bottom = new LinearLayout(MainActivity.this);
                    bottom.setOrientation(LinearLayout.HORIZONTAL);
                    bottom.setGravity(android.view.Gravity.BOTTOM);
                    LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(-1, -2);
                    blp2.topMargin = dp(2);
                    bottom.setLayoutParams(blp2);
                    View bSpacer = new View(MainActivity.this);
                    bottom.addView(bSpacer, new LinearLayout.LayoutParams(0, 1, 1));
                    Button star = new Button(MainActivity.this);
                    star.setText(fav ? "★" : "☆");
                    star.setTextSize(24); star.setTextColor(cStar());
                    star.setBackgroundColor(0x00000000);
                    star.setMinWidth(dp(36)); star.setMinHeight(dp(36));
                    star.setPadding(0, 0, 0, 0);
                    star.setOnClickListener(v -> {
                        setCategory(f, fav ? "既読" : "お気に入り");
                        try {
                            File meta = new File(f.getParentFile(), f.getName() + ".json");
                            if (meta.exists()) {
                                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                                org.json.JSONObject o = new org.json.JSONObject(json);
                                Work hw = new Work();
                                hw.title = o.optString("title"); hw.author = o.optString("author");
                                hw.site = o.optString("site"); hw.url = o.optString("url");
                                hw.key = workKey(hw.url); hw.tags = o.optString("tags");
                                hw.genre = o.optString("genre"); hw.story = o.optString("story");
                                if (!hw.key.isEmpty()) {
                                    if (fav) { addHistory(hw, false, "epub"); setHistoryFav(hw.key, false); }
                                    else addHistory(hw, true, "epub");
                                }
                            }
                        } catch (Exception ignored) {}
                        Toast.makeText(MainActivity.this, fav ? "お気に入りを外しました" : "★お気に入りにしました", Toast.LENGTH_SHORT).show();
                        refreshList();
                    });
                    bottom.addView(star);
                    Button read = new Button(MainActivity.this);
                    read.setText("📖");
                    read.setTextSize(21); read.setTextColor(cText());
                    read.setBackgroundColor(0x00000000);
                    read.setMinWidth(dp(36)); read.setMinHeight(dp(36));
                    read.setPadding(0, 0, 0, 0);
                    read.setOnClickListener(v -> openBook(f));
                    bottom.addView(read);
                    row.addView(bottom);
                    // 長押しは行そのものに付ける（ListView側の長押しはボタン入りの行で拾われないため、他の一覧と同じ方式に統一）
                    android.view.View.OnLongClickListener info = v -> { showWorkInfo(metaWork(f)); return true; };
                    row.setOnLongClickListener(info);
                    tv.setOnLongClickListener(info);
                    av.setOnLongClickListener(info);
                }
                return row;
            }
        };
        listView.setAdapter(libraryAdapter);
        styleList(listView);
        listView.setOnItemClickListener((p, v, pos, id) -> { if (pos < books.size()) openBook(books.get(pos)); });
        // v2.40: リストは画面の残り全域に広げず、内容なりの高さにする。以前は (-1, 0, 1)
        // （weight で残り全域）だったため、ListView のカード背景が画面の半分以上に広がり、
        // 本が1冊でも巨大な空カードに見えた。内容が残りスペースを超える場合は
        // ListView が自分の中でスクロールする
        root.addView(listView, new LinearLayout.LayoutParams(-1, -2));
        return root;
    }

    private View buildImportScreen() {
        LinearLayout root = screenRoot();

        root.addView(section("① 作品をさがす"));
        root.addView(label("検索キーワード"));
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.setHint("例：無能探索者");
        styleInput(searchInput);
        // v2.32: 読書一覧と同じ一括消去ボタン（文字があるときだけ右端に「✕」。URL入力欄には付けない）
        searchInput.setPadding(searchInput.getPaddingLeft(), searchInput.getPaddingTop(),
            dp(44), searchInput.getPaddingBottom());
        searchInput.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, -2));
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            public void onTextChanged(CharSequence cs, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                if (findClearBtn != null) findClearBtn.setVisibility(e.length() > 0 ? View.VISIBLE : View.GONE);
            }
        });
        android.widget.FrameLayout kwWrap = new android.widget.FrameLayout(this);
        kwWrap.setLayoutParams(lp(0, 4));
        kwWrap.addView(searchInput);
        findClearBtn = new Button(this);
        findClearBtn.setText("✕");
        findClearBtn.setTextSize(13);
        findClearBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        findClearBtn.setAllCaps(false);
        findClearBtn.setBackground(pillBg(cPrimary()));
        findClearBtn.setTextColor(0xFFFFFFFF);
        findClearBtn.setMinWidth(0); findClearBtn.setMinHeight(0);
        findClearBtn.setPadding(0, 0, 0, 0);
        android.widget.FrameLayout.LayoutParams fclp = new android.widget.FrameLayout.LayoutParams(dp(28), dp(28));
        fclp.gravity = android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL;
        fclp.rightMargin = dp(8);
        findClearBtn.setLayoutParams(fclp);
        findClearBtn.setVisibility(View.GONE);
        findClearBtn.setOnClickListener(v -> searchInput.setText(""));
        kwWrap.addView(findClearBtn);
        root.addView(kwWrap);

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
        styleTonalBtn(kakuBtn);
        kakuBtn.setOnClickListener(v -> startSearch(false));
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, -2, 1);
        kp.leftMargin = dp(6);
        searchRow.addView(kakuBtn, kp);
        // v2.40: ラベルをピル群の左横に置き、ラベル行ぶんの高さを削減する
        LinearLayout orderRow = new LinearLayout(this);
        orderRow.setOrientation(LinearLayout.HORIZONTAL);
        orderRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        orderRow.setLayoutParams(lp(0, 4));
        orderRow.addView(sideLabel("並び順"));
        LinearLayout orderTgl = segmentedToggle(new String[]{"人気・評価順", "新着・更新順", "関連順"}, i -> orderIdx = i);
        orderRow.addView(orderTgl, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(orderRow);
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        statusRow.setLayoutParams(lp(0, 4));
        statusRow.addView(sideLabel("状態"));
        LinearLayout statusTgl = statusToggle(i -> statusIdx = i);
        statusRow.addView(statusTgl, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(statusRow);
        // ジャンルはピルが3行あるので、ラベルは1行目の左に置き、2・3行目はラベル幅（52dp）ぶん字下げされる
        LinearLayout genreRow = new LinearLayout(this);
        genreRow.setOrientation(LinearLayout.HORIZONTAL);
        genreRow.setLayoutParams(lp(0, 4));
        genreRow.addView(sideLabel("ジャンル"));
        LinearLayout genreBox = genreChips(i -> genreIdx = i);
        genreRow.addView(genreBox, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(genreRow);
        searchRow.setLayoutParams(lp(2, 8));
        root.addView(searchRow);

        root.addView(label("検索結果（長押しで書籍情報）"));
        // v2.5: そのキーワードが読書一覧にもある場合にだけ出すチップ。
        // タップで読書一覧へ移動し、キーワードで絞り込んで表示する
        histHitChip = new TextView(this);
        histHitChip.setTextSize(14);
        histHitChip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        histHitChip.setTextColor(cText());
        histHitChip.setGravity(android.view.Gravity.CENTER);
        histHitChip.setSingleLine(true);
        histHitChip.setClickable(true);
        histHitChip.setBackground(pillOutline(cBorderStrong()));
        histHitChip.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams hcp = new LinearLayout.LayoutParams(-2, dp(28));
        hcp.topMargin = dp(2); hcp.bottomMargin = dp(4);
        histHitChip.setLayoutParams(hcp);
        histHitChip.setVisibility(View.GONE);
        histHitChip.setOnClickListener(v -> jumpToHistoryResults());
        root.addView(histHitChip);
        resultView = new NoScrollListView(this); // v2.52: 指スクロール禁止（移動はページ送りだけ）
        resultAdapter = new WorkAdapter(resultWorks, true);
        resultView.setAdapter(resultAdapter);
        styleList(resultView);
        framedScroll(resultView);
        root.addView(resultView, new LinearLayout.LayoutParams(-1, dp(360)));
        root.addView(pageButtons(resultView));

        root.addView(section("② ダウンロード"));
        targetInfo = new TextView(this);
        targetInfo.setText("選択中: なし（上のリストで小説をタップしてください）");
        targetInfo.setTextSize(15); targetInfo.setTextColor(cText());
        targetInfo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        targetInfo.setBackground(cardBg());
        targetInfo.setPadding(dp(10), dp(8), dp(10), dp(8));
        targetInfo.setLayoutParams(lp(6, 4));
        root.addView(targetInfo);
        root.addView(label("作品URL"));
        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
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

        // v2.5: ダウンロードキューの状態表示（処理中: タイトル（n/全話）／待ち: N件）
        queueInfo = new TextView(this);
        queueInfo.setTextSize(15); queueInfo.setTextColor(cText());
        queueInfo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        queueInfo.setBackground(cardBg());
        queueInfo.setPadding(dp(10), dp(8), dp(10), dp(8));
        queueInfo.setLayoutParams(lp(6, 4));
        queueInfo.setVisibility(View.GONE);
        root.addView(queueInfo);

        // v2.51: キューの中身の一覧（処理中＋待ちを順番に表示。待ちは1件ずつ取り消せる）
        queueListBox = new LinearLayout(this);
        queueListBox.setOrientation(LinearLayout.VERTICAL);
        queueListBox.setBackground(cardBg());
        queueListBox.setPadding(dp(10), dp(4), dp(10), dp(4));
        queueListBox.setLayoutParams(lp(6, 4));
        queueListBox.setVisibility(View.GONE);
        root.addView(queueListBox);

        cancelBtn = new Button(this);
        cancelBtn.setText("ダウンロード中止");
        styleOutlineBtn(cancelBtn);
        cancelBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        cancelBtn.setTextSize(16); cancelBtn.setAllCaps(false);
        cancelBtn.setMinHeight(dp(52));
        cancelBtn.setLayoutParams(lp(4, 4));
        cancelBtn.setVisibility(View.GONE);
        cancelBtn.setOnClickListener(v -> {
            // v2.5: 中止はキュー全体に効く（処理中の1件を止め、待ちも空にする）
            dlCancel = true;
            synchronized (dlQueue) { dlQueue.clear(); }
            cancelBtn.setEnabled(false);
            updateQueueInfo();
            setStatus("中止しています…（いま取得中の話が終わると止まります）");
        });
        root.addView(cancelBtn);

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
        status.setTextSize(15); status.setTextColor(cText());
        status.setBackground(cardBg());
        status.setPadding(dp(10), dp(8), dp(10), dp(8));
        status.setLayoutParams(lp(6, 4));
        root.addView(status);
        dlProgress = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        dlProgress.setMax(100);
        dlProgress.setProgress(0);
        dlProgress.setVisibility(View.GONE);
        android.widget.LinearLayout.LayoutParams pp = new android.widget.LinearLayout.LayoutParams(-1, dp(22));
        pp.topMargin = dp(6);
        dlProgress.setLayoutParams(pp);
        root.addView(dlProgress);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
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
        if (!categories.contains("お気に入り")) { categories.add("お気に入り"); saveCategories(); }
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
        LinearLayout chipRow = null;
        int col = 0;
        for (String cat : categories) {
            if (col % 2 == 0) {
                chipRow = new LinearLayout(this);
                chipRow.setOrientation(LinearLayout.HORIZONTAL);
                chipRow.setLayoutParams(lp(0, 4));
                categoryBar.addView(chipRow);
            }
            col++;
            TextView chip = new TextView(this);
            int n = counts == null ? 0 : counts.getOrDefault(cat, 0);
            chip.setText(cat + "（" + n + "）");
            boolean sel = cat.equals(selectedCategory);
            // v2.40: カテゴリチップは中ピル（高さ28dp・内寄せなし。ビュー自体の高さ＝見た目の高さ）
            if (sel) { chip.setBackground(pillBg(cPrimary())); chip.setTextColor(0xFFFFFFFF); }
            else { chip.setBackground(pillOutline(cBorderBtn())); chip.setTextColor(cText()); }
            chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            chip.setTextSize(14);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setClickable(true);
            chip.setSingleLine(true);
            chip.setPadding(dp(12), dp(2), dp(12), dp(2));
            chip.setOnClickListener(v -> { selectedCategory = cat; refreshList(); });
            chip.setOnLongClickListener(v -> { showCategoryMenu(cat); return true; });
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, dp(28), 1);
            wp.rightMargin = dp(6);
            chip.setLayoutParams(wp);
            chipRow.addView(chip);
        }
        if (chipRow != null && categories.size() % 2 == 1) {
            View spacer = new View(this);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, 1, 1);
            wp.rightMargin = dp(6);
            chipRow.addView(spacer, wp);
        }
        // v2.40: 追加ボタンもカテゴリチップと同じ作り（TextView・高さ28dp・内寄せなし）に統一。
        // 背景はチップの未選択状態と同じものを生成時に決める（生成後に差し替えない）
        TextView add = new TextView(this);
        add.setText("＋ カテゴリ追加");
        add.setBackground(pillOutline(cBorderBtn()));
        add.setTextColor(cText());
        add.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        add.setTextSize(14);
        add.setGravity(android.view.Gravity.CENTER);
        add.setClickable(true);
        add.setSingleLine(true);
        add.setPadding(dp(12), dp(2), dp(12), dp(2));
        add.setOnClickListener(v -> showCategoryEditDialog(null));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, dp(28));
        ap.topMargin = dp(6);
        add.setLayoutParams(ap);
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

    /** 本棚の長押しメニュー: 書籍情報／カテゴリ移動 */
    private void showBookLongMenu(final File f) {
        new android.app.AlertDialog.Builder(this)
            .setTitle(bookLabel(f))
            .setItems(new String[]{"書籍情報を見る", "本棚へ移動"}, (d, which) -> {
                if (which == 0) showWorkInfo(metaWork(f));
                else showMoveDialog(f);
            }).show();
    }

    /** 本棚の本のメタデータ（サイドカー）から Work を作る。保存済み情報を優先し、無ければ長押し時に取得される */
    /** EPUBのタイトルページ（OEBPS/titlepage.xhtml）の文字列を返す。読めなければ空 */
    private String titlePageText(File epub) {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(epub)) {
            java.util.zip.ZipEntry tp = zip.getEntry("OEBPS/titlepage.xhtml");
            if (tp == null) return "";
            try (InputStream in = zip.getInputStream(tp)) {
                return new String(readAll(in), StandardCharsets.UTF_8);
            }
        } catch (Exception e) { return ""; }
    }

    /** 既存EPUBに記録された出典URL（サイドカー優先、無ければタイトルページから） */
    private String storedUrl(File f) {
        File meta = new File(f.getParentFile(), f.getName() + ".json");
        try {
            if (meta.exists()) {
                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                String u = new org.json.JSONObject(json).optString("url", "");
                if (!u.isEmpty()) return u;
            }
        } catch (Exception ignored) {}
        Matcher m = Pattern.compile("https?://(?:ncode|novel18)\\.syosetu\\.com/[^\\s<\"']+|https?://kakuyomu\\.jp/works/\\d+")
            .matcher(titlePageText(f));
        return m.find() ? m.group() : "";
    }

    /** サイドカーが無い本向けに、EPUBのタイトルページから出典URL・作者・サイトを復元する */
    private void fillFromTitlePage(Work w, File f) {
        String text = titlePageText(f);
        if (text.isEmpty()) return;
        if (w.url.isEmpty()) {
            Matcher m = Pattern.compile("https?://(?:ncode|novel18)\\.syosetu\\.com/[^\\s<\"']+|https?://kakuyomu\\.jp/works/\\d+").matcher(text);
            if (m.find()) { w.url = m.group(); w.key = workKey(w.url); }
        }
        if (w.author.isEmpty()) {
            String a = firstGroup(text, "<p class=\"bookauthor\">([^<]+)</p>", "");
            if (!a.isEmpty()) w.author = unescape(a);
        }
        if (w.site.isEmpty()) {
            if (w.url.contains("kakuyomu")) w.site = "カクヨム";
            else if (w.url.contains("syosetu")) w.site = "なろう";
        }
    }

    private Work metaWork(File f) {
        Work w = new Work();
        w.inLib = true; w.libFile = f;
        w.title = f.getName().replaceAll("_\\d{8}-\\d{6}\\.epub$", "").replace(".epub", "");
        File meta = new File(f.getParentFile(), f.getName() + ".json");
        try {
            if (meta.exists()) {
                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                org.json.JSONObject o = new org.json.JSONObject(json);
                if (!o.optString("title").isEmpty()) w.title = o.optString("title");
                w.author = o.optString("author"); w.site = o.optString("site");
                w.url = o.optString("url"); w.key = workKey(w.url);
                w.tags = o.optString("tags"); w.genre = o.optString("genre");
                w.story = o.optString("story"); w.episodes = (int) o.optLong("episodes", 0);
                w.serial = (int) o.optLong("serial", 0);
            }
        } catch (Exception ignored) {}
        if (w.url.isEmpty() || w.author.isEmpty()) fillFromTitlePage(w, f);
        return w;
    }

    private void showMoveDialog(File f) {
        String[] items = categories.toArray(new String[0]);
        new android.app.AlertDialog.Builder(this)
            .setTitle("本棚へ移動")
            .setItems(items, (d, which) -> {
                setCategory(f, items[which]);
                Toast.makeText(this, "「" + items[which] + "」へ移動しました", Toast.LENGTH_SHORT).show();
                refreshList();
            }).show();
    }

    private void refreshList() {
        new Thread(() -> {
            // 相方のいない保存情報を掃除する（アプリ外でEPUBが消えた場合など）。書きかけの一時ファイルはダウンロード中でない時だけ
            try {
                File[] all = bookDir().listFiles();
                if (all != null) for (File x : all) {
                    String n = x.getName();
                    if (n.endsWith(".epub.json") && !new File(bookDir(), n.substring(0, n.length() - 5)).exists()) x.delete();
                    else if (n.endsWith(".epub.tmp") && !running) x.delete();
                }
            } catch (Exception ignored) {}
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
                bookLabels.clear(); bookLabels.addAll(labels);
                if (labels.isEmpty()) bookLabels.add("このカテゴリにはまだ小説がありません");
                if (libraryAdapter != null) libraryAdapter.notifyDataSetChanged();
                // v2.40: 本棚リストは内容なりの高さ（wrap）になったため、expandList で
                // 全行分の高さに広げる必要はなくなった（広げると画面を超えた分に届かなくなる）
                rebuildCategoryBar(counts);
            });
        }).start();
    }

    /** 本棚の1行表示: タイトル + 属性（作者・サイト・話数・推定ページ数・サイズ・保存日） */
    private String bookLabel(File f) {
        String title = f.getName().replaceAll("_\\d{8}-\\d{6}\\.epub$", "").replace(".epub", "");
        String author = "", site = "";
        long episodes = 0, chars = 0;
        File meta = new File(f.getParentFile(), f.getName() + ".json");
        try {
            if (meta.exists()) {
                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                org.json.JSONObject o = new org.json.JSONObject(json);
                author = o.optString("author", "");
                site = o.optString("site", "");
                if (!o.optString("title", "").isEmpty()) title = o.optString("title");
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
            o.put("serial", novel.serial);
            o.put("tags", novel.tags);
            o.put("genre", novel.genre);
            o.put("story", novel.story);
            o.put("chars", chars);
            o.put("savedAt", System.currentTimeMillis());
            File meta = new File(epub.getParentFile(), epub.getName() + ".json");
            try (FileOutputStream fos = new FileOutputStream(meta)) {
                fos.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private void openBook(File f) {
        if (f == null || !f.exists()) {
            Toast.makeText(this, "ファイルが見つかりません（アプリの外で削除された可能性があります）", Toast.LENGTH_LONG).show();
            refreshList();
            return;
        }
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

    private void setProgress(int cur, int total) {
        dlProgCur = cur; dlProgTotal = total;
        runOnUiThread(() -> {
            if (dlProgress == null) return;
            dlProgress.setVisibility(View.VISIBLE);
            dlProgress.setMax(Math.max(total, 1));
            dlProgress.setProgress(cur);
        });
        if (dlCurrent != null) updateQueueProgress();
    }

    private void hideProgress() {
        runOnUiThread(() -> { if (dlProgress != null) dlProgress.setVisibility(View.GONE); });
    }

    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }

    /** v2.5: 「ダウンロードしてEPUB保存」ボタン。対象が選ばれていればその作品を、
        そうでなければ入力されたURLの作品を、ダウンロードキューへ追加する */
    private void startDownload() {
        String url = urlInput.getText().toString().trim();
        if (url.isEmpty()) { Toast.makeText(this, "URLを入力してください", Toast.LENGTH_SHORT).show(); return; }
        if (dlTarget != null && url.equals(dlTarget.url)) { enqueueDownload(dlTarget); return; }
        Work w = new Work();
        w.url = url;
        w.key = workKey(url);
        enqueueDownload(w);
    }

    private String dlKeyOf(Work w) {
        return w.key != null && !w.key.isEmpty() ? w.key : workKey(w.url);
    }

    private String dlLabel(Work w) {
        return w.title != null && !w.title.isEmpty() ? w.title : w.url;
    }

    /** v2.5: 作品をダウンロードキューへ追加する。すでに処理中・待ちの作品は追加せず知らせる */
    private void enqueueDownload(Work w) {
        if (w == null || w.url == null || w.url.isEmpty()) {
            Toast.makeText(this, "URLがありません", Toast.LENGTH_SHORT).show();
            return;
        }
        String key = dlKeyOf(w);
        synchronized (dlQueue) {
            if (dlCurrent != null && key.equals(dlKeyOf(dlCurrent))) {
                Toast.makeText(this, "すでにダウンロード中です: " + dlLabel(w), Toast.LENGTH_SHORT).show();
                return;
            }
            for (Work q : dlQueue) {
                if (key.equals(dlKeyOf(q))) {
                    Toast.makeText(this, "すでにキューに入っています: " + dlLabel(w), Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            dlQueue.add(w);
        }
        Toast.makeText(this, "キューに追加しました: " + dlLabel(w), Toast.LENGTH_SHORT).show();
        updateQueueInfo();
        startQueueIfNeeded();
    }

    /** v2.51: 「処理中: タイトル（n/全話）」の文字 */
    private String queueCurrentText() {
        StringBuilder sb = new StringBuilder();
        sb.append("処理中: ").append(dlLabel(dlCurrent));
        if (dlProgTotal > 0)
            sb.append("（").append(dlProgCur).append("/").append(dlProgTotal).append("話）");
        return sb.toString();
    }

    /** v2.51: キューの文字表示（状態表示と、一覧の処理中行）だけを更新する。UIスレッドで呼ぶこと */
    private void refreshQueueTexts() {
        if (queueInfo == null) return;
        int waiting;
        synchronized (dlQueue) { waiting = dlQueue.size(); }
        if (dlCurrent == null && waiting == 0) {
            queueInfo.setVisibility(View.GONE);
        } else {
            StringBuilder sb = new StringBuilder();
            if (dlCurrent != null) sb.append(queueCurrentText());
            if (waiting > 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("待ち: ").append(waiting).append("件");
            }
            queueInfo.setText(sb.toString());
            queueInfo.setVisibility(View.VISIBLE);
        }
        if (queueCurrentRow != null && dlCurrent != null)
            queueCurrentRow.setText(queueCurrentText());
    }

    /** v2.5: キューの状態表示（処理中: タイトル（n/全話）／待ち: N件）を更新する
        v2.51: キューの中身の一覧も合わせて作り直す */
    private void updateQueueInfo() {
        runOnUiThread(() -> {
            refreshQueueTexts();
            rebuildQueueList();
        });
    }

    /** v2.51: 話数プログレスだけをキュー表示へ反映する（一覧は作り直さない） */
    private void updateQueueProgress() {
        runOnUiThread(() -> refreshQueueTexts());
    }

    /** v2.51: キューの中身の一覧を作り直す。UIスレッドで呼ぶこと。
        先頭に処理中、続いて待ちを順番に並べ、待ちには1件ずつの取り消しを付ける。
        キューが空なら一覧は出さない */
    private void rebuildQueueList() {
        if (queueListBox == null) return;
        queueListBox.removeAllViews();
        queueCurrentRow = null;
        List<Work> waiting;
        synchronized (dlQueue) { waiting = new ArrayList<>(dlQueue); }
        if (dlCurrent == null && waiting.isEmpty()) {
            queueListBox.setVisibility(View.GONE);
            return;
        }
        queueListBox.setVisibility(View.VISIBLE);
        if (dlCurrent != null) {
            TextView row = new TextView(this);
            row.setText(queueCurrentText());
            row.setTextSize(15); row.setTextColor(cText());
            row.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            row.setPadding(0, dp(4), 0, dp(4));
            queueCurrentRow = row;
            queueListBox.addView(row);
        }
        int n = 0;
        for (Work w : waiting) {
            n++;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            t.setText("待ち " + n + "　" + dlLabel(w));
            t.setTextSize(15); t.setTextColor(cText());
            t.setPadding(0, dp(4), 0, dp(4));
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(t);
            TextView cancel = actionRect("✕ 取り消し");
            final Work target = w;
            cancel.setOnClickListener(v -> cancelQueueItem(target));
            row.addView(cancel);
            queueListBox.addView(row);
        }
    }

    /** v2.51: 待ちの作品を1件だけキューから外す（処理中の作品は対象外。
        止めるときは従来の全体「中止」ボタンを使う） */
    private void cancelQueueItem(Work w) {
        boolean removed;
        synchronized (dlQueue) { removed = dlQueue.remove(w); }
        if (!removed) return;
        Toast.makeText(this, "キューから取り消しました: " + dlLabel(w), Toast.LENGTH_SHORT).show();
        updateQueueInfo();
    }

    private void acquireWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) return;
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "NovelReader:download");
            wakeLock.acquire(60 * 60 * 1000L);
        } catch (Exception ignored) {}
    }

    /** v2.5: キュー処理スレッドを起動する（すでに動いていれば何もしない）。
        WakeLock と画面ONはキューの処理が続く間だけ保持し、空になったら解放する。
        アプリを閉じたらキューは止まる（常駐はしない） */
    private void startQueueIfNeeded() {
        synchronized (dlQueue) {
            if (running) return;
            running = true;
        }
        dlCancel = false;
        runOnUiThread(() -> {
            if (cancelBtn != null) { cancelBtn.setVisibility(View.VISIBLE); cancelBtn.setEnabled(true); }
            // ダウンロードを始めたら「読む」ボタンは非アクティブに戻す（完了した作品ごとに新しい本で有効化される）
            if (readBtn != null) { readBtn.setEnabled(false); readBtn.setAlpha(0.35f); }
        });
        // ダウンロード中は画面を消さず、BOOXのフリーズ対象になりにくくする
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        acquireWakeLock();
        new Thread(() -> {
            try {
                while (true) {
                    if (dlCancel) break;
                    Work w;
                    synchronized (dlQueue) { w = dlQueue.poll(); }
                    if (w == null) break;
                    dlCurrent = w;
                    dlProgCur = 0; dlProgTotal = 0;
                    updateQueueInfo();
                    acquireWakeLock(); // 長いキューで制限時間が切れていたら取り直す
                    downloadOne(w.url);
                    dlCurrent = null;
                    updateQueueInfo();
                }
            } finally {
                dlCurrent = null;
                synchronized (dlQueue) { dlQueue.clear(); }
                hideProgress();
                runOnUiThread(() -> { if (cancelBtn != null) cancelBtn.setVisibility(View.GONE); });
                running = false;
                runOnUiThread(() -> getWindow().clearFlags(
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
                try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
                catch (Exception ignored) {}
                updateQueueInfo();
            }
        }).start();
    }

    /** v2.5: 1作品分のダウンロード本体（従来の startDownload の中身）。
        取得・EPUB作成・保存・検証・履歴登録・新着バッジ消去までを行い、
        完了したら「読む」ボタンの対象をこの作品に更新する */
    private void downloadOne(String url) {
        final int maxEp = 0; // 常に全話取得
        try {
                Novel novel = downloadNovel(url, maxEp);
                // NeoReaderが同じパスのEPUBをキャッシュするため、保存ごとに新しいファイル名にする
                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.JAPAN)
                    .format(new java.util.Date());
                String base = sanitize(novel.title);
                File out = new File(bookDir(), base + "_" + stamp + ".epub");
                File[] olds = bookDir().listFiles((d, n) ->
                    n.equals(base + ".epub") || (n.startsWith(base + "_") && n.endsWith(".epub")));
                // 同じタイトルの別作品を消さないよう、出典URLが一致するものだけを旧版とみなす（確かめられないものは消さない）
                List<File> sameWork = new ArrayList<>();
                if (olds != null) for (File f : olds) {
                    String u = storedUrl(f);
                    if (!u.isEmpty() && workKey(u).equals(workKey(novel.sourceUrl))) sameWork.add(f);
                }
                boolean existed = !sameWork.isEmpty();
                String oldCategory = null;
                if (existed) {
                    String c = loadAssignments().optString(sameWork.get(0).getName(), "");
                    if (categories.contains(c)) oldCategory = c;
                }
                File tmpOut = new File(bookDir(), base + ".epub.tmp");
                writeEpub(novel, tmpOut);
                if (!tmpOut.renameTo(out))
                    throw new Exception("EPUBの保存に失敗しました");
                for (File f : sameWork) {
                    f.delete();
                    new File(f.getAbsolutePath() + ".json").delete();
                }
                if (oldCategory != null) setCategory(out, oldCategory);
                writeMeta(novel, out);
                // v2.3: 再ダウンロード（最新化）したら、その作品の新着バッジは消える
                try {
                    if (loadUpdBadgeMap().remove(workKey(novel.sourceUrl)) != null) saveUpdBadgeMap();
                } catch (Exception ignored) {}
                try {
                    Work hw = new Work();
                    hw.title = novel.title; hw.author = novel.author; hw.site = novel.site;
                    hw.url = novel.sourceUrl; hw.key = workKey(novel.sourceUrl);
                    hw.tags = novel.tags; hw.genre = novel.genre; hw.story = novel.story;
                    hw.episodes = novel.episodes.size();
                    addHistory(hw, "お気に入り".equals(categoryOf(out)), "epub");
                } catch (Exception ignored) {}
                String verify = verifyEpub(out, novel.episodes.size());
                lastDownloaded = out;
                setStatus("完了: " + novel.title + "（" + novel.episodes.size() + "話）"
                    + (existed ? "\n同じタイトルがあったので上書き保存しました" : "")
                    + "\n" + verify
                    + "\n「ダウンロードした本を読む」か本棚から開けます");
                runOnUiThread(() -> {
                    refreshList();
                    readBtn.setEnabled(true);
                    readBtn.setAlpha(1f);
                    readBtn.setText("読む：" + novel.title);
                });
            } catch (OutOfMemoryError e) {
                setStatus("失敗: メモリ不足です。話数が多い作品で起きることがあります。もう一度お試しください");
            } catch (Exception e) {
                setStatus("失敗: " + e.getMessage());
            } finally {
                hideProgress();
                if (tmpDir != null) {
                    File[] fs = tmpDir.listFiles();
                    if (fs != null) for (File f : fs) f.delete();
                }
            }
    }

    private void selectSearchResult(int pos) {
        if (pos < 0 || pos >= resultWorks.size()) return;
        selectedResult = pos;
        resultAdapter.notifyDataSetChanged();
        snapListHeight(resultView, 4);
        Work w = resultWorks.get(pos);
        urlInput.setText(w.url);
        showDownloadTarget(w);
        if (findScroll != null)
            findScroll.post(() -> findScroll.smoothScrollBy(0, dp(500)));
        setStatus("選択: " + w.title + "\n「ダウンロードしてEPUB保存」を押してください（全話取得します）");
    }

    private void showDownloadTarget(Work w) {
        if (targetInfo == null) return;
        dlTarget = w;
        StringBuilder t = new StringBuilder("選択中: ").append(w.title);
        StringBuilder a = new StringBuilder();
        if (!w.author.isEmpty()) a.append(w.author).append(" ・ ");
        if (!w.site.isEmpty()) a.append(w.site);
        if (w.episodes > 0) a.append(" ・ 全").append(w.episodes).append("話");
        if (a.length() > 0) t.append("\n").append(a);
        t.append("\nこの作品をダウンロードします");
        targetInfo.setText(t.toString());
    }

    /** タイトル長押し: 作品情報（あらすじ・タグ等）をポップアップ表示 */
    private void showWorkInfo(final Work w) {
        if ((w.story.isEmpty() && w.tags.isEmpty())) {
            Toast.makeText(this, "作品情報を取得しています…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                try {
                    Work m = fetchWorkMeta(w.url);
                    if (m != null) {
                        w.story = m.story; w.tags = m.tags; w.genre = m.genre;
                        if (w.author.isEmpty()) w.author = m.author;
                        if (w.episodes == 0) w.episodes = m.episodes;
                    }
                } catch (Exception ignored) {}
                runOnUiThread(() -> showWorkInfoDialog(w));
            }).start();
        } else showWorkInfoDialog(w);
    }

    /** 本棚の本を削除する（確認ダイアログ付き）。EPUBと保存情報を消し、読書一覧の記録は残す */
    private void confirmDeleteBook(Work w, android.app.AlertDialog infoDlg) {
        File f = w.libFile;
        if (f == null) return;
        new android.app.AlertDialog.Builder(this)
            .setTitle("この本を削除しますか？")
            .setMessage("『" + w.title + "』のEPUBを削除します。\n読書一覧の記録は残るので、あとからまたダウンロードできます。")
            .setPositiveButton("削除する", (d, which) -> {
                boolean ok = f.delete();
                new File(f.getAbsolutePath() + ".json").delete();
                try {
                    org.json.JSONObject o = loadAssignments();
                    if (o.has(f.getName())) {
                        o.remove(f.getName());
                        prefs().edit().putString("assignments", o.toString()).apply();
                    }
                } catch (Exception ignored) {}
                if (f.equals(lastDownloaded)) {
                    lastDownloaded = null;
                    readBtn.setEnabled(false);
                    readBtn.setAlpha(0.35f);
                    readBtn.setText("ダウンロードした本を読む");
                }
                if (infoDlg != null) infoDlg.dismiss();
                Toast.makeText(this, ok ? "削除しました" : "削除できませんでした", Toast.LENGTH_SHORT).show();
                refreshList();
                reloadHistory();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    /** v2.2: 読書一覧のカテゴリを選ぶダイアログ（未分類＋既存カテゴリ＋新規作成） */
    private void showListCatChooser(final Work w) {
        List<String> labels = new ArrayList<>();
        labels.add("未分類");
        labels.addAll(loadListCats());
        labels.add("＋新規作成");
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリを変更")
            .setItems(labels.toArray(new String[0]), (d, which) -> {
                if (which == 0) {
                    setHistoryCat(w, "");
                    afterListChange();
                    Toast.makeText(this, "カテゴリを「未分類」にしました", Toast.LENGTH_SHORT).show();
                } else if (which == labels.size() - 1) {
                    final EditText input = new EditText(this);
                    input.setSingleLine(true);
                    input.setHint("カテゴリ名");
                    styleInput(input);
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("カテゴリを新規作成")
                        .setView(input)
                        .setPositiveButton("作成して設定", (d2, w2) -> {
                            String name = input.getText().toString().trim();
                            if (name.isEmpty()) return;
                            setHistoryCat(w, name);
                            afterListChange();
                            Toast.makeText(this, "カテゴリを「" + name + "」にしました", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("キャンセル", null)
                        .show();
                } else {
                    setHistoryCat(w, labels.get(which));
                    afterListChange();
                    Toast.makeText(this, "カテゴリを「" + labels.get(which) + "」にしました", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    /** v2.2: 読書一覧から削除する確認ダイアログ（EPUBは消えないことを明記） */
    private void confirmRemoveFromList(final Work w) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("一覧から削除")
            .setMessage("『" + w.title + "』を読書一覧から削除します。\n"
                + "保存済みのEPUBは消えません。\n"
                + "削除した作品は、検索結果やおすすめに再び出るようになります。")
            .setPositiveButton("削除", (d, which) -> {
                removeHistory(w.key);
                afterListChange();
                Toast.makeText(this, "読書一覧から削除しました", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    /** v2.2: 読書一覧の変更後に画面側を追随させる
        v2.41: 再読み込みの前後でアンカーを保持し、見ていた場所が飛ばないようにする */
    private void afterListChange() {
        pendingHistAnchor = captureAnchor(histListView, historyWorks);
        rebuildHistGenreBar();
        reloadHistory();
        rebuildRecommendHeader();
    }

    private void showWorkInfoDialog(Work w) {
        StringBuilder meta = new StringBuilder();
        // v2.2: 読書一覧のカテゴリと状態も出す（履歴に無ければ作品側の値・既定値）
        final org.json.JSONObject he = historyEntry(w.key);
        String listCat = he != null ? he.optString("cat") : w.cat;
        int hStatus = he != null ? he.optInt("status", 0) : w.status;
        boolean hAnime = he != null ? he.optBoolean("anime", false) : w.anime;
        boolean hEver = he != null ? he.optBoolean("everRead", false) : w.everRead;
        boolean hFav = he != null ? he.optBoolean("fav", false) : w.fav;
        meta.append("カテゴリ: ").append(listCat.isEmpty() ? "未分類" : listCat).append("\n");
        StringBuilder stx = new StringBuilder(statusLabel(hStatus, hEver));
        if (hAnime) stx.append(" ・ アニメ視聴済み");
        if (hFav) stx.append(" ・ お気に入り");
        meta.append("状態: ").append(stx).append("\n");
        if (w.libFile != null) meta.append("本棚: ").append(categoryOf(w.libFile)).append("\n");
        if (!w.author.isEmpty()) meta.append("作者: ").append(w.author).append("\n");
        if (!w.site.isEmpty()) meta.append("サイト: ").append(w.site).append("\n");
        if (!w.genre.isEmpty()) meta.append("ジャンル: ").append(w.genre).append("\n");
        if (w.episodes > 0) meta.append("話数: 全").append(w.episodes).append("話\n");
        if (!w.tags.isEmpty()) meta.append("タグ: ").append(w.tags);
        LinearLayout dlgBox = new LinearLayout(this);
        dlgBox.setOrientation(LinearLayout.VERTICAL);
        dlgBox.setPadding(dp(24), dp(8), dp(24), dp(0));
        if (meta.length() > 0) {
            TextView mt = new TextView(this);
            mt.setText(meta.toString().trim());
            mt.setTextSize(15); mt.setTextColor(cText());
            mt.setGravity(android.view.Gravity.CENTER);
            dlgBox.addView(mt);
        }
        if (!w.story.isEmpty()) {
            // あらすじ以下は左寄せ（中央寄せは読みにくいため。野中さんの指定）
            TextView st = new TextView(this);
            st.setText("あらすじ:\n" + w.story);
            st.setTextSize(15); st.setTextColor(cText());
            st.setGravity(android.view.Gravity.START);
            st.setPadding(0, dp(12), 0, 0);
            dlgBox.addView(st);
        }
        if (meta.length() == 0 && w.story.isEmpty()) {
            TextView nt = new TextView(this);
            nt.setText("情報がありません");
            nt.setTextSize(15); nt.setTextColor(cText());
            nt.setGravity(android.view.Gravity.CENTER);
            dlgBox.addView(nt);
        }
        final android.app.AlertDialog[] infoDlg = new android.app.AlertDialog[1];
        if (w.libFile != null) {
            Button delBtn = new Button(this);
            delBtn.setText("この本を削除");
            delBtn.setTextSize(15);
            styleOutlineBtn(delBtn);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(16);
            delBtn.setLayoutParams(dlp);
            delBtn.setOnClickListener(v -> confirmDeleteBook(w, infoDlg[0]));
            dlgBox.addView(delBtn);
        }
        // v2.2: 読書一覧のカテゴリ変更・一覧からの削除
        Button chCatBtn = new Button(this);
        chCatBtn.setText("カテゴリを変更");
        chCatBtn.setTextSize(15);
        styleOutlineBtn(chCatBtn);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(16);
        chCatBtn.setLayoutParams(clp);
        chCatBtn.setOnClickListener(v -> { if (infoDlg[0] != null) infoDlg[0].dismiss(); showListCatChooser(w); });
        dlgBox.addView(chCatBtn);
        if (he != null) {
            Button delHistBtn = new Button(this);
            delHistBtn.setText("一覧から削除");
            delHistBtn.setTextSize(15);
            styleOutlineBtn(delHistBtn);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = dp(8);
            delHistBtn.setLayoutParams(hlp);
            delHistBtn.setOnClickListener(v -> { if (infoDlg[0] != null) infoDlg[0].dismiss(); confirmRemoveFromList(w); });
            dlgBox.addView(delHistBtn);
        }
        ScrollView dlgScroll = new ScrollView(this);
        dlgScroll.addView(dlgBox);
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this)
            .setTitle(w.title)
            .setView(dlgScroll)
            .setPositiveButton("閉じる", null);
        if (!w.inLib && !w.url.isEmpty()) {
            b.setNeutralButton("選択する", (d, which) -> {
                if (resultWorks.contains(w)) selectSearchResult(resultWorks.indexOf(w));
                else selectRecResult(w);
            });
        }
        if (w.libFile != null) {
            b.setNegativeButton("本棚へ移動", (d, which) -> showMoveDialog(w.libFile));
        }
        if (w.libFile != null && !w.url.isEmpty()) {
            b.setNeutralButton("最新化する", (d, which) -> {
                urlInput.setText(w.url);
                showDownloadTarget(w);
                showScreen(findScreen);
                scrollToDownload();
                setStatus("選択: " + w.title + "\n本棚にある作品ですが、そのままダウンロードすると最新化されます（古いEPUBは新しいものに置き換わります）");
            });
        }
        infoDlg[0] = b.create();
        infoDlg[0].show();
    }

    private void selectRecResult(Work w) {
        urlInput.setText(w.url);
        showDownloadTarget(w);
        showScreen(findScreen);
        scrollToDownload();
        setStatus("選択: " + w.title + "\n「ダウンロードしてEPUB保存」を押してください（全話取得します）");
    }

    private void startSearch(boolean narou) {
        String kw = searchInput.getText().toString().trim();
        if (kw.isEmpty()) { Toast.makeText(this, "キーワードを入力してください", Toast.LENGTH_SHORT).show(); return; }
        lastSearchKw = kw;
        if (histHitChip != null) histHitChip.setVisibility(View.GONE);
        setStatus((narou ? "なろう" : "カクヨム") + "で検索中…");
        new Thread(() -> {
            try {
                List<Work> results = narou ? searchNarou(kw, orderIdx, genreIdx, statusIdx)
                                           : searchKakuyomu(kw, orderIdx, genreIdx, statusIdx);
                java.util.Set<String> hist = knownKeys();
                List<Work> filtered = new ArrayList<>();
                int skipped = 0, ngSkipped = 0;
                for (Work w : results) {
                    if (hist.contains(w.key)) skipped++;
                    else if (isNgExcluded(w)) ngSkipped++;
                    else filtered.add(w);
                }
                final int sk = skipped;
                final int ngSk = ngSkipped;
                final int hits = countHistoryHits(kw);
                java.util.Set<String> fk = favKeys();
                for (Work w : filtered) w.fav = fk.contains(w.key);
                runOnUiThread(() -> {
                    resultWorks.clear(); resultWorks.addAll(filtered);
                    selectedResult = -1;
                    resultAdapter.notifyDataSetChanged();
                    snapListHeight(resultView, 4);
                    if (histHitChip != null) {
                        if (hits > 0) {
                            histHitChip.setText("読書一覧にも " + hits + "件 あります");
                            histHitChip.setVisibility(View.VISIBLE);
                        } else histHitChip.setVisibility(View.GONE);
                    }
                    setStatus(filtered.isEmpty() ? "見つかりませんでした（読書一覧にある作品は除いています）" :
                        filtered.size() + "件見つかりました" + (sk > 0 ? "（読書一覧にある" + sk + "件を除きました）" : "")
                        + (ngSk > 0 ? "（除外カテゴリの" + ngSk + "件を除きました）" : "")
                        + "。↓ボタンでダウンロード、ピルで読書一覧に登録できます");
                });
            } catch (Exception e) {
                setStatus("検索失敗: " + e.getMessage());
            }
        }).start();
    }

    /** v2.5: キーワードが読書一覧（履歴データ）のタイトル・作者に部分一致する件数。
        判定は読書一覧の検索（histFilterMatch のクエリ部分）と同じ contains 規則 */
    private int countHistoryHits(String kw) {
        if (kw == null || kw.isEmpty()) return 0;
        int n = 0;
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optString("title").contains(kw) || o.optString("author").contains(kw)) n++;
            }
        } catch (Exception ignored) {}
        return n;
    }

    /** v2.5: チップのタップ先。状態・カテゴリのフィルタを「すべて」に戻し、
        読書一覧の検索欄にキーワードを入れた状態で読書一覧タブを開く */
    private void jumpToHistoryResults() {
        String kw = lastSearchKw;
        if (kw == null || kw.isEmpty()) return;
        histStatusFilter = -1;
        histCatFilter = null;
        rebuildHistFavBar();
        rebuildHistGenreBar();
        if (histSearchInput != null) {
            // テキスト変更のウォッチャーが histQuery の更新と絞り込みを行う
            histSearchInput.setText(kw);
        } else {
            histQuery = kw;
            applyHistoryFilter();
        }
        showScreen(historyScreen);
    }

    /** なろう公式APIで検索。戻り値: Work のリスト（タグ・あらすじ付き）
        v2.42: 取得上限を lim=30 → lim=100 に増やした（差し引きは取得後に効く） */
    private List<Work> searchNarou(String kw, int oi, int gi, int si) throws Exception {
        String q = java.net.URLEncoder.encode(kw, "UTF-8");
        StringBuilder u = new StringBuilder("https://api.syosetu.com/novelapi/api/?out=json&lim=100&of=t-n-w-s-k-g-ga-e-nt-f&word=").append(q);
        if (!ORDER_NAROU[oi].isEmpty()) u.append("&order=").append(ORDER_NAROU[oi]);
        if (!GENRE_NAROU[gi].isEmpty()) u.append("&").append(GENRE_NAROU[gi]);
        if (!STATUS_NAROU[si].isEmpty()) u.append("&type=").append(STATUS_NAROU[si]);
        String json = fetch(u.toString());
        List<Work> out = new ArrayList<>();
        org.json.JSONArray arr = new org.json.JSONArray(json);
        for (int i = 1; i < arr.length(); i++) {
            org.json.JSONObject o = arr.getJSONObject(i);
            Work w = new Work();
            // v2.42: API の JSON は &#39; 等のエスケープを含むことがあるので unescape する
            w.title = unescape(o.optString("title", "無題"));
            String ncode = o.optString("ncode", "").toLowerCase();
            w.author = unescape(o.optString("writer", ""));
            w.site = "なろう";
            w.url = "https://ncode.syosetu.com/" + ncode + "/";
            w.key = "narou:" + ncode;
            w.story = unescape(o.optString("story", ""));
            w.tags = unescape(o.optString("keyword", ""));
            w.genre = narouGenreName(o.optInt("genre", 0));
            w.episodes = o.optInt("general_all_no", 0);
            // v2.51: ブックマーク数（人気順の並べ替え用。表示には使わない）
            w.favCnt = o.optInt("favnovelcnt", o.optInt("fav_novel_cnt", 0));
            w.serial = narouSerial(o.optInt("novel_type", 0), o.optInt("end", -1));
            if (ncode.isEmpty()) continue;
            out.add(w);
        }
        return out;
    }

    private String narouGenreName(int g) {
        switch (g) {
            case 101: return "異世界（恋愛）"; case 102: return "現実世界（恋愛）";
            case 201: return "ハイファンタジー"; case 202: return "ローファンタジー";
            case 301: return "純文学"; case 302: return "ヒューマンドラマ";
            case 303: return "歴史"; case 304: return "推理"; case 305: return "ホラー";
            case 306: return "アクション"; case 307: return "コメディー";
            case 401: return "VRゲーム"; case 402: return "宇宙";
            case 403: return "空想科学"; case 404: return "パニック";
            default:
                if (g >= 100 && g < 200) return "恋愛";
                if (g >= 200 && g < 300) return "ファンタジー";
                if (g >= 300 && g < 400) return "文芸";
                if (g >= 400 && g < 500) return "SF";
                return "";
        }
    }

    /** カクヨム検索ページを解析。戻り値: Work のリスト
        v2.42: 上限を20件→40件にし、1ページ目を取り切っても上限に届かない場合は
        2ページ目（&page=2）も取得して続ける。重複は seen で除き、そのページで
        新しい作品が無ければ止める */
    private List<Work> searchKakuyomu(String kw, int oi, int gi, int si) throws Exception {
        String q = java.net.URLEncoder.encode(kw, "UTF-8");
        StringBuilder u = new StringBuilder("https://kakuyomu.jp/search?q=").append(q);
        if (!ORDER_KAKU[oi].isEmpty()) u.append("&order=").append(ORDER_KAKU[oi]);
        if (!GENRE_KAKU[gi].isEmpty()) u.append("&genre_name=").append(GENRE_KAKU[gi]);
        if (!STATUS_KAKU[si].isEmpty()) u.append("&serial_status=").append(STATUS_KAKU[si]);
        List<Work> out = new ArrayList<>();
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        Pattern pat = Pattern.compile(
            "href=\"/works/(\\d+)\" class=\"[^\"]*hoverblue[^\"]*\">([^<]+)</a>");
        for (int pg = 1; pg <= 2 && out.size() < 40; pg++) {
            String page = fetch(pg == 1 ? u.toString() : u.toString() + "&page=" + pg);
            int before = out.size();
            Matcher m = pat.matcher(page);
            while (m.find() && out.size() < 40) {
                String id = m.group(1);
                String t = unescape(m.group(2)).trim();
                if (t.isEmpty() || !seen.add(id)) continue;
                Work w = new Work();
                w.title = t; w.site = "カクヨム";
                w.url = "https://kakuyomu.jp/works/" + id;
                w.key = "kakuyomu:" + id;
                out.add(w);
            }
            if (out.size() == before) break; // このページで新しい作品が無ければ止める
        }
        return out;
    }

    private String unescape(String s) {
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'")
                .replace("&#039;", "'").replace("&apos;", "'").replace("&nbsp;", " ");
    }

    static class Episode { String title; String html; File tmp; long chars; }
    static class Novel { String title = "無題"; String author = ""; String site = ""; String sourceUrl = ""; String tags = ""; String genre = ""; String story = ""; int serial = 0; List<Episode> episodes = new ArrayList<>(); }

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
        novel.title = unescape(firstGroup(index, "<title>([^<]+)</title>", "無題")).trim();
        try {
            String mj = fetch("https://api.syosetu.com/novelapi/api/?out=json&of=t-w-s-k-g-e-nt&ncode=" + ncode);
            org.json.JSONArray ma = new org.json.JSONArray(mj);
            if (ma.length() > 1) {
                org.json.JSONObject mo = ma.getJSONObject(1);
                // v2.42: API の JSON はエスケープを含むことがあるので unescape する
                novel.story = unescape(mo.optString("story", ""));
                novel.tags = unescape(mo.optString("keyword", ""));
                novel.genre = narouGenreName(mo.optInt("genre", 0));
                novel.serial = narouSerial(mo.optInt("novel_type", 0), mo.optInt("end", -1));
            }
        } catch (Exception ignored) {}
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
            setProgress(i, nums.size());
            if (dlCancel) throw new Exception("ダウンロードを中止しました");
            String page = fetch(host + "/" + ncode + "/" + num + "/");
            Episode ep = new Episode();
            ep.title = unescape(stripTags(firstGroup(page, "p-novel__title[^>]*>(.*?)</", "第" + num + "話"))).trim();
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
        fillKakuyomuMeta(novel, index, workId);
        String og = firstGroup(index, "property=\"og:title\" content=\"([^\"]+)\"", "無題");
        novel.title = unescape(og).replaceAll("\\s*-\\s*カクヨム$", "").replaceAll("（[^）]*）$", "").trim();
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
            setProgress(i, ids.size());
            if (dlCancel) throw new Exception("ダウンロードを中止しました");
            String page = fetch("https://kakuyomu.jp/works/" + workId + "/episodes/" + id);
            Episode ep = new Episode();
            ep.title = unescape(stripTags(firstGroup(page, "widget-episodeTitle[^>]*>(.*?)</", "第" + i + "話"))).trim();
            if (ep.title.isEmpty()) ep.title = "第" + i + "話";
            String body = firstGroup(page, "(?s)widget-episodeBody[^>]*>(.*?)</div>\\s*</div>", "");
            ep.html = cleanHtml(body);
            offload(ep);
            novel.episodes.add(ep);
            Thread.sleep(300);
        }
        return novel;
    }

    /** HTTPエラー（サーバーが応答したもの）。4xxは再試行しても直らないので即失敗にする */
    private static class HttpStatusException extends Exception {
        final int code;
        HttpStatusException(int code, String url) { super("HTTP " + code + " " + url); this.code = code; }
    }

    private String fetch(String url) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) NovelReader/0.1");
                c.setConnectTimeout(15000); c.setReadTimeout(30000);
                int code = c.getResponseCode();
                if (code >= 400) throw new HttpStatusException(code, url);
                try (InputStream in = c.getInputStream();
                     BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder(); String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                    return sb.toString();
                }
            } catch (Exception e) {
                if (e instanceof HttpStatusException && ((HttpStatusException) e).code < 500) throw e;
                if (dlCancel) throw e;
                last = e;
                if (attempt < 5) { setStatus("通信を再試行しています " + attempt + "/5 …"); Thread.sleep(2000L * attempt); }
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
        // ルビの<rp>（括弧のフォールバック）は中身ごと除去する。タグだけ消すと（ ）が本文に残ってしまう
        h = h.replaceAll("(?is)<rp[^>]*>.*?</rp>", "");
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
        // 本文中の半角 < > は実体参照で届くので、縦書き用の字形に置き換える（全角＜＞は fullwidthDigits 側で変換）
        h = h.replace("&lt;", "\uFE3F").replace("&gt;", "\uFE40");
        // 縦書きで横向きのまま表示されてしまう記号を、縦書き用の字形に置き換える（NeoReaderが回転してくれないため）
        h = h.replace('\u2026', '\uFE19').replace('\u2015', '\uFE31').replace('\u2014', '\uFE31')
             .replace('\u2022', '\u30FB').replace('\uFF71', '\u30FB');
        return fullwidthDigits(h);
    }

    /** 半角数字を全角に（縦書きで横倒しにならないように） */
    private String fullwidthDigits(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= '0' && c <= '9') sb.append((char) ('０' + (c - '0')));
            // ＜＞は縦書きで回転しないので、縦書き用の字形に置き換える（タイトルページ・目次・本文の共通経路）
            else if (c == '＜') sb.append('\uFE3F');
            else if (c == '＞') sb.append('\uFE40');
            else sb.append(c);
        }
        return sb.toString();
    }

    private String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    // ================= v4.0 おすすめ・履歴・AI =================

    private String workKey(String url) {
        if (url == null) return "";
        Matcher m = Pattern.compile("syosetu\\.com/(n[0-9a-z]+)", Pattern.CASE_INSENSITIVE).matcher(url);
        if (m.find()) return "narou:" + m.group(1).toLowerCase();
        m = Pattern.compile("kakuyomu\\.jp/works/(\\d+)").matcher(url);
        if (m.find()) return "kakuyomu:" + m.group(1);
        return url;
    }

    // ---- 読書一覧（履歴。SharedPreferencesにJSON配列で保存） ----
    private org.json.JSONArray loadHistory() {
        org.json.JSONArray h;
        try { h = new org.json.JSONArray(prefs().getString("history", "[]")); }
        catch (Exception e) { return new org.json.JSONArray(); }
        // v2.2 移行: 新フィールド（status/anime/cat/everRead）が無い要素に初回だけ付与する
        try {
            boolean changed = false;
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.has("status")) continue;
                int st;
                if (o.optBoolean("fav", false)) st = 0;
                else if ("search".equals(o.optString("source"))) st = 3; // 既読ボタンで登録されたもの
                else st = 0;
                o.put("status", st);
                o.put("anime", false);
                o.put("everRead", st == 3);
                o.put("cat", o.optString("genre"));
                changed = true;
            }
            if (changed) saveHistory(h);
        } catch (Exception ignored) {}
        return h;
    }

    // ---- v2.2: 読書一覧の状態・カテゴリ ----
    static final String[] LIST_STATUS_NAMES = {"未読", "予定", "読書中", "既読", "中断", "対象外"};
    // v2.3: 保留は新コード6（既存コード0〜5は壊さない）。選択ダイアログとフィルタの表示順は
    // 未読・予定・保留・読書中・既読・中断・対象外
    static final int[] LIST_STATUS_ORDER = {0, 1, 6, 2, 3, 4, 5};

    /** 状態の表示名（予定＋既読経験ありは「再読予定」） */
    private String statusLabel(int status, boolean everRead) {
        if (status == 1 && everRead) return "再読予定";
        if (status == 6) return "保留";
        if (status < 0 || status >= LIST_STATUS_NAMES.length) return LIST_STATUS_NAMES[0];
        return LIST_STATUS_NAMES[status];
    }
    private String statusLabel(Work w) { return statusLabel(w.status, w.everRead); }

    /** v2.3: 連載状態の表示名（0=不明は何も出さない） */
    private String serialLabel(int serial) {
        switch (serial) {
            case 1: return "連載中";
            case 2: return "完結";
            case 3: return "短編";
            default: return "";
        }
    }

    /** v2.3: なろうAPIの novel_type / end から連載状態コード（0不明 1連載中 2完結 3短編）へ */
    private int narouSerial(int novelType, int end) {
        if (novelType == 2) return 3;
        if (end == 1) return 2;
        if (novelType == 1) return 1;
        return 0;
    }

    /** 文字列リスト形式の prefs（JSON配列）を読む。無ければ空リスト */
    private List<String> loadStringList(String prefKey) {
        List<String> out = new ArrayList<>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString(prefKey, "[]"));
            for (int i = 0; i < a.length(); i++) {
                String v = a.optString(i).trim();
                if (!v.isEmpty() && !out.contains(v)) out.add(v);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void saveStringList(String prefKey, List<String> list) {
        org.json.JSONArray a = new org.json.JSONArray();
        for (String v : list) a.put(v);
        prefs().edit().putString(prefKey, a.toString()).apply();
    }

    /** 読書一覧のカテゴリ一覧（「未分類」は含めない。"" で表現する） */
    private List<String> loadListCats() { return loadStringList("listCats"); }

    private void addListCat(String name) {
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty()) return;
        List<String> cats = loadListCats();
        if (!cats.contains(name)) { cats.add(name); saveStringList("listCats", cats); }
    }

    /** 履歴JSON内のカテゴリをカテゴリ一覧へ寄せ集める（移行・取りこぼし対策） */
    private void syncListCats() {
        try {
            org.json.JSONArray h = loadHistory();
            List<String> cats = loadListCats();
            boolean changed = false;
            for (int i = 0; i < h.length(); i++) {
                String c = h.getJSONObject(i).optString("cat").trim();
                if (!c.isEmpty() && !cats.contains(c)) { cats.add(c); changed = true; }
            }
            // 履歴に無い本棚作品のジャンルもカテゴリ候補に含める
            for (org.json.JSONObject o : libraryMetas()) {
                String g = o.optString("genre").trim();
                if (!g.isEmpty() && !cats.contains(g)) { cats.add(g); changed = true; }
            }
            if (changed) saveStringList("listCats", cats);
        } catch (Exception ignored) {}
    }

    /** 履歴に無ければ登録する（読書一覧の操作で必要になったとき用） */
    private void ensureHistory(Work w) {
        if (historyKeys().contains(w.key)) return;
        addHistory(w, w.fav, w.inLib ? "epub" : "search");
    }

    /** 履歴要素の1フィールドを書き換える共通処理 */
    private void putHistoryField(String key, String field, Object value) {
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optString("key").equals(key)) { o.put(field, value); break; }
            }
            saveHistory(h);
        } catch (Exception ignored) {}
    }

    private void setHistoryStatus(Work w, int status) {
        ensureHistory(w);
        w.status = status;
        if (status == 3) w.everRead = true;
        putHistoryField(w.key, "status", status);
        if (status == 3) putHistoryField(w.key, "everRead", true);
        w.upd = System.currentTimeMillis();
        putHistoryField(w.key, "upd", w.upd);
    }

    private void setHistoryAnime(Work w, boolean anime) {
        ensureHistory(w);
        w.anime = anime;
        putHistoryField(w.key, "anime", anime);
        w.upd = System.currentTimeMillis();
        putHistoryField(w.key, "upd", w.upd);
    }

    private void setHistoryCat(Work w, String cat) {
        ensureHistory(w);
        w.cat = cat == null ? "" : cat;
        putHistoryField(w.key, "cat", w.cat);
        if (!w.cat.isEmpty()) addListCat(w.cat);
        w.upd = System.currentTimeMillis();
        putHistoryField(w.key, "upd", w.upd);
    }

    /** 履歴要素（JSON）を key で引く。無ければ null */
    private org.json.JSONObject historyEntry(String key) {
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optString("key").equals(key)) return o;
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ---- v2.2: 除外カテゴリ（初期状態では何も除外しない） ----
    private List<String> loadNgWords() { return loadStringList("ngWords"); }
    private List<String> loadNgOk() { return loadStringList("ngOk"); }

    /** ジャンルかタグに除外語が一致し、例外語がどれも一致しない作品は表示しない */
    private boolean isNgExcluded(Work w) {
        List<String> ng = loadNgWords();
        if (ng.isEmpty()) return false;
        String hay = (w.genre == null ? "" : w.genre) + " " + (w.tags == null ? "" : w.tags);
        boolean hit = false;
        for (String word : ng) if (!word.isEmpty() && hay.contains(word)) { hit = true; break; }
        if (!hit) return false;
        for (String ok : loadNgOk()) if (!ok.isEmpty() && hay.contains(ok)) return false;
        return true;
    }

    private void saveHistory(org.json.JSONArray h) {
        prefs().edit().putString("history", h.toString()).apply();
    }

    private java.util.Set<String> knownKeys() {
        java.util.Set<String> out = historyKeys();
        for (org.json.JSONObject o : libraryMetas()) {
            String k = workKey(o.optString("url"));
            if (!k.isEmpty()) out.add(k);
        }
        return out;
    }

    private java.util.Set<String> historyKeys() {
        java.util.Set<String> out = new java.util.HashSet<>();
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) out.add(h.getJSONObject(i).optString("key"));
        } catch (Exception ignored) {}
        return out;
    }

    private void addHistory(Work w, boolean fav, String source) {
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optString("key").equals(w.key)) {
                    if (fav) o.put("fav", true);
                    if (o.optString("tags").isEmpty() && !w.tags.isEmpty()) o.put("tags", w.tags);
                    if (o.optString("story").isEmpty() && !w.story.isEmpty()) o.put("story", w.story);
                    if (o.optString("genre").isEmpty() && !w.genre.isEmpty()) o.put("genre", w.genre);
                    if (o.optString("author").isEmpty() && !w.author.isEmpty()) o.put("author", w.author);
                    if (o.optInt("serial", 0) == 0 && w.serial != 0) o.put("serial", w.serial);
                    o.put("upd", System.currentTimeMillis());
                    o.put("date", System.currentTimeMillis());
                    saveHistory(h);
                    return;
                }
            }
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("key", w.key); o.put("title", w.title); o.put("author", w.author);
            o.put("site", w.site); o.put("url", w.url); o.put("tags", w.tags);
            o.put("genre", w.genre); o.put("story", w.story);
            o.put("episodes", w.episodes); o.put("fav", fav);
            o.put("source", source); o.put("date", System.currentTimeMillis());
            // v2.2: 新規登録時は状態=未読、アニメ=false、カテゴリはジャンルをコピー
            o.put("status", 0); o.put("anime", false); o.put("everRead", false);
            o.put("cat", w.genre == null ? "" : w.genre);
            o.put("serial", w.serial);
            o.put("upd", System.currentTimeMillis());
            h.put(o);
            saveHistory(h);
            if (w.genre != null && !w.genre.isEmpty()) addListCat(w.genre);
        } catch (Exception ignored) {}
    }

    private void removeHistory(String key) {
        try {
            org.json.JSONArray h = loadHistory();
            org.json.JSONArray nh = new org.json.JSONArray();
            for (int i = 0; i < h.length(); i++)
                if (!h.getJSONObject(i).optString("key").equals(key)) nh.put(h.getJSONObject(i));
            saveHistory(nh);
        } catch (Exception ignored) {}
    }

    /** v2.41: WorkAdapter に対応する ListView（アンカー保持用） */
    private ListView listViewOf(WorkAdapter ad) {
        if (ad == resultAdapter) return resultView;
        if (ad == recAdapter) return recListView;
        return null;
    }

    /** v2.41: おすすめの保持分（prefs の recCache）から指定キーを除く。
        loadRecCache は画面表示のたびに recWorks をキャッシュから復元するので、
        リストから消しただけでは復活してしまう。取得日時の recCacheTime は
        変えない（おすすめの自動更新の判定に影響させないため） */
    private void removeFromRecCache(String key) {
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString("recCache", "[]"));
            org.json.JSONArray na = new org.json.JSONArray();
            for (int i = 0; i < a.length(); i++)
                if (!a.getJSONObject(i).optString("key").equals(key)) na.put(a.getJSONObject(i));
            if (na.length() != a.length())
                prefs().edit().putString("recCache", na.toString()).apply();
        } catch (Exception ignored) {}
    }

    /** v2.2: 読書一覧に登録して結果リストから外す。カクヨムはメタを後追い取得し、カテゴリも補う
        v2.41: 消える前後でアンカーを保持する。アダプタの items は保持リスト
        （resultWorks／recWorks）本体と同一なので remove が保持分への反映になるが、
        おすすめは別途 recCache にも残っているため、そちらからも除く */
    private void registerAndRemove(final Work w, final WorkAdapter ad) {
        ListView lv = listViewOf(ad);
        ListAnchor a = captureAnchor(lv, ad.items);
        addHistory(w, w.fav, "search");
        ad.items.remove(w);
        ad.notifyDataSetChanged();
        if (ad == recAdapter) removeFromRecCache(w.key);
        restoreAnchor(lv, a, ad.items);
        if (w.tags.isEmpty() && w.site.equals("カクヨム")) {
            new Thread(() -> {
                try {
                    Work m = fetchWorkMeta(w.url);
                    if (m != null) {
                        w.tags = m.tags; w.genre = m.genre; w.story = m.story; w.author = m.author;
                        addHistory(w, w.fav, "search");
                        org.json.JSONObject e = historyEntry(w.key);
                        if (e != null && e.optString("cat").isEmpty() && !w.genre.isEmpty())
                            setHistoryCat(w, w.genre);
                    }
                } catch (Exception ignored) {}
            }).start();
        }
    }

    /** ★／既読ボタン: 履歴に登録してリストから外す。カクヨムはメタを後追い取得
        v2.41: registerAndRemove と同じく、アンカー保持と recCache への反映を行う */
    private void onWorkAction(final Work w, final boolean fav, final WorkAdapter ad) {
        ListView lv = listViewOf(ad);
        ListAnchor a = captureAnchor(lv, ad.items);
        addHistory(w, fav, "search");
        ad.items.remove(w);
        ad.notifyDataSetChanged();
        if (ad == recAdapter) removeFromRecCache(w.key);
        restoreAnchor(lv, a, ad.items);
        Toast.makeText(this, fav ? "★お気に入りに登録しました" : "既読に登録しました", Toast.LENGTH_SHORT).show();
        if (w.tags.isEmpty() && w.site.equals("カクヨム")) {
            new Thread(() -> {
                try {
                    Work m = fetchWorkMeta(w.url);
                    if (m != null) { w.tags = m.tags; w.genre = m.genre; w.story = m.story; w.author = m.author; addHistory(w, fav, "search"); }
                } catch (Exception ignored) {}
            }).start();
        }
    }

    /** 作品URLからメタ情報（タグ・ジャンル・あらすじ・作者）を取得 */
    private Work fetchWorkMeta(String url) throws Exception {
        Work w = new Work();
        w.url = url; w.key = workKey(url);
        if (url.contains("syosetu.com")) {
            Matcher m = Pattern.compile("syosetu\\.com/(n[0-9a-z]+)", Pattern.CASE_INSENSITIVE).matcher(url);
            if (!m.find()) return null;
            String ncode = m.group(1).toLowerCase();
            String json = fetch("https://api.syosetu.com/novelapi/api/?out=json&of=t-w-s-k-g-ga-e-nt&ncode=" + ncode);
            org.json.JSONArray arr = new org.json.JSONArray(json);
            if (arr.length() < 2) return null;
            org.json.JSONObject o = arr.getJSONObject(1);
            // v2.42: searchNarou と同様に unescape する
            w.title = unescape(o.optString("title", "")); w.author = unescape(o.optString("writer", ""));
            w.site = "なろう"; w.story = unescape(o.optString("story", ""));
            w.tags = unescape(o.optString("keyword", "")); w.genre = narouGenreName(o.optInt("genre", 0));
            w.episodes = o.optInt("general_all_no", 0);
            w.serial = narouSerial(o.optInt("novel_type", 0), o.optInt("end", -1));
            return w;
        }
        if (url.contains("kakuyomu.jp")) {
            Matcher m = Pattern.compile("kakuyomu\\.jp/works/(\\d+)").matcher(url);
            if (!m.find()) return null;
            String page = fetch("https://kakuyomu.jp/works/" + m.group(1));
            w.site = "カクヨム";
            String og = firstGroup(page, "property=\"og:title\" content=\"([^\"]+)\"", "");
            w.title = unescape(og).replaceAll("\\s*-\\s*カクヨム$", "").trim();
            fillKakuyomuMeta(w, page, m.group(1));
            try {
                String aid = firstGroup(page, "\"author\":\\{\"__ref\":\"UserAccount:(\\d+)\"", "");
                if (!aid.isEmpty()) {
                    String name = firstGroup(page, "\"UserAccount:" + aid + "\":\\{[^}]*\"name\":\"([^\"]+)\"", "");
                    w.author = new org.json.JSONObject("{\"n\":\"" + name + "\"}").optString("n", name);
                }
            } catch (Exception ignored) {}
            return w;
        }
        return null;
    }

    /** カクヨム作品ページからあらすじ・タグ・ジャンルを拾う（取れる範囲で） */
    private void fillKakuyomuMeta(Object target, String page, String workId) {
        String story = "", tags = "", genre = "";
        String ogd = firstGroup(page, "property=\"og:description\" content=\"([^\"]+)\"", "");
        if (!ogd.isEmpty()) story = unescape(ogd);
        String intro = firstGroup(page, "\"introduction\":\"((?:[^\"\\\\]|\\\\.)*)\"", "");
        if (!intro.isEmpty()) {
            try { story = new org.json.JSONObject("{\"s\":\"" + intro + "\"}").optString("s", story); }
            catch (Exception ignored) {}
        }
        java.util.LinkedHashSet<String> tagSet = new java.util.LinkedHashSet<>();
        Matcher tm = Pattern.compile("\"tags?\":\\[([^\\]]*)\\]").matcher(page);
        if (tm.find()) {
            Matcher q = Pattern.compile("\"([^\"]+)\"").matcher(tm.group(1));
            // v2.42: タグにもエスケープが残る場合があるので unescape する
            while (q.find()) tagSet.add(unescape(q.group(1)));
        }
        Matcher gm = Pattern.compile("\"genre\":\"([a-z_]+)\"").matcher(page);
        if (gm.find()) {
            String g = gm.group(1);
            java.util.Map<String, String> map = new java.util.HashMap<>();
            map.put("fantasy", "ファンタジー"); map.put("romance", "恋愛"); map.put("sf", "SF");
            map.put("drama", "文芸・ドラマ"); map.put("action", "アクション");
            map.put("horror", "ホラー"); map.put("mystery", "ミステリー");
            map.put("comedy", "コメディー"); map.put("history", "歴史");
            genre = map.getOrDefault(g, g);
        }
        StringBuilder tb = new StringBuilder();
        for (String t : tagSet) { if (tb.length() > 0) tb.append(' '); tb.append(t); }
        tags = tb.toString();
        // v2.3: 連載状態（作品ページから取れる範囲で。取れなければ 0=不明のまま）
        int serial = 0;
        String ss = firstGroup(page, "\"serialStatus\":\"([A-Za-z_]+)\"", "");
        if (ss.equalsIgnoreCase("COMPLETED") || ss.equalsIgnoreCase("COMPLETE") || ss.equalsIgnoreCase("FINISHED")) serial = 2;
        else if (ss.equalsIgnoreCase("ONGOING") || ss.equalsIgnoreCase("SERIALIZING") || ss.equalsIgnoreCase("IN_PROGRESS")) serial = 1;
        if (serial == 0 && page.contains("\"isCompleted\":true")) serial = 2;
        if (target instanceof Novel) {
            Novel n = (Novel) target; n.story = story; n.tags = tags; n.genre = genre; n.serial = serial;
        } else if (target instanceof Work) {
            Work w = (Work) target; w.story = story; w.tags = tags; w.genre = genre; w.serial = serial;
        }
    }

    // ---- 好みプロファイル ----
    static class Profile {
        java.util.Map<String, Integer> tagW = new java.util.HashMap<>();
        java.util.Map<String, Integer> genreW = new java.util.HashMap<>();
        java.util.Set<String> favAuthors = new java.util.HashSet<>();
        int favCount = 0, readCount = 0;
        List<String> topTags = new ArrayList<>();
    }

    private java.util.Set<String> excludedTags() {
        java.util.Set<String> out = new java.util.HashSet<>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString("excludedTags", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) {}
        return out;
    }

    private void addProfileWork(Profile p, String tags, String genre, String author, boolean fav) {
        int wgt = fav ? 3 : 1;
        if (fav) { p.favCount++; if (!author.isEmpty()) p.favAuthors.add(author); }
        else p.readCount++;
        for (String t : tags.trim().split("[\\s　]+")) {
            if (t.isEmpty()) continue;
            p.tagW.put(t, p.tagW.getOrDefault(t, 0) + wgt);
        }
        if (!genre.isEmpty()) p.genreW.put(genre, p.genreW.getOrDefault(genre, 0) + wgt);
    }

    /** 本棚のメタデータ（sidecar）を集める: [key, JSONObject] */
    private List<org.json.JSONObject> libraryMetas() {
        List<org.json.JSONObject> out = new ArrayList<>();
        File[] fs = bookDir().listFiles((d, n) -> n.toLowerCase().endsWith(".epub"));
        if (fs == null) return out;
        for (File f : fs) {
            File meta = new File(f.getParentFile(), f.getName() + ".json");
            try {
                if (!meta.exists()) continue;
                String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                org.json.JSONObject o = new org.json.JSONObject(json);
                o.put("_file", f.getName());
                o.put("_category", categoryOf(f));
                out.add(o);
            } catch (Exception ignored) {}
        }
        return out;
    }

    private Profile buildProfile() { return buildProfileInternal(true); }
    private Profile buildProfileRaw() { return buildProfileInternal(false); }

    private Profile buildProfileInternal(boolean applyExcl) {
        Profile p = new Profile();
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                addProfileWork(p, o.optString("tags"), o.optString("genre"),
                    o.optString("author"), o.optBoolean("fav", false));
            }
        } catch (Exception ignored) {}
        for (org.json.JSONObject o : libraryMetas()) {
            // 履歴と二重に数えないよう、履歴に無い作品だけ本棚から補う
            String key = workKey(o.optString("url"));
            boolean inHist = false;
            try {
                org.json.JSONArray h = loadHistory();
                for (int i = 0; i < h.length(); i++)
                    if (h.getJSONObject(i).optString("key").equals(key)) { inHist = true; break; }
            } catch (Exception ignored) {}
            if (inHist) continue;
            addProfileWork(p, o.optString("tags"), o.optString("genre"),
                o.optString("author"), "お気に入り".equals(o.optString("_category")));
        }
        if (applyExcl) for (String t : excludedTags()) p.tagW.remove(t);
        // AIキーワードを重み付きで加える
        for (String kw : aiKeywords()) p.tagW.put(kw, p.tagW.getOrDefault(kw, 0) + 2);
        List<java.util.Map.Entry<String, Integer>> es = new ArrayList<>(p.tagW.entrySet());
        es.sort((a, b) -> b.getValue() - a.getValue());
        for (java.util.Map.Entry<String, Integer> e : es) p.topTags.add(e.getKey());
        return p;
    }

    private List<String> aiKeywords() {
        List<String> out = new ArrayList<>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString("aiKeywords", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) {}
        return out;
    }

    // ---- おすすめ画面 ----
    /** 取り込み画面とおすすめ画面の中身を組み替えて「さがす」画面を作る */
    private View buildFindScreen() {
        LinearLayout importRoot = (LinearLayout) ((ScrollView) importScreen).getChildAt(0);
        LinearLayout recRoot = (LinearLayout) ((ScrollView) recommendScreen).getChildAt(0);
        LinearLayout root = screenRoot();

        // モード切替トグル
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setLayoutParams(lp(0, 8));
        modeBtns = new Button[2];
        String[] mlabels = {"キーワード検索", "おすすめ"};
        for (int i = 0; i < 2; i++) {
            Button b = new Button(this);
            b.setText(mlabels[i]);
            b.setTextSize(16);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setAllCaps(false);
            b.setMinHeight(dp(54));
            final boolean rec = i == 1;
            b.setOnClickListener(v -> { setFindMode(rec); if (rec) onShowRecommend(); });
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i == 0) mp.rightMargin = dp(4); else mp.leftMargin = dp(4);
            modeRow.addView(b, mp);
            modeBtns[i] = b;
        }
        root.addView(modeRow);

        searchPanel = new LinearLayout(this);
        searchPanel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout dlPanel = new LinearLayout(this);
        dlPanel.setOrientation(LinearLayout.VERTICAL);
        boolean dl = false;
        while (importRoot.getChildCount() > 0) {
            View ch = importRoot.getChildAt(0);
            if (ch instanceof TextView && ((TextView) ch).getText().toString().startsWith("②")) dl = true;
            importRoot.removeViewAt(0);
            (dl ? dlPanel : searchPanel).addView(ch);
        }
        root.addView(searchPanel);
        // おすすめ側: 中身を全部 recPanel へ
        recPanel = new LinearLayout(this);
        recPanel.setOrientation(LinearLayout.VERTICAL);
        while (recRoot.getChildCount() > 0) {
            View ch = recRoot.getChildAt(0);
            recRoot.removeViewAt(0);
            recPanel.addView(ch);
        }
        root.addView(recPanel);
        downloadPanel = dlPanel;
        root.addView(dlPanel);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        findScroll = scroll;
        setFindMode(false);
        return scroll;
    }

    private void scrollToDownload() {
        if (findScroll != null && downloadPanel != null)
            findScroll.post(() -> findScroll.scrollTo(0, Math.max(0, downloadPanel.getTop() - dp(8))));
    }

    /** さがす画面を一番下までスクロールする（ステータスや「読む」ボタンが見えるように） */
    private void scrollFindToBottom() {
        if (findScroll != null) findScroll.post(() -> findScroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    /** 枠内リスト: スクロールバーは位置表示のみ（常時表示）。
        スワイプは画面全体のスクロールに任せ、リスト内の移動はページ送りボタンで行う。
        以前はタッチ優先権をリストへ渡していたが、実機でリストも画面もスクロールできない
        状態になったため廃止した（v1.64）。 */
    private void framedScroll(android.widget.ListView lv) {
        lv.setVerticalScrollBarEnabled(true);
        lv.setScrollbarFadingEnabled(false);
    }

    /** 枠内リスト用のページ送りボタン（▲前へ／▼次へ）。電子ペーパー向けに即時ジャンプする。
        v2.33: ボタンの間に「現在ページ / 総ページ数」を表示する（0件のときは出さない） */
    private LinearLayout pageButtons(final android.widget.ListView lv) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setLayoutParams(lp(4, 8));
        TextView prev = new TextView(this);
        prev.setText("▲ 前へ");
        TextView next = new TextView(this);
        next.setText("▼ 次へ");
        for (TextView b : new TextView[]{prev, next}) {
            // v2.44: TextView 化して中ピル（28dp）にそろえる（Button は端末側の
            // 最小高さが勝って縮まないため）。見た目は従来の枠線ボタンと同じ
            b.setBackground(pillOutline(cBorderStrong()));
            b.setTextColor(cText());
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setTextSize(15);
            b.setGravity(android.view.Gravity.CENTER);
            b.setSingleLine(true);
            b.setClickable(true);
            b.setPadding(dp(10), 0, dp(10), 0);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
            p.leftMargin = dp(3); p.rightMargin = dp(3);
            b.setLayoutParams(p);
        }
        row.addView(prev);
        final TextView pageLabel = new TextView(this);
        pageLabel.setTextSize(14);
        pageLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        pageLabel.setTextColor(cText());
        pageLabel.setGravity(android.view.Gravity.CENTER);
        pageLabel.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.leftMargin = dp(6); llp.rightMargin = dp(6);
        pageLabel.setLayoutParams(llp);
        row.addView(pageLabel);
        row.addView(next);
        lv.setTag(pageLabel);
        // ページ移動・スクロール・データ増減に連動してページ表示を更新する
        lv.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView view, int state) {}
            public void onScroll(android.widget.AbsListView view, int first, int visible, int total) {
                updatePageLabel(lv);
            }
        });
        android.widget.ListAdapter ad = lv.getAdapter();
        if (ad != null) ad.registerDataSetObserver(new android.database.DataSetObserver() {
            @Override public void onChanged() { lv.post(() -> updatePageLabel(lv)); }
            @Override public void onInvalidated() { lv.post(() -> updatePageLabel(lv)); }
        });
        prev.setOnClickListener(v -> pageScroll(lv, -1));
        next.setOnClickListener(v -> pageScroll(lv, 1));
        lv.post(() -> updatePageLabel(lv));
        return row;
    }

    /** v2.41: リスト操作のアンカー（先頭に見えている作品と、操作前の並び順）。
        行が消えたり並びが変わっても、見ていた場所が飛ばないようにするための記録 */
    private static class ListAnchor {
        String topKey;
        int topIndex;
        final List<String> order = new ArrayList<>();
    }

    /** v2.41: いま先頭に見えている作品と、その時点の並び順を記録する */
    private ListAnchor captureAnchor(android.widget.ListView lv, List<Work> items) {
        ListAnchor a = new ListAnchor();
        if (items != null) for (Work w : items) a.order.add(w.key);
        int first = lv == null ? -1 : lv.getFirstVisiblePosition();
        a.topIndex = first;
        a.topKey = (items != null && first >= 0 && first < items.size())
            ? items.get(first).key : null;
        return a;
    }

    /** v2.41: 更新後のリストでアンカーの作品の位置を返す。アンカーの作品が消えて
        いれば、操作前の並びでその次にあり今も残っている最初の作品の位置。
        決まらなければ -1 */
    private int resolveAnchorIndex(ListAnchor a, List<Work> items) {
        if (a == null || items == null || items.isEmpty()) return -1;
        if (a.topKey != null) {
            for (int i = 0; i < items.size(); i++)
                if (a.topKey.equals(items.get(i).key)) return i;
            int start = a.order.indexOf(a.topKey);
            for (int i = start + 1; i < a.order.size(); i++) {
                String k = a.order.get(i);
                for (int j = 0; j < items.size(); j++)
                    if (k.equals(items.get(j).key)) return j;
            }
        }
        if (a.topIndex < 0) return -1;
        return Math.min(a.topIndex, items.size() - 1);
    }

    /** v2.41: アンカーの位置へ先頭を戻す（データ変更後のレイアウトに合わせて post する） */
    private void restoreAnchor(final android.widget.ListView lv, final ListAnchor a,
                               final List<Work> items) {
        if (lv == null || a == null) return;
        final int idx = resolveAnchorIndex(a, items);
        if (idx < 0) return;
        lv.post(() -> {
            lv.setSelectionFromTop(idx, lv.getListPaddingTop());
            updatePageLabel(lv);
        });
    }

    /** v2.41: 指定した子行が上下とも完全に見えているか
        v2.42: 行の下端がリストの下端から dp(6) 以内の差なら、完全に見えているとして扱う
        （あと数dpで収まる境界の行が、次ページの先頭にも重複して出るのを防ぐ。
        pageScroll と pageSizeForLabel の両方がこの判定を使うので、両方に効く） */
    private boolean isRowFullyVisible(android.widget.ListView lv, int childIdx) {
        View c = lv.getChildAt(childIdx);
        if (c == null) return false;
        return c.getTop() >= lv.getListPaddingTop()
            && c.getBottom() <= lv.getHeight() - lv.getListPaddingBottom() + dp(6);
    }

    /** v2.41: いま完全に表示されている行数（部分的に見えている行は数えない）。
        数えられない異常系では 1 を返す */
    private int fullyVisibleCount(android.widget.ListView lv) {
        int n = 0;
        for (int i = 0; i < lv.getChildCount(); i++)
            if (isRowFullyVisible(lv, i)) n++;
        return Math.max(1, n);
    }

    /** v2.41: ページ表示用のページサイズ。末尾まで見えていないときは、現在の表示位置で
        「完全に表示されている行数」がそのままページサイズになる。末尾が見えているときは
        残り件数で割れてしまわないよう、完全に見えている行の高さから推定する */
    private int pageSizeForLabel(android.widget.ListView lv) {
        int count = lv.getCount();
        int last = lv.getLastVisiblePosition();
        if (last < count - 1) return fullyVisibleCount(lv);
        for (int i = 0; i < lv.getChildCount(); i++) {
            if (!isRowFullyVisible(lv, i)) continue;
            View c = lv.getChildAt(i);
            int rowH = c.getHeight() + lv.getDividerHeight();
            if (rowH <= 0) break;
            int avail = lv.getHeight() - lv.getListPaddingTop() - lv.getListPaddingBottom()
                + lv.getDividerHeight();
            return Math.max(1, avail / rowH);
        }
        return fullyVisibleCount(lv);
    }

    /** ページ表示「現在 / 総ページ数」を更新する。0件のときは表示しない
        v2.41: ページサイズは現在の表示位置で完全に表示されている行数を基準にする */
    private void updatePageLabel(android.widget.ListView lv) {
        Object tag = lv.getTag();
        if (!(tag instanceof TextView)) return;
        TextView label = (TextView) tag;
        int count = lv.getCount();
        if (count == 0) { label.setVisibility(View.INVISIBLE); return; }
        int page = pageSizeForLabel(lv);
        int total = (count + page - 1) / page;
        int cur = lv.getFirstVisiblePosition() / page + 1;
        if (cur < 1) cur = 1;
        if (cur > total) cur = total;
        label.setText(cur + " / " + total);
        label.setVisibility(View.VISIBLE);
    }

    /** v2.41: ページ送り。進み幅は「完全に表示されている行」を基準に決める。
        次へ: 最後の行が完全に見えていればその次の作品へ、半分だけ見えていれば
        その行を次のページの先頭にする。前へ: 完全に表示されている行数ぶん戻る。
        端では進めない。移動先は setSelectionFromTop でリストの先頭にそろえる */
    private void pageScroll(android.widget.ListView lv, int dir) {
        int count = lv.getCount();
        if (count == 0) return;
        int first = lv.getFirstVisiblePosition();
        if (first < 0) return;
        int target;
        if (dir > 0) {
            int last = lv.getLastVisiblePosition();
            if (last < 0) return;
            boolean lastFull = isRowFullyVisible(lv, last - first);
            if (last >= count - 1 && lastFull) return; // 末尾まで完全に見えている
            target = lastFull ? last + 1 : last;
            if (target <= first) target = first + 1;   // 1行が画面より高い等の異常系でも進めるように
            if (target > count - 1) target = count - 1;
            if (target <= first) return;               // 先頭が最終行なら進めない
        } else {
            target = Math.max(0, first - fullyVisibleCount(lv));
            if (target == first) return;
        }
        lv.setSelectionFromTop(target, lv.getListPaddingTop());
        lv.post(() -> updatePageLabel(lv));
    }

    /** ListViewを全行分の高さに広げる（外側のScrollViewと競合させない） */
    private void expandList(android.widget.ListView lv) {
        android.widget.ListAdapter a = lv.getAdapter();
        if (a == null) return;
        int w = lv.getWidth() - lv.getPaddingLeft() - lv.getPaddingRight();
        if (w <= 0) {
            // まだレイアウトされていない: 画面幅から推定して測り、表示後に実幅で測り直す
            w = getResources().getDisplayMetrics().widthPixels - dp(36);
            lv.post(() -> expandList(lv));
        }
        int total = 0;
        int widthSpec = android.view.View.MeasureSpec.makeMeasureSpec(
            w, android.view.View.MeasureSpec.EXACTLY);
        int heightSpec = android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < a.getCount(); i++) {
            View item = a.getView(i, null, lv);
            item.measure(widthSpec, heightSpec);
            total += item.getMeasuredHeight();
        }
        if (a.getCount() > 1) total += lv.getDividerHeight() * (a.getCount() - 1);
        android.view.ViewGroup.LayoutParams lp2 = lv.getLayoutParams();
        if (lp2 != null) { lp2.height = Math.max(total, dp(60)); lv.setLayoutParams(lp2); }
    }

    /** 枠つきリストの高さを「1行の高さ×表示行数」に合わせる（全行同高が前提。行の途中で切れないように） */
    private void snapListHeight(ListView lv, int maxRows) {
        snapListHeight(lv, maxRows, 0);
    }

    /** v2.43: リストがまだレイアウトされていない（幅0）ときは推定幅で測らず、
        レイアウト後に測り直す。おすすめリストはパネルが GONE→VISIBLE に切り替わった
        直後に呼ばれるため、幅0のまま測ると初回表示で高さと描画が確定しなかった。
        幅が取れている通常ケース（検索結果など）の動作は従来と変わらない */
    private void snapListHeight(ListView lv, int maxRows, int retry) {
        android.widget.ListAdapter a = lv.getAdapter();
        if (a == null || a.getCount() == 0) return;
        lv.post(() -> {
            int w = lv.getWidth();
            if (w <= 0 && retry < 10) { snapListHeight(lv, maxRows, retry + 1); return; }
            if (w <= 0) w = getResources().getDisplayMetrics().widthPixels - dp(36);
            int widthSpec = android.view.View.MeasureSpec.makeMeasureSpec(
                w, android.view.View.MeasureSpec.EXACTLY);
            int heightSpec = android.view.View.MeasureSpec.makeMeasureSpec(
                0, android.view.View.MeasureSpec.UNSPECIFIED);
            int n = Math.min(maxRows, a.getCount());
            View item = a.getView(0, null, lv);
            item.measure(widthSpec, heightSpec);
            int total = lv.getPaddingTop() + lv.getPaddingBottom()
                + item.getMeasuredHeight() * n;
            if (n > 1) total += lv.getDividerHeight() * (n - 1);
            android.view.ViewGroup.LayoutParams lp2 = lv.getLayoutParams();
            if (lp2 != null && total > 0) { lp2.height = total; lv.setLayoutParams(lp2); }
        });
    }

    private void setFindMode(boolean rec) {
        findModeRec = rec;
        if (searchPanel != null) searchPanel.setVisibility(rec ? View.GONE : View.VISIBLE);
        if (recPanel != null) recPanel.setVisibility(rec ? View.VISIBLE : View.GONE);
        if (modeBtns != null) for (int i = 0; i < 2; i++) {
            boolean sel = (i == 1) == rec;
            styleToggleBtn(modeBtns[i], sel);
        }
        if (findScroll != null) findScroll.post(() -> findScroll.scrollTo(0, 0));
    }

    private View buildRecommendScreen() {
        LinearLayout root = screenRoot();
        root.addView(section("おすすめ（好みを学習して探す）"));
        recInfo = new TextView(this);
        recInfo.setTextSize(15); recInfo.setTextColor(cText());
        root.addView(recInfo);
        root.addView(label("あなたの好みタグ（タップで学習から外す）"));
        tagBox = new LinearLayout(this);
        tagBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(tagBox);
        recProfileView = new TextView(this);
        recProfileView.setTextSize(14); recProfileView.setTextColor(cText());
        recProfileView.setBackground(cardBg());
        recProfileView.setPadding(dp(10), dp(8), dp(10), dp(8));
        recProfileView.setLayoutParams(lp(6, 4));
        root.addView(recProfileView);

        root.addView(label("状態"));
        LinearLayout recStatusTgl = statusToggle(i -> recStatusIdx = i);
        recStatusTgl.setLayoutParams(lp(0, 4));
        root.addView(recStatusTgl);

        Button upd = new Button(this);
        upd.setText("おすすめを更新");
        styleButton(upd);
        upd.setLayoutParams(lp(8, 4));
        upd.setOnClickListener(v -> updateRecommend(true));
        root.addView(upd);

        recStatus = new TextView(this);
        recStatus.setTextSize(14); recStatus.setTextColor(cText());
        root.addView(recStatus);

        ListView lv = new NoScrollListView(this); // v2.52: 指スクロール禁止（移動はページ送りだけ）
        recListView = lv;
        recAdapter = new WorkAdapter(recWorks, false);
        lv.setAdapter(recAdapter);
        styleList(lv);
        framedScroll(lv);
        // v2.51: おすすめの並び替え（おすすめ順／人気順）
        LinearLayout recSortRow = new LinearLayout(this);
        recSortRow.setOrientation(LinearLayout.HORIZONTAL);
        recSortRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        recSortRow.setLayoutParams(lp(0, 4));
        recSortRow.addView(sideLabel("並び順"));
        recSortRow.addView(recSortToggle(), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(recSortRow);
        root.addView(label("おすすめ一覧（長押しで書籍情報）"));
        root.addView(lv, new LinearLayout.LayoutParams(-1, dp(430)));
        root.addView(pageButtons(lv));

        TextView aiNote = new TextView(this);
        aiNote.setText("AIの種類とAPIキーは「設定」タブで変更できます");
        aiNote.setTextSize(13); aiNote.setTextColor(cSub());
        root.addView(aiNote);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        recScroll = scroll;
        return scroll;
    }


    private void onShowRecommend() {
        rebuildRecommendHeader();
        loadRecCache();
        refreshRecList();
        long last = prefs().getLong("recCacheTime", 0);
        if (!recRunning && System.currentTimeMillis() - last > 24L * 3600 * 1000) {
            Profile p = buildProfile();
            if (!p.topTags.isEmpty() || p.favCount + p.readCount > 0)
                updateRecommend(false);
        }
    }

    private void rebuildRecommendHeader() {
        new Thread(() -> {
            final Profile p = buildProfileRaw();
            runOnUiThread(() -> {
                recInfo.setText("お気に入り " + p.favCount + "件 ・ 既読 " + p.readCount
                    + "件 から学習中（読書一覧 " + loadHistory().length() + "件）");
                tagBox.removeAllViews();
                java.util.Set<String> ex = excludedTags();
                LinearLayout chipRow = null;
                int shown = 0;
                for (String t : p.topTags) {
                    if (shown >= 12) break;
                    if (shown % 3 == 0) {
                        chipRow = new LinearLayout(MainActivity.this);
                        chipRow.setOrientation(LinearLayout.HORIZONTAL);
                        chipRow.setLayoutParams(lp(0, 4));
                        tagBox.addView(chipRow);
                    }
                    shown++;
                    final String tag = t;
                    final boolean on = !ex.contains(tag);
                    TextView chip = new TextView(MainActivity.this);
                    chip.setText((on ? "★ " : "☆ ") + tag);
                    chip.setTextSize(13);
                    chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    chip.setGravity(android.view.Gravity.CENTER);
                    chip.setSingleLine(true);
                    chip.setClickable(true);
                    // v2.44: 好みタグチップを TextView 化して中ピル（28dp）にそろえる。
                    // Button は端末側の最小高さ（約40dp）が勝って縮まないため、
                    // 高さを LayoutParams で 28dp 固定にする
                    chip.setPadding(dp(10), 0, dp(10), 0);
                    styleToggleBtn(chip, on);
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(28), 1);
                    cp.leftMargin = dp(2); cp.rightMargin = dp(2);
                    chip.setLayoutParams(cp);
                    chip.setOnClickListener(v -> {
                        try {
                            java.util.Set<String> set = excludedTags();
                            if (on) set.add(tag); else set.remove(tag);
                            prefs().edit().putString("excludedTags",
                                new org.json.JSONArray(set).toString()).apply();
                        } catch (Exception ignored) {}
                        rebuildRecommendHeader();
                    });
                    chipRow.addView(chip);
                }
                if (p.topTags.isEmpty()) {
                    TextView tv = new TextView(MainActivity.this);
                    tv.setText("まだタグが集まっていません");
                    tv.setTextSize(14); tv.setTextColor(cSub());
                    tagBox.addView(tv);
                }
                StringBuilder sb = new StringBuilder();
                if (!p.genreW.isEmpty()) {
                    List<java.util.Map.Entry<String, Integer>> gs = new ArrayList<>(p.genreW.entrySet());
                    gs.sort((a, b) -> b.getValue() - a.getValue());
                    sb.append("よく読むジャンル: ");
                    for (int i = 0; i < Math.min(3, gs.size()); i++)
                        sb.append(i > 0 ? "、" : "").append(gs.get(i).getKey());
                    sb.append("\n");
                }
                if (!p.favAuthors.isEmpty())
                    sb.append("お気に入りの作者: ").append(String.join("、", p.favAuthors));
                recProfileView.setText(sb.length() == 0 ? "まだ好みが集まっていません。検索結果で★や既読を押すか、本棚で「お気に入り」カテゴリへ入れてください。" : sb.toString());
                refreshAiViews();
            });
        }).start();
    }

    private void refreshAiViews() {
        if (aiProfileView == null) return;
        String prof = prefs().getString("aiProfileText", "");
        String key = prefs().getString("aiKey" + aiProvider, "");
        StringBuilder sb = new StringBuilder();
        sb.append("AIキー: ").append(key.isEmpty() ? "未設定（AIなしでも使えます）" : "設定済み（" + AI_PROVIDERS[aiProvider] + "）");
        sb.append("\n使用モデル: ").append(aiModel());
        if (!prof.isEmpty()) sb.append("\nAIが抽出した好み: ").append(prof);
        List<String> kw = aiKeywords();
        if (!kw.isEmpty()) sb.append("\nAIキーワード: ").append(String.join("、", kw));
        aiProfileView.setText(sb.toString());
    }

    private void setRecStatus(String s) { runOnUiThread(() -> { if (recStatus != null) recStatus.setText(s); }); }

    /** v2.43: おすすめ表示直後に、データ通知と高さ計算をレイアウト後にもう一度行う。
        パネルが GONE→VISIBLE に切り替わった同じタイミングでデータを入れても、
        リストの子行が初回レイアウトで描画されないことがあったため（外側をスクロール
        すると現れる症状）。表示済みの状態で通知し直し、ページ表示も更新することで、
        リストとページ送りボタンを最初から表示する */
    private void refreshRecList() {
        if (recListView == null || recAdapter == null) return;
        recListView.post(() -> {
            recAdapter.notifyDataSetChanged();
            snapListHeight(recListView, 4);
            recListView.requestLayout();
            recListView.invalidate();
            updatePageLabel(recListView);
        });
    }

    private void loadRecCache() {
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString("recCache", "[]"));
            recWorks.clear();
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.getJSONObject(i);
                Work w = new Work();
                w.title = o.optString("title"); w.author = o.optString("author");
                w.site = o.optString("site"); w.url = o.optString("url");
                w.key = o.optString("key"); w.tags = o.optString("tags");
                w.genre = o.optString("genre"); w.story = o.optString("story");
                w.episodes = o.optInt("episodes"); w.score = o.optInt("score");
                w.serial = o.optInt("serial", 0);
                // v2.51: ブックマーク数と取得順（古いキャッシュには無いので 0／並び順で補う）
                w.favCnt = o.optInt("fav", 0);
                w.popSeq = o.optInt("pop", i);
                w.reason = o.optString("reason");
                recWorks.add(w);
                java.util.Set<String> fk = favKeys();
                for (Work x : recWorks) x.fav = fk.contains(x.key);
            }
            applyRecSort(); // v2.51: 選択中の並び順を適用
            recAdapter.notifyDataSetChanged();
            snapListHeight(recListView, 4);
            long last = prefs().getLong("recCacheTime", 0);
            if (last > 0) setRecStatus("前回のおすすめ: " + new java.text.SimpleDateFormat(
                "M月d日 HH:mm", java.util.Locale.JAPAN).format(new java.util.Date(last)));
        } catch (Exception ignored) {}
    }

    private void saveRecCache() {
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (Work w : recWorks) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("title", w.title); o.put("author", w.author); o.put("site", w.site);
                o.put("url", w.url); o.put("key", w.key); o.put("tags", w.tags);
                o.put("genre", w.genre); o.put("story", w.story);
                o.put("episodes", w.episodes); o.put("score", w.score); o.put("reason", w.reason);
                o.put("serial", w.serial);
                o.put("fav", w.favCnt); o.put("pop", w.popSeq); // v2.51
                a.put(o);
            }
            prefs().edit().putString("recCache", a.toString())
                .putLong("recCacheTime", System.currentTimeMillis()).apply();
        } catch (Exception ignored) {}
    }

    /** v2.51: おすすめの並び替えトグル（おすすめ順／人気順）。
        切替ピルと同じ作り（TextView・高さ28dp）で、選択は保存して次回も維持する */
    private LinearLayout recSortToggle() {
        String[] labels = {"おすすめ順", "人気順"};
        recSortIdx = prefs().getInt("recSort", 0);
        if (recSortIdx < 0 || recSortIdx > 1) recSortIdx = 0;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] btns = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView b = new TextView(this);
            b.setText(labels[i]);
            b.setTextSize(14);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setGravity(android.view.Gravity.CENTER);
            b.setClickable(true);
            b.setSingleLine(true);
            b.setPadding(dp(10), dp(2), dp(10), dp(2));
            b.setMinHeight(dp(28));
            final int idx = i;
            b.setOnClickListener(v -> {
                if (recSortIdx == idx) return;
                setRecSort(idx);
                applyRecSort();
                recAdapter.notifyDataSetChanged();
                if (recListView != null) {
                    recListView.setSelection(0);
                    updatePageLabel(recListView);
                }
            });
            btns[i] = b;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
            if (i > 0) p.leftMargin = dp(4);
            if (i < labels.length - 1) p.rightMargin = dp(4);
            row.addView(b, p);
        }
        recSortBtns = btns;
        refreshRecSortBtns();
        return row;
    }

    /** v2.51: おすすめの並び順を切り替えて保存する */
    private void setRecSort(int idx) {
        recSortIdx = idx;
        prefs().edit().putInt("recSort", idx).apply();
        refreshRecSortBtns();
    }

    private void refreshRecSortBtns() {
        if (recSortBtns == null) return;
        for (int j = 0; j < recSortBtns.length; j++)
            styleToggleBtn(recSortBtns[j], j == recSortIdx);
    }

    /** v2.51: おすすめ一覧を選択中の並び順に並べ替える。
        おすすめ順: 従来のスコア順。AI並べ替えの結果がある場合はそちらを優先する（従来の動き）。
        人気順: サイトごとに人気の相対順位をそろえて混ぜる。なろうはブックマーク数、
        カクヨムは候補を取得した順番（サイトの人気順＝order=popular で取得している）が
        そのサイト内での人気順。各サイト内で「上位から何割の位置か」（0.0〜1.0）を出し、
        その小さい順に全体を並べるので、どちらのサイト内でも人気の順番は崩れない */
    private void applyRecSort() {
        if (recWorks.size() < 2) return;
        if (recSortIdx == 1) {
            java.util.Map<String, List<Work>> bySite = new java.util.LinkedHashMap<>();
            for (Work w : recWorks)
                bySite.computeIfAbsent(w.site, k -> new ArrayList<>()).add(w);
            final java.util.Map<Work, Double> pct = new java.util.IdentityHashMap<>();
            for (List<Work> group : bySite.values()) {
                List<Work> sorted = new ArrayList<>(group);
                if (!sorted.isEmpty() && "なろう".equals(sorted.get(0).site)) {
                    sorted.sort((a, b) -> Integer.compare(b.favCnt, a.favCnt));
                } else {
                    sorted.sort((a, b) -> Integer.compare(a.popSeq, b.popSeq));
                }
                for (int i = 0; i < sorted.size(); i++)
                    pct.put(sorted.get(i), sorted.size() <= 1 ? 0.0 : (double) i / (sorted.size() - 1));
            }
            recWorks.sort((a, b) -> {
                int c = Double.compare(pct.getOrDefault(a, 0.0), pct.getOrDefault(b, 0.0));
                if (c != 0) return c;
                if (a.score != b.score) return Integer.compare(b.score, a.score);
                return Integer.compare(b.episodes, a.episodes);
            });
        } else {
            boolean hasAi = false;
            for (Work w : recWorks) if (w.aiScore >= 0) { hasAi = true; break; }
            if (hasAi) {
                recWorks.sort((a, b) -> Integer.compare(b.aiScore, a.aiScore));
            } else {
                recWorks.sort((a, b) -> a.score != b.score
                    ? Integer.compare(b.score, a.score)
                    : Integer.compare(b.episodes, a.episodes));
            }
        }
    }

    /** おすすめ候補を集めてスコア順に並べる（ハイブリッド更新の本体） */
    /** カクヨム候補のタグ・作者・話数を作品ページから補う（おすすめの採点をなろうと対等にするため） */
    private void enrichKakuyomuMeta(Work w) throws Exception {
        String workId = w.key.startsWith("kakuyomu:") ? w.key.substring(9) : "";
        String page = fetch(w.url);
        fillKakuyomuMeta(w, page, workId);
        String authorId = firstGroup(page, "\"author\":\\{\"__ref\":\"UserAccount:(\\d+)\"", "");
        if (!authorId.isEmpty()) {
            String name = firstGroup(page,
                "\"UserAccount:" + authorId + "\":\\{[^}]*\"name\":\"([^\"]+)\"", "");
            if (!name.isEmpty()) {
                try { w.author = new org.json.JSONObject("{\"n\":\"" + name + "\"}").optString("n", name); }
                catch (Exception e) { w.author = name; }
            }
        }
        Matcher em = Pattern.compile("\"Episode:(\\d+)\":\\{\"__typename\":\"Episode\"").matcher(page);
        java.util.Set<String> seenEp = new java.util.HashSet<>();
        while (em.find()) seenEp.add(em.group(1));
        if (!seenEp.isEmpty()) w.episodes = seenEp.size();
    }

    private void updateRecommend(boolean manual) {
        if (recRunning) { if (manual) Toast.makeText(this, "更新中です", Toast.LENGTH_SHORT).show(); return; }
        recRunning = true;
        setRecStatus("おすすめを探しています…");
        new Thread(() -> {
            try {
                Profile p = buildProfile();
                if (p.topTags.isEmpty() && p.favAuthors.isEmpty()) {
                    setRecStatus("学習材料がまだありません。検索結果で★／既読を押すか、本棚の作品を「お気に入り」へ入れてください");
                    return;
                }
                java.util.Set<String> hist = knownKeys();
                java.util.Map<String, Work> cand = new java.util.LinkedHashMap<>();
                java.util.Map<String, Integer> scores = new java.util.HashMap<>();
                java.util.Map<String, java.util.Set<String>> why = new java.util.HashMap<>();
                List<String> queries = new ArrayList<>();
                for (int i = 0; i < Math.min(5, p.topTags.size()); i++) queries.add(p.topTags.get(i));
                for (String q : queries) {
                    int qw = p.tagW.getOrDefault(q, 1);
                    try {
                        for (Work w : searchNarou(q, 0, 0, recStatusIdx)) {
                            if (hist.contains(w.key)) continue;
                            cand.putIfAbsent(w.key, w);
                            scores.put(w.key, scores.getOrDefault(w.key, 0) + qw);
                            why.computeIfAbsent(w.key, k -> new java.util.LinkedHashSet<>()).add("タグ「" + q + "」");
                        }
                    } catch (Exception ignored) {}
                    try {
                        for (Work w : searchKakuyomu(q, 0, 0, recStatusIdx)) {
                            if (hist.contains(w.key)) continue;
                            cand.putIfAbsent(w.key, w);
                            scores.put(w.key, scores.getOrDefault(w.key, 0) + qw);
                            why.computeIfAbsent(w.key, k -> new java.util.LinkedHashSet<>()).add("タグ「" + q + "」");
                        }
                    } catch (Exception ignored) {}
                    setRecStatus("おすすめを探しています…（" + cand.size() + "件）");
                }
                for (String author : p.favAuthors) {
                    try {
                        for (Work w : searchNarou(author, 0, 0, recStatusIdx)) {
                            if (hist.contains(w.key)) continue;
                            if (!w.author.equals(author)) continue;
                            cand.putIfAbsent(w.key, w);
                            scores.put(w.key, scores.getOrDefault(w.key, 0) + 10);
                            why.computeIfAbsent(w.key, k -> new java.util.LinkedHashSet<>()).add("お気に入りの作者");
                        }
                    } catch (Exception ignored) {}
                }
                // カクヨムでもお気に入り作者を探す（候補に入れ、情報取得後に作者が一致すれば採点時に加点）
                java.util.Set<String> kakuAuthorCand = new java.util.HashSet<>();
                for (String author : p.favAuthors) {
                    try {
                        int added = 0;
                        for (Work w : searchKakuyomu(author, 0, 0, recStatusIdx)) {
                            if (hist.contains(w.key)) continue;
                            if (cand.putIfAbsent(w.key, w) == null) kakuAuthorCand.add(w.key);
                            if (++added >= 10) break;
                        }
                    } catch (Exception ignored) {}
                }
                // カクヨム候補はタグ・作者・話数が空なので、作品ページから補って対等にする（最大20件）
                List<Work> kaku = new ArrayList<>();
                for (Work w : cand.values())
                    if ("カクヨム".equals(w.site) && w.tags.isEmpty()) kaku.add(w);
                kaku.sort((a, b) -> {
                    boolean aa = kakuAuthorCand.contains(a.key), bb = kakuAuthorCand.contains(b.key);
                    if (aa != bb) return aa ? -1 : 1;
                    return Integer.compare(scores.getOrDefault(b.key, 0), scores.getOrDefault(a.key, 0));
                });
                int enrichMax = Math.min(kaku.size(), 20);
                for (int i = 0; i < enrichMax; i++) {
                    try { enrichKakuyomuMeta(kaku.get(i)); } catch (Exception ignored) {}
                    if (enrichMax > 1) setRecStatus("おすすめを探しています…（カクヨムの情報を取得中 " + (i + 1) + "/" + enrichMax + "）");
                }
                java.util.Set<String> ex = excludedTags();
                List<Work> list = new ArrayList<>();
                int popSeq = 0; // v2.51: 候補を取得した順番（カクヨムの人気順の基準）
                for (Work w : cand.values()) {
                    w.popSeq = popSeq++;
                    if (isNgExcluded(w)) continue; // v2.2: 除外カテゴリ
                    int sc = scores.getOrDefault(w.key, 0);
                    for (String t : w.tags.trim().split("[\\s　]+")) {
                        if (t.isEmpty()) continue;
                        if (ex.contains(t)) { sc = -1; break; }
                        sc += p.tagW.getOrDefault(t, 0);
                    }
                    if (sc < 0) continue;
                    if (!w.genre.isEmpty()) sc += p.genreW.getOrDefault(w.genre, 0);
                    java.util.Set<String> rs = new java.util.LinkedHashSet<>();
                    java.util.Set<String> baseWhy = why.get(w.key);
                    if (baseWhy != null) rs.addAll(baseWhy);
                    // カクヨムは作者検索の加点が付かないので、情報取得後のここで判定する
                    if ("カクヨム".equals(w.site) && !w.author.isEmpty() && p.favAuthors.contains(w.author)) {
                        sc += 10;
                        rs.add("お気に入りの作者");
                    }
                    w.score = sc;
                    w.reason = rs.isEmpty() ? "" : String.join("、", rs) + "が一致";
                    list.add(w);
                }
                list.sort((a, b) -> a.score != b.score
                    ? Integer.compare(b.score, a.score)
                    : Integer.compare(b.episodes, a.episodes));
                if (list.size() > 30) list = list.subList(0, 30);
                java.util.Set<String> fk2 = favKeys();
                for (Work w : list) w.fav = fk2.contains(w.key);
                final List<Work> fin = list;
                runOnUiThread(() -> {
                    recWorks.clear(); recWorks.addAll(fin);
                    applyRecSort(); // v2.51: 選択中の並び順（おすすめ順／人気順）を適用
                    recAdapter.notifyDataSetChanged();
                    snapListHeight(recListView, 4);
                    saveRecCache();
                    setRecStatus("おすすめ " + fin.size() + "件（" + new java.text.SimpleDateFormat(
                        "M月d日 HH:mm", java.util.Locale.JAPAN).format(new java.util.Date()) + " 更新）");
                });
            } catch (Exception e) {
                setRecStatus("おすすめ更新に失敗: " + e.getMessage());
            } finally {
                recRunning = false;
            }
        }).start();
    }

    private void showHistoryDialog() {
        new Thread(() -> {
            final org.json.JSONArray h = loadHistory();
            final List<String> labels = new ArrayList<>();
            final List<String> keys = new ArrayList<>();
            try {
                for (int i = h.length() - 1; i >= 0; i--) {
                    org.json.JSONObject o = h.getJSONObject(i);
                    labels.add((o.optBoolean("fav", false) ? "★ " : "既読 ") + o.optString("title")
                        + "\n" + o.optString("author") + " ・ " + o.optString("site"));
                    keys.add(o.optString("key"));
                }
            } catch (Exception ignored) {}
            runOnUiThread(() -> {
                if (labels.isEmpty()) {
                    Toast.makeText(this, "履歴はまだありません", Toast.LENGTH_SHORT).show();
                    return;
                }
                new android.app.AlertDialog.Builder(this)
                    .setTitle("読書一覧（タップで登録を取り消す）")
                    .setItems(labels.toArray(new String[0]), (d, which) -> {
                        removeHistory(keys.get(which));
                        Toast.makeText(this, "履歴から消しました", Toast.LENGTH_SHORT).show();
                        rebuildRecommendHeader();
                    }).show();
            });
        }).start();
    }

    /** 既存の本棚メタにタグ等が無いものを取り直す */
    private void backfillLibraryMeta() {
        Toast.makeText(this, "本棚の情報を取り直しています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            int done = 0, total = 0;
            File[] fs = bookDir().listFiles((d, n) -> n.toLowerCase().endsWith(".epub"));
            if (fs != null) for (File f : fs) {
                File meta = new File(f.getParentFile(), f.getName() + ".json");
                try {
                    if (!meta.exists()) continue;
                    String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                    org.json.JSONObject o = new org.json.JSONObject(json);
                    if (!o.optString("tags").isEmpty()) continue;
                    String url = o.optString("url");
                    if (url.isEmpty()) continue;
                    total++;
                    Work m = fetchWorkMeta(url);
                    if (m == null) continue;
                    o.put("tags", m.tags); o.put("genre", m.genre); o.put("story", m.story);
                    if (o.optString("author").isEmpty()) o.put("author", m.author);
                    try (FileOutputStream fos = new FileOutputStream(meta)) {
                        fos.write(o.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    Work hw = new Work();
                    hw.title = o.optString("title"); hw.author = o.optString("author");
                    hw.site = o.optString("site"); hw.url = url; hw.key = workKey(url);
                    hw.tags = m.tags; hw.genre = m.genre; hw.story = m.story;
                    addHistory(hw, "お気に入り".equals(categoryOf(f)), "epub");
                    done++;
                } catch (Exception ignored) {}
            }
            final int dn = done, tt = total;
            runOnUiThread(() -> {
                Toast.makeText(this, "取り直し完了: " + dn + " / " + tt + "件", Toast.LENGTH_LONG).show();
                rebuildRecommendHeader();
            });
        }).start();
    }

    // ---- AI連携 ----
    private String aiKey() { return prefs().getString("aiKey" + aiProvider, ""); }

    private static final String[] AI_MODELS = {"gemini-3.5-flash-lite", "gpt-4o-mini", "claude-3-5-haiku-latest"};
    /** 使用するモデル名（設定で変更可。未設定なら標準モデル） */
    private String aiModel() {
        String m = prefs().getString("aiModel" + aiProvider, "").trim();
        return m.isEmpty() ? AI_MODELS[aiProvider] : m;
    }

    /** モデル一覧の中から「おすすめ」を1つ選ぶ（軽量・低価格系の最新を優先） */
    private String recommendModel(List<String> models, int provider) {
        if (models.contains(AI_MODELS[provider])) return AI_MODELS[provider];
        String best = null;
        for (String m : models) {
            boolean cand = provider == 0 ? m.contains("flash-lite")
                : provider == 1 ? m.contains("mini") : m.contains("haiku");
            if (cand && (best == null || m.compareTo(best) > 0)) best = m;
        }
        if (best == null && provider == 0)
            for (String m : models)
                if (m.contains("flash") && (best == null || m.compareTo(best) > 0)) best = m;
        return best != null ? best : models.get(0);
    }

    /** GET（モデル一覧の取得用）。エラー時は応答本文も含める */
    private String httpGet(String url, java.util.Map<String, String> headers) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("GET");
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        if (headers != null) for (java.util.Map.Entry<String, String> e : headers.entrySet())
            c.setRequestProperty(e.getKey(), e.getValue());
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String resp = in == null ? "" : new String(readAll(in), StandardCharsets.UTF_8);
        if (code >= 400) {
            String detail = resp.trim();
            if (detail.length() > 200) detail = detail.substring(0, 200);
            throw new Exception("AIの呼び出しに失敗（HTTP " + code + "）" + (detail.isEmpty() ? "" : ": " + detail));
        }
        return resp;
    }

    /** 接続先のAIに「今使えるモデル一覧」を聞いて、タップで設定できるようにする */
    private void fetchModelList() {
        final String key = (aiKeyInput != null && !aiKeyInput.getText().toString().trim().isEmpty())
            ? aiKeyInput.getText().toString().trim() : aiKey();
        if (key.isEmpty()) {
            Toast.makeText(this, "先にAPIキーを入力してください", Toast.LENGTH_LONG).show();
            return;
        }
        final int provider = aiProvider;
        Toast.makeText(this, "モデル一覧を取得しています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                final List<String> models = new ArrayList<>();
                if (provider == 0) { // Gemini: generateContent対応のものだけ
                    String resp = httpGet("https://generativelanguage.googleapis.com/v1beta/models?key=" + key, null);
                    org.json.JSONArray arr = new org.json.JSONObject(resp).optJSONArray("models");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) {
                        org.json.JSONObject o = arr.getJSONObject(i);
                        org.json.JSONArray methods = o.optJSONArray("supportedGenerationMethods");
                        boolean gen = false;
                        if (methods != null) for (int j = 0; j < methods.length(); j++)
                            if ("generateContent".equals(methods.optString(j))) gen = true;
                        if (!gen) continue;
                        String name = o.optString("name", "").replace("models/", "");
                        if (!name.isEmpty()) models.add(name);
                    }
                } else if (provider == 1) { // OpenAI: チャット系だけに絞る
                    java.util.Map<String, String> h = new java.util.HashMap<>();
                    h.put("Authorization", "Bearer " + key);
                    String resp = httpGet("https://api.openai.com/v1/models", h);
                    org.json.JSONArray arr = new org.json.JSONObject(resp).optJSONArray("data");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) {
                        String id = arr.getJSONObject(i).optString("id", "");
                        if (!(id.startsWith("gpt-") || id.startsWith("chatgpt-") || id.matches("^o[0-9].*"))) continue;
                        if (id.contains("embedding") || id.contains("tts") || id.contains("whisper")
                            || id.contains("image") || id.contains("audio") || id.contains("realtime")
                            || id.contains("transcribe") || id.contains("moderation")) continue;
                        models.add(id);
                    }
                    java.util.Collections.sort(models);
                } else { // Claude
                    java.util.Map<String, String> h = new java.util.HashMap<>();
                    h.put("x-api-key", key);
                    h.put("anthropic-version", "2023-06-01");
                    String resp = httpGet("https://api.anthropic.com/v1/models", h);
                    org.json.JSONArray arr = new org.json.JSONObject(resp).optJSONArray("data");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) {
                        String id = arr.getJSONObject(i).optString("id", "");
                        if (!id.isEmpty()) models.add(id);
                    }
                }
                if (models.isEmpty()) throw new Exception("使えるモデルが見つかりませんでした");
                runOnUiThread(() -> {
                    final String rec = recommendModel(models, provider);
                    final List<String> ordered = new ArrayList<>();
                    ordered.add(rec);
                    for (String m : models) if (!m.equals(rec)) ordered.add(m);
                    android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(
                        this, android.R.layout.simple_list_item_1, ordered) {
                        @Override public View getView(int pos, View cv, android.view.ViewGroup parent) {
                            TextView tv = (TextView) super.getView(pos, cv, parent);
                            String item = getItem(pos);
                            boolean isRec = item.equals(rec);
                            tv.setText(isRec ? item + "（おすすめ）" : item);
                            tv.setTypeface(isRec ? android.graphics.Typeface.DEFAULT_BOLD
                                : android.graphics.Typeface.DEFAULT);
                            tv.setTextColor(cText());
                            return tv;
                        }
                    };
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("利用可能なモデル（タップで設定）")
                        .setAdapter(ad, (d, which) -> {
                            String chosen = ordered.get(which);
                            prefs().edit().putString("aiModel" + provider, chosen).apply();
                            if (aiModelInput != null) aiModelInput.setText(chosen);
                            refreshAiViews();
                            Toast.makeText(this, "モデルを「" + chosen + "」に設定しました", Toast.LENGTH_LONG).show();
                        })
                        .setNegativeButton("キャンセル", null)
                        .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                    "モデル一覧の取得に失敗: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private String httpPost(String url, String jsonBody, java.util.Map<String, String> headers) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setRequestProperty("Content-Type", "application/json");
        if (headers != null) for (java.util.Map.Entry<String, String> e : headers.entrySet())
            c.setRequestProperty(e.getKey(), e.getValue());
        c.setDoOutput(true);
        try (java.io.OutputStream os = c.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String resp = in == null ? "" : new String(readAll(in), StandardCharsets.UTF_8);
        if (code >= 400) {
            String detail = resp == null ? "" : resp.trim();
            if (detail.length() > 200) detail = detail.substring(0, 200);
            throw new Exception("AIの呼び出しに失敗（HTTP " + code + "）" + (detail.isEmpty() ? "" : ": " + detail));
        }
        return resp;
    }

    private Button[] providerBtns;
    /** AI種別のトグルボタン（他の画面のトグルと同じ形式） */
    private View providerToggle() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(lp(0, 6));
        providerBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            Button b = new Button(this);
            b.setText(AI_PROVIDERS[i]);
            b.setTextSize(15);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setAllCaps(false);
            b.setMinHeight(dp(52));
            final int idx = i;
            b.setOnClickListener(v -> {
                aiProvider = idx;
                prefs().edit().putInt("aiProvider", aiProvider).apply();
                if (aiKeyInput != null) {
                    aiKeyInput.setText(prefs().getString("aiKey" + aiProvider, ""));
                    aiKeyInput.setHint(AI_PROVIDERS[aiProvider] + " のAPIキー");
                }
                if (aiModelInput != null)
                    aiModelInput.setText(prefs().getString("aiModel" + aiProvider, AI_MODELS[aiProvider]));
                refreshProviderToggle();
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) bp.leftMargin = dp(4);
            if (i < 2) bp.rightMargin = dp(4);
            row.addView(b, bp);
            providerBtns[i] = b;
        }
        refreshProviderToggle();
        return row;
    }

    private void refreshProviderToggle() {
        if (providerBtns == null) return;
        for (int i = 0; i < 3; i++) {
            boolean sel = i == aiProvider;
            styleToggleBtn(providerBtns[i], sel);
        }
    }

    /** プロバイダに応じたAI呼び出し。応答テキストを返す */
    private String aiChat(String prompt) throws Exception {
        String key = aiKey();
        if (key.isEmpty()) throw new Exception("AIキーが未設定です");
        if (aiProvider == 0) { // Gemini
            org.json.JSONObject body = new org.json.JSONObject();
            org.json.JSONArray contents = new org.json.JSONArray();
            org.json.JSONObject part = new org.json.JSONObject();
            part.put("text", prompt);
            org.json.JSONObject content = new org.json.JSONObject();
            content.put("parts", new org.json.JSONArray().put(part));
            contents.put(content);
            body.put("contents", contents);
            String resp = httpPost("https://generativelanguage.googleapis.com/v1beta/models/" + aiModel() + ":generateContent?key=" + key,
                body.toString(), null);
            org.json.JSONObject o = new org.json.JSONObject(resp);
            org.json.JSONArray parts = o.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                org.json.JSONObject p = parts.getJSONObject(i);
                if (p.optBoolean("thought", false)) continue; // 思考パートは除く
                sb.append(p.optString("text", ""));
            }
            return sb.toString();
        } else if (aiProvider == 1) { // OpenAI
            org.json.JSONObject body = new org.json.JSONObject();
            body.put("model", aiModel());
            org.json.JSONObject msg = new org.json.JSONObject();
            msg.put("role", "user"); msg.put("content", prompt);
            body.put("messages", new org.json.JSONArray().put(msg));
            java.util.Map<String, String> h = new java.util.HashMap<>();
            h.put("Authorization", "Bearer " + key);
            String resp = httpPost("https://api.openai.com/v1/chat/completions", body.toString(), h);
            org.json.JSONObject o = new org.json.JSONObject(resp);
            return o.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        } else { // Claude
            org.json.JSONObject body = new org.json.JSONObject();
            body.put("model", aiModel());
            body.put("max_tokens", 2000);
            org.json.JSONObject msg = new org.json.JSONObject();
            msg.put("role", "user"); msg.put("content", prompt);
            body.put("messages", new org.json.JSONArray().put(msg));
            java.util.Map<String, String> h = new java.util.HashMap<>();
            h.put("x-api-key", key);
            h.put("anthropic-version", "2023-06-01");
            String resp = httpPost("https://api.anthropic.com/v1/messages", body.toString(), h);
            org.json.JSONObject o = new org.json.JSONObject(resp);
            org.json.JSONArray blocks = o.getJSONArray("content");
            StringBuilder sb2 = new StringBuilder();
            for (int i = 0; i < blocks.length(); i++) {
                org.json.JSONObject bl = blocks.getJSONObject(i);
                if ("text".equals(bl.optString("type", "text"))) sb2.append(bl.optString("text", ""));
            }
            return sb2.toString();
        }
    }

    private String extractJson(String text) {
        int a = text.indexOf('{'), b = text.lastIndexOf('}');
        if (a >= 0 && b > a) return text.substring(a, b + 1);
        a = text.indexOf('['); b = text.lastIndexOf(']');
        if (a >= 0 && b > a) return text.substring(a, b + 1);
        return text;
    }

    /** AIで好みを抽出: お気に入りのタグ・あらすじから好みプロファイルを作る */
    private void runAiProfile() {
        if (aiKey().isEmpty()) {
            Toast.makeText(this, "AIキーが未設定です。下の設定でキーを保存してください", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "AIで好みを抽出しています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                List<Work> favs = new ArrayList<>();
                org.json.JSONArray h = loadHistory();
                for (int i = 0; i < h.length(); i++) {
                    org.json.JSONObject o = h.getJSONObject(i);
                    if (!o.optBoolean("fav", false)) continue;
                    Work w = new Work();
                    w.title = o.optString("title"); w.tags = o.optString("tags");
                    w.genre = o.optString("genre"); w.story = o.optString("story");
                    favs.add(w);
                }
                for (org.json.JSONObject o : libraryMetas()) {
                    if (!"お気に入り".equals(o.optString("_category"))) continue;
                    Work w = new Work();
                    w.title = o.optString("title"); w.tags = o.optString("tags");
                    w.genre = o.optString("genre"); w.story = o.optString("story");
                    favs.add(w);
                }
                if (favs.isEmpty()) {
                    runOnUiThread(() -> Toast.makeText(this,
                        "お気に入りがまだありません", Toast.LENGTH_LONG).show());
                    return;
                }
                StringBuilder in = new StringBuilder();
                int n = 0;
                for (Work w : favs) {
                    if (n++ >= 15) break;
                    in.append("・").append(w.title).append("／ジャンル:").append(w.genre)
                      .append("／タグ:").append(w.tags).append("／あらすじ:")
                      .append(w.story.length() > 200 ? w.story.substring(0, 200) : w.story).append("\n");
                }
                String prompt = "次は、ある読者がお気に入りにした小説の一覧です。この読者の好みの傾向（好むテーマ、舞台、主人公像、展開や雰囲気）を分析してください。"
                    + "回答はJSONだけにしてください。形式: {\"profile\":\"好みの傾向を200字以内の文章で\",\"keywords\":[\"検索に使えるキーワードを10個まで\"]}\n\n"
                    + in;
                String text = aiChat(prompt);
                org.json.JSONObject o = new org.json.JSONObject(extractJson(text));
                String prof = o.optString("profile", "");
                org.json.JSONArray kw = o.optJSONArray("keywords");
                org.json.JSONArray save = new org.json.JSONArray();
                if (kw != null) for (int i = 0; i < kw.length(); i++) save.put(kw.getString(i));
                prefs().edit().putString("aiProfileText", prof)
                    .putString("aiKeywords", save.toString()).apply();
                runOnUiThread(() -> {
                    refreshAiViews();
                    rebuildRecommendHeader();
                    Toast.makeText(this, "AIで好みを抽出しました", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                    "AI抽出に失敗: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    /** AI検索: おすすめ候補のあらすじを好みプロファイルと照合して並べ替える */
    private void runAiSearch() {
        if (aiKey().isEmpty()) {
            Toast.makeText(this, "AIキーが未設定です。下の設定でキーを保存してください", Toast.LENGTH_LONG).show();
            return;
        }
        if (recWorks.isEmpty()) {
            Toast.makeText(this, "先に「おすすめを更新」してください", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "AI検索をしています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                // カクヨム候補はあらすじが無いので先に取る（上位10件まで）
                int filled = 0;
                for (Work w : recWorks) {
                    if (filled >= 10) break;
                    if (w.story.isEmpty()) {
                        try {
                            Work m = fetchWorkMeta(w.url);
                            if (m != null) { w.story = m.story; w.tags = m.tags; w.genre = m.genre; w.author = m.author; filled++; }
                        } catch (Exception ignored) {}
                    }
                }
                Profile p = buildProfile();
                String profText = prefs().getString("aiProfileText", "");
                StringBuilder in = new StringBuilder();
                in.append("読者の好み:\n・よく読むタグ: ")
                  .append(String.join("、", p.topTags.subList(0, Math.min(10, p.topTags.size())))).append("\n");
                if (!profText.isEmpty()) in.append("・AIが抽出した好み: ").append(profText).append("\n");
                in.append("\n候補作品:\n");
                int n = 0;
                for (Work w : recWorks) {
                    if (n >= 20) break;
                    in.append(n + 1).append(". ").append(w.title).append("／タグ:").append(w.tags)
                      .append("／あらすじ:")
                      .append(w.story.length() > 150 ? w.story.substring(0, 150) : w.story).append("\n");
                    n++;
                }
                in.append("\n各候補について、この読者への適合度を0〜100で採点し、理由を一言（20字以内）で添えてください。"
                    + "回答はJSON配列だけにしてください。形式: [{\"i\":1,\"score\":85,\"reason\":\"...\"}]");
                String text = aiChat(in.toString());
                org.json.JSONArray arr = new org.json.JSONArray(extractJson(text));
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.getJSONObject(i);
                    int idx = o.optInt("i", 0) - 1;
                    if (idx < 0 || idx >= recWorks.size()) continue;
                    Work w = recWorks.get(idx);
                    w.aiScore = o.optInt("score", 0);
                    w.reason = "AI: " + o.optString("reason", "") + "（適合度" + w.aiScore + "）";
                }
                // v2.51: AIの結果は「おすすめ順」として優先する（従来の動き）。
                // 並び替えの選択もおすすめ順へ戻してから並べ替える
                recSortIdx = 0;
                prefs().edit().putInt("recSort", 0).apply();
                runOnUiThread(() -> refreshRecSortBtns());
                applyRecSort();
                runOnUiThread(() -> {
                    recAdapter.notifyDataSetChanged();
                    snapListHeight(recListView, 4);
                    saveRecCache();
                    setRecStatus("AI検索で並べ替えました");
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                    "AI検索に失敗（通常のおすすめ順のままです）: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }


    // ================= v4.1 履歴タブ・設定タブ =================

    /** 小さなピル型トグル（フラグ行用。ON=プライマリ塗り／OFF=枠のみ）。
        v2.40: サイズ体系（小ピル22dp）に合わせ、ビュー自体の高さ＝見た目の高さにした。
        v2.36〜v2.39 はビュー36dp＋背景の内寄せ（InsetDrawable）で帯だけを細く見せていたが、
        帯と文字の中心がずれて文字の下部が欠けたため、内寄せ方式は廃止した。
        背景はこの中でのみ決める（呼び出し側で生成後に差し替えない。v2.37 の左端欠け対策で、
        strong 引数で太枠もここで選ぶ）。あわせて setSingleLine(true) で単一行として
        測定させ、横幅測定を安定させる
        v2.42: さがす側（big でない方）だけ、見た目の帯22dpのままビューの高さを32dpにして
        タップ範囲を広げた。背景は上下対称（上5dp・下5dp）の内寄せで帯をビューの中央に描く。
        v2.38 の下部欠けは上3dp・下13dp の非対称内寄せが原因で、対称なら帯と文字の中心が
        一致するため起きない。読書一覧の状態ピル（big・28dp）は従来どおり変更しない */
    /** v2.42: 背景を上下対称（上5dp・下5dp）に内寄せする。帯（32−5−5=22dp）を
        高さ32dp のビューの中央に描くため。帯の中心＝ビューの中心＝文字の中心になる */
    private android.graphics.drawable.Drawable bandInset(android.graphics.drawable.Drawable d) {
        return new android.graphics.drawable.InsetDrawable(d, 0, dp(5), 0, dp(5));
    }

    private TextView flagPill(String text, boolean on) {
        return flagPill(text, on, false);
    }

    /** strong=true のときは未選択でも太枠（cBorderStrong）にする（状態ピルの未読／さがすの「選択」用） */
    private TextView flagPill(String text, boolean on, boolean strong) {
        return flagPill(text, on, strong, false);
    }

    /** big=true のときは読書一覧の状態ピル用に中ピル（高さ28dp・文字14sp）にする（背景は必ずこの中で決める） */
    private TextView flagPill(String text, boolean on, boolean strong, boolean big) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(big ? 14 : 12);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextColor(cText());
        b.setGravity(android.view.Gravity.CENTER);
        b.setClickable(true);
        b.setSingleLine(true);
        android.graphics.drawable.Drawable bg;
        if (on) { bg = pillBg(cPrimary()); b.setTextColor(0xFFFFFFFF); }
        else if (strong) { bg = pillOutline(cBorderStrong()); b.setTextColor(cText()); }
        else { bg = pillOutline(cBorderBtn()); b.setTextColor(cText()); }
        // v2.42: さがす側（big でない方）は帯22dpのまま高さ32dp＋対称内寄せでタップ範囲を広げる
        b.setBackground(big ? bg : bandInset(bg));
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, big ? dp(28) : dp(32));
        p.rightMargin = dp(4);
        b.setLayoutParams(p);
        return b;
    }

    /** v2.3: 状態ピル（丸ピル＋「▽」。選ぶものなので太枠で示す。未読以外はプライマリ塗り） */
    private TextView statusPill(Work w) {
        // v2.37: 未読の太枠も flagPill 内で選ぶ（生成後に背景を差し替えない）
        return flagPill(statusLabel(w) + " ▽", w.status != 0, w.status == 0);
    }

    /** 読書一覧専用の状態ピル（v2.40: 中ピル 28dp・文字14sp。flagPill の big で作る） */
    private TextView statusPillBig(Work w) {
        return flagPill(statusLabel(w) + " ▽", w.status != 0, w.status == 0, true);
    }

    /** v2.31: さがす行専用の状態ピル。読書一覧に未登録の作品は、まだ何も決まっていないので
        「未読 ▽」ではなく「選択 ▽」と出す（見た目は未選択ピルと同じ白地＋太枠）。
        登録済みの作品は従来どおり現在の状態名を出す。読書一覧画面では使わない */
    private TextView findStatusPill(Work w) {
        if (!historyKeys().contains(w.key)) {
            // v2.37: 太枠は flagPill 内で選ぶ（生成後に背景を差し替えない。左端欠けの対策）
            return flagPill("選択 ▽", false, true);
        }
        return statusPill(w);
    }

    /** v2.3: アニメピル（付け外しのトグル。状態ピルより一段弱い見た目にする:
        OFFは細いグレー枠＋グレー文字、ONはプライマリ塗り）。v2.36で TextView 化（flagPill と同じ作り）。
        v2.40: 小ピル22dp化し内寄せを廃止。v2.39 の center 変種（読書一覧用の帯の中心合わせ）も、
        ビュー自体の高さ＝見た目の高さにしたことで不要になり廃止（背景は必ずこの中で決める）
        v2.42: さがす側だけ wide 変種（帯22dpのまま高さ32dp＋対称内寄せ）でタップ範囲を広げる。
        読書一覧側は従来どおり高さ22dp（背景は必ずこの中で決める） */
    private TextView animePill(boolean on) {
        return animePill(on, false);
    }

    private TextView animePill(boolean on, boolean wide) {
        TextView b = new TextView(this);
        b.setText("アニメ");
        b.setTextSize(12);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextColor(cText());
        b.setGravity(android.view.Gravity.CENTER);
        b.setClickable(true);
        android.graphics.drawable.Drawable bg;
        if (on) { bg = pillBg(cPrimary()); b.setTextColor(0xFFFFFFFF); }
        else { bg = roundBg(cCard(), cBorderBtn(), 1, 999); b.setTextColor(cSub()); }
        b.setBackground(wide ? bandInset(bg) : bg);
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, wide ? dp(32) : dp(22));
        p.rightMargin = dp(2);
        b.setLayoutParams(p);
        return b;
    }

    /** v2.3: 押して決める系の四角ボタン（角丸約4dp）: 「✓ 既読」「✕ 除外」。
        v2.36で TextView 化（flagPill と同じ作り）。v2.40: 小ピル22dp化し内寄せを廃止
        v2.42: さがす行専用（WorkAdapter でのみ使用）なので、帯22dpのまま高さ32dp＋
        対称内寄せにしてタップ範囲を広げる（背景は必ずこの中で決める） */
    private TextView actionRect(String text) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(12);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextColor(cText());
        b.setGravity(android.view.Gravity.CENTER);
        b.setClickable(true);
        b.setBackground(bandInset(roundBg(cCard(), cBorderStrong(), 2, 4)));
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(32));
        p.rightMargin = dp(4);
        b.setLayoutParams(p);
        return b;
    }

    /** v2.3: ダウンロード対象にする黒丸ボタン（約30dp。v2.2の四角ボタンより大きくした） */
    private Button dlCircleButton() {
        Button b = new Button(this);
        b.setText("↓");
        b.setTextSize(15);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setBackground(pillBg(cPrimary()));
        b.setTextColor(0xFFFFFFFF);
        b.setMinWidth(0); b.setMinHeight(0);
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(30), dp(30));
        p.leftMargin = dp(4);
        b.setLayoutParams(p);
        return b;
    }

    /** 状態を選ぶダイアログ（表示順は未読・予定・保留・読書中・既読・中断・対象外）。選んだら履歴へ保存して after を呼ぶ */
    private void showStatusChooser(final Work w, final Runnable after) {
        final String[] labels = new String[LIST_STATUS_ORDER.length];
        for (int i = 0; i < LIST_STATUS_ORDER.length; i++)
            labels[i] = statusLabel(LIST_STATUS_ORDER[i], LIST_STATUS_ORDER[i] == 1 && w.everRead);
        new android.app.AlertDialog.Builder(this)
            .setTitle("状態を選ぶ")
            .setItems(labels, (d, which) -> {
                setHistoryStatus(w, LIST_STATUS_ORDER[which]);
                Toast.makeText(this, "「" + statusLabel(w) + "」にしました", Toast.LENGTH_SHORT).show();
                if (after != null) after.run();
            }).show();
    }

    /** カテゴリチップの長押しメニュー（名前変更・削除） */
    private void showListCatMenu(final String name) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリ: " + name)
            .setItems(new String[]{"名前を変更", "削除"}, (d, which) -> {
                if (which == 0) {
                    final EditText input = new EditText(this);
                    input.setSingleLine(true);
                    input.setText(name);
                    styleInput(input);
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("カテゴリ名を変更")
                        .setView(input)
                        .setPositiveButton("変更", (d2, w2) -> {
                            String nn = input.getText().toString().trim();
                            if (nn.isEmpty() || nn.equals(name)) return;
                            List<String> cats = loadListCats();
                            cats.remove(name);
                            if (!cats.contains(nn)) cats.add(nn);
                            saveStringList("listCats", cats);
                            try {
                                org.json.JSONArray h = loadHistory();
                                for (int i = 0; i < h.length(); i++) {
                                    org.json.JSONObject o = h.getJSONObject(i);
                                    if (name.equals(o.optString("cat"))) o.put("cat", nn);
                                }
                                saveHistory(h);
                            } catch (Exception ignored) {}
                            if (name.equals(histCatFilter)) histCatFilter = nn;
                            rebuildHistGenreBar();
                            reloadHistory();
                        })
                        .setNegativeButton("キャンセル", null)
                        .show();
                } else {
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("カテゴリを削除")
                        .setMessage("「" + name + "」を削除します。このカテゴリの作品は「未分類」に戻ります。")
                        .setPositiveButton("削除", (d2, w2) -> {
                            List<String> cats = loadListCats();
                            cats.remove(name);
                            saveStringList("listCats", cats);
                            try {
                                org.json.JSONArray h = loadHistory();
                                for (int i = 0; i < h.length(); i++) {
                                    org.json.JSONObject o = h.getJSONObject(i);
                                    if (name.equals(o.optString("cat"))) o.put("cat", "");
                                }
                                saveHistory(h);
                            } catch (Exception ignored) {}
                            if (name.equals(histCatFilter)) histCatFilter = null;
                            rebuildHistGenreBar();
                            reloadHistory();
                        })
                        .setNegativeButton("キャンセル", null)
                        .show();
                }
            }).show();
    }

    /** カテゴリの新規作成ダイアログ */
    private void showNewListCatDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("カテゴリ名");
        styleInput(input);
        new android.app.AlertDialog.Builder(this)
            .setTitle("カテゴリを追加")
            .setView(input)
            .setPositiveButton("追加", (d, w) -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) return;
                addListCat(name);
                rebuildHistGenreBar();
                Toast.makeText(this, "カテゴリ「" + name + "」を追加しました", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    /** AIでカテゴリを整理: 全履歴作品へカテゴリを提案させ、プレビュー確認のうえ適用する */
    private void runAiCategorize() {
        if (aiKey().isEmpty()) {
            Toast.makeText(this, "AIキーが未設定です。「設定」タブでAIキーを保存すると使えます", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "AIにカテゴリを考えてもらっています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                org.json.JSONArray h = loadHistory();
                if (h.length() == 0) {
                    runOnUiThread(() -> Toast.makeText(this, "読書一覧に作品がまだありません", Toast.LENGTH_LONG).show());
                    return;
                }
                List<String> cats = loadListCats();
                StringBuilder in = new StringBuilder();
                in.append("現在のカテゴリ一覧: ").append(cats.isEmpty() ? "（なし）" : String.join("、", cats)).append("\n\n作品一覧:\n");
                final List<String> keys = new ArrayList<>();
                final List<String> titles = new ArrayList<>();
                for (int i = 0; i < h.length(); i++) {
                    org.json.JSONObject o = h.getJSONObject(i);
                    keys.add(o.optString("key")); titles.add(o.optString("title"));
                    String story = o.optString("story");
                    if (story.length() > 100) story = story.substring(0, 100);
                    in.append(i + 1).append(". ").append(o.optString("title"))
                      .append("／ジャンル:").append(o.optString("genre"))
                      .append("／タグ:").append(o.optString("tags"))
                      .append("／あらすじ:").append(story).append("\n");
                }
                String prompt = "次は小説の読書一覧です。各作品に最も合うカテゴリを1つ付けてください。"
                    + "既存のカテゴリ（現在のカテゴリ一覧）を優先して使い、合うものが無い場合だけ新しいカテゴリ名を提案してください。"
                    + "カテゴリ名は短く（10字以内）してください。"
                    + "回答はJSON配列だけにしてください。形式: [{\"i\":1,\"cat\":\"カテゴリ名\"}]\n\n" + in;
                String text = aiChat(prompt);
                String resp = text == null ? "" : text;
                int a = resp.indexOf('['), bb = resp.lastIndexOf(']');
                if (a >= 0 && bb > a) resp = resp.substring(a, bb + 1);
                org.json.JSONArray arr = new org.json.JSONArray(resp);
                final java.util.Map<String, String> plan = new java.util.LinkedHashMap<>();
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.getJSONObject(i);
                    int idx = o.optInt("i", 0) - 1;
                    String cat = o.optString("cat", "").trim();
                    if (idx < 0 || idx >= keys.size() || cat.isEmpty()) continue;
                    plan.put(keys.get(idx), cat);
                }
                if (plan.isEmpty()) {
                    runOnUiThread(() -> Toast.makeText(this, "AIから有効な提案が返りませんでした", Toast.LENGTH_LONG).show());
                    return;
                }
                final List<String> pKeys = new ArrayList<>(plan.keySet());
                final String[] labels = new String[pKeys.size()];
                for (int i = 0; i < pKeys.size(); i++) {
                    int ti = keys.indexOf(pKeys.get(i));
                    labels[i] = (ti >= 0 ? titles.get(ti) : "") + " → " + plan.get(pKeys.get(i));
                }
                runOnUiThread(() -> new android.app.AlertDialog.Builder(this)
                    .setTitle("AIのカテゴリ案（適用しますか？）")
                    .setItems(labels, null)
                    .setPositiveButton("適用する", (d, w) -> {
                        try {
                            org.json.JSONArray hh = loadHistory();
                            for (int i = 0; i < hh.length(); i++) {
                                org.json.JSONObject o = hh.getJSONObject(i);
                                String c = plan.get(o.optString("key"));
                                if (c != null) { o.put("cat", c); addListCat(c); }
                            }
                            saveHistory(hh);
                        } catch (Exception ignored) {}
                        rebuildHistGenreBar();
                        reloadHistory();
                        Toast.makeText(this, "カテゴリを適用しました", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("やめる", null)
                    .show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                    "AI整理に失敗: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private View buildHistoryScreen() {
        LinearLayout root = screenRoot();
        // v2.35: 見出しと件数行を1行に統合して上部を詰める（historyInfo は従来どおり他所から setText される）
        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        headRow.setLayoutParams(lp(6, 2));
        TextView headTitle = new TextView(this);
        headTitle.setText("読書一覧");
        headTitle.setTextSize(20); headTitle.setTextColor(cText());
        headTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        headRow.addView(headTitle);
        historyInfo = new TextView(this);
        historyInfo.setTextSize(14); historyInfo.setTextColor(cText());
        historyInfo.setSingleLine(true);
        historyInfo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hip = new LinearLayout.LayoutParams(0, -2, 1);
        hip.leftMargin = dp(10);
        historyInfo.setLayoutParams(hip);
        headRow.addView(historyInfo);
        root.addView(headRow);
        // v2.3: 更新チェック行
        LinearLayout updRow = new LinearLayout(this);
        updRow.setOrientation(LinearLayout.HORIZONTAL);
        updRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        updRow.setLayoutParams(lp(0, 2));
        updCheckBtn = new Button(this);
        updCheckBtn.setText("更新チェック");
        stylePrimaryBtn(updCheckBtn);
        updCheckBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        updCheckBtn.setTextSize(15);
        updCheckBtn.setAllCaps(false);
        updCheckBtn.setMinHeight(dp(32));
        updCheckBtn.setPadding(dp(14), dp(3), dp(14), dp(3));
        updCheckBtn.setOnClickListener(v -> startUpdateCheck());
        updRow.addView(updCheckBtn);
        updCheckInfo = new TextView(this);
        updCheckInfo.setTextSize(14); updCheckInfo.setTextColor(cSub());
        LinearLayout.LayoutParams uip = new LinearLayout.LayoutParams(-2, -2);
        uip.leftMargin = dp(10);
        updCheckInfo.setLayoutParams(uip);
        updRow.addView(updCheckInfo);
        root.addView(updRow);
        refreshUpdCheckInfo();
        // v2.3: 検索欄＋並び替え
        LinearLayout findRow = new LinearLayout(this);
        findRow.setOrientation(LinearLayout.HORIZONTAL);
        findRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        findRow.setLayoutParams(lp(0, 2));
        histSearchInput = new EditText(this);
        histSearchInput.setSingleLine(true);
        histSearchInput.setHint("タイトル・作者で検索");
        styleInput(histSearchInput);
        histSearchInput.setTextSize(16);
        // v2.31: 右端の一括消去ボタンに文字が重ならないよう右パディングを広げる
        // v2.40: 並び替えボタンと高さをそろえるため高さ固定・縦パディング0にし、
        // 文字は縦中央に置く（右パディング44dp は一括消去ボタン用に維持）
        // v2.44: 並び替えピルの中ピル（28dp）化に合わせ、検索欄も 28dp にそろえる
        histSearchInput.setPadding(histSearchInput.getPaddingLeft(), 0,
            dp(44), 0);
        histSearchInput.setGravity(android.view.Gravity.CENTER_VERTICAL);
        histSearchInput.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, dp(28)));
        histSearchInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            public void onTextChanged(CharSequence cs, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                histQuery = e.toString().trim();
                // v2.31: 文字があるときだけ一括消去ボタンを出す
                if (histClearBtn != null) histClearBtn.setVisibility(e.length() > 0 ? View.VISIBLE : View.GONE);
                applyHistoryFilter();
            }
        });
        // v2.31: 検索欄＋一括消去ボタン（文字があるときだけ右端に「✕」。押すと検索語が消えて一覧が戻る）
        android.widget.FrameLayout searchWrap = new android.widget.FrameLayout(this);
        LinearLayout.LayoutParams swp = new LinearLayout.LayoutParams(0, -2, 1);
        swp.rightMargin = dp(6);
        searchWrap.setLayoutParams(swp);
        searchWrap.addView(histSearchInput);
        histClearBtn = new Button(this);
        histClearBtn.setText("✕");
        histClearBtn.setTextSize(13);
        histClearBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        histClearBtn.setAllCaps(false);
        histClearBtn.setBackground(pillBg(cPrimary()));
        histClearBtn.setTextColor(0xFFFFFFFF);
        histClearBtn.setMinWidth(0); histClearBtn.setMinHeight(0);
        histClearBtn.setPadding(0, 0, 0, 0);
        android.widget.FrameLayout.LayoutParams clp = new android.widget.FrameLayout.LayoutParams(dp(28), dp(28));
        clp.gravity = android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL;
        clp.rightMargin = dp(8);
        histClearBtn.setLayoutParams(clp);
        histClearBtn.setVisibility(View.GONE);
        histClearBtn.setOnClickListener(v -> histSearchInput.setText(""));
        searchWrap.addView(histClearBtn);
        findRow.addView(searchWrap);
        findRow.addView(histSortButton());
        root.addView(findRow);
        histFavScroll = new android.widget.HorizontalScrollView(this);
        histFavBar = new LinearLayout(this);
        histFavBar.setOrientation(LinearLayout.HORIZONTAL);
        // v2.40: 右端に ＞ マーク（幅17dp）ぶん以上の余白を足し、最後のチップがマークの下に隠れないようにする
        histFavBar.setPadding(0, 0, dp(21), 0);
        histFavScroll.addView(histFavBar);
        histFavMarkL = chipMark();
        histFavMarkR = chipMark();
        root.addView(chipScrollWrap(histFavScroll, histFavMarkL, histFavMarkR, true), lp(2, 2));
        rebuildHistFavBar();
        histGenreScroll = new android.widget.HorizontalScrollView(this);
        histGenreBar = new LinearLayout(this);
        histGenreBar.setOrientation(LinearLayout.HORIZONTAL);
        // v2.40: 状態チップ列と同じく右端に余白を足す
        histGenreBar.setPadding(0, 0, dp(21), 0);
        histGenreScroll.addView(histGenreBar);
        histGenreMarkL = chipMark();
        histGenreMarkR = chipMark();
        root.addView(chipScrollWrap(histGenreScroll, histGenreMarkL, histGenreMarkR, false), lp(0, 4));
        Button aiCatsBtn = new Button(this);
        aiCatsBtn.setText("AIでカテゴリを整理");
        styleButton(aiCatsBtn);
        // v2.35: 上部を詰めるため、この画面のAIボタンだけ高さと余白を個別に詰める
        // v2.40: サイズ体系（ボタン32dp）に合わせ最小高も 32dp にそろえる
        aiCatsBtn.setMinHeight(dp(32));
        aiCatsBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        aiCatsBtn.setTextSize(15);
        aiCatsBtn.setLayoutParams(lp(0, 2));
        aiCatsBtn.setOnClickListener(v -> runAiCategorize());
        root.addView(aiCatsBtn);
        histEmptyView = new TextView(this);
        histEmptyView.setText("該当する作品がありません");
        histEmptyView.setTextSize(16); histEmptyView.setTextColor(cSub());
        histEmptyView.setGravity(android.view.Gravity.CENTER);
        histEmptyView.setPadding(0, dp(16), 0, dp(8));
        histEmptyView.setVisibility(View.GONE);
        root.addView(histEmptyView);
        ListView lv = new ListView(this);
        histListView = lv;
        historyAdapter = new android.widget.BaseAdapter() {
            public int getCount() { return historyWorks.size(); }
            public Object getItem(int p) { return historyWorks.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int pos, View convert, android.view.ViewGroup parent) {
                Work w = historyWorks.get(pos);
                w.fav = historyFavs.get(pos);
                // v2.32: さがす行と同じ形（タイトルは行幅いっぱい、ボタン類は行の下端にそろえる）
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(cCard());
                row.setPadding(dp(10), dp(6), dp(12), dp(6));
                TextView tv = new TextView(MainActivity.this);
                tv.setText(w.title);
                tv.setTextColor(cText()); tv.setTextSize(16);
                tv.setMinLines(1); tv.setMaxLines(1);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                // v2.3: タイトル行（右端に新着話数バッジ）
                LinearLayout titleRow = new LinearLayout(MainActivity.this);
                titleRow.setOrientation(LinearLayout.HORIZONTAL);
                titleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
                titleRow.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
                int bd = updBadgeFor(w.key);
                if (bd > 0) {
                    TextView bdg = new TextView(MainActivity.this);
                    bdg.setText("+" + bd + "話");
                    bdg.setTextSize(13);
                    bdg.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    bdg.setTextColor(cText());
                    bdg.setBackground(roundBg(cCard(), cPrimary(), 2, 6));
                    bdg.setPadding(dp(6), dp(2), dp(6), dp(2));
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
                    blp.leftMargin = dp(6);
                    bdg.setLayoutParams(blp);
                    titleRow.addView(bdg);
                }
                row.addView(titleRow);
                TextView av = new TextView(MainActivity.this);
                StringBuilder a = new StringBuilder();
                if (!w.author.isEmpty()) a.append(w.author).append(" ・ ");
                if (!w.site.isEmpty()) a.append(w.site);
                if (w.serial != 0) a.append(" ・ ").append(serialLabel(w.serial));
                // v2.31: 話数と保存話数を併記する（「+n話」バッジの差が目で追えるように）
                if (w.episodes > 0) {
                    a.append(" ・ 全").append(w.episodes).append("話");
                    if (w.libEpisodes > 0) a.append("（保存 ").append(w.libEpisodes).append("話）");
                } else if (w.libEpisodes > 0) {
                    a.append(" ・ 保存 ").append(w.libEpisodes).append("話");
                }
                if (!w.genre.isEmpty()) a.append(" ・ ").append(w.genre);
                // v2.34: カテゴリ行を廃止し、作者行の末尾へ統合する（ジャンルと同名のときは二重表示しない）
                String catLabel = w.cat.isEmpty() ? "未分類" : w.cat;
                if (!catLabel.equals(w.genre)) a.append(" ・ ").append(catLabel);
                av.setText(a.toString());
                // v2.39: リストのメタ行は全画面 15sp に統一（タイトルは 16sp のまま）
                av.setTextColor(cText()); av.setTextSize(15);
                av.setSingleLine(true);
                av.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(av);
                // v2.40: ボタン行は縦中央そろえ（左=状態ピル、右=アニメ／★／📖・⬇）
                LinearLayout flags = new LinearLayout(MainActivity.this);
                flags.setOrientation(LinearLayout.HORIZONTAL);
                flags.setGravity(android.view.Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
                flp.topMargin = dp(2);
                flags.setLayoutParams(flp);
                // v2.40: 読書一覧の状態ピルは中ピル版（28dp・文字14sp。大きさは部品側で決まる）
                TextView stPill = statusPillBig(w);
                stPill.setOnClickListener(v -> showStatusChooser(w, () -> refreshHistRow(w)));
                flags.addView(stPill);
                // 右側グループを右端へ押し出すためのスペーサー
                View spacer = new View(MainActivity.this);
                flags.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
                LinearLayout side = new LinearLayout(MainActivity.this);
                side.setOrientation(LinearLayout.HORIZONTAL);
                side.setGravity(android.view.Gravity.CENTER_VERTICAL);
                // アニメピルは★の左隣（トグル系を右側にまとめる）
                TextView anPill = animePill(w.anime);
                anPill.setTextSize(13);
                anPill.setOnClickListener(v -> { setHistoryAnime(w, !w.anime); refreshHistRow(w); });
                side.addView(anPill);
                Button star = new Button(MainActivity.this);
                star.setText(w.fav ? "★" : "☆");
                star.setTextSize(24); star.setTextColor(cStar());
                star.setBackgroundColor(0x00000000);
                star.setMinWidth(dp(36)); star.setMinHeight(dp(36));
                star.setPadding(0, 0, 0, 0);
                star.setOnClickListener(v -> {
                    boolean nf = !w.fav;
                    setHistoryFav(w.key, nf);
                    // 本棚の本はカテゴリも合わせる
                    if (w.libFile != null) setCategory(w.libFile, nf ? "お気に入り" : "既読");
                    int ai = histAllWorks.indexOf(w);
                    if (ai >= 0) histAllFavs.set(ai, nf);
                    int di = historyWorks.indexOf(w);
                    if (di >= 0) historyFavs.set(di, nf);
                    w.fav = nf;
                    w.upd = System.currentTimeMillis();
                    refreshHistRow(w);
                });
                side.addView(star);
                Button icon = new Button(MainActivity.this);
                icon.setText(w.inLib ? "📖" : "⬇");
                icon.setTextSize(21); icon.setTextColor(cText());
                icon.setBackgroundColor(0x00000000);
                icon.setMinWidth(dp(36)); icon.setMinHeight(dp(36));
                icon.setPadding(0, 0, 0, 0);
                icon.setOnClickListener(v -> {
                    if (w.inLib && w.libFile != null) openBook(w.libFile);
                    else {
                        urlInput.setText(w.url);
                        showDownloadTarget(w);
                        showScreen(findScreen);
                        scrollToDownload();
                    }
                });
                side.addView(icon);
                flags.addView(side);
                row.addView(flags);
                row.setOnLongClickListener(v -> { showWorkInfo(w); return true; });
                tv.setOnLongClickListener(v -> { showWorkInfo(w); return true; });
                av.setOnLongClickListener(v -> { showWorkInfo(w); return true; });
                return row;
            }
        };
        lv.setAdapter(historyAdapter);
        styleList(lv);
        // v2.2: 行タップでは何もしない（操作はフラグ・ボタン・長押しだけ）
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    /** v2.3: 更新チェックの最終確認日時を表示する */
    private void refreshUpdCheckInfo() {
        if (updCheckInfo == null) return;
        long t = prefs().getLong("updCheckTime", 0);
        updCheckInfo.setText(t > 0 ? "最終確認 " + new java.text.SimpleDateFormat(
            "M/d HH:mm", java.util.Locale.JAPAN).format(new java.util.Date(t)) : "まだ確認していません");
    }

    /** v2.3: 読書一覧の並び替えボタン（タップで 登録順→タイトル順→最近変更順。選択は保存する）
        v2.40: 検索入力欄と高さをそろえるため、ピル形のまま高さ32dpにした */
    private TextView histSortButton() {
        final String[] labels = {"登録順", "タイトル順", "最近変更順"};
        histSort = prefs().getInt("histSort", 0);
        if (histSort < 0 || histSort > 2) histSort = 0;
        // v2.44: TextView 化して中ピル（28dp）にそろえる（Button は端末側の
        // 最小高さが勝って縮まないため）。見た目は従来の枠線ボタンと同じ
        final TextView b = new TextView(this);
        b.setBackground(pillOutline(cBorderStrong()));
        b.setTextColor(cText());
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextSize(14);
        b.setGravity(android.view.Gravity.CENTER);
        b.setSingleLine(true);
        b.setClickable(true);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(28)));
        b.setText("並び替え：" + labels[histSort] + " ▽");
        b.setOnClickListener(v -> {
            histSort = (histSort + 1) % labels.length;
            prefs().edit().putInt("histSort", histSort).apply();
            b.setText("並び替え：" + labels[histSort] + " ▽");
            applyHistoryFilter();
        });
        return b;
    }

    /** v2.3: 横スクロールするチップ列の端に重ねるマーク（表示専用で押せない） */
    private TextView chipMark() {
        TextView t = new TextView(this);
        t.setTextSize(11);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setTextColor(cText());
        // v2.31: 細い縦長の四角で囲む（中は背景色で塗り、後ろのチップが透けないようにする）
        t.setBackground(roundBg(cBg(), cBorderStrong(), 2, 2));
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(0, 0, 0, 0);
        t.setVisibility(View.GONE);
        return t;
    }

    /** v2.3: チップ列（HorizontalScrollView）を端マーク付きで包む */
    private View chipScrollWrap(final android.widget.HorizontalScrollView hsv,
            final TextView markL, final TextView markR, final boolean favBar) {
        android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
        wrap.addView(hsv, new android.widget.FrameLayout.LayoutParams(-1, -2));
        android.widget.FrameLayout.LayoutParams lpL = new android.widget.FrameLayout.LayoutParams(dp(17), -1);
        lpL.gravity = android.view.Gravity.LEFT;
        wrap.addView(markL, lpL);
        android.widget.FrameLayout.LayoutParams lpR = new android.widget.FrameLayout.LayoutParams(dp(17), -1);
        lpR.gravity = android.view.Gravity.RIGHT;
        wrap.addView(markR, lpR);
        hsv.setOnScrollChangeListener((v, x, y, ox, oy) -> updateChipMarks(favBar));
        hsv.post(() -> updateChipMarks(favBar));
        return wrap;
    }

    /** v2.3: チップ列のスクロール位置に応じて端マークを出す/消す
        （右に続きがあるときだけ「＞」、左に戻れるときだけ「＜」） */
    private void updateChipMarks(boolean favBar) {
        android.widget.HorizontalScrollView hsv = favBar ? histFavScroll : histGenreScroll;
        LinearLayout bar = favBar ? histFavBar : histGenreBar;
        TextView ml = favBar ? histFavMarkL : histGenreMarkL;
        TextView mr = favBar ? histFavMarkR : histGenreMarkR;
        if (hsv == null || bar == null || ml == null || mr == null) return;
        ml.setText("＜");
        mr.setText("＞");
        int max = bar.getWidth() - hsv.getWidth();
        int x = hsv.getScrollX();
        ml.setVisibility(max > 0 && x > 2 ? View.VISIBLE : View.GONE);
        mr.setVisibility(max > 0 && x < max - 2 ? View.VISIBLE : View.GONE);
    }

    // ---- v2.3: 連載の更新チェック ----
    /** 新着話数バッジ（key→増えた話数）を prefs「updBadges」に保存する */
    private java.util.Map<String, Integer> loadUpdBadgeMap() {
        if (updBadgeMap != null) return updBadgeMap;
        updBadgeMap = new java.util.HashMap<>();
        try {
            org.json.JSONObject o = new org.json.JSONObject(prefs().getString("updBadges", "{}"));
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                int v = o.optInt(k, 0);
                if (v > 0) updBadgeMap.put(k, v);
            }
        } catch (Exception ignored) {}
        return updBadgeMap;
    }

    private void saveUpdBadgeMap() {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            for (java.util.Map.Entry<String, Integer> e : loadUpdBadgeMap().entrySet())
                if (e.getValue() > 0) o.put(e.getKey(), e.getValue());
            prefs().edit().putString("updBadges", o.toString()).apply();
        } catch (Exception ignored) {}
    }

    private int updBadgeFor(String key) { return loadUpdBadgeMap().getOrDefault(key, 0); }

    /** v2.31: 本棚EPUBのサイドカー（.json）に記録された保存話数を返す。取れなければ -1 */
    private int sidecarEpisodes(Work w) {
        if (w.libFile == null) return -1;
        try {
            File meta = new File(w.libFile.getParentFile(), w.libFile.getName() + ".json");
            if (!meta.exists()) return -1;
            org.json.JSONObject o = new org.json.JSONObject(new String(
                java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8));
            return o.has("episodes") ? (int) o.optLong("episodes", -1) : -1;
        } catch (Exception e) { return -1; }
    }

    /** 作品の最新話数と連載状態をサイトから取る。戻り値 {最新話数, 連載状態} */
    private int[] fetchLatestInfo(Work w) throws Exception {
        if (w.url.contains("syosetu.com")) {
            Work m = fetchWorkMeta(w.url);
            if (m == null) throw new Exception("作品情報を取得できませんでした");
            return new int[]{m.episodes, m.serial};
        }
        if (w.url.contains("kakuyomu.jp")) {
            String page = fetch(w.url);
            Work tmp = new Work();
            fillKakuyomuMeta(tmp, page, "");
            java.util.Set<String> seen = new java.util.HashSet<>();
            Matcher em = Pattern.compile("\"Episode:(\\d+)\":\\{\"__typename\":\"Episode\"").matcher(page);
            while (em.find()) seen.add(em.group(1));
            if (seen.isEmpty()) {
                Matcher lm = Pattern.compile("href=\"/works/\\d+/episodes/(\\d+)\"").matcher(page);
                while (lm.find()) seen.add(lm.group(1));
            }
            return new int[]{seen.size(), tmp.serial};
        }
        throw new Exception("対応していないURLです");
    }

    /** v2.3: 読書一覧の「更新チェック」。本棚（ライブラリ）にEPUBがある連載作品の
        新着話数をまとめて確認し、増えた作品に「+n話」バッジを付ける。
        完結・短編は対象外（判定できない作品は話数比較だけ行う）。実行中はボタンが中止になる */
    private void startUpdateCheck() {
        if (updChecking) {
            updCancel = true;
            if (updCheckBtn != null) updCheckBtn.setEnabled(false);
            if (updCheckInfo != null) updCheckInfo.setText("中止しています…");
            return;
        }
        final List<Work> targets = new ArrayList<>();
        for (Work w : histAllWorks) {
            if (!w.inLib || w.url.isEmpty()) continue;
            if (w.serial == 2 || w.serial == 3) continue;
            targets.add(w);
        }
        if (targets.isEmpty()) {
            Toast.makeText(this, "チェックできる連載作品がありません（本棚にある作品が対象です）", Toast.LENGTH_LONG).show();
            return;
        }
        updChecking = true;
        updCancel = false;
        if (updCheckBtn != null) updCheckBtn.setText("中止する");
        new Thread(() -> {
            int done = 0, news = 0, fails = 0;
            java.util.Map<String, Integer> badges = loadUpdBadgeMap();
            for (final Work w : targets) {
                if (updCancel) break;
                done++;
                final int d = done, total = targets.size();
                runOnUiThread(() -> { if (updCheckInfo != null) updCheckInfo.setText("更新チェック中… " + d + "/" + total + "件"); });
                try {
                    int[] li = fetchLatestInfo(w);
                    if (li[1] != 0 && li[1] != w.serial) {
                        w.serial = li[1];
                        putHistoryField(w.key, "serial", li[1]);
                        // 履歴に無い本棚作品はサイドカー側へも残す
                        if (w.libFile != null) {
                            try {
                                File meta = new File(w.libFile.getParentFile(), w.libFile.getName() + ".json");
                                if (meta.exists()) {
                                    org.json.JSONObject mo = new org.json.JSONObject(new String(
                                        java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8));
                                    mo.put("serial", li[1]);
                                    try (FileOutputStream fos = new FileOutputStream(meta)) {
                                        fos.write(mo.toString().getBytes(StandardCharsets.UTF_8));
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                    if (li[0] > 0) {
                        // v2.31: 基準は履歴データの話数ではなく、サイドカーに記録された保存話数。
                        // 履歴側が0の作品で最新話数そのままがバッジに出る不具合があったため
                        int saved = sidecarEpisodes(w);
                        if (saved >= 0) {
                            if (li[0] > saved) { badges.put(w.key, li[0] - saved); news++; }
                            else badges.remove(w.key);
                        } else {
                            // サイドカーから話数が取れない作品はバッジ判定の対象外（根拠のないバッジは消す）
                            badges.remove(w.key);
                        }
                    }
                } catch (Exception e) { fails++; }
                try { Thread.sleep(200); } catch (Exception ignored) {}
            }
            saveUpdBadgeMap();
            final boolean cancelled = updCancel;
            if (!cancelled) prefs().edit().putLong("updCheckTime", System.currentTimeMillis()).apply();
            final int fNews = news, fFails = fails, fDone = done;
            runOnUiThread(() -> {
                updChecking = false;
                if (updCheckBtn != null) { updCheckBtn.setText("更新チェック"); updCheckBtn.setEnabled(true); }
                refreshUpdCheckInfo();
                applyHistoryFilter();
                Toast.makeText(this, cancelled
                    ? "更新チェックを中止しました（" + fDone + "件まで確認）"
                    : "更新チェック完了: 新着があった作品 " + fNews + "件" + (fFails > 0 ? " ・ 失敗 " + fFails + "件" : ""),
                    Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    /** v2.3: 現在のフィルタ（状態・カテゴリ・検索語）に作品が合うか */
    private boolean histFilterMatch(Work w, boolean fav) {
        if (histStatusFilter >= 0 && histStatusFilter <= 6 && w.status != histStatusFilter) return false;
        if (histStatusFilter == 7 && !w.anime) return false;
        if (histStatusFilter == 8 && !fav) return false;
        if (histCatFilter != null && !histCatFilter.equals(w.cat)) return false;
        if (!histQuery.isEmpty() && !w.title.contains(histQuery) && !w.author.contains(histQuery)) return false;
        return true;
    }

    /** v2.3: 読書一覧の件数表示だけを更新する（メモリ内の一覧から数える） */
    private void updateHistoryCounts() {
        if (historyInfo == null) return;
        int reading = 0, planned = 0, animeN = 0;
        for (Work w : histAllWorks) {
            if (w.status == 2) reading++;
            if (w.status == 1) planned++;
            if (w.anime) animeN++;
        }
        historyInfo.setText("全" + histAllWorks.size() + "件 ・ 読書中 " + reading + "件 ・ 予定 " + planned
            + "件 ・ アニメ視聴 " + animeN + "件");
    }

    /** v2.41: 状態・アニメ・★の変更を読書一覧へ反映する。行だけの部分更新はやめ、
        フィルタ＋並び替えをかけ直して保持リストを作り直す方式に統一した
        （件数表示の更新は applyHistoryFilter 内の updateHistoryCounts が担う）。
        作り直しの前後でアンカーを保持し、見ていた場所が飛ばないようにする */
    private void refreshHistRow(Work w) {
        refreshHistoryList();
    }

    /** v2.41: 読書一覧の保持リストを作り直し、アンカーの位置へ先頭を戻す */
    private void refreshHistoryList() {
        ListAnchor a = captureAnchor(histListView, historyWorks);
        applyHistoryFilter();
        restoreAnchor(histListView, a, historyWorks);
    }

    private void reloadHistory() {
        new Thread(() -> {
            syncListCats();
            final List<Work> ws = new ArrayList<>();
            final List<Boolean> fs = new ArrayList<>();
            // 本棚の本（キー→ファイル）
            java.util.Map<String, File> libMap = new java.util.HashMap<>();
            java.util.Map<String, org.json.JSONObject> libMeta = new java.util.HashMap<>();
            File[] libFs = bookDir().listFiles((d, n) -> n.toLowerCase().endsWith(".epub"));
            if (libFs != null) for (File f : libFs) {
                File meta = new File(f.getParentFile(), f.getName() + ".json");
                try {
                    if (!meta.exists()) continue;
                    String json = new String(java.nio.file.Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                    org.json.JSONObject o = new org.json.JSONObject(json);
                    String k = workKey(o.optString("url"));
                    if (k.isEmpty()) continue;
                    libMap.put(k, f); libMeta.put(k, o);
                } catch (Exception ignored) {}
            }
            java.util.Set<String> seenKeys = new java.util.HashSet<>();
            try {
                org.json.JSONArray h = loadHistory();
                for (int i = h.length() - 1; i >= 0; i--) {
                    org.json.JSONObject o = h.getJSONObject(i);
                    Work w = new Work();
                    w.title = o.optString("title"); w.author = o.optString("author");
                    w.site = o.optString("site"); w.url = o.optString("url");
                    w.key = o.optString("key"); w.tags = o.optString("tags");
                    w.genre = o.optString("genre"); w.story = o.optString("story");
                    w.episodes = o.optInt("episodes");
                    w.status = o.optInt("status", 0);
                    w.anime = o.optBoolean("anime", false);
                    w.cat = o.optString("cat");
                    w.everRead = o.optBoolean("everRead", false);
                    w.serial = o.optInt("serial", 0);
                    w.upd = o.optLong("upd", o.optLong("date", 0));
                    if (libMap.containsKey(w.key)) { w.inLib = true; w.libFile = libMap.get(w.key); }
                    if (w.serial == 0 && libMeta.containsKey(w.key))
                        w.serial = (int) libMeta.get(w.key).optLong("serial", 0);
                    if (libMeta.containsKey(w.key))
                        w.libEpisodes = (int) libMeta.get(w.key).optLong("episodes", -1);
                    if (w.title.trim().isEmpty() && w.libFile != null)
                        w.title = w.libFile.getName().replaceAll("_\\d{8}-\\d{6}\\.epub$", "").replace(".epub", "");
                    if (w.title.trim().isEmpty() && w.url.isEmpty()) continue;
                    seenKeys.add(w.key);
                    ws.add(w); fs.add(o.optBoolean("fav", false));
                }
            } catch (Exception ignored) {}
            // 履歴に無い本棚の小説も表示する
            for (java.util.Map.Entry<String, org.json.JSONObject> e : libMeta.entrySet()) {
                if (seenKeys.contains(e.getKey())) continue;
                org.json.JSONObject o = e.getValue();
                Work w = new Work();
                w.title = o.optString("title"); w.author = o.optString("author");
                w.site = o.optString("site"); w.url = o.optString("url");
                w.key = e.getKey(); w.tags = o.optString("tags");
                w.genre = o.optString("genre"); w.story = o.optString("story");
                w.episodes = (int) o.optLong("episodes", 0);
                w.libEpisodes = (int) o.optLong("episodes", -1);
                w.serial = (int) o.optLong("serial", 0);
                w.inLib = true; w.libFile = libMap.get(e.getKey());
                w.cat = w.genre;
                if (w.title.trim().isEmpty())
                    w.title = w.libFile.getName().replaceAll("_\\d{8}-\\d{6}\\.epub$", "").replace(".epub", "");
                if (w.title.trim().isEmpty()) continue;
                ws.add(w); fs.add("お気に入り".equals(categoryOf(w.libFile)));
            }
            runOnUiThread(() -> {
                histAllWorks.clear(); histAllWorks.addAll(ws);
                histAllFavs.clear(); histAllFavs.addAll(fs);
                rebuildHistGenreBar();
                applyHistoryFilter();
                // v2.41: カテゴリ変更・一覧から削除のときは、控えたアンカーへ先頭を戻す
                if (pendingHistAnchor != null) {
                    restoreAnchor(histListView, pendingHistAnchor, historyWorks);
                    pendingHistAnchor = null;
                }
            });
        }).start();
    }

    /** フィルタチップ（読書一覧の状態／カテゴリ、設定の除外カテゴリで共用）。
        v2.37 で TextView 化（Button の最小高さに縛られない）。
        v2.40: 小ピル22dpに合わせ、ビュー自体の高さ＝見た目の高さにし、背景の内寄せを廃止した。
        v2.42: 中ピル28dpに変更（共用先の設定の除外カテゴリチップも同じ高さになる）。
        見た目（選択=プライマリ塗り／非選択=枠のみ）は styleToggleBtn と同じ */
    private TextView filterChip(String text, boolean sel) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextColor(cText());
        b.setGravity(android.view.Gravity.CENTER);
        b.setClickable(true);
        b.setSingleLine(true);
        if (sel) { b.setBackground(pillBg(cPrimary())); b.setTextColor(0xFFFFFFFF); }
        else { b.setBackground(pillOutline(cBorderBtn())); b.setTextColor(cText()); }
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(28));
        p.rightMargin = dp(6);
        b.setLayoutParams(p);
        return b;
    }

    private void rebuildHistFavBar() {
        if (histFavBar == null) return;
        histFavBar.removeAllViews();
        String[] labels = {"すべて", "未読", "予定", "保留", "読書中", "既読", "中断", "対象外", "アニメ", "お気に入り"};
        final int[] fvals = {-1, 0, 1, 6, 2, 3, 4, 5, 7, 8}; // v2.3: 表示順→フィルタ値
        for (int i = 0; i < labels.length; i++) {
            final int f = fvals[i];
            TextView b = filterChip(labels[i], histStatusFilter == f);
            b.setTextSize(14);
            b.setOnClickListener(v -> { histStatusFilter = f; rebuildHistFavBar(); applyHistoryFilter(); });
            histFavBar.addView(b);
        }
        if (histFavScroll != null) histFavScroll.post(() -> updateChipMarks(true));
    }

    private void rebuildHistGenreBar() {
        if (histGenreBar == null) return;
        histGenreBar.removeAllViews();
        TextView all = filterChip("すべて", histCatFilter == null);
        all.setTextSize(14);
        all.setOnClickListener(v -> { histCatFilter = null; rebuildHistGenreBar(); applyHistoryFilter(); });
        histGenreBar.addView(all);
        TextView un = filterChip("未分類", "".equals(histCatFilter));
        un.setTextSize(14);
        un.setOnClickListener(v -> { histCatFilter = ""; rebuildHistGenreBar(); applyHistoryFilter(); });
        histGenreBar.addView(un);
        for (String c : loadListCats()) {
            TextView b = filterChip(c, c.equals(histCatFilter));
            b.setTextSize(14);
            b.setOnClickListener(v -> { histCatFilter = c; rebuildHistGenreBar(); applyHistoryFilter(); });
            b.setOnLongClickListener(v -> { showListCatMenu(c); return true; });
            histGenreBar.addView(b);
        }
        TextView add = filterChip("＋追加", false);
        add.setTextSize(14);
        add.setOnClickListener(v -> showNewListCatDialog());
        histGenreBar.addView(add);
        if (histGenreScroll != null) histGenreScroll.post(() -> updateChipMarks(false));
    }

    private void applyHistoryFilter() {
        historyWorks.clear(); historyFavs.clear();
        for (int i = 0; i < histAllWorks.size(); i++) {
            Work w = histAllWorks.get(i);
            boolean fav = histAllFavs.get(i);
            if (!histFilterMatch(w, fav)) continue;
            historyWorks.add(w); historyFavs.add(fav);
        }
        // v2.3: 並び替え（登録順は読み込み順のまま）
        if (histSort != 0 && historyWorks.size() > 1) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < historyWorks.size(); i++) order.add(i);
            if (histSort == 1) order.sort((x, y) -> historyWorks.get(x).title.compareTo(historyWorks.get(y).title));
            else order.sort((x, y) -> Long.compare(historyWorks.get(y).upd, historyWorks.get(x).upd));
            List<Work> sw = new ArrayList<>();
            List<Boolean> sf = new ArrayList<>();
            for (int i : order) { sw.add(historyWorks.get(i)); sf.add(historyFavs.get(i)); }
            historyWorks.clear(); historyWorks.addAll(sw);
            historyFavs.clear(); historyFavs.addAll(sf);
        }
        historyAdapter.notifyDataSetChanged();
        if (histListView != null) expandList(histListView);
        if (histEmptyView != null)
            histEmptyView.setVisibility(historyWorks.isEmpty() ? View.VISIBLE : View.GONE);
        updateHistoryCounts();
    }

    private void setHistoryFav(String key, boolean fav) {
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                if (o.optString("key").equals(key)) { o.put("fav", fav); o.put("upd", System.currentTimeMillis()); break; }
            }
            saveHistory(h);
        } catch (Exception ignored) {}
    }

    /** 表示テーマの切替トグル（モノクロ／カラー） */
    private LinearLayout themeToggle() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(lp(0, 6));
        themeBtns = new Button[2];
        String[] labels = {"モノクロ", "カラー"};
        for (int i = 0; i < 2; i++) {
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setTextSize(15);
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            b.setAllCaps(false);
            b.setMinHeight(dp(52));
            final int idx = i;
            b.setOnClickListener(v -> {
                if (theme != idx) {
                    theme = idx;
                    prefs().edit().putInt("theme", theme).apply();
                    rebuildScreens();
                }
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) bp.leftMargin = dp(4);
            if (i < 1) bp.rightMargin = dp(4);
            row.addView(b, bp);
            themeBtns[i] = b;
        }
        refreshThemeToggle();
        return row;
    }

    private void refreshThemeToggle() {
        if (themeBtns == null) return;
        for (int i = 0; i < 2; i++) styleToggleBtn(themeBtns[i], i == theme);
    }

    /** テーマ切替: 全画面を作り直して即反映する（表示中だった画面に戻す） */
    private void rebuildScreens() {
        int idx = currentScreen == findScreen ? 1
            : currentScreen == historyScreen ? 2
            : currentScreen == libraryScreen ? 3
            : currentScreen == settingsScreen ? 4
            : currentScreen == helpScreen ? 5 : 0;
        if (rootFrame != null) rootFrame.setBackgroundColor(cBg());
        topScreen = buildTopScreen();
        importScreen = buildImportScreen();
        recommendScreen = buildRecommendScreen();
        findScreen = buildFindScreen();
        historyScreen = buildHistoryScreen();
        settingsScreen = buildSettingsScreen();
        helpScreen = buildHelpScreen();
        libraryScreen = buildLibraryScreen();
        showScreen(idx == 1 ? findScreen : idx == 2 ? historyScreen
            : idx == 3 ? libraryScreen : idx == 4 ? settingsScreen
            : idx == 5 ? helpScreen : topScreen);
    }

    /** v2.2: 除外カテゴリ節のチップ列を再構築 */
    private void rebuildNgBars() {
        if (ngWordsBar == null || ngOkBar == null) return;
        ngWordsBar.removeAllViews();
        for (String word : loadNgWords()) {
            TextView b = filterChip(word, false);
            b.setOnClickListener(v -> confirmDeleteNgWord(true, word));
            ngWordsBar.addView(b);
        }
        TextView addNg = filterChip("＋追加", false);
        addNg.setOnClickListener(v -> showAddNgWordDialog(true));
        ngWordsBar.addView(addNg);
        ngOkBar.removeAllViews();
        for (String word : loadNgOk()) {
            TextView b = filterChip(word, false);
            b.setOnClickListener(v -> confirmDeleteNgWord(false, word));
            ngOkBar.addView(b);
        }
        TextView addOk = filterChip("＋追加", false);
        addOk.setOnClickListener(v -> showAddNgWordDialog(false));
        ngOkBar.addView(addOk);
    }

    private void showAddNgWordDialog(final boolean ng) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(ng ? "除外する語（例: 悪役令嬢）" : "例外の語（例: 冒険）");
        styleInput(input);
        new android.app.AlertDialog.Builder(this)
            .setTitle(ng ? "除外カテゴリに追加" : "例外リストに追加")
            .setView(input)
            .setPositiveButton("追加", (d, w) -> {
                String word = input.getText().toString().trim();
                if (word.isEmpty()) return;
                List<String> list = ng ? loadNgWords() : loadNgOk();
                if (!list.contains(word)) {
                    list.add(word);
                    saveStringList(ng ? "ngWords" : "ngOk", list);
                }
                rebuildNgBars();
                Toast.makeText(this, "「" + word + "」を追加しました", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    private void confirmDeleteNgWord(final boolean ng, final String word) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("削除しますか？")
            .setMessage("「" + word + "」を" + (ng ? "除外カテゴリ" : "例外リスト") + "から外します。")
            .setPositiveButton("削除", (d, w) -> {
                List<String> list = ng ? loadNgWords() : loadNgOk();
                list.remove(word);
                saveStringList(ng ? "ngWords" : "ngOk", list);
                rebuildNgBars();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    /** v2.2: AIで除外傾向を分析: 対象外にした作品から、避けている語の候補を提案させる */
    private void runAiNgAnalysis() {
        if (aiKey().isEmpty()) {
            Toast.makeText(this, "AIキーが未設定です。下の設定でキーを保存してください", Toast.LENGTH_LONG).show();
            return;
        }
        final List<org.json.JSONObject> targets = new ArrayList<>();
        try {
            org.json.JSONArray h = loadHistory();
            for (int i = 0; i < h.length(); i++) {
                org.json.JSONObject o = h.getJSONObject(i);
                // v2.3: アニメで満足して対象外にした作品は「読まない理由」が別なので分析対象から外す
                if (o.optInt("status", 0) == 5 && !o.optBoolean("anime", false)) targets.add(o);
            }
        } catch (Exception ignored) {}
        if (targets.size() < 3) {
            Toast.makeText(this, "対象外の作品が少ないため、まだ分析できません（3件以上で分析できます）", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "AIで除外傾向を分析しています…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                List<String> existing = loadNgWords();
                StringBuilder in = new StringBuilder();
                in.append("既に除外リストにある語: ").append(existing.isEmpty() ? "（なし）" : String.join("、", existing)).append("\n\n対象外にした作品:\n");
                for (org.json.JSONObject o : targets) {
                    in.append("・").append(o.optString("title"))
                      .append("／ジャンル:").append(o.optString("genre"))
                      .append("／タグ:").append(o.optString("tags")).append("\n");
                }
                String prompt = "次は、ある利用者が「対象外（読みたくない）」にした小説の一覧です。"
                    + "この利用者が避けている傾向を表すキーワード（ジャンルやタグに現れる語）を挙げてください。"
                    + "既に除外リストにある語は除いてください。最大8個まで。"
                    + "回答はJSON配列だけにしてください。形式: [{\"word\":\"語\",\"reason\":\"短い理由\"}]\n\n" + in;
                String text = aiChat(prompt);
                String resp = text == null ? "" : text;
                int a = resp.indexOf('['), bb = resp.lastIndexOf(']');
                if (a >= 0 && bb > a) resp = resp.substring(a, bb + 1);
                org.json.JSONArray arr = new org.json.JSONArray(resp);
                final List<String> words = new ArrayList<>();
                final List<String> reasons = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.getJSONObject(i);
                    String word = o.optString("word", "").trim();
                    if (word.isEmpty() || existing.contains(word) || words.contains(word)) continue;
                    words.add(word);
                    reasons.add(o.optString("reason", ""));
                }
                if (words.isEmpty()) {
                    runOnUiThread(() -> Toast.makeText(this, "新しい候補は見つかりませんでした", Toast.LENGTH_LONG).show());
                    return;
                }
                final CharSequence[] items = new CharSequence[words.size()];
                final boolean[] checked = new boolean[words.size()];
                for (int i = 0; i < words.size(); i++) {
                    items[i] = reasons.get(i).isEmpty() ? words.get(i) : words.get(i) + "（" + reasons.get(i) + "）";
                    checked[i] = true;
                }
                runOnUiThread(() -> new android.app.AlertDialog.Builder(this)
                    .setTitle("除外カテゴリの候補（追加するものを選んでください）")
                    .setMultiChoiceItems(items, checked, (d, which, isChecked) -> checked[which] = isChecked)
                    .setPositiveButton("追加する", (d, w) -> {
                        List<String> list = loadNgWords();
                        int added = 0;
                        for (int i = 0; i < words.size(); i++)
                            if (checked[i] && !list.contains(words.get(i))) { list.add(words.get(i)); added++; }
                        if (added > 0) {
                            saveStringList("ngWords", list);
                            rebuildNgBars();
                            Toast.makeText(this, added + "件の語を除外カテゴリに追加しました", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "追加する語が選ばれていません", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("キャンセル", null)
                    .show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                    "AI分析に失敗: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private View buildSettingsScreen() {
        LinearLayout root = screenRoot();
        root.addView(section("設定"));
        root.addView(section("表示テーマ"));
        root.addView(label("画面の配色（タップで切替）"));
        root.addView(themeToggle());
        root.addView(section("AI連携（任意）"));
        aiProfileView = new TextView(this);
        aiProfileView.setTextSize(14); aiProfileView.setTextColor(cText());
        aiProfileView.setBackground(cardBg());
        aiProfileView.setPadding(dp(10), dp(8), dp(10), dp(8));
        aiProfileView.setLayoutParams(lp(6, 4));
        root.addView(aiProfileView);
        Button aiProf = new Button(this);
        aiProf.setText("AIで好みを抽出");
        styleButton(aiProf);
        aiProf.setLayoutParams(lp(6, 4));
        aiProf.setOnClickListener(v -> runAiProfile());
        root.addView(aiProf);
        Button aiSearch = new Button(this);
        aiSearch.setText("AI検索（おすすめをAIで並べ替え）");
        styleButton(aiSearch);
        aiSearch.setLayoutParams(lp(4, 4));
        aiSearch.setOnClickListener(v -> runAiSearch());
        root.addView(aiSearch);

        root.addView(label("AIの種類（タップで切替）"));
        aiProviderBtn = new Button(this);
        aiProviderBtn.setVisibility(View.GONE); // v4.5: トグルボタンに置き換え
        styleOutlineBtn(aiProviderBtn);
        aiProviderBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        aiProviderBtn.setTextSize(15); aiProviderBtn.setAllCaps(false);
        aiProviderBtn.setMinHeight(dp(48));
        aiProvider = prefs().getInt("aiProvider", 0);
        aiProviderBtn.setText("AI: " + AI_PROVIDERS[aiProvider] + "  ▽");
        aiProviderBtn.setOnClickListener(v -> {
            aiProvider = (aiProvider + 1) % AI_PROVIDERS.length;
            prefs().edit().putInt("aiProvider", aiProvider).apply();
            aiProviderBtn.setText("AI: " + AI_PROVIDERS[aiProvider] + "  ▽");
            aiKeyInput.setText(prefs().getString("aiKey" + aiProvider, ""));
        });
        root.addView(aiProviderBtn);
        root.addView(providerToggle());
        root.addView(label("APIキー（この端末の中だけに保存されます）"));
        aiKeyInput = new EditText(this);
        aiKeyInput.setSingleLine(true);
        aiKeyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        aiKeyInput.setHint("APIキーを入力");
        styleInput(aiKeyInput);
        aiKeyInput.setText(prefs().getString("aiKey" + aiProvider, ""));
        root.addView(aiKeyInput);
        root.addView(label("モデル名（直接書き換えもできます）"));
        aiModelInput = new EditText(this);
        aiModelInput.setSingleLine(true);
        aiModelInput.setHint("モデル名");
        styleInput(aiModelInput);
        aiModelInput.setText(prefs().getString("aiModel" + aiProvider, AI_MODELS[aiProvider]));
        root.addView(aiModelInput);
        Button fetchModels = new Button(this);
        fetchModels.setText("利用可能なモデルを取得（AIに聞く）");
        styleButton(fetchModels);
        fetchModels.setLayoutParams(lp(4, 4));
        fetchModels.setOnClickListener(v -> fetchModelList());
        root.addView(fetchModels);
        Button saveKey = new Button(this);
        saveKey.setText("APIキー・モデルを保存");
        styleButton(saveKey);
        saveKey.setLayoutParams(lp(4, 4));
        saveKey.setOnClickListener(v -> {
            android.content.SharedPreferences.Editor ed = prefs().edit();
            ed.putString("aiKey" + aiProvider, aiKeyInput.getText().toString().trim());
            if (aiModelInput != null)
                ed.putString("aiModel" + aiProvider, aiModelInput.getText().toString().trim());
            ed.apply();
            Toast.makeText(this, "保存しました", Toast.LENGTH_SHORT).show();
            refreshAiViews();
        });
        root.addView(saveKey);

        root.addView(section("除外カテゴリ"));
        root.addView(helpText("検索結果やおすすめに、見たくないジャンル・タグの作品を出さないための設定です。初期状態では何も除外されません。語を追加すると、その語がジャンルかタグに含まれる作品を表示しなくなります。ただし例外リストの語が含まれる作品は、除外する語があっても表示します（例: 「悪役令嬢」を除外しても、「冒険」が付いた作品は表示します）。チップをタップすると削除できます。"));
        root.addView(label("除外する語"));
        android.widget.HorizontalScrollView ngScroll1 = new android.widget.HorizontalScrollView(this);
        ngWordsBar = new LinearLayout(this);
        ngWordsBar.setOrientation(LinearLayout.HORIZONTAL);
        ngScroll1.addView(ngWordsBar);
        ngScroll1.setLayoutParams(lp(0, 4));
        root.addView(ngScroll1);
        root.addView(label("例外（これが付いていれば表示する語）"));
        android.widget.HorizontalScrollView ngScroll2 = new android.widget.HorizontalScrollView(this);
        ngOkBar = new LinearLayout(this);
        ngOkBar.setOrientation(LinearLayout.HORIZONTAL);
        ngScroll2.addView(ngOkBar);
        ngScroll2.setLayoutParams(lp(0, 4));
        root.addView(ngScroll2);
        rebuildNgBars();
        Button aiNgBtn = new Button(this);
        aiNgBtn.setText("AIで除外傾向を分析");
        styleButton(aiNgBtn);
        aiNgBtn.setLayoutParams(lp(6, 4));
        aiNgBtn.setOnClickListener(v -> runAiNgAnalysis());
        root.addView(aiNgBtn);

        root.addView(section("本棚"));
        Button backfill = new Button(this);
        backfill.setText("本棚の情報（タグ等）を取り直す");
        styleButton(backfill);
        backfill.setLayoutParams(lp(6, 4));
        backfill.setOnClickListener(v -> backfillLibraryMeta());
        root.addView(backfill);

        TextView ver = new TextView(this);
        try {
            ver.setText("黒猫小説リーダー バージョン " + getPackageManager()
                .getPackageInfo(getPackageName(), 0).versionName);
        } catch (Exception e) { ver.setText(""); }
        ver.setTextSize(14); ver.setTextColor(cText());
        ver.setPadding(0, dp(18), 0, 0);
        root.addView(ver);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg());
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        return scroll;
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
