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

package com.farmerbb.taskbar.util;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * rc6: 按「组件类别」覆盖悬浮 widget 的全局外观参数（例如搜索框露出幅度大、播放器小）。
 *
 * <p>刻意不引用任何 Android 类，便于纯 JVM 单测。每类保存若干可空 Integer：
 * null 表示继承全局值，非 null 表示该类专用值。</p>
 */
public final class WidgetAppearanceOverride {

    public static final String CATEGORY_SEARCH = "search";
    public static final String CATEGORY_PLAYER = "player";
    public static final String CATEGORY_OTHER = "other";

    public static final String[] CATEGORIES = {
            CATEGORY_SEARCH, CATEGORY_PLAYER, CATEGORY_OTHER
    };

    /** 可被类别覆盖的参数 key。 */
    public static final String PARAM_EXPOSE = "expose";
    public static final String PARAM_RADIUS = "radius";

    public static final String[] PARAMS = { PARAM_EXPOSE, PARAM_RADIUS };

    /** category -> (param -> 覆盖值；null 表示继承全局)。 */
    private final Map<String, Map<String, Integer>> overrides = new LinkedHashMap<>();

    public WidgetAppearanceOverride() {
        for(String category : CATEGORIES) overrides.put(category, new LinkedHashMap<>());
    }

    /** 设置/清除某类别某参数的覆盖值（null 表示清除，恢复继承全局）。 */
    public void set(String category, String param, Integer value) {
        Map<String, Integer> params = overrides.get(category);
        if(params == null) return;
        if(value == null) params.remove(param);
        else params.put(param, value);
    }

    /** 返回覆盖值，null 表示该类未覆盖该参数（应继承全局）。 */
    public Integer get(String category, String param) {
        Map<String, Integer> params = overrides.get(category);
        if(params == null) return null;
        return params.get(param);
    }

    /**
     * 按 provider 组件名与 label 推断类别。仅做关键字匹配，规则集中在此处，便于维护。
     */
    public static String categorize(String componentName, String label) {
        String text = ((componentName == null ? "" : componentName) + " "
                + (label == null ? "" : label)).toLowerCase(Locale.ROOT);
        // 播放器关键字先判：YouTube 包名含 google，若先判 search 会误归类
        if(text.contains("player") || text.contains("music")
                || text.contains("spotify") || text.contains("youtube")
                || text.contains("video") || text.contains("audio")) {
            return CATEGORY_PLAYER;
        }
        if(text.contains("search") || text.contains("firefox")
                || text.contains("browser") || text.contains("duckduckgo")
                || text.contains("bing") || text.contains("google")) {
            return CATEGORY_SEARCH;
        }
        return CATEGORY_OTHER;
    }

    /** 序列化为紧凑字符串：category=param:value,param:value|...，空覆盖省略。 */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for(String category : CATEGORIES) {
            Map<String, Integer> params = overrides.get(category);
            if(params == null || params.isEmpty()) continue;
            if(sb.length() > 0) sb.append('|');
            sb.append(category).append('=');
            boolean first = true;
            for(String param : PARAMS) {
                Integer value = params.get(param);
                if(value == null) continue;
                if(!first) sb.append(',');
                sb.append(param).append(':').append(value);
                first = false;
            }
        }
        return sb.toString();
    }

    /** 反序列化；任何格式错误都安全忽略对应片段。 */
    public static WidgetAppearanceOverride deserialize(String stored) {
        WidgetAppearanceOverride result = new WidgetAppearanceOverride();
        if(stored == null || stored.isEmpty()) return result;
        for(String section : stored.split("\\|", -1)) {
            if(section.isEmpty()) continue;
            int eq = section.indexOf('=');
            if(eq <= 0) continue;
            String category = section.substring(0, eq);
            if(!result.overrides.containsKey(category)) continue;
            for(String pair : section.substring(eq + 1).split(",", -1)) {
                // 单条格式错误只跳过该条，不影响整张表的其余配置
                try {
                    int colon = pair.indexOf(':');
                    if(colon <= 0) continue;
                    String param = pair.substring(0, colon);
                    int value = Integer.parseInt(pair.substring(colon + 1));
                    result.set(category, param, value);
                } catch (RuntimeException ignored) {}
            }
        }
        return result;
    }
}
