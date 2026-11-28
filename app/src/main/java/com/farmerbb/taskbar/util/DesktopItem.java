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
 * 叠加桌面上的一项：要么是一个固定的应用快捷方式，要么是一个桌面小部件。
 * 小部件占据 spanX × spanY 个格子，并可选择成为独立悬浮窗（此时不占桌面格子）。
 * 这里刻意不引用任何 Android 类，序列化后可直接写进 SharedPreferences，便于纯 JVM 单测。
 */
public final class DesktopItem {

    public enum Type { APP, WIDGET }

    public static final int NO_WIDGET_ID = -1;

    public final Type type;
    public final String componentName;
    public int page;
    public int row;
    public int column;
    public int spanX;
    public int spanY;
    public boolean floating;
    /** 悬浮 widget 是否常驻屏幕（桌面隐藏时依旧显示）。 */
    public boolean pinned;
    /** 悬浮 widget 是否贴边收起为窄条。 */
    public boolean collapsed;
    /** provider 是否允许调节大小，1x1 或 resizeMode=NONE 时为 false。 */
    public boolean resizable;
    /** 悬浮窗自定义宽度（dp），0 表示沿用 provider 声明尺寸。 */
    public int floatWidthDp;
    /** 悬浮窗自定义高度（dp），0 表示沿用 provider 声明尺寸。 */
    public int floatHeightDp;
    public int appWidgetId;
    public String label;

    public DesktopItem(Type type, String componentName, String label, int appWidgetId,
                       int page, int row, int column, int spanX, int spanY, boolean floating) {
        this.type = type;
        this.componentName = componentName == null ? "" : componentName;
        this.label = label == null ? "" : label;
        this.appWidgetId = appWidgetId;
        this.page = Math.max(0, page);
        this.row = Math.max(0, row);
        this.column = Math.max(0, column);
        this.spanX = Math.max(1, spanX);
        this.spanY = Math.max(1, spanY);
        this.floating = floating && type == Type.WIDGET;
        this.pinned = false;
        this.collapsed = false;
        this.resizable = true;
        this.floatWidthDp = 0;
        this.floatHeightDp = 0;
    }

    public static DesktopItem app(String componentName, String label, int page, int row, int column) {
        return new DesktopItem(Type.APP, componentName, label, NO_WIDGET_ID,
                page, row, column, 1, 1, false);
    }

    public static DesktopItem widget(int appWidgetId, String provider, String label,
                                     int page, int row, int column,
                                     int spanX, int spanY, boolean floating) {
        return new DesktopItem(Type.WIDGET, provider, label, appWidgetId,
                page, row, column, spanX, spanY, floating);
    }

    public boolean isWidget() {
        return type == Type.WIDGET;
    }

    public boolean isFloating() {
        return floating;
    }

    public int cells() {
        return spanX * spanY;
    }

    /** 转义可能出现在应用标签里的分隔符与换行，保证序列化后可无损还原。 */
    private static String encode(String value) {
        return value.replace("%", "%25")
                .replace(";", "%3B")
                .replace("\n", "%0A")
                .replace("\r", "%0D");
    }

    private static String decode(String value) {
        return value.replace("%3B", ";")
                .replace("%0A", "\n")
                .replace("%0D", "\r")
                .replace("%25", "%");
    }

    /**
     * 序列化为分号分隔记录：
     * type;page;row;column;spanX;spanY;floating;appWidgetId;componentName;label;pinned;collapsed;resizable;floatWidthDp;floatHeightDp
     * 后五字段为新增，反序列化时兼容旧的十字段与十三字段记录。
     */
    public String serialize() {
        return String.join(";",
                type == Type.WIDGET ? "W" : "A",
                Integer.toString(page),
                Integer.toString(row),
                Integer.toString(column),
                Integer.toString(spanX),
                Integer.toString(spanY),
                Boolean.toString(floating),
                Integer.toString(appWidgetId),
                encode(componentName),
                encode(label),
                Boolean.toString(pinned),
                Boolean.toString(collapsed),
                Boolean.toString(resizable),
                Integer.toString(floatWidthDp),
                Integer.toString(floatHeightDp)
        );
    }

    public static DesktopItem deserialize(String record) {
        if(record == null) return null;

        String[] parts = record.split(";", -1);
        if(parts.length != 10 && parts.length != 13 && parts.length != 15) return null;

        try {
            Type type = "W".equals(parts[0]) ? Type.WIDGET
                    : "A".equals(parts[0]) ? Type.APP : null;
            if(type == null) return null;

            int page = Integer.parseInt(parts[1]);
            int row = Integer.parseInt(parts[2]);
            int column = Integer.parseInt(parts[3]);
            int spanX = Integer.parseInt(parts[4]);
            int spanY = Integer.parseInt(parts[5]);
            boolean floating = Boolean.parseBoolean(parts[6]);
            int widgetId = Integer.parseInt(parts[7]);

            DesktopItem item = new DesktopItem(type, decode(parts[8]), decode(parts[9]), widgetId,
                    page, row, column, spanX, spanY, floating);
            if(parts.length >= 13) {
                item.pinned = Boolean.parseBoolean(parts[10]);
                item.collapsed = Boolean.parseBoolean(parts[11]);
                item.resizable = Boolean.parseBoolean(parts[12]);
            }
            if(parts.length == 15) {
                item.floatWidthDp = Math.max(0, Integer.parseInt(parts[13]));
                item.floatHeightDp = Math.max(0, Integer.parseInt(parts[14]));
            }
            return item;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
