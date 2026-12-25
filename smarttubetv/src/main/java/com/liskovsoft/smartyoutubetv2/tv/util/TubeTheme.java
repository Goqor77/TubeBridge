package com.liskovsoft.smartyoutubetv2.tv.util;

import android.content.Context;
import android.util.TypedValue;
import androidx.core.content.ContextCompat;

public final class TubeTheme {
    private TubeTheme() { }
    public static int resource(Context context, int attr, int fallback) {
        TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(attr, value, true) && value.resourceId != 0
                ? value.resourceId : fallback;
    }
    public static int color(Context context, int attr, int fallback) {
        return ContextCompat.getColor(context, resource(context, attr, fallback));
    }
}
