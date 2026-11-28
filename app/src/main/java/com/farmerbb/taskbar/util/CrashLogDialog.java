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

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.farmerbb.taskbar.R;

/** 崩溃日志弹窗：一级设置与高级设置共用同一套展示，避免两处行为不一致。 */
public final class CrashLogDialog {

    private CrashLogDialog() {}

    public static void show(final Activity activity) {
        show(activity, null);
    }

    /**
     * @param onChanged 日志被清空后回调，让设置页立刻刷新摘要，不必等下次 onResume。
     */
    public static void show(final Activity activity, final Runnable onChanged) {
        if(activity == null || activity.isFinishing()) return;

        final String log = CrashLogger.latest(activity);
        if(log == null || log.isEmpty()) {
            U.showToast(activity, R.string.tb_crash_log_empty);
            return;
        }

        int padding = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        TextView content = new TextView(activity);
        content.setText(log);
        content.setTextSize(11);
        content.setTextIsSelectable(true);
        content.setPadding(padding, padding, padding, padding);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(activity)
                .setTitle(R.string.tb_pref_crash_log)
                .setView(scroll)
                .setPositiveButton(R.string.tb_crash_log_copy, (dialog, which) -> {
                    ClipboardManager clipboard =
                            (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if(clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("taskbar-crash", log));
                        U.showToast(activity, R.string.tb_crash_log_copied);
                    }
                })
                .setNeutralButton(R.string.tb_crash_log_clear, (dialog, which) -> {
                    CrashLogger.clear(activity);
                    U.showToast(activity, R.string.tb_crash_log_empty);
                    if(onChanged != null) onChanged.run();
                })
                .setNegativeButton(R.string.tb_action_cancel, null)
                .show();
    }

    /** 供设置页显示的一行摘要，没有记录时返回「还没有崩溃记录」。 */
    public static String summary(Context context) {
        String time = CrashLogger.latestTime(context);
        if(time == null) return context.getString(R.string.tb_crash_log_empty);
        return context.getString(R.string.tb_crash_log_summary_latest, time);
    }
}
