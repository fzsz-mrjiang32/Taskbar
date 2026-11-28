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
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;

import com.farmerbb.taskbar.util.FloatingWidgetMetrics;

/**
 * 桌面上固定小部件的容器。
 *
 * <p>解决两个问题：</p>
 * <ul>
 *   <li><b>长按收不到</b>：长按在 {@link #dispatchTouchEvent} 里旁听，不消费事件，
 *       所以 widget 内部子 View（按钮、列表）即使消费了触摸，长按依然能触发菜单；</li>
 *   <li><b>尺寸只能走菜单</b>：长按后显示四边/四角手柄，直接拖边缘改尺寸，
 *       松手后由控制器把像素尺寸换算回网格跨度。</li>
 * </ul>
 */
public final class ResizableWidgetFrame extends FrameLayout {

    public interface Listener {
        void onLongPress();
        void onResizeStart();
        void onResizeMove(int direction, int dx, int dy);
        void onResizeEnd();
    }

    private static final int DIR_LEFT = 1;
    private static final int DIR_RIGHT = 2;
    private static final int DIR_TOP = 4;
    private static final int DIR_BOTTOM = 8;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    /** 长按容错位移：比系统 touchSlop 大，手指轻抖不作废长按（火狐 WebView 场景）。 */
    private final int longPressSlop;
    /** 比系统长按提前触发，抢在 WebView 自己的长按识别之前接管。 */
    private final long longPressDelayMs;
    private final float density;
    private final View[] handles = new View[8];

    private Listener listener;
    private boolean handlesVisible;
    private boolean longPressPending;
    private boolean resizing;
    private boolean resizable = true;
    private MotionEvent downEvent;
    private float downRawX;
    private float downRawY;
    private float resizeStartX;
    private float resizeStartY;
    private int resizeStartWidth;
    private int resizeStartHeight;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            longPressPending = false;
            // 关键：先让子 View（尤其是 WebView / Button）放弃正在识别的长按手势，
            // 否则火狐搜索框会在系统 500ms 后自己弹出长按菜单并跳转到链接。
            sendCancelToChildren();
            if(resizable) setHandlesVisible(true);
            if(listener != null) listener.onLongPress();
        }
    };

    /**
     * 向子 View 补发 ACTION_CANCEL，并清掉 AppWidgetHostView 自己排队的长按回调。
     * 双保险，缺一都可能让组件自身长按在稍后触发。
     */
    private void sendCancelToChildren() {
        MotionEvent cancel = downEvent == null
                ? null : MotionEvent.obtain(downEvent);
        cancelWidgetLongPress();
        if(cancel == null) return;
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        try {
            super.dispatchTouchEvent(cancel);
        } catch (RuntimeException ignored) {
            // 子 View 正在被替换时可能抛，取消手势失败不影响宿主菜单
        } finally {
            cancel.recycle();
        }
    }

    private final Runnable hideHandlesRunnable = new Runnable() {
        @Override
        public void run() {
            if(!resizing) setHandlesVisible(false);
        }
    };

    public ResizableWidgetFrame(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        longPressSlop = Math.max(touchSlop,
                Math.round(FloatingWidgetMetrics.LONG_PRESS_SLOP_DP * density));
        longPressDelayMs = FloatingWidgetMetrics.longPressDelayMs(
                ViewConfiguration.getLongPressTimeout());
        buildHandles();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** resizeMode=NONE 的组件隐藏手柄：尺寸保持 provider 预定义值。 */
    public void setResizable(boolean resizable) {
        this.resizable = resizable;
        if(!resizable) setHandlesVisible(false);
    }

    /**
     * widget 视图是后加进来的，会盖住先创建的手柄；每次挂载 widget 后调用本方法，
     * 把 8 个手柄重新提到最上层，否则边缘根本拖不动。
     */
    public void bringHandlesToFront() {
        for(View handle : handles) {
            if(handle != null) handle.bringToFront();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(hideHandlesRunnable);
        recycleDownEvent();
    }

    public void setHandlesVisible(boolean visible) {
        handler.removeCallbacks(hideHandlesRunnable);
        handlesVisible = visible;
        for(View handle : handles) {
            if(handle != null) handle.setVisibility(visible ? VISIBLE : GONE);
        }
        if(visible) {
            handler.postDelayed(hideHandlesRunnable, 4000);
        }
    }

    /** widget 被移除时清掉挂起的定时器，避免泄漏。 */
    public void release() {
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(hideHandlesRunnable);
        recycleDownEvent();
        listener = null;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if(!isInHandle(ev.getX(), ev.getY())) {
                    recycleDownEvent();
                    downEvent = MotionEvent.obtain(ev);
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    longPressPending = true;
                    // 动态提前 + 大容错位移：按住轻抖不作废，且抢在 WebView 长按之前
                    handler.postDelayed(longPressRunnable, longPressDelayMs);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if(longPressPending) {
                    float dx = ev.getRawX() - downRawX;
                    float dy = ev.getRawY() - downRawY;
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
        return super.dispatchTouchEvent(ev);
    }

    private void cancelLongPressTimer() {
        longPressPending = false;
        handler.removeCallbacks(longPressRunnable);
    }

    private void recycleDownEvent() {
        if(downEvent != null) {
            downEvent.recycle();
            downEvent = null;
        }
    }

    /** 清掉本容器及所有子 View 排队的长按回调（AppWidgetHostView 自身也挂了一个）。 */
    private void cancelWidgetLongPress() {
        cancelLongPressTimer();
        cancelLongPressRecursively(this);
    }

    private static void cancelLongPressRecursively(View view) {
        view.cancelLongPress();
        if(view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for(int i = 0; i < group.getChildCount(); i++) {
                cancelLongPressRecursively(group.getChildAt(i));
            }
        }
    }

    private boolean isInHandle(float x, float y) {
        for(View handle : handles) {
            if(handle == null || handle.getVisibility() != VISIBLE) continue;
            if(x >= handle.getLeft() && x <= handle.getRight()
                    && y >= handle.getTop() && y <= handle.getBottom()) {
                return true;
            }
        }
        return false;
    }

    private void buildHandles() {
        addHandle(DIR_LEFT, Gravity.LEFT | Gravity.CENTER_VERTICAL, dp(10), LayoutParams.MATCH_PARENT);
        addHandle(DIR_RIGHT, Gravity.RIGHT | Gravity.CENTER_VERTICAL, dp(10), LayoutParams.MATCH_PARENT);
        addHandle(DIR_TOP, Gravity.TOP | Gravity.CENTER_HORIZONTAL, LayoutParams.MATCH_PARENT, dp(10));
        addHandle(DIR_BOTTOM, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, LayoutParams.MATCH_PARENT, dp(10));

        int corner = dp(20);
        addHandle(DIR_LEFT | DIR_TOP, Gravity.LEFT | Gravity.TOP, corner, corner);
        addHandle(DIR_RIGHT | DIR_TOP, Gravity.RIGHT | Gravity.TOP, corner, corner);
        addHandle(DIR_LEFT | DIR_BOTTOM, Gravity.LEFT | Gravity.BOTTOM, corner, corner);
        addHandle(DIR_RIGHT | DIR_BOTTOM, Gravity.RIGHT | Gravity.BOTTOM, corner, corner);
    }

    private void addHandle(final int direction, int gravity, int width, int height) {
        View handle = new View(getContext());
        handle.setVisibility(GONE);

        int isCorner = (direction & (DIR_LEFT | DIR_RIGHT)) != 0
                && (direction & (DIR_TOP | DIR_BOTTOM)) != 0 ? 1 : 0;
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(0x66FFFFFF);
        dot.setSize(dp(isCorner == 1 ? 8 : 4), dp(isCorner == 1 ? 8 : 4));
        handle.setBackground(dot);
        handle.setAlpha(isCorner == 1 ? 1f : 0.8f);

        LayoutParams params = new LayoutParams(width, height);
        params.gravity = gravity;
        addView(handle, params);

        handle.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    cancelLongPressTimer();
                    resizing = true;
                    handler.removeCallbacks(hideHandlesRunnable);
                    resizeStartX = event.getRawX();
                    resizeStartY = event.getRawY();
                    resizeStartWidth = getWidth();
                    resizeStartHeight = getHeight();
                    if(listener != null) listener.onResizeStart();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    applyResize(direction,
                            Math.round(event.getRawX() - resizeStartX),
                            Math.round(event.getRawY() - resizeStartY));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    resizing = false;
                    if(listener != null) listener.onResizeEnd();
                    handler.postDelayed(hideHandlesRunnable, 2000);
                    return true;
                default:
                    return false;
            }
        });

        for(int i = 0; i < handles.length; i++) {
            if(handles[i] == null) {
                handles[i] = handle;
                break;
            }
        }
    }

    private void applyResize(int direction, int dx, int dy) {
        ViewGroup.LayoutParams raw = getLayoutParams();
        if(!(raw instanceof GridLayout.LayoutParams)) return;

        GridLayout.LayoutParams lp = (GridLayout.LayoutParams) raw;
        int minWidth = Math.round(96 * density);
        int minHeight = Math.round(48 * density);
        int maxWidth = getRootView().getWidth() > 0 ? getRootView().getWidth() : resizeStartWidth;
        int maxHeight = getRootView().getHeight() > 0 ? getRootView().getHeight() : resizeStartHeight;

        int newWidth = resizeStartWidth;
        int newHeight = resizeStartHeight;
        if((direction & DIR_LEFT) != 0) {
            newWidth = clamp(resizeStartWidth - dx, minWidth, maxWidth);
        } else if((direction & DIR_RIGHT) != 0) {
            newWidth = clamp(resizeStartWidth + dx, minWidth, maxWidth);
        }
        if((direction & DIR_TOP) != 0) {
            newHeight = clamp(resizeStartHeight - dy, minHeight, maxHeight);
        } else if((direction & DIR_BOTTOM) != 0) {
            newHeight = clamp(resizeStartHeight + dy, minHeight, maxHeight);
        }

        lp.width = newWidth;
        lp.height = newHeight;
        setLayoutParams(lp);

        if(listener != null) listener.onResizeMove(direction, dx, dy);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(Math.max(min, max), value));
    }

    private int dp(int value) {
        return Math.round(value * density);
    }
}
