package com.g.notespays;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONObject;

public class PayLaunchActivity extends Activity {
    private static final String ALIPAY_PAY_URL =
            "alipays://platformapi/startapp?appId=20000056";
    private static final String ALIPAY_SCAN_URL =
            "alipays://platformapi/startapp?appId=10000007&sourceId=scan3dtouch";
    private static final String ALIPAY_BUS_URL =
            "alipayqr://platformapi/startapp?saId=200011235";
    private static final String ALIPAY_PACKAGE = "com.eg.android.AlipayGphone";
    private static final String WECHAT_PACKAGE = "com.tencent.mm";
    private static final String WECHAT_SHORTCUT_ACTION = "com.tencent.mm.ui.ShortCutDispatchAction";
    private static final String WECHAT_SHORTCUT_CLASS = "com.tencent.mm.ui.ShortCutDispatchActivity";
    private static final String WECHAT_SHORTCUT_EXTRA = "LauncherUI.Shortcut.LaunchType";
    private static final String WECHAT_OFFLINE_WALLET = "launch_type_offline_wallet";
    private static final String WECHAT_SCAN_QRCODE = "launch_type_scan_qrcode";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String target = getIntent() == null ? null
                : getIntent().getStringExtra(PayWidgetProvider.EXTRA_TARGET);
        try {
            if (PayWidgetProvider.TARGET_WECHAT.equals(target)) {
                openWechat(WECHAT_OFFLINE_WALLET);
            } else if (PayWidgetProvider.TARGET_WECHAT_SCAN.equals(target)) {
                openWechat(WECHAT_SCAN_QRCODE);
            } else if (PayWidgetProvider.TARGET_ALIPAY_PAY.equals(target)) {
                openAlipay(ALIPAY_PAY_URL);
            } else if (PayWidgetProvider.TARGET_ALIPAY_SCAN.equals(target)) {
                openAlipay(ALIPAY_SCAN_URL);
            } else if (PayWidgetProvider.TARGET_ALIPAY_BUS.equals(target)) {
                openAlipay(ALIPAY_BUS_URL);
            } else if (target != null && target.startsWith(PayWidgetProvider.CUSTOM_PREFIX)) {
                openCustom(target);
            }
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.launch_failed, t.getMessage()), Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private void openCustom(String key) {
        JSONObject o = PayWidgetProvider.findCustom(this, key);
        if (o == null) {
            Toast.makeText(this, R.string.shortcut_missing, Toast.LENGTH_SHORT).show();
            return;
        }
        String intentUri = o.optString("intent");
        boolean launched = false;
        if (!intentUri.isEmpty()) {
            try {
                Intent intent = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                launched = true;
            } catch (Throwable ignored) {
            }
        }
        if (!launched) {
            try {
                android.content.pm.LauncherApps la = (android.content.pm.LauncherApps)
                        getSystemService(LAUNCHER_APPS_SERVICE);
                String pkg = o.optString("pkg");
                String id = o.optString("id");
                if (la != null && !pkg.isEmpty() && !id.isEmpty()) {
                    la.startShortcut(pkg, id, null, null, android.os.Process.myUserHandle());
                    launched = true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!launched) {
            Toast.makeText(this, R.string.cannot_open_shortcut, Toast.LENGTH_SHORT).show();
        }
    }

    private void openAlipay(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setPackage(ALIPAY_PACKAGE);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.alipay_not_installed, Toast.LENGTH_SHORT).show();
        }
    }

    private void openWechat(String launchType) {
        Intent intent = new Intent(WECHAT_SHORTCUT_ACTION);
        intent.setClassName(WECHAT_PACKAGE, WECHAT_SHORTCUT_CLASS);
        intent.putExtra(WECHAT_SHORTCUT_EXTRA, launchType);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            // Fallback: open WeChat normally if the shortcut entry is unavailable.
            Intent launch = getPackageManager().getLaunchIntentForPackage(WECHAT_PACKAGE);
            if (launch == null) {
                Toast.makeText(this, R.string.wechat_not_installed, Toast.LENGTH_SHORT).show();
            } else {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            }
        }
    }
}
