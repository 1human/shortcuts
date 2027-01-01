package com.g.notespays;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShortcutPickerActivity extends Activity {
    private LinearLayout listBox;
    private TextView status;
    private EditText search;
    private final List<Item> allItems = new ArrayList<Item>();
    private final Map<String, String> appLabels = new LinkedHashMap<String, String>();
    private boolean scanning = false;
    private static final String CACHE_FILE = "shortcut_cache.json";

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(28), dp(16), dp(12));
        root.setBackgroundColor(0xFFF4F7FB);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(R.string.picker_title);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF1F2937);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refreshBtn = new TextView(this);
        refreshBtn.setText(R.string.picker_refresh);
        refreshBtn.setTextSize(14f);
        refreshBtn.setTypeface(Typeface.DEFAULT_BOLD);
        refreshBtn.setTextColor(0xFF0067B8);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(0xFFFFFFFF);
        rBg.setCornerRadius(dp(12));
        rBg.setStroke(dp(1), 0xFFD3E2F1);
        refreshBtn.setBackground(rBg);
        refreshBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startScan();
            }
        });
        titleRow.addView(refreshBtn);
        root.addView(titleRow);

        search = new EditText(this);
        search.setHint(R.string.picker_search_hint);
        search.setSingleLine(true);
        search.setTextSize(15f);
        search.setTextColor(0xFF1F2937);
        search.setHintTextColor(0xFF9CA3AF);
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(0xFFFFFFFF);
        sBg.setCornerRadius(dp(14));
        sBg.setStroke(dp(1), 0xFFD3DCE8);
        search.setBackground(sBg);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(12);
        root.addView(search, sLp);

        status = new TextView(this);
        status.setText(R.string.picker_loading);
        status.setTextSize(13f);
        status.setTextColor(0xFF6B7280);
        status.setPadding(0, dp(10), 0, dp(10));
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(0, 0, 0, dp(8));
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                v.setPadding(dp(16), dp(28) + top, dp(16), dp(12) + bottom);
                return insets;
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                renderList(s == null ? "" : s.toString());
            }
        });

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> items = readCache();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (items.isEmpty()) {
                            startScan();
                        } else {
                            applyItems(items);
                        }
                    }
                });
            }
        }).start();
    }

    private void startScan() {
        if (scanning) return;
        scanning = true;
        status.setText(R.string.picker_refreshing);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> items = scanShortcuts();
                if (!items.isEmpty()) saveCache(items);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        scanning = false;
                        applyItems(items);
                    }
                });
            }
        }).start();
    }

    private void applyItems(List<Item> items) {
        allItems.clear();
        allItems.addAll(items);
        Collections.sort(allItems, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                String la = labelFor(a.pkg);
                String lb = labelFor(b.pkg);
                int c = la.compareToIgnoreCase(lb);
                return c != 0 ? c : a.pkg.compareToIgnoreCase(b.pkg);
            }
        });
        if (allItems.isEmpty()) {
            status.setText(R.string.picker_empty);
        }
        renderList(search.getText() == null ? "" : search.getText().toString());
    }

    private void saveCache(List<Item> items) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("label", it.label);
                o.put("pkg", it.pkg);
                o.put("id", it.id);
                o.put("intent", it.intentUri);
                o.put("icon", it.iconBase64 == null ? "" : it.iconBase64);
                arr.put(o);
            }
            File f = new File(getFilesDir(), CACHE_FILE);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(arr.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    private List<Item> readCache() {
        List<Item> items = new ArrayList<Item>();
        try {
            File f = new File(getFilesDir(), CACHE_FILE);
            if (!f.exists()) return items;
            FileInputStream fis = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            fis.close();
            JSONArray arr = new JSONArray(new String(bos.toByteArray(), "UTF-8"));
            int px = dp(40);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.label = o.optString("label");
                it.pkg = o.optString("pkg");
                it.id = o.optString("id");
                it.intentUri = o.optString("intent");
                it.iconBase64 = o.optString("icon");
                if (!it.iconBase64.isEmpty()) {
                    try {
                        byte[] data = Base64.decode(it.iconBase64, Base64.DEFAULT);
                        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
                        if (b != null) it.bitmap = Bitmap.createScaledBitmap(b, px, px, true);
                    } catch (Throwable ignored) {
                    }
                }
                if (it.pkg != null && !it.pkg.isEmpty()) items.add(it);
            }
        } catch (Throwable ignored) {
        }
        return items;
    }

    private String labelFor(String pkg) {
        String cached = appLabels.get(pkg);
        if (cached != null) return cached;
        String label = pkg;
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            CharSequence cs = getPackageManager().getApplicationLabel(ai);
            if (cs != null && cs.length() > 0) label = cs.toString();
        } catch (Throwable ignored) {
        }
        appLabels.put(pkg, label);
        return label;
    }

    private static class Item {
        String label;
        String pkg;
        String id;
        String intentUri;
        String iconBase64;
        Bitmap bitmap;
    }

    private List<Item> scanShortcuts() {
        List<Item> items = new ArrayList<Item>();
        String dump = runCommand("dumpsys shortcut");
        if (dump == null || dump.isEmpty()) return items;

        String id = null, pkg = null, label = null, intentLine = null;
        boolean disabled = false;
        int iconRes = 0;
        String bitmapPath = null;
        String[] lines = dump.split("\n");
        for (String raw : lines) {
            String t = raw.trim();
            if (t.startsWith("ShortcutInfo {id=")) {
                id = between(t, "id=", ",");
                pkg = null;
                label = null;
                intentLine = null;
                disabled = false;
                iconRes = 0;
                bitmapPath = null;
            } else if (t.startsWith("packageName=")) {
                pkg = t.substring("packageName=".length()).trim();
            } else if (t.startsWith("shortLabel=")) {
                label = t.substring("shortLabel=".length());
                int k = label.indexOf(", resId=");
                if (k >= 0) label = label.substring(0, k);
            } else if (t.startsWith("disabledReason=")) {
                disabled = !t.contains("Not disabled");
            } else if (t.startsWith("intents=[Intent")) {
                intentLine = t;
            } else if (t.startsWith("iconRes=")) {
                Matcher m = Pattern.compile("iconRes=(\\d+)").matcher(t);
                if (m.find()) iconRes = parseInt(m.group(1));
                Matcher b = Pattern.compile("bitmapPath=([^,\\s}]+)").matcher(t);
                if (b.find()) bitmapPath = b.group(1);
                if (iconRes == 0 && (bitmapPath == null || "null".equals(bitmapPath))) {
                    bitmapPath = null;
                }
                if (id != null && pkg != null && intentLine != null && !disabled
                        && !pkg.equals(getPackageName())) {
                    Intent in = parseIntentLine(intentLine, pkg);
                    if (in != null) {
                        Item it = new Item();
                        it.label = (label == null || label.isEmpty()) ? id : label;
                        it.pkg = pkg;
                        it.id = id;
                        it.intentUri = in.toUri(Intent.URI_INTENT_SCHEME);
                        loadIcon(it, iconRes, bitmapPath);
                        items.add(it);
                    }
                }
                id = null;
            }
        }
        return items;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String between(String s, String start, String end) {
        int a = s.indexOf(start);
        if (a < 0) return null;
        a += start.length();
        int b = s.indexOf(end, a);
        if (b < 0) b = s.length();
        return s.substring(a, b).trim();
    }

    private void loadIcon(Item it, int iconRes, String bitmapPath) {
        int px = dp(40);
        Bitmap bmp = null;
        try {
            if (bitmapPath != null && !bitmapPath.isEmpty()) {
                byte[] data = runCommandBytes("cat '" + bitmapPath.replace("'", "'\\''") + "'");
                if (data != null && data.length > 0) {
                    bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                }
            }
            if (bmp == null && iconRes != 0) {
                try {
                    Resources res = getPackageManager().getResourcesForApplication(it.pkg);
                    Drawable d = res.getDrawable(iconRes, null);
                    bmp = drawToBitmap(d, px);
                } catch (Throwable ignored) {
                }
            }
            if (bmp == null) {
                Drawable d = getPackageManager().getApplicationIcon(it.pkg);
                bmp = drawToBitmap(d, px);
            }
        } catch (Throwable ignored) {
        }
        if (bmp == null) return;
        Bitmap scaled = Bitmap.createScaledBitmap(bmp, px, px, true);
        it.bitmap = scaled;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            Bitmap out = Bitmap.createScaledBitmap(scaled, 96, 96, true);
            out.compress(Bitmap.CompressFormat.PNG, 100, bos);
            it.iconBase64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable ignored) {
        }
    }

    private static Bitmap drawToBitmap(Drawable d, int px) {
        if (d == null) return null;
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, px, px);
        d.draw(c);
        return bmp;
    }

    private String runCommand(String cmd) {
        try {
            byte[] data = runCommandBytes(cmd);
            return data == null ? null : new String(data, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private byte[] runCommandBytes(String cmd) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("su", "-M", "-c", cmd);
            pb.redirectErrorStream(true);
            p = pb.start();
            InputStream is = p.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            p.waitFor();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        }
    }

    private static Intent parseIntentLine(String line, String pkg) {
        try {
            int s = line.indexOf("Intent {");
            if (s < 0) return null;
            String rest = line.substring(s + "Intent {".length());
            int end = rest.indexOf('}');
            if (end < 0) return null;
            String body = rest.substring(0, end);
            Intent in = new Intent();
            String action = token(body, "act=");
            if (action != null) in.setAction(action);
            String dat = token(body, "dat=");
            if (dat != null && !dat.contains("...")) in.setData(Uri.parse(dat));
            String typ = token(body, "typ=");
            if (typ != null && !typ.contains("...")) in.setType(typ);
            String cmp = token(body, "cmp=");
            if (cmp != null) {
                ComponentName cn = ComponentName.unflattenFromString(cmp);
                if (cn != null) in.setComponent(cn);
            }
            if (in.getComponent() == null) {
                if ("com.tencent.mm.ui.ShortCutDispatchAction".equals(action)) {
                    in.setClassName("com.tencent.mm", "com.tencent.mm.ui.ShortCutDispatchActivity");
                } else {
                    in.setPackage(pkg);
                }
            }
            int after = rest.indexOf("}[", end);
            if (after >= 0) {
                int b1 = rest.indexOf('{', after + 2);
                int b2 = rest.lastIndexOf('}', rest.length() - 1);
                if (b1 > 0 && b2 > b1) {
                    String ext = rest.substring(b1 + 1, b2);
                    for (String pair : ext.split(",\\s*(?=[A-Za-z_][\\w.$-]*=)")) {
                        int eq = pair.indexOf('=');
                        if (eq > 0) {
                            in.putExtra(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
                        }
                    }
                }
            }
            return in;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String token(String body, String key) {
        int i = body.indexOf(key);
        if (i < 0) return null;
        int start = i + key.length();
        int end = start;
        while (end < body.length() && !Character.isWhitespace(body.charAt(end))) end++;
        if (end <= start) return null;
        return body.substring(start, end);
    }

    private void renderList(String query) {
        if (listBox == null) return;
        listBox.removeAllViews();
        if (allItems.isEmpty()) return;
        String q = query == null ? "" : query.trim().toLowerCase();
        Map<String, List<Item>> groups = new LinkedHashMap<String, List<Item>>();
        int count = 0;
        for (Item it : allItems) {
            String appLabel = labelFor(it.pkg);
            if (!q.isEmpty()) {
                boolean match = it.label.toLowerCase().contains(q)
                        || appLabel.toLowerCase().contains(q)
                        || it.pkg.toLowerCase().contains(q);
                if (!match) continue;
            }
            List<Item> g = groups.get(it.pkg);
            if (g == null) {
                g = new ArrayList<Item>();
                groups.put(it.pkg, g);
            }
            g.add(it);
            count++;
        }
        if (q.isEmpty()) {
            status.setText(getString(R.string.picker_count, allItems.size(), PayWidgetProvider.MAX_CUSTOM));
        } else {
            status.setText(getString(R.string.picker_search_result, query.trim(), count));
        }
        if (count == 0) {
            TextView empty = new TextView(this);
            empty.setText(R.string.picker_no_match);
            empty.setTextSize(14f);
            empty.setTextColor(0xFF6B7280);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(30), 0, dp(30));
            listBox.addView(empty);
            return;
        }
        for (Map.Entry<String, List<Item>> e : groups.entrySet()) {
            final String pkg = e.getKey();
            List<Item> g = e.getValue();
            TextView header = new TextView(this);
            header.setText(labelFor(pkg) + "  ·  " + g.size());
            header.setTextSize(13f);
            header.setTypeface(Typeface.DEFAULT_BOLD);
            header.setTextColor(0xFF0067B8);
            header.setPadding(dp(4), dp(10), dp(4), dp(6));
            listBox.addView(header);
            for (final Item it : g) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(0xFFFFFFFF);
                bg.setCornerRadius(dp(14));
                bg.setStroke(dp(1), 0xFFE2E8F0);
                row.setBackground(bg);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(6);
                row.setLayoutParams(rlp);

                ImageView iv = new ImageView(this);
                if (it.bitmap != null) iv.setImageBitmap(it.bitmap);
                row.addView(iv, new LinearLayout.LayoutParams(dp(40), dp(40)));

                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(10), 0, 0, 0);
                TextView name = new TextView(this);
                name.setText(it.label);
                name.setTextSize(15f);
                name.setTypeface(Typeface.DEFAULT_BOLD);
                name.setTextColor(0xFF1F2937);
                texts.addView(name);
                TextView idView = new TextView(this);
                idView.setText(it.id);
                idView.setTextSize(11f);
                idView.setTextColor(0xFF6B7280);
                texts.addView(idView);
                row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean ok = PayWidgetProvider.addCustom(ShortcutPickerActivity.this,
                                it.label, it.pkg, it.id, it.intentUri, it.iconBase64);
                        if (ok) {
                            PayWidgetProvider.refreshWidgets(ShortcutPickerActivity.this);
                            Toast.makeText(ShortcutPickerActivity.this,
                                    getString(R.string.picker_added, labelFor(pkg) + " · " + it.label), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(ShortcutPickerActivity.this,
                                    getString(R.string.picker_limit, PayWidgetProvider.MAX_CUSTOM), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                listBox.addView(row);
            }
        }
    }
}
