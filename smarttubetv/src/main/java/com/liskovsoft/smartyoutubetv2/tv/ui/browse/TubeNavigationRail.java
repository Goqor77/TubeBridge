package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.util.TubeTheme;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.PageRow;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** Visual compact counterpart of the real Leanback menu; never takes D-pad focus. */
final class TubeNavigationRail extends LinearLayout {
    interface Selection { int get(); }

    private final ArrayObjectAdapter adapter;
    private final Selection selection;
    private final int itemHeight;
    private final int iconSize;
    private final Runnable refresh = this::render;

    TubeNavigationRail(Context context, ArrayObjectAdapter adapter, Selection selection) {
        super(context);
        this.adapter = adapter;
        this.selection = selection;
        itemHeight = getResources().getDimensionPixelSize(R.dimen.tube_rail_item);
        iconSize = getResources().getDimensionPixelSize(R.dimen.tube_rail_icon);
        setOrientation(VERTICAL);
        setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        setBackgroundColor(TubeTheme.color(context, R.attr.shelfBackground, R.color.scheme_grey_background));
        setFocusable(false);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setVisibility(INVISIBLE);
    }

    void showCompact(boolean visible, boolean animateIn) {
        animateIn = animateIn && !MainUIData.instance(getContext()).isLiteMode();
        animate().cancel();
        if (!visible) {
            setVisibility(INVISIBLE);
            setAlpha(1f);
            return;
        }
        setAlpha(animateIn ? 0f : 1f);
        setVisibility(VISIBLE);
        requestRefresh();
        if (animateIn) animate().alpha(1f).setDuration(140).start();
    }

    void requestRefresh() {
        removeCallbacks(refresh);
        if (getVisibility() == VISIBLE) post(refresh);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        requestRefresh();
    }

    private void clearIcons() {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof ImageView) Glide.with(getContext().getApplicationContext()).clear(child);
        }
        removeAllViews();
    }

    private void render() {
        if (getVisibility() != VISIBLE || getHeight() <= 0) return;
        clearIcons();
        int count = adapter.size();
        if (count == 0) return;
        int capacity = Math.min(count, Math.max(1, getHeight() / itemHeight));
        int selected = selection.get();
        int anchor = Math.max(0, Math.min(selected, count - 1));
        int start = Math.max(0, Math.min(anchor - capacity / 2, count - capacity));
        for (int i = start; i < start + capacity; i++) {
            Object item = adapter.get(i);
            if (!(item instanceof PageRow)) continue;
            if (!(((PageRow) item).getHeaderItem() instanceof SectionHeaderItem)) continue;
            SectionHeaderItem header = (SectionHeaderItem) ((PageRow) item).getHeaderItem();
            ImageView icon = new ImageView(getContext());
            LayoutParams params = new LayoutParams(itemHeight, itemHeight);
            int pad = (itemHeight - iconSize) / 2;
            icon.setPadding(pad, pad, pad, pad);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setFocusable(false);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            icon.setBackgroundResource(TubeTheme.resource(getContext(), R.attr.tubeRailBackground, R.drawable.tube_rail_item));
            icon.setSelected(i == selected);
            int resId = header.getResId() > 0 ? header.getResId() : R.drawable.header_default;
            icon.setImageResource(resId);
            if (header.getIconUrl() != null) {
                Glide.with(getContext().getApplicationContext()).load(header.getIconUrl())
                        .circleCrop().override(iconSize, iconSize).placeholder(resId).error(resId).into(icon);
            } else {
                icon.setColorFilter(TubeTheme.color(getContext(), i == selected ? R.attr.tubeText : R.attr.tubeSecondaryText,
                        i == selected ? android.R.color.white : R.color.tube_metadata));
            }
            addView(icon, params);
        }
    }

    void dispose() {
        removeCallbacks(refresh);
        animate().cancel();
        clearIcons();
    }
}
