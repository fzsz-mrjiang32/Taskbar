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

package com.farmerbb.taskbar.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;

import androidx.annotation.VisibleForTesting;
import androidx.core.graphics.ColorUtils;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.PointerIcon;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.activity.DashboardActivity;
import com.farmerbb.taskbar.helper.LauncherHelper;
import com.farmerbb.taskbar.util.TaskbarPosition;
import com.farmerbb.taskbar.helper.DashboardHelper;
import com.farmerbb.taskbar.widget.DashboardCell;
import com.farmerbb.taskbar.helper.FreeformHackHelper;
import com.farmerbb.taskbar.util.U;

import java.util.List;

import static com.farmerbb.taskbar.util.Constants.*;

public class DashboardController extends UIController {
    private AppWidgetManager appWidgetManager;
    private AppWidgetHost appWidgetHost;

    private LinearLayout layout;
    private GridLayout grid;

    private final SparseArray<DashboardCell> cells = new SparseArray<>();
    private final SparseArray<AppWidgetHostView> widgets = new SparseArray<>();
    private final SparseArray<AppWidgetHostView> floatingWidgets = new SparseArray<>();

    private final int APPWIDGET_HOST_ID = 123;

    private int columns;
    private int rows;
    private int maxSize;
    private int previouslySelectedCell = -1;

    private final View.OnClickListener ocl = view -> toggleDashboard();

    private final View.OnClickListener cellOcl = view -> cellClick(view, true);

    private final View.OnHoverListener cellOhl = (v, event) -> {
        cellClick(v, false);

        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            v.setPointerIcon(PointerIcon.getSystemIcon(context, PointerIcon.TYPE_DEFAULT));

        return false;
    };

    private final View.OnLongClickListener olcl = v -> {
        cellLongClick(v);
        return true;
    };

    private final View.OnGenericMotionListener ogml = (view, motionEvent) -> {
        if(motionEvent.getAction() == MotionEvent.ACTION_BUTTON_PRESS
                && motionEvent.getButtonState() == MotionEvent.BUTTON_SECONDARY)
            cellLongClick(view);

        return false;
    };

    private final DashboardCell.OnInterceptedLongPressListener listener = this::cellLongClick;

    private final BroadcastReceiver toggleReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            toggleDashboard();
        }
    };

    private final BroadcastReceiver addWidgetReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            fadeIn();
            addWidget(intent);
        }
    };

    private final BroadcastReceiver removeWidgetReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            fadeIn();

            if(intent.hasExtra(EXTRA_CELL_ID)) {
                int cellId = intent.getExtras().getInt(EXTRA_CELL_ID, -1);

                removeWidget(cellId, false);
            }
        }
    };

    private final BroadcastReceiver hideReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            hideDashboard();
        }
    };

    public DashboardController(Context context) {
        super(context);
    }

    @TargetApi(Build.VERSION_CODES.M)
    @Override
    public void onCreateHost(UIHost host) {
        U.newHandler().postDelayed(() -> {
            if(U.getBooleanPrefWithDefault(context, PREF_DASHBOARD))
                init(context, host, () -> drawDashboard(host));
            else
                host.terminate();
        }, 250);
    }

    @SuppressLint("RtlHardcoded")
    private void drawDashboard(UIHost host) {
        cells.clear();
        widgets.clear();
        floatingWidgets.clear();

        final ViewParams params = new ViewParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                -1,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
                getBottomMargin(context)
        );

        // Initialize views
        layout = new LinearLayout(context);
        layout.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        layout.setVisibility(View.GONE);
        layout.setAlpha(0);

        SharedPreferences pref = U.getSharedPreferences(context);
        int width = U.getIntPrefWithDefault(context, PREF_DASHBOARD_WIDTH);
        int height = U.getIntPrefWithDefault(context, PREF_DASHBOARD_HEIGHT);

        int orientation = U.getDisplayOrientation(context);
        boolean isPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE;

        if(isPortrait) {
            columns = height;
            rows = width;
        }

        if(isLandscape) {
            columns = width;
            rows = height;
        }

        maxSize = columns * rows;

        int backgroundTint = U.getBackgroundTint(context);
        int accentColor = U.getAccentColor(context);
        int accentColorAlt = accentColor;
        accentColorAlt = ColorUtils.setAlphaComponent(accentColorAlt, Color.alpha(accentColorAlt) / 3);

        appWidgetManager = AppWidgetManager.getInstance(context);
        appWidgetHost = new AppWidgetHost(context, APPWIDGET_HOST_ID);
        appWidgetHost.startListening();

        grid = new GridLayout(context);
        grid.setColumnCount(columns);
        grid.setRowCount(rows);
        grid.setUseDefaultMargins(false);
        layout.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        boolean[][] occupied = new boolean[rows][columns];
        for(int cellId = 0; cellId < maxSize; cellId++) {
            int row = cellId / columns;
            int column = cellId % columns;
            if(occupied[row][column]) {
                cells.put(cellId, null);
                continue;
            }

            int appWidgetId = pref.getInt(PREF_DASHBOARD_WIDGET_PREFIX + cellId, -1);
            int spanX = appWidgetId == -1 ? 1 : pref.getInt(generateSpanXPrefKey(cellId), 1);
            int spanY = appWidgetId == -1 ? 1 : pref.getInt(generateSpanYPrefKey(cellId), 1);
            if(!isValidSpan(row, column, spanX, spanY, occupied)) {
                spanX = 1;
                spanY = 1;
            }

            DashboardCell cellLayout = (DashboardCell) View.inflate(context, R.layout.tb_dashboard, null);
            GridLayout.LayoutParams cellParams = new GridLayout.LayoutParams(
                    GridLayout.spec(row, spanY, 1f),
                    GridLayout.spec(column, spanX, 1f)
            );
            cellParams.width = 0;
            cellParams.height = 0;
            int cellMargin = Math.round(4 * context.getResources().getDisplayMetrics().density);
            cellParams.setMargins(cellMargin, cellMargin, cellMargin, cellMargin);
            cellLayout.setLayoutParams(cellParams);
            android.graphics.drawable.GradientDrawable cellBackground =
                    new android.graphics.drawable.GradientDrawable();
            cellBackground.setColor(backgroundTint);
            cellBackground.setCornerRadius(16 * context.getResources().getDisplayMetrics().density);
            cellLayout.setBackground(cellBackground);
            cellLayout.setOnClickListener(cellOcl);
            cellLayout.setOnHoverListener(cellOhl);
            cellLayout.setFocusable(false);

            TextView empty = cellLayout.findViewById(R.id.empty);
            empty.setBackgroundColor(accentColorAlt);
            empty.setTextColor(accentColor);

            Bundle bundle = new Bundle();
            bundle.putInt(EXTRA_CELL_ID, cellId);
            bundle.putInt("spanX", spanX);
            bundle.putInt("spanY", spanY);
            cellLayout.setTag(bundle);
            cells.put(cellId, cellLayout);
            grid.addView(cellLayout, cellParams);

            for(int spanRow = row; spanRow < row + spanY; spanRow++)
                for(int spanColumn = column; spanColumn < column + spanX; spanColumn++)
                    occupied[spanRow][spanColumn] = true;
        }

        for(int i = 0; i < maxSize; i++) {
            int appWidgetId = pref.getInt(PREF_DASHBOARD_WIDGET_PREFIX + i, -1);
            if(appWidgetId != -1) {
                if(cells.get(i) == null) continue;
                if(appWidgetManager.getAppWidgetInfo(appWidgetId) != null) {
                    addWidget(appWidgetId, i, false);
                } else {
                    pref.edit().remove(PREF_DASHBOARD_WIDGET_PREFIX + i)
                            .putBoolean(generateProviderPlaceholderPrefKey(i), true)
                            .apply();
                    addPlaceholder(i);
                }
            } else if(pref.getString(generateShortcutPrefKey(i), null) != null) {
                if(cells.get(i) != null)
                    addShortcut(i, pref.getString(generateShortcutPrefKey(i), null), false);
            } else if(pref.getBoolean(generateProviderPlaceholderPrefKey(i), false)) {
                if(cells.get(i) != null)
                    addPlaceholder(i);
            }
        }

        boolean hasFloatingWidget = false;
        for(int i = 0; i < maxSize; i++) {
            if(pref.getBoolean(generateFloatingPrefKey(i), false)
                    && pref.getInt(PREF_DASHBOARD_WIDGET_PREFIX + i, -1) != -1) {
                hasFloatingWidget = true;
                break;
            }
        }
        if(!hasFloatingWidget) {
            try {
                appWidgetHost.stopListening();
            } catch (Exception ignored) {}
        }

        U.registerReceiver(context, toggleReceiver, ACTION_TOGGLE_DASHBOARD);
        U.registerReceiver(context, addWidgetReceiver, ACTION_ADD_WIDGET_COMPLETED);
        U.registerReceiver(context, removeWidgetReceiver, ACTION_REMOVE_WIDGET_COMPLETED);
        U.registerReceiver(context, hideReceiver, ACTION_HIDE_DASHBOARD);

        host.addView(layout, params);

        U.newHandler().postDelayed(() -> {
            updatePaddingSize(context, layout, TaskbarPosition.getTaskbarPosition(context));

            // Workaround for bottom margin not being set correctly on Android 11
            if(U.getCurrentApiVersion() > 29.0) {
                layout.setPadding(
                        layout.getPaddingLeft(),
                        layout.getPaddingTop(),
                        layout.getPaddingRight(),
                        layout.getPaddingBottom() + getBottomMargin(context)
                );
            }
        }, 100);
    }

    @VisibleForTesting
    void updatePaddingSize(Context context, LinearLayout layout, String position) {
        int paddingSize = context.getResources().getDimensionPixelSize(R.dimen.tb_icon_size);

        switch(position) {
            case POSITION_TOP_VERTICAL_LEFT:
            case POSITION_BOTTOM_VERTICAL_LEFT:
                layout.setPadding(paddingSize, 0, 0, 0);
                break;
            case POSITION_TOP_LEFT:
            case POSITION_TOP_RIGHT:
                layout.setPadding(0, paddingSize, 0, 0);
                break;
            case POSITION_TOP_VERTICAL_RIGHT:
            case POSITION_BOTTOM_VERTICAL_RIGHT:
                layout.setPadding(0, 0, paddingSize, 0);
                break;
            case POSITION_BOTTOM_LEFT:
            case POSITION_BOTTOM_RIGHT:
                layout.setPadding(0, 0, 0, paddingSize);
                break;
        }
    }

    private void toggleDashboard() {
        if(layout.getVisibility() == View.GONE)
            showDashboard();
        else
            hideDashboard();
    }

    @TargetApi(Build.VERSION_CODES.N)
    private void showDashboard() {
        if(layout.getVisibility() == View.GONE) {
            layout.setOnClickListener(ocl);
            fadeIn();

            U.sendBroadcast(context, ACTION_DASHBOARD_APPEARING);
            U.sendBroadcast(context, ACTION_HIDE_START_MENU);

            boolean inFreeformMode = FreeformHackHelper.getInstance().isInFreeformWorkspace();

            Intent intent = U.getThemedIntent(context, DashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);

            if(inFreeformMode) {
                if(U.hasBrokenSetLaunchBoundsApi()) {
                    intent.putExtra(EXTRA_CONTEXT_MENU_FIX, true);
                }

                U.startActivityMaximized(context, intent);
            } else {
                context.startActivity(intent);
            }

            for(int i = 0; i < maxSize; i++) {
                final DashboardCell cellLayout = cells.get(i);
                final AppWidgetHostView hostView = widgets.get(i);

                if(hostView != null && cellLayout != null && floatingWidgets.get(i) == null) {
                    try {
                        context.getPackageManager().getApplicationInfo(hostView.getAppWidgetInfo().provider.getPackageName(), 0);
                        hostView.post(() -> {
                            ViewGroup.LayoutParams params = hostView.getLayoutParams();
                            params.width = cellLayout.getWidth();
                            params.height = cellLayout.getHeight();
                            hostView.setLayoutParams(params);
                            hostView.updateAppWidgetSize(null, cellLayout.getWidth(), cellLayout.getHeight(), cellLayout.getWidth(), cellLayout.getHeight());
                        });
                    } catch (PackageManager.NameNotFoundException e) {
                        removeWidget(i, false);
                    } catch (NullPointerException e) {
                        removeWidget(i, true);
                    }
                }
            }

            showDashboardTutorialToast(context);
        }
    }

    @VisibleForTesting
    void showDashboardTutorialToast(Context context) {
        final SharedPreferences pref = U.getSharedPreferences(context);
        if(!pref.getBoolean(PREF_DASHBOARD_TUTORIAL_SHOWN, false)) {
            U.showToastLong(context, R.string.tb_dashboard_tutorial);
            pref.edit().putBoolean(PREF_DASHBOARD_TUTORIAL_SHOWN, true).apply();
        }
    }

    private void hideDashboard() {
        if(layout.getVisibility() == View.VISIBLE) {
            layout.setOnClickListener(null);
            fadeOut(true);

            for(int i = 0; i < maxSize; i++) {
                FrameLayout frameLayout = cells.get(i);
                if(frameLayout != null)
                    frameLayout.findViewById(R.id.empty).setVisibility(View.GONE);
            }

            previouslySelectedCell = -1;
        }
    }

    private void fadeIn() {
        appWidgetHost.startListening();

        DashboardHelper.getInstance().setDashboardOpen(true);

        layout.setVisibility(View.VISIBLE);
        layout.animate()
                .alpha(1)
                .setDuration(context.getResources().getInteger(android.R.integer.config_shortAnimTime))
                .setListener(null);
    }

    private void fadeOut(final boolean sendIntent) {
        if(floatingWidgets.size() == 0) {
            try {
                appWidgetHost.stopListening();
            } catch (Exception ignored) {}
        }

        DashboardHelper.getInstance().setDashboardOpen(false);

        layout.animate()
                .alpha(0)
                .setDuration(context.getResources().getInteger(android.R.integer.config_shortAnimTime))
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        layout.setVisibility(View.GONE);
                        if(sendIntent) {
                            U.sendBroadcast(context, ACTION_DASHBOARD_DISAPPEARING);
                        }
                    }
                });
    }

    @TargetApi(Build.VERSION_CODES.M)
    @Override
    public void onRecreateHost(UIHost host) {
        if(layout != null) {
            removeFloatingWidgets();
            try {
                host.removeView(layout);
            } catch (IllegalArgumentException ignored) {}

            SharedPreferences pref = U.getSharedPreferences(context);
            if(U.canDrawOverlays(context))
                drawDashboard(host);
            else {
                pref.edit().putBoolean(PREF_TASKBAR_ACTIVE, false).apply();

                host.terminate();
            }
        }
    }

    @Override
    public void onDestroyHost(UIHost host) {
        removeFloatingWidgets();
        if(layout != null) {
            try {
                host.removeView(layout);
            } catch (IllegalArgumentException ignored) {}
        }

        U.unregisterReceiver(context, toggleReceiver);
        U.unregisterReceiver(context, addWidgetReceiver);
        U.unregisterReceiver(context, removeWidgetReceiver);
        U.unregisterReceiver(context, hideReceiver);

        SharedPreferences pref = U.getSharedPreferences(context);
        if(shouldSendDisappearingBroadcast(context, pref)) {
            U.sendBroadcast(context, ACTION_DASHBOARD_DISAPPEARING);
        }

        pref.edit().remove(PREF_DONT_STOP_DASHBOARD).apply();
    }

    @VisibleForTesting
    boolean shouldSendDisappearingBroadcast(Context context, SharedPreferences pref) {
        return !LauncherHelper.getInstance().isOnSecondaryHomeScreen(context)
                || !pref.getBoolean(PREF_DONT_STOP_DASHBOARD, false);
    }

    private void cellClick(View view, boolean isActualClick) {
        Bundle bundle = (Bundle) view.getTag();
        int cellId = bundle.getInt(EXTRA_CELL_ID);
        int appWidgetId = bundle.getInt(EXTRA_APPWIDGET_ID, -1);
        String componentName = bundle.getString(EXTRA_COMPONENT_NAME);

        int currentlySelectedCell = appWidgetId == -1 && componentName == null ? cellId : -1;

        SharedPreferences pref = U.getSharedPreferences(context);
        boolean shouldShowPlaceholder =
                pref.getBoolean(generateProviderPlaceholderPrefKey(cellId), false);
        if(isActualClick && ((currentlySelectedCell != -1 && currentlySelectedCell == previouslySelectedCell) || shouldShowPlaceholder)) {
            fadeOut(false);

            FrameLayout frameLayout = cells.get(currentlySelectedCell);
            frameLayout.findViewById(R.id.empty).setVisibility(View.GONE);

            Intent intent = new Intent(ACTION_ADD_WIDGET_REQUESTED);
            intent.putExtra(EXTRA_APPWIDGET_ID, APPWIDGET_HOST_ID);
            intent.putExtra(EXTRA_CELL_ID, cellId);
            U.sendBroadcast(context, intent);

            if(shouldShowPlaceholder) {
                showPlaceholderToast(context, appWidgetManager, cellId, pref);
            }

            previouslySelectedCell = -1;
        } else {
            for(int i = 0; i < maxSize; i++) {
                FrameLayout frameLayout = cells.get(i);
                if(frameLayout != null)
                    frameLayout.findViewById(R.id.empty).setVisibility(i == currentlySelectedCell && !shouldShowPlaceholder ? View.VISIBLE : View.GONE);
            }

            previouslySelectedCell = currentlySelectedCell;
        }
    }

    @VisibleForTesting
    String generateProviderPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + PREF_DASHBOARD_WIDGET_PROVIDER_SUFFIX;
    }

    @VisibleForTesting
    String generateProviderPlaceholderPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + PREF_DASHBOARD_WIDGET_PLACEHOLDER_SUFFIX;
    }

    private String generateShortcutPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + PREF_DASHBOARD_WIDGET_SHORTCUT_SUFFIX;
    }

    private String generateSpanXPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_span_x";
    }

    private String generateSpanYPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_span_y";
    }

    private String generateFloatingPrefKey(int cellId) {
        return PREF_DASHBOARD_WIDGET_PREFIX + cellId + "_floating";
    }

    private void attachFloatingWidget(int cellId) {
        AppWidgetHostView hostView = widgets.get(cellId);
        if(hostView == null || floatingWidgets.get(cellId) != null) return;

        ViewParent parent = hostView.getParent();
        if(parent instanceof ViewGroup)
            ((ViewGroup) parent).removeView(hostView);

        Point displaySize = new Point();
        WindowManager windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        windowManager.getDefaultDisplay().getSize(displaySize);

        int row = cellId / columns;
        int column = cellId % columns;
        SharedPreferences pref = U.getSharedPreferences(context);
        Bundle cellTag = (Bundle) cells.get(cellId).getTag();
        int spanX = cellTag.getInt("spanX", 1);
        int spanY = cellTag.getInt("spanY", 1);
        int width = Math.max(1, displaySize.x * spanX / columns);
        int height = Math.max(1, displaySize.y * spanY / rows);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width,
                height,
                U.getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = column * displaySize.x / columns;
        params.y = row * displaySize.y / rows;

        windowManager.addView(hostView, params);
        floatingWidgets.put(cellId, hostView);
    }

    private void removeFloatingWidgets() {
        WindowManager windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        for(int i = 0; i < floatingWidgets.size(); i++) {
            AppWidgetHostView hostView = floatingWidgets.valueAt(i);
            try {
                windowManager.removeView(hostView);
            } catch(IllegalArgumentException ignored) {}
        }
        floatingWidgets.clear();
    }

    private boolean isValidSpan(int row, int column, int spanX, int spanY, boolean[][] occupied) {
        if(spanX < 1 || spanY < 1 || spanX > columns || spanY > rows
                || column + spanX > columns || row + spanY > rows)
            return false;

        for(int spanRow = row; spanRow < row + spanY; spanRow++)
            for(int spanColumn = column; spanColumn < column + spanX; spanColumn++)
                if(occupied[spanRow][spanColumn])
                    return false;

        return true;
    }

    @VisibleForTesting
    void showPlaceholderToast(Context context,
                              AppWidgetManager appWidgetManager,
                              int cellId,
                              SharedPreferences pref) {
        String providerName = pref.getString(generateProviderPrefKey(cellId), PREF_DEFAULT_NULL);
        if(providerName != null && !PREF_DEFAULT_NULL.equals(providerName)) {
            ComponentName componentName = ComponentName.unflattenFromString(providerName);

            List<AppWidgetProviderInfo> providerInfoList =
                    appWidgetManager.getInstalledProvidersForProfile(Process.myUserHandle());
            for (AppWidgetProviderInfo info : providerInfoList) {
                if(info.provider.equals(componentName)) {
                    String text =
                            context.getString(
                                    R.string.tb_widget_restore_toast,
                                    info.loadLabel(context.getPackageManager())
                            );
                    U.showToast(context, text, Toast.LENGTH_SHORT);
                    break;
                }
            }
        }
    }

    private void cellLongClick(View view) {
        fadeOut(false);

        Bundle bundle = (Bundle) view.getTag();
        int cellId = bundle.getInt(EXTRA_CELL_ID);

        Intent intent = new Intent(ACTION_REMOVE_WIDGET_REQUESTED);
        intent.putExtra(EXTRA_CELL_ID, cellId);
        U.sendBroadcast(context, intent);
    }

    @VisibleForTesting
    void addWidget(Intent intent) {
        if(intent.hasExtra(EXTRA_APPWIDGET_ID) && intent.hasExtra(EXTRA_CELL_ID)) {
            int appWidgetId = intent.getExtras().getInt(EXTRA_APPWIDGET_ID, -1);
            int cellId = intent.getExtras().getInt(EXTRA_CELL_ID, -1);

            if(intent.hasExtra(EXTRA_COMPONENT_NAME)) {
                addShortcut(cellId, intent.getStringExtra(EXTRA_COMPONENT_NAME), true);
            } else {
                addWidget(appWidgetId, cellId, true);
            }
        }
    }

    private void addWidget(int appWidgetId, int cellId, boolean shouldSave) {
        AppWidgetProviderInfo appWidgetInfo = appWidgetManager.getAppWidgetInfo(appWidgetId);
        if(appWidgetInfo == null || cells.get(cellId) == null) {
            appWidgetHost.deleteAppWidgetId(appWidgetId);
            return;
        }

        final DashboardCell cellLayout = cells.get(cellId);
        final AppWidgetHostView hostView = appWidgetHost.createView(context, appWidgetId, appWidgetInfo);
        hostView.setAppWidget(appWidgetId, appWidgetInfo);

        Bundle bundle = new Bundle();
        bundle.putInt(EXTRA_CELL_ID, cellId);
        hostView.setTag(bundle);

        cellLayout.findViewById(R.id.empty).setVisibility(View.GONE);
        cellLayout.findViewById(R.id.placeholder).setVisibility(View.GONE);
        cellLayout.setOnLongClickListener(olcl);
        cellLayout.setOnGenericMotionListener(ogml);
        cellLayout.setOnInterceptedLongPressListener(listener);

        LinearLayout linearLayout = cellLayout.findViewById(R.id.dashboard);
        linearLayout.addView(hostView);

        Bundle bundle2 = (Bundle) cellLayout.getTag();
        bundle2.putInt(EXTRA_APPWIDGET_ID, appWidgetId);
        cellLayout.setTag(bundle2);

        widgets.put(cellId, hostView);

        if(shouldSave) {
            saveWidgetInfo(context, appWidgetInfo, cellId, appWidgetId);
        }

        U.newHandler().post(() -> {
            if(U.getSharedPreferences(context).getBoolean(generateFloatingPrefKey(cellId), false)) {
                attachFloatingWidget(cellId);
                return;
            }
            ViewGroup.LayoutParams params = hostView.getLayoutParams();
            params.width = cellLayout.getWidth();
            params.height = cellLayout.getHeight();
            hostView.setLayoutParams(params);
            hostView.updateAppWidgetSize(null, cellLayout.getWidth(), cellLayout.getHeight(), cellLayout.getWidth(), cellLayout.getHeight());
        });
    }

    @VisibleForTesting
    void saveWidgetInfo(Context context,
                        AppWidgetProviderInfo appWidgetInfo,
                        int cellId,
                        int appWidgetId) {
        SharedPreferences pref = U.getSharedPreferences(context);
        SharedPreferences.Editor editor = pref.edit();
        editor.putInt(PREF_DASHBOARD_WIDGET_PREFIX + cellId, appWidgetId);
        editor.putString(
                generateProviderPrefKey(cellId),
                appWidgetInfo.provider.flattenToString()
        );
        editor.remove(generateProviderPlaceholderPrefKey(cellId));
        editor.remove(generateShortcutPrefKey(cellId));
        editor.apply();
    }

    private void addShortcut(int cellId, String flattenedComponent, boolean shouldSave) {
        DashboardCell cellLayout = cells.get(cellId);
        if(cellLayout == null || flattenedComponent == null) return;

        ComponentName componentName = ComponentName.unflattenFromString(flattenedComponent);
        if(componentName == null) return;

        LauncherApps launcherApps =
                (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        LauncherActivityInfo info = null;
        for(LauncherActivityInfo candidate :
                launcherApps.getActivityList(componentName.getPackageName(), Process.myUserHandle())) {
            if(candidate.getComponentName().equals(componentName)) {
                info = candidate;
                break;
            }
        }
        if(info == null) {
            U.getSharedPreferences(context).edit()
                    .remove(generateShortcutPrefKey(cellId))
                    .apply();
            return;
        }

        LinearLayout content = cellLayout.findViewById(R.id.dashboard);
        LinearLayout shortcut = new LinearLayout(context);
        shortcut.setGravity(Gravity.CENTER);
        shortcut.setOrientation(LinearLayout.VERTICAL);
        shortcut.setPadding(16, 16, 16, 16);

        ImageView icon = new ImageView(context);
        icon.setImageDrawable(info.getIcon(0));
        int iconSize = Math.round(64 * context.getResources().getDisplayMetrics().density);
        shortcut.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = new TextView(context);
        label.setText(info.getLabel());
        label.setGravity(Gravity.CENTER);
        shortcut.addView(label);
        content.addView(shortcut, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        Intent launchIntent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(componentName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        shortcut.setOnClickListener(v -> context.startActivity(launchIntent));
        cellLayout.setOnLongClickListener(olcl);
        cellLayout.setOnGenericMotionListener(ogml);
        cellLayout.setOnInterceptedLongPressListener(listener);

        Bundle tag = (Bundle) cellLayout.getTag();
        tag.putString(EXTRA_COMPONENT_NAME, flattenedComponent);
        cellLayout.setTag(tag);

        if(shouldSave) {
            U.getSharedPreferences(context).edit()
                    .putString(generateShortcutPrefKey(cellId), flattenedComponent)
                    .apply();
        }
    }

    private void removeWidget(int cellId, boolean tempRemove) {
        widgets.remove(cellId);
        AppWidgetHostView floatingWidget = floatingWidgets.get(cellId);
        if(floatingWidget != null) {
            try {
                ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE))
                        .removeView(floatingWidget);
            } catch(IllegalArgumentException ignored) {}
            floatingWidgets.remove(cellId);
        }

        DashboardCell cellLayout = cells.get(cellId);
        if(cellLayout == null) return;
        Bundle bundle = (Bundle) cellLayout.getTag();

        int appWidgetId = bundle.getInt(EXTRA_APPWIDGET_ID, -1);
        if(appWidgetId != -1)
            appWidgetHost.deleteAppWidgetId(appWidgetId);
        bundle.remove(EXTRA_APPWIDGET_ID);
        bundle.remove(EXTRA_COMPONENT_NAME);

        LinearLayout linearLayout = cellLayout.findViewById(R.id.dashboard);
        linearLayout.removeAllViews();

        cellLayout.setTag(bundle);
        cellLayout.setOnClickListener(cellOcl);
        cellLayout.setOnHoverListener(cellOhl);
        cellLayout.setOnLongClickListener(null);
        cellLayout.setOnGenericMotionListener(null);
        cellLayout.setOnInterceptedLongPressListener(null);

        SharedPreferences pref = U.getSharedPreferences(context);
        SharedPreferences.Editor editor = pref.edit();
        editor.remove(PREF_DASHBOARD_WIDGET_PREFIX + cellId);
        editor.remove(generateShortcutPrefKey(cellId));
        editor.remove(generateSpanXPrefKey(cellId));
        editor.remove(generateSpanYPrefKey(cellId));
        editor.remove(generateFloatingPrefKey(cellId));

        if(tempRemove) {
            editor.putBoolean(generateProviderPlaceholderPrefKey(cellId), true);
            addPlaceholder(cellId);
        } else {
            editor.remove(generateProviderPrefKey(cellId));
        }
        editor.apply();
    }

    private void addPlaceholder(int cellId) {
        FrameLayout placeholder = cells.get(cellId).findViewById(R.id.placeholder);
        SharedPreferences pref = U.getSharedPreferences(context);
        String providerName = pref.getString(generateProviderPrefKey(cellId), PREF_DEFAULT_NULL);

        if(providerName != null && !providerName.equals(PREF_DEFAULT_NULL)) {
            ImageView imageView = placeholder.findViewById(R.id.placeholder_image);
            ComponentName componentName = ComponentName.unflattenFromString(providerName);

            List<AppWidgetProviderInfo> providerInfoList = appWidgetManager.getInstalledProvidersForProfile(Process.myUserHandle());
            for(AppWidgetProviderInfo info : providerInfoList) {
                if(info.provider.equals(componentName)) {
                    Drawable drawable = info.loadPreviewImage(context, -1);
                    if(drawable == null) drawable = info.loadIcon(context, -1);

                    ColorMatrix matrix = new ColorMatrix();
                    matrix.setSaturation(0);

                    imageView.setImageDrawable(drawable);
                    imageView.setColorFilter(new ColorMatrixColorFilter(matrix));
                    break;
                }
            }
        }

        placeholder.setVisibility(View.VISIBLE);
    }
}
