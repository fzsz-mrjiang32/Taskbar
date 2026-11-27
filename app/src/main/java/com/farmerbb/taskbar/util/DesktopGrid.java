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
 * Pure pagination model for the overlay desktop: maps a flat list of app entries onto
 * (page, row, column) slots. Kept free of Android dependencies so the mapping can be
 * unit tested without an emulator.
 */
public final class DesktopGrid {

    private final int columns;
    private final int rows;
    private final int itemCount;
    private final int pageSize;
    private final int pageCount;

    public DesktopGrid(int columns, int rows, int itemCount) {
        this.columns = Math.max(1, columns);
        this.rows = Math.max(1, rows);
        this.itemCount = Math.max(0, itemCount);
        this.pageSize = this.columns * this.rows;
        this.pageCount = Math.max(1, (this.itemCount + this.pageSize - 1) / this.pageSize);
    }

    public int getColumns() {
        return columns;
    }

    public int getRows() {
        return rows;
    }

    public int getItemCount() {
        return itemCount;
    }

    public int getPageSize() {
        return pageSize;
    }

    public int getPageCount() {
        return pageCount;
    }

    /** Page that owns the given flat index, clamped into the valid page range. */
    public int pageOf(int index) {
        if(index < 0 || index >= itemCount) return -1;
        return index / pageSize;
    }

    /** Flat index shown at the given slot of the given page, or -1 when the slot is empty. */
    public int indexAt(int page, int row, int column) {
        if(page < 0 || page >= pageCount) return -1;
        if(row < 0 || row >= rows || column < 0 || column >= columns) return -1;

        int index = page * pageSize + row * columns + column;
        return index < itemCount ? index : -1;
    }

    /** Number of items on a page (the last page is usually partially filled). */
    public int itemCountOnPage(int page) {
        if(page < 0 || page >= pageCount) return 0;

        int remaining = itemCount - page * pageSize;
        return Math.min(pageSize, Math.max(0, remaining));
    }
}
