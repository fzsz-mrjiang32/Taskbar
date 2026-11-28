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
 * 任务栏显隐闸门。
 *
 * <p>任务栏的显隐有三个来源：用户点箭头、桌面进出（{@code ACTION_TEMP_*}）、
 * 以及「键盘弹起时自动收起」的位置启发式。三者会在几百毫秒内互相打架——
 * 典型现象是任务栏自己缩起来、过一秒又弹回来，来回抖。</p>
 *
 * <p>这里做两件事，都是纯逻辑、可单测：</p>
 * <ol>
 *   <li><b>去重</b>：目标状态与当前一致时直接丢弃。重复广播（例如桌面 onStart/onStop
 *       连发）不再产生第二次视图变更。</li>
 *   <li><b>限频</b>：与上一次真实变更间隔不足 {@link #DEFAULT_MIN_FLIP_INTERVAL_MS}
 *       的反向请求丢弃，避免「收起—弹出—收起」的高速抖动；用户主动点的操作走
 *       {@code force}，不受限频影响。</li>
 * </ol>
 */
public final class TaskbarVisibilityGate {

    public static final int UNKNOWN = -1;
    public static final int HIDDEN = 0;
    public static final int SHOWN = 1;

    /** 两次反向变更之间的最小间隔，低于此值视为抖动。 */
    public static final long DEFAULT_MIN_FLIP_INTERVAL_MS = 350L;

    private final long minFlipIntervalMs;

    private int state = UNKNOWN;
    private long lastChangeAt;

    public TaskbarVisibilityGate() {
        this(DEFAULT_MIN_FLIP_INTERVAL_MS);
    }

    public TaskbarVisibilityGate(long minFlipIntervalMs) {
        this.minFlipIntervalMs = Math.max(0L, minFlipIntervalMs);
    }

    public boolean shouldApply(int target, long now) {
        return shouldApply(target, now, false);
    }

    public boolean shouldApply(int target, long now, boolean force) {
        if(target == state) return false;
        if(force || state == UNKNOWN) return true;

        return now - lastChangeAt >= minFlipIntervalMs;
    }

    /** 视图真的变了才记，保证 {@link #getState()} 与屏幕上看到的一致。 */
    public void record(int newState, long now) {
        state = newState;
        lastChangeAt = now;
    }

    /**
     * 校正状态但不动时间戳。用于「目标状态已经达成」的重复请求：
     * 状态对齐了，但不应把限频窗口往后推，否则连续的空请求会把后续自动收起一直挡住。
     */
    public void sync(int newState) {
        state = newState;
    }

    public int getState() {
        return state;
    }

    public long getLastChangeAt() {
        return lastChangeAt;
    }

    public void reset() {
        state = UNKNOWN;
        lastChangeAt = 0L;
    }
}
