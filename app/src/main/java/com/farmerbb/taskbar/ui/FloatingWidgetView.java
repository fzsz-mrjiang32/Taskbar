/*
 * Copyright 2026 Taskbar contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.farmerbb.taskbar.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.farmerbb.taskbar.R;

/**
 * 悬浮小部件外壳。三层纯叠放，互不占位：
 *
 * <ol>
 *   <li>{@code content}：真正的 AppWidgetHostView，铺满整个窗口；</li>
 *   <li>{@code bar}：控制栏，<b>默认完全隐藏</b>，长按后淡入、一段时间后自动淡出，
 *       以浮层形式压在 widget 顶部，不参与布局测量，因此不会挤占 widget 的高度；</li>
 *   <li>8 个边缘缩放热区，只在控制栏可见时启用，支持四边 + 四角拖动缩放。</li>
 * </ol>
 *
 * <p>长按检测放在 {@link #dispatchTouchEvent} 里「旁听」触摸流，不消费事件，
 * 所以 widget 内部的按钮、列表、滚动条全部正常工作。这也解决了某些 widget
 * （如健康使用手机）在子 View 消费触摸后长按监听收不到的问题。</p>
 */
public final class FloatingWidgetView extends FrameLayout {

    public static final int DIR_LEFT = 1;
    public static final int DIR_RIGHT = 2;
    public static final int DIR_TOP = 4;
    public static final int DIR_BOTTOM = 8;

    /** 常显模式：不自动隐藏控制栏。 */
    public static final long BAR_STAY_VISIBLE = -1L;

    public interface Actions {
        void onLongPress();
        void onCollapseRequested();
        void onExpandRequested();
        void onStopFloating();
        void onResizeStart(int direction);
        /** @param dx, dy 自按下起的总位移（px），由控制器按起始尺寸换算，避免累积误差。 */
        void onResizeMove(int direction, int dx, int dy);
        void onResizeEnd();
    }

    private final FrameLayout content;
    private final LinearLayout bar;
    private final TextView title;
    private final View collapseButton;
    private final View stopButton;
    private final TextView hint;
    private final View[] resizeZones = new View[8];
    private final int[] resizeDirections = {
            DIR_LEFT, DIR_RIGHT, DIR_TOP, DIR_BOTTOM,
            DIR_LEFT | DIR_TOP, DIR_RIGHT | DIR_TOP, DIR_LEFT | DIR_BOTTOM, DIR_RIGHT | DIR_BOTTOM
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    private final float density;

    private Actions actions;
    private boolean barVisible;
    private boolean resizing;
    private boolean collapsed;
    private boolean edgeOnLeft;
    private boolean longPressPending;
    private long barTimeoutMs = 3000L;

    private float downRawX;
    private float downRawY;
    private float resizeStartX;
    private float resizeStartY;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            longPressPending = false;
            if(collapsed) return;
            showBar(barTimeoutMs);
            if(actions != null) actions.onLongPress();
        }
    };

    private final Runnable hideBarRunnable = new Runnable() {
        @Override
        public void run() {
            if(!resizing) hideBar();
        }
    };

    public FloatingWidgetView(Context context, String label) {
        super(context);

        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        content = new FrameLayout(context);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // ---- 控制栏：压在顶部，不占布局高度 ----
        bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable barBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE61A1A1E, 0xCC1A1A1E, 0x00000000});
        barBg.setCornerRadii(new float[]{
                dp(10), dp(10), dp(10), dp(10), 0, 0, 0, 0});
        bar.setBackground(barBg);
        bar.setPadding(dp(6), dp(2), dp(6), dp(2));
        bar.setVisibility(GONE);
        bar.setAlpha(0f);

        ImageView grip = new ImageView(context);
        grip.setImageDrawable(dotsDrawable());
        grip.setContentDescription(context.getString(R.string.tb_widget_drag_handle));
        bar.addView(grip, new LinearLayout.LayoutParams(dp(16), dp(20)));

        title = new TextView(context);
        title.setText(label == null ? "" : label);
        title.setTextColor(Color.WHITE);
        title.setTextSize(11);
        title.setSingleLine(true);
        title.setAlpha(0.9f);
        title.setPadding(dp(4), 0, dp(4), 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        collapseButton = makeBarButton("\u21e4", R.string.tb_widget_collapse);
        collapseButton.setOnClickListener(v -> {
            hideBar();
            if(actions != null) actions.onCollapseRequested();
        });
        bar.addView(collapseButton);

        stopButton = makeBarButton("\u2715", R.string.tb_widget_stop_floating_short);
        stopButton.setOnClickListener(v -> {
            hideBar();
            if(actions != null) actions.onStopFloating();
        });
        bar.addView(stopButton);

        LayoutParams barParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(26));
        barParams.gravity = Gravity.TOP;
        addView(bar, barParams);

        // ---- 边缘缩放热区 ----
        addResizeZone(DIR_LEFT, Gravity.LEFT | Gravity.CENTER_VERTICAL, dp(8), LayoutParams.MATCH_PARENT);
        addResizeZone(DIR_RIGHT, Gravity.RIGHT | Gravity.CENTER_VERTICAL, dp(8), LayoutParams.MATCH_PARENT);
        addResizeZone(DIR_TOP, Gravity.TOP | Gravity.CENTER_HORIZONTAL, LayoutParams.MATCH_PARENT, dp(8));
        addResizeZone(DIR_BOTTOM, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, LayoutParams.MATCH_PARENT, dp(8));

        int corner = dp(18);
        addResizeZone(DIR_LEFT | DIR_TOP, Gravity.LEFT | Gravity.TOP, corner, corner);
        addResizeZone(DIR_RIGHT | DIR_TOP, Gravity.RIGHT | Gravity.TOP, corner, corner);
        addResizeZone(DIR_LEFT | DIR_BOTTOM, Gravity.LEFT | Gravity.BOTTOM, corner, corner);
        addResizeZone(DIR_RIGHT | DIR_BOTTOM, Gravity.RIGHT | Gravity.BOTTOM, corner, corner);

        // ---- 收起态的中心提示 ----
        hint = new TextView(context);
        hint.setText("\u2039");
        hint.setTextColor(0xE6FFFFFF);
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        hint.setVisibility(GONE);
        addView(hint, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setActions(Actions actions) {
        this.actions = actions;
    }

    /** 把 widget 视图放进内容区；保留一个外层容器方便将来扩展。 */
    public void setWidget(View widget) {
        content.removeAllViews();
        if(widget != null) {
            ViewParentGuard.detach(widget);
            content.addView(widget, new FrameLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
    }

    /** 拖动/移动把手：控制栏左侧的握把区域。 */
    public View getDragHandle() {
        return bar;
    }

    public FrameLayout getContent() {
        return content;
    }

    // ---------------------------------------------------------------- 控制栏

    public void showBar(long autoHideMs) {
        handler.removeCallbacks(hideBarRunnable);
        if(collapsed) return;

        bar.setVisibility(VISIBLE);
        bar.animate().alpha(1f).setDuration(120).start();
        barVisible = true;
        setResizeZonesVisible(true);

        if(autoHideMs > 0) handler.postDelayed(hideBarRunnable, autoHideMs);
    }

    public void hideBar() {
        handler.removeCallbacks(hideBarRunnable);
        if(resizing) return;

        barVisible = false;
        setResizeZonesVisible(false);
        bar.animate().alpha(0f).setDuration(160).withEndAction(() -> {
            if(!barVisible) bar.setVisibility(GONE);
        }).start();
    }

    public boolean isBarVisible() {
        return barVisible;
    }

    /** 拖动窗口期间暂停自动隐藏，松手后恢复。 */
    public void suspendBarAutoHide() {
        handler.removeCallbacks(hideBarRunnable);
    }

    public void resumeBarAutoHide() {
        scheduleBarHide();
    }

    /** 控制栏停留时长（毫秒）；0 表示常显，由设置页决定。 */
    public void setBarTimeoutMs(long timeoutMs) {
        this.barTimeoutMs = Math.max(0, timeoutMs);
    }

    private void scheduleBarHide() {
        handler.removeCallbacks(hideBarRunnable);
        if(barTimeoutMs > 0) handler.postDelayed(hideBarRunnable, barTimeoutMs);
    }

    // ---------------------------------------------------------------- 收起态

    public void setCollapsed(boolean collapsed, boolean edgeOnLeft) {
        this.collapsed = collapsed;
        this.edgeOnLeft = edgeOnLeft;

        handler.removeCallbacks(hideBarRunnable);
        barVisible = false;
        resizing = false;
        bar.setVisibility(GONE);
        setResizeZonesVisible(false);

        content.setVisibility(collapsed ? GONE : VISIBLE);
        hint.setVisibility(collapsed ? VISIBLE : GONE);
        hint.setText(edgeOnLeft ? "\u203a" : "\u2039");

        if(collapsed) {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(0xCC1F1F22);
            pill.setCornerRadius(dp(6));
            pill.setStroke(1, 0x33FFFFFF);
            setBackground(pill);
            setClickable(true);
            setOnClickListener(v -> {
                if(actions != null) actions.onExpandRequested();
            });
        } else {
            setBackground(null);
            setOnClickListener(null);
            // 展开态不做点击消费者，避免吞掉 widget 空白区域的触摸
            setClickable(false);
        }
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    // ---------------------------------------------------------------- 触摸

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if(!barVisible || !isInResizeZone(ev.getX(), ev.getY())) {
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    if(!collapsed) {
                        longPressPending = true;
                        handler.postDelayed(longPressRunnable,
                                ViewConfiguration.getLongPressTimeout());
                    }
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if(longPressPending) {
                    float dx = ev.getRawX() - downRawX;
                    float dy = ev.getRawY() - downRawY;
                    if(Math.hypot(dx, dy) > touchSlop) cancelLongPressTimer();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                cancelLongPressTimer();
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void cancelLongPressTimer() {
        longPressPending = false;
        handler.removeCallbacks(longPressRunnable);
    }

    private boolean isInResizeZone(float x, float y) {
        for(View zone : resizeZones) {
            if(zone.getVisibility() != VISIBLE) continue;
            if(x >= zone.getLeft() && x <= zone.getRight()
                    && y >= zone.getTop() && y <= zone.getBottom()) {
                return true;
            }
        }
        return false;
    }

    private void addResizeZone(final int direction, int gravity, int width, int height) {
        View zone = new View(getContext());
        zone.setBackgroundColor(Color.TRANSPARENT);
        zone.setVisibility(GONE);

        LayoutParams params = new LayoutParams(width, height);
        params.gravity = gravity;
        addView(zone, params);

        zone.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    cancelLongPressTimer();
                    resizing = true;
                    resizeStartX = event.getRawX();
                    resizeStartY = event.getRawY();
                    if(actions != null) actions.onResizeStart(direction);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(actions != null) {
                        actions.onResizeMove(direction,
                                Math.round(event.getRawX() - resizeStartX),
                                Math.round(event.getRawY() - resizeStartY));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    resizing = false;
                    if(actions != null) actions.onResizeEnd();
                    scheduleBarHide();
                    return true;
                default:
                    return false;
            }
        });

        for(int i = 0; i < resizeDirections.length; i++) {
            if(resizeDirections[i] == direction) {
                resizeZones[i] = zone;
                break;
            }
        }
    }

    private void setResizeZonesVisible(boolean visible) {
        for(View zone : resizeZones) {
            if(zone == null) continue;
            zone.setVisibility(visible ? VISIBLE : GONE);
        }
    }

    // ---------------------------------------------------------------- 小工具

    private View makeBarButton(String glyph, int contentDescription) {
        TextView button = new TextView(getContext());
        button.setText(glyph);
        button.setTextColor(0xF2FFFFFF);
        button.setTextSize(14);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(getContext().getString(contentDescription));
        LayoutParams params = new LayoutParams(dp(24), dp(24));
        button.setLayoutParams(params);
        button.setBackgroundColor(Color.TRANSPARENT);
        return button;
    }

    private android.graphics.drawable.Drawable dotsDrawable() {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(0xB3FFFFFF);
        dot.setSize(dp(3), dp(3));
        return dot;
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    /** 把 view 从旧父容器摘下来，避免 addView 抛 "already has a parent"。 */
    private static final class ViewParentGuard {
        static void detach(View view) {
            if(view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
        }
    }
}
