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
