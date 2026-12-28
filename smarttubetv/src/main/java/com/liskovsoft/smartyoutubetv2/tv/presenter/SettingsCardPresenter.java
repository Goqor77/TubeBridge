package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.util.TubeTheme;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.leanback.widget.Presenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

public class SettingsCardPresenter extends Presenter {
    private final int mCardWidthPx;

    public SettingsCardPresenter(int cardWidthPx) {
        mCardWidthPx = cardWidthPx;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();
        View container = LayoutInflater.from(context).inflate(R.layout.settings_card, parent, false);
        container.getLayoutParams().width = mCardWidthPx;
        container.setOnFocusChangeListener((v, focused) -> applyStyle(v, focused));
        applyStyle(container, false);
        return new ViewHolder(container);
    }

    private void applyStyle(View view, boolean focused) {
        Context context = view.getContext();
        int background = TubeTheme.color(context, R.attr.tubeSurface, R.color.tube_surface_dark);
        float luminance = (0.299f * Color.red(background) + 0.587f * Color.green(background) + 0.114f * Color.blue(background)) / 255f;
        int textColor = focused || luminance > 0.60f ? Color.rgb(17, 17, 17) : Color.WHITE;
        int detailColor = focused || luminance > 0.60f ? Color.rgb(70, 70, 70) : Color.rgb(215, 215, 215);
        GradientDrawable shape = new GradientDrawable();
        float density = context.getResources().getDisplayMetrics().density;
        shape.setCornerRadius(16 * density);
        shape.setColor(focused ? Color.WHITE : background);
        int border = focused ? (luminance > 0.60f ? Color.rgb(24, 24, 24) : Color.WHITE)
                : (luminance > 0.60f ? 0x22000000 : 0x24FFFFFF);
        shape.setStroke(Math.max(1, Math.round((focused ? 2 : 1) * density)), border);
        view.setBackground(shape);
        ((TextView) view.findViewById(R.id.settings_title)).setTextColor(textColor);
        ((TextView) view.findViewById(R.id.tube_settings_description)).setTextColor(detailColor);
        ((TextView) view.findViewById(R.id.tube_settings_chevron)).setTextColor(detailColor);
        ImageView icon = view.findViewById(R.id.settings_image);
        GradientDrawable badge = new GradientDrawable();
        badge.setCornerRadius(12 * density);
        badge.setColor(focused || luminance > 0.60f ? 0x14B00020 : 0x26FF244B);
        icon.setBackground(badge);
        icon.setColorFilter(focused || luminance > 0.60f ? Color.rgb(176, 0, 32) : Color.rgb(255, 117, 138));
    }

    @Override
    public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        SettingsItem settings = (SettingsItem) item;
        View view = viewHolder.view;
        TextView title = view.findViewById(R.id.settings_title);
        TextView description = view.findViewById(R.id.tube_settings_description);
        ImageView icon = view.findViewById(R.id.settings_image);
        title.setText(settings.title);
        description.setText(settings.description);
        description.setVisibility(settings.description == null || settings.description.isEmpty() ? View.GONE : View.VISIBLE);
        if (settings.imageResId > 0) {
            icon.setImageResource(settings.imageResId);
            icon.setVisibility(View.VISIBLE);
        } else {
            icon.setImageDrawable(null);
            icon.setVisibility(View.GONE);
        }
        view.setContentDescription(settings.description == null ? settings.title : settings.title + ", " + settings.description);
        applyStyle(view, view.hasFocus());
    }

    @Override
    public void onUnbindViewHolder(ViewHolder viewHolder) {
        View view = viewHolder.view;
        TextView title = view.findViewById(R.id.settings_title);
        title.setText(null);
        ((TextView) view.findViewById(R.id.tube_settings_description)).setText(null);
        ((ImageView) view.findViewById(R.id.settings_image)).setImageDrawable(null);
        view.setContentDescription(null);
    }
}
