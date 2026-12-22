package tv.lite.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class Item { String pkg, name; ComponentName cn; Drawable art; }

    private final List<Item> items = new ArrayList<>();
    private SharedPreferences prefs;
    private GridView grid;
    private BaseAdapter adapter;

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
        top.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(button("Скрытые", v -> showHidden()));
        top.addView(button("Настройки", v -> start(new Intent(Settings.ACTION_SETTINGS))));
        root.addView(top);

        grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setHorizontalSpacing(dp(12));
        grid.setVerticalSpacing(dp(12));
        grid.setPadding(0, dp(20), 0, 0);
        GradientDrawable focus = new GradientDrawable();
        focus.setStroke(dp(3), -1);
        focus.setCornerRadius(dp(8));
        grid.setSelector(focus);
        grid.setDrawSelectorOnTop(true);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                LinearLayout cell = (LinearLayout) old;
                if (cell == null) {
                    cell = new LinearLayout(MainActivity.this);
                    cell.setOrientation(LinearLayout.VERTICAL);
                    cell.setPadding(dp(6), dp(6), dp(6), dp(6));
                    cell.addView(new ImageView(MainActivity.this), -1, dp(84));
                    TextView t = new TextView(MainActivity.this);
                    t.setGravity(Gravity.CENTER);
                    t.setSingleLine();
                    t.setTextColor(-1);
                    cell.addView(t, -1, -2);
                }
                Item it = items.get(i);
                ((ImageView) cell.getChildAt(0)).setImageDrawable(it.art);
                ((TextView) cell.getChildAt(1)).setText((isFav(it.pkg) ? "★ " : "") + it.name);
                return cell;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) ->
            start(new Intent(Intent.ACTION_MAIN).setComponent(items.get(i).cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        grid.setOnItemLongClickListener((p, v, i, id) -> { menu(items.get(i)); return true; });
        root.addView(grid, -1, -1);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
        grid.requestFocus();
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
        adapter.notifyDataSetChanged();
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
