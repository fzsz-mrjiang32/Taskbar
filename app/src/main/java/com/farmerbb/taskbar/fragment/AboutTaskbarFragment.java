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

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.Preference;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

import com.farmerbb.taskbar.BuildConfig;
import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.util.U;

import java.util.Calendar;
import java.util.TimeZone;

/** 「关于任务栏」独立页：版权声明、致谢与原作者/本 Fork 仓库地址。 */
public class AboutTaskbarFragment extends SettingsFragment {

    private static final String PREF_ABOUT_TASKBAR_DESCRIPTION = "about_taskbar_description";
    private static final String PREF_ABOUT_TASKBAR_REPO_ORIGINAL = "about_taskbar_repo_original";
    private static final String PREF_ABOUT_TASKBAR_REPO_NEW = "about_taskbar_repo_new";

    @Override
    protected void loadPrefs() {
        addPreferencesFromResource(R.xml.tb_pref_about_taskbar);

        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("America/Denver"));
        calendar.setTimeInMillis(BuildConfig.TIMESTAMP);
        int year = calendar.get(Calendar.YEAR);

        Preference description = findPreference(PREF_ABOUT_TASKBAR_DESCRIPTION);
        if(description != null) {
            if(U.isConsumerBuild(getActivity())) {
                String emoji = new String(Character.toChars(0x1F601));
                description.setSummary(getString(R.string.tb_pref_about_description, year, emoji));
            } else
                description.setSummary(getString(R.string.tb_pref_about_description_alt, year));
        }

        Preference repoOriginal = findPreference(PREF_ABOUT_TASKBAR_REPO_ORIGINAL);
        if(repoOriginal != null)
            repoOriginal.setOnPreferenceClickListener(p -> {
                openRepoUrl(R.string.tb_about_repo_original_url);
                return true;
            });

        Preference repoNew = findPreference(PREF_ABOUT_TASKBAR_REPO_NEW);
        if(repoNew != null)
            repoNew.setOnPreferenceClickListener(p -> {
                openRepoUrl(R.string.tb_about_repo_new_url);
                return true;
            });
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(R.string.tb_pref_header_about);
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null)
            actionBar.setDisplayHomeAsUpEnabled(true);
    }

    private void openRepoUrl(int urlResId) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(getString(urlResId)));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {}
    }
}
