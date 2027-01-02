package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.app.Activity;
import android.graphics.Typeface;
import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.util.TubeTheme;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Build.VERSION;
import android.util.Pair;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Presenter;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageCardView;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/*
 * A CardPresenter is used to generate Views and bind Objects to them on demand.
 * It contains an Image CardView
 */
public class VideoCardPresenter extends LongClickPresenter {
    private static final String TAG = VideoCardPresenter.class.getSimpleName();
    private int mDefaultBackgroundColor = -1;
    private int mDefaultTextColor = -1;
    private int mSelectedBackgroundColor = -1;
    private int mSelectedTextColor = -1;
    private boolean mTubeCardStyle;
    private boolean mAnimateThumbnails;
    private int mCardPreviewType;
    private int mThumbQuality;
    private int mWidth;
    private int mHeight;
    // 0: existing grid sizing; 1: home hero shelf; 2: home regular shelf; 3: player suggestions.
    private final int mHomeShelf;

    public VideoCardPresenter() { this(0); }
    public VideoCardPresenter(int homeShelf) { mHomeShelf = homeShelf; }


    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();
        TypedValue tubeStyle = new TypedValue();
        mTubeCardStyle = VERSION.SDK_INT >= 21 && context.getTheme().resolveAttribute(
                R.attr.tubeCardStyle, tubeStyle, true) && tubeStyle.data != 0;

        mAnimateThumbnails = mTubeCardStyle && !MainUIData.instance(context).isLiteMode();

        mDefaultBackgroundColor =
            ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardDefaultBackground));
        mDefaultTextColor =
                TubeTheme.color(context, R.attr.tubeText, R.color.card_default_text);
        mSelectedBackgroundColor =
                ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardSelectedBackground));
        mSelectedTextColor =
                ContextCompat.getColor(context, R.color.card_selected_text_grey);

        mCardPreviewType = getCardPreviewType(context);
        mThumbQuality = getThumbQuality(context);

        boolean isCardMultilineTitleEnabled = isCardMultilineTitleEnabled(context);
        boolean isCardMultilineSubtitleEnabled = isCardMultilineSubtitleEnabled(context);
        boolean isCardTextAutoScrollEnabled = isCardTextAutoScrollEnabled(context);
        float cardTextScrollSpeed = getCardTextScrollSpeed(context);

        updateDimensions(context);

        ComplexImageCardView cardView = new ComplexImageCardView(context) {
            @Override
            public void setSelected(boolean selected) {
                updateCardBackgroundColor(this, selected);
                super.setSelected(selected);
            }
        };

        if (mTubeCardStyle) {
            View thumbnail = cardView.findViewById(R.id.main_image_wrapper);
            if (thumbnail != null) {
                thumbnail.setBackgroundResource(R.drawable.tube_thumbnail_base);
                thumbnail.setClipToOutline(true);
            }
        }
        if (mTubeCardStyle) {
            TextView title = cardView.findViewById(R.id.title_text);
            TextView metadata = cardView.findViewById(R.id.content_text);
            if (title != null) title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            if (metadata != null) metadata.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        boolean homeLayout = mTubeCardStyle && mHomeShelf != 0;
        cardView.setTitleLinesNum(homeLayout || isCardMultilineTitleEnabled ? 2 : 1);
        cardView.setContentLinesNum(homeLayout || isCardMultilineSubtitleEnabled ? 2 : 1);
        if (homeLayout) {
            TextView title = cardView.findViewById(R.id.title_text);
            TextView metadata = cardView.findViewById(R.id.content_text);
            if (title != null) title.setTextSize(TypedValue.COMPLEX_UNIT_SP, mHomeShelf == 1 ? 19 : 16);
            if (metadata != null) metadata.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        }
        cardView.enableTextAutoScroll(isCardTextAutoScrollEnabled);
        cardView.setTextScrollSpeed(cardTextScrollSpeed);
        cardView.setFocusable(true);
        cardView.setFocusableInTouchMode(true);
        cardView.enableBadge(isBadgeEnabled());
        cardView.enableTitle(isTitleEnabled());
        cardView.enableContent(isContentEnabled());
        cardView.setBackgroundColor(mDefaultBackgroundColor); // background is temporarily visible during animations
        //if (VERSION.SDK_INT >= 23 && MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)) {
        //    cardView.setForeground(ContextCompat.getDrawable(context, R.drawable.lb_card_outline));
        //}
        updateCardBackgroundColor(cardView, false);
        return new ViewHolder(cardView);
    }

    private void updateCardBackgroundColor(ComplexImageCardView view, boolean selected) {
        int backgroundColor = selected ? mSelectedBackgroundColor : mDefaultBackgroundColor;
        int textColor = selected ? mSelectedTextColor : mDefaultTextColor;
        if (mTubeCardStyle) {
            backgroundColor = mDefaultBackgroundColor;
            textColor = mHomeShelf != 0 && !selected
                    ? TubeTheme.color(view.getContext(), R.attr.tubeSecondaryText, R.color.tube_metadata) : mDefaultTextColor;
            View image = view.findViewById(R.id.main_image_wrapper);
            if (image != null && VERSION.SDK_INT >= 23) {
                android.graphics.drawable.GradientDrawable outline = new android.graphics.drawable.GradientDrawable();
                outline.setColor(android.graphics.Color.TRANSPARENT);
                outline.setCornerRadius(view.getResources().getDimension(R.dimen.lb_rounded_rect_corner_radius));
                outline.setStroke(Math.max(1, Math.round((mHomeShelf == 1 ? 4 : 3) * view.getResources().getDisplayMetrics().density)),
                        TubeTheme.color(view.getContext(), R.attr.tubeFocusColor, R.color.tube_focus));
                image.setForeground(selected ? outline : null);
            }
        }

        // Both background colors should be set because the view's
        // background is temporarily visible during animations.
        // NOTE: has visual bug with rounded corners
        //view.setBackgroundColor(backgroundColor);

        View infoField = view.findViewById(R.id.info_field);
        if (infoField != null) {
            infoField.setBackgroundColor(backgroundColor);
        }

        TextView titleText = view.findViewById(R.id.title_text);
        if (titleText != null) {
            titleText.setTextColor(textColor);
        }
        TextView contentText = view.findViewById(R.id.content_text);
        if (contentText != null) {
            contentText.setTextColor(mTubeCardStyle ? TubeTheme.color(view.getContext(), R.attr.tubeSecondaryText, R.color.tube_metadata) : textColor);
        }
    }

    @Override
    public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);

        Video video = (Video) item;

        ComplexImageCardView cardView = (ComplexImageCardView) viewHolder.view;
        Context context = cardView.getContext();

        cardView.setTitleText(video.getTitle());
        cardView.setContentText(video.getSecondTitle());
        // Count progress that very close to zero. E.g. when user closed video immediately.
        cardView.setProgress(video.percentWatched > 0 && video.percentWatched < 1 ? 1 : Math.round(video.percentWatched));
        cardView.setBadgeText(
                video.hasNewContent ? context.getString(R.string.badge_new_content) :
                video.isLive ? context.getString(R.string.badge_live) :
                video.isShorts ? context.getString(R.string.header_shorts).toUpperCase() :
                video.badge
        );
        cardView.setBadgeColor(video.hasNewContent || video.isLive || video.isUpcoming || (mTubeCardStyle && video.isShorts) ?
                ContextCompat.getColor(context, R.color.dark_red) : ContextCompat.getColor(context, R.color.black));

        cardView.setPreview(null);
        mCardPreviewType = getCardPreviewType(cardView.getContext());
        if (mCardPreviewType != MainUIData.CARD_PREVIEW_DISABLED && !com.liskovsoft.smartyoutubetv2.common.utils.TubeMemoryGuard.constrained(cardView.getContext())) {
            cardView.setPreview(video);
            cardView.setMute(mCardPreviewType == MainUIData.CARD_PREVIEW_MUTED);
        }

        cardView.setMainImageDimensions(mWidth, mHeight);

        if (context instanceof Activity && ((Activity) context).isDestroyed()) {
            // Glide.with(context): IllegalArgumentException: You cannot start a load for a destroyed activity
            return;
        }

        // A recycled ImageCardView hides its image when cleared. Restore it before loading.
        cardView.getMainImageView().setVisibility(View.VISIBLE);
        com.bumptech.glide.RequestBuilder<Drawable> request = Glide.with(context)
                .load(ClickbaitRemover.updateThumbnail(video, mThumbQuality))
                .apply(ViewUtil.glideOptions())
                .placeholder(mTubeCardStyle ? R.drawable.tube_thumbnail_base : R.drawable.card_placeholder)
                // improve image compression on low end devices
                .override(mWidth, mHeight)
                .priority(cardView.hasFocus() ? com.bumptech.glide.Priority.IMMEDIATE : cardView.isShown() ? com.bumptech.glide.Priority.NORMAL : com.bumptech.glide.Priority.LOW)
                // com.liskovsoft.smartyoutubetv2.tv.util.CacheGlideModule
                // Cache makes app crashing on old android versions
                .diskCacheStrategy(VERSION.SDK_INT > 21 ? DiskCacheStrategy.ALL : DiskCacheStrategy.NONE)
                .listener(mErrorListener)
                .error(
                    // Updated thumbnail url not found
                    Glide.with(context)
                        .load(video.cardImageUrl) // always working
                        .apply(ViewUtil.glideOptions())
                        .override(mWidth, mHeight)
                        .listener(mErrorListener)
                        .error(R.drawable.card_placeholder) // R.color.lb_grey
                );
        if (mAnimateThumbnails) {
            request.transition(DrawableTransitionOptions.withCrossFade(140));
        }
        request.into(cardView.getMainImageView());
    }

    @Override
    public void onUnbindViewHolder(Presenter.ViewHolder viewHolder) {
        super.onUnbindViewHolder(viewHolder);

        ComplexImageCardView cardView = (ComplexImageCardView) viewHolder.view;

        // Stop preview even if its weak Video reference was already collected.
        cardView.setPreview(null);
        // Remove references to images so that the garbage collector can free up memory.
        cardView.setBadgeImage(null);
        cardView.setMainImage(null);

        // Cleanup Glide resources. https://chatgpt.com/share/682120c5-e428-8010-b848-371b2dec0cd5
        Glide.with(cardView.getContext().getApplicationContext()).clear(cardView.getMainImageView());
    }

    private void updateDimensions(Context context) {
        Pair<Integer, Integer> dimens = getCardDimensPx(context);

        mWidth = dimens.first;
        mHeight = dimens.second;
    }
    
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        // Keep the existing playback suggestions size; all normal browse cards
        // share the Home size through GridFragmentHelper (including search).
        if (mHomeShelf == 3) {
            int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
            int screenHeight = context.getResources().getDisplayMetrics().heightPixels;
            if (screenWidth > screenHeight) {
                int width = Math.round(screenWidth * 0.30f);
                return new Pair<>(width, Math.round(width * 9f / 16f));
            }
        }
        return GridFragmentHelper.getCardDimensPx(context, R.dimen.card_width, R.dimen.card_height, MainUIData.instance(context).getVideoGridScale());
    }

    protected boolean isCardTextAutoScrollEnabled(Context context) {
        return MainUIData.instance(context).isEffectiveCardTextAutoScrollEnabled();
    }

    protected int getCardPreviewType(Context context) {
        return MainUIData.instance(context).getEffectiveCardPreviewType();
    }

    protected boolean isCardMultilineTitleEnabled(Context context) {
        return MainUIData.instance(context).isCardMultilineTitleEnabled();
    }

    protected boolean isCardMultilineSubtitleEnabled(Context context) {
        return MainUIData.instance(context).isCardMultilineSubtitleEnabled();
    }

    protected float getCardTextScrollSpeed(Context context) {
        return MainUIData.instance(context).getCardTextScrollSpeed();
    }

    protected int getThumbQuality(Context context) {
        return MainUIData.instance(context).getThumbQuality();
    }

    protected boolean isContentEnabled() {
        return true;
    }

    protected boolean isTitleEnabled() {
        return true;
    }

    protected boolean isBadgeEnabled() {
        return true;
    }

    private final RequestListener<Drawable> mErrorListener = new RequestListener<Drawable>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };

    private final RequestListener<Bitmap> mErrorListener2 = new RequestListener<Bitmap>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Bitmap> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Bitmap resource, Object model, Target<Bitmap> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };
}
