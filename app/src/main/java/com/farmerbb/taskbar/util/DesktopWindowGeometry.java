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
 * 叠加桌面的窗口矩形计算，纯函数，便于单测。
 *
 * <p>默认铺满「屏幕减去任务栏」的区域；用户拖动边缘后保存自定义尺寸与位置，
 * 再打开时按保存值恢复。所有入参为 px，自定义值为 dp（0 表示未设置），
 * 输出为 {@code [x, y, width, height]}。</p>
 */
public final class DesktopWindowGeometry {

    /** 最小可用的桌面窗口，避免缩到无法操作。 */
    public static final int MIN_WIDTH_DP = 320;
    public static final int MIN_HEIGHT_DP = 320;

    /** 拖动后至少保留的可见宽度，防止窗口被拖到屏幕外找不回来。 */
    private static final int MIN_VISIBLE_DP = 56;

    private DesktopWindowGeometry() {}

    public static int[] resolve(int screenWidth,
                                int screenHeight,
                                int defaultX,
                                int defaultY,
                                int defaultWidth,
                                int defaultHeight,
                                int customWidthDp,
                                int customHeightDp,
                                int xDp,
                                int yDp,
                                float density) {
        float d = density <= 0.1f ? 1f : density;
        int screenW = Math.max(1, screenWidth);
        int screenH = Math.max(1, screenHeight);

        boolean custom = customWidthDp > 0 && customHeightDp > 0;

        int width = custom ? Math.round(customWidthDp * d) : defaultWidth;
        int height = custom ? Math.round(customHeightDp * d) : defaultHeight;

        int minW = Math.min(screenW, Math.max(1, Math.round(MIN_WIDTH_DP * d)));
        int minH = Math.min(screenH, Math.max(1, Math.round(MIN_HEIGHT_DP * d)));

        width = clamp(width, minW, screenW);
        height = clamp(height, minH, screenH);

        int x = (custom && xDp >= 0) ? Math.round(xDp * d) : defaultX;
        int y = (custom && yDp >= 0) ? Math.round(yDp * d) : defaultY;

        int minVisible = Math.max(1, Math.round(MIN_VISIBLE_DP * d));
        x = clamp(x, minVisible - width, screenW - minVisible);
        y = clamp(y, 0, Math.max(0, screenH - minVisible));

        return new int[] {x, y, width, height};
    }

    /** 拖动结束后把当前像素矩形换成 dp 值，用于持久化；返回 {w, h, x, y}。 */
    public static int[] toDp(int x, int y, int width, int height, float density) {
        float d = density <= 0.1f ? 1f : density;
        return new int[] {
                Math.round(width / d),
                Math.round(height / d),
                Math.round(x / d),
                Math.round(y / d)
        };
    }

    private static int clamp(int value, int min, int max) {
        if(max < min) max = min;
        return Math.max(min, Math.min(max, value));
    }
}
