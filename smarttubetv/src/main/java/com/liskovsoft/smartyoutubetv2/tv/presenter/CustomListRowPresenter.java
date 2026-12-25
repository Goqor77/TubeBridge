package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.util.TypedValue;
import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.ListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class CustomListRowPresenter extends ListRowPresenter {
    public CustomListRowPresenter() {
        super(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
    }

    public CustomListRowPresenter(Context context) {
        super(context != null && MainUIData.instance(context).isLiteMode()
                        ? FocusHighlight.ZOOM_FACTOR_NONE
                        : (isTubeStyle(context) ? FocusHighlight.ZOOM_FACTOR_XSMALL : ViewUtil.FOCUS_ZOOM_FACTOR),
                ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
    }

    private static boolean isTubeStyle(Context context) {
        TypedValue value = new TypedValue();
        return context != null && context.getTheme().resolveAttribute(R.attr.tubeCardStyle, value, true)
                && value.data != 0;
    }
}
