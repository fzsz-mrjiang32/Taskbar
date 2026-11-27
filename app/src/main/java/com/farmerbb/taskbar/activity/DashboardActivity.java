/* Based on code by Leonardo Fischer
 * See https://github.com/lgfischer/WidgetHostExample
 *
 * Copyright 2016 Braden Farmer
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

package com.farmerbb.taskbar.activity;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.view.KeyEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.helper.DashboardHelper;
import com.farmerbb.taskbar.util.DisplayInfo;
import com.farmerbb.taskbar.helper.LauncherHelper;
import com.farmerbb.taskbar.util.U;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static com.farmerbb.taskbar.util.Constants.*;

public class DashboardActivity extends Activity {

    private AppWidgetManager mAppWidgetManager;
    private AppWidgetHost mAppWidgetHost;

    private final int REQUEST_PICK_APPWIDGET = 456;
    private final int REQUEST_CREATE_APPWIDGET = 789;

    private boolean shouldFinish = true;
    private boolean shouldCollapse = true;
    private boolean contextMenuFix = false;
    private int cellId = -1;

    private final BroadcastReceiver addWidgetReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mAppWidgetManager = AppWidgetManager.getInstance(context);
            mAppWidgetHost = new AppWidgetHost(context, intent.getIntExtra(EXTRA_APPWIDGET_ID, -1));
            cellId = intent.getIntExtra(EXTRA_CELL_ID, -1);
            showAddChoice();
        }
    };

    private final BroadcastReceiver removeWidgetReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, Intent intent) {
            cellId = intent.getIntExtra(EXTRA_CELL_ID, -1);

            SharedPreferences pref = U.getSharedPreferences(DashboardActivity.this);
            if(pref.getInt(PREF_DASHBOARD_WIDGET_PREFIX + cellId, -1) != -1) {
                boolean isFloating = pref.getBoolean(
                        PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_floating",
                        false
                );
                new AlertDialog.Builder(DashboardActivity.this)
                        .setTitle(R.string.tb_remove_widget)
                        .setItems(new CharSequence[]{
                                getString(R.string.tb_widget_resize),
                                getString(isFloating
                                        ? R.string.tb_widget_stop_floating
                                        : R.string.tb_widget_make_floating),
                                getString(R.string.tb_remove_widget)
                        }, (dialog, which) -> {
                            if(which == 0)
                                showWidgetSizes();
                            else if(which == 1)
                                toggleWidgetFloating();
                            else
                                confirmRemoveWidget();
                        })
                        .setNegativeButton(R.string.tb_action_cancel, null)
                        .show();
            } else {
                confirmRemoveWidget();
            }
            shouldFinish = false;
        }
    };

    private final BroadcastReceiver finishReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            shouldCollapse = false;

            if(contextMenuFix)
                U.startFreeformHack(DashboardActivity.this);

            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        contextMenuFix = getIntent().hasExtra(EXTRA_CONTEXT_MENU_FIX);

        // Detect outside touches, and finish the activity when one is detected
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH);

        DisplayInfo display = U.getDisplayInfo(this);

        setContentView(R.layout.tb_incognito);

        LinearLayout layout = findViewById(R.id.incognitoLayout);
        layout.setLayoutParams(new FrameLayout.LayoutParams(display.width, display.height));

        U.registerReceiver(this, addWidgetReceiver, ACTION_ADD_WIDGET_REQUESTED);
        U.registerReceiver(this, removeWidgetReceiver, ACTION_REMOVE_WIDGET_REQUESTED);
        U.registerReceiver(this, finishReceiver, ACTION_DASHBOARD_DISAPPEARING);

        if(!DashboardHelper.getInstance().isDashboardOpen()) finish();
    }

    private void showAddChoice() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.tb_click_to_add_widget)
                .setItems(new CharSequence[]{
                        getString(R.string.tb_add_dashboard_widget),
                        getString(R.string.tb_add_dashboard_shortcut)
                }, (dialog, which) -> {
                    if(which == 0)
                        startWidgetPicker();
                    else
                        showShortcutPicker();
                })
                .setOnCancelListener(dialog -> shouldFinish = true)
                .show();
        shouldFinish = false;
    }

    private void startWidgetPicker() {
        int appWidgetId = mAppWidgetHost.allocateAppWidgetId();
        Intent pickIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK);
        pickIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);

        try {
            startActivityForResult(pickIntent, REQUEST_PICK_APPWIDGET);
            U.sendBroadcast(this, ACTION_TEMP_HIDE_TASKBAR);
        } catch(ActivityNotFoundException e) {
            mAppWidgetHost.deleteAppWidgetId(appWidgetId);
            U.showToast(this, R.string.tb_lock_device_not_supported);
            finish();
        }
    }

    private void showShortcutPicker() {
        LauncherApps launcherApps =
                (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        List<LauncherActivityInfo> activities = new ArrayList<>(
                launcherApps.getActivityList(null, Process.myUserHandle())
        );
        Collections.sort(activities, Comparator.comparing(
                info -> info.getLabel().toString(),
                String.CASE_INSENSITIVE_ORDER
        ));

        if(activities.isEmpty()) {
            U.showToast(this, R.string.tb_nothing_to_see_here);
            shouldFinish = true;
            return;
        }

        ArrayAdapter<LauncherActivityInfo> adapter = new ArrayAdapter<LauncherActivityInfo>(
                this,
                android.R.layout.select_dialog_item,
                activities
        ) {
            @Override
            public android.view.View getView(int position,
                                            android.view.View convertView,
                                            android.view.ViewGroup parent) {
                TextView view = convertView instanceof TextView
                        ? (TextView) convertView
                        : new TextView(DashboardActivity.this);
                LauncherActivityInfo info = getItem(position);
                float density = getResources().getDisplayMetrics().density;
                view.setText(info.getLabel());
                view.setGravity(Gravity.CENTER_VERTICAL);
                view.setPadding(Math.round(16 * density), Math.round(8 * density),
                        Math.round(16 * density), Math.round(8 * density));
                view.setCompoundDrawablesWithIntrinsicBounds(info.getIcon(0), null, null, null);
                view.setCompoundDrawablePadding(Math.round(16 * density));
                view.setMinHeight(Math.round(56 * density));
                return view;
            }
        };

        new AlertDialog.Builder(this)
                .setTitle(R.string.tb_add_dashboard_shortcut)
                .setAdapter(adapter, (dialog, which) -> {
                    ComponentName component = activities.get(which).getComponentName();
                    Intent completed = new Intent(ACTION_ADD_WIDGET_COMPLETED);
                    completed.putExtra(EXTRA_APPWIDGET_ID, -1);
                    completed.putExtra(EXTRA_CELL_ID, cellId);
                    completed.putExtra(EXTRA_COMPONENT_NAME, component.flattenToString());
                    U.sendBroadcast(this, completed);
                    U.sendBroadcast(this, ACTION_TEMP_SHOW_TASKBAR);
                    shouldFinish = true;
                    finish();
                })
                .setOnCancelListener(dialog -> shouldFinish = true)
                .show();
    }

    private void showWidgetSizes() {
        String[] spanValues = getResources().getStringArray(R.array.tb_widget_size_spans);
        new AlertDialog.Builder(this)
                .setTitle(R.string.tb_widget_size)
                .setItems(R.array.tb_widget_sizes, (dialog, which) -> {
                    String[] span = spanValues[which].split(",");
                    U.getSharedPreferences(this).edit()
                            .putInt(PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_span_x",
                                    Integer.parseInt(span[0]))
                            .putInt(PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_span_y",
                                    Integer.parseInt(span[1]))
                            .apply();
                    U.restartTaskbar(this);
                    shouldFinish = true;
                    finish();
                })
                .setOnCancelListener(dialog -> shouldFinish = true)
                .show();
    }

    private void toggleWidgetFloating() {
        String key = PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_floating";
        SharedPreferences pref = U.getSharedPreferences(this);
        pref.edit().putBoolean(key, !pref.getBoolean(key, false)).apply();
        U.restartTaskbar(this);
        shouldFinish = true;
        finish();
    }

    private void confirmRemoveWidget() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.tb_remove_widget)
                .setMessage(R.string.tb_are_you_sure)
                .setNegativeButton(R.string.tb_action_cancel, (dialog, which) -> {
                    U.sendBroadcast(this, ACTION_REMOVE_WIDGET_COMPLETED);
                    shouldFinish = true;
                })
                .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                    Intent removeIntent = new Intent(ACTION_REMOVE_WIDGET_COMPLETED);
                    removeIntent.putExtra(EXTRA_CELL_ID, cellId);
                    U.sendBroadcast(this, removeIntent);
                    shouldFinish = true;
                })
                .show();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if(event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_OUTSIDE) onBackPressed();
        return super.onTouchEvent(event);
    }

    @Override
    public void onBackPressed() {
        if(contextMenuFix) {
            U.startFreeformHack(this);
        }

        U.sendBroadcast(this, ACTION_HIDE_DASHBOARD);
    }

    @Override
    public boolean dispatchKeyShortcutEvent(KeyEvent event) {
        if(event.getAction() == KeyEvent.ACTION_DOWN) {
            event.getKeyCode();

            return true;
        }
        return super.dispatchKeyShortcutEvent(event);
    }

    @Override
    public void onTopResumedActivityChanged(boolean isTopResumedActivity) {
        if(!isTopResumedActivity)
            performOnPauseLogic();
    }

    @Override
    protected void onPause() {
        super.onPause();

        if(Build.VERSION.SDK_INT <= Build.VERSION_CODES.P)
            performOnPauseLogic();
    }

    private void performOnPauseLogic() {
        if(shouldFinish) {
            if(shouldCollapse) {
                if(U.shouldCollapse(this, true)) {
                    U.sendBroadcast(this, ACTION_HIDE_TASKBAR);
                } else {
                    U.sendBroadcast(this, ACTION_HIDE_START_MENU);
                }
            }

            contextMenuFix = false;
            onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        U.unregisterReceiver(this, addWidgetReceiver);
        U.unregisterReceiver(this, removeWidgetReceiver);
        U.unregisterReceiver(this, finishReceiver);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if(resultCode == RESULT_OK) {
            if(requestCode == REQUEST_PICK_APPWIDGET) {
                configureWidget(data);
            } else if(requestCode == REQUEST_CREATE_APPWIDGET) {
                createWidget(data);
            }
        } else if(resultCode == RESULT_CANCELED) {
            if(data != null) {
                int appWidgetId = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
                if(appWidgetId != -1) {
                    mAppWidgetHost.deleteAppWidgetId(appWidgetId);
                }
            }

            U.sendBroadcast(this, ACTION_ADD_WIDGET_COMPLETED);
            U.sendBroadcast(this, ACTION_TEMP_SHOW_TASKBAR);

            shouldFinish = true;
        }
    }

    private void configureWidget(Intent data) {
        Bundle extras = data.getExtras();
        int appWidgetId = extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
        AppWidgetProviderInfo appWidgetInfo = mAppWidgetManager.getAppWidgetInfo(appWidgetId);
        if(appWidgetInfo.configure != null) {
            Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
            intent.setComponent(appWidgetInfo.configure);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);

            try {
                startActivityForResult(intent, REQUEST_CREATE_APPWIDGET);
            } catch (Exception e) {
                U.showToast(this, R.string.tb_error_creating_widget);
                return;
            }

            SharedPreferences pref = U.getSharedPreferences(this);
            if(LauncherHelper.getInstance().isOnHomeScreen(this)
                    && (!pref.getBoolean(PREF_TASKBAR_ACTIVE, false)
                    || pref.getBoolean(PREF_IS_HIDDEN, false)))
                pref.edit().putBoolean(PREF_DONT_STOP_DASHBOARD, true).apply();

            shouldFinish = false;
        } else {
            createWidget(data);
        }
    }

    private void createWidget(Intent data) {
        Intent intent = new Intent(ACTION_ADD_WIDGET_COMPLETED);
        intent.putExtra(
                EXTRA_APPWIDGET_ID,
                data.getExtras().getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        );
        intent.putExtra(EXTRA_CELL_ID, cellId);

        U.sendBroadcast(this, intent);
        U.sendBroadcast(this, ACTION_TEMP_SHOW_TASKBAR);

        shouldFinish = true;
    }
}
