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
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.util.DesktopBackground;
import com.farmerbb.taskbar.util.U;

import static com.farmerbb.taskbar.util.Constants.*;

/** 叠加桌面模式的全部设置项：从 AdvancedFragment 拆出。 */
public class OverlayDesktopFragment extends SettingsFragment {

    private static final int REQUEST_BACKGROUND_IMAGE = 4101;
    private static final int REQUEST_BACKGROUND_VIDEO = 4102;

    @Override
    protected void addPrefsToSanitize() {
        prefsToSanitize.put(PREF_DASHBOARD, R.bool.class);
    }

    @Override
    protected void loadPrefs() {
        addPreferencesFromResource(R.xml.tb_pref_overlay_desktop);

        findPreference(PREF_DASHBOARD_GRID_SIZE).setOnPreferenceClickListener(this);
        findPreference(PREF_DASHBOARD_RESET).setOnPreferenceClickListener(this);

        // 悬浮组件控制栏停留时长：列表项显示可读文案而不是裸值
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
                U.sendBroadcast(getActivity(), ACTION_REFRESH_DESKTOP_BACKGROUND);
                return true;
            });
        }

        if(U.isLibrary(getActivity()))
            getPreferenceScreen().removePreference(findPreference(PREF_DESKTOP_BACKGROUND_FILE));
        else
            findPreference(PREF_DESKTOP_BACKGROUND_FILE).setOnPreferenceClickListener(this);

        bindPreferenceSummaryToValue(findPreference(PREF_DASHBOARD));
        bindPreferenceSummaryToValue(findPreference(PREF_DESKTOP_DRAWER_MODE));
        bindPreferenceSummaryToValue(findPreference(PREF_DESKTOP_BACKGROUND));

        // rc5: 时钟/日期偏好变更立即通知桌面重绘，不必退出重进。
        Preference.OnPreferenceChangeListener clockChanged = (preference, newValue) -> {
            U.sendBroadcast(getActivity(), ACTION_REFRESH_DESKTOP_CLOCK);
            return true;
        };
        Preference clockPref = findPreference(PREF_DESKTOP_CLOCK);
        Preference datePref = findPreference(PREF_DESKTOP_DATE);
        Preference dateFormatPref = findPreference(PREF_DESKTOP_DATE_FORMAT);
        if(clockPref != null) clockPref.setOnPreferenceChangeListener(clockChanged);
        if(datePref != null) datePref.setOnPreferenceChangeListener(clockChanged);
        if(dateFormatPref != null) dateFormatPref.setOnPreferenceChangeListener(clockChanged);
        if(dateFormatPref != null) bindPreferenceSummaryToValue(dateFormatPref);
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(R.string.tb_pref_header_overlay_desktop);
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null)
            actionBar.setDisplayHomeAsUpEnabled(true);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateDashboardGridSize(false);
        refreshBackgroundSummary();
    }

    @SuppressLint("SetTextI18n")
    @SuppressWarnings("deprecation")
    @Override
    public boolean onPreferenceClick(final Preference p) {
        final SharedPreferences pref = U.getSharedPreferences(getActivity());

        switch(p.getKey()) {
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
            case PREF_DESKTOP_BACKGROUND_FILE:
                pickBackgroundForCurrentType();
                break;
        }

        return super.onPreferenceClick(p);
    }

    // ---------------------------------------------------------------- 壁纸选择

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
        if(DesktopBackground.PRESET_VIDEO.equals(value))
            pickBackgroundFile(REQUEST_BACKGROUND_VIDEO, "video/*");
        else
            pickBackgroundFile(REQUEST_BACKGROUND_IMAGE, "image/*");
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
        }

        U.getSharedPreferences(activity).edit()
                .putString(PREF_DESKTOP_BACKGROUND_URI, uri.toString())
                .apply();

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
