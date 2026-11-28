/* Copyright 2020 Braden Farmer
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

public class Constants {

    private Constants() {}

    // Intent actions

    public static final String ACTION_ACCESSIBILITY_ACTION = "org.mrjiang32.farmerbb.taskbar.ACCESSIBILITY_ACTION";
    public static final String ACTION_ADD_WIDGET_COMPLETED = "org.mrjiang32.farmerbb.taskbar.ADD_WIDGET_COMPLETED";
    public static final String ACTION_DESKTOP_PICKER_CLOSED = "org.mrjiang32.farmerbb.taskbar.DESKTOP_PICKER_CLOSED";
    /** rc5: 设置页改了时钟/日期偏好后，正在显示的桌面立即刷新。 */
    public static final String ACTION_REFRESH_DESKTOP_CLOCK = "org.mrjiang32.farmerbb.taskbar.REFRESH_DESKTOP_CLOCK";
    /** rc6: 外观页改了控制球/把手偏好后，立即重绘所有悬浮窗（无需重启 taskbar）。 */
    public static final String ACTION_REFRESH_FLOATING_APPEARANCE =
            "org.mrjiang32.farmerbb.taskbar.REFRESH_FLOATING_APPEARANCE";
    public static final String ACTION_ADD_WIDGET_REQUESTED = "org.mrjiang32.farmerbb.taskbar.ADD_WIDGET_REQUESTED";
    public static final String ACTION_ADD_TO_DESKTOP = "org.mrjiang32.farmerbb.taskbar.ADD_TO_DESKTOP";
    public static final String ACTION_CONTEXT_MENU_APPEARING = "org.mrjiang32.farmerbb.taskbar.CONTEXT_MENU_APPEARING";
    public static final String ACTION_CONTEXT_MENU_DISAPPEARING = "org.mrjiang32.farmerbb.taskbar.CONTEXT_MENU_DISAPPEARING";
    public static final String ACTION_DASHBOARD_APPEARING = "org.mrjiang32.farmerbb.taskbar.DASHBOARD_APPEARING";
    public static final String ACTION_DASHBOARD_DISAPPEARING = "org.mrjiang32.farmerbb.taskbar.DASHBOARD_DISAPPEARING";
    public static final String ACTION_ENTER_ICON_ARRANGE_MODE = "org.mrjiang32.farmerbb.taskbar.ENTER_ICON_ARRANGE_MODE";
    public static final String ACTION_FINISH_DIM_SCREEN_ACTIVITY = "org.mrjiang32.farmerbb.taskbar.FINISH_DIM_SCREEN_ACTIVITY";
    public static final String ACTION_FINISH_FREEFORM_ACTIVITY = "org.mrjiang32.farmerbb.taskbar.FINISH_FREEFORM_ACTIVITY";
    public static final String ACTION_FORCE_TASKBAR_RESTART = "org.mrjiang32.farmerbb.taskbar.FORCE_TASKBAR_RESTART";
    /** 无障碍服务上报的前台窗口变化，供叠加桌面判断「是否该收起了」。 */
    public static final String ACTION_FOREGROUND_PACKAGE = "org.mrjiang32.farmerbb.taskbar.FOREGROUND_PACKAGE";
    public static final String ACTION_FREEFORM_PREF_CHANGED = "org.mrjiang32.farmerbb.taskbar.FREEFORM_PREF_CHANGED";
    public static final String ACTION_HIDE_CONTEXT_MENU = "org.mrjiang32.farmerbb.taskbar.HIDE_CONTEXT_MENU";
    public static final String ACTION_HIDE_DASHBOARD = "org.mrjiang32.farmerbb.taskbar.HIDE_DASHBOARD";
    public static final String ACTION_HIDE_START_MENU = "org.mrjiang32.farmerbb.taskbar.HIDE_START_MENU";
    public static final String ACTION_HIDE_START_MENU_NO_RESET = "org.mrjiang32.farmerbb.taskbar.HIDE_START_MENU_NO_RESET";
    public static final String ACTION_HIDE_START_MENU_SPACE = "org.mrjiang32.farmerbb.taskbar.HIDE_START_MENU_SPACE";
    public static final String ACTION_HIDE_TASKBAR = "org.mrjiang32.farmerbb.taskbar.HIDE_TASKBAR";
    public static final String ACTION_IMPORT_FINISHED = "org.mrjiang32.farmerbb.taskbar.IMPORT_FINISHED";
    public static final String ACTION_KILL_HOME_ACTIVITY = "org.mrjiang32.farmerbb.taskbar.KILL_HOME_ACTIVITY";
    public static final String ACTION_LAUNCHER_PREF_CHANGED = "org.mrjiang32.farmerbb.taskbar.LAUNCHER_PREF_CHANGED";
    public static final String ACTION_NOTIFICATION_COUNT_CHANGED = "org.mrjiang32.farmerbb.taskbar.NOTIFICATION_COUNT_CHANGED";
    public static final String ACTION_QUIT = "org.mrjiang32.farmerbb.taskbar.QUIT";
    public static final String ACTION_RECEIVE_SETTINGS = "org.mrjiang32.farmerbb.taskbar.RECEIVE_SETTINGS";
    public static final String ACTION_REFRESH_DESKTOP_ICONS = "org.mrjiang32.farmerbb.taskbar.REFRESH_DESKTOP_ICONS";
    public static final String ACTION_REMOVE_DESKTOP_WALLPAPER = "org.mrjiang32.farmerbb.taskbar.REMOVE_DESKTOP_WALLPAPER";
    public static final String ACTION_REMOVE_WIDGET_COMPLETED = "org.mrjiang32.farmerbb.taskbar.REMOVE_WIDGET_COMPLETED";
    public static final String ACTION_REMOVE_WIDGET_REQUESTED = "org.mrjiang32.farmerbb.taskbar.REMOVE_WIDGET_REQUESTED";
    public static final String ACTION_REQUEST_NOTIFICATION_COUNT = "org.mrjiang32.farmerbb.taskbar.REQUEST_NOTIFICATION_COUNT";
    public static final String ACTION_RESET_START_MENU = "org.mrjiang32.farmerbb.taskbar.RESET_START_MENU";
    public static final String ACTION_RESTART = "org.mrjiang32.farmerbb.taskbar.RESTART";
    public static final String ACTION_SEND_SETTINGS = "org.mrjiang32.farmerbb.taskbar.SEND_SETTINGS";
    public static final String ACTION_SHOW_HIDE_TASKBAR = "org.mrjiang32.farmerbb.taskbar.SHOW_HIDE_TASKBAR";
    public static final String ACTION_SHOW_START_MENU_SPACE = "org.mrjiang32.farmerbb.taskbar.SHOW_START_MENU_SPACE";
    public static final String ACTION_SHOW_TASKBAR = "org.mrjiang32.farmerbb.taskbar.SHOW_TASKBAR";
    public static final String ACTION_SORT_DESKTOP_ICONS = "org.mrjiang32.farmerbb.taskbar.SORT_DESKTOP_ICONS";
    public static final String ACTION_START = "org.mrjiang32.farmerbb.taskbar.START";
    public static final String ACTION_START_MENU_APPEARING = "org.mrjiang32.farmerbb.taskbar.START_MENU_APPEARING";
    public static final String ACTION_START_MENU_DISAPPEARING = "org.mrjiang32.farmerbb.taskbar.START_MENU_DISAPPEARING";
    public static final String ACTION_TEMP_HIDE_TASKBAR = "org.mrjiang32.farmerbb.taskbar.TEMP_HIDE_TASKBAR";
    public static final String ACTION_TEMP_SHOW_TASKBAR = "org.mrjiang32.farmerbb.taskbar.TEMP_SHOW_TASKBAR";
    public static final String ACTION_TOGGLE_DASHBOARD = "org.mrjiang32.farmerbb.taskbar.TOGGLE_DASHBOARD";
    public static final String ACTION_TOGGLE_FREEFORM_MODE = "org.mrjiang32.farmerbb.taskbar.TOGGLE_FREEFORM_MODE";
    public static final String ACTION_TOGGLE_START_MENU = "org.mrjiang32.farmerbb.taskbar.TOGGLE_START_MENU";
    public static final String ACTION_TOUCH_ABSORBER_STATE_CHANGED = "org.mrjiang32.farmerbb.taskbar.TOUCH_ABSORBER_STATE_CHANGED";
    public static final String ACTION_UNDIM_SCREEN = "org.mrjiang32.farmerbb.taskbar.ACTION_UNDIM_SCREEN";
    public static final String ACTION_UPDATE_FREEFORM_CHECKBOX = "org.mrjiang32.farmerbb.taskbar.UPDATE_FREEFORM_CHECKBOX";
    public static final String ACTION_UPDATE_HOME_SCREEN_MARGINS = "org.mrjiang32.farmerbb.taskbar.UPDATE_HOME_SCREEN_MARGINS";
    public static final String ACTION_UPDATE_SWITCH = "org.mrjiang32.farmerbb.taskbar.UPDATE_SWITCH";
    public static final String ACTION_WALLPAPER_CHANGE_REQUESTED = "org.mrjiang32.farmerbb.taskbar.WALLPAPER_CHANGE_REQUESTED";
    /** 设置页选完壁纸/颜色后通知叠加桌面立即重绘背景。 */
    public static final String ACTION_REFRESH_DESKTOP_BACKGROUND = "org.mrjiang32.farmerbb.taskbar.REFRESH_DESKTOP_BACKGROUND";

    // SharedPreference keys

    public static final String PREF_ABOUT = "about";
    public static final String PREF_ACCENT_COLOR = "accent_color";
    public static final String PREF_ACCENT_COLOR_PREF = "accent_color_pref";
    public static final String PREF_ADDITIONAL_SETTINGS = "additional_settings";
    public static final String PREF_ADD_ICON_TO_DESKTOP = "add_icon_to_desktop";
    public static final String PREF_ADD_TO_OVERLAY_DESKTOP = "add_to_overlay_desktop";
    public static final String PREF_ADD_SHORTCUT = "add_shortcut";
    public static final String PREF_ALT_BUTTON_CONFIG = "alt_button_config";
    public static final String PREF_ANCHOR = "anchor";
    public static final String PREF_ANDROID_X86_PREFS = "android_x86_prefs";
    public static final String PREF_APP_DRAWER_ICON = "app_drawer_icon";
    public static final String PREF_APP_INFO = "app_info";
    public static final String PREF_APP_SHORTCUTS = "app_shortcuts";
    public static final String PREF_ARRANGE_ICONS = "arrange_icons";
    public static final String PREF_AUTO_HIDE_NAVBAR = "auto_hide_navbar";
    public static final String PREF_AUTO_HIDE_NAVBAR_CATEGORY = "auto_hide_navbar_category";
    public static final String PREF_AUTO_HIDE_NAVBAR_DESKTOP_MODE = "auto_hide_navbar_desktop_mode";
    public static final String PREF_BACKGROUND_TINT = "background_tint";
    public static final String PREF_BACKGROUND_TINT_PREF = "background_tint_pref";
    public static final String PREF_BACKUP_SETTINGS = "backup_settings";
    public static final String PREF_BLACKLIST = "blacklist";
    public static final String PREF_BLISS_OS_PREFS = "bliss_os_prefs";
    public static final String PREF_BLOCK_APP = "block_app";
    public static final String PREF_BUTTON_BACK = "button_back";
    public static final String PREF_BUTTON_HOME = "button_home";
    public static final String PREF_BUTTON_RECENTS = "button_recents";
    public static final String PREF_CENTERED_ICONS = "centered_icons";
    public static final String PREF_CHANGE_WALLPAPER = "change_wallpaper";
    public static final String PREF_CHANGE_WALLPAPER_DESKTOP = "change_wallpaper_desktop";
    public static final String PREF_CHANGE_WALLPAPER_GLOBAL = "change_wallpaper_global";
    public static final String PREF_CHROME_OS_CONTEXT_MENU_FIX = "chrome_os_context_menu_fix";
    public static final String PREF_CLEAR_PINNED_APPS = "clear_pinned_apps";
    public static final String PREF_COLLAPSED = "collapsed";
    public static final String PREF_DASHBOARD = "dashboard";
    public static final String PREF_DASHBOARD_GRID_SIZE = "dashboard_grid_size";
    public static final String PREF_DASHBOARD_HEIGHT = "dashboard_height";
    public static final String PREF_DASHBOARD_RESET = "dashboard_reset";
    public static final String PREF_DASHBOARD_TUTORIAL_SHOWN = "dashboard_tutorial_shown";
    public static final String PREF_DASHBOARD_WIDGET_PLACEHOLDER_SUFFIX = "_placeholder";
    public static final String PREF_DASHBOARD_WIDGET_PREFIX = "dashboard_widget_";
    public static final String PREF_DASHBOARD_WIDGET_PROVIDER_SUFFIX = "_provider";
    public static final String PREF_DASHBOARD_WIDGET_SHORTCUT_SUFFIX = "_shortcut";
    public static final String PREF_DASHBOARD_WIDTH = "dashboard_width";
    public static final String PREF_DESKTOP_DOCK_APPS = "desktop_dock_apps";
    public static final String PREF_DESKTOP_BACKGROUND = "desktop_background";
    public static final String PREF_DESKTOP_BACKGROUND_URI = "desktop_background_uri";
    public static final String PREF_DESKTOP_BACKGROUND_FILE = "desktop_background_file";
    public static final String PREF_DESKTOP_CLOCK = "desktop_clock";
    public static final String PREF_DESKTOP_WIDGET_BAR_TIMEOUT = "desktop_widget_bar_timeout";
    /** rc5: 桌面日期开关（与时钟独立）与日期格式（short/medium/long/full）。 */
    public static final String PREF_DESKTOP_DATE = "desktop_date";
    public static final String PREF_DESKTOP_DATE_FORMAT = "desktop_date_format";
    public static final String PREF_ACCESSIBILITY_KEEPALIVE = "accessibility_keepalive";
    public static final String PREF_SHIZUKU_PRIVILEGES = "shizuku_privileges";
    public static final String PREF_USAGE_ACCESS = "usage_access";
    public static final String PREF_CRASH_LOG = "crash_log";
    public static final String PREF_CRASH_REPORT = "crash_report";

    /** 叠加桌面自定义窗口（dp）：宽/高为 0 表示铺满，x/y 为 -1 表示沿用默认位置。 */
    public static final String PREF_DESKTOP_WINDOW_WIDTH = "desktop_window_width";
    public static final String PREF_DESKTOP_WINDOW_HEIGHT = "desktop_window_height";
    public static final String PREF_DESKTOP_WINDOW_X = "desktop_window_x";
    public static final String PREF_DESKTOP_WINDOW_Y = "desktop_window_y";
    public static final String PREF_DESKTOP_DRAWER_MODE = "desktop_drawer_mode";
    public static final String PREF_DESKTOP_ITEMS = "desktop_items";
    public static final String PREF_DESKTOP_WIDGET_HOST_ID = "desktop_widget_host_id";
    public static final String PREF_DEFAULT_NULL = "null";
    public static final String PREF_DESKTOP_ICONS = "desktop_icons";
    public static final String PREF_DESKTOP_MODE = "desktop_mode";
    public static final String PREF_DESKTOP_MODE_IME_FIX = "desktop_mode_ime_fix";
    public static final String PREF_DIM_SCREEN = "dim_screen";
    public static final String PREF_DISABLE_ANIMATIONS = "disable_animations";
    public static final String PREF_DISABLE_SCROLLING_LIST = "disable_scrolling_list";
    public static final String PREF_DISPLAY_DENSITY = "display_density";
    public static final String PREF_DONATE = "donate";
    public static final String PREF_DONT_SHOW_DOUBLE_TAP_DIALOG = "dont_show_double_tap_dialog";
    public static final String PREF_DONT_SHOW_UNINSTALL_DIALOG = "dont_show_uninstall_dialog";
    public static final String PREF_DONT_STOP_DASHBOARD = "dont_stop_dashboard";
    public static final String PREF_DOUBLE_TAP_DIALOG_SHOWN = "double_tap_dialog_shown";
    public static final String PREF_DOUBLE_TAP_TO_SLEEP = "double_tap_to_sleep";
    public static final String PREF_ENABLE_ADDITIONAL_SETTINGS = "enable_additional_settings";
    public static final String PREF_ENABLE_RECENTS = "enable_recents";
    public static final String PREF_FILE_MANAGER = "file_manager";
    public static final String PREF_FIRST_RUN = "first_run";
    public static final String PREF_FORCE_NEW_WINDOW = "force_new_window";
    public static final String PREF_FREEFORM_HACK = "freeform_hack";
    public static final String PREF_FREEFORM_HACK_OVERRIDE = "freeform_hack_override";
    public static final String PREF_FULL_LENGTH = "full_length";
    public static final String PREF_GRIP_REJECTION_TOAST_SHOWN = "grip_rejection_toast_shown";
    public static final String PREF_HAS_CAPTION = "has_caption";
    public static final String PREF_HEADER = "header";
    public static final String PREF_HIDE_DONATE = "hide_donate";
    public static final String PREF_HIDE_FOREGROUND = "hide_foreground";
    public static final String PREF_HIDE_ICON_LABELS = "hide_icon_labels";
    public static final String PREF_HIDE_TASKBAR = "hide_taskbar";
    public static final String PREF_HIDE_WHEN_KEYBOARD_SHOWN = "hide_when_keyboard_shown";
    public static final String PREF_HSL_ID = "hsl_id";
    public static final String PREF_HSL_NAME = "hsl_name";
    public static final String PREF_ICON_PACK = "icon_pack";
    public static final String PREF_ICON_PACK_LIST = "icon_pack_list";
    public static final String PREF_ICON_PACK_USE_MASK = "icon_pack_use_mask";
    public static final String PREF_INVISIBLE_BUTTON = "invisible_button";
    public static final String PREF_IS_HIDDEN = "is_hidden";
    public static final String PREF_IS_RESTARTING = "is_restarting";
    public static final String PREF_KEYBOARD_SHORTCUT = "keyboard_shortcut";
    public static final String PREF_LAUNCHER = "launcher";
    public static final String PREF_LAUNCH_GAMES_FULLSCREEN = "launch_games_fullscreen";
    public static final String PREF_LOCK_DEVICE = "lock_device";
    public static final String PREF_MANAGE_APP_DATA = "manage_app_data";
    public static final String PREF_MAX_NUM_OF_RECENTS = "max_num_of_recents";
    public static final String PREF_NAVIGATION_BAR_BUTTONS = "navigation_bar_buttons";
    public static final String PREF_NOTIFICATION_COUNT = "notification_count";
    public static final String PREF_NOTIFICATION_SETTINGS = "notification_settings";
    public static final String PREF_OPEN_TASKBAR_SETTINGS = "open_taskbar_settings";
    public static final String PREF_OVERRIDE_FREEFORM_UNSUPPORTED = "override_freeform_unsupported";
    public static final String PREF_PIN_APP = "pin_app";
    public static final String PREF_POSITION = "position";
    public static final String PREF_POWER_BUTTON_WARNING = "power_button_warning";
    public static final String PREF_POWER_MENU = "power_menu";
    public static final String PREF_PREF_SCREEN_ADVANCED = "pref_screen_advanced";
    public static final String PREF_PREF_SCREEN_APPEARANCE = "pref_screen_appearance";
    /** 根设置页「关于任务栏」独立入口。 */
    public static final String PREF_PREF_SCREEN_ABOUT = "pref_screen_about";
    public static final String PREF_PREF_SCREEN_DESKTOP_MODE = "pref_screen_desktop_mode";
    public static final String PREF_PREF_SCREEN_FREEFORM = "pref_screen_freeform";
    public static final String PREF_PREF_SCREEN_GENERAL = "pref_screen_general";
    public static final String PREF_PREF_SCREEN_RECENT_APPS = "pref_screen_recent_apps";
    public static final String PREF_PRIMARY_LAUNCHER = "primary_launcher";
    public static final String PREF_QS_TILE = "qs_tile";
    public static final String PREF_QUIT_TASKBAR = "quit_taskbar";
    public static final String PREF_RECENTS_AMOUNT = "recents_amount";
    public static final String PREF_REFRESH_FREQUENCY = "refresh_frequency";
    public static final String PREF_REMOVE_DESKTOP_ICON = "remove_desktop_icon";
    public static final String PREF_REMOVE_DESKTOP_WALLPAPER = "remove_desktop_wallpaper";
    public static final String PREF_RESET_COLORS = "reset_colors";
    public static final String PREF_RESTORE_SETTINGS = "restore_settings";
    public static final String PREF_SAMSUNG_DIALOG_SHOWN = "samsung_dialog_shown";
    public static final String PREF_SAVE_WINDOW_SIZES = "save_window_sizes";
    public static final String PREF_SCROLLBAR = "scrollbar";
    public static final String PREF_SECONDSCREEN = "secondscreen";
    public static final String PREF_SET_LAUNCHER_DEFAULT = "set_launcher_default";
    public static final String PREF_SHORTCUT_1 = "shortcut_1";
    public static final String PREF_SHORTCUT_2 = "shortcut_2";
    public static final String PREF_SHORTCUT_3 = "shortcut_3";
    public static final String PREF_SHORTCUT_4 = "shortcut_4";
    public static final String PREF_SHORTCUT_5 = "shortcut_5";
    public static final String PREF_SHORTCUT_ICON = "shortcut_icon";
    public static final String PREF_SHOW_BACKGROUND = "show_background";
    public static final String PREF_SHOW_FREEFORM_DISABLED_MESSAGE = "show_freeform_disabled_message";
    public static final String PREF_SHOW_SEARCH_BAR = "show_search_bar";
    public static final String PREF_SHOW_WINDOW_SIZES = "show_window_sizes";
    public static final String PREF_SKIP_AUTO_HIDE_NAVBAR = "skip_auto_hide_navbar";
    public static final String PREF_SKIP_DISABLE_FREEFORM_RECEIVER = "skip_disable_freeform_receiver";
    public static final String PREF_SKIP_DISABLE_HOME_RECEIVER = "skip_disable_home_receiver";
    public static final String PREF_SKIP_QUIT_RECEIVER = "skip_quit_receiver";
    public static final String PREF_SORT_BY_NAME = "sort_by_name";
    public static final String PREF_SORT_ORDER = "sort_order";
    public static final String PREF_START_BUTTON_IMAGE = "start_button_image";
    public static final String PREF_START_MENU_APPS = "start_menu_apps";
    public static final String PREF_START_MENU_LAYOUT = "start_menu_layout";
    public static final String PREF_START_MENU_SIZE = "start_menu_size";
    public static final String PREF_START_MENU_CUSTOM_WIDTH = "start_menu_custom_width";
    public static final String PREF_START_MENU_CUSTOM_HEIGHT = "start_menu_custom_height";
    /** 开始菜单强制行数/列数：0 表示自动（按窗口尺寸重排）；用户只能强指定其一。 */
    public static final String PREF_START_MENU_ROWS = "start_menu_rows";
    public static final String PREF_START_MENU_COLUMNS = "start_menu_columns";

    // rc4: 悬浮 widget 控制球（取代顶部控制栏）
    /** 控制球半径（dp）。 */
    public static final String PREF_FLOATING_ORB_RADIUS = "floating_orb_radius";
    /** 控制球颜色（ARGB int）。 */
    public static final String PREF_FLOATING_ORB_COLOR = "floating_orb_color";
    /** 控制球样式：circle / rounded_rect / square。 */
    public static final String PREF_FLOATING_ORB_SHAPE = "floating_orb_shape";
    /** 控制球默认角落：auto(右上优先,不可见时换角) / top_right / top_left / bottom_right / bottom_left。 */
    public static final String PREF_FLOATING_ORB_CORNER = "floating_orb_corner";

    // rc4: 悬浮 widget 贴边把手（贴到屏幕边缘隐藏后露出的小条）
    /** 贴边把手颜色（ARGB int）。 */
    public static final String PREF_FLOATING_HANDLE_COLOR = "floating_handle_color";
    /** 贴边把手大小（dp，指把手厚度/短边）。 */
    public static final String PREF_FLOATING_HANDLE_SIZE = "floating_handle_size";
    /** 贴边露出幅度（dp，收起后露出屏幕内的长度）。 */
    public static final String PREF_FLOATING_HANDLE_EXPOSE = "floating_handle_expose";
    /** rc6: 贴边把手形状（pill / rounded_rect / square），与 ORB_SHAPE_* 取值一致。 */
    public static final String PREF_FLOATING_HANDLE_SHAPE = "floating_handle_shape";
    /** rc6: 按组件类别覆盖全局外观参数的配置表（WidgetAppearanceOverride 序列化串）。 */
    public static final String PREF_WIDGET_APPEARANCE_OVERRIDES = "widget_appearance_overrides";
    public static final String HANDLE_SHAPE_PILL = "pill";
    public static final String HANDLE_SHAPE_SQUARE = "square";
    public static final String PREF_TASKBAR_SIZE = "taskbar_size";
    public static final String PREF_TASKBAR_CUSTOM_WIDTH = "taskbar_custom_width";
    public static final String PREF_TASKBAR_CUSTOM_HEIGHT = "taskbar_custom_height";
    public static final String PREF_START_ON_BOOT = "start_on_boot";
    public static final String PREF_SYSTEM_SETTINGS = "system_settings";
    public static final String PREF_SYS_TRAY = "sys_tray";
    public static final String PREF_TASKBAR_ACTIVE = "taskbar_active";
    public static final String PREF_TASKER_ENABLED = "tasker_enabled";
    public static final String PREF_THEME = "theme";
    public static final String PREF_TIME_OF_SERVICE_START = "time_of_service_start";
    public static final String PREF_TRANSPARENT_START_MENU = "transparent_start_menu";
    public static final String PREF_UNINSTALL = "uninstall";
    public static final String PREF_UNINSTALL_DIALOG_SHOWN = "uninstall_dialog_shown";
    public static final String PREF_VISUAL_FEEDBACK = "visual_feedback";
    public static final String PREF_VOLUME = "volume";
    public static final String PREF_WINDOW_SIZE = "window_size";
    public static final String PREF_WINDOW_SIZE_FULLSCREEN = "window_size_fullscreen";
    public static final String PREF_WINDOW_SIZE_HALF_LEFT = "window_size_half_left";
    public static final String PREF_WINDOW_SIZE_HALF_RIGHT = "window_size_half_right";
    public static final String PREF_WINDOW_SIZE_LARGE = "window_size_large";
    public static final String PREF_WINDOW_SIZE_PHONE_SIZE = "window_size_phone_size";
    public static final String PREF_WINDOW_SIZE_STANDARD = "window_size_standard";

    public static final String PREF_ADDED_SUFFIX = "added";
    public static final String PREF_COMPONENT_NAME_SUFFIX = "component_name";
    public static final String PREF_ICON_THRESHOLD_SUFFIX = "icon_threshold";
    public static final String PREF_LABEL_SUFFIX = "label";
    public static final String PREF_PACKAGE_NAME_SUFFIX = "package_name";
    public static final String PREF_USER_ID_SUFFIX = "user_id";
    public static final String PREF_WINDOW_SIZE_SUFFIX = "window_size";

    // SharedPreference values

    public static final String PREF_RECENTS_AMOUNT_APP_START = "app_start";
    public static final String PREF_RECENTS_AMOUNT_PAST_DAY = "past_day";
    public static final String PREF_RECENTS_AMOUNT_RUNNING_APPS_ONLY = "running_apps_only";
    public static final String PREF_RECENTS_AMOUNT_SHOW_ALL = "show_all";

    public static final String PREF_START_BUTTON_IMAGE_APP_LOGO = "app_logo";
    public static final String PREF_START_BUTTON_IMAGE_CUSTOM  = "custom";
    public static final String PREF_START_BUTTON_IMAGE_DEFAULT = "default";

    // rc4: 控制球样式 / 角落取值
    public static final String ORB_SHAPE_CIRCLE = "circle";
    public static final String ORB_SHAPE_ROUNDED_RECT = "rounded_rect";
    public static final String ORB_SHAPE_SQUARE = "square";
    // rc5: 日期格式取值
    public static final String DATE_FORMAT_SHORT = "short";
    public static final String DATE_FORMAT_MEDIUM = "medium";
    public static final String DATE_FORMAT_LONG = "long";
    public static final String DATE_FORMAT_FULL = "full";

    public static final String ORB_CORNER_AUTO = "auto";
    public static final String ORB_CORNER_TOP_RIGHT = "top_right";
    public static final String ORB_CORNER_TOP_LEFT = "top_left";
    public static final String ORB_CORNER_BOTTOM_RIGHT = "bottom_right";
    public static final String ORB_CORNER_BOTTOM_LEFT = "bottom_left";

    // TaskbarPosition values

    public static final String POSITION_BOTTOM_LEFT = "bottom_left";
    public static final String POSITION_BOTTOM_RIGHT = "bottom_right";
    public static final String POSITION_BOTTOM_VERTICAL_LEFT = "bottom_vertical_left";
    public static final String POSITION_BOTTOM_VERTICAL_RIGHT = "bottom_vertical_right";
    public static final String POSITION_TOP_LEFT = "top_left";
    public static final String POSITION_TOP_RIGHT = "top_right";
    public static final String POSITION_TOP_VERTICAL_LEFT = "top_vertical_left";
    public static final String POSITION_TOP_VERTICAL_RIGHT = "top_vertical_right";

    // Intent extra keys

    /** MainActivity 启动时直接导航到外观页（供悬浮 widget 的「外观设置」菜单项使用）。 */
    public static final String EXTRA_OPEN_APPEARANCE = "open_appearance";
    public static final String EXTRA_ACTION = "action";
    public static final String EXTRA_APPWIDGET_ID = "appWidgetId";
    public static final String EXTRA_CELL_ID = "cellId";
    public static final String EXTRA_ROW = "row";
    public static final String EXTRA_COLUMN = "column";
    public static final String EXTRA_SPAN_X = "span_x";
    public static final String EXTRA_SPAN_Y = "span_y";
    public static final String EXTRA_FLOATING = "floating";
    public static final String EXTRA_PROVIDER = "provider";
    public static final String EXTRA_LABEL = "label";
    public static final String EXTRA_MIN_WIDTH_DP = "min_width_dp";
    public static final String EXTRA_MIN_HEIGHT_DP = "min_height_dp";
    public static final String EXTRA_TARGET_CELL_WIDTH = "target_cell_width";
    public static final String EXTRA_TARGET_CELL_HEIGHT = "target_cell_height";
    public static final String EXTRA_RESIZE_MODE = "resize_mode";
    public static final String EXTRA_MIN_RESIZE_WIDTH_DP = "min_resize_width_dp";
    public static final String EXTRA_MIN_RESIZE_HEIGHT_DP = "min_resize_height_dp";
    public static final String EXTRA_MAX_RESIZE_WIDTH_DP = "max_resize_width_dp";
    public static final String EXTRA_MAX_RESIZE_HEIGHT_DP = "max_resize_height_dp";
    public static final String EXTRA_REMOVE_ALL = "remove_all";
    public static final String EXTRA_COMPONENT_NAME = "component_name";
    public static final String EXTRA_CONTEXT_MENU_FIX = "context_menu_fix";
    public static final String EXTRA_COUNT = "count";
    public static final String EXTRA_IS_LAUNCHING_SHORTCUT = "is_launching_shortcut";
    public static final String EXTRA_PACKAGE_NAME = "package_name";
    public static final String EXTRA_CLASS_NAME = "class_name";
    public static final String EXTRA_START_SERVICES = "start_services";
    public static final String EXTRA_USER_ID = "user_id";
    public static final String EXTRA_WINDOW_SIZE = "window_size";
    public static final String EXTRA_START_FREEFORM_HACK = "start_freeform_hack";
    public static final String EXTRA_SECONDSCREEN = "secondscreen";
    public static final String EXTRA_SHOW_PERMISSION_DIALOG = "show_permission_dialog";
    public static final String EXTRA_SHOW_RECENT_APPS_DIALOG = "show_recent_apps_dialog";
}
