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

package com.farmerbb.taskbar.ui;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Process;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.helper.DashboardHelper;
import com.farmerbb.taskbar.util.AppEntry;
import com.farmerbb.taskbar.util.DesktopGeometry;
import com.farmerbb.taskbar.util.DesktopGrid;
import com.farmerbb.taskbar.util.DisplayInfo;
import com.farmerbb.taskbar.util.TaskbarPosition;
import com.farmerbb.taskbar.util.U;
import com.farmerbb.taskbar.widget.DesktopPager;

import java.text.Collator;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.farmerbb.taskbar.util.Constants.*;

/**
 * Full screen overlay desktop: pages of app icons with labels, a live search field and a
 * configurable dock. Replaces the previous widget-cell dashboard; no app widget hosts are
 * involved, the window simply floats above the current app and below the taskbar.
 */
public class OverlayDesktopController extends UIController {

    private static final int DOCK_SLOTS = 5;
    private static final String DOCK_SEPARATOR = ";";

    private UIHost host;
    private FrameLayout root;
    private LinearLayout pages;
    private LinearLayout dock;
    private LinearLayout indicator;
    private DesktopPager pager;
    private EditText searchField;
    private TextView emptyView;
    private ViewParams params;

    private int columns;
    private int rows;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> visibleApps = new ArrayList<>();
    private final List<String> dockEntries = new ArrayList<>();
    private final Map<String, Drawable> iconCache = new HashMap<>();

    private boolean shown;
    private boolean attached;
    private boolean appsLoaded;
    private boolean packageReceiverRegistered;
    private View menuCard;

    private final BroadcastReceiver toggleReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            toggleDesktop();
        }
    };

    private final BroadcastReceiver hideReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            hideDesktop();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadApps(() -> {
                if(shown) applyFilter(searchField.getText().toString());
            });
        }
    };

    public OverlayDesktopController(Context context) {
        super(context);
    }

    @Override
    public void onCreateHost(UIHost host) {
        U.newHandler().postDelayed(() -> {
            if(U.getBooleanPrefWithDefault(context, PREF_DASHBOARD))
                init(context, host, () -> drawDesktop(host));
            else
                host.terminate();
        }, 250);
    }

    @SuppressLint("RtlHardcoded")
    private void drawDesktop(UIHost host) {
        this.host = host;
        SharedPreferences pref = U.getSharedPreferences(context);
        DisplayInfo display = U.getDisplayInfo(context);
        float density = context.getResources().getDisplayMetrics().density;

        columns = Math.max(3, Math.min(8, U.getIntPrefWithDefault(context, PREF_DASHBOARD_WIDTH)));
        rows = Math.max(2, Math.min(6, U.getIntPrefWithDefault(context, PREF_DASHBOARD_HEIGHT)));

        int taskbarThickness = Math.max(
                context.getResources().getDimensionPixelSize(R.dimen.tb_icon_size),
                Math.round(pref.getInt(PREF_TASKBAR_CUSTOM_HEIGHT, 60) * density)
        );
        String position = TaskbarPosition.getTaskbarPosition(context);
        DesktopGeometry geometry = DesktopGeometry.calculate(
                display.width,
                display.height,
                getStatusBarHeight(),
                position,
                taskbarThickness,
                position.startsWith("top"),
                position.endsWith("left")
        );

        params = new ViewParams(
                geometry.width,
                geometry.height,
                Gravity.TOP | Gravity.LEFT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                geometry.y
        );
        params.leftMargin = geometry.x;

        root = (FrameLayout) LayoutInflater.from(U.wrapContext(context))
                .inflate(R.layout.tb_overlay_desktop, null);
        root.setVisibility(View.GONE);
        root.setAlpha(0);

        pages = root.findViewById(R.id.desktop_pages);
        dock = root.findViewById(R.id.desktop_dock);
        indicator = root.findViewById(R.id.desktop_indicator);
        pager = root.findViewById(R.id.desktop_pager);
        searchField = root.findViewById(R.id.desktop_search);
        emptyView = root.findViewById(R.id.desktop_empty);

        TextView dateView = root.findViewById(R.id.desktop_date);
        if(dateView != null) {
            DateFormat format = DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault());
            dateView.setText(format.format(new Date()));
        }

        ImageButton closeButton = root.findViewById(R.id.desktop_close);
        if(closeButton != null) closeButton.setOnClickListener(v -> hideDesktop());

        root.setOnKeyListener((v, keyCode, event) -> {
            if(keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                hideDesktop();
                return true;
            }

            return false;
        });

        searchField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(s.toString());
            }
        });

        searchField.setOnKeyListener((v, keyCode, event) -> {
            if(keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                hideKeyboard();
                hideDesktop();
                return true;
            }

            return false;
        });

        pager.setOnPageChangedListener(this::updateIndicatorSelection);

        U.registerReceiver(context, toggleReceiver, ACTION_TOGGLE_DASHBOARD);
        U.registerReceiver(context, hideReceiver, ACTION_HIDE_DASHBOARD);

        registerPackageReceiver();

        // The window is only attached while the desktop is open, so a closed desktop can
        // never intercept touches or steal focus from the foreground app.
        loadApps(() -> {
            loadDock();
            applyFilter("");
        });
    }

    private void registerPackageReceiver() {
        if(packageReceiverRegistered) return;

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");

        context.registerReceiver(packageReceiver, filter);
        packageReceiverRegistered = true;
    }

    private int getStatusBarHeight() {
        int id = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? context.getResources().getDimensionPixelSize(id) : 0;
    }

    /**
     * Reads the launchable app list off the UI thread, then rebuilds the desktop pages.
     */
    private void loadApps(Runnable onLoaded) {
        LauncherApps launcherApps =
                (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        if(launcherApps == null) {
            onLoaded.run();
            return;
        }

        new Thread(() -> {
            List<AppEntry> result = new ArrayList<>();
            try {
                List<LauncherActivityInfo> activities =
                        launcherApps.getActivityList(null, Process.myUserHandle());
                for(LauncherActivityInfo info : activities) {
                    result.add(new AppEntry(
                            info.getComponentName().getPackageName(),
                            info.getComponentName().flattenToString(),
                            info.getLabel().toString(),
                            null,
                            false
                    ));
                }
            } catch (RuntimeException ignored) {}

            Collator collator = Collator.getInstance(Locale.getDefault());
            Collections.sort(result, (a, b) -> collator.compare(a.getLabel(), b.getLabel()));

            U.newHandler().post(() -> {
                allApps.clear();
                allApps.addAll(result);
                iconCache.clear();
                appsLoaded = true;
                onLoaded.run();
            });
        }).start();
    }

    private Drawable getIcon(AppEntry entry) {
        Drawable cached = iconCache.get(entry.getComponentName());
        if(cached != null) return cached;

        Drawable icon = null;
        ComponentName componentName = ComponentName.unflattenFromString(entry.getComponentName());

        if(componentName != null) {
            try {
                icon = context.getPackageManager().getActivityIcon(componentName);
            } catch (PackageManager.NameNotFoundException ignored) {}
        }

        if(icon == null) icon = entry.getIcon(context);

        iconCache.put(entry.getComponentName(), icon);
        return icon;
    }

    private void applyFilter(String query) {
        if(pages == null) return;

        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        visibleApps.clear();

        for(AppEntry entry : allApps) {
            if(normalized.isEmpty()
                    || entry.getLabel().toLowerCase(Locale.getDefault()).contains(normalized))
                visibleApps.add(entry);
        }

        rebuildPages();
    }

    private void rebuildPages() {
        if(pages == null) return;

        dismissMenu();
        pages.removeAllViews();

        DesktopGrid grid = new DesktopGrid(columns, rows, visibleApps.size());

        for(int page = 0; page < grid.getPageCount(); page++) {
            GridLayout pageView = new GridLayout(context);
            pageView.setColumnCount(grid.getColumns());
            pageView.setRowCount(grid.getRows());
            pageView.setUseDefaultMargins(false);
            pageView.setAlignmentMode(GridLayout.ALIGN_BOUNDS);

            for(int row = 0; row < grid.getRows(); row++) {
                for(int column = 0; column < grid.getColumns(); column++) {
                    int index = grid.indexAt(page, row, column);

                    View child = index == -1
                            ? new View(context)
                            : createAppView(visibleApps.get(index));

                    GridLayout.LayoutParams layoutParams = new GridLayout.LayoutParams(
                            GridLayout.spec(row, 1, 1f),
                            GridLayout.spec(column, 1, 1f)
                    );
                    layoutParams.width = 0;
                    layoutParams.height = 0;

                    pageView.addView(child, layoutParams);
                }
            }

            pages.addView(pageView, new LinearLayout.LayoutParams(
                    pager.getWidth() > 0 ? pager.getWidth() : ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        pager.setPageCount(grid.getPageCount());
        pager.goToPage(0);
        applyPageWidth();
        buildIndicator(grid.getPageCount());

        boolean hasApps = !visibleApps.isEmpty();
        pager.setVisibility(hasApps ? View.VISIBLE : View.GONE);
        emptyView.setVisibility(hasApps ? View.GONE : View.VISIBLE);
    }

    private void applyPageWidth() {
        if(pager == null) return;

        int width = pager.getWidth();
        if(width <= 0) {
            pager.post(() -> {
                if(pager != null && pager.getWidth() > 0) {
                    pager.applyPageWidth(pager.getWidth());
                    pager.goToPage(pager.getCurrentPage());
                }
            });
            return;
        }

        pager.applyPageWidth(width);
    }

    private View createAppView(final AppEntry entry) {
        View view = LayoutInflater.from(context).inflate(R.layout.tb_desktop_app_item, null);

        ImageView icon = view.findViewById(R.id.desktop_app_icon);
        icon.setImageDrawable(getIcon(entry));

        TextView label = view.findViewById(R.id.desktop_app_label);
        label.setText(entry.getLabel());

        view.setOnClickListener(v -> launchApp(entry, v));
        view.setOnLongClickListener(v -> {
            showAppMenu(v, entry);
            return true;
        });

        return view;
    }

    private void launchApp(AppEntry entry, View source) {
        hideDesktop();
        U.launchApp(context, entry, null, false, false, source);
    }

    private void buildIndicator(int pageCount) {
        indicator.removeAllViews();
        if(pageCount <= 1) return;

        int size = Math.round(7 * context.getResources().getDisplayMetrics().density);
        int margin = Math.round(4 * context.getResources().getDisplayMetrics().density);

        for(int i = 0; i < pageCount; i++) {
            View dot = new View(context);
            dot.setBackgroundResource(R.drawable.tb_desktop_dot);

            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(size, size);
            layoutParams.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(layoutParams);

            final int page = i;
            dot.setOnClickListener(v -> pager.goToPage(page));

            indicator.addView(dot);
        }

        updateIndicatorSelection(pager.getCurrentPage());
    }

    private void updateIndicatorSelection(int currentPage) {
        if(indicator == null) return;

        for(int i = 0; i < indicator.getChildCount(); i++) {
            View dot = indicator.getChildAt(i);
            dot.setAlpha(i == currentPage ? 1f : 0.32f);
            dot.setScaleX(i == currentPage ? 1.25f : 1f);
            dot.setScaleY(i == currentPage ? 1.25f : 1f);
        }
    }

    private void loadDock() {
        dockEntries.clear();

        SharedPreferences pref = U.getSharedPreferences(context);
        String stored = pref.getString(PREF_DESKTOP_DOCK_APPS, "");
        if(stored != null && !stored.isEmpty()) {
            for(String component : stored.split(DOCK_SEPARATOR)) {
                if(!component.isEmpty() && findApp(component) != null)
                    dockEntries.add(component);
            }
        }

        if(dockEntries.isEmpty()) {
            for(int i = 0; i < Math.min(DOCK_SLOTS, allApps.size()); i++)
                dockEntries.add(allApps.get(i).getComponentName());
        }

        buildDockViews();
    }

    private AppEntry findApp(String componentName) {
        for(AppEntry entry : allApps) {
            if(entry.getComponentName().equals(componentName)) return entry;
        }

        return null;
    }

    private void buildDockViews() {
        dock.removeAllViews();
        dock.setVisibility(dockEntries.isEmpty() ? View.GONE : View.VISIBLE);

        int iconSize = Math.round(44 * context.getResources().getDisplayMetrics().density);
        int padding = Math.round(6 * context.getResources().getDisplayMetrics().density);

        for(String componentName : dockEntries) {
            AppEntry entry = findApp(componentName);
            if(entry == null) continue;

            ImageView icon = new ImageView(context);
            icon.setImageDrawable(getIcon(entry));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setPadding(padding, padding, padding, padding);
            icon.setContentDescription(entry.getLabel());
            icon.setOnClickListener(v -> launchApp(entry, v));
            icon.setOnLongClickListener(v -> {
                removeFromDock(entry);
                return true;
            });

            LinearLayout.LayoutParams layoutParams =
                    new LinearLayout.LayoutParams(iconSize + padding * 2, iconSize + padding * 2);
            dock.addView(icon, layoutParams);
        }
    }

    private void persistDock() {
        StringBuilder builder = new StringBuilder();
        for(String component : dockEntries) {
            if(builder.length() > 0) builder.append(DOCK_SEPARATOR);
            builder.append(component);
        }

        U.getSharedPreferences(context).edit()
                .putString(PREF_DESKTOP_DOCK_APPS, builder.toString())
                .apply();
    }

    private void addToDock(AppEntry entry) {
        if(dockEntries.contains(entry.getComponentName())) return;

        if(dockEntries.size() >= DOCK_SLOTS) {
            U.showToast(context, R.string.tb_desktop_dock_full);
            return;
        }

        dockEntries.add(entry.getComponentName());
        persistDock();
        buildDockViews();
    }

    private void removeFromDock(AppEntry entry) {
        dockEntries.remove(entry.getComponentName());
        persistDock();
        buildDockViews();
    }

    private boolean isInDock(AppEntry entry) {
        return dockEntries.contains(entry.getComponentName());
    }

    private void showAppMenu(View anchor, final AppEntry entry) {
        dismissMenu();

        final FrameLayout layer = new FrameLayout(context);
        layer.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        layer.setOnClickListener(v -> dismissMenu());

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getResources().getColor(R.color.tb_start_menu_background_dark));
        background.setCornerRadius(18 * context.getResources().getDisplayMetrics().density);
        card.setBackground(background);

        int padding = Math.round(8 * context.getResources().getDisplayMetrics().density);
        card.setPadding(padding, padding, padding, padding);

        card.addView(createMenuItem(
                isInDock(entry) ? R.string.tb_desktop_remove_dock : R.string.tb_desktop_add_dock,
                v -> {
                    if(isInDock(entry)) removeFromDock(entry);
                    else addToDock(entry);
                    dismissMenu();
                }
        ));

        card.addView(createMenuItem(R.string.tb_desktop_app_info, v -> {
            dismissMenu();
            hideDesktop();
            openAppInfo(entry);
        }));

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                Math.round(220 * context.getResources().getDisplayMetrics().density),
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.gravity = Gravity.CENTER;

        layer.addView(card, cardParams);
        root.addView(layer);
        menuCard = layer;
    }

    private View createMenuItem(int titleRes, View.OnClickListener listener) {
        TextView item = new TextView(context);
        item.setText(titleRes);
        item.setTextColor(context.getResources().getColor(R.color.tb_desktop_text));
        item.setTextSize(15);
        int horizontal = Math.round(16 * context.getResources().getDisplayMetrics().density);
        int vertical = Math.round(14 * context.getResources().getDisplayMetrics().density);
        item.setPadding(horizontal, vertical, horizontal, vertical);
        item.setOnClickListener(listener);
        return item;
    }

    private void dismissMenu() {
        if(menuCard != null) {
            if(menuCard.getParent() == root) root.removeView(menuCard);
            menuCard = null;
        }
    }

    private void openAppInfo(AppEntry entry) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + entry.getPackageName()));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException ignored) {}
    }

    private void toggleDesktop() {
        if(shown) hideDesktop();
        else showDesktop();
    }

    private void showDesktop() {
        if(root == null || shown) return;

        shown = true;
        root.setVisibility(View.VISIBLE);
        root.setAlpha(0f);

        if(!attached && host != null) {
            try {
                host.addView(root, params);
                attached = true;
            } catch (RuntimeException ignored) {}
        }

        root.requestFocus();

        // Rebuild from preferences so grid changes made in settings apply immediately.
        columns = Math.max(3, Math.min(8, U.getIntPrefWithDefault(context, PREF_DASHBOARD_WIDTH)));
        rows = Math.max(2, Math.min(6, U.getIntPrefWithDefault(context, PREF_DASHBOARD_HEIGHT)));
        loadDock();
        applyFilter("");

        root.animate()
                .alpha(1f)
                .setDuration(context.getResources().getInteger(android.R.integer.config_shortAnimTime))
                .setListener(null);

        DashboardHelper.getInstance().setDashboardOpen(true);
        U.sendBroadcast(context, ACTION_DASHBOARD_APPEARING);
        U.sendBroadcast(context, ACTION_HIDE_START_MENU);

        SharedPreferences pref = U.getSharedPreferences(context);
        if(!pref.getBoolean(PREF_DASHBOARD_TUTORIAL_SHOWN, false)) {
            U.showToastLong(context, R.string.tb_desktop_tutorial);
            pref.edit().putBoolean(PREF_DASHBOARD_TUTORIAL_SHOWN, true).apply();
        }
    }

    private void hideDesktop() {
        if(root == null || !shown) return;

        shown = false;
        dismissMenu();
        hideKeyboard();

        if(searchField != null) searchField.setText("");

        root.animate()
                .alpha(0f)
                .setDuration(context.getResources().getInteger(android.R.integer.config_shortAnimTime))
                .setListener(new android.animation.AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        if(shown || root == null) return;

                        root.setVisibility(View.GONE);

                        if(attached && host != null) {
                            try {
                                host.removeView(root);
                            } catch (IllegalArgumentException ignored) {}

                            attached = false;
                        }
                    }
                });

        DashboardHelper.getInstance().setDashboardOpen(false);
        U.sendBroadcast(context, ACTION_DASHBOARD_DISAPPEARING);
    }

    private void hideKeyboard() {
        if(searchField == null) return;

        InputMethodManager imm =
                (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if(imm != null) imm.hideSoftInputFromWindow(searchField.getWindowToken(), 0);
        searchField.clearFocus();
        if(root != null) root.requestFocus();
    }

    @Override
    public void onRecreateHost(UIHost host) {
        if(root != null) {
            if(attached) {
                try {
                    host.removeView(root);
                } catch (IllegalArgumentException ignored) {}
            }

            root = null;
            attached = false;

            if(U.canDrawOverlays(context))
                drawDesktop(host);
            else {
                U.getSharedPreferences(context).edit().putBoolean(PREF_TASKBAR_ACTIVE, false).apply();
                host.terminate();
            }
        }
    }

    @Override
    public void onDestroyHost(UIHost host) {
        dismissMenu();

        if(root != null && attached) {
            try {
                host.removeView(root);
            } catch (IllegalArgumentException ignored) {}
        }

        root = null;
        attached = false;
        shown = false;

        U.unregisterReceiver(context, toggleReceiver);
        U.unregisterReceiver(context, hideReceiver);

        if(packageReceiverRegistered) {
            try {
                context.unregisterReceiver(packageReceiver);
            } catch (IllegalArgumentException ignored) {}

            packageReceiverRegistered = false;
        }

        DashboardHelper.getInstance().setDashboardOpen(false);
        U.sendBroadcast(context, ACTION_DASHBOARD_DISAPPEARING);

        if(appsLoaded) iconCache.clear();
    }
}
