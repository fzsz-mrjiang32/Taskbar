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

package com.farmerbb.taskbar.fragment;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.farmerbb.taskbar.BuildConfig;
import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.activity.KeyboardShortcutActivityLockDevice;
import com.farmerbb.taskbar.activity.NavigationBarButtonsActivity;
import com.farmerbb.taskbar.activity.HomeActivity;
import com.farmerbb.taskbar.activity.KeyboardShortcutActivity;
import com.farmerbb.taskbar.util.DependencyUtils;
import com.farmerbb.taskbar.util.DesktopBackground;
import com.farmerbb.taskbar.util.ForegroundMonitor;
import com.farmerbb.taskbar.util.ShizukuHelper;
import com.farmerbb.taskbar.util.U;

import static com.farmerbb.taskbar.util.Constants.*;

public class AdvancedFragment extends SettingsFragment {

    private static final int REQUEST_BACKGROUND_IMAGE = 4101;
    private static final int REQUEST_BACKGROUND_VIDEO = 4102;

    boolean secondScreenPrefEnabled = false;

    private final BroadcastReceiver homeToggleReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            SharedPreferences pref = U.getSharedPreferences(getActivity());
            CheckBoxPreference checkBox = (CheckBoxPreference) findPreference(PREF_LAUNCHER);
            checkBox.setChecked(pref.getBoolean(PREF_LAUNCHER, false));
        }
    };

    @Override
    protected void addPrefsToSanitize() {
        prefsToSanitize.put(PREF_DASHBOARD, R.bool.class);
    }

    @Override
    protected void loadPrefs() {
        // Add preferences
        addPreferencesFromResource(R.xml.tb_pref_advanced);

        // Set OnClickListeners for certain preferences
        findPreference(PREF_DASHBOARD_GRID_SIZE).setOnPreferenceClickListener(this);
        findPreference(PREF_DASHBOARD_RESET).setOnPreferenceClickListener(this);
        findPreference(PREF_KEYBOARD_SHORTCUT).setSummary(DependencyUtils.getKeyboardShortcutSummary(getActivity()));

        // 悬浮组件控制栏停留时长：列表项直接显示「3 秒」这类可读文案，而不是裸值 "3"
        ListPreference widgetBarTimeout =
                (ListPreference) findPreference(PREF_DESKTOP_WIDGET_BAR_TIMEOUT);
        if(widgetBarTimeout != null) {
            widgetBarTimeout.setSummary(widgetBarTimeout.getEntry());
            widgetBarTimeout.setOnPreferenceChangeListener((preference, newValue) -> {
                ListPreference list = (ListPreference) preference;
                int index = list.findIndexOfValue(String.valueOf(newValue));
                list.setSummary(index >= 0 ? list.getEntries()[index] : list.getEntry());
                return true;
            });
        }

        ListPreference background =
                (ListPreference) findPreference(PREF_DESKTOP_BACKGROUND);
        if(background != null) {
            background.setSummary(background.getEntry());
            background.setOnPreferenceChangeListener((preference, newValue) -> {
                ListPreference list = (ListPreference) preference;
                String value = String.valueOf(newValue);

                // 自定义颜色：弹出输入框，写入 #RRGGBB 而不是 "custom" 字面量
                if(DesktopBackground.PRESET_CUSTOM.equals(value)) {
                    showCustomColorDialog(list);
                    return false;
                }

                int index = list.findIndexOfValue(value);
                list.setSummary(index >= 0 ? list.getEntries()[index] : list.getEntry());

                if(DesktopBackground.PRESET_IMAGE.equals(value)) {
                    pickBackgroundFile(REQUEST_BACKGROUND_IMAGE, "image/*");
                } else if(DesktopBackground.PRESET_VIDEO.equals(value)) {
                    pickBackgroundFile(REQUEST_BACKGROUND_VIDEO, "video/*");
                }
                // 预设纯色/透明/模糊立即生效；图片/视频选完文件后由 onActivityResult 再刷一次
                U.sendBroadcast(getActivity(), ACTION_REFRESH_DESKTOP_BACKGROUND);
                return true;
            });
        }

        boolean isLibrary = U.isLibrary(getActivity());
        boolean isAndroidx86 = getActivity().getPackageName().equals(BuildConfig.ANDROIDX86_APPLICATION_ID);

        SharedPreferences pref = U.getSharedPreferences(getActivity());
        boolean lockHomeToggle = (pref.getBoolean(PREF_LAUNCHER, false)
                && U.isLauncherPermanentlyEnabled(getActivity()))
                || pref.getBoolean(PREF_DESKTOP_MODE, false);

        if(isLibrary) {
            getPreferenceScreen().removePreference(findPreference(PREF_TASKER_ENABLED));
            getPreferenceScreen().removePreference(findPreference(PREF_LAUNCHER));
            getPreferenceScreen().removePreference(findPreference(PREF_KEYBOARD_SHORTCUT));
            getPreferenceScreen().removePreference(findPreference(PREF_NAVIGATION_BAR_BUTTONS));
            getPreferenceScreen().removePreference(findPreference(PREF_MANAGE_APP_DATA));
            getPreferenceScreen().removePreference(findPreference(PREF_ACCESSIBILITY_KEEPALIVE));
            getPreferenceScreen().removePreference(findPreference(PREF_USAGE_ACCESS));
            getPreferenceScreen().removePreference(findPreference(PREF_SHIZUKU_PRIVILEGES));
            getPreferenceScreen().removePreference(findPreference(PREF_DESKTOP_BACKGROUND_FILE));

            findPreference(PREF_CLEAR_PINNED_APPS).setOnPreferenceClickListener(this);
        } else {
            findPreference(PREF_LAUNCHER).setEnabled(!lockHomeToggle);
            findPreference(PREF_LAUNCHER).setOnPreferenceClickListener(this);
            findPreference(PREF_NAVIGATION_BAR_BUTTONS).setOnPreferenceClickListener(this);
            findPreference(PREF_MANAGE_APP_DATA).setOnPreferenceClickListener(this);
            findPreference(PREF_ACCESSIBILITY_KEEPALIVE).setOnPreferenceClickListener(this);
            findPreference(PREF_USAGE_ACCESS).setOnPreferenceClickListener(this);
            findPreference(PREF_SHIZUKU_PRIVILEGES).setOnPreferenceClickListener(this);
            findPreference(PREF_DESKTOP_BACKGROUND_FILE).setOnPreferenceClickListener(this);

            if(!U.isChromeOs(getActivity()))
                findPreference(PREF_KEYBOARD_SHORTCUT).setOnPreferenceClickListener(this);
            else
                getPreferenceScreen().removePreference(findPreference(PREF_KEYBOARD_SHORTCUT));

            getPreferenceScreen().removePreference(findPreference(PREF_CLEAR_PINNED_APPS));
        }

        if(!isAndroidx86 && !isLibrary
                && U.isPlayStoreInstalled(getActivity())
                && U.isPlayStoreRelease(getActivity())) {
            findPreference(PREF_SECONDSCREEN).setOnPreferenceClickListener(this);
            secondScreenPrefEnabled = true;

            if(U.isDesktopModeSupported(getActivity()))
                findPreference(PREF_SECONDSCREEN).setSummary(R.string.tb_pref_secondscreen_description_alt);
        } else
            getPreferenceScreen().removePreference(findPreference(PREF_SECONDSCREEN));

        bindPreferenceSummaryToValue(findPreference(PREF_DASHBOARD));
        bindPreferenceSummaryToValue(findPreference(PREF_DESKTOP_DRAWER_MODE));
        bindPreferenceSummaryToValue(findPreference(PREF_DESKTOP_BACKGROUND));

        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                && !isLibrary
                && !U.canEnableFreeform(getActivity(), false)) {
            bindPreferenceSummaryToValue(findPreference(PREF_OVERRIDE_FREEFORM_UNSUPPORTED));
        } else
            getPreferenceScreen().removePreference(findPreference(PREF_OVERRIDE_FREEFORM_UNSUPPORTED));
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(R.string.tb_pref_header_advanced);
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null)
            actionBar.setDisplayHomeAsUpEnabled(true);
    }

    @Override
    public void onResume() {
        super.onResume();

        if(secondScreenPrefEnabled) {
            findPreference(PREF_SECONDSCREEN).setTitle(
                    U.getSecondScreenPackageName(getActivity()) == null
                            ? R.string.tb_pref_secondscreen_title_install
                            : R.string.tb_pref_secondscreen_title_open);
        }

        updateDashboardGridSize(false);
        refreshPermissionSummaries();
        refreshBackgroundSummary();
    }

    @Override
    public void onAttach(Activity activity) {
        super.onAttach(activity);

        U.registerReceiver(getActivity(), homeToggleReceiver, ACTION_LAUNCHER_PREF_CHANGED);
    }

    @Override
    public void onDetach() {
        U.unregisterReceiver(getActivity(), homeToggleReceiver);

        super.onDetach();
    }

    @SuppressLint("SetTextI18n")
    @SuppressWarnings("deprecation")
    @Override
    public boolean onPreferenceClick(final Preference p) {
        final SharedPreferences pref = U.getSharedPreferences(getActivity());

        switch(p.getKey()) {
            case PREF_LAUNCHER:
                if(U.canDrawOverlays(getActivity())) {
                    U.setComponentEnabled(getActivity(), HomeActivity.class,
                            ((CheckBoxPreference) p).isChecked());
                } else {
                    U.showPermissionDialog(getActivity());
                    ((CheckBoxPreference) p).setChecked(false);
                }

                if(!((CheckBoxPreference) p).isChecked()) {
                    U.sendBroadcast(getActivity(), ACTION_KILL_HOME_ACTIVITY);
                }
                break;
            case PREF_KEYBOARD_SHORTCUT:
                U.setComponentEnabled(getActivity(), KeyboardShortcutActivity.class,
                        ((CheckBoxPreference) p).isChecked());

                if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    U.setComponentEnabled(getActivity(), KeyboardShortcutActivityLockDevice.class,
                            ((CheckBoxPreference) p).isChecked());
                }
                break;
            case PREF_DASHBOARD_GRID_SIZE:
                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                LinearLayout dialogLayout = (LinearLayout) View.inflate(getActivity(), R.layout.tb_dashboard_size_dialog, null);

                int orientation = U.getDisplayOrientation(getActivity());
                boolean isPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
                boolean isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE;

                int editTextId = -1;
                int editText2Id = -1;

                if(isPortrait) {
                    editTextId = R.id.fragmentEditText2;
                    editText2Id = R.id.fragmentEditText1;
                }

                if(isLandscape) {
                    editTextId = R.id.fragmentEditText1;
                    editText2Id = R.id.fragmentEditText2;
                }

                final EditText editText = dialogLayout.findViewById(editTextId);
                final EditText editText2 = dialogLayout.findViewById(editText2Id);

                builder.setView(dialogLayout)
                        .setTitle(R.string.tb_dashboard_grid_size)
                        .setPositiveButton(R.string.tb_action_ok, (dialog, id) -> {
                            boolean successfullyUpdated = false;

                            String widthString = editText.getText().toString();
                            String heightString = editText2.getText().toString();

                            if(widthString.length() > 0 && heightString.length() > 0) {
                                int width = Integer.parseInt(widthString);
                                int height = Integer.parseInt(heightString);

                                if(width >= 3 && width <= 8 && height >= 2 && height <= 6) {
                                    SharedPreferences.Editor editor = pref.edit();
                                    editor.putInt(PREF_DASHBOARD_WIDTH, width);
                                    editor.putInt(PREF_DASHBOARD_HEIGHT, height);
                                    editor.putBoolean(PREF_DASHBOARD_WIDTH + isModified, true);
                                    editor.putBoolean(PREF_DASHBOARD_HEIGHT + isModified, true);
                                    editor.apply();

                                    updateDashboardGridSize(true);
                                    successfullyUpdated = true;
                                }
                            }

                            if(!successfullyUpdated)
                                U.showToast(getActivity(), R.string.tb_invalid_grid_size);
                        })
                        .setNegativeButton(R.string.tb_action_cancel, null)
                        .setNeutralButton(R.string.tb_use_default, (dialog, id) -> {
                            SharedPreferences.Editor editor = pref.edit();
                            editor.remove(PREF_DASHBOARD_WIDTH);
                            editor.remove(PREF_DASHBOARD_HEIGHT);
                            editor.remove(PREF_DASHBOARD_WIDTH + isModified);
                            editor.remove(PREF_DASHBOARD_HEIGHT + isModified);
                            editor.apply();

                            updateDashboardGridSize(true);
                        });

                editText.setText(Integer.toString(U.getIntPrefWithDefault(getActivity(), PREF_DASHBOARD_WIDTH)));
                editText2.setText(Integer.toString(U.getIntPrefWithDefault(getActivity(), PREF_DASHBOARD_HEIGHT)));

                AlertDialog dialog = builder.create();
                dialog.show();

                U.newHandler().post(() -> {
                    InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(Context.INPUT_METHOD_SERVICE);
                    imm.showSoftInput(editText2, InputMethodManager.SHOW_IMPLICIT);
                });

                break;
            case PREF_DASHBOARD_RESET:
                new AlertDialog.Builder(getActivity())
                        .setTitle(R.string.tb_dashboard_reset)
                        .setMessage(R.string.tb_are_you_sure)
                        .setNegativeButton(R.string.tb_action_cancel, null)
                        .setPositiveButton(R.string.tb_action_ok, (resetDialog, which) -> {
                            pref.edit()
                                    .remove(PREF_DESKTOP_DOCK_APPS)
                                    .remove(PREF_DASHBOARD_WIDTH)
                                    .remove(PREF_DASHBOARD_HEIGHT)
                                    .remove(PREF_DASHBOARD_WIDTH + isModified)
                                    .remove(PREF_DASHBOARD_HEIGHT + isModified)
                                    .apply();
                            updateDashboardGridSize(true);
                        })
                        .show();
                break;
            case PREF_NAVIGATION_BAR_BUTTONS:
                Intent intent = U.getThemedIntent(getActivity(), NavigationBarButtonsActivity.class);
                startActivity(intent);
                break;
            case PREF_SECONDSCREEN:
                PackageManager packageManager = getActivity().getPackageManager();
                String packageName = U.getSecondScreenPackageName(getActivity());
                Intent intent2;

                if(packageName == null) {
                    intent2 = new Intent(Intent.ACTION_VIEW);
                    intent2.setData(Uri.parse("https://play.google.com/store/apps/details?id=com.farmerbb.secondscreen.free"));
                } else
                    intent2 = packageManager.getLaunchIntentForPackage(packageName);

                if(intent2 != null) {
                    intent2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

                    try {
                        startActivity(intent2);
                    } catch (ActivityNotFoundException ignored) {}
                }

                break;
            case PREF_MANAGE_APP_DATA:
                navigateTo(new ManageAppDataFragment());
                break;
            case PREF_ACCESSIBILITY_KEEPALIVE:
                openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                break;
            case PREF_USAGE_ACCESS:
                openSystemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS);
                break;
            case PREF_SHIZUKU_PRIVILEGES:
                applyShizukuPrivileges();
                break;
            case PREF_DESKTOP_BACKGROUND_FILE:
                pickBackgroundForCurrentType();
                break;
        }

        return super.onPreferenceClick(p);
    }

    // ---------------------------------------------------------------- 壁纸选择

    /** 自定义桌面背景色：输入 #RRGGBB / #AARRGGBB，实时生效。 */
    private void showCustomColorDialog(final ListPreference list) {
        Activity activity = getActivity();
        if(activity == null) return;

        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(R.string.tb_desktop_background_color_hint);

        String current = U.getSharedPreferences(activity)
                .getString(PREF_DESKTOP_BACKGROUND, "dark");
        if(current != null && current.startsWith("#")) input.setText(current);

        new AlertDialog.Builder(activity)
                .setTitle(R.string.tb_desktop_background_custom_color)
                .setView(input)
                .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                    String hex = input.getText().toString().trim();
                    if(!isValidHexColor(hex)) {
                        U.showToast(activity, R.string.tb_desktop_background_color_invalid);
                        return;
                    }
                    U.getSharedPreferences(activity).edit()
                            .putString(PREF_DESKTOP_BACKGROUND, hex)
                            .apply();
                    // hex 不在 entryValues 里，setValue 后 summary 显示原始色值
                    list.setValue(hex);
                    list.setSummary(hex);
                    U.sendBroadcast(activity, ACTION_REFRESH_DESKTOP_BACKGROUND);
                    refreshBackgroundSummary();
                })
                .setNegativeButton(R.string.tb_action_cancel, null)
                .show();
    }

    private static boolean isValidHexColor(String hex) {
        if(hex == null || hex.isEmpty() || hex.charAt(0) != '#') return false;
        int len = hex.length() - 1;
        if(len != 6 && len != 8) return false;
        for(int i = 1; i < hex.length(); i++) {
            char c = hex.charAt(i);
            boolean digit = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F');
            if(!digit) return false;
        }
        return true;
    }

    private void pickBackgroundForCurrentType() {
        String value = U.getSharedPreferences(getActivity())
                .getString(PREF_DESKTOP_BACKGROUND, "dark");
        if(DesktopBackground.PRESET_VIDEO.equals(value)) {
            pickBackgroundFile(REQUEST_BACKGROUND_VIDEO, "video/*");
        } else {
            // 默认按图片处理：用户点这一项通常就是要换壁纸
            pickBackgroundFile(REQUEST_BACKGROUND_IMAGE, "image/*");
        }
    }

    private void pickBackgroundFile(int requestCode, String mimeType) {
        Activity activity = getActivity();
        if(activity == null) return;

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        try {
            startActivityForResult(intent, requestCode);
        } catch (ActivityNotFoundException e) {
            U.showToast(activity, R.string.tb_desktop_background_pick_failed);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if(requestCode != REQUEST_BACKGROUND_IMAGE && requestCode != REQUEST_BACKGROUND_VIDEO)
            return;

        Activity activity = getActivity();
        if(activity == null) return;

        Uri uri = (data == null) ? null : data.getData();
        if(resultCode != Activity.RESULT_OK || uri == null) {
            // 用户取消：把类型退回深色，避免停在一个没有文件的「图片」状态
            U.getSharedPreferences(activity).edit()
                    .putString(PREF_DESKTOP_BACKGROUND, "dark")
                    .apply();

            ListPreference background =
                    (ListPreference) findPreference(PREF_DESKTOP_BACKGROUND);
            if(background != null) {
                background.setValue("dark");
                background.setSummary(background.getEntry());
            }
            refreshBackgroundSummary();
            return;
        }

        try {
            activity.getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // 少数 ROM 不返还持久权限，本次仍可用；重启后若失效会退回纯色
        }

        U.getSharedPreferences(activity).edit()
                .putString(PREF_DESKTOP_BACKGROUND_URI, uri.toString())
                .apply();

        // 让正在显示的叠加桌面立即换上新壁纸，不必退出重进
        U.sendBroadcast(activity, ACTION_REFRESH_DESKTOP_BACKGROUND);
        refreshBackgroundSummary();
    }

    private void refreshBackgroundSummary() {
        Activity activity = getActivity();
        if(activity == null) return;

        SharedPreferences pref = U.getSharedPreferences(activity);
        String value = pref.getString(PREF_DESKTOP_BACKGROUND, "dark");
        ListPreference background = (ListPreference) findPreference(PREF_DESKTOP_BACKGROUND);
        if(background != null) {
            int index = background.findIndexOfValue(value);
            if(value.startsWith("#"))
                background.setSummary(value);
            else if(index >= 0)
                background.setSummary(background.getEntries()[index]);
        }

        Preference file = findPreference(PREF_DESKTOP_BACKGROUND_FILE);
        if(file == null) return;

        String uri = pref.getString(PREF_DESKTOP_BACKGROUND_URI, null);

        boolean media = DesktopBackground.PRESET_IMAGE.equals(value)
                || DesktopBackground.PRESET_VIDEO.equals(value);

        if(media && uri != null && !uri.isEmpty()) {
            String name = Uri.parse(uri).getLastPathSegment();
            if(name == null || name.isEmpty()) name = uri;
            file.setSummary(activity.getString(
                    R.string.tb_desktop_background_file_selected, name));
        } else {
            file.setSummary(R.string.tb_desktop_background_file_none);
        }
    }

    private void openSystemSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (ActivityNotFoundException e) {
            U.showToast(getActivity(), R.string.tb_lock_device_not_supported);
        }
    }

    /**
     * 用 Shizuku 一次性把「悬浮窗 / 使用情况访问 / 后台运行」三项 appops 打开。
     *
     * <p>走的是 Shizuku 的 shell 身份，所以不需要用户逐个跳系统设置；没装 Shizuku 的
     * 用户照旧走上面两个入口手动开，功能只是少了一键授权，不会缺失。</p>
     */
    private void applyShizukuPrivileges() {
        Activity activity = getActivity();
        if(activity == null) return;

        if(!ShizukuHelper.isInstalled(activity)) {
            U.showToast(activity, R.string.tb_shizuku_missing);
            return;
        }

        if(!ShizukuHelper.isAvailable()) {
            U.showToast(activity, R.string.tb_shizuku_not_running);
            return;
        }

        ShizukuHelper.requestPermission(() -> {
            Activity current = getActivity();
            if(current == null) return;

            if(!ShizukuHelper.hasPermission()) {
                U.showToast(current, R.string.tb_shizuku_denied);
                refreshPermissionSummaries();
                return;
            }

            // appops 走 binder + shell，放到工作线程，避免主线程抖动
            new Thread(() -> {
                final boolean overlay = ShizukuHelper.grantOverlay();
                final boolean usage = ShizukuHelper.grantUsageStats();
                final boolean background = ShizukuHelper.allowBackgroundRun();

                U.newHandler().post(() -> {
                    Activity ui = getActivity();
                    if(ui == null) return;

                    U.showToast(ui, ui.getString(R.string.tb_shizuku_result,
                            ui.getString(overlay
                                    ? R.string.tb_shizuku_value_ok : R.string.tb_shizuku_value_fail),
                            ui.getString(usage
                                    ? R.string.tb_shizuku_value_ok : R.string.tb_shizuku_value_fail),
                            ui.getString(background
                                    ? R.string.tb_shizuku_value_ok : R.string.tb_shizuku_value_fail)),
                            android.widget.Toast.LENGTH_LONG);

                    refreshPermissionSummaries();
                });
            }).start();
        });
    }

    private void refreshPermissionSummaries() {
        Activity activity = getActivity();
        if(activity == null) return;

        Preference accessibility = findPreference(PREF_ACCESSIBILITY_KEEPALIVE);
        if(accessibility != null) {
            accessibility.setSummary(U.isAccessibilityServiceEnabled(activity)
                    ? R.string.tb_accessibility_on : R.string.tb_accessibility_off);
        }

        Preference usage = findPreference(PREF_USAGE_ACCESS);
        if(usage != null) {
            usage.setSummary(ForegroundMonitor.hasUsageAccess(activity)
                    ? R.string.tb_usage_access_on : R.string.tb_usage_access_off);
        }

        Preference shizuku = findPreference(PREF_SHIZUKU_PRIVILEGES);
        if(shizuku != null) {
            switch(ShizukuHelper.describeState(activity)) {
                case "not_installed":
                    shizuku.setSummary(R.string.tb_shizuku_missing);
                    break;
                case "not_running":
                    shizuku.setSummary(R.string.tb_shizuku_not_running);
                    break;
                case "no_permission":
                    shizuku.setSummary(R.string.tb_shizuku_no_permission);
                    break;
                default:
                    shizuku.setSummary(R.string.tb_shizuku_ready);
                    break;
            }
        }
    }

    private void updateDashboardGridSize(boolean restartTaskbar) {
        int width = U.getIntPrefWithDefault(getActivity(), PREF_DASHBOARD_WIDTH);
        int height = U.getIntPrefWithDefault(getActivity(), PREF_DASHBOARD_HEIGHT);

        int orientation = U.getDisplayOrientation(getActivity());
        boolean isPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE;

        int first = -1;
        int second = -1;

        if(isPortrait) {
            first = height;
            second = width;
        }

        if(isLandscape) {
            first = width;
            second = height;
        }

        findPreference(PREF_DASHBOARD_GRID_SIZE).setSummary(getString(R.string.tb_dashboard_grid_description, first, second));

        if(restartTaskbar) U.restartTaskbar(getActivity());
    }
}
