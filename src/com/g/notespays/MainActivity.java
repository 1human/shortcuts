package com.g.notespays;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private GridLayout orderRow;
    private String armedDeleteTarget;
    private long lastTapTime;
    private String lastTapTarget;
    private TextView restoreBtn;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingLaunch;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(28), dp(18), dp(18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFFEDF4FB, 0xFFF8F4EC});
        root.setBackground(bg);

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(26f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF1F2937);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.subtitle);
        subtitle.setTextSize(13f);
        subtitle.setTextColor(0xFF6B7280);
        subtitle.setPadding(0, dp(6), 0, dp(16));
        root.addView(subtitle);

        TextView orderTitle = new TextView(this);
        orderTitle.setText(R.string.order_title);
        orderTitle.setTextSize(15f);
        orderTitle.setTypeface(Typeface.DEFAULT_BOLD);
        orderTitle.setTextColor(0xFF1F2937);
        orderTitle.setPadding(0, dp(4), 0, dp(4));
        root.addView(orderTitle);

        TextView orderHint = new TextView(this);
        orderHint.setText(R.string.order_hint);
        orderHint.setTextSize(12f);
        orderHint.setTextColor(0xFF6B7280);
        orderHint.setPadding(0, 0, 0, dp(8));
        root.addView(orderHint);

        orderRow = new GridLayout(this);
        orderRow.setColumnCount(5);
        orderRow.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        orderRow.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View v, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return true;
                    case DragEvent.ACTION_DRAG_LOCATION: {
                        View dragged = (View) event.getLocalState();
                        if (dragged == null) return true;
                        int idx = orderRow.indexOfChild(dragged);
                        if (idx < 0) return true;
                        float x = event.getX();
                        float y = event.getY();
                        int targetIdx = -1;
                        for (int i = 0; i < orderRow.getChildCount(); i++) {
                            View c = orderRow.getChildAt(i);
                            if (c == dragged) continue;
                            if (x >= c.getLeft() && x <= c.getRight()
                                    && y >= c.getTop() && y <= c.getBottom()) {
                                targetIdx = i;
                                break;
                            }
                        }
                        if (targetIdx >= 0 && targetIdx != idx) {
                            orderRow.removeView(dragged);
                            orderRow.addView(dragged, targetIdx);
                        }
                        return true;
                    }
                    case DragEvent.ACTION_DROP:
                    case DragEvent.ACTION_DRAG_ENDED: {
                        View dragged = (View) event.getLocalState();
                        if (dragged != null) dragged.setAlpha(1f);
                        saveOrderFromRow();
                        return true;
                    }
                    default:
                        return true;
                }
            }
        });
        root.addView(orderRow);

        restoreBtn = new TextView(this);
        restoreBtn.setText(R.string.restore_hidden);
        restoreBtn.setTextSize(13f);
        restoreBtn.setTypeface(Typeface.DEFAULT_BOLD);
        restoreBtn.setTextColor(0xFF0067B8);
        restoreBtn.setGravity(Gravity.CENTER);
        restoreBtn.setBackground(round(0xFFF1F5F9, 12, 0xFFD3E2F1));
        restoreBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        restoreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PayWidgetProvider.restoreHidden(MainActivity.this);
                PayWidgetProvider.refreshWidgets(MainActivity.this);
                renderOrderRow();
            }
        });
        LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        restoreLp.topMargin = dp(4);
        root.addView(restoreBtn, restoreLp);
        restoreBtn.setVisibility(View.GONE);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionLp.topMargin = dp(10);

        TextView addShortcut = new TextView(this);
        addShortcut.setText(R.string.add_shortcut);
        addShortcut.setTextSize(14f);
        addShortcut.setTypeface(Typeface.DEFAULT_BOLD);
        addShortcut.setTextColor(0xFF0067B8);
        addShortcut.setGravity(Gravity.CENTER);
        addShortcut.setBackground(round(0xFFFFFFFF, 16, 0xFFD3E2F1));
        addShortcut.setPadding(dp(8), dp(12), dp(8), dp(12));
        addShortcut.setSingleLine(true);
        addShortcut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ShortcutPickerActivity.class));
            }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        addLp.rightMargin = dp(8);
        actionRow.addView(addShortcut, addLp);

        TextView refresh = new TextView(this);
        refresh.setText(R.string.refresh_short);
        refresh.setTextSize(14f);
        refresh.setTypeface(Typeface.DEFAULT_BOLD);
        refresh.setTextColor(0xFF0067B8);
        refresh.setGravity(Gravity.CENTER);
        refresh.setBackground(round(0xFFFFFFFF, 16, 0xFFD3E2F1));
        refresh.setPadding(dp(8), dp(12), dp(8), dp(12));
        refresh.setSingleLine(true);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PayWidgetProvider.refreshWidgets(MainActivity.this);
                Toast.makeText(MainActivity.this, R.string.toast_refreshed, Toast.LENGTH_SHORT).show();
            }
        });
        actionRow.addView(refresh, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(actionRow, actionLp);

        TextView help = new TextView(this);
        help.setTextSize(13f);
        help.setTextColor(0xFF6B7280);
        help.setLineSpacing(0f, 1.2f);
        help.setPadding(0, dp(16), 0, 0);
        help.setText(R.string.help_text);
        root.addView(help);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(bg);
        scroll.setClipToPadding(false);
        scroll.addView(root);
        setContentView(scroll);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                v.setPadding(dp(18), dp(28) + top, dp(18), dp(18) + bottom);
                return insets;
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderOrderRow();
        PayWidgetProvider.refreshWidgets(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelPendingLaunch();
    }

    private void cancelPendingLaunch() {
        if (pendingLaunch != null) {
            handler.removeCallbacks(pendingLaunch);
            pendingLaunch = null;
        }
    }

    private void launchTarget(String target) {
        Intent intent = new Intent(this, PayLaunchActivity.class);
        intent.putExtra(PayWidgetProvider.EXTRA_TARGET, target);
        startActivity(intent);
    }

    private void renderOrderRow() {
        if (orderRow == null) return;
        orderRow.removeAllViews();
        String[] order = PayWidgetProvider.getOrder(this);
        if (restoreBtn != null) {
            int hiddenCount = PayWidgetProvider.getHidden(this).size();
            restoreBtn.setVisibility(hiddenCount > 0 ? View.VISIBLE : View.GONE);
            restoreBtn.setText(getString(R.string.restore_hidden, hiddenCount));
        }
        int iconPx = dp(34);
        int gap = dp(6);
        int total = getResources().getDisplayMetrics().widthPixels - dp(18) * 2;
        int cellW = (total - gap * 5) / 5;
        for (final String target : order) {
            final boolean custom = target.startsWith(PayWidgetProvider.CUSTOM_PREFIX);
            FrameLayout cell = new FrameLayout(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellW;
            lp.height = dp(52);
            lp.rightMargin = gap;
            lp.bottomMargin = gap;
            cell.setLayoutParams(lp);
            cell.setTag(target);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Bitmap bmp = PayWidgetProvider.iconBitmap(this, target, iconPx);
            if (bmp != null) iv.setImageBitmap(bmp);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xD9FFFFFF);
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(1), custom ? 0xFFCBD5E1 : 0xFF93C5FD);
            iv.setBackground(bg);
            iv.setPadding(dp(6), dp(6), dp(6), dp(6));
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            ilp.setMargins(dp(4), dp(4), dp(4), dp(4));
            cell.addView(iv, ilp);

            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    long now = SystemClock.uptimeMillis();
                    if (target.equals(lastTapTarget) && now - lastTapTime < 600) {
                        cancelPendingLaunch();
                        lastTapTarget = null;
                        armedDeleteTarget = target.equals(armedDeleteTarget) ? null : target;
                        renderOrderRow();
                    } else {
                        lastTapTarget = target;
                        lastTapTime = now;
                        if (armedDeleteTarget != null) {
                            armedDeleteTarget = null;
                            renderOrderRow();
                        }
                        cancelPendingLaunch();
                        final String t = target;
                        pendingLaunch = new Runnable() {
                            @Override
                            public void run() {
                                pendingLaunch = null;
                                if (armedDeleteTarget == null) launchTarget(t);
                            }
                        };
                        handler.postDelayed(pendingLaunch, 350);
                    }
                }
            });
            if (target.equals(armedDeleteTarget)) {
                final String label = PayWidgetProvider.labelOf(this, target);
                final boolean isCustom = custom;
                TextView del = new TextView(this);
                del.setText("×");
                del.setTextSize(13f);
                del.setTypeface(Typeface.DEFAULT_BOLD);
                del.setTextColor(0xFFFFFFFF);
                del.setGravity(Gravity.CENTER);
                GradientDrawable dbg = new GradientDrawable();
                dbg.setShape(GradientDrawable.OVAL);
                dbg.setColor(0xFFEF4444);
                del.setBackground(dbg);
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                        dp(22), dp(22), Gravity.END | Gravity.TOP);
                del.setElevation(dp(2));
                cell.addView(del, dlp);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        cancelPendingLaunch();
                        armedDeleteTarget = null;
                        lastTapTarget = null;
                        if (isCustom) {
                            PayWidgetProvider.removeCustom(MainActivity.this, target);
                        } else {
                            PayWidgetProvider.hideBuiltin(MainActivity.this, target);
                        }
                        PayWidgetProvider.refreshWidgets(MainActivity.this);
                        renderOrderRow();
                        Toast.makeText(MainActivity.this, isCustom ? getString(R.string.toast_deleted, label)
                                : getString(R.string.toast_hidden, label), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            cell.setContentDescription(PayWidgetProvider.labelOf(this, target));
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    cancelPendingLaunch();
                    ClipData data = ClipData.newPlainText("target", target);
                    v.setAlpha(0.35f);
                    v.startDragAndDrop(data, new View.DragShadowBuilder(v), v, 0);
                    return true;
                }
            });
            orderRow.addView(cell);
        }
    }

    private void saveOrderFromRow() {
        int n = orderRow.getChildCount();
        String[] order = new String[n];
        for (int i = 0; i < n; i++) {
            order[i] = String.valueOf(orderRow.getChildAt(i).getTag());
        }
        PayWidgetProvider.saveOrder(this, order);
        PayWidgetProvider.refreshWidgets(this);
    }
}
