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
import com.farmerbb.taskbar.util.FloatingWidgetMetrics;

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
 * <h3>手势归属（与桌面/Launcher3 一致）</h3>
 *
 * 早期版本只在 {@code dispatchTouchEvent} 里「旁听」触摸流而不消费事件，结果是
 * <b>长按同时被 widget 自己响应</b>：Firefox 搜索组件长按会拉起浏览器、健康使用手机
 * 长按会打开系统设置——而正常桌面上长按组件只会弹出宿主菜单。根因是事件一路下发到了
 * {@code AppWidgetHostView}，WebView / Button 内部的长按识别照常触发。
 *
 * <p>现在的状态机：
 * <ul>
 *   <li>按下只记录起点并启动 {@link #LONG_PRESS_DELAY_MS} 计时（早于系统 500ms，
 *       抢在 widget 内部长按识别之前）；</li>
 *   <li>短按（计时未到就抬手）照常下发给 widget，点击、滚动、输入全部不受影响；</li>
 *   <li>长按到点：立刻向子 View 派发 {@code ACTION_CANCEL}，让 widget 放弃这次手势，
 *       然后接管后续事件（继续移动即拖动窗口，抬手即结束）；</li>
 *   <li>任何一次都没有「靠子 View 消费 DOWN」来保证收到后续事件——展开态
 *       {@code dispatchTouchEvent} 恒返回 true，否则点空白处会丢掉 UP。</li>
 * </ul>
 */
public final class FloatingWidgetView extends FrameLayout {

    public static final int DIR_LEFT = 1;
    public static final int DIR_RIGHT = 2;
    public static final int DIR_TOP = 4;
    public static final int DIR_BOTTOM = 8;

    /** 常显模式：不自动隐藏控制栏。 */
    public static final long BAR_STAY_VISIBLE = -1L;

    /**
     * 长按兜底时长。实际使用 {@link #longPressDelayMs}，按系统长按超时动态提前，
     * 在 400ms 的 ROM 上也能抢在 WebView 之前。
     */
    public static final long LONG_PRESS_DELAY_MS = 360L;

    public interface Actions {
        void onLongPress();
        void onCollapseRequested();
        void onExpandRequested();
        void onStopFloating();
        void onResizeStart(int direction);
        /** @param dx, dy 自按下起的总位移（px），由控制器按起始尺寸换算，避免累积误差。 */
        void onResizeMove(int direction, int dx, int dy);
        void onResizeEnd();
        /** 长按后继续拖动：开始移动窗口。 */
        void onDragStart();
        /** @param dx, dy 自按下起的总位移（px）。 */
        void onDragMove(int dx, int dy);
        void onDragEnd();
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
    private final int longPressSlop;
    private final long longPressDelayMs;
    private final float density;

    private Actions actions;
    private boolean barVisible;
    private boolean resizing;
    private boolean collapsed;
    private boolean edgeOnLeft;

    /** 长按计时是否在跑。 */
    private boolean longPressPending;
    /** 长按已触发，后续事件归自己，不再下发给 widget。 */
    private boolean consumingTouch;
    /** 长按后已经进入拖动。 */
    private boolean dragging;

    private long barTimeoutMs = 3000L;

    private float downRawX;
    private float downRawY;
    private MotionEvent downEvent;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            fireLongPress();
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
        longPressSlop = Math.max(touchSlop,
                Math.round(FloatingWidgetMetrics.LONG_PRESS_SLOP_DP
                        * context.getResources().getDisplayMetrics().density));
        longPressDelayMs = FloatingWidgetMetrics.longPressDelayMs(
                ViewConfiguration.getLongPressTimeout());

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

    public void setLabel(String label) {
        if(title != null) title.setText(label == null ? "" : label);
    }

    /** 把 widget 视图放进内容区；保留一个外层容器方便将来扩展。 */
    public void setWidget(View widget) {
        content.removeAllViews();
        if(widget != null) {
            // AppWidgetHostView 自己的长按只用于“选中部件”，关掉后不影响 RemoteViews
            // 内部控件的交互，但能避免它比我们更早弹出上下文
            widget.setLongClickable(false);
            ViewParentGuard.detach(widget);
            content.addView(widget, new FrameLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
    }

    /** 把 widget 视图从窗口里摘出来（不销毁），供「停止悬浮」后交还给桌面。 */
    public void clearWidget() {
        content.removeAllViews();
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
        cancelLongPressTimer();
        barVisible = false;
        resizing = false;
        consumingTouch = false;
        dragging = false;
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
        final int action = ev.getActionMasked();

        if(action == MotionEvent.ACTION_DOWN) {
            resetTouchState(ev);
        } else if(consumingTouch) {
            // 长按已经接管：widget 不再收到任何后续事件
            handleConsuming(ev, action);
            return true;
        } else {
            handlePassThrough(ev, action);
        }

        super.dispatchTouchEvent(ev);

        // 必须无条件兜住手势。widget 的根 View 未必消费 DOWN，收起态的箭头也不消费，
        // 一旦这里返回 false，WindowManager 就不再派发 MOVE/UP：
        // 展开态表现为「手已经抬走了却突然弹出控制栏」，收起态表现为「点胶囊没反应」。
        return true;
    }

    private void resetTouchState(MotionEvent ev) {
        longPressPending = false;
        consumingTouch = false;
        dragging = false;
        handler.removeCallbacks(longPressRunnable);

        recycleDownEvent();
        downEvent = MotionEvent.obtain(ev);

        downRawX = ev.getRawX();
        downRawY = ev.getRawY();

        if(collapsed) return;

        // AppWidgetHostView 自带的长按（选中 widget）会和我们抢；RemoteViews 内部
        // 控件的长按不受影响，所以这里关掉是安全的
        if(content != null) content.setLongClickable(false);

        // 控制栏已显示且正好按在缩放热区上：这次手势属于缩放，不抢长按
        if(barVisible && isInResizeZone(ev.getX(), ev.getY())) return;
        // 控制栏本身（把手、按钮）由子 View 处理，不再叠一层长按
        if(barVisible && isInside(bar, ev.getX(), ev.getY())) return;

        longPressPending = true;
        handler.postDelayed(longPressRunnable, longPressDelayMs);
    }

    /** 长按未触发时的透传路径：移动超过阈值就作废长按，抬手则视为一次内容点击。 */
    private void handlePassThrough(MotionEvent ev, int action) {
        switch(action) {
            case MotionEvent.ACTION_MOVE:
                if(longPressPending) {
                    float dx = ev.getRawX() - downRawX;
                    float dy = ev.getRawY() - downRawY;
                    // 用比 touchSlop 更大的阈值：手指按在组件上几乎不可能完全不动，
                    // 8dp 就把长按作废的话，用户会被迫"按住不动"，而 WebView 在 500ms
                    // 后照样弹自己的长按菜单——这就是「火狐有时还是会跳转」的来源。
                    if(Math.hypot(dx, dy) > longPressSlop) cancelLongPressTimer();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                cancelLongPressTimer();
                recycleDownEvent();
                break;
            default:
                break;
        }
    }

    /** 长按已触发后的接管路径：继续移动=拖动窗口，抬手=结算。 */
    private void handleConsuming(MotionEvent ev, int action) {
        switch(action) {
            case MotionEvent.ACTION_MOVE: {
                int dx = Math.round(ev.getRawX() - downRawX);
                int dy = Math.round(ev.getRawY() - downRawY);
                if(!dragging && Math.hypot(dx, dy) > touchSlop) {
                    dragging = true;
                    if(actions != null) actions.onDragStart();
                }
                if(dragging && actions != null) actions.onDragMove(dx, dy);
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                consumingTouch = false;
                if(dragging) {
                    dragging = false;
                    if(actions != null) actions.onDragEnd();
                }
                recycleDownEvent();
                scheduleBarHide();
                break;
            default:
                break;
        }
    }

    /**
     * 长按到点：先给子 View 派发 {@code ACTION_CANCEL}，再接管。
     *
     * <p>这一步是「长按不再触发组件自身动作」的关键——WebView / Button / EditText
     * 收到 CANCEL 会立刻放弃正在识别的手势，不会在稍后弹出自己的上下文菜单。</p>
     */
    private void fireLongPress() {
        if(!longPressPending) return;
        longPressPending = false;
        if(collapsed) return;

        consumingTouch = true;
        dragging = false;
        // 双保险：CANCEL 让子 View 放弃手势，cancelLongPress 清掉已经排队的
        // long-click 回调（AppWidgetHostView 自身也会挂一个）
        if(content != null) content.cancelLongPress();
        sendCancelToChildren();

        showBar(barTimeoutMs);
        if(actions != null) actions.onLongPress();
    }

    private void sendCancelToChildren() {
        if(downEvent == null) return;
        MotionEvent cancel = MotionEvent.obtain(downEvent);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        try {
            super.dispatchTouchEvent(cancel);
        } catch (RuntimeException ignored) {
            // 子 View 正在被替换（widget 刷新）时可能抛，取消手势失败不影响宿主菜单
        } finally {
            cancel.recycle();
        }
    }

    private void recycleDownEvent() {
        if(downEvent != null) {
            downEvent.recycle();
            downEvent = null;
        }
    }

    private void cancelLongPressTimer() {
        longPressPending = false;
        handler.removeCallbacks(longPressRunnable);
    }

    private boolean isInside(View view, float x, float y) {
        return view != null
                && view.getVisibility() == VISIBLE
                && x >= view.getLeft() && x <= view.getRight()
                && y >= view.getTop() && y <= view.getBottom();
    }

    private boolean isInResizeZone(float x, float y) {
        for(View zone : resizeZones) {
            if(isInside(zone, x, y)) return true;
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
                    if(actions != null) actions.onResizeStart(direction);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(actions != null) {
                        // 位移由控制器按「按下时的窗口矩形」换算，逐帧累积不会漂移
                        actions.onResizeMove(direction,
                                Math.round(event.getRawX() - downRawX),
                                Math.round(event.getRawY() - downRawY));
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
