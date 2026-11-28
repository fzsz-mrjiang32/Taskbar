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

package com.farmerbb.taskbar.activity;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.util.DesktopBackground;
import com.farmerbb.taskbar.util.U;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static com.farmerbb.taskbar.util.Constants.*;

/**
 * 叠加桌面的小部件选择器中转 Activity。因为 bindAppWidgetId / configure 都需要真实的
 * Activity 上下文，桌面控制器以广播方式把请求交给本 Activity，完成后再把 appWidgetId
 * 与元数据广播回去。界面是一个带预览图的应用网格，参考手机桌面的“添加小部件”体验。
 */
public class DesktopWidgetActivity extends Activity {

    public static final int HOST_ID = 1234;

    private static final int REQUEST_PICK_APPWIDGET = 456;
    private static final int REQUEST_CONFIGURE_APPWIDGET = 789;
    private static final int REQUEST_BIND_APPWIDGET = 1011;

    private AppWidgetManager widgetManager;
    private AppWidgetHost widgetHost;
    private GridView grid;

    private int page;
    private int row;
    private int column;
    private int pendingWidgetId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        widgetManager = AppWidgetManager.getInstance(this);
        widgetHost = new AppWidgetHost(this, HOST_ID);

        // 由桌面控制器用显式 Intent 启动，位置参数直接放在 extras 里
        Intent intent = getIntent();
        page = intent.getIntExtra(EXTRA_CELL_ID, 0);
        row = intent.getIntExtra(EXTRA_ROW, 0);
        column = intent.getIntExtra(EXTRA_COLUMN, 0);
        showWidgetPicker();
    }

    /** 显示所有已安装 provider 的预览网格；点击后走系统 bind + configure 流程。 */
    private void showWidgetPicker() {
        List<AppWidgetProviderInfo> providers =
                widgetManager.getInstalledProvidersForProfile(android.os.Process.myUserHandle());
        List<AppWidgetProviderInfo> sorted = new ArrayList<>(providers);
        Collections.sort(sorted, Comparator.comparing(
                info -> info.loadLabel(getPackageManager()).toString().toLowerCase(Locale.getDefault())
        ));

        View root = LayoutInflater.from(this).inflate(R.layout.tb_desktop_widget_picker, null);
        grid = root.findViewById(R.id.widget_picker_grid);
        View empty = root.findViewById(R.id.widget_picker_empty);
        if(sorted.isEmpty()) empty.setVisibility(View.VISIBLE);

        grid.setAdapter(new ProviderAdapter(sorted));

        int background = DesktopBackground.parse(
                U.getSharedPreferences(this).getString(PREF_DESKTOP_BACKGROUND, "dark"));
        root.setBackgroundColor(background == 0 ? 0xFF141218 : background);

        setContentView(root);

        // rc5: 限制选择器窗口不超过屏幕 90% 宽 / 80% 高，避免窄屏或平板上溢出。
        // 主题里 minWidth 是 70%/80%，这里补上上限（android 没有 windowMaxWidth 主题属性）。
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);
        int maxW = Math.max(1, Math.round(dm.widthPixels * 0.9f));
        int maxH = Math.max(1, Math.round(dm.heightPixels * 0.8f));
        android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
        // WRAP_CONTENT/MATCH_PARENT(-2/-1) 时按上限定宽，否则取较小值
        int w = lp.width <= 0 ? maxW : Math.min(lp.width, maxW);
        int h = lp.height <= 0 ? android.view.WindowManager.LayoutParams.WRAP_CONTENT
                : Math.min(lp.height, maxH);
        getWindow().setLayout(w, h);
    }

    private final class ProviderAdapter extends BaseAdapter {
        private final List<AppWidgetProviderInfo> providers;

        ProviderAdapter(List<AppWidgetProviderInfo> providers) {
            this.providers = providers;
        }

        @Override public int getCount() { return providers.size(); }
        @Override public Object getItem(int position) { return providers.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if(view == null)
                view = LayoutInflater.from(DesktopWidgetActivity.this)
                        .inflate(R.layout.tb_desktop_widget_picker_item, parent, false);

            AppWidgetProviderInfo info = providers.get(position);
            ImageView preview = view.findViewById(R.id.widget_preview);
            TextView label = view.findViewById(R.id.widget_label);

            Drawable image = info.loadPreviewImage(DesktopWidgetActivity.this, -1);
            if(image == null) image = info.loadIcon(DesktopWidgetActivity.this, -1);
            preview.setImageDrawable(image);
            label.setText(info.loadLabel(getPackageManager()));

            view.setOnClickListener(v -> beginAddWidget(info));
            return view;
        }
    }

    private void beginAddWidget(AppWidgetProviderInfo info) {
        int id = widgetHost.allocateAppWidgetId();
        pendingWidgetId = id;

        boolean bound = widgetManager.bindAppWidgetIdIfAllowed(id, info.provider);
        if(bound) {
            configureOrFinish(id);
            return;
        }

        // 某些系统要求用户显式授权绑定
        Intent bindIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
        bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
        try {
            startActivityForResult(bindIntent, REQUEST_BIND_APPWIDGET);
        } catch (Exception e) {
            widgetHost.deleteAppWidgetId(id);
            pendingWidgetId = -1;
            U.showToast(this, R.string.tb_error_creating_widget);
        }
    }

    private void configureOrFinish(int appWidgetId) {
        AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(appWidgetId);
        if(info == null) {
            finishWithCancel();
            return;
        }

        if(info.configure != null) {
            Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
            intent.setComponent(info.configure);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            try {
                startActivityForResult(intent, REQUEST_CONFIGURE_APPWIDGET);
                return;
            } catch (Exception ignored) {}
        }

        finishWithWidget(appWidgetId, info);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        int appWidgetId = data != null
                ? data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                : pendingWidgetId;

        if(resultCode != RESULT_OK) {
            if(appWidgetId != -1) widgetHost.deleteAppWidgetId(appWidgetId);
            finishWithCancel();
            return;
        }

        if(requestCode == REQUEST_BIND_APPWIDGET) {
            configureOrFinish(appWidgetId);
        } else if(requestCode == REQUEST_CONFIGURE_APPWIDGET) {
            AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(appWidgetId);
            if(info == null) finishWithCancel();
            else finishWithWidget(appWidgetId, info);
        } else {
            finishWithCancel();
        }
    }

    private void finishWithWidget(int appWidgetId, AppWidgetProviderInfo info) {
        String label = info.loadLabel(getPackageManager()).toString();

        Intent done = new Intent(ACTION_ADD_WIDGET_COMPLETED);
        done.putExtra(EXTRA_APPWIDGET_ID, appWidgetId);
        done.putExtra(EXTRA_PROVIDER, info.provider.flattenToString());
        done.putExtra(EXTRA_LABEL, label);
        done.putExtra(EXTRA_CELL_ID, page);
        done.putExtra(EXTRA_ROW, row);
        done.putExtra(EXTRA_COLUMN, column);

        // 把 provider 声明的已知尺寸带回给桌面，用于推算合理的初始跨度
        done.putExtra(EXTRA_MIN_WIDTH_DP, info.minWidth);
        done.putExtra(EXTRA_MIN_HEIGHT_DP, info.minHeight);
        done.putExtra(EXTRA_RESIZE_MODE, info.resizeMode);
        done.putExtra(EXTRA_MIN_RESIZE_WIDTH_DP, info.minResizeWidth);
        done.putExtra(EXTRA_MIN_RESIZE_HEIGHT_DP, info.minResizeHeight);
        if(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            done.putExtra(EXTRA_TARGET_CELL_WIDTH, info.targetCellWidth);
            done.putExtra(EXTRA_TARGET_CELL_HEIGHT, info.targetCellHeight);
            done.putExtra(EXTRA_MAX_RESIZE_WIDTH_DP, info.maxResizeWidth);
            done.putExtra(EXTRA_MAX_RESIZE_HEIGHT_DP, info.maxResizeHeight);
        }

        U.sendBroadcast(this, done);
        U.sendBroadcast(this, ACTION_DESKTOP_PICKER_CLOSED);

        pendingWidgetId = -1;
        finish();
    }

    private void finishWithCancel() {
        U.sendBroadcast(this, ACTION_TEMP_SHOW_TASKBAR);
        U.sendBroadcast(this, ACTION_DESKTOP_PICKER_CLOSED);
        pendingWidgetId = -1;
        finish();
    }

    @Override
    public void onBackPressed() {
        finishWithCancel();
    }
}
