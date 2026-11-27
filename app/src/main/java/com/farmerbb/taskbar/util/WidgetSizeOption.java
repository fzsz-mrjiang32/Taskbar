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

    /** 单个 widget 默认占用的格子上限，避免声明尺寸很大的 provider 一添加就铺满整页。 */
    private static final int DEFAULT_MAX_SPAN = 4;

    /**
     * 根据 provider 声明的"已知可读"尺寸推算初始跨度，与原生桌面一致：
     * Android 12+ 优先用 targetCellWidth/targetCellHeight（单位就是格子数）；
     * 老版本用 minWidth/minHeight（单位 dp）除以单格 dp 后向上取整。
     * 结果收敛到 [1, min(网格数, 4)]，保证不会一添加就占满整屏。
     */
    public static WidgetSizeOption fromProviderInfo(int minWidthDp, int minHeightDp,
                                                    int targetCellWidth, int targetCellHeight,
                                                    int cellWidthDp, int cellHeightDp,
                                                    int columns, int rows) {
        int spanX;
        int spanY;
        if(targetCellWidth > 0 && targetCellHeight > 0) {
            spanX = targetCellWidth;
            spanY = targetCellHeight;
        } else {
            spanX = minWidthDp > 0 && cellWidthDp > 0
                    ? (int) Math.ceil((double) minWidthDp / cellWidthDp) : 2;
            spanY = minHeightDp > 0 && cellHeightDp > 0
                    ? (int) Math.ceil((double) minHeightDp / cellHeightDp) : 2;
        }

        int maxX = Math.max(1, Math.min(columns, DEFAULT_MAX_SPAN));
        int maxY = Math.max(1, Math.min(rows, DEFAULT_MAX_SPAN));
        return new WidgetSizeOption(
                Math.max(1, Math.min(spanX, maxX)),
                Math.max(1, Math.min(spanY, maxY))
        );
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
