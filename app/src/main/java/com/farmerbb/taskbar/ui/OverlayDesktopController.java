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
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.TextureView;
import android.view.ViewParent;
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
import com.farmerbb.taskbar.activity.DesktopWidgetActivity;
import com.farmerbb.taskbar.activity.MainActivity;
import com.farmerbb.taskbar.helper.DashboardHelper;
import com.farmerbb.taskbar.util.AppEntry;
import com.farmerbb.taskbar.util.DesktopBackground;
import com.farmerbb.taskbar.util.DesktopGeometry;
import com.farmerbb.taskbar.util.DesktopGrid;
import com.farmerbb.taskbar.util.DesktopItem;
import com.farmerbb.taskbar.util.WidgetAppearanceOverride;
import com.farmerbb.taskbar.util.DesktopWindowGeometry;
import com.farmerbb.taskbar.util.DesktopLayout;
import com.farmerbb.taskbar.util.DisplayInfo;
import com.farmerbb.taskbar.util.FloatingWidgetMetrics;
import com.farmerbb.taskbar.util.FloatingWidgetSnap;
import com.farmerbb.taskbar.util.WallpaperLoader;
import com.farmerbb.taskbar.util.ForegroundMonitor;
import com.farmerbb.taskbar.util.TaskbarPosition;
import com.farmerbb.taskbar.util.U;
import com.farmerbb.taskbar.util.WidgetSizeOption;
import com.farmerbb.taskbar.widget.DesktopPager;

import java.text.Collator;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.farmerbb.taskbar.util.Constants.*;

/**
 * 全屏叠加桌面：分页的应用抽屉 + 可固定的应用图标与小部件 + 可编辑的停靠栏。
 * 小部件支持固定到网格或作为独立悬浮窗，尺寸与原生桌面一致地按网格跨度缩放。
 * 窗口只在桌面打开时挂载，且始终停在任务栏上方，任务栏保持可点击。
 */
public class OverlayDesktopController extends UIController {

    private static final int DOCK_SLOTS = 5;
    private static final String DOCK_SEPARATOR = ";";

    /** 与 FloatingWidgetView 的 content padding 对应：窗口比 widget 内容四周各大 4dp。 */
    private static final int FLOATING_CONTENT_INSET_DP = 4;

    private UIHost host;
    private FrameLayout root;
    private LinearLayout pages;
    private LinearLayout dock;
    private LinearLayout indicator;
    private DesktopPager pager;
    private EditText searchField;
    private TextView emptyView;
    private View drawerButton;
    private View scrim;
    private ViewParams params;

    private int columns;
    private int rows;
    private boolean drawerMode;
    private boolean showingDrawer;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> visibleApps = new ArrayList<>();
    private final List<String> dockEntries = new ArrayList<>();
    private final Map<String, Drawable> iconCache = new HashMap<>();

    private DesktopLayout desktop = new DesktopLayout(6, 4);
    private AppWidgetManager widgetManager;
    private AppWidgetHost widgetHost;
    private final Map<Integer, AppWidgetHostView> widgetViews = new HashMap<>();
    private final Map<Integer, WindowManager.LayoutParams> floatingParams = new HashMap<>();
    private final Map<Integer, FloatingWidgetView> floatingViews = new HashMap<>();
    /** 缩放开始时记录的 [x, y, width, height]，用于按总位移换算，避免逐帧累积误差。 */
    private final Map<Integer, int[]> floatingResizeStarts = new HashMap<>();
    /** 拖动开始时记录的 [x, y]，同理。 */
    private final Map<Integer, int[]> floatingDragStarts = new HashMap<>();
    /** 上一次通知 provider 的尺寸（dp），用于跳过无意义的重复上报，避免 provider 反复重排。 */
    private final Map<Integer, int[]> lastReportedSize = new HashMap<>();
    /** rc4: 收起态把手的三个可配属性，由偏好下发到 FloatingWidgetView。 */
    private int floatingHandleColor = 0xE6FFFFFF;
    private int floatingHandleSizeDp = 14;
    private int floatingHandleExposeDp = 12;
    /** 前台应用哨兵：桌面显示期间有人切到别的应用就收起桌面。 */
    private ForegroundMonitor foregroundMonitor;

    private boolean shown;
    private boolean attached;
    private boolean appsLoaded;
    private boolean packageReceiverRegistered;
    private View menuCard;
    private FrameLayout windowChrome;
    private boolean windowAdjusting;
    private int[] defaultWindowRect = new int[] {0, 0, 0, 0};
    private ImageView wallpaperImage;
    private TextureView wallpaperVideo;
    private MediaPlayer wallpaperPlayer;
    private String wallpaperVideoUri;
    private String wallpaperImageUri;
    private Bitmap wallpaperBitmap;
    /** 长按菜单所在的独立窗口；桌面隐藏时也能弹出。 */
    private View menuWindowView;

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

    /** 设置页改了壁纸/颜色后，正在显示的桌面立即重绘，无需退出重进。 */
    private final BroadcastReceiver backgroundReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if(shown) applyBackground();
        }
    };

    /** rc5: 设置页改了时钟/日期偏好后，立即刷新桌面时钟/日期区。 */
    private final BroadcastReceiver clockReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if(shown) applyClockVisibility();
        }
    };

    /** rc5: 跨天时刷新桌面日期（系统广播，需 context.registerReceiver）。 */
    private final BroadcastReceiver dateChangedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if(shown) applyClockVisibility();
        }
    };
    private boolean dateChangedRegistered;

    /** rc6: 外观页改了控制球/把手偏好后立即重绘悬浮窗（无需重启 taskbar）。 */
    private final BroadcastReceiver floatingAppearanceReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshFloatingAppearance();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadApps(() -> {
                if(shown) rebuildPages();
            });
        }
    };

    private final BroadcastReceiver addWidgetReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int appWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID, -1);
            if(appWidgetId == -1) return;

            String provider = intent.getStringExtra(EXTRA_PROVIDER);
            String label = intent.getStringExtra(EXTRA_LABEL);
            int page = intent.getIntExtra(EXTRA_CELL_ID, 0);
            int row = intent.getIntExtra(EXTRA_ROW, 0);
            int column = intent.getIntExtra(EXTRA_COLUMN, 0);

            int availableWidth = pager.getWidth() > 0 ? pager.getWidth() : params.width;
            int availableHeight = pager.getHeight() > 0 ? pager.getHeight() : params.height;
            float density = context.getResources().getDisplayMetrics().density;
            int cellWidthDp = WidgetSizeOption.pxToDp(availableWidth / Math.max(1, columns), density);
            int cellHeightDp = WidgetSizeOption.pxToDp(availableHeight / Math.max(1, rows), density);
            int paddingDp = 4;
            int spacingDp = 4;

            WidgetSizeOption size = WidgetSizeOption.fromProviderInfo(
                    intent.getIntExtra(EXTRA_MIN_WIDTH_DP, 0),
                    intent.getIntExtra(EXTRA_MIN_HEIGHT_DP, 0),
                    intent.getIntExtra(EXTRA_TARGET_CELL_WIDTH, 0),
                    intent.getIntExtra(EXTRA_TARGET_CELL_HEIGHT, 0),
                    cellWidthDp, cellHeightDp, columns, rows, paddingDp, spacingDp);
            DesktopItem item = DesktopItem.widget(appWidgetId, provider, label,
                    page, row, column, size.spanX, size.spanY, false);

            // 记录 provider 声明的可调节轴：resizeMode=NONE 时保持预定义尺寸，不允许拖动调节
            int resizeMode = intent.getIntExtra(EXTRA_RESIZE_MODE, -1);
            item.resizable = WidgetSizeOption.canResize(resizeMode,
                    android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL)
                    || WidgetSizeOption.canResize(resizeMode,
                    android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL);

            DesktopItem placed = desktop.addAuto(item);
            if(placed == null) {
                widgetHost.deleteAppWidgetId(appWidgetId);
                return;
            }

            persistDesktop();
            showingDrawer = false;
            rebuildPages();
        }
    };

    private final BroadcastReceiver pickerClosedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            restoreDesktopAfterPicker();
            restoreTaskbarAfterPicker();
        }
    };

    private final BroadcastReceiver addToDesktopReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String component = intent.getStringExtra(EXTRA_COMPONENT_NAME);
            String label = intent.getStringExtra(EXTRA_LABEL);
            if(component == null) return;

            DesktopItem placed = desktop.addAuto(
                    DesktopItem.app(component, label, 0, 0, 0));
            if(placed == null) return;

            persistDesktop();
            showingDrawer = false;
            rebuildPages();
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
        // 用整块显示而不是窗口尺寸：应用处于自由窗口/分屏时，窗口 bounds 会让桌面
        // 只铺满那个小窗口，任务栏也随之错位
        DisplayInfo display = U.getScreenInfo(context);
        float density = context.getResources().getDisplayMetrics().density;

        columns = Math.max(3, Math.min(8, U.getIntPrefWithDefault(context, PREF_DASHBOARD_WIDTH)));
        rows = Math.max(2, Math.min(6, U.getIntPrefWithDefault(context, PREF_DASHBOARD_HEIGHT)));
        drawerMode = pref.getBoolean(PREF_DESKTOP_DRAWER_MODE, true);
        showingDrawer = !drawerMode;

        int taskbarThickness = Math.max(
                context.getResources().getDimensionPixelSize(R.dimen.tb_icon_size),
                Math.round(U.getIntPref(context, PREF_TASKBAR_CUSTOM_HEIGHT, 60) * density)
        );
        String position = TaskbarPosition.getTaskbarPosition(context);
        DesktopGeometry geometry = DesktopGeometry.calculate(
                display.width, display.height, getStatusBarHeight(), position,
                taskbarThickness, position.startsWith("top"), position.endsWith("left")
        );

        defaultWindowRect = new int[] {geometry.x, geometry.y, geometry.width, geometry.height};
        int[] rect = DesktopWindowGeometry.resolve(
                display.width, display.height,
                geometry.x, geometry.y, geometry.width, geometry.height,
                U.getIntPref(context, PREF_DESKTOP_WINDOW_WIDTH, 0),
                U.getIntPref(context, PREF_DESKTOP_WINDOW_HEIGHT, 0),
                U.getIntPref(context, PREF_DESKTOP_WINDOW_X, -1),
                U.getIntPref(context, PREF_DESKTOP_WINDOW_Y, -1),
                density);

        params = new ViewParams(
                rect[2], rect[3], Gravity.TOP | Gravity.LEFT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, rect[1]
        );
        params.leftMargin = rect[0];

        root = (FrameLayout) LayoutInflater.from(U.wrapContext(context))
                .inflate(R.layout.tb_overlay_desktop, null);
        root.setVisibility(View.GONE);
        root.setAlpha(0);

        scrim = root.findViewById(R.id.desktop_scrim);
        wallpaperImage = root.findViewById(R.id.desktop_wallpaper_image);
        wallpaperVideo = root.findViewById(R.id.desktop_wallpaper_video);
        setupWallpaperVideo();
        pages = root.findViewById(R.id.desktop_pages);
        dock = root.findViewById(R.id.desktop_dock);
        indicator = root.findViewById(R.id.desktop_indicator);
        pager = root.findViewById(R.id.desktop_pager);
        searchField = root.findViewById(R.id.desktop_search);
        emptyView = root.findViewById(R.id.desktop_empty);
        drawerButton = root.findViewById(R.id.desktop_drawer);

        applyBackground();
        setupWindowChrome(density);

        // rc5: 时钟/日期各自独立开关 + 日期格式可配，见 applyClockVisibility()
        applyClockVisibility();

        ImageButton closeButton = root.findViewById(R.id.desktop_close);
        if(closeButton != null) closeButton.setOnClickListener(v -> hideDesktop());

        ImageButton addWidgetButton = root.findViewById(R.id.desktop_add_widget);
        if(addWidgetButton != null) addWidgetButton.setOnClickListener(v -> openWidgetPicker());

        if(drawerButton != null) drawerButton.setOnClickListener(v -> {
            showingDrawer = true;
            rebuildPages();
        });

        root.setOnKeyListener((v, keyCode, event) -> {
            if(keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                // rc3: 调整大小模式下，返回键先退出调整模式，而不是直接关掉桌面。
                if(windowAdjusting) {
                    setWindowAdjusting(false);
                    return true;
                }
                if(drawerMode && showingDrawer) {
                    showingDrawer = false;
                    rebuildPages();
                } else hideDesktop();
                return true;
            }
            return false;
        });

        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if(showingDrawer) applyFilter(s.toString());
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

        widgetManager = AppWidgetManager.getInstance(context);
        widgetHost = new AppWidgetHost(U.wrapContext(context), DesktopWidgetActivity.HOST_ID);
        try {
            widgetHost.startListening();
        } catch (RuntimeException ignored) {}

        loadDesktopItems();

        // 服务重启 / 主机重建后把上次的悬浮组件重新挂回屏幕，
        // 它们不依赖桌面是否处于打开状态
        syncFloatingWidgets();

        U.registerReceiver(context, toggleReceiver, ACTION_TOGGLE_DASHBOARD);
        U.registerReceiver(context, hideReceiver, ACTION_HIDE_DASHBOARD);
        U.registerReceiver(context, backgroundReceiver, ACTION_REFRESH_DESKTOP_BACKGROUND);
        U.registerReceiver(context, clockReceiver, ACTION_REFRESH_DESKTOP_CLOCK);
        U.registerReceiver(context, floatingAppearanceReceiver, ACTION_REFRESH_FLOATING_APPEARANCE);
        registerDateChangedReceiver();
        U.registerReceiver(context, addWidgetReceiver, ACTION_ADD_WIDGET_COMPLETED);
        U.registerReceiver(context, pickerClosedReceiver, ACTION_DESKTOP_PICKER_CLOSED);
        U.registerReceiver(context, addToDesktopReceiver, ACTION_ADD_TO_DESKTOP);
        registerPackageReceiver();

        loadApps(() -> {
            loadDock();
            rebuildPages();
        });
    }

    // ---------------------------------------------------------------- 桌面窗口

    private static final int DIR_LEFT = 1;
    private static final int DIR_RIGHT = 2;
    private static final int DIR_TOP = 3;
    private static final int DIR_BOTTOM = 4;
    private static final int DIR_TOP_LEFT = 5;
    private static final int DIR_TOP_RIGHT = 6;
    private static final int DIR_BOTTOM_LEFT = 7;
    private static final int DIR_BOTTOM_RIGHT = 8;

    /**
     * 窗口调整层：只有用户点了「调整大小」才出现。
     *
     * <p>叠加桌面默认铺满屏幕，但很多平板用户希望它只占一块区域，剩下的地方留给
     * 别的应用。这里给出和悬浮窗一致的直接操作：拖四边/四角改大小，拖顶栏移动，
     * 松手即保存，下次打开还是这个位置。</p>
     */
    private void setupWindowChrome(final float density) {
        if(root == null) return;

        windowChrome = new FrameLayout(U.wrapContext(context));
        windowChrome.setVisibility(View.GONE);
        root.addView(windowChrome, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View border = new View(context);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0x00000000);
        outline.setCornerRadius(16 * density);
        outline.setStroke(Math.max(1, Math.round(1 * density)), 0x99FFFFFF);
        border.setBackground(outline);
        windowChrome.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable barBackground = new GradientDrawable();
        barBackground.setColor(0xB3000000);
        barBackground.setCornerRadius(12 * density);
        topBar.setBackground(barBackground);
        int pad = Math.round(12 * density);
        topBar.setPadding(pad, 0, pad, 0);

        TextView hint = new TextView(context);
        hint.setText(R.string.tb_desktop_window_hint);
        hint.setTextColor(0xFFFFFFFF);
        hint.setTextSize(11);
        hint.setSingleLine(true);
        hint.setEllipsize(TextUtils.TruncateAt.END);
        topBar.addView(hint, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView full = new TextView(context);
        full.setText(R.string.tb_desktop_window_fullscreen);
        full.setTextColor(0xFF8AB4F8);
        full.setTextSize(12);
        full.setPadding(Math.round(12 * density), 0, Math.round(4 * density), 0);
        full.setOnClickListener(v -> resetWindowToFullScreen());
        topBar.addView(full, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // rc3: 明确的「完成」出口，避免调整大小后无法退出该模式。
        TextView done = new TextView(context);
        done.setText(R.string.tb_desktop_window_done);
        done.setTextColor(0xFFFFFFFF);
        done.setTextSize(12);
        done.setPadding(Math.round(12 * density), 0, 0, 0);
        done.setOnClickListener(v -> setWindowAdjusting(false));
        topBar.addView(done, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(36 * density), Gravity.TOP);
        barParams.leftMargin = Math.round(10 * density);
        barParams.rightMargin = Math.round(10 * density);
        barParams.topMargin = Math.round(10 * density);
        windowChrome.addView(topBar, barParams);
        bindWindowMove(topBar);

        int handle = Math.round(22 * density);
        int edge = Math.round(14 * density);
        int longEdge = Math.round(64 * density);

        addWindowHandle(handle, handle, Gravity.TOP | Gravity.LEFT, DIR_TOP_LEFT);
        addWindowHandle(handle, handle, Gravity.TOP | Gravity.RIGHT, DIR_TOP_RIGHT);
        addWindowHandle(handle, handle, Gravity.BOTTOM | Gravity.LEFT, DIR_BOTTOM_LEFT);
        addWindowHandle(handle, handle, Gravity.BOTTOM | Gravity.RIGHT, DIR_BOTTOM_RIGHT);
        addWindowHandle(edge, longEdge, Gravity.LEFT | Gravity.CENTER_VERTICAL, DIR_LEFT);
        addWindowHandle(edge, longEdge, Gravity.RIGHT | Gravity.CENTER_VERTICAL, DIR_RIGHT);
        addWindowHandle(longEdge, edge, Gravity.TOP | Gravity.CENTER_HORIZONTAL, DIR_TOP);
        addWindowHandle(longEdge, edge, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, DIR_BOTTOM);

        ImageButton toggle = root.findViewById(R.id.desktop_window_toggle);
        if(toggle != null) {
            toggle.setOnClickListener(v -> setWindowAdjusting(!windowAdjusting));
        }
    }

    private void addWindowHandle(int width, int height, int gravity, int direction) {
        View handle = new View(context);
        GradientDrawable dot = new GradientDrawable();
        dot.setColor(0xCCFFFFFF);
        dot.setCornerRadius(Math.round(3 * (width < height ? width : height) / 2f));
        handle.setBackground(dot);
        handle.setAlpha(0.85f);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, height, gravity);
        lp.leftMargin = 2;
        lp.topMargin = 2;
        lp.rightMargin = 2;
        lp.bottomMargin = 2;
        windowChrome.addView(handle, lp);
        bindWindowResize(handle, direction);
    }

    private void setWindowAdjusting(boolean adjusting) {
        windowAdjusting = adjusting;
        if(windowChrome != null) {
            windowChrome.setVisibility(adjusting ? View.VISIBLE : View.GONE);
        }
    }

    private void bindWindowMove(final View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float startRawX;
            float startRawY;
            int startX;
            int startY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawX = event.getRawX();
                        startRawY = event.getRawY();
                        startX = params.leftMargin;
                        startY = params.bottomMargin;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        applyWindowRect(startX + Math.round(event.getRawX() - startRawX),
                                startY + Math.round(event.getRawY() - startRawY),
                                params.width, params.height);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        commitWindowRect();
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void bindWindowResize(final View handle, final int direction) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float startRawX;
            float startRawY;
            int startX;
            int startY;
            int startWidth;
            int startHeight;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawX = event.getRawX();
                        startRawY = event.getRawY();
                        startX = params.leftMargin;
                        startY = params.bottomMargin;
                        startWidth = params.width;
                        startHeight = params.height;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        int dx = Math.round(event.getRawX() - startRawX);
                        int dy = Math.round(event.getRawY() - startRawY);

                        int x = startX;
                        int y = startY;
                        int w = startWidth;
                        int h = startHeight;

                        boolean fromLeft = direction == DIR_LEFT
                                || direction == DIR_TOP_LEFT || direction == DIR_BOTTOM_LEFT;
                        boolean fromRight = direction == DIR_RIGHT
                                || direction == DIR_TOP_RIGHT || direction == DIR_BOTTOM_RIGHT;
                        boolean fromTop = direction == DIR_TOP
                                || direction == DIR_TOP_LEFT || direction == DIR_TOP_RIGHT;
                        boolean fromBottom = direction == DIR_BOTTOM
                                || direction == DIR_BOTTOM_LEFT || direction == DIR_BOTTOM_RIGHT;

                        float density = context.getResources().getDisplayMetrics().density;
                        int minWidth = Math.round(DesktopWindowGeometry.MIN_WIDTH_DP * density);
                        int minHeight = Math.round(DesktopWindowGeometry.MIN_HEIGHT_DP * density);

                        if(fromLeft) {
                            x = startX + dx;
                            w = startWidth - dx;
                            if(w < minWidth) {
                                x = startX + startWidth - minWidth;
                                w = minWidth;
                            }
                        } else if(fromRight) {
                            w = Math.max(minWidth, startWidth + dx);
                        }

                        if(fromTop) {
                            y = startY + dy;
                            h = startHeight - dy;
                            if(h < minHeight) {
                                y = startY + startHeight - minHeight;
                                h = minHeight;
                            }
                        } else if(fromBottom) {
                            h = Math.max(minHeight, startHeight + dy);
                        }

                        applyWindowRect(x, y, w, h);
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        commitWindowRect();
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void applyWindowRect(int x, int y, int width, int height) {
        DisplayInfo screen = U.getScreenInfo(context);
        int w = Math.max(1, Math.min(width, screen.width));
        int h = Math.max(1, Math.min(height, screen.height));
        int left = Math.max(0, Math.min(x, Math.max(0, screen.width - w)));
        int top = Math.max(0, Math.min(y, Math.max(0, screen.height - h)));

        params.width = w;
        params.height = h;
        params.leftMargin = left;
        params.bottomMargin = top;

        try {
            host.updateViewLayout(root, params);
        } catch (RuntimeException ignored) {}
    }

    /** 松手才落盘，避免拖动过程中每秒写十几次 SharedPreferences。 */
    private void commitWindowRect() {
        float density = context.getResources().getDisplayMetrics().density;
        int[] dp = DesktopWindowGeometry.toDp(params.leftMargin, params.bottomMargin,
                params.width, params.height, density);

        U.getSharedPreferences(context).edit()
                .putInt(PREF_DESKTOP_WINDOW_WIDTH, dp[0])
                .putInt(PREF_DESKTOP_WINDOW_HEIGHT, dp[1])
                .putInt(PREF_DESKTOP_WINDOW_X, dp[2])
                .putInt(PREF_DESKTOP_WINDOW_Y, dp[3])
                .apply();

        // 网格、widget 尺寸都按新窗口重算。悬浮 widget 按真实屏幕贴边，
        // 不随叠加桌面窗口夹取，所以这里不再重新归位它们。
        rebuildPages();
    }

    private void resetWindowToFullScreen() {
        U.getSharedPreferences(context).edit()
                .remove(PREF_DESKTOP_WINDOW_WIDTH)
                .remove(PREF_DESKTOP_WINDOW_HEIGHT)
                .remove(PREF_DESKTOP_WINDOW_X)
                .remove(PREF_DESKTOP_WINDOW_Y)
                .apply();

        if(defaultWindowRect[2] > 0 && defaultWindowRect[3] > 0) {
            applyWindowRect(defaultWindowRect[0], defaultWindowRect[1],
                    defaultWindowRect[2], defaultWindowRect[3]);
        }
        rebuildPages();
    }

    /**
     * rc5: 时钟/日期独立开关 + 日期格式可配。
     * 由 drawDesktop、设置页刷新广播、以及跨天定时器共同调用。
     */
    private void applyClockVisibility() {
        if(root == null) return;
        SharedPreferences pref = U.getSharedPreferences(context);
        boolean showClock = pref.getBoolean(PREF_DESKTOP_CLOCK, true);
        boolean showDate = U.getBooleanPrefWithDefault(context, PREF_DESKTOP_DATE);

        View clockView = root.findViewById(R.id.desktop_clock);
        TextView dateView = root.findViewById(R.id.desktop_date);
        if(clockView != null) clockView.setVisibility(showClock ? View.VISIBLE : View.GONE);

        if(dateView != null) {
            dateView.setVisibility(showDate ? View.VISIBLE : View.GONE);
            if(showDate) {
                String fmt = pref.getString(PREF_DESKTOP_DATE_FORMAT, DATE_FORMAT_FULL);
                int style = DateFormat.FULL;
                if(DATE_FORMAT_SHORT.equals(fmt)) style = DateFormat.SHORT;
                else if(DATE_FORMAT_MEDIUM.equals(fmt)) style = DateFormat.MEDIUM;
                else if(DATE_FORMAT_LONG.equals(fmt)) style = DateFormat.LONG;
                dateView.setText(DateFormat.getDateInstance(style, Locale.getDefault()).format(new Date()));
            }
        }
    }

    private void applyBackground() {
        if(scrim == null) return;

        SharedPreferences pref = U.getSharedPreferences(context);
        String value = pref.getString(PREF_DESKTOP_BACKGROUND, "dark");
        String uri = pref.getString(PREF_DESKTOP_BACKGROUND_URI, null);

        if(DesktopBackground.PRESET_IMAGE.equals(value)) {
            if(showWallpaperImage(uri)) {
                // 图片/视频之上压一层暗色，保证图标与文字始终可读
                scrim.setBackgroundColor(0x73000000);
                return;
            }
        } else if(DesktopBackground.PRESET_VIDEO.equals(value)) {
            if(showWallpaperVideo(uri)) {
                scrim.setBackgroundColor(0x73000000);
                return;
            }
        }

        hideWallpaper();

        int argb = DesktopBackground.parse(value);

        if(DesktopBackground.isGradientPreset(value)) {
            scrim.setBackgroundResource(R.drawable.tb_desktop_scrim);
        } else if(argb == 0) {
            // rc3: 完全透明会让白色图标/文字在浅色壁纸上不可读。
            // 保留透明观感，但压一层极淡暗色 scrim 提升前景对比度。
            scrim.setBackgroundColor(0x33000000);
        } else {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setColor(argb);
            scrim.setBackground(drawable);
        }
    }

    // ---------------------------------------------------------------- 壁纸

    private void setupWallpaperVideo() {
        if(wallpaperVideo == null) return;

        wallpaperVideo.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                String value = U.getSharedPreferences(context)
                        .getString(PREF_DESKTOP_BACKGROUND, "dark");
                if(DesktopBackground.PRESET_VIDEO.equals(value)) {
                    String uri = U.getSharedPreferences(context)
                            .getString(PREF_DESKTOP_BACKGROUND_URI, null);
                    startWallpaperVideo(uri);
                }
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {}

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                releaseWallpaperPlayer();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
        });
    }

    private boolean showWallpaperImage(String uriString) {
        if(wallpaperImage == null) return false;

        stopWallpaperVideo();
        if(wallpaperVideo != null) wallpaperVideo.setVisibility(View.GONE);

        if(uriString == null || uriString.isEmpty()) {
            wallpaperImage.setVisibility(View.GONE);
            return false;
        }

        wallpaperImage.setVisibility(View.VISIBLE);
        if(!uriString.equals(wallpaperImageUri) || wallpaperBitmap == null) {
            DisplayInfo screen = U.getScreenInfo(context);
            Bitmap bitmap = WallpaperLoader.decode(context, Uri.parse(uriString),
                    screen.width, screen.height);
            if(bitmap == null) {
                wallpaperImage.setVisibility(View.GONE);
                return false;
            }

            recycleWallpaperBitmap();
            wallpaperBitmap = bitmap;
            wallpaperImageUri = uriString;
            wallpaperImage.setImageBitmap(bitmap);
        }
        return true;
    }

    private boolean showWallpaperVideo(String uriString) {
        if(wallpaperVideo == null) return false;

        recycleWallpaperBitmap();
        if(wallpaperImage != null) wallpaperImage.setVisibility(View.GONE);

        if(uriString == null || uriString.isEmpty()) {
            wallpaperVideo.setVisibility(View.GONE);
            return false;
        }

        wallpaperVideo.setVisibility(View.VISIBLE);
        startWallpaperVideo(uriString);
        return true;
    }

    private void startWallpaperVideo(String uriString) {
        if(uriString == null || uriString.isEmpty() || wallpaperVideo == null) return;
        if(wallpaperPlayer != null && uriString.equals(wallpaperVideoUri)) {
            if(!wallpaperPlayer.isPlaying()) {
                try { wallpaperPlayer.start(); } catch (RuntimeException ignored) {}
            }
            return;
        }

        SurfaceTexture texture = wallpaperVideo.getSurfaceTexture();
        if(texture == null) return; // 等 SurfaceTextureListener 回调

        releaseWallpaperPlayer();

        try {
            MediaPlayer player = new MediaPlayer();
            player.setDataSource(context, Uri.parse(uriString));
            player.setSurface(new Surface(texture));
            player.setLooping(true);
            // 动态壁纸不该出声
            player.setVolume(0f, 0f);
            player.setOnPreparedListener(mp -> {
                if(wallpaperPlayer == mp) {
                    try { mp.start(); } catch (RuntimeException ignored) {}
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                releaseWallpaperPlayer();
                return true;
            });
            player.prepareAsync();

            wallpaperPlayer = player;
            wallpaperVideoUri = uriString;
        } catch (Exception | OutOfMemoryError e) {
            releaseWallpaperPlayer();
        }
    }

    private void stopWallpaperVideo() {
        if(wallpaperPlayer != null) {
            try {
                if(wallpaperPlayer.isPlaying()) wallpaperPlayer.pause();
            } catch (RuntimeException ignored) {}
        }
    }

    private void releaseWallpaperPlayer() {
        if(wallpaperPlayer != null) {
            try { wallpaperPlayer.stop(); } catch (RuntimeException ignored) {}
            try { wallpaperPlayer.release(); } catch (RuntimeException ignored) {}
            wallpaperPlayer = null;
        }
        wallpaperVideoUri = null;
    }

    private void hideWallpaper() {
        recycleWallpaperBitmap();
        releaseWallpaperPlayer();
        if(wallpaperImage != null) {
            wallpaperImage.setVisibility(View.GONE);
            wallpaperImage.setImageDrawable(null);
        }
        if(wallpaperVideo != null) wallpaperVideo.setVisibility(View.GONE);
    }

    private void recycleWallpaperBitmap() {
        if(wallpaperImage != null) wallpaperImage.setImageDrawable(null);
        if(wallpaperBitmap != null && !wallpaperBitmap.isRecycled()) {
            wallpaperBitmap.recycle();
        }
        wallpaperBitmap = null;
        wallpaperImageUri = null;
    }

    private void loadDesktopItems() {
        desktop.clear();
        String stored = U.getSharedPreferences(context).getString(PREF_DESKTOP_ITEMS, "");
        desktop = new DesktopLayout(columns, rows);
        for(DesktopItem item : DesktopLayout.deserializeAll(stored)) {
            DesktopItem clamped = item;
            if(!item.isFloating()) {
                WidgetSizeOption size = new WidgetSizeOption(item.spanX, item.spanY).clamp(columns, rows);
                clamped = new DesktopItem(item.type, item.componentName, item.label, item.appWidgetId,
                        item.page, Math.min(item.row, rows - size.spanY),
                        Math.min(item.column, columns - size.spanX),
                        size.spanX, size.spanY, false);
                // rc6: 重建时保留全部扩展字段，否则反序列化后 resizable/collapsed/pinned
                // 被构造函数重置，floatWidthDp/floatHeightDp 归零 → 悬浮尺寸回退到 provider
                // 原始尺寸，表现为「重启后边框还是未缩放的」。
                clamped.pinned = item.pinned;
                clamped.collapsed = item.collapsed;
                clamped.resizable = item.resizable;
                clamped.floatWidthDp = item.floatWidthDp;
                clamped.floatHeightDp = item.floatHeightDp;
            }
            desktop.add(clamped);
        }
    }

    private void persistDesktop() {
        U.getSharedPreferences(context).edit()
                .putString(PREF_DESKTOP_ITEMS, DesktopLayout.serializeAll(desktop.getItems()))
                .apply();
    }

    /** rc5: 注册跨天日期刷新（系统广播，不能用 LocalBroadcastManager）。 */
    private void registerDateChangedReceiver() {
        if(dateChangedRegistered) return;
        try {
            context.registerReceiver(dateChangedReceiver, new IntentFilter(Intent.ACTION_DATE_CHANGED));
            dateChangedRegistered = true;
        } catch (RuntimeException ignored) {}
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
                            info.getLabel().toString(), null, false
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
            } catch (Exception ignored) {}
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

    /** 当前是否应显示应用抽屉页（抽屉模式关闭时，桌面自身就是全部应用）。 */
    private boolean shouldShowDrawer() {
        return showingDrawer || !drawerMode;
    }

    private void rebuildPages() {
        if(pages == null) return;

        dismissMenu();
        // 悬浮小部件是独立窗口，不随页面重建销毁；这里只增量同步
        pages.removeAllViews();

        boolean appsPage = shouldShowDrawer();
        searchField.setVisibility(appsPage ? View.VISIBLE : View.GONE);
        if(drawerButton != null)
            drawerButton.setVisibility(showingDrawer ? View.GONE : View.VISIBLE);

        DesktopGrid grid;
        if(appsPage) {
            grid = new DesktopGrid(columns, rows, visibleApps.size());
            for(int page = 0; page < grid.getPageCount(); page++) {
                GridLayout pageView = createPageGrid(grid);
                for(int r = 0; r < grid.getRows(); r++) {
                    for(int c = 0; c < grid.getColumns(); c++) {
                        int index = grid.indexAt(page, r, c);
                        View child = index == -1
                                ? new View(context)
                                : createAppView(visibleApps.get(index), true);
                        addCell(pageView, child, r, c);
                    }
                }
                pages.addView(pageView, pageParams());
            }
        } else {
            int pageCount = Math.max(1, desktop.getPageCount());
            grid = new DesktopGrid(columns, rows, 0);
            for(int page = 0; page < pageCount; page++) {
                GridLayout pageView = createPageGrid(grid);
                for(DesktopItem item : desktop.itemsOnPage(page)) {
                    if(item.isWidget() && item.isFloating()) continue;

                    if(item.isWidget()) {
                        addWidgetCell(pageView, createWidgetView(item), item);
                    } else {
                        AppEntry entry = findApp(item.componentName);
                        View child = entry == null ? new View(context) : createAppView(entry, false);
                        addCell(pageView, child, item.row, item.column, item.spanX, item.spanY);
                    }
                }
                pages.addView(pageView, pageParams());
            }
        }

        int pageCount = Math.max(1, grid.getPageCount());
        if(!appsPage) pageCount = Math.max(1, desktop.getPageCount());

        pager.setPageCount(pageCount);
        pager.goToPage(0);
        applyPageWidth();
        buildIndicator(pageCount);

        boolean hasContent = appsPage ? !visibleApps.isEmpty() : !desktop.getItems().isEmpty();
        pager.setVisibility(hasContent ? View.VISIBLE : View.GONE);
        emptyView.setVisibility(hasContent ? View.GONE : View.VISIBLE);
        if(!hasContent && !appsPage)
            emptyView.setText(R.string.tb_desktop_empty_hint);
        else
            emptyView.setText(R.string.tb_desktop_no_apps);

        // rc6: 重建桌面时保留悬浮窗真实坐标，避免范围外组件被网格反算拉回
        syncFloatingWidgets(true);
    }
    private GridLayout createPageGrid(DesktopGrid grid) {
        GridLayout pageView = new GridLayout(context);
        pageView.setColumnCount(grid.getColumns());
        pageView.setRowCount(grid.getRows());
        pageView.setUseDefaultMargins(false);
        pageView.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        return pageView;
    }

    private LinearLayout.LayoutParams pageParams() {
        return new LinearLayout.LayoutParams(
                pager.getWidth() > 0 ? pager.getWidth() : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
    }

    private void addCell(GridLayout page, View child, int row, int column) {
        addCell(page, child, row, column, 1, 1);
    }

    private void addCell(GridLayout page, View child, int row, int column, int spanX, int spanY) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row, spanY, 1f),
                GridLayout.spec(column, spanX, 1f)
        );
        params.width = 0;
        params.height = 0;
        page.addView(child, params);
    }

    /**
     * 小部件专用落位：用固定像素而非 weight 撑满，保证 provider 声明的 1×4
     * 就是 1 列宽 × 4 行高，不会被 GridLayout 的剩余空间拉伸到整屏。
     */
    private void addWidgetCell(GridLayout page, View child, DesktopItem item) {
        int pageWidth = pager.getWidth() > 0 ? pager.getWidth() : params.width;
        int pageHeight = pager.getHeight() > 0 ? pager.getHeight() : params.height;
        int cellWidth = Math.max(1, pageWidth / Math.max(1, columns));
        int cellHeight = Math.max(1, pageHeight / Math.max(1, rows));

        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(item.row, item.spanY),
                GridLayout.spec(item.column, item.spanX)
        );
        params.width = cellWidth * item.spanX;
        params.height = cellHeight * item.spanY;
        page.addView(child, params);
    }

    private View createAppView(final AppEntry entry, final boolean fromDrawer) {
        View view = LayoutInflater.from(context).inflate(R.layout.tb_desktop_app_item, null);

        ImageView icon = view.findViewById(R.id.desktop_app_icon);
        icon.setImageDrawable(getIcon(entry));

        TextView label = view.findViewById(R.id.desktop_app_label);
        label.setText(entry.getLabel());

        view.setOnClickListener(v -> launchApp(entry, v));
        view.setOnLongClickListener(v -> {
            showAppMenu(v, entry, fromDrawer);
            return true;
        });

        return view;
    }

    private View createWidgetView(final DesktopItem item) {
        final ResizableWidgetFrame container = new ResizableWidgetFrame(context);
        container.setPadding(4, 4, 4, 4);
        container.setResizable(item.resizable);

        AppWidgetHostView hostView = widgetViews.get(item.appWidgetId);
        if(hostView == null) {
            AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(item.appWidgetId);
            if(info == null) {
                container.addView(missingWidgetView(item));
                return container;
            }
            hostView = widgetHost.createView(U.wrapContext(context), item.appWidgetId, info);
            hostView.setAppWidget(item.appWidgetId, info);
            widgetViews.put(item.appWidgetId, hostView);
        }

        final AppWidgetHostView finalHostView = hostView;
        ViewParent oldParent = finalHostView.getParent();
        if(oldParent instanceof ViewGroup) ((ViewGroup) oldParent).removeView(finalHostView);
        finalHostView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.addView(finalHostView);
        // widget 后加会盖住手柄，必须重新提到最上层才能拖边缘
        container.bringHandlesToFront();

        container.setListener(new ResizableWidgetFrame.Listener() {
            @Override public void onLongPress() {
                showWidgetMenu(container, item);
            }

            @Override public void onResizeStart() {
                // 拖动手柄时暂停长按菜单的自动关闭，避免手势被打断
            }

            @Override public void onResizeMove(int direction, int dx, int dy) {
                // 拖动过程中的视觉反馈由 ResizableWidgetFrame 自己完成
            }

            @Override public void onResizeEnd() {
                int pageWidth = pager.getWidth() > 0 ? pager.getWidth() : params.width;
                int pageHeight = pager.getHeight() > 0 ? pager.getHeight() : params.height;
                int cellWidth = Math.max(1, pageWidth / Math.max(1, columns));
                int cellHeight = Math.max(1, pageHeight / Math.max(1, rows));

                // 拖动过程中改的是 LayoutParams，getWidth() 还没走完布局，直接用 lp 的值
                int width = container.getWidth();
                int height = container.getHeight();
                if(container.getLayoutParams() instanceof GridLayout.LayoutParams) {
                    GridLayout.LayoutParams lp =
                            (GridLayout.LayoutParams) container.getLayoutParams();
                    if(lp.width > 0) width = lp.width;
                    if(lp.height > 0) height = lp.height;
                }

                item.spanX = FloatingWidgetMetrics.spanForSize(width, cellWidth);
                item.spanY = FloatingWidgetMetrics.spanForSize(height, cellHeight);
                persistDesktop();
                rebuildPages();
            }
        });

        container.post(() -> updateWidgetSize(finalHostView, item));
        return container;
    }

    private View missingWidgetView(DesktopItem item) {
        LinearLayout placeholder = new LinearLayout(context);
        placeholder.setOrientation(LinearLayout.VERTICAL);
        placeholder.setGravity(Gravity.CENTER);
        TextView text = new TextView(context);
        text.setText(item.label);
        text.setTextColor(context.getResources().getColor(R.color.tb_desktop_text));
        text.setGravity(Gravity.CENTER);
        placeholder.addView(text);
        return placeholder;
    }

    /**
     * 按网格跨度计算 widget 尺寸并通知 provider。
     * 关键：AppWidgetHostView.updateAppWidgetSize 的四个参数单位是 dp，不是 px。
     * 之前把 pager 的像素宽度直接传进去，在 xhdpi/xxhdpi 平板上 provider 会按
     * 2~3 倍尺寸渲染，看起来"占满屏幕"。这里先把格子像素换算成 dp。
     */
    private void updateWidgetSize(AppWidgetHostView hostView, DesktopItem item) {
        int pagerWidth = pager.getWidth() > 0 ? pager.getWidth() : params.width;
        int pagerHeight = pager.getHeight() > 0 ? pager.getHeight() : params.height;
        float density = context.getResources().getDisplayMetrics().density;

        int widthDp = WidgetSizeOption.pxToDp(
                Math.max(1, pagerWidth / Math.max(1, columns) * item.spanX), density);
        int heightDp = WidgetSizeOption.pxToDp(
                Math.max(1, pagerHeight / Math.max(1, rows) * item.spanY), density);
        try {
            hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp);
        } catch (RuntimeException ignored) {}
    }

    /* ------------------------------------------------------------------
     * 悬浮小部件：独立窗口，生命周期与桌面解耦
     * ------------------------------------------------------------------ */

    /**
     * rc6: 外观变更后重绘全部悬浮窗：重读控制球/把手偏好，逐窗套用样式，
     * 并按新尺寸重算收起态胶囊窗口宽度。只改外观，不改窗口的屏幕坐标。
     */
    private void refreshFloatingAppearance() {
        // rc7: 移除 floatingViews.isEmpty() 早退——即使当前没有悬浮窗，也要重读偏好
        // 到缓存字段，确保随后创建的悬浮窗用上新值（此前早退会让外观改动丢失）。
        floatingHandleColor = U.getIntPref(context, PREF_FLOATING_HANDLE_COLOR,
                context.getResources().getInteger(R.integer.tb_def_floating_handle_color));
        floatingHandleSizeDp = U.getIntPrefWithDefault(context, PREF_FLOATING_HANDLE_SIZE);
        floatingHandleExposeDp = U.getIntPrefWithDefault(context, PREF_FLOATING_HANDLE_EXPOSE);

        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(windowManager == null) return;

        float density = context.getResources().getDisplayMetrics().density;
        int insetTotal = dp(FLOATING_CONTENT_INSET_DP) * 2;

        for(DesktopItem item : desktop.getItems()) {
            FloatingWidgetView shell = floatingViews.get(item.appWidgetId);
            WindowManager.LayoutParams wmParams = floatingParams.get(item.appWidgetId);
            if(shell == null || wmParams == null) continue;

            shell.setHandleStyle(floatingHandleColor, floatingHandleSizeDp, floatingHandleExposeDp);
            shell.setOrbRadiusOverrideDp(orbRadiusOverrideDp(item));
            shell.applyOrbStyle();

            // 收起态胶囊宽度依赖 expose 偏好，需要同步重算；展开态尺寸不变
            if(item.collapsed) {
                int expandedWidth = item.floatWidthDp > 0
                        ? dp(item.floatWidthDp)
                        : Math.max(1, wmParams.width);
                int handleWidth = handleWidthPx(expandedWidth, item);
                wmParams.width = handleWidth;
                safeUpdateLayout(windowManager, shell, wmParams);
            }
        }
    }

    /**
     * 悬浮小部件的生命周期与桌面页面完全解耦：打开/关闭桌面、切换抽屉、翻页
     * 都不会销毁它们的窗口。只有「停止悬浮」「移除组件」「服务销毁」会真正移除。
     */
    private void syncFloatingWidgets() {
        syncFloatingWidgets(false);
    }

    /**
     * rc6: preservePosition=true 时，已挂载的悬浮窗只同步外观/尺寸，保留用户拖动到的
     * 真实屏幕坐标。打开叠加桌面/翻页会走 rebuildPages→sync，此前用网格坐标反算并
     * clamp，把拖到桌面窗口范围外的 widget 强行拉回（"范围外组件自动跑回去"）。
     */
    private void syncFloatingWidgets(boolean preservePosition) {
        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(windowManager == null) return;

        // rc4: 贴边/隐藏/移动基准改为真实屏幕，与叠加桌面窗口的大小/位置无关。
        DisplayInfo screen = U.getScreenInfo(context);
        int areaWidth = Math.max(1, screen.width);
        int areaHeight = Math.max(1, screen.height);

        floatingHandleColor = U.getIntPref(context, PREF_FLOATING_HANDLE_COLOR,
                context.getResources().getInteger(R.integer.tb_def_floating_handle_color));
        floatingHandleSizeDp = U.getIntPrefWithDefault(context, PREF_FLOATING_HANDLE_SIZE);
        floatingHandleExposeDp = U.getIntPrefWithDefault(context, PREF_FLOATING_HANDLE_EXPOSE);

        Set<Integer> expected = new HashSet<>();
        for(DesktopItem item : desktop.getItems()) {
            if(item.isWidget() && item.isFloating()) expected.add(item.appWidgetId);
        }

        for(Integer id : new ArrayList<>(floatingParams.keySet())) {
            if(!expected.contains(id)) detachFloatingWidget(id);
        }

        for(DesktopItem item : desktop.getItems()) {
            if(!item.isWidget() || !item.isFloating()) continue;
            attachOrRefreshFloatingWidget(item, windowManager, areaWidth, areaHeight, preservePosition);
        }
    }

    private void attachOrRefreshFloatingWidget(final DesktopItem item,
                                               final WindowManager windowManager,
                                               final int areaWidth,
                                               final int areaHeight,
                                               final boolean preservePosition) {
        AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(item.appWidgetId);
        AppWidgetHostView hostView = widgetViews.get(item.appWidgetId);

        if(hostView == null) {
            if(info == null) return;
            hostView = widgetHost.createView(U.wrapContext(context), item.appWidgetId, info);
            hostView.setAppWidget(item.appWidgetId, info);
            widgetViews.put(item.appWidgetId, hostView);
        }

        final AppWidgetHostView finalHostView = hostView;
        WindowManager.LayoutParams existingParams = floatingParams.get(item.appWidgetId);
        FloatingWidgetView existingShell = floatingViews.get(item.appWidgetId);

        if(existingParams != null && existingShell != null) {
            // 已经挂在系统上：只同步几何，避免每次重建都闪一下
            existingShell.setHandleStyle(
                    floatingHandleColor, floatingHandleSizeDp, floatingHandleExposeDp);
            existingShell.setOrbRadiusOverrideDp(orbRadiusOverrideDp(item));
            if(preservePosition) {
                // rc6: 保留用户真实屏幕坐标，只按当前 collapsed 状态同步尺寸。
                // 折叠/展开仍走 applyFloatingGeometry 由调用方传 preservePosition=false。
                int savedX = existingParams.x;
                int savedY = existingParams.y;
                applyFloatingGeometry(item, existingShell, existingParams, areaWidth, areaHeight, info);
                existingParams.x = savedX;
                existingParams.y = savedY;
            } else {
                applyFloatingGeometry(item, existingShell, existingParams, areaWidth, areaHeight, info);
            }
            existingShell.applyOrbStyle();
            safeUpdateLayout(windowManager, existingShell, existingParams);
            // 收起态窗口只有胶囊宽，不能拿它去通知 provider，否则远程视图会按窄条重排；
            // 展开尺寸始终由 floatWidthDp/floatHeightDp 保留
            if(!item.collapsed) {
                updateWidgetSizePx(finalHostView, item.appWidgetId,
                        contentWidthPx(existingParams.width), contentHeightPx(existingParams.height));
            }
            return;
        }

        FloatingWidgetView shell = new FloatingWidgetView(U.wrapContext(context), item.label);
        shell.setBarTimeoutMs(
                U.getIntPrefWithDefault(context, PREF_DESKTOP_WIDGET_BAR_TIMEOUT) * 1000L);
        // rc5: resizeMode=NONE 的 widget 禁止缩放（长按 widget 本体也不显示热区）
        shell.setResizeEnabled(item.resizable);
        shell.setHandleStyle(
                floatingHandleColor, floatingHandleSizeDp, floatingHandleExposeDp);
        shell.setOrbRadiusOverrideDp(orbRadiusOverrideDp(item));
        shell.setActions(buildFloatingActions(item, shell));
        shell.setWidget(finalHostView);

        WindowManager.LayoutParams wmParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                U.getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        wmParams.gravity = Gravity.TOP | Gravity.LEFT;

        applyFloatingGeometry(item, shell, wmParams, areaWidth, areaHeight, info);
        shell.applyOrbStyle();
        floatingParams.put(item.appWidgetId, wmParams);
        floatingViews.put(item.appWidgetId, shell);
        bindFloatingDrag(shell, item);

        try {
            windowManager.addView(shell, wmParams);
            finalHostView.post(() ->
                    updateWidgetSizePx(finalHostView, item.appWidgetId,
                            contentWidthPx(wmParams.width), contentHeightPx(wmParams.height)));
        } catch (Exception ignored) {
            floatingParams.remove(item.appWidgetId);
            floatingViews.remove(item.appWidgetId);
        }
    }

    /** 统一计算窗口尺寸与位置：展开态贴合 provider 尺寸，收起态缩成贴边胶囊。 */
    private void applyFloatingGeometry(DesktopItem item,
                                       FloatingWidgetView shell,
                                       WindowManager.LayoutParams wmParams,
                                       int areaWidth,
                                       int areaHeight,
                                       AppWidgetProviderInfo info) {
        float density = context.getResources().getDisplayMetrics().density;
        // areaWidth/areaHeight 是真实屏幕尺寸；网格换算仍按叠加桌面窗口，保持原有落位观感
        int desktopWidth = Math.max(1, params.width);
        int desktopHeight = Math.max(1, params.height);
        int cellWidth = Math.max(1, desktopWidth / Math.max(1, columns));
        int cellHeight = Math.max(1, desktopHeight / Math.max(1, rows));
        int insetTotal = dp(FLOATING_CONTENT_INSET_DP) * 2;

        int minWidthDp = info == null ? 0 : Math.max(0, info.minWidth);
        int minHeightDp = info == null ? 0 : Math.max(0, info.minHeight);
        int targetCellsW = 0;
        int targetCellsH = 0;
        if(info != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            targetCellsW = Math.max(0, info.targetCellWidth);
            targetCellsH = Math.max(0, info.targetCellHeight);
        }

        // floatWidthDp/floatHeightDp 记的是 widget 内容尺寸，窗口四周各大 inset
        int expandedWidth = item.floatWidthDp > 0
                ? dp(item.floatWidthDp)
                : FloatingWidgetMetrics.initialWidthPx(
                        minWidthDp, targetCellsW, cellWidth, density, desktopWidth);
        int expandedHeight = item.floatHeightDp > 0
                ? dp(item.floatHeightDp)
                : FloatingWidgetMetrics.initialHeightPx(
                        minHeightDp, targetCellsH, cellHeight, density, desktopHeight);

        // WindowManager.addView 收到 0 或负数会抛 IllegalArgumentException；
        // 内容尺寸还要给四周 inset 留出空间，保证窗口本身不越出屏幕。
        expandedWidth = Math.max(1, Math.min(expandedWidth,
                Math.max(1, areaWidth - insetTotal)));
        expandedHeight = Math.max(1, Math.min(expandedHeight,
                Math.max(1, areaHeight - insetTotal)));

        int gridX = params.leftMargin + desktopWidth * item.column / Math.max(1, columns);
        int gridY = params.bottomMargin + desktopHeight * item.row / Math.max(1, rows);
        boolean edgeOnLeft = gridX < areaWidth / 2;
        int windowWidth = expandedWidth + insetTotal;
        int windowHeight = expandedHeight + insetTotal;

        if(item.collapsed) {
            int handleWidth = handleWidthPx(expandedWidth, item);
            int handleHeight = handleHeightPx(expandedHeight);
            wmParams.width = handleWidth;
            wmParams.height = handleHeight;
            wmParams.x = edgeOnLeft ? 0 : areaWidth - handleWidth;
            wmParams.y = Math.max(0, Math.min(gridY, areaHeight - handleHeight));
        } else {
            wmParams.width = windowWidth;
            wmParams.height = windowHeight;
            wmParams.x = Math.max(0, Math.min(gridX, areaWidth - windowWidth));
            wmParams.y = Math.max(0, Math.min(gridY, areaHeight - windowHeight));
        }

        shell.setCollapsed(item.collapsed, edgeOnLeft);
    }

    private FloatingWidgetView.Actions buildFloatingActions(final DesktopItem item,
                                                            final FloatingWidgetView shell) {
        return new FloatingWidgetView.Actions() {
            @Override public void onLongPress() {
                showFloatingOrbMenu(shell, item, this);
            }

            @Override public void onCollapseRequested() {
                item.collapsed = true;
                persistDesktop();
                syncFloatingWidgets();
            }

            @Override public void onExpandRequested() {
                item.collapsed = false;
                persistDesktop();
                syncFloatingWidgets();
            }

            @Override public void onStopFloating() {
                item.floating = false;
                item.collapsed = false;
                persistDesktop();
                syncFloatingWidgets();
                if(shown) rebuildPages();
            }

            @Override public void onResizeStart(int direction) {
                WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
                if(lp != null) {
                    floatingResizeStarts.put(item.appWidgetId,
                            new int[]{lp.x, lp.y, lp.width, lp.height});
                }
            }

            @Override public void onResizeMove(int direction, int dx, int dy) {
                resizeFloatingWidget(item, shell, direction, dx, dy);
            }

            @Override public void onResizeEnd() {
                commitFloatingGeometry(item);
            }

            @Override public void onDragStart() {
                beginFloatingDrag(item);
            }

            @Override public void onDragMove(int dx, int dy) {
                moveFloatingWidget(item, dx, dy);
            }

            @Override public void onDragEnd() {
                endFloatingDrag(item);
            }
        };
    }

    /**
     * 控制球长按菜单：折叠/展开、缩放、停止悬浮、外观设置。
     *
     * <p>复用 showWidgetMenu 的独立 overlay 窗口——宿主 context 来自 Service，
     * AlertDialog 没有 Activity token，show() 会抛 BadTokenException。</p>
     */
    private void showFloatingOrbMenu(final FloatingWidgetView shell,
                                     final DesktopItem item,
                                     final FloatingWidgetView.Actions actions) {
        dismissMenu();
        final float density = context.getResources().getDisplayMetrics().density;

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getResources().getColor(R.color.tb_start_menu_background_dark));
        background.setCornerRadius(18 * density);
        card.setBackground(background);
        int padding = Math.round(8 * density);
        card.setPadding(padding, padding, padding, padding);

        card.addView(createMenuItem(item.collapsed
                ? R.string.tb_widget_expand : R.string.tb_widget_collapse, v -> {
            dismissMenu();
            if(item.collapsed) actions.onExpandRequested();
            else actions.onCollapseRequested();
        }));

        // rc5: resizeMode=NONE 的 widget 不允许缩放（与桌面态 ResizableWidgetFrame 一致）；
        // 缩放热区停留时长读取「悬浮 widget 控制栏」偏好（0 = 常驻），不再硬编码 3 秒。
        if(item.resizable) {
            long barTimeoutMs = U.getIntPrefWithDefault(
                    context, PREF_DESKTOP_WIDGET_BAR_TIMEOUT) * 1000L;
            card.addView(createMenuItem(R.string.tb_widget_menu_resize, v -> {
                dismissMenu();
                shell.showBar(barTimeoutMs);
            }));
        }

        card.addView(createMenuItem(R.string.tb_widget_menu_stop_floating, v -> {
            dismissMenu();
            actions.onStopFloating();
        }));

        card.addView(createMenuItem(R.string.tb_widget_menu_appearance, v -> {
            dismissMenu();
            Intent intent = U.getThemedIntent(context, MainActivity.class);
            // CLEAR_TASK 保证 singleTask 的 MainActivity 重新走 onCreate，
            // 而不是仅回调 onNewIntent，确保 EXTRA_OPEN_APPEARANCE 被消费。
            intent.putExtra(EXTRA_OPEN_APPEARANCE, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            try {
                context.startActivity(intent);
            } catch (ActivityNotFoundException ignored) {}
        }));

        // rc6: 控制球菜单补上「删除组件」——桌面态早已有该项，悬浮态此前缺失
        card.addView(createMenuItem(R.string.tb_remove_widget, v -> {
            dismissMenu();
            removeWidget(item);
        }));

        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(windowManager == null) return;

        DisplayInfo display = U.getDisplayInfo(context);
        int cardWidth = Math.round(200 * density);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                cardWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                U.getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;

        int[] location = new int[2];
        shell.getLocationOnScreen(location);
        lp.x = Math.max(0, Math.min(location[0], display.width - cardWidth));
        lp.y = Math.max(0, Math.min(location[1] + shell.getHeight() + dp(6),
                display.height - dp(200)));

        card.setOnTouchListener((v, event) -> {
            if(event.getAction() == MotionEvent.ACTION_OUTSIDE) {
                dismissMenu();
                return true;
            }
            return false;
        });

        try {
            windowManager.addView(card, lp);
            menuWindowView = card;
        } catch (Exception ignored) {}
    }

    /* ------------------------------------------------------------------
     * 悬浮窗拖动：控制栏把手与「长按后直接拖」共用一套起点坐标
     * ------------------------------------------------------------------ */

    private void beginFloatingDrag(DesktopItem item) {
        WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
        if(lp == null) return;

        // 长按弹出的菜单是独立窗口，不会跟着组件走，一拖就必须先收起来，
        // 否则松手后菜单停在旧位置，看起来像「菜单挂错了组件」。
        dismissMenu();

        floatingDragStarts.put(item.appWidgetId, new int[]{lp.x, lp.y});
        FloatingWidgetView shell = floatingViews.get(item.appWidgetId);
        if(shell != null) {
            shell.suspendBarAutoHide();
            shell.setAlpha(0.94f);
        }
    }

    private void moveFloatingWidget(DesktopItem item, int dx, int dy) {
        WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
        int[] start = floatingDragStarts.get(item.appWidgetId);
        if(lp == null || start == null) return;

        lp.x = start[0] + dx;
        lp.y = start[1] + dy;

        FloatingWidgetView shell = floatingViews.get(item.appWidgetId);
        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(shell != null && windowManager != null) {
            safeUpdateLayout(windowManager, shell, lp);
        }
    }

    private void endFloatingDrag(DesktopItem item) {
        floatingDragStarts.remove(item.appWidgetId);

        FloatingWidgetView shell = floatingViews.get(item.appWidgetId);
        WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);

        if(shell == null || lp == null || windowManager == null) return;

        shell.setAlpha(1f);
        shell.resumeBarAutoHide();
        DisplayInfo screen = U.getScreenInfo(context);
        snapFloatingWidget(shell, item, lp, windowManager,
                Math.max(1, screen.width), Math.max(1, screen.height));
    }

    /** 控制栏把手拖动：与「长按后直接拖」共用同一套起点与结算逻辑。 */
    private void bindFloatingDrag(final FloatingWidgetView shell, final DesktopItem item) {
        final float[] downRaw = new float[2];
        final boolean[] moved = {false};

        shell.getDragHandle().setOnTouchListener((v, event) -> {
            if(!floatingParams.containsKey(item.appWidgetId)) return false;

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRaw[0] = event.getRawX();
                    downRaw[1] = event.getRawY();
                    moved[0] = false;
                    beginFloatingDrag(item);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    int dx = Math.round(event.getRawX() - downRaw[0]);
                    int dy = Math.round(event.getRawY() - downRaw[1]);
                    if(!moved[0] && Math.hypot(dx, dy) > dp(2)) moved[0] = true;
                    if(moved[0]) moveFloatingWidget(item, dx, dy);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if(moved[0]) {
                        endFloatingDrag(item);
                    } else {
                        floatingDragStarts.remove(item.appWidgetId);
                        shell.setAlpha(1f);
                        shell.resumeBarAutoHide();
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    /** 松手后的贴边吸附：左右边缘收成细胶囊，上下边缘贴齐，其余位置保持自由。 */
    private void snapFloatingWidget(FloatingWidgetView shell,
                                    DesktopItem item,
                                    WindowManager.LayoutParams wmParams,
                                    WindowManager windowManager,
                                    int areaWidth,
                                    int areaHeight) {
        float density = context.getResources().getDisplayMetrics().density;
        int insetTotal = dp(FLOATING_CONTENT_INSET_DP) * 2;
        // areaWidth/areaHeight 是真实屏幕尺寸，坐标原点为 0，不再减桌面窗口偏移
        FloatingWidgetSnap.Edge edge = FloatingWidgetSnap.resolve(
                wmParams.x, wmParams.y, wmParams.width, wmParams.height,
                areaWidth, areaHeight, dp(48));

        // 收起前先记下 widget 内容尺寸（不含四周留白），点击胶囊展开时按原尺寸还原
        int expandedWidth = Math.max(1, wmParams.width - insetTotal);
        int expandedHeight = Math.max(1, wmParams.height - insetTotal);

        if(edge == FloatingWidgetSnap.Edge.LEFT || edge == FloatingWidgetSnap.Edge.RIGHT) {
            item.collapsed = true;
            int handleWidth = handleWidthPx(expandedWidth, item);
            int handleHeight = handleHeightPx(expandedHeight);
            wmParams.width = handleWidth;
            wmParams.height = handleHeight;
            wmParams.x = edge == FloatingWidgetSnap.Edge.LEFT ? 0 : areaWidth - handleWidth;
            wmParams.y = Math.max(0, Math.min(wmParams.y, areaHeight - handleHeight));
            shell.setCollapsed(true, edge == FloatingWidgetSnap.Edge.LEFT);
        } else {
            int[] snapped = FloatingWidgetSnap.snapTo(edge,
                    wmParams.x, wmParams.y, wmParams.width, wmParams.height,
                    areaWidth, areaHeight);
            wmParams.x = snapped[0];
            wmParams.y = snapped[1];
            item.collapsed = false;
            shell.setCollapsed(false, false);
        }

        // 展开尺寸始终保留，收起态不覆盖，保证点击展开能回到原大小
        item.floatWidthDp = Math.round(expandedWidth / density);
        item.floatHeightDp = Math.round(expandedHeight / density);

        // 网格换算仍按叠加桌面窗口；悬浮窗口坐标本身已按屏幕结算
        int desktopWidth = Math.max(1, params.width);
        int desktopHeight = Math.max(1, params.height);
        int cellWidth = Math.max(1, desktopWidth / Math.max(1, columns));
        int cellHeight = Math.max(1, desktopHeight / Math.max(1, rows));
        // rc6: 同样收敛 span，避免贴边吸附后 spanX 越界导致重建桌面时崩溃
        item.spanX = Math.max(1, Math.min(columns,
                FloatingWidgetMetrics.spanForSize(expandedWidth, cellWidth)));
        item.spanY = Math.max(1, Math.min(rows,
                FloatingWidgetMetrics.spanForSize(expandedHeight, cellHeight)));
        item.column = DesktopLayout.clampColumn(wmParams.x - params.leftMargin, desktopWidth,
                Math.max(1, columns - item.spanX + 1));
        item.row = DesktopLayout.clampRow(wmParams.y - params.bottomMargin, desktopHeight,
                Math.max(1, rows - item.spanY + 1));

        persistDesktop();
        safeUpdateLayout(windowManager, shell, wmParams);
        // 收起态不通知 provider 缩成胶囊宽，否则远程视图会按窄条重新排版
        if(!item.collapsed) {
            updateWidgetSizePx(widgetViews.get(item.appWidgetId), item.appWidgetId,
                    expandedWidth, expandedHeight);
        }
        // 窗口移动后 auto 角的可见性可能变了，重算控制球位置
        shell.post(shell::applyOrbStyle);
    }

    /** 边缘拖动缩放：按方向改变窗口宽高，左/上边同时平移坐标，保证对角固定。 */
    private void resizeFloatingWidget(DesktopItem item,
                                      FloatingWidgetView shell,
                                      int direction,
                                      int dx,
                                      int dy) {
        // rc5: resizeMode=NONE 的 widget 一律拒绝缩放（防御性，与热区隐藏双保险）
        if(!item.resizable) return;
        WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
        int[] start = floatingResizeStarts.get(item.appWidgetId);
        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(lp == null || start == null || windowManager == null) return;

        DisplayInfo screen = U.getScreenInfo(context);
        int areaWidth = Math.max(1, screen.width);
        int areaHeight = Math.max(1, screen.height);
        float density = context.getResources().getDisplayMetrics().density;
        int insetTotal = dp(FLOATING_CONTENT_INSET_DP) * 2;
        // start[] 里记的是窗口尺寸，最小值也要把四周留白算进去
        int minWidth = FloatingWidgetMetrics.minWidthPx(density) + insetTotal;
        int minHeight = FloatingWidgetMetrics.minHeightPx(density) + insetTotal;

        int newX = start[0];
        int newY = start[1];
        int newWidth = start[2];
        int newHeight = start[3];

        if((direction & FloatingWidgetView.DIR_LEFT) != 0) {
            newWidth = FloatingWidgetMetrics.resizeWidth(start[2], -dx, minWidth, areaWidth);
            newX = start[0] + (start[2] - newWidth);
        } else if((direction & FloatingWidgetView.DIR_RIGHT) != 0) {
            newWidth = FloatingWidgetMetrics.resizeWidth(start[2], dx, minWidth, areaWidth);
        }

        if((direction & FloatingWidgetView.DIR_TOP) != 0) {
            newHeight = FloatingWidgetMetrics.resizeHeight(start[3], -dy, minHeight, areaHeight);
            newY = start[1] + (start[3] - newHeight);
        } else if((direction & FloatingWidgetView.DIR_BOTTOM) != 0) {
            newHeight = FloatingWidgetMetrics.resizeHeight(start[3], dy, minHeight, areaHeight);
        }

        newX = Math.max(0, Math.min(newX, areaWidth - newWidth));
        newY = Math.max(0, Math.min(newY, areaHeight - newHeight));

        lp.x = newX;
        lp.y = newY;
        lp.width = newWidth;
        lp.height = newHeight;
        // floatWidthDp/floatHeightDp 记内容尺寸，窗口额外带 inset
        item.floatWidthDp = Math.round(Math.max(1, newWidth - insetTotal) / density);
        item.floatHeightDp = Math.round(Math.max(1, newHeight - insetTotal) / density);

        safeUpdateLayout(windowManager, shell, lp);
        // 拖动过程中不通知 provider：每帧 updateAppWidgetSize 会逼宿主与 provider 反复重排
        // RemoteViews，Firefox 这类组件在连续尺寸变化下会抛异常崩在宿主进程里。
        // 松手后由 commitFloatingGeometry() 统一上报一次。
    }

    /** 松手结算：把像素尺寸回写成网格跨度与落位，下次按网格显示时保持一致。 */
    private void commitFloatingGeometry(DesktopItem item) {
        floatingResizeStarts.remove(item.appWidgetId);

        WindowManager.LayoutParams lp = floatingParams.get(item.appWidgetId);
        if(lp == null) return;

        DisplayInfo screen = U.getScreenInfo(context);
        int areaWidth = Math.max(1, screen.width);
        int areaHeight = Math.max(1, screen.height);
        // 坐标按真实屏幕兜底；网格换算仍按叠加桌面窗口
        lp.x = Math.max(0, Math.min(lp.x, areaWidth - lp.width));
        lp.y = Math.max(0, Math.min(lp.y, areaHeight - lp.height));

        int desktopWidth = Math.max(1, params.width);
        int desktopHeight = Math.max(1, params.height);
        int cellWidth = Math.max(1, desktopWidth / Math.max(1, columns));
        int cellHeight = Math.max(1, desktopHeight / Math.max(1, rows));
        int insetTotal = dp(FLOATING_CONTENT_INSET_DP) * 2;
        int contentWidth = Math.max(1, lp.width - insetTotal);
        int contentHeight = Math.max(1, lp.height - insetTotal);

        // rc6: span 必须收敛到桌面网格范围内。悬浮窗在屏幕像素坐标下 resize，
        // 内容宽度可能远超桌面窗口单格宽度；若 spanX > columns，rebuildPages 里
        // addWidgetCell 的 GridLayout.spec(column, spanX) 会越界抛异常（resize 崩溃根因）。
        item.spanX = Math.max(1, Math.min(columns,
                FloatingWidgetMetrics.spanForSize(contentWidth, cellWidth)));
        item.spanY = Math.max(1, Math.min(rows,
                FloatingWidgetMetrics.spanForSize(contentHeight, cellHeight)));
        item.column = DesktopLayout.clampColumn(lp.x - params.leftMargin, desktopWidth,
                Math.max(1, columns - item.spanX + 1));
        item.row = DesktopLayout.clampRow(lp.y - params.bottomMargin, desktopHeight,
                Math.max(1, rows - item.spanY + 1));
        persistDesktop();

        // 缩放全程不碰 provider，松手才通知一次，避免 RemoteViews 连续重排
        updateWidgetSizePx(widgetViews.get(item.appWidgetId), item.appWidgetId,
                contentWidth, contentHeight);
    }

    /**
     * 用窗口真实像素尺寸通知 provider。这是解决「widget 内容与窗口之间大片空白」的关键：
     * 窗口高度 == provider 期望高度，内容铺满窗口，不再出现被整格拉伸的留白。
     *
     * <p>带两层保护：</p>
     * <ul>
     *   <li>尺寸小于 8dp 的变化直接跳过——拖边缘时每帧都在变，但 provider 没必要为此重排；</li>
     *   <li>参数按 dp 计算并被 {@code max(1, ...)} 夹住，{@code updateAppWidgetSize}
     *       收到 0 或负数会抛 {@link IllegalArgumentException}，在部分 ROM 上直接崩进程。</li>
     * </ul>
     */
    private void updateWidgetSizePx(AppWidgetHostView hostView, int appWidgetId,
                                    int widthPx, int heightPx) {
        if(hostView == null || widthPx <= 0 || heightPx <= 0) return;

        float density = context.getResources().getDisplayMetrics().density;
        int widthDp = Math.max(1, WidgetSizeOption.pxToDp(widthPx, density));
        int heightDp = Math.max(1, WidgetSizeOption.pxToDp(heightPx, density));

        int[] last = lastReportedSize.get(appWidgetId);
        if(last != null && Math.abs(last[0] - widthDp) < 8 && Math.abs(last[1] - heightDp) < 8) {
            return;
        }
        lastReportedSize.put(appWidgetId, new int[]{widthDp, heightDp});

        try {
            hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp);
        } catch (RuntimeException ignored) {}
    }

    /* ------------------------------------------------------------------
     * WindowManager 安全封装：窗口可能已被系统回收（切后台、token 失效、ROM 清理），
     * 任何一次 updateViewLayout / removeView 抛异常都不该让整个进程崩掉。
     * ------------------------------------------------------------------ */

    private void safeUpdateLayout(WindowManager windowManager, View view,
                                  WindowManager.LayoutParams lp) {
        if(windowManager == null || view == null || lp == null) return;
        if(lp.width <= 0 || lp.height <= 0) return;
        try {
            windowManager.updateViewLayout(view, lp);
        } catch (RuntimeException ignored) {}
    }

    private void safeRemoveView(WindowManager windowManager, View view) {
        if(windowManager == null || view == null) return;
        try {
            windowManager.removeView(view);
        } catch (RuntimeException ignored) {}
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** 窗口像素 → widget 内容像素（扣掉 content 四周留白）。 */
    private int contentWidthPx(int windowWidthPx) {
        return Math.max(1, windowWidthPx - dp(FLOATING_CONTENT_INSET_DP) * 2);
    }

    private int contentHeightPx(int windowHeightPx) {
        return Math.max(1, windowHeightPx - dp(FLOATING_CONTENT_INSET_DP) * 2);
    }

    /** 收起态胶囊宽度：露出幅度取偏好值，但不宽于 widget 本身。 */
    private int handleWidthPx(int expandedWidth) {
        return handleWidthPx(expandedWidth, null);
    }

    /**
     * rc7: 仅在类别配置表确有覆盖时返回覆盖值；未覆盖返回 -1，让 applyOrbStyle 实时读全局。
     * rc6 把 global 当默认值返回，等于把全局半径固化进 shell 缓存，用户改全局半径后不生效。
     */
    private int orbRadiusOverrideDp(DesktopItem item) {
        if(item == null) return -1;
        Integer override = U.getWidgetOverrideIntPref(context,
                WidgetAppearanceOverride.PARAM_RADIUS,
                item.componentName, item.label);
        return override == null ? -1 : override;
    }

    /**
     * rc6: 按组件类别取露出幅度——配置表里有覆盖就用覆盖值，否则用全局。
     * 例如搜索框露出幅度调大、播放器调小。
     */
    private int handleWidthPx(int expandedWidth, DesktopItem item) {
        int exposeDp = floatingHandleExposeDp;
        if(item != null) {
            exposeDp = U.getEffectiveWidgetIntPref(context,
                    WidgetAppearanceOverride.PARAM_EXPOSE,
                    item.componentName, item.label, floatingHandleExposeDp);
        }
        int handle = dp(Math.max(1, exposeDp));
        return Math.max(1, Math.min(Math.max(1, expandedWidth), handle));
    }

    /** 收起态胶囊高度：细长条，上限沿用 FloatingWidgetMetrics 的 96dp。 */
    private int handleHeightPx(int expandedHeight) {
        int max = dp(FloatingWidgetMetrics.EDGE_HANDLE_MAX_HEIGHT_DP);
        return Math.max(1, Math.min(Math.max(1, expandedHeight), max));
    }

    private void detachAllFloatingWidgets() {
        detachFloatingWidgets(false);
    }

    /**
     * @param onlyNonPinned true 时只移除非常驻的悬浮窗（保留常驻项）
     */
    private void detachFloatingWidgets(boolean onlyNonPinned) {
        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(windowManager == null) return;

        for(Map.Entry<Integer, WindowManager.LayoutParams> entry : floatingParams.entrySet()) {
            DesktopItem item = desktop.findWidget(entry.getKey());
            if(onlyNonPinned && item != null && item.pinned) continue;

            FloatingWidgetView view = floatingViews.get(entry.getKey());
            if(view != null) {
                view.clearWidget();
                safeRemoveView(windowManager, view);
            }
        }

        if(onlyNonPinned) {
            Iterator<Map.Entry<Integer, WindowManager.LayoutParams>> it =
                    floatingParams.entrySet().iterator();
            while(it.hasNext()) {
                int widgetId = it.next().getKey();
                DesktopItem item = desktop.findWidget(widgetId);
                if(item == null || !item.pinned) {
                    floatingViews.remove(widgetId);
                    it.remove();
                }
            }
        } else {
            floatingParams.clear();
            floatingViews.clear();
        }
        floatingResizeStarts.clear();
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

    private void buildIndicator(int pageCount) {
        indicator.removeAllViews();
        if(pageCount <= 1) return;

        int size = Math.round(7 * context.getResources().getDisplayMetrics().density);
        int margin = Math.round(4 * context.getResources().getDisplayMetrics().density);

        for(int i = 0; i < pageCount; i++) {
            View dot = new View(context);
            dot.setBackgroundResource(R.drawable.tb_desktop_dot);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(lp);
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
        for(AppEntry entry : allApps)
            if(entry.getComponentName().equals(componentName)) return entry;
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
            dock.addView(icon, new LinearLayout.LayoutParams(
                    iconSize + padding * 2, iconSize + padding * 2));
        }
    }

    private void persistDock() {
        StringBuilder builder = new StringBuilder();
        for(String component : dockEntries) {
            if(builder.length() > 0) builder.append(DOCK_SEPARATOR);
            builder.append(component);
        }
        U.getSharedPreferences(context).edit()
                .putString(PREF_DESKTOP_DOCK_APPS, builder.toString()).apply();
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

    private void showAppMenu(View anchor, final AppEntry entry, final boolean fromDrawer) {
        dismissMenu();

        final FrameLayout layer = new FrameLayout(context);
        layer.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        layer.setOnClickListener(v -> dismissMenu());

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getResources().getColor(R.color.tb_start_menu_background_dark));
        background.setCornerRadius(18 * context.getResources().getDisplayMetrics().density);
        card.setBackground(background);
        int padding = Math.round(8 * context.getResources().getDisplayMetrics().density);
        card.setPadding(padding, padding, padding, padding);

        if(fromDrawer || isOnDesktop(entry)) {
            card.addView(createMenuItem(
                    isOnDesktop(entry)
                            ? R.string.tb_desktop_remove_from_desktop
                            : R.string.tb_desktop_add_to_desktop,
                    v -> {
                        if(isOnDesktop(entry)) removeFromDesktop(entry);
                        else addToDesktop(entry);
                        dismissMenu();
                    }
            ));
        }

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

    private boolean isOnDesktop(AppEntry entry) {
        for(DesktopItem item : desktop.getItems())
            if(!item.isWidget() && entry.getComponentName().equals(item.componentName)) return true;
        return false;
    }

    private void addToDesktop(AppEntry entry) {
        DesktopItem placed = desktop.addAuto(
                DesktopItem.app(entry.getComponentName(), entry.getLabel(), 0, 0, 0));
        if(placed == null) return;
        persistDesktop();
        rebuildPages();
    }

    private void removeFromDesktop(AppEntry entry) {
        desktop.removeComponent(entry.getComponentName());
        persistDesktop();
        rebuildPages();
    }

    /**
     * 组件长按菜单。菜单放在<b>独立的 overlay 窗口</b>里，而不是叠加桌面的 root 上：
     * 悬浮小部件是独立窗口，桌面关掉以后 root 已经不在 WindowManager 上了，
     * 菜单若还挂在 root 上就会"点长按没反应"。独立窗口保证任何时候都能弹出。
     */
    private void showWidgetMenu(View anchor, final DesktopItem item) {
        dismissMenu();
        final float density = context.getResources().getDisplayMetrics().density;

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(context.getResources().getColor(R.color.tb_start_menu_background_dark));
        background.setCornerRadius(18 * density);
        card.setBackground(background);
        int padding = Math.round(8 * density);
        card.setPadding(padding, padding, padding, padding);

        // 尺寸调节不再走菜单：可调组件直接拖边缘缩放，不可调的保持固定

        if(item.isFloating()) {
            card.addView(createMenuItem(
                    item.pinned ? R.string.tb_widget_unpin : R.string.tb_widget_pin,
                    v -> {
                        dismissMenu();
                        item.pinned = !item.pinned;
                        persistDesktop();
                    }
            ));

            card.addView(createMenuItem(R.string.tb_widget_stop_floating, v -> {
                dismissMenu();
                item.floating = false;
                item.collapsed = false;
                persistDesktop();
                syncFloatingWidgets();
                if(shown) rebuildPages();
            }));
        } else {
            card.addView(createMenuItem(R.string.tb_widget_make_floating, v -> {
                dismissMenu();
                item.floating = true;
                persistDesktop();
                syncFloatingWidgets();
                if(shown) rebuildPages();
            }));
        }

        card.addView(createMenuItem(R.string.tb_remove_widget, v -> {
            dismissMenu();
            removeWidget(item);
        }));

        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if(windowManager == null) return;

        DisplayInfo display = U.getDisplayInfo(context);
        int cardWidth = Math.round(200 * density);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                cardWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                U.getOverlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;

        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        lp.x = Math.max(0, Math.min(location[0], display.width - cardWidth));
        lp.y = Math.max(0, Math.min(location[1] + anchor.getHeight() + dp(6),
                display.height - dp(200)));

        card.setOnTouchListener((v, event) -> {
            if(event.getAction() == MotionEvent.ACTION_OUTSIDE) {
                dismissMenu();
                return true;
            }
            return false;
        });

        try {
            windowManager.addView(card, lp);
            menuWindowView = card;
        } catch (Exception ignored) {}
    }

    private void toggleWidgetFloating(DesktopItem item) {
        item.floating = !item.floating;
        persistDesktop();
        rebuildPages();
    }

    private void removeWidget(DesktopItem item) {
        detachFloatingWidget(item.appWidgetId);
        desktop.removeWidget(item.appWidgetId);
        widgetViews.remove(item.appWidgetId);
        try {
            widgetHost.deleteAppWidgetId(item.appWidgetId);
        } catch (RuntimeException ignored) {}
        persistDesktop();
        rebuildPages();
    }

    private void detachFloatingWidget(int appWidgetId) {
        floatingResizeStarts.remove(appWidgetId);
        floatingDragStarts.remove(appWidgetId);
        lastReportedSize.remove(appWidgetId);

        WindowManager.LayoutParams wmParams = floatingParams.remove(appWidgetId);
        FloatingWidgetView shell = floatingViews.remove(appWidgetId);
        if(wmParams == null && shell == null) return;

        WindowManager windowManager =
                (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);

        if(shell != null) {
            // 先把 widget 从外壳里摘出来再移除窗口：窗口没了还留着子 View，
            // 会让下一次 createWidgetView() 拿到一个挂在「已脱离窗口」的父容器上的视图。
            shell.clearWidget();
            shell.setActions(null);
            safeRemoveView(windowManager, shell);
        }
    }

    private View createMenuItem(int titleRes, View.OnClickListener listener) {
        return createMenuItem(context.getText(titleRes), listener);
    }

    private View createMenuItem(CharSequence title, View.OnClickListener listener) {
        TextView item = new TextView(context);
        item.setText(title);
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

        if(menuWindowView != null) {
            WindowManager windowManager =
                    (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            safeRemoveView(windowManager, menuWindowView);
            menuWindowView = null;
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

    private void launchApp(AppEntry entry, View source) {
        hideDesktop();
        U.launchApp(context, entry, null, false, false, source);
    }

    private void openWidgetPicker() {
        // 叠加桌面是 SYSTEM_ALERT_WINDOW，会盖在普通 Activity 上。
        // 打开选择器前先把桌面窗口移除，等 picker 关闭再恢复，避免"被叠加桌面挡住"。
        Intent intent = new Intent(context, DesktopWidgetActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(EXTRA_CELL_ID, pager.getCurrentPage());
        intent.putExtra(EXTRA_ROW, 0);
        intent.putExtra(EXTRA_COLUMN, 0);
        try {
            temporarilyHideDesktop();
            context.startActivity(intent);
            U.sendBroadcast(context, ACTION_TEMP_HIDE_TASKBAR);
        } catch (ActivityNotFoundException ignored) {
            restoreDesktopAfterPicker();
            restoreTaskbarAfterPicker();
        }
    }

    /**
     * 打开 picker 前把任务栏临时收起了（否则会被 picker 挡住），
     * 关闭后必须显式叫回来。以前只恢复桌面、不恢复任务栏，
     * 用户看到的就是「任务栏自己消失了，怎么点都不出来」。
     */
    private void restoreTaskbarAfterPicker() {
        U.sendBroadcast(context, ACTION_TEMP_SHOW_TASKBAR);
    }

    /** 只移除窗口，不销毁桌面状态，供打开 picker / 配置小部件时调用。 */
    private void temporarilyHideDesktop() {
        dismissMenu();
        hideKeyboard();
        // picker 是普通 Activity，会被 overlay 盖住，所以临时摘掉所有悬浮窗；
        // picker 关闭后 restoreDesktopAfterPicker() 会重新同步回来
        detachFloatingWidgets(false);
        if(attached && host != null && root != null) {
            try { host.removeView(root); }
            catch (IllegalArgumentException ignored) {}
            attached = false;
        }
        if(root != null) root.setVisibility(View.GONE);
    }

    private void restoreDesktopAfterPicker() {
        // rc5: 先无条件重建悬浮窗。picker 打开期间桌面若被外部隐藏（shown=false），
        // 原先的早退会让已被摘掉的悬浮 widget 永久丢失；悬浮窗是独立窗口，与桌面
        // 是否显示无关，必须始终恢复。rc6: 保留真实坐标，避免恢复时组件跑回桌面范围内。
        syncFloatingWidgets(true);

        if(root == null || !shown || attached || host == null) return;
        try {
            host.addView(root, params);
            attached = true;
            root.setVisibility(View.VISIBLE);
            root.setAlpha(1f);
            rebuildPages();
        } catch (RuntimeException ignored) {}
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

        columns = Math.max(3, Math.min(8, U.getIntPrefWithDefault(context, PREF_DASHBOARD_WIDTH)));
        rows = Math.max(2, Math.min(6, U.getIntPrefWithDefault(context, PREF_DASHBOARD_HEIGHT)));
        drawerMode = U.getSharedPreferences(context).getBoolean(PREF_DESKTOP_DRAWER_MODE, true);
        showingDrawer = !drawerMode;

        applyBackground();
        // 每次打开都从「非调整」状态开始，避免上次退出时留着一圈手柄
        setWindowAdjusting(false);
        loadDesktopItems();
        loadDock();
        rebuildPages();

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

        startForegroundWatch();
    }

    /**
     * 桌面显示期间盯住前台 Activity：有人在小组件里点开链接、或从通知栏切走，
     * 立刻把桌面收起来。数据源见 {@link ForegroundMonitor}（无障碍实时 + 使用情况轮询）。
     */
    private void startForegroundWatch() {
        if(foregroundMonitor == null) foregroundMonitor = new ForegroundMonitor(context);
        foregroundMonitor.start((packageName, className) -> hideDesktop());
    }

    private void stopForegroundWatch() {
        if(foregroundMonitor != null) foregroundMonitor.stop();
    }

    private void hideDesktop() {
        if(root == null || !shown) return;

        shown = false;
        stopForegroundWatch();
        // 视频壁纸在窗口移除后没有 surface，继续解码只是白耗电
        releaseWallpaperPlayer();
        dismissMenu();
        hideKeyboard();
        // 悬浮小部件是独立窗口，关闭桌面不销毁它们（用户显式停止悬浮才移除）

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
                            try { host.removeView(root); }
                            catch (IllegalArgumentException ignored) {}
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
            detachAllFloatingWidgets();
            if(attached) {
                try { host.removeView(root); } catch (IllegalArgumentException ignored) {}
            }
            root = null;
            attached = false;

            if(U.canDrawOverlays(context)) drawDesktop(host);
            else {
                U.getSharedPreferences(context).edit().putBoolean(PREF_TASKBAR_ACTIVE, false).apply();
                host.terminate();
            }
        }
    }

    @Override
    public void onDestroyHost(UIHost host) {
        stopForegroundWatch();
        recycleWallpaperBitmap();
        releaseWallpaperPlayer();
        dismissMenu();
        detachAllFloatingWidgets();

        if(root != null && attached) {
            try { host.removeView(root); } catch (IllegalArgumentException ignored) {}
        }

        root = null;
        attached = false;
        shown = false;

        if(widgetHost != null) {
            try { widgetHost.stopListening(); } catch (RuntimeException ignored) {}
        }
        widgetViews.clear();

        U.unregisterReceiver(context, toggleReceiver);
        U.unregisterReceiver(context, hideReceiver);
        U.unregisterReceiver(context, backgroundReceiver);
        U.unregisterReceiver(context, clockReceiver);
        U.unregisterReceiver(context, floatingAppearanceReceiver);
        if(dateChangedRegistered) {
            try { context.unregisterReceiver(dateChangedReceiver); }
            catch (IllegalArgumentException ignored) {}
            dateChangedRegistered = false;
        }
        U.unregisterReceiver(context, addWidgetReceiver);
        U.unregisterReceiver(context, pickerClosedReceiver);
        U.unregisterReceiver(context, addToDesktopReceiver);

        if(packageReceiverRegistered) {
            try { context.unregisterReceiver(packageReceiver); }
            catch (IllegalArgumentException ignored) {}
            packageReceiverRegistered = false;
        }

        DashboardHelper.getInstance().setDashboardOpen(false);
        U.sendBroadcast(context, ACTION_DASHBOARD_DISAPPEARING);

        if(appsLoaded) iconCache.clear();
    }
}
