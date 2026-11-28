/* Copyright 2016 Braden Farmer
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

package com.farmerbb.taskbar.service;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.util.U;

import static com.farmerbb.taskbar.util.Constants.*;

public class PowerMenuService extends AccessibilityService {

    private final BroadcastReceiver powerMenuReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if(!performGlobalAction(intent.getIntExtra(EXTRA_ACTION, -1))) {
                U.showToast(PowerMenuService.this, R.string.tb_lock_device_not_supported);
            }
        }
    };

    /**
     * 只做一件事：把「前台窗口切换到哪个应用」转成一条包内广播。
     *
     * <p>叠加桌面需要知道用户是不是从小组件里点开了别的应用，好及时收起自己；
     * 这件事只有无障碍能实时拿到。服务本身<b>不读取任何窗口内容</b>
     * （{@code canRetrieveWindowContent="false"}），只取事件自带的包名/类名。</p>
     */
    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if(event == null) return;
        if(event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;

        CharSequence packageName = event.getPackageName();
        if(packageName == null) return;

        Intent intent = new Intent(ACTION_FOREGROUND_PACKAGE);
        intent.setPackage(getPackageName());
        intent.putExtra(EXTRA_PACKAGE_NAME, packageName.toString());
        if(event.getClassName() != null) {
            intent.putExtra(EXTRA_CLASS_NAME, event.getClassName().toString());
        }

        try {
            sendBroadcast(intent);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onCreate() {
        super.onCreate();

        U.registerReceiver(this, powerMenuReceiver, ACTION_ACCESSIBILITY_ACTION);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        U.unregisterReceiver(this, powerMenuReceiver);
    }
}