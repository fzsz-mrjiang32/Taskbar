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

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.InputStream;

/**
 * 按目标尺寸采样解码本地图片，避免把 8000×6000 的原图整张读进内存。
 *
 * <p>叠加桌面是常驻窗口，壁纸解码失败或 OOM 会直接拖垮进程，所以这里所有异常
 * （包括 {@link OutOfMemoryError}）都收敛为返回 null，调用方退回到纯色背景。</p>
 */
public final class WallpaperLoader {

    private WallpaperLoader() {}

    public static Bitmap decode(Context context, Uri uri, int maxWidth, int maxHeight) {
        if(context == null || uri == null) return null;

        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }

            if(bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int targetWidth = Math.max(1, maxWidth);
            int targetHeight = Math.max(1, maxHeight);

            int sample = 1;
            while(bounds.outWidth / (sample * 2) >= targetWidth
                    && bounds.outHeight / (sample * 2) >= targetHeight) {
                sample *= 2;
            }

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;

            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, options);
            }
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }
}
