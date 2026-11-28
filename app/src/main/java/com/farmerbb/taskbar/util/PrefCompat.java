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
 * 偏好值的宽松解析，纯函数。
 *
 * <p>背景：{@code ListPreference} 落盘永远是 String，而同一个 key 可能被
 * {@code getInt} 读取，直接取会抛 {@code ClassCastException}。把解析规则集中在这里，
 * 既方便单测，也避免每个调用点各写一套 try/catch。</p>
 */
public final class PrefCompat {

    private PrefCompat() {}

    public static int parseInt(Object raw, int defaultValue) {
        if(raw instanceof Number) return ((Number) raw).intValue();

        if(raw instanceof String) {
            try {
                return Integer.parseInt(((String) raw).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }

        if(raw instanceof Boolean) return ((Boolean) raw) ? 1 : 0;
        return defaultValue;
    }

    public static boolean parseBoolean(Object raw, boolean defaultValue) {
        if(raw instanceof Boolean) return (Boolean) raw;

        if(raw instanceof Number) return ((Number) raw).intValue() != 0;

        if(raw instanceof String) {
            String value = ((String) raw).trim();
            if("true".equalsIgnoreCase(value)) return true;
            if("false".equalsIgnoreCase(value)) return false;
        }

        return defaultValue;
    }
}
