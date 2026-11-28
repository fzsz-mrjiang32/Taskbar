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
 * 叠加桌面背景色的解析与校验，纯 Java。支持若干预设（含 fully transparent）与
 * 用户自定义 #RRGGBB / #AARRGGBB。返回 0 表示完全透明。
 */
public final class DesktopBackground {

    public static final String PRESET_DARK = "dark";
    public static final String PRESET_LIGHT = "light";
    public static final String PRESET_TRANSPARENT = "transparent";
    public static final String PRESET_BLUR = "blur";
    public static final String PRESET_IMAGE = "image";
    public static final String PRESET_VIDEO = "video";
    /** 用户自定义的 #RRGGBB / #AARRGGBB，实际颜色值直接写在偏好里。 */
    public static final String PRESET_CUSTOM = "custom";

    private static final int DARK = 0xD9141218;
    private static final int LIGHT = 0xDDFFFFFF;

    private DesktopBackground() {}

    /** 把偏好值解析为 ARGB 颜色；未知值回退到 dark。完全透明返回 0。 */
    public static int parse(String value) {
        if(value == null) return DARK;

        String normalized = value.trim().toLowerCase(Locale.ROOT);
        switch (normalized) {
            case PRESET_DARK:
                return DARK;
            case PRESET_LIGHT:
                return LIGHT;
            case PRESET_TRANSPARENT:
            case PRESET_BLUR:
                return 0;
            default:
                return parseHex(normalized);
        }
    }

    /** 解析 #RRGGBB 或 #AARRGGBB；非法返回默认 dark。 */
    public static int parseHex(String hex) {
        if(hex == null || hex.isEmpty() || hex.charAt(0) != '#') return DARK;

        String digits = hex.substring(1);
        try {
            if(digits.length() == 6)
                return 0xFF000000 | (Integer.parseInt(digits, 16) & 0xFFFFFF);
            if(digits.length() == 8)
                // 8 位含 alpha 的值可能超过 Integer.MAX_VALUE，用 long 解析再收窄保留位模式
                return (int) Long.parseLong(digits, 16);
        } catch (NumberFormatException ignored) {}

        return DARK;
    }

    public static boolean isTransparent(int argb) {
        return (argb >>> 24) == 0;
    }

    /** 是否是需要保留渐变/模糊的预设（背景视图不应被纯色覆盖）。 */
    public static boolean isGradientPreset(String value) {
        return value == null || PRESET_DARK.equalsIgnoreCase(value.trim());
    }
}
