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

package com.farmerbb.taskbar.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;

/**
 * Horizontally paged container used by the overlay desktop. Pages are laid out edge to edge
 * and the view always settles on a page boundary, mirroring the paging behaviour of common
 * open source launchers.
 */
public class DesktopPager extends HorizontalScrollView {

    public interface OnPageChangedListener {
        void onPageChanged(int page);
    }

    private int pageCount = 1;
    private int currentPage = 0;
    private OnPageChangedListener listener;

    public DesktopPager(Context context) {
        super(context);
    }

    public DesktopPager(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public DesktopPager(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setPageCount(int pageCount) {
        this.pageCount = Math.max(1, pageCount);
        this.currentPage = Math.min(currentPage, this.pageCount - 1);
    }

    public int getPageCount() {
        return pageCount;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setOnPageChangedListener(OnPageChangedListener listener) {
        this.listener = listener;
    }

    public void goToPage(int page) {
        int target = Math.max(0, Math.min(page, pageCount - 1));
        int width = getWidth();
        if(width <= 0) {
            currentPage = target;
            return;
        }

        if(target == currentPage && getScrollX() == target * width) return;

        currentPage = target;
        smoothScrollTo(target * width, 0);
        notifyPageChanged(target);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        applyPageWidth(w);
        scrollTo(currentPage * w, 0);
    }

    public void applyPageWidth(int width) {
        if(width <= 0) return;

        View container = getChildAt(0);
        if(!(container instanceof ViewGroup)) return;

        ViewGroup group = (ViewGroup) container;
        for(int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            ViewGroup.LayoutParams params = child.getLayoutParams();
            if(params != null && params.width != width) {
                params.width = width;
                child.setLayoutParams(params);
            }
        }
    }

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);

        int width = getWidth();
        if(width <= 0) return;

        int page = Math.round(l / (float) width);
        page = Math.max(0, Math.min(page, pageCount - 1));
        if(page != currentPage) {
            currentPage = page;
            notifyPageChanged(page);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        boolean handled = super.onTouchEvent(ev);

        int action = ev.getActionMasked();
        if(action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
            snapToNearest();

        return handled;
    }

    @Override
    public void fling(int velocityX) {
        // Deliberately no inertia: the pager snaps directly to the neighbouring page.
        snapToNearest();
    }

    private void snapToNearest() {
        int width = getWidth();
        if(width <= 0 || pageCount <= 1) return;

        int page = Math.round(getScrollX() / (float) width);
        page = Math.max(0, Math.min(page, pageCount - 1));
        smoothScrollTo(page * width, 0);
    }

    private void notifyPageChanged(int page) {
        if(listener != null) listener.onPageChanged(page);
    }
}
