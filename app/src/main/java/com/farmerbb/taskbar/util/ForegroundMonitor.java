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

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;

/**
 * 叠加桌面的「前台应用」哨兵。
 *
 * <p>叠加桌面是 {@code TYPE_APPLICATION_OVERLAY} 窗口，盖在所有 Activity 之上。
 * 用户在小组件里点了一个链接、或点了组件内部的按钮拉起别的应用时，应用其实已经
 * 切到后面去了，桌面却还浮在上面——看起来像「点不动 / 没反应」。正常桌面的做法是
 * 一旦有别的应用到前台就收起桌面，这里补上同等行为。</p>
 *
 * <p>两条数据源，互为补充：</p>
 * <ol>
 *   <li><b>无障碍</b>：{@code PowerMenuService} 收到 {@code TYPE_WINDOW_STATE_CHANGED}
 *       后发一条本地广播，实时、零轮询；</li>
 *   <li><b>使用情况访问</b>：{@link UsageStatsManager#queryEvents} 轮询，覆盖没开无障碍
 *       的用户。需要用户在系统设置里授予「使用情况访问」，可通过 Shizuku 一键授予。</li>
 * </ol>
 *
 * <p>判定不看「当前前台是谁」，只看<b>桌面显示期间是否又发生过一次前台 Activity 切换</b>：
 * 叠加窗口本身不会产生 RESUMED 事件，所以桌面刚弹出时不会误判；而同一个应用再开一个
 * Activity（Firefox 搜索组件 → Firefox 主界面）也能被识别，这是单纯比较包名做不到的。</p>
 */
public final class ForegroundMonitor {

    public interface Callback {
        void onForegroundChanged(String packageName, String className);
    }

    /** 桌面刚显示时的宽限期：躲开「打开桌面」这一下自身的窗口切换。 */
    private static final long GRACE_MS = 400L;
    /** 轮询间隔。只在桌面显示期间运行，代价可以忽略。 */
    private static final long POLL_INTERVAL_MS = 1200L;
    /** 每次回看的窗口，覆盖轮询间隔并留出余量。 */
    private static final long QUERY_WINDOW_MS = 5000L;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String ownPackage;

    private Callback callback;
    private boolean running;
    private boolean receiverRegistered;
    private long watchSinceUptime;
    private long watchSinceWall;

    public ForegroundMonitor(Context context) {
        this.context = context.getApplicationContext();
        this.ownPackage = context.getPackageName();
    }

    public void start(Callback callback) {
        stop();
        this.callback = callback;
        this.running = true;
        this.watchSinceUptime = SystemClock.elapsedRealtime();
        this.watchSinceWall = System.currentTimeMillis();

        registerAccessibilityReceiver();
        handler.postDelayed(pollRunnable, GRACE_MS + POLL_INTERVAL_MS);
    }

    public void stop() {
        running = false;
        callback = null;
        handler.removeCallbacks(pollRunnable);

        if(receiverRegistered) {
            try { context.unregisterReceiver(accessibilityReceiver); }
            catch (IllegalArgumentException ignored) {}
            receiverRegistered = false;
        }
    }

    public boolean isRunning() {
        return running;
    }

    /** 是否已经拿到「使用情况访问」权限（没有就只能靠无障碍）。 */
    public static boolean hasUsageAccess(Context context) {
        try {
            AppOpsManager appOps = (AppOpsManager)
                    context.getSystemService(Context.APP_OPS_SERVICE);
            if(appOps == null) return false;

            int mode;
            if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), context.getPackageName());
            } else {
                mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), context.getPackageName());
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 供单元测试/诊断：把一次前台切换喂进判定逻辑，返回是否应收起桌面。 */
    static boolean shouldCollapse(String ownPackage, String packageName,
                                  long sinceUptime, long nowUptime) {
        if(packageName == null || packageName.isEmpty()) return false;
        if(packageName.equals(ownPackage)) return false;
        return nowUptime - sinceUptime > GRACE_MS;
    }

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if(!running) return;

            String[] foreground = currentForeground();
            if(foreground != null) evaluate(foreground[0], foreground[1]);

            if(running) handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    private final BroadcastReceiver accessibilityReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            if(!running) return;
            String pkg = intent.getStringExtra(Constants.EXTRA_PACKAGE_NAME);
            String cls = intent.getStringExtra(Constants.EXTRA_CLASS_NAME);
            evaluate(pkg, cls);
        }
    };

    private void evaluate(String packageName, String className) {
        if(!running) return;
        if(!shouldCollapse(ownPackage, packageName,
                watchSinceUptime, SystemClock.elapsedRealtime())) return;

        Callback target = callback;
        stop();
        if(target != null) target.onForegroundChanged(packageName, className);
    }

    /** 最近一次前台 Activity，取自使用情况事件；没有权限时返回 null。 */
    private String[] currentForeground() {
        if(!hasUsageAccess(context)) return null;

        try {
            UsageStatsManager usage = (UsageStatsManager)
                    context.getSystemService(Context.USAGE_STATS_SERVICE);
            if(usage == null) return null;

            long now = System.currentTimeMillis();
            // 起点必须跳过宽限期：queryEvents 会把这段时间里「打开桌面」自身产生的
            // 窗口切换一并返回，若只靠回调时刻判断，1.2s 后的轮询会把旧事件当成新事件。
            long from = Math.max(watchSinceWall + GRACE_MS, now - QUERY_WINDOW_MS);

            UsageEvents events = usage.queryEvents(from, now);
            if(events == null) return null;

            UsageEvents.Event event = new UsageEvents.Event();
            String pkg = null;
            String cls = null;
            while(events.hasNextEvent()) {
                events.getNextEvent(event);
                // ACTIVITY_RESUMED == MOVE_TO_FOREGROUND == 1，低版本同样适用
                if(event.getEventType() == 1) {
                    pkg = event.getPackageName();
                    cls = event.getClassName();
                }
            }
            return pkg == null ? null : new String[]{pkg, cls};
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void registerAccessibilityReceiver() {
        if(receiverRegistered) return;
        try {
            IntentFilter filter = new IntentFilter(Constants.ACTION_FOREGROUND_PACKAGE);
            if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(accessibilityReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                context.registerReceiver(accessibilityReceiver, filter);
            }
            receiverRegistered = true;
        } catch (RuntimeException ignored) {}
    }
}
