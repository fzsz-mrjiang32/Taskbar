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

import java.util.ArrayList;
import java.util.List;

/**
 * 纯 Java 的桌面网格模型：把若干 {@link DesktopItem} 放到分页网格上，负责占用检测、
 * 自动寻找空位、增删与分页。不含 Android 依赖，可用普通 JVM 单元测试覆盖。
 *
 * 悬浮小部件不占网格格子（它们是独立窗口），但仍按 page 归属参与分页。
 */
public final class DesktopLayout {

    private final int columns;
    private final int rows;
    private final List<DesktopItem> items = new ArrayList<>();

    public DesktopLayout(int columns, int rows) {
        this.columns = Math.max(1, columns);
        this.rows = Math.max(1, rows);
    }

    public int getColumns() {
        return columns;
    }

    public int getRows() {
        return rows;
    }

    public int getPageSize() {
        return columns * rows;
    }

    public List<DesktopItem> getItems() {
        return items;
    }

    /** 某格子是否被某个非悬浮项占据（返回占据该格的项，否则 null）。 */
    public DesktopItem occupantAt(int page, int row, int column) {
        for(DesktopItem item : items) {
            if(item.floating || item.page != page) continue;
            if(row >= item.row && row < item.row + item.spanY
                    && column >= item.column && column < item.column + item.spanX)
                return item;
        }
        return null;
    }

    /** 检查给定项能否放在指定位置：不越界、且不与其他非悬浮项重叠。 */
    public boolean canPlace(DesktopItem candidate, int page, int row, int column) {
        if(row < 0 || column < 0) return false;
        if(row + candidate.spanY > rows || column + candidate.spanX > columns) return false;

        for(int r = row; r < row + candidate.spanY; r++)
            for(int c = column; c < column + candidate.spanX; c++)
                if(occupantAt(page, r, c) != null) return false;

        return true;
    }

    /**
     * 在指定页寻找能容纳 spanX × spanY 的第一个空位，返回 {row, column}；
     * 找不到返回 null。按行优先扫描。
     */
    public int[] findFreeSlot(int page, int spanX, int spanY) {
        if(spanX < 1 || spanY < 1 || spanX > columns || spanY > rows) return null;

        for(int row = 0; row <= rows - spanY; row++)
            for(int column = 0; column <= columns - spanX; column++)
                if(canPlace(new DesktopItem(DesktopItem.Type.APP, "", "",
                        DesktopItem.NO_WIDGET_ID, page, row, column, spanX, spanY, false),
                        page, row, column))
                    return new int[]{row, column};

        return null;
    }

    /** 在所有现有页里找空位；都满了则在末尾追加一页再找。返回 {page, row, column}。 */
    public int[] findFreeSlotAutoPage(int spanX, int spanY) {
        int pages = Math.max(1, getPageCount());
        for(int page = 0; page < pages; page++) {
            int[] slot = findFreeSlot(page, spanX, spanY);
            if(slot != null) return new int[]{page, slot[0], slot[1]};
        }

        int[] slot = findFreeSlot(pages, spanX, spanY);
        if(slot != null) return new int[]{pages, slot[0], slot[1]};
        return null;
    }

    /** 加入一个项；若能放下返回 true。悬浮项不参与占用检测，总能加入。 */
    public boolean add(DesktopItem item) {
        if(item.floating) {
            items.add(item);
            return true;
        }
        if(!canPlace(item, item.page, item.row, item.column)) return false;

        items.add(item);
        return true;
    }

    /**
     * 加入一个项，若原位置被占则自动寻找空位（必要时新建页）。
     * 返回真正落位的项（位置可能被调整），放不下返回 null。
     */
    public DesktopItem addAuto(DesktopItem item) {
        if(item.floating) {
            items.add(item);
            return item;
        }

        if(canPlace(item, item.page, item.row, item.column)) {
            items.add(item);
            return item;
        }

        int[] slot = findFreeSlotAutoPage(item.spanX, item.spanY);
        if(slot == null) return null;

        item.page = slot[0];
        item.row = slot[1];
        item.column = slot[2];
        items.add(item);
        return item;
    }

    public boolean removeWidget(int appWidgetId) {
        return items.removeIf(item -> item.isWidget() && item.appWidgetId == appWidgetId);
    }

    public boolean removeComponent(String componentName) {
        return items.removeIf(item -> componentName.equals(item.componentName));
    }

    public DesktopItem findWidget(int appWidgetId) {
        for(DesktopItem item : items)
            if(item.isWidget() && item.appWidgetId == appWidgetId) return item;
        return null;
    }

    public List<DesktopItem> itemsOnPage(int page) {
        List<DesktopItem> result = new ArrayList<>();
        for(DesktopItem item : items)
            if(item.page == page) result.add(item);
        return result;
    }

    /** 页数至少为 1，保证空桌面也有一页。 */
    public int getPageCount() {
        int maxPage = 0;
        for(DesktopItem item : items) maxPage = Math.max(maxPage, item.page);
        return maxPage + 1;
    }

    public void clear() {
        items.clear();
    }

    /** 把像素坐标换算成网格列号，超出范围时收敛到边界。拖动落位用。 */
    public static int clampColumn(int x, int viewWidth, int columns) {
        if(viewWidth <= 0 || columns <= 0) return 0;
        int column = x * columns / viewWidth;
        return Math.max(0, Math.min(columns - 1, column));
    }

    /** 把像素坐标换算成网格行号，超出范围时收敛到边界。 */
    public static int clampRow(int y, int viewHeight, int rows) {
        if(viewHeight <= 0 || rows <= 0) return 0;
        int row = y * rows / viewHeight;
        return Math.max(0, Math.min(rows - 1, row));
    }

    public static String serializeAll(List<DesktopItem> items) {
        StringBuilder builder = new StringBuilder();
        for(DesktopItem item : items) {
            if(builder.length() > 0) builder.append('\n');
            builder.append(item.serialize());
        }
        return builder.toString();
    }

    public static List<DesktopItem> deserializeAll(String stored) {
        List<DesktopItem> result = new ArrayList<>();
        if(stored == null || stored.isEmpty()) return result;

        for(String record : stored.split("\n", -1)) {
            DesktopItem item = DesktopItem.deserialize(record);
            if(item != null) result.add(item);
        }
        return result;
    }
}
