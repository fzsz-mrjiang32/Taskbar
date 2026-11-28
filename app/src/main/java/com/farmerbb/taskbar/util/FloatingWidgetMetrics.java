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

package com.farmerbb.taskbar.util;

/**
 * 悬浮小部件的尺寸几何，纯 Java 无 Android 依赖，便于 JVM 单测。
 *
 * <p>关键设计：悬浮窗尺寸跟 <b>provider 声明的实际尺寸</b>走，而不是跟桌面格子走。
 * 之前用整格高度当窗口高度，遇到 Firefox 搜索这类"内容只有 40dp 高"的组件时，
 * 窗口会把格子撑满、内容缩在中间，出现大片空白。</p>
 */
public final class FloatingWidgetMetrics {

    /** 任何 widget 都不该小于这个宽度，否则无法命中内部控件。 */
    public static final int MIN_WIDTH_DP = 96;

    /** 控制栏收起后贴边露出的胶囊宽度（dp）。 */
    public static final int EDGE_HANDLE_WIDTH_DP = 12;

    /** 长按前的容错位移：手指轻微抖动不该作废长按，超过这个距离才算滑动。 */
    public static final int LONG_PRESS_SLOP_DP = 24;

    /** 比系统长按提前的毫秒数。 */
    public static final int LONG_PRESS_LEAD_MS = 140;

    /** 贴边胶囊的高度上限（dp），保持细长条观感。 */
    public static final int EDGE_HANDLE_MAX_HEIGHT_DP = 96;

    /** 拖动缩放时允许的最小高度（dp）。 */
    public static final int MIN_HEIGHT_DP = 32;

    private FloatingWidgetMetrics() {}

    /**
     * 初始宽度（px）。
     *
     * <p>优先级：provider 的 minWidth（dp）→ targetCellWidth × 单格宽度 → 兜底 180dp。
     * 结果收敛到 [{@link #MIN_WIDTH_DP}, areaWidth]。</p>
     */
    public static int initialWidthPx(int minWidthDp, int targetCells, int cellWidthPx,
                                     float density, int areaWidth) {
        int px;
        if(minWidthDp > 0) {
            px = Math.round(minWidthDp * safeDensity(density));
        } else if(targetCells > 0 && cellWidthPx > 0) {
            px = targetCells * cellWidthPx;
        } else {
            px = Math.round(180 * safeDensity(density));
        }
        return clamp(px, minWidthPx(density), Math.max(1, areaWidth));
    }

    /**
     * 初始高度（px）。与宽度同构，但下限用 {@link #MIN_HEIGHT_DP}：
     * 1×1 的时钟/搜索框本来就矮，窗口就该矮。
     */
    public static int initialHeightPx(int minHeightDp, int targetCells, int cellHeightPx,
                                      float density, int areaHeight) {
        int px;
        if(minHeightDp > 0) {
            px = Math.round(minHeightDp * safeDensity(density));
        } else if(targetCells > 0 && cellHeightPx > 0) {
            px = targetCells * cellHeightPx;
        } else {
            px = Math.round(80 * safeDensity(density));
        }
        return clamp(px, minHeightPx(density), Math.max(1, areaHeight));
    }

    public static int minWidthPx(float density) {
        return Math.round(MIN_WIDTH_DP * safeDensity(density));
    }

    public static int minHeightPx(float density) {
        return Math.round(MIN_HEIGHT_DP * safeDensity(density));
    }

    /** 拖动缩放后的宽度，收敛到 [minWidth, maxWidth]。 */
    public static int resizeWidth(int startWidth, int dx, int minWidth, int maxWidth) {
        return clamp(startWidth + dx, Math.max(1, minWidth), Math.max(1, maxWidth));
    }

    /** 拖动缩放后的高度，收敛到 [minHeight, maxHeight]。 */
    public static int resizeHeight(int startHeight, int dy, int minHeight, int maxHeight) {
        return clamp(startHeight + dy, Math.max(1, minHeight), Math.max(1, maxHeight));
    }

    /**
     * 像素尺寸换算成占几个格子（四舍五入，至少 1 格）。
     * 用于把自由缩放的结果回写成桌面网格跨度，下一次按网格位置显示时保持一致。
     */
    public static int spanForSize(int sizePx, int cellPx) {
        if(cellPx <= 0) return 1;
        return Math.max(1, Math.round((float) sizePx / cellPx));
    }

    /** span × 单格尺寸，回写成像素。 */
    public static int pxForSpan(int span, int cellPx) {
        return Math.max(1, Math.max(1, span) * Math.max(1, cellPx));
    }

    /**
     * 贴边胶囊的实际宽度：在"胶囊宽度"和"当前窗口宽度"之间取小，
     * 避免小尺寸 widget 收起后反而变宽。
     */
    public static int edgeHandleWidthPx(int expandedWidth, float density) {
        int handle = Math.round(EDGE_HANDLE_WIDTH_DP * safeDensity(density));
        return Math.max(1, Math.min(Math.max(1, expandedWidth), handle));
    }

    /** 贴边胶囊的高度：细长条，最高 96dp，但不高于原窗口。 */
    public static int edgeHandleHeightPx(int expandedHeight, float density) {
        int max = Math.round(EDGE_HANDLE_MAX_HEIGHT_DP * safeDensity(density));
        return Math.max(1, Math.min(Math.max(1, expandedHeight), max));
    }

    /**
     * 自家长按延迟：比系统长按早 {@value #LONG_PRESS_LEAD_MS}ms，最低 200ms。
     *
     * <p>WebView、TextView 的长按识别都用 {@code ViewConfiguration.getLongPressTimeout()}
     * （多数机型 500ms，部分 ROM 是 400ms）。只要在它之前接管并发 {@code ACTION_CANCEL}，
     * 组件自己的长按就不会触发；按系统值动态提前，比写死 380ms 在 400ms 的 ROM 上更稳。</p>
     */
    public static long longPressDelayMs(int systemTimeoutMs) {
        int timeout = systemTimeoutMs <= 0 ? 500 : systemTimeoutMs;
        return Math.max(200L, (long) timeout - LONG_PRESS_LEAD_MS);
    }

    private static float safeDensity(float density) {
        return density <= 0.1f ? 1f : density;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
