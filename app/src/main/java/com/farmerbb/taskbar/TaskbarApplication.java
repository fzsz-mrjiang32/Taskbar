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

package com.farmerbb.taskbar;

import android.app.Application;

import com.farmerbb.taskbar.util.CrashLogger;
import com.farmerbb.taskbar.util.U;

/**
 * 进程级入口，只做一件事：尽早挂上崩溃取证。
 *
 * <p>此前 {@link CrashLogger} 只在 {@code UIHostService.onCreate} 里安装。用户打开设置页、
 * 点一下菜单就崩的时候，任务栏服务可能还没创建（或被系统清掉），于是崩溃发生在主进程
 * 却没有任何记录，设置页自然显示「还没有崩溃记录」。放到 Application 之后，无论崩在
 * Activity、Service 还是悬浮窗线程，都会落一份完整堆栈。</p>
 *
 * <p>library 构建会把代码并入宿主，不能接管宿主的未捕获异常，因此跳过。</p>
 */
public class TaskbarApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        try {
            if(!U.isLibrary(this)) CrashLogger.install(this);
        } catch (Throwable ignored) {
            // 取证失败绝不能影响启动
        }
    }
}
