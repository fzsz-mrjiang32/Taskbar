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
 * 悬浮小部件贴边吸附的纯几何逻辑，不含 Android 依赖，便于 JVM 单测。
 *
 * 参考系统「悬浮窗 / 磁贴侧边栏」的交互：拖动松手后若靠近屏幕左右边缘，
 * 自动吸附并把 widget 收成一条窄边条（只露出拖拽把手）；点按边条即可展开。
 */
public final class FloatingWidgetSnap {

    public enum Edge { NONE, LEFT, RIGHT, TOP, BOTTOM }

    private FloatingWidgetSnap() {}

    /**
     * 判断松手位置应吸附到哪条边。只有中心点落入边缘阈值范围才吸附。
     *
     * @param x, y        widget 左上角坐标（px）
     * @param width, height widget 尺寸（px）
     * @param areaWidth, areaHeight 可用区域尺寸（px）
     * @param threshold   边缘吸附阈值（px）
     */
    public static Edge resolve(int x, int y, int width, int height,
                               int areaWidth, int areaHeight, int threshold) {
        if(areaWidth <= 0 || areaHeight <= 0) return Edge.NONE;

        int centerX = x + width / 2;
        int centerY = y + height / 2;

        if(centerX <= threshold) return Edge.LEFT;
        if(centerX >= areaWidth - threshold) return Edge.RIGHT;
        if(centerY <= threshold) return Edge.TOP;
        if(centerY >= areaHeight - threshold) return Edge.BOTTOM;
        return Edge.NONE;
    }

    /** 吸附到指定边后，widget 左上角应处于的坐标。 */
    public static int[] snapTo(Edge edge, int x, int y, int width, int height,
                               int areaWidth, int areaHeight) {
        switch (edge) {
            case LEFT:   return new int[]{0, clamp(y, 0, Math.max(0, areaHeight - height))};
            case RIGHT:  return new int[]{Math.max(0, areaWidth - width),
                    clamp(y, 0, Math.max(0, areaHeight - height))};
            case TOP:    return new int[]{clamp(x, 0, Math.max(0, areaWidth - width)), 0};
            case BOTTOM: return new int[]{clamp(x, 0, Math.max(0, areaWidth - width)),
                    Math.max(0, areaHeight - height)};
            default:     return new int[]{x, y};
        }
    }

    /** 收起为边条时露出的宽度（px）：仅保留可点击的把手。 */
    public static int collapsedWidth(int expandedWidth, int handleWidth) {
        return Math.min(Math.max(1, expandedWidth), Math.max(1, handleWidth));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
