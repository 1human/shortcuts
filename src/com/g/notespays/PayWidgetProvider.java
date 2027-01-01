package com.g.notespays;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Base64;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class PayWidgetProvider extends AppWidgetProvider {
    public static final String EXTRA_TARGET = "target";
    public static final String TARGET_WECHAT = "wechat";
    public static final String TARGET_WECHAT_SCAN = "wechat_scan";
    public static final String TARGET_ALIPAY_PAY = "alipay_pay";
    public static final String TARGET_ALIPAY_SCAN = "alipay_scan";
    public static final String TARGET_ALIPAY_BUS = "alipay_bus";
    public static final String CUSTOM_PREFIX = "sc:";
    public static final int MAX_CUSTOM = 5;
    private static final int PER_ROW = 5;

    public static final String[] DEFAULT_ORDER = {
            TARGET_WECHAT, TARGET_WECHAT_SCAN,
            TARGET_ALIPAY_PAY, TARGET_ALIPAY_SCAN, TARGET_ALIPAY_BUS
    };
    private static final String PREFS = "pay_widget_prefs";
    private static final String KEY_ORDER = "order";
    private static final String KEY_CUSTOM = "custom";
    private static final String KEY_HIDDEN = "hidden";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        RemoteViews views = buildViews(context);
        for (int id : appWidgetIds) {
            appWidgetManager.updateAppWidget(id, views);
        }
    }

    public static void refreshWidgets(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName name = new ComponentName(context, PayWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(name);
        if (ids != null && ids.length > 0) {
            new PayWidgetProvider().onUpdate(context, manager, ids);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static JSONArray getCustom(Context context) {
        try {
            return new JSONArray(prefs(context).getString(KEY_CUSTOM, "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private static void saveCustom(Context context, JSONArray arr) {
        prefs(context).edit().putString(KEY_CUSTOM, arr.toString()).apply();
    }

    public static JSONObject findCustom(Context context, String key) {
        JSONArray arr = getCustom(context);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && key.equals(o.optString("key"))) return o;
        }
        return null;
    }

    public static String customKey(String pkg, String shortcutId) {
        return CUSTOM_PREFIX + pkg + "|" + shortcutId;
    }

    public static boolean addCustom(Context context, String label, String pkg,
                                    String shortcutId, String intentUri, String iconBase64) {
        JSONArray arr = getCustom(context);
        String key = customKey(pkg, shortcutId);
        JSONArray out = new JSONArray();
        boolean replaced = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (key.equals(o.optString("key"))) {
                replaced = true;
                out.put(makeCustom(key, label, pkg, shortcutId, intentUri, iconBase64));
            } else {
                out.put(o);
            }
        }
        if (!replaced) {
            if (arr.length() >= MAX_CUSTOM) return false;
            out.put(makeCustom(key, label, pkg, shortcutId, intentUri, iconBase64));
        }
        saveCustom(context, out);
        return true;
    }

    private static JSONObject makeCustom(String key, String label, String pkg,
                                         String shortcutId, String intentUri, String iconBase64) {
        JSONObject o = new JSONObject();
        try {
            o.put("key", key);
            o.put("label", label == null ? "" : label);
            o.put("pkg", pkg == null ? "" : pkg);
            o.put("id", shortcutId == null ? "" : shortcutId);
            o.put("intent", intentUri == null ? "" : intentUri);
            o.put("icon", iconBase64 == null ? "" : iconBase64);
        } catch (Throwable ignored) {
        }
        return o;
    }

    public static void removeCustom(Context context, String key) {
        JSONArray arr = getCustom(context);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !key.equals(o.optString("key"))) out.put(o);
        }
        saveCustom(context, out);
        saveOrder(context, getOrder(context));
    }

    public static List<String> getHidden(Context context) {
        List<String> hidden = new ArrayList<String>();
        String saved = prefs(context).getString(KEY_HIDDEN, "");
        if (!saved.isEmpty()) {
            for (String p : saved.split(",")) {
                if (!p.isEmpty() && !hidden.contains(p)) hidden.add(p);
            }
        }
        return hidden;
    }

    private static void saveHidden(Context context, List<String> hidden) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hidden.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(hidden.get(i));
        }
        prefs(context).edit().putString(KEY_HIDDEN, sb.toString()).apply();
    }

    public static void hideBuiltin(Context context, String target) {
        List<String> hidden = getHidden(context);
        if (!hidden.contains(target)) hidden.add(target);
        saveHidden(context, hidden);
        saveOrder(context, getOrder(context));
    }

    public static void restoreHidden(Context context) {
        prefs(context).edit().remove(KEY_HIDDEN).apply();
        saveOrder(context, getOrder(context));
    }

    public static String[] getOrder(Context context) {
        List<String> all = new ArrayList<String>();
        List<String> hidden = getHidden(context);
        for (String t : DEFAULT_ORDER) {
            if (!hidden.contains(t)) all.add(t);
        }
        JSONArray custom = getCustom(context);
        for (int i = 0; i < custom.length(); i++) {
            JSONObject o = custom.optJSONObject(i);
            if (o != null) {
                String key = o.optString("key");
                if (!key.isEmpty() && !all.contains(key)) all.add(key);
            }
        }
        List<String> result = new ArrayList<String>();
        String saved = prefs(context).getString(KEY_ORDER, "");
        if (!saved.isEmpty()) {
            for (String p : saved.split(",")) {
                if (all.contains(p) && !result.contains(p)) result.add(p);
            }
        }
        for (String t : all) {
            if (!result.contains(t)) result.add(t);
        }
        return result.toArray(new String[0]);
    }

    public static void saveOrder(Context context, String[] order) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < order.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(order[i]);
        }
        prefs(context).edit().putString(KEY_ORDER, sb.toString()).apply();
    }

    public static String labelOf(Context context, String target) {
        if (TARGET_WECHAT.equals(target)) return context.getString(R.string.pay_wechat);
        if (TARGET_WECHAT_SCAN.equals(target)) return context.getString(R.string.pay_wechat_scan);
        if (TARGET_ALIPAY_PAY.equals(target)) return context.getString(R.string.pay_alipay);
        if (TARGET_ALIPAY_SCAN.equals(target)) return context.getString(R.string.pay_scan);
        if (TARGET_ALIPAY_BUS.equals(target)) return context.getString(R.string.pay_bus);
        if (target != null && target.startsWith(CUSTOM_PREFIX)) {
            JSONObject o = findCustom(context, target);
            if (o != null) {
                String label = o.optString("label");
                if (!label.isEmpty()) return label;
                return o.optString("pkg");
            }
        }
        return target;
    }

    private static int builtinIcon(String target) {
        if (TARGET_WECHAT.equals(target)) return R.drawable.ic_sc_wechat_pay;
        if (TARGET_WECHAT_SCAN.equals(target)) return R.drawable.ic_sc_wechat_scan;
        if (TARGET_ALIPAY_PAY.equals(target)) return R.drawable.ic_sc_alipay_pay;
        if (TARGET_ALIPAY_SCAN.equals(target)) return R.drawable.ic_sc_alipay_scan;
        if (TARGET_ALIPAY_BUS.equals(target)) return R.drawable.ic_sc_alipay_transport;
        return 0;
    }

    private static int builtinBg(String target) {
        if (TARGET_WECHAT.equals(target) || TARGET_WECHAT_SCAN.equals(target)) return R.drawable.bg_btn_wechat;
        if (TARGET_ALIPAY_BUS.equals(target)) return R.drawable.bg_btn_bus;
        if (TARGET_ALIPAY_SCAN.equals(target)) return R.drawable.bg_btn_scan;
        return R.drawable.bg_btn_alipay;
    }

    public static int bgResFor(String target) {
        if (target != null && target.startsWith(CUSTOM_PREFIX)) return R.drawable.bg_btn_custom;
        return builtinBg(target);
    }

    public static Bitmap iconBitmap(Context context, String target, int sizePx) {
        try {
            if (target != null && target.startsWith(CUSTOM_PREFIX)) {
                JSONObject o = findCustom(context, target);
                if (o == null) return null;
                String b64 = o.optString("icon");
                if (b64.isEmpty()) return null;
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (raw == null) return null;
                return Bitmap.createScaledBitmap(raw, sizePx, sizePx, true);
            }
            Drawable d = context.getDrawable(builtinIcon(target));
            if (d == null) return null;
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            d.setBounds(0, 0, sizePx, sizePx);
            d.draw(canvas);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private static RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_pay);
        views.removeAllViews(R.id.row_1);
        views.removeAllViews(R.id.row_2);
        views.setViewVisibility(R.id.row_2, android.view.View.GONE);
        String[] order = getOrder(context);
        int iconPx = (int) (28 * context.getResources().getDisplayMetrics().density + 0.5f);
        for (int i = 0; i < order.length; i++) {
            String target = order[i];
            int rowId = i < PER_ROW ? R.id.row_1 : R.id.row_2;
            if (i >= PER_ROW) views.setViewVisibility(R.id.row_2, android.view.View.VISIBLE);
            RemoteViews btn = new RemoteViews(context.getPackageName(), R.layout.widget_pay_btn);
            btn.setInt(R.id.btn_root, "setBackgroundResource", bgResFor(target));
            Bitmap icon = iconBitmap(context, target, iconPx);
            if (icon != null) btn.setImageViewBitmap(R.id.btn_icon, icon);
            btn.setOnClickPendingIntent(R.id.btn_root, launchIntent(context, target));
            views.addView(rowId, btn);
        }
        // Keep 5 equal-width slots per row when the second row is only partially filled.
        if (order.length > PER_ROW && order.length < PER_ROW * 2) {
            for (int i = order.length; i < PER_ROW * 2; i++) {
                views.addView(R.id.row_2, new RemoteViews(context.getPackageName(),
                        R.layout.widget_pay_spacer));
            }
        }
        return views;
    }

    private static final String WECHAT_PACKAGE = "com.tencent.mm";
    private static final String ALIPAY_PACKAGE = "com.eg.android.AlipayGphone";
    private static final String WECHAT_SHORTCUT_ACTION = "com.tencent.mm.ui.ShortCutDispatchAction";
    private static final String WECHAT_SHORTCUT_CLASS = "com.tencent.mm.ui.ShortCutDispatchActivity";
    private static final String WECHAT_SHORTCUT_EXTRA = "LauncherUI.Shortcut.LaunchType";
    private static final String ALIPAY_PAY_URL = "alipays://platformapi/startapp?appId=20000056";
    private static final String ALIPAY_SCAN_URL = "alipays://platformapi/startapp?appId=10000007&sourceId=scan3dtouch";
    private static final String ALIPAY_BUS_URL = "alipayqr://platformapi/startapp?saId=200011235";

    private static PendingIntent launchIntent(Context context, String target) {
        Intent intent = buildTargetIntent(context, target);
        if (intent == null) {
            // Custom shortcut without a usable Intent: fall back to our transparent launcher.
            intent = new Intent(context, PayLaunchActivity.class);
            intent.putExtra(EXTRA_TARGET, target);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        int requestCode = target.hashCode();
        return PendingIntent.getActivity(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Intent buildTargetIntent(Context context, String target) {
        try {
            if (TARGET_WECHAT.equals(target)) {
                return wechatShortcutIntent("launch_type_offline_wallet");
            }
            if (TARGET_WECHAT_SCAN.equals(target)) {
                return wechatShortcutIntent("launch_type_scan_qrcode");
            }
            if (TARGET_ALIPAY_PAY.equals(target)) {
                return alipayIntent(ALIPAY_PAY_URL);
            }
            if (TARGET_ALIPAY_SCAN.equals(target)) {
                return alipayIntent(ALIPAY_SCAN_URL);
            }
            if (TARGET_ALIPAY_BUS.equals(target)) {
                return alipayIntent(ALIPAY_BUS_URL);
            }
            if (target != null && target.startsWith(CUSTOM_PREFIX)) {
                JSONObject o = findCustom(context, target);
                if (o == null) return null;
                String uri = o.optString("intent");
                if (uri.isEmpty()) return null;
                Intent in = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME);
                if (in.getComponent() == null && in.getPackage() == null) return null;
                return in;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Intent wechatShortcutIntent(String launchType) {
        Intent intent = new Intent(WECHAT_SHORTCUT_ACTION);
        intent.setClassName(WECHAT_PACKAGE, WECHAT_SHORTCUT_CLASS);
        intent.putExtra(WECHAT_SHORTCUT_EXTRA, launchType);
        return intent;
    }

    private static Intent alipayIntent(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.setPackage(ALIPAY_PACKAGE);
        return intent;
    }
}
