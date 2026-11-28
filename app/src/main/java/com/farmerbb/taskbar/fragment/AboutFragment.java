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
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.preference.Preference;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.farmerbb.taskbar.BuildConfig;
import com.farmerbb.taskbar.R;
import com.farmerbb.taskbar.activity.MainActivity;
import com.farmerbb.taskbar.util.U;

import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

import static com.farmerbb.taskbar.util.Constants.*;

public class AboutFragment extends SettingsFragment {

    // Constants.java 边界外，主入口 key 先以局部常量绑定
    private static final String PREF_PREF_SCREEN_OVERLAY_DESKTOP = "pref_screen_overlay_desktop";

    private int noThanksCount = 0;

    @Override
    protected void loadPrefs() {
        // Add preferences
        addPreferencesFromResource(R.xml.tb_pref_base);
        addPreferencesFromResource(R.xml.tb_pref_about);

        boolean isLibrary = U.isLibrary(getActivity());
        if(!isLibrary) {
            SharedPreferences pref = U.getSharedPreferences(getActivity());
            if(getActivity().getPackageName().equals(BuildConfig.BASE_APPLICATION_ID)
                    && U.isPlayStoreInstalled(getActivity())
                    && U.isPlayStoreRelease(getActivity())
                    && !U.isSystemApp(getActivity())
                    && !pref.getBoolean(PREF_HIDE_DONATE, false)) {
                findPreference(PREF_DONATE).setOnPreferenceClickListener(this);
            } else
                getPreferenceScreen().removePreference(findPreference("donate_category"));
        }

        // Set OnClickListeners for certain preferences
        if(U.canEnableFreeform(getActivity()))
            findPreference(PREF_PREF_SCREEN_FREEFORM).setOnPreferenceClickListener(this);
        else
            getPreferenceScreen().removePreference(findPreference(PREF_PREF_SCREEN_FREEFORM));

        if(U.isDesktopModeSupported(getActivity()) && !isLibrary) {
            findPreference(PREF_PREF_SCREEN_DESKTOP_MODE).setOnPreferenceClickListener(this);
            findPreference(PREF_PREF_SCREEN_DESKTOP_MODE).setIcon(getDesktopModeDrawable());
        } else
            getPreferenceScreen().removePreference(findPreference(PREF_PREF_SCREEN_DESKTOP_MODE));

        findPreference(PREF_PREF_SCREEN_GENERAL).setOnPreferenceClickListener(this);
        findPreference(PREF_PREF_SCREEN_APPEARANCE).setOnPreferenceClickListener(this);
        findPreference(PREF_PREF_SCREEN_RECENT_APPS).setOnPreferenceClickListener(this);
        findPreference(PREF_PREF_SCREEN_ADVANCED).setOnPreferenceClickListener(this);
        findPreference(PREF_PREF_SCREEN_ABOUT).setOnPreferenceClickListener(this);
        findPreference(PREF_PREF_SCREEN_OVERLAY_DESKTOP).setOnPreferenceClickListener(this);
        // rc6: 叠加桌面入口换成专用图标并统一缩放，与桌面模式图标大小协调
        findPreference(PREF_PREF_SCREEN_OVERLAY_DESKTOP)
                .setIcon(resizeSettingsIcon(R.drawable.tb_overlay_desktop));

        // 版权声明已移到「关于任务栏」独立页，主页不再显示
        Preference about = findPreference(PREF_ABOUT);
        if(about != null) getPreferenceScreen().removePreference(about);
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        activity.setTitle(((MainActivity) getActivity()).getAboutFragmentTitle());
        ActionBar actionBar = activity.getSupportActionBar();
        if(actionBar != null)
            actionBar.setDisplayHomeAsUpEnabled(((MainActivity) getActivity()).getAboutFragmentBackArrow());
    }

    @Override
    public boolean onPreferenceClick(final Preference p) {
        final SharedPreferences pref = U.getSharedPreferences(getActivity());

        switch(p.getKey()) {
            case PREF_PREF_SCREEN_ABOUT:
                navigateTo(new AboutTaskbarFragment());
                break;
            case PREF_DONATE:
                NumberFormat format = NumberFormat.getCurrencyInstance();
                format.setCurrency(Currency.getInstance(Locale.US));

                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle(R.string.tb_pref_title_donate)
                        .setMessage(getString(R.string.tb_dialog_donate_message, format.format(1.99)))
                        .setPositiveButton(R.string.tb_action_ok, (dialog, which) -> {
                            Intent intent2 = new Intent(Intent.ACTION_VIEW);
                            intent2.setData(Uri.parse("https://play.google.com/store/apps/details?id=" + BuildConfig.PAID_APPLICATION_ID));
                            intent2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

                            try {
                                startActivity(intent2);
                            } catch (ActivityNotFoundException ignored) {}
                        })
                        .setNegativeButton(noThanksCount == 2 ? R.string.tb_action_dont_show_again : R.string.tb_action_no_thanks, (dialog, which) -> {
                            noThanksCount++;

                            if(noThanksCount == 3) {
                                pref.edit().putBoolean(PREF_HIDE_DONATE, true).apply();
                                getPreferenceScreen().removePreference(findPreference("donate_category"));
                            }
                        });

                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            case PREF_PREF_SCREEN_GENERAL:
                navigateTo(new GeneralFragment());
                break;
            case PREF_PREF_SCREEN_APPEARANCE:
                navigateTo(new AppearanceFragment());
                break;
            case PREF_PREF_SCREEN_RECENT_APPS:
                navigateTo(new RecentAppsFragment());
                break;
            case PREF_PREF_SCREEN_FREEFORM:
                navigateTo(new FreeformModeFragment());
                break;
            case PREF_PREF_SCREEN_DESKTOP_MODE:
                navigateTo(new DesktopModeFragment());
                break;
            case PREF_PREF_SCREEN_OVERLAY_DESKTOP:
                navigateTo(new OverlayDesktopFragment());
                break;
            case PREF_PREF_SCREEN_ADVANCED:
                navigateTo(new AdvancedFragment());
                break;
        }

        return super.onPreferenceClick(p);
    }

    private Drawable getDesktopModeDrawable() {
        return resizeSettingsIcon(R.drawable.tb_desktop_mode);
    }

    /** rc6: 统一入口图标尺寸，保证各入口图标大小一致。 */
    private Drawable resizeSettingsIcon(int drawableRes) {
        Drawable loadedIcon = ContextCompat.getDrawable(getActivity(), drawableRes);
        if(loadedIcon == null) return null;

        return U.resizeDrawable(getActivity(), loadedIcon, R.dimen.tb_settings_icon_size);
    }
}