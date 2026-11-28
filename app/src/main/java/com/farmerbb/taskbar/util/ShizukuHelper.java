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

import android.content.Context;
import android.content.pm.PackageManager;

import com.farmerbb.taskbar.BuildConfig;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuRemoteProcess;

/**
 * Shizuku 集成：借用 root / adb 权限替用户完成那些「必须点系统设置页」的授权。
 *
 * <p>叠加桌面依赖两项特殊权限，手动操作路径很长：</p>
 * <ul>
 *   <li>{@code SYSTEM_ALERT_WINDOW}（显示在其他应用上层）——决定任务栏/桌面能不能显示；</li>
 *   <li>{@code GET_USAGE_STATS}（使用情况访问）——决定桌面能否感知前台应用切换。</li>
 * </ul>
 *
 * <p>两者都对应 {@code appops}，shell 身份就能改。装了 Shizuku 的用户点一下即可完成，
 * 没装的走原有系统设置引导，两条路都保留。</p>
 *
 * <p>Shizuku 不可用时所有方法都安全降级：{@link #isAvailable()} 返回 false，
 * 执行类方法返回空串，绝不把异常抛给调用方。</p>
 */
public final class ShizukuHelper {

    public static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";

    private static final int REQUEST_CODE = 0x5A17;

    private static Runnable pendingResult;
    private static boolean listenerRegistered;

    private static final Shizuku.OnRequestPermissionResultListener RESULT_LISTENER =
            (requestCode, grantResult) -> {
                if(requestCode != REQUEST_CODE) return;

                Runnable callback = pendingResult;
                pendingResult = null;
                if(callback != null) callback.run();
            };

    private ShizukuHelper() {}

    /** Shizuku 应用是否安装（没装就没必要提示授权）。 */
    public static boolean isInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo(SHIZUKU_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Shizuku 服务是否在运行（binder 可用）。 */
    public static boolean isAvailable() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 本应用是否已获得 Shizuku 授权。 */
    public static boolean hasPermission() {
        try {
            if(!isAvailable()) return false;
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 请求授权。无论授予与否都会回调 {@code onResult}，调用方用
     * {@link #hasPermission()} 判断结果即可。
     */
    public static void requestPermission(Runnable onResult) {
        if(hasPermission() || !isAvailable()) {
            if(onResult != null) onResult.run();
            return;
        }

        pendingResult = onResult;
        try {
            if(!listenerRegistered) {
                Shizuku.addRequestPermissionResultListener(RESULT_LISTENER);
                listenerRegistered = true;
            }
            Shizuku.requestPermission(REQUEST_CODE);
        } catch (Throwable t) {
            pendingResult = null;
            if(onResult != null) onResult.run();
        }
    }

    /** 以 shell 身份执行一条命令，返回 stdout + stderr（失败返回空串）。 */
    public static String exec(String command) {
        if(!hasPermission()) return "";

        ShizukuRemoteProcess process = null;
        try {
            process = Shizuku.newProcess(new String[]{"sh", "-c", command}, null, null);
            String output = readAll(process.getInputStream());
            String error = readAll(process.getErrorStream());
            process.waitFor();
            return (output + error).trim();
        } catch (Throwable t) {
            return "";
        } finally {
            if(process != null) {
                try { process.destroy(); } catch (Throwable ignored) {}
            }
        }
    }

    /** 读取 appops 当前值；拿不到返回空串。 */
    public static String getAppOp(String appOp) {
        return exec("appops get " + BuildConfig.APPLICATION_ID + " " + appOp);
    }

    /** 授予「使用情况访问」。执行后请用 {@link ForegroundMonitor#hasUsageAccess} 复核。 */
    public static boolean grantUsageStats() {
        return setAppOp("GET_USAGE_STATS");
    }

    /** 授予「显示在其他应用上层」。 */
    public static boolean grantOverlay() {
        return setAppOp("SYSTEM_ALERT_WINDOW");
    }

    /** 允许后台运行，降低被系统冻结/清理的概率。 */
    public static boolean allowBackgroundRun() {
        return setAppOp("RUN_IN_BACKGROUND");
    }

    private static boolean setAppOp(String appOp) {
        String packageName = BuildConfig.APPLICATION_ID;
        if(packageName == null || packageName.isEmpty()) return false;

        String output = exec("appops set " + packageName + " " + appOp + " allow");
        String lower = output.toLowerCase(java.util.Locale.ROOT);
        if(lower.contains("exception") || lower.contains("error")) return false;

        return getAppOp(appOp).contains("allow");
    }

    private static String readAll(InputStream stream) {
        if(stream == null) return "";
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString("UTF-8");
        } catch (Exception e) {
            return "";
        } finally {
            try { stream.close(); } catch (Exception ignored) {}
        }
    }

    /** 一句话状态，供设置页直接展示。 */
    public static String describeState(Context context) {
        if(!isInstalled(context)) return "not_installed";
        if(!isAvailable()) return "not_running";
        if(!hasPermission()) return "no_permission";
        return "ready";
    }
}
