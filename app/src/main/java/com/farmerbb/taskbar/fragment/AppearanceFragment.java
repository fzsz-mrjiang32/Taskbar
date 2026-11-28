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
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.EditText;
import android.view.inputmethod.InputMethodManager;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.activity.IconPackActivity;
import com.farmerbb.taskbar.util.U;

import static com.farmerbb.taskbar.util.Constants.*;

public class AppearanceFragment extends SettingsFragment {
    private int alpha, red, green, blue;

    private enum ColorPickerType { BACKGROUND_TINT, ACCENT_COLOR, ORB_COLOR, HANDLE_COLOR }

    @Override
    protected void loadPrefs() {
        SharedPreferences pref = U.getSharedPreferences(getActivity());
        if(pref.getString(PREF_START_BUTTON_IMAGE, "null").equals("null"))
            pref.edit().putString(PREF_START_BUTTON_IMAGE, U.getDefaultStartButtonImage(getActivity())).apply();

        // Add preferences
        addPreferencesFromResource(R.xml.tb_pref_appearance);

        // Set OnClickListeners for certain preferences
        findPreference(PREF_ICON_PACK_LIST).setOnPreferenceClickListener(this);
        findPreference(PREF_RESET_COLORS).setOnPreferenceClickListener(this);
        findPreference(PREF_BACKGROUND_TINT_PREF).setOnPreferenceClickListener(this);
        findPreference(PREF_ACCENT_COLOR_PREF).setOnPreferenceClickListener(this);
        findPreference(PREF_START_MENU_SIZE).setOnPreferenceClickListener(this);
        findPreference(PREF_TASKBAR_SIZE).setOnPreferenceClickListener(this);

        if(U.isAndroidGeneric(getActivity())) {
            String[] array = getResources().getStringArray(R.array.tb_pref_start_button_image_list);
            String flavor = U.getSystemProperty("ro.ag.flavor");

            if(flavor == null || flavor.isEmpty())
                flavor = getString(R.string.tb_rom);

            array[1] = getString(R.string.tb_pref_title_app_drawer_icon_ag, flavor);
            ((ListPreference) findPreference(PREF_START_BUTTON_IMAGE)).setEntries(array);
        }

        bindPreferenceSummaryToValue(findPreference(PREF_THEME));
        bindPreferenceSummaryToValue(findPreference(PREF_INVISIBLE_BUTTON));
        bindPreferenceSummaryToValue(findPreference(PREF_START_BUTTON_IMAGE));
        bindPreferenceSummaryToValue(findPreference(PREF_ICON_PACK_USE_MASK));
        bindPreferenceSummaryToValue(findPreference(PREF_VISUAL_FEEDBACK));
        bindPreferenceSummaryToValue(findPreference(PREF_SHORTCUT_ICON));
        bindPreferenceSummaryToValue(findPreference(PREF_TRANSPARENT_START_MENU));
        bindPreferenceSummaryToValue(findPreference(PREF_HIDE_ICON_LABELS));

        findPreference(PREF_BACKGROUND_TINT_PREF).setSummary("#" + String.format("%08x", U.getBackgroundTint(getActivity())).toUpperCase());
        findPreference(PREF_ACCENT_COLOR_PREF).setSummary("#" + String.format("%08x", U.getAccentColor(getActivity())).toUpperCase());
        updateSizeSummary(PREF_START_MENU_SIZE);
        updateSizeSummary(PREF_TASKBAR_SIZE);

        // rc4: 悬浮 widget 控制球 / 贴边把手外观
        bindPreferenceSummaryToValue(findPreference(PREF_FLOATING_ORB_SHAPE));
        bindPreferenceSummaryToValue(findPreference(PREF_FLOATING_ORB_CORNER));
        bindPreferenceSummaryToValue(findPreference(PREF_FLOATING_HANDLE_SHAPE));
        findPreference(PREF_FLOATING_ORB_COLOR + "_pref").setOnPreferenceClickListener(this);
        findPreference(PREF_FLOATING_HANDLE_COLOR + "_pref").setOnPreferenceClickListener(this);
        findPreference(PREF_FLOATING_ORB_RADIUS + "_pref").setOnPreferenceClickListener(this);
        findPreference(PREF_FLOATING_HANDLE_SIZE + "_pref").setOnPreferenceClickListener(this);
        findPreference(PREF_FLOATING_HANDLE_EXPOSE + "_pref").setOnPreferenceClickListener(this);
        findPreference(PREF_WIDGET_APPEARANCE_OVERRIDES).setOnPreferenceClickListener(this);
        refreshFloatingAppearanceSummaries();
    }

    /** rc4: 刷新控制球/把手各配置项的摘要。 */
    private void refreshFloatingAppearanceSummaries() {
        SharedPreferences pref = U.getSharedPreferences(getActivity());
        int orbColor = pref.getInt(PREF_FLOATING_ORB_COLOR,
                getResources().getInteger(R.integer.tb_def_floating_orb_color));
        int handleColor = pref.getInt(PREF_FLOATING_HANDLE_COLOR,
                getResources().getInteger(R.integer.tb_def_floating_handle_color));
        Preference orbColorPref = findPreference(PREF_FLOATING_ORB_COLOR + "_pref");
        Preference handleColorPref = findPreference(PREF_FLOATING_HANDLE_COLOR + "_pref");
        if(orbColorPref != null) orbColorPref.setSummary("#" + String.format("%08x", orbColor).toUpperCase());
        if(handleColorPref != null) handleColorPref.setSummary("#" + String.format("%08x", handleColor).toUpperCase());

        int orbRadius = pref.getInt(PREF_FLOATING_ORB_RADIUS,
                getResources().getInteger(R.integer.tb_def_floating_orb_radius));
        int handleSize = pref.getInt(PREF_FLOATING_HANDLE_SIZE,
                getResources().getInteger(R.integer.tb_def_floating_handle_size));
        int expose = pref.getInt(PREF_FLOATING_HANDLE_EXPOSE,
                getResources().getInteger(R.integer.tb_def_floating_handle_expose));
        Preference orbRadiusPref = findPreference(PREF_FLOATING_ORB_RADIUS + "_pref");
        Preference handleSizePref = findPreference(PREF_FLOATING_HANDLE_SIZE + "_pref");
        Preference exposePref = findPreference(PREF_FLOATING_HANDLE_EXPOSE + "_pref");
        if(orbRadiusPref != null) orbRadiusPref.setSummary(orbRadius + " dp");
        if(handleSizePref != null) handleSizePref.setSummary(handleSize + " dp");
        if(exposePref != null) exposePref.setSummary(expose + " dp");
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(R.string.tb_pref_header_appearance);
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null)
            actionBar.setDisplayHomeAsUpEnabled(true);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateSizeSummary(PREF_START_MENU_SIZE);
        updateSizeSummary(PREF_TASKBAR_SIZE);

        Preference iconPackListPref = findPreference(PREF_ICON_PACK_LIST);
        if(iconPackListPref != null) {
            SharedPreferences pref = U.getSharedPreferences(getActivity());
            String iconPackPackage = pref.getString(PREF_ICON_PACK, getActivity().getPackageName());
            PackageManager pm = getActivity().getPackageManager();

            boolean iconPackValid = true;
            try {
                pm.getPackageInfo(iconPackPackage, 0);
            } catch (PackageManager.NameNotFoundException e) {
                iconPackValid = false;
            }

            if(!iconPackValid || iconPackPackage.equals(getActivity().getPackageName())) {
                iconPackListPref.setSummary(getString(R.string.tb_icon_pack_none));
            } else {
                try {
                    iconPackListPref.setSummary(pm.getApplicationLabel(pm.getApplicationInfo(iconPackPackage, 0)));
                } catch (PackageManager.NameNotFoundException ignored) {}
            }
        }
    }

    @Override
    public boolean onPreferenceClick(final Preference p) {
        final SharedPreferences pref = U.getSharedPreferences(getActivity());

        switch(p.getKey()) {
            case PREF_ICON_PACK_LIST:
                Intent intent = U.getThemedIntent(getActivity(), IconPackActivity.class);
                startActivityForResult(intent, 123);
                break;
            case PREF_RESET_COLORS:
                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle(R.string.tb_reset_colors)
                        .setMessage(R.string.tb_are_you_sure)
                        .setNegativeButton(R.string.tb_action_cancel, null)
                        .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                            finishedLoadingPrefs = false;

                            pref.edit().remove(PREF_BACKGROUND_TINT).remove(PREF_ACCENT_COLOR).apply();

                            findPreference(PREF_BACKGROUND_TINT_PREF).setSummary("#" + String.format("%08x", U.getBackgroundTint(getActivity())).toUpperCase());
                            findPreference(PREF_ACCENT_COLOR_PREF).setSummary("#" + String.format("%08x", U.getAccentColor(getActivity())).toUpperCase());

                            finishedLoadingPrefs = true;
                            U.restartTaskbar(getActivity());
                        });

                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            case PREF_BACKGROUND_TINT_PREF:
                showColorPicker(ColorPickerType.BACKGROUND_TINT);
                break;
            case PREF_ACCENT_COLOR_PREF:
                showColorPicker(ColorPickerType.ACCENT_COLOR);
                break;
            case PREF_FLOATING_ORB_COLOR + "_pref":
                showColorPicker(ColorPickerType.ORB_COLOR);
                break;
            case PREF_FLOATING_HANDLE_COLOR + "_pref":
                showColorPicker(ColorPickerType.HANDLE_COLOR);
                break;
            case PREF_FLOATING_ORB_RADIUS + "_pref":
                showSeekBarPicker(PREF_FLOATING_ORB_RADIUS, R.string.tb_floating_orb_radius,
                        R.integer.tb_def_floating_orb_radius, 4, 72);
                break;
            case PREF_FLOATING_HANDLE_SIZE + "_pref":
                showSeekBarPicker(PREF_FLOATING_HANDLE_SIZE, R.string.tb_floating_handle_size,
                        R.integer.tb_def_floating_handle_size, 2, 48);
                break;
            case PREF_FLOATING_HANDLE_EXPOSE + "_pref":
                showSeekBarPicker(PREF_FLOATING_HANDLE_EXPOSE, R.string.tb_floating_handle_expose,
                        R.integer.tb_def_floating_handle_expose, 2, 96);
                break;
            case PREF_START_MENU_SIZE:
                showSizePicker(PREF_START_MENU_SIZE);
                break;
            case PREF_TASKBAR_SIZE:
                showSizePicker(PREF_TASKBAR_SIZE);
                break;
            case PREF_WIDGET_APPEARANCE_OVERRIDES:
                navigateTo(new WidgetAppearanceFragment());
                break;
        }
        return super.onPreferenceClick(p);
    }

    private void showSizePicker(String key) {
        boolean isStartMenu = PREF_START_MENU_SIZE.equals(key);
        String widthKey = isStartMenu ? PREF_START_MENU_CUSTOM_WIDTH : PREF_TASKBAR_CUSTOM_WIDTH;
        String heightKey = isStartMenu ? PREF_START_MENU_CUSTOM_HEIGHT : PREF_TASKBAR_CUSTOM_HEIGHT;
        int defaultWidth = isStartMenu ? 180 : 480;
        int defaultHeight = isStartMenu ? 240 : 60;

        View dialogLayout = View.inflate(getActivity(), R.layout.tb_custom_size_dialog, null);
        EditText width = dialogLayout.findViewById(R.id.width);
        EditText height = dialogLayout.findViewById(R.id.height);
        width.setText(Integer.toString(U.getSharedPreferences(getActivity())
                .getInt(widthKey, defaultWidth)));
        height.setText(Integer.toString(U.getSharedPreferences(getActivity())
                .getInt(heightKey, defaultHeight)));

        // rc3: 开始菜单强制行数/列数（二选一）；任务栏尺寸对话框隐藏此行。
        View gridLockRow = dialogLayout.findViewById(R.id.grid_lock_row);
        EditText forcedRows = dialogLayout.findViewById(R.id.forced_rows);
        EditText forcedColumns = dialogLayout.findViewById(R.id.forced_columns);
        if(isStartMenu) {
            gridLockRow.setVisibility(View.VISIBLE);
            int savedRows = U.getIntPref(getActivity(), PREF_START_MENU_ROWS, 0);
            int savedColumns = U.getIntPref(getActivity(), PREF_START_MENU_COLUMNS, 0);
            if(savedRows > 0) forcedRows.setText(Integer.toString(savedRows));
            if(savedColumns > 0) forcedColumns.setText(Integer.toString(savedColumns));
        }

        AlertDialog dialog = new AlertDialog.Builder(getActivity())
                .setTitle(isStartMenu ? R.string.tb_start_menu_size : R.string.tb_taskbar_size)
                .setView(dialogLayout)
                .setPositiveButton(R.string.tb_action_ok, (ignored, which) -> {
                    int widthValue = parseSize(width);
                    int heightValue = parseSize(height);
                    int maxWidth = isStartMenu ? 720 : 2000;
                    int minHeight = isStartMenu ? 120 : 40;
                    int maxHeight = isStartMenu ? 1000 : 300;

                    if(widthValue < 120 || widthValue > maxWidth
                            || heightValue < minHeight || heightValue > maxHeight) {
                        U.showToast(getActivity(), R.string.tb_invalid_custom_size);
                        return;
                    }

                    SharedPreferences.Editor editor = U.getSharedPreferences(getActivity()).edit()
                            .putInt(widthKey, widthValue)
                            .putInt(heightKey, heightValue);

                    if(isStartMenu) {
                        int rowValue = parseSize(forcedRows);
                        int colValue = parseSize(forcedColumns);
                        if(rowValue < 0) rowValue = 0;
                        if(colValue < 0) colValue = 0;
                        if(rowValue > 0 && colValue > 0)
                            colValue = 0; // 二选一：同时填写时以行数为准，清空列数
                        editor.putInt(PREF_START_MENU_ROWS, rowValue)
                                .putInt(PREF_START_MENU_COLUMNS, colValue);
                    }
                    editor.apply();
                    updateSizeSummary(key);
                    U.restartTaskbar(getActivity());
                })
                .setNegativeButton(R.string.tb_action_cancel, null)
                .setNeutralButton(R.string.tb_use_default, (ignored, which) -> {
                    SharedPreferences.Editor editor = U.getSharedPreferences(getActivity()).edit()
                            .remove(widthKey)
                            .remove(heightKey);
                    if(isStartMenu)
                        editor.remove(PREF_START_MENU_ROWS).remove(PREF_START_MENU_COLUMNS);
                    editor.apply();
                    updateSizeSummary(key);
                    U.restartTaskbar(getActivity());
                })
                .create();
        dialog.setOnShowListener(ignored -> U.newHandler().post(() -> {
            width.requestFocus();
            InputMethodManager imm = (InputMethodManager) getActivity()
                    .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(width, InputMethodManager.SHOW_IMPLICIT);
        }));
        dialog.show();
    }

    private int parseSize(EditText editText) {
        try {
            return Integer.parseInt(editText.getText().toString());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void updateSizeSummary(String key) {
        if(findPreference(key) == null) return;
        boolean isStartMenu = PREF_START_MENU_SIZE.equals(key);
        int width = U.getIntPref(getActivity(),
                isStartMenu ? PREF_START_MENU_CUSTOM_WIDTH : PREF_TASKBAR_CUSTOM_WIDTH,
                isStartMenu ? 180 : 480);
        int height = U.getIntPref(getActivity(),
                isStartMenu ? PREF_START_MENU_CUSTOM_HEIGHT : PREF_TASKBAR_CUSTOM_HEIGHT,
                isStartMenu ? 240 : 60);
        findPreference(key).setSummary(getString(R.string.tb_custom_size_value, width, height));
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if(resultCode != Activity.RESULT_OK)
            return;

        if(requestCode == 123) {
            U.refreshPinnedIcons(getActivity());
            U.restartTaskbar(getActivity());
        }

        if(requestCode == U.IMAGE_REQUEST_CODE) {
            if(data.getData() == null)
                return;

            if(U.importImage(getActivity(), data.getData(), "custom_image"))
                U.restartTaskbar(getActivity());
        }
    }

    /**
     * rc6: 通用 dp 数值配置对话框——改为 SeekBar 拖动调节（原为 EditText 数字输入）。
     * 拖动过程中只更新预览文案，松手/点确定才写盘并广播刷新，避免每帧重排卡顿。
     */
    @SuppressLint("SetTextI18n")
    private void showSeekBarPicker(String key, int titleRes, int defRes,
                                   final int min, final int max) {
        SharedPreferences pref = U.getSharedPreferences(getActivity());
        final int def = getResources().getInteger(defRes);
        int current = pref.getInt(key, def);
        final int[] chosen = { Math.max(min, Math.min(max, current)) };

        View layout = View.inflate(getActivity(), R.layout.tb_seekbar_pref, null);
        SeekBar seekBar = layout.findViewById(R.id.seekbar);
        TextView valueText = layout.findViewById(R.id.seekbar_value);
        TextView blurb = layout.findViewById(R.id.blurb);
        seekBar.setMax(max - min);
        seekBar.setProgress(chosen[0] - min);
        valueText.setText(chosen[0] + " dp");
        blurb.setText(getString(titleRes) + " (" + min + "–" + max + " dp)");

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                chosen[0] = min + progress;
                valueText.setText(chosen[0] + " dp");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        new AlertDialog.Builder(getActivity())
                .setTitle(titleRes)
                .setView(layout)
                .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                    pref.edit().putInt(key, chosen[0]).apply();
                    refreshFloatingAppearanceSummaries();
                    U.sendBroadcast(getActivity(), ACTION_REFRESH_FLOATING_APPEARANCE);
                })
                .setNegativeButton(R.string.tb_action_cancel, null)
                .setNeutralButton(R.string.tb_use_default, (dialog, which) -> {
                    pref.edit().remove(key).apply();
                    refreshFloatingAppearanceSummaries();
                    U.sendBroadcast(getActivity(), ACTION_REFRESH_FLOATING_APPEARANCE);
                })
                .show();
    }

    @SuppressLint("SetTextI18n")
    private void showColorPicker(ColorPickerType type) {
        int color = -1;
        int dialogTitle = -1;

        switch(type) {
            case BACKGROUND_TINT:
                color = U.getBackgroundTint(getActivity());
                dialogTitle = R.string.tb_pref_title_background_tint;
                break;
            case ACCENT_COLOR:
                color = U.getAccentColor(getActivity());
                dialogTitle = R.string.tb_pref_title_accent_color;
                break;
            case ORB_COLOR:
                color = U.getSharedPreferences(getActivity()).getInt(PREF_FLOATING_ORB_COLOR,
                        getResources().getInteger(R.integer.tb_def_floating_orb_color));
                dialogTitle = R.string.tb_floating_orb_color;
                break;
            case HANDLE_COLOR:
                color = U.getSharedPreferences(getActivity()).getInt(PREF_FLOATING_HANDLE_COLOR,
                        getResources().getInteger(R.integer.tb_def_floating_handle_color));
                dialogTitle = R.string.tb_floating_handle_color;
                break;
        }

        alpha = Color.alpha(color);
        red = Color.red(color);
        green = Color.green(color);
        blue = Color.blue(color);

        ScrollView dialogLayout = (ScrollView) View.inflate(getActivity(), R.layout.tb_color_picker_pref, null);

        View colorPreview = dialogLayout.findViewById(R.id.color_preview);
        colorPreview.setBackgroundColor(Color.argb(alpha, red, green, blue));

        TextView hexPreview = dialogLayout.findViewById(R.id.hex_preview);
        hexPreview.setText("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());

        final TextView alphaValue = dialogLayout.findViewById(R.id.alpha_value);
        alphaValue.setText("0");

        final SeekBar alphaSeekBar = dialogLayout.findViewById(R.id.alpha_seekbar);
        alphaSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                alpha = progress;

                alphaValue.setText(Integer.toString(alpha));
                colorPreview.setBackgroundColor(Color.argb(alpha, red, green, blue));
                hexPreview.setText("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        alphaSeekBar.setProgress(Color.alpha(color));

        final TextView redValue = dialogLayout.findViewById(R.id.red_value);
        redValue.setText("0");

        final SeekBar redSeekBar = dialogLayout.findViewById(R.id.red_seekbar);
        redSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                red = progress;

                redValue.setText(Integer.toString(red));
                colorPreview.setBackgroundColor(Color.argb(alpha, red, green, blue));
                hexPreview.setText("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        redSeekBar.setProgress(Color.red(color));

        final TextView greenValue = dialogLayout.findViewById(R.id.green_value);
        greenValue.setText("0");

        final SeekBar greenSeekBar = dialogLayout.findViewById(R.id.green_seekbar);
        greenSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                green = progress;

                greenValue.setText(Integer.toString(green));
                colorPreview.setBackgroundColor(Color.argb(alpha, red, green, blue));
                hexPreview.setText("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        greenSeekBar.setProgress(Color.green(color));

        final TextView blueValue = dialogLayout.findViewById(R.id.blue_value);
        blueValue.setText("0");

        final SeekBar blueSeekBar = dialogLayout.findViewById(R.id.blue_seekbar);
        blueSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                blue = progress;

                blueValue.setText(Integer.toString(blue));
                colorPreview.setBackgroundColor(Color.argb(alpha, red, green, blue));
                hexPreview.setText("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        blueSeekBar.setProgress(Color.blue(color));

        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
        builder.setView(dialogLayout)
                .setTitle(dialogTitle)
                .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                    String preferenceId = null;
                    switch(type) {
                        case BACKGROUND_TINT:
                            preferenceId = PREF_BACKGROUND_TINT;
                            break;
                        case ACCENT_COLOR:
                            preferenceId = PREF_ACCENT_COLOR;
                            break;
                        case ORB_COLOR:
                            preferenceId = PREF_FLOATING_ORB_COLOR;
                            break;
                        case HANDLE_COLOR:
                            preferenceId = PREF_FLOATING_HANDLE_COLOR;
                            break;
                    }

                    SharedPreferences pref = U.getSharedPreferences(getActivity());
                    pref.edit().putInt(preferenceId, Color.argb(alpha, red, green, blue)).apply();

                    Preference colorPref = findPreference(preferenceId + "_pref");
                    if(colorPref != null) colorPref.setSummary("#" + String.format("%08x", Color.argb(alpha, red, green, blue)).toUpperCase());

                    // rc6: 控制球/把手颜色改后立即重绘悬浮窗，不必重启 taskbar
                    if(type == ColorPickerType.ORB_COLOR || type == ColorPickerType.HANDLE_COLOR)
                        U.sendBroadcast(getActivity(), ACTION_REFRESH_FLOATING_APPEARANCE);
                    else
                        U.restartTaskbar(getActivity());
                })
                .setNegativeButton(R.string.tb_action_cancel, null);

        AlertDialog dialog = builder.create();
        dialog.show();
    }
}
