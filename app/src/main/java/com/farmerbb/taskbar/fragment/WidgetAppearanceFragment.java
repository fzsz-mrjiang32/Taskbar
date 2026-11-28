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

package com.farmerbb.taskbar.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceScreen;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.util.U;
import com.farmerbb.taskbar.util.WidgetAppearanceOverride;

import static com.farmerbb.taskbar.util.Constants.*;

/**
 * rc6: 「按组件类别覆盖全局外观」配置表。
 *
 * <p>列出搜索框 / 播放器 / 其他三个类别，每类可分别覆盖「露出幅度」「控制球半径」。
 * 未设置（继承全局）的项显示默认值；点某项弹 SeekBar 调节，还可恢复继承全局。</p>
 */
public class WidgetAppearanceFragment extends SettingsFragment {

    private WidgetAppearanceOverride overrides;

    @Override
    protected void loadPrefs() {
        overrides = U.getWidgetAppearanceOverrides(getActivity());
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(getActivity());
        setPreferenceScreen(screen);

        String[] catTitles = getResources().getStringArray(R.array.tb_widget_category_list);
        String[] paramTitles = getResources().getStringArray(R.array.tb_widget_param_list);

        for(int c = 0; c < WidgetAppearanceOverride.CATEGORIES.length; c++) {
            final String category = WidgetAppearanceOverride.CATEGORIES[c];
            PreferenceCategory group = new PreferenceCategory(getActivity());
            group.setTitle(catTitles.length > c ? catTitles[c] : category);
            screen.addPreference(group);

            for(int p = 0; p < WidgetAppearanceOverride.PARAMS.length; p++) {
                final String param = WidgetAppearanceOverride.PARAMS[p];
                Preference entry = new Preference(getActivity());
                entry.setKey(category + "_" + param);
                entry.setTitle(paramTitles.length > p ? paramTitles[p] : param);
                final int ci = c, pi = p;
                entry.setOnPreferenceClickListener(preference -> {
                    showOverridePicker(category, param,
                            catTitles.length > ci ? catTitles[ci] : category,
                            paramTitles.length > pi ? paramTitles[pi] : param);
                    return true;
                });
                group.addPreference(entry);
            }
        }

        refreshSummaries();
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(R.string.tb_widget_appearance_overrides);
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true);
    }

    private void refreshSummaries() {
        String inherit = getString(R.string.tb_widget_override_inherit);
        for(String category : WidgetAppearanceOverride.CATEGORIES) {
            for(String param : WidgetAppearanceOverride.PARAMS) {
                Preference entry = findPreference(category + "_" + param);
                if(entry == null) continue;
                Integer value = overrides.get(category, param);
                entry.setSummary(value == null ? inherit : value + " dp");
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private void showOverridePicker(final String category, final String param,
                                    String categoryTitle, String paramTitle) {
        int global;
        int min, max, def;
        if(WidgetAppearanceOverride.PARAM_EXPOSE.equals(param)) {
            global = U.getIntPrefWithDefault(getActivity(), PREF_FLOATING_HANDLE_EXPOSE);
            min = 2; max = 96;
            def = getResources().getInteger(R.integer.tb_def_floating_handle_expose);
        } else {
            global = U.getIntPrefWithDefault(getActivity(), PREF_FLOATING_ORB_RADIUS);
            min = 4; max = 72;
            def = getResources().getInteger(R.integer.tb_def_floating_orb_radius);
        }
        Integer current = overrides.get(category, param);
        final int[] chosen = { current == null ? global : current };

        View layout = View.inflate(getActivity(), R.layout.tb_seekbar_pref, null);
        SeekBar seekBar = layout.findViewById(R.id.seekbar);
        TextView valueText = layout.findViewById(R.id.seekbar_value);
        TextView blurb = layout.findViewById(R.id.blurb);
        seekBar.setMax(max - min);
        seekBar.setProgress(Math.max(0, Math.min(max - min, chosen[0] - min)));
        valueText.setText(chosen[0] + " dp");
        blurb.setText(categoryTitle + " · " + paramTitle + " (" + min + "–" + max + " dp)");

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                chosen[0] = min + progress;
                valueText.setText(chosen[0] + " dp");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        new AlertDialog.Builder(getActivity())
                .setTitle(paramTitle)
                .setView(layout)
                .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                    overrides.set(category, param, chosen[0]);
                    commit();
                })
                .setNeutralButton(R.string.tb_widget_override_inherit_button, (dialog, which) -> {
                    overrides.set(category, param, null);
                    commit();
                })
                .setNegativeButton(R.string.tb_action_cancel, null)
                .show();
    }

    private void commit() {
        U.saveWidgetAppearanceOverrides(getActivity(), overrides);
        refreshSummaries();
        U.sendBroadcast(getActivity(), ACTION_REFRESH_FLOATING_APPEARANCE);
    }
}
