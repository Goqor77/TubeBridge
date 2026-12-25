package com.liskovsoft.smartyoutubetv2.tv.util;

import android.content.Context;
import android.app.ActivityManager;
import android.os.Build;

import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory;
import com.bumptech.glide.module.AppGlideModule;

/**
 * https://bumptech.github.io/glide/doc/configuration.html#disk-cache<br/>
 * https://stackoverflow.com/questions/46108915/how-to-increase-the-cache-size-in-glide-android
 */
@GlideModule
public class GlideCachingModule extends AppGlideModule {
    private final static long CACHE_SIZE = 10 * 1024 * 1024; // 10 MB

    @Override
    public void applyOptions(Context context, GlideBuilder builder) {
        //if (MyApplication.from(context).isTest())
        //    return; // NOTE: StatFs will crash on robolectric.

        // Limit cache size
        // Disk cache only: never increase the bitmap memory cache or GPU allocation.
        long cacheSize = CACHE_SIZE;
        try {
            ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            boolean lowRam = manager == null || (Build.VERSION.SDK_INT >= 19 && manager.isLowRamDevice());
            long free = context.getCacheDir().getUsableSpace();
            if (!lowRam && free >= 1024L * 1024 * 1024) {
                cacheSize = 32L * 1024 * 1024;
            } else if (!lowRam && free >= 512L * 1024 * 1024) {
                cacheSize = 16L * 1024 * 1024;
            }
        } catch (RuntimeException ignored) {
            // Storage unavailable: preserve the original size.
        }
        if (com.liskovsoft.smartyoutubetv2.common.utils.TubeMemoryGuard.constrained(context)) {
            com.bumptech.glide.load.engine.cache.MemorySizeCalculator sizes =
                    new com.bumptech.glide.load.engine.cache.MemorySizeCalculator.Builder(context)
                            .setMemoryCacheScreens(1f).setBitmapPoolScreens(1f).build();
            builder.setMemorySizeCalculator(sizes);
        }
        builder.setDiskCache(new InternalCacheDiskCacheFactory(context, cacheSize));
    }
}
