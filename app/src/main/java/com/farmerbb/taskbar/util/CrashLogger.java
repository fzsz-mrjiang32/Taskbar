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
import android.os.Build;
import android.os.Process;

import com.farmerbb.taskbar.BuildConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 崩溃取证。
 *
 * <p>任务栏是常驻服务，崩溃后用户往往只看到「突然没了」，拿不到堆栈，问题无法定位。
 * 这里在进程级挂一个 {@code UncaughtExceptionHandler}，把崩溃堆栈连同版本、机型、
 * 系统版本落盘，用户可以在「高级设置 → 最近的崩溃日志」里直接看到并复制。</p>
 *
 * <p>只记录、不吞掉：异常仍交给系统原有处理器，行为与未安装时完全一致。</p>
 */
public final class CrashLogger {

    private static final String DIR_NAME = "crash";
    private static final int MAX_FILES = 5;

    private static boolean installed;

    private CrashLogger() {}

    public static void install(Context context) {
        if(installed) return;
        installed = true;

        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                record(app, throwable);
            } catch (Throwable ignored) {}

            if(previous != null) {
                previous.uncaughtException(thread, throwable);
            } else {
                Process.killProcess(Process.myPid());
            }
        });
    }

    /** 落盘一份崩溃记录，返回文件（失败返回 null）。 */
    public static File record(Context context, Throwable throwable) {
        if(context == null || throwable == null) return null;

        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer);
        throwable.printStackTrace(writer);
        writer.flush();

        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        StringBuilder text = new StringBuilder()
                .append("time: ").append(new Date().toString()).append('\n')
                .append("version: ").append(BuildConfig.VERSION_NAME)
                .append(" (").append(BuildConfig.VERSION_CODE).append(")\n")
                .append("sdk: ").append(Build.VERSION.SDK_INT).append('\n')
                .append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
                .append("thread: ").append(Thread.currentThread().getName()).append('\n')
                .append('\n')
                .append(buffer.toString());

        File dir = new File(context.getFilesDir(), DIR_NAME);
        if(!dir.exists() && !dir.mkdirs()) return null;

        File file = new File(dir, "crash-" + timestamp + ".txt");
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(text.toString().getBytes("UTF-8"));
        } catch (IOException e) {
            return null;
        }

        prune(dir);
        return file;
    }

    /** 最近的崩溃文本；没有记录返回 null。 */
    public static String latest(Context context) {
        File latest = latestFile(context);
        if(latest == null) return null;

        try (java.io.FileInputStream stream = new java.io.FileInputStream(latest)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while((read = stream.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toString("UTF-8");
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * 最近一次崩溃的本地时间文案（如 {@code 11-28 13:43}），没有记录返回 null。
     * 设置页每次进入都会重新调用，所以崩完再打开一定能看到最新时间。
     */
    public static String latestTime(Context context) {
        File latest = latestFile(context);
        if(latest == null) return null;
        return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                .format(new Date(latest.lastModified()));
    }

    /** 是否存在崩溃记录。 */
    public static boolean hasRecord(Context context) {
        return latestFile(context) != null;
    }

    public static File latestFile(Context context) {
        File dir = new File(context.getFilesDir(), DIR_NAME);
        if(!dir.isDirectory()) return null;

        File[] files = dir.listFiles((d, name) -> name.startsWith("crash-") && name.endsWith(".txt"));
        if(files == null || files.length == 0) return null;

        List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort(Comparator.comparingLong(File::lastModified).reversed());
        return sorted.get(0);
    }

    public static void clear(Context context) {
        File dir = new File(context.getFilesDir(), DIR_NAME);
        File[] files = dir.listFiles();
        if(files == null) return;
        for(File file : files) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static void prune(File dir) {
        File[] files = dir.listFiles((d, name) -> name.startsWith("crash-") && name.endsWith(".txt"));
        if(files == null || files.length <= MAX_FILES) return;

        List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort(Comparator.comparingLong(File::lastModified));
        for(int i = 0; i < sorted.size() - MAX_FILES; i++) {
            //noinspection ResultOfMethodCallIgnored
            sorted.get(i).delete();
        }
    }
}
