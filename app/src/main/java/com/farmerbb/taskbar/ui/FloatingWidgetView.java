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

package com.farmerbb.taskbar.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.farmerbb.taskbar.R;

/**
 * 悬浮小部件的外壳：顶部一条类窗口标题栏（拖动把手 + 收起 + 关闭），
 * 下面才是真正的 AppWidgetHostView。这样 widget 内部的点击不会被拖动吞掉，
 * 交互与桌面窗口一致。参考 Launcher3 只有 1x1 widget 才直接透传点击的思路。
 */
public final class FloatingWidgetView extends LinearLayout {

    public interface Actions {
        void onDragHandleTouched();
        void onCollapseClicked();
        void onCloseClicked();
    }

    private final View dragHandle;
    private final View content;
    private final TextView title;
    private final ImageButton collapseButton;

    public FloatingWidgetView(Context context, String label, Actions actions) {
        super(context);
        setOrientation(LinearLayout.VERTICAL);

        int pad = Math.round(4 * context.getResources().getDisplayMetrics().density);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#D9242024"));
        bg.setCornerRadius(12 * context.getResources().getDisplayMetrics().density);
        setBackground(bg);
        setPadding(pad, pad, pad, pad);

        dragHandle = new LinearLayout(context);
        LinearLayout handleLayout = (LinearLayout) dragHandle;
        handleLayout.setOrientation(LinearLayout.HORIZONTAL);
        handleLayout.setGravity(Gravity.CENTER_VERTICAL);
        handleLayout.setBackgroundColor(Color.parseColor("#33FFFFFF"));

        title = new TextView(context);
        title.setText(label);
        title.setTextColor(Color.parseColor("#FFFFFFFF"));
        title.setTextSize(12);
        title.setSingleLine(true);
        title.setPadding(pad * 2, pad, pad, pad);
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        handleLayout.addView(title, titleParams);

        collapseButton = new ImageButton(context);
        collapseButton.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        collapseButton.setBackgroundColor(Color.TRANSPARENT);
        collapseButton.setContentDescription(context.getString(R.string.tb_widget_collapse));
        collapseButton.setOnClickListener(v -> actions.onCollapseClicked());
        handleLayout.addView(collapseButton, new LinearLayout.LayoutParams(
                Math.round(32 * context.getResources().getDisplayMetrics().density),
                Math.round(32 * context.getResources().getDisplayMetrics().density)));

        ImageButton closeButton = new ImageButton(context);
        closeButton.setImageResource(android.R.drawable.ic_menu_delete);
        closeButton.setBackgroundColor(Color.TRANSPARENT);
        closeButton.setContentDescription(context.getString(R.string.tb_remove_widget));
        closeButton.setOnClickListener(v -> actions.onCloseClicked());
        handleLayout.addView(closeButton, new LinearLayout.LayoutParams(
                Math.round(32 * context.getResources().getDisplayMetrics().density),
                Math.round(32 * context.getResources().getDisplayMetrics().density)));

        dragHandle.setOnTouchListener((v, event) -> {
            actions.onDragHandleTouched();
            return false;
        });
        addView(dragHandle, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        content = new FrameLayout(context);
        addView(content, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f));
    }

    /** 把 widget 视图放进内容区。 */
    public void setWidget(View widget) {
        ViewGroupRef.removeAll(content);
        ((FrameLayout) content).addView(widget, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /** 返回唯一的拖动把手（供外部绑定拖动逻辑）。 */
    public View getDragHandle() {
        return dragHandle;
    }

    /** 收起状态下只显示标题栏，隐藏 widget 内容。 */
    public void setCollapsed(boolean collapsed) {
        content.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        collapseButton.setImageResource(collapsed
                ? android.R.drawable.ic_menu_add
                : android.R.drawable.ic_menu_close_clear_cancel);
    }

    /** 小型辅助类，避免直接依赖 ViewGroup 类型导入冲突。 */
    private static final class ViewGroupRef {
        static void removeAll(View view) {
            if(view instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) view).removeAllViews();
            }
        }
    }
}
