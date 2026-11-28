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
 * 开始菜单几何计算，纯函数、无 Android 依赖，便于 JVM 单测。
 *
 * <p>解决两个历史问题：</p>
 * <ol>
 *   <li>自定义尺寸直接按 px 写入，grid 模式再乘列数倍率，导致菜单跑出屏幕；
 *       这里在写入前把宽高 clamp 到「屏幕 − 边距」的可用区域。</li>
 *   <li>行列数固定取资源值，尺寸变化后格子过密/过疏；这里按 clamp 后的实际
 *       宽高与单项尺寸推算行列。用户可强制行数或列数（二选一，互斥），
 *       被强制的维度锁定，另一维度仍按尺寸推算。</li>
 * </ol>
 */
public final class StartMenuGeometry {

    /** 最小可用尺寸，避免菜单缩到无法点击。 */
    public static final int MIN_WIDTH_DP = 160;
    public static final int MIN_HEIGHT_DP = 160;
    /** 单个格子/行的近似尺寸（dp），用于按窗口大小推算行列。 */
    public static final int ITEM_WIDTH_DP = 72;
    public static final int ITEM_HEIGHT_DP = 56;

    private StartMenuGeometry() {}

    /**
     * 把期望的菜单宽高（px）clamp 到可用区域。
     *
     * @param desiredWidth,desiredHeight 期望尺寸（px）
     * @param availableWidth,availableHeight 屏幕减去边距后的可用区域（px）
     * @param density 屏幕密度
     * @return {width, height}
     */
    public static int[] clampSize(int desiredWidth, int desiredHeight,
                                  int availableWidth, int availableHeight, float density) {
        float d = density > 0.1f ? density : 1f;
        int availW = Math.max(1, availableWidth);
        int availH = Math.max(1, availableHeight);

        int minW = Math.min(availW, Math.max(1, Math.round(MIN_WIDTH_DP * d)));
        int minH = Math.min(availH, Math.max(1, Math.round(MIN_HEIGHT_DP * d)));

        int w = clamp(desiredWidth, minW, availW);
        int h = clamp(desiredHeight, minH, availH);
        return new int[]{w, h};
    }

    /**
     * 按实际窗口尺寸推算行数与列数。
     *
     * @param widthPx,heightPx clamp 后的菜单内容尺寸（px）
     * @param itemWidthDp,itemHeightDp 单项尺寸（dp）
     * @param forcedRows 用户强制行数（0 表示自动）
     * @param forcedColumns 用户强制列数（0 表示自动）
     * @param density 屏幕密度
     * @return {rows, columns}，两者都至少为 1；强制值优先且二者互斥（同时非 0 时以列数为准）
     */
    public static int[] resolveGrid(int widthPx, int heightPx,
                                    int itemWidthDp, int itemHeightDp,
                                    int forcedRows, int forcedColumns, float density) {
        float d = density > 0.1f ? density : 1f;
        int itemW = Math.max(1, Math.round((itemWidthDp > 0 ? itemWidthDp : ITEM_WIDTH_DP) * d));
        int itemH = Math.max(1, Math.round((itemHeightDp > 0 ? itemHeightDp : ITEM_HEIGHT_DP) * d));

        int autoCols = Math.max(1, Math.round(widthPx / (float) itemW));
        int autoRows = Math.max(1, Math.round(heightPx / (float) itemH));

        int rows, columns;
        if(forcedColumns > 0) {
            columns = forcedColumns;
            rows = autoRows;
        } else if(forcedRows > 0) {
            rows = forcedRows;
            columns = autoCols;
        } else {
            rows = autoRows;
            columns = autoCols;
        }

        return new int[]{Math.max(1, rows), Math.max(1, columns)};
    }

    /** 边缘 resize 时，把拖拽增量应用到宽高并 clamp；返回 {width, height}。 */
    public static int[] resize(int startWidth, int startHeight, int dx, int dy,
                               boolean fromLeft, boolean fromTop,
                               int availableWidth, int availableHeight, float density) {
        int w = fromLeft ? startWidth - dx : startWidth + dx;
        int h = fromTop ? startHeight - dy : startHeight + dy;
        return clampSize(w, h, availableWidth, availableHeight, density);
    }

    private static int clamp(int value, int min, int max) {
        if(max < min) max = min;
        return Math.max(min, Math.min(max, value));
    }
}
