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

import static com.farmerbb.taskbar.util.Constants.POSITION_BOTTOM_VERTICAL_LEFT;
import static com.farmerbb.taskbar.util.Constants.POSITION_BOTTOM_VERTICAL_RIGHT;
import static com.farmerbb.taskbar.util.Constants.POSITION_TOP_VERTICAL_LEFT;
import static com.farmerbb.taskbar.util.Constants.POSITION_TOP_VERTICAL_RIGHT;

/**
 * Screen rectangle occupied by the overlay desktop. The desktop never covers the taskbar,
 * so the taskbar stays clickable while the desktop is open. All inputs are pixels, which
 * keeps the calculation a pure function that can be unit tested.
 */
public final class DesktopGeometry {

    public final int x;
    public final int y;
    public final int width;
    public final int height;

    private DesktopGeometry(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public static DesktopGeometry calculate(int displayWidth,
                                            int displayHeight,
                                            int statusBarInset,
                                            String taskbarPosition,
                                            int taskbarThickness,
                                            boolean taskbarAtTop,
                                            boolean taskbarAtLeft) {
        int left = 0;
        int top = Math.max(0, statusBarInset);
        int right = displayWidth;
        int bottom = displayHeight;

        boolean vertical = isVerticalPosition(taskbarPosition);
        int thickness = Math.max(1, taskbarThickness);

        if(vertical) {
            if(taskbarAtLeft) left = Math.min(displayWidth, thickness);
            else right = Math.max(left + 1, displayWidth - thickness);
        } else {
            if(taskbarAtTop) top = Math.max(top, thickness);
            else bottom = Math.max(top + 1, displayHeight - thickness);
        }

        int width = Math.max(1, right - left);
        int height = Math.max(1, bottom - top);
        return new DesktopGeometry(left, top, width, height);
    }

    private static boolean isVerticalPosition(String position) {
        return POSITION_TOP_VERTICAL_LEFT.equals(position)
                || POSITION_TOP_VERTICAL_RIGHT.equals(position)
                || POSITION_BOTTOM_VERTICAL_LEFT.equals(position)
                || POSITION_BOTTOM_VERTICAL_RIGHT.equals(position);
    }
}
