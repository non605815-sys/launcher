package tv.lite.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class Item { String pkg, name; ComponentName cn; Drawable art; }

    private final List<Item> items = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout rows;
    private TextView info;
    private String focused = "";
    private View restore, first;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("p", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF101218);
        root.setPadding(dp(40), dp(24), dp(40), dp(16));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextClock clock = new TextClock(this);
        clock.setTextSize(32);
        clock.setTextColor(-1);
        top.addView(clock);
        info = text("", 14);
        info.setPadding(dp(20), 0, 0, 0);
        top.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(button("Wi-Fi", v -> start(new Intent(Settings.ACTION_WIFI_SETTINGS))));
        top.addView(button("Скрытые", v -> showHidden()));
        top.addView(button("Настройки", v -> start(new Intent(Settings.ACTION_SETTINGS))));
        root.addView(top);

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(rows);
        root.addView(scroll, -1, -1);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    @Override public void onBackPressed() { }

    private void load() {
        PackageManager pm = getPackageManager();
        Set<String> hidden = set("hidden");
        Map<String, Item> found = new HashMap<>();
        String[] cats = { Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER };
        for (String cat : cats) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
                String pkg = r.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || hidden.contains(pkg) || found.containsKey(pkg)) continue;
                Item it = new Item();
                it.pkg = pkg;
                it.name = r.loadLabel(pm).toString();
                it.cn = new ComponentName(pkg, r.activityInfo.name);
                it.art = r.activityInfo.loadBanner(pm);
                if (it.art == null) it.art = r.loadIcon(pm);
                found.put(pkg, it);
            }
        }
        items.clear();
        items.addAll(found.values());
        Collections.sort(items, (a, c) -> {
            if (isFav(a.pkg) != isFav(c.pkg)) return isFav(a.pkg) ? -1 : 1;
            return a.name.compareToIgnoreCase(c.name);
        });
        draw();
    }

    private void draw() {
        rows.removeAllViews();
        restore = null;
        first = null;
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        String date = new java.text.SimpleDateFormat("EEEE, d MMMM", new Locale("ru")).format(new Date());
        info.setText(date + "\nСвободно: " + android.text.format.Formatter.formatShortFileSize(this, fs.getAvailableBytes()));

        List<Item> fav = new ArrayList<>(), recent = new ArrayList<>();
        for (Item it : items) if (isFav(it.pkg)) fav.add(it);
        for (String pkg : prefs.getString("recent", "").split(","))
            for (Item it : items) if (it.pkg.equals(pkg)) recent.add(it);
        row("Избранное", fav);
        row("Недавние", recent);
        row("Все приложения", items);
        View target = restore != null ? restore : first;
        if (target != null) target.post(target::requestFocus);
    }

    private void row(String title, List<Item> list) {
        if (list.isEmpty()) return;
        TextView head = text(title, 18);
        head.setPadding(dp(8), dp(18), 0, 0);
        rows.addView(head);
        LinearLayout line = new LinearLayout(this);
        line.setPadding(dp(8), dp(10), dp(8), dp(10));
        line.setClipToPadding(false);
        line.setClipChildren(false);
        for (Item it : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(8), dp(8), dp(6));
            card.setFocusable(true);
            card.setClickable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF1E2230);
            bg.setCornerRadius(dp(10));
            card.setBackground(bg);
            ImageView art = new ImageView(this);
            art.setImageDrawable(it.art);
            card.addView(art, -1, dp(80));
            TextView name = text(it.name, 13);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine();
            card.addView(name, -1, -2);
            String key = title + "/" + it.pkg;
            card.setOnFocusChangeListener((v, has) -> {
                if (has) focused = key;
                bg.setStroke(has ? dp(3) : 0, -1);
                v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f).setDuration(120);
            });
            card.setOnClickListener(v -> open(it));
            card.setOnLongClickListener(v -> { menu(it); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(160), -2);
            lp.rightMargin = dp(14);
            line.addView(card, lp);
            if (first == null) first = card;
            if (key.equals(focused)) restore = card;
        }
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipChildren(false);
        h.addView(line);
        rows.addView(h);
    }

    private void open(Item it) {
        List<String> r = new ArrayList<>(Arrays.asList(prefs.getString("recent", "").split(",")));
        r.remove(it.pkg);
        r.add(0, it.pkg);
        prefs.edit().putString("recent", android.text.TextUtils.join(",", r.subList(0, Math.min(r.size(), 6)))).apply();
        start(new Intent(Intent.ACTION_MAIN).setComponent(it.cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(-1);
        return t;
    }

    private void menu(Item it) {
        String[] actions = { isFav(it.pkg) ? "Убрать из избранного" : "В избранное",
                "Скрыть", "О приложении", "Удалить" };
        new AlertDialog.Builder(this).setTitle(it.name).setItems(actions, (d, w) -> {
            Uri uri = Uri.parse("package:" + it.pkg);
            if (w == 0) toggle("fav", it.pkg);
            if (w == 1) toggle("hidden", it.pkg);
            if (w == 2) start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri));
            if (w == 3) start(new Intent(Intent.ACTION_DELETE, uri));
            load();
        }).show();
    }

    private void showHidden() {
        String[] list = set("hidden").toArray(new String[0]);
        if (list.length == 0) { toast("Скрытых приложений нет"); return; }
        new AlertDialog.Builder(this).setTitle("Вернуть на экран")
            .setItems(list, (d, w) -> { toggle("hidden", list[w]); load(); }).show();
    }

    private Set<String> set(String key) {
        return new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
    }
    private boolean isFav(String pkg) { return set("fav").contains(pkg); }
    private void toggle(String key, String pkg) {
        Set<String> s = set(key);
        if (!s.remove(pkg)) s.add(pkg);
        prefs.edit().putStringSet(key, s).apply();
    }
    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        return b;
    }
    private void start(Intent i) {
        try { startActivity(i); } catch (Exception e) { toast("Не удалось открыть"); }
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
