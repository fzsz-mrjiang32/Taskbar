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

import java.util.Locale;

/**
 * 小部件尺寸选项：把 "1,2"（spanX,spanY）解析成跨度，并校验是否放入给定网格。
 * 与 strings.xml 的 tb_widget_size_spans 数组一一对应，纯 Java 便于单测。
 */
public final class WidgetSizeOption {

    public final int spanX;
    public final int spanY;

    public WidgetSizeOption(int spanX, int spanY) {
        this.spanX = Math.max(1, spanX);
        this.spanY = Math.max(1, spanY);
    }

    public static WidgetSizeOption parse(String value) {
        if(value == null) return new WidgetSizeOption(1, 1);

        String[] parts = value.split(",", 2);
        if(parts.length != 2) return new WidgetSizeOption(1, 1);

        try {
            return new WidgetSizeOption(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim())
            );
        } catch (NumberFormatException e) {
            return new WidgetSizeOption(1, 1);
        }
    }

    /**
     * 按 provider 声明的尺寸推算它应占的格子数，公式对齐 AOSP Launcher3
     * {@code LauncherAppWidgetProviderInfo.getSpan}：
     *
     * <pre>span = max(1, ceil((widgetSize + padding + spacing) / (cellSize + spacing)))</pre>
     *
     * <ul>
     *   <li>Android 12+：targetCellWidth/Height（单位就是格子数）在 [1, 网格] 内时直接采用；</li>
     *   <li>其余情况：用 minWidth/minHeight（单位 dp）按上面的公式换算；</li>
     *   <li>最终收敛到 [1, 网格数]，尊重 provider 的预定义大小（如 1×4），不再硬截断成 2×2。</li>
     * </ul>
     *
     * @param paddingDp 桌面为 widget 预留的内边距（dp），对应 Launcher3 的 widgetPadding
     * @param spacingDp 格子间距（dp），对应 Launcher3 的 cellLayoutBorderSpacePx
     */
    public static WidgetSizeOption fromProviderInfo(int minWidthDp, int minHeightDp,
                                                    int targetCellWidth, int targetCellHeight,
                                                    int cellWidthDp, int cellHeightDp,
                                                    int columns, int rows,
                                                    int paddingDp, int spacingDp) {
        int spanX = spanFromDp(minWidthDp, cellWidthDp, paddingDp, spacingDp);
        int spanY = spanFromDp(minHeightDp, cellHeightDp, paddingDp, spacingDp);

        if(targetCellWidth >= 1 && targetCellWidth <= columns
                && targetCellHeight >= 1 && targetCellHeight <= rows) {
            spanX = targetCellWidth;
            spanY = targetCellHeight;
        }

        return new WidgetSizeOption(
                Math.max(1, Math.min(spanX, Math.max(1, columns))),
                Math.max(1, Math.min(spanY, Math.max(1, rows)))
        );
    }

    /** 兼容旧调用：无 padding/spacing 的简化换算。 */
    public static WidgetSizeOption fromProviderInfo(int minWidthDp, int minHeightDp,
                                                    int targetCellWidth, int targetCellHeight,
                                                    int cellWidthDp, int cellHeightDp,
                                                    int columns, int rows) {
        return fromProviderInfo(minWidthDp, minHeightDp, targetCellWidth, targetCellHeight,
                cellWidthDp, cellHeightDp, columns, rows, 0, 0);
    }

    /**
     * AOSP Launcher3 的格子换算公式：n*cell + (n-1)*spacing - padding = widgetSize
     * 解得 n = ceil((widgetSize + padding + spacing) / (cellSize + spacing))。
     */
    private static int spanFromDp(int widgetSizeDp, int cellSizeDp, int paddingDp, int spacingDp) {
        if(widgetSizeDp <= 0 || cellSizeDp <= 0) return 1;
        double denominator = (double) cellSizeDp + Math.max(0, spacingDp);
        double numerator = (double) widgetSizeDp + Math.max(0, paddingDp) + Math.max(0, spacingDp);
        return Math.max(1, (int) Math.ceil(numerator / denominator));
    }

    /**
     * resizeMode 是否允许在该轴调节。对齐 AppWidgetProviderInfo.RESIZE_* 位标志：
     * RESIZE_NONE(0) 表示完全不可调；未知值(-1) 保守地按两轴都可调处理。
     */
    public static boolean canResize(int resizeMode, int axisFlag) {
        if(resizeMode < 0) return true;
        if(resizeMode == 0) return false;
        return (resizeMode & axisFlag) != 0;
    }

    /**
     * 像素转 dp。AppWidgetHostView.updateAppWidgetSize 的参数单位是 dp，
     * 若把 px 直接传进去，在高清平板上 provider 会按数倍尺寸渲染而铺满屏幕。
     */
    public static int pxToDp(int px, float density) {
        return Math.max(1, Math.round(px / Math.max(0.1f, density)));
    }

    public boolean fits(int columns, int rows) {
        return spanX >= 1 && spanY >= 1 && spanX <= columns && spanY <= rows;
    }

    /** 网格行列不足时收敛到可容纳的最大跨度，保证 widget 不会越界。 */
    public WidgetSizeOption clamp(int columns, int rows) {
        return new WidgetSizeOption(
                Math.min(spanX, Math.max(1, columns)),
                Math.min(spanY, Math.max(1, rows))
        );
    }

    public String toSpanValue() {
        return String.format(Locale.ROOT, "%d,%d", spanX, spanY);
    }

    @Override
    public String toString() {
        return toSpanValue();
    }
}
