/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.leanback.R;
import androidx.leanback.widget.Action;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PaddingAction;

/**
 * Displays primary and secondary controls for a {@link PlaybackControlsRow}.
 *
 * Binds to items of type {@link Action}.
 */
public class ControlButtonPresenterSelector extends PresenterSelector {
    private final ControlButtonPresenter mPrimaryPresenter =
            new ControlButtonPresenter(com.liskovsoft.smartyoutubetv2.tv.R.layout.tube_player_action);
    private final ControlButtonPresenter mSecondaryPresenter =
            new ControlButtonPresenter(com.liskovsoft.smartyoutubetv2.tv.R.layout.tube_player_action);
    private final Presenter[] mPresenters = new Presenter[]{mPrimaryPresenter};

    public ControlButtonPresenterSelector(boolean tooltipsEnabled) {
        mPrimaryPresenter.tooltipsEnabled = mSecondaryPresenter.tooltipsEnabled = tooltipsEnabled;
    }

    /**
     * Returns the presenter for primary controls.
     */
    public Presenter getPrimaryPresenter() {
        return mPrimaryPresenter;
    }

    /**
     * Returns the presenter for secondary controls.
     */
    public Presenter getSecondaryPresenter() {
        return mSecondaryPresenter;
    }

    /**
     * Always returns the presenter for primary controls.
     */
    @Override
    public Presenter getPresenter(Object item) {
        return mPrimaryPresenter;
    }

    @Override
    public Presenter[] getPresenters() {
        return mPresenters;
    }

    static class ActionViewHolder extends Presenter.ViewHolder {
        ImageView mIcon;
        TextView mLabel;
        View mFocusableView;

        public ActionViewHolder(View view) {
            super(view);
            mIcon = (ImageView) view.findViewById(R.id.icon);
            mLabel = (TextView) view.findViewById(R.id.label);
            mFocusableView = view.findViewById(R.id.button);
        }
    }

    public static class ControlButtonPresenter extends Presenter {
        private int mLayoutResourceId;
        private boolean tooltipsEnabled;

        ControlButtonPresenter(int layoutResourceId) {
            mLayoutResourceId = layoutResourceId;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(mLayoutResourceId, parent, false);
            ActionViewHolder holder = new ActionViewHolder(v);
            holder.mFocusableView.setOnFocusChangeListener((view, focused) -> {
                updateColors(holder, focused);
                view.animate().cancel();
                boolean lite = com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.instance(view.getContext()).isLiteMode();
                float scale = focused && !lite ? 1.06f : 1f;
                if (lite) { view.setScaleX(1f); view.setScaleY(1f); }
                else view.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
            });
            return holder;
        }

        private int dp(View view, int value) {
            return Math.round(value * view.getResources().getDisplayMetrics().density);
        }

        private void updateColors(ActionViewHolder holder, boolean focused) {
            boolean play = Boolean.TRUE.equals(holder.mFocusableView.getTag());
            holder.mLabel.setTextColor(focused || play ? 0xFF101010 : 0xFFFFFFFF);
            // Keep original colored active-state icons when not focused.
            if ((focused || play) && !Boolean.TRUE.equals(holder.mIcon.getTag())) holder.mIcon.setColorFilter(0xFF101010);
            else holder.mIcon.clearColorFilter();
        }

        // Used inside: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBarPresenter.ViewHolder.bindControlToAction()
        // Restore focus: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBar.onRequestFocusInDescendants()
        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            Action action = (Action) item;
            ActionViewHolder vh = (ActionViewHolder) viewHolder;

            boolean play = action instanceof PlaybackControlsRow.PlayPauseAction;
            boolean info = action.getId() == com.liskovsoft.smartyoutubetv2.tv.R.id.action_info;
            boolean subscribe = action.getId() == com.liskovsoft.smartyoutubetv2.tv.R.id.action_subscribe;
            boolean text = info || subscribe;
            boolean channel = action.getId() == com.liskovsoft.smartyoutubetv2.tv.R.id.action_channel;
            int width = play ? 48 : (subscribe ? 92 : (info ? 82 : 34));
            int height = play ? 48 : 34;
            ViewGroup.LayoutParams buttonParams = vh.mFocusableView.getLayoutParams();
            ViewGroup.LayoutParams rootParams = vh.view.getLayoutParams();
            if (rootParams != null) {
                rootParams.width = dp(vh.view, width);
                vh.view.setLayoutParams(rootParams);
            }
            buttonParams.width = ViewGroup.LayoutParams.MATCH_PARENT;
            buttonParams.height = dp(vh.view, height);
            vh.mFocusableView.setLayoutParams(buttonParams);
            vh.mFocusableView.setTag(play);
            ((ImageView) vh.mFocusableView).setImageDrawable(null);
            vh.mFocusableView.setBackgroundResource(play ?
                    com.liskovsoft.smartyoutubetv2.tv.R.drawable.tube_player_play :
                    com.liskovsoft.smartyoutubetv2.tv.R.drawable.tube_player_button);
            vh.mIcon.setTag(channel);
            vh.mIcon.setImageDrawable(action.getIcon());
            ViewGroup.LayoutParams iconParams = vh.mIcon.getLayoutParams();
            iconParams.width = iconParams.height = dp(vh.view, channel ? 30 : (play ? 25 : 20));
            vh.mIcon.setLayoutParams(iconParams);
            vh.mIcon.setPadding(0, 0, 0, 0);
            vh.mIcon.setVisibility(text ? View.GONE : View.VISIBLE);
            vh.mLabel.setVisibility(text ? View.VISIBLE : View.GONE);
            if (info) vh.mLabel.setText(com.liskovsoft.smartyoutubetv2.tv.R.string.tube_player_description);
            else if (subscribe) {
                boolean subscribed = action instanceof PlaybackControlsRow.MultiAction &&
                        ((PlaybackControlsRow.MultiAction) action).getIndex() == 1;
                vh.mLabel.setText(subscribed ? com.liskovsoft.smartyoutubetv2.tv.R.string.tube_player_subscribed :
                        com.liskovsoft.smartyoutubetv2.tv.R.string.tube_player_subscribe);
            } else vh.mLabel.setText(null);
            updateColors(vh, vh.mFocusableView.isFocused());
            // Do not tint the real channel avatar.
            if (channel) vh.mIcon.clearColorFilter();
            CharSequence contentDescription = TextUtils.isEmpty(action.getLabel2())
                    ? action.getLabel1() : action.getLabel2();
            if (!TextUtils.equals(vh.mFocusableView.getContentDescription(), contentDescription)) {
                vh.mFocusableView.setContentDescription(contentDescription);
                vh.mFocusableView.sendAccessibilityEvent(
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);

                // MOD: enable control tooltips
                if (tooltipsEnabled) {
                    TooltipCompatHandler.setTooltipText(vh.mFocusableView, action.getLabel1());
                }
            }
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            ActionViewHolder vh = (ActionViewHolder) viewHolder;
            vh.mFocusableView.animate().cancel();
            vh.mFocusableView.setScaleX(1f);
            vh.mFocusableView.setScaleY(1f);
            vh.mIcon.setImageDrawable(null);
            if (vh.mLabel != null) {
                vh.mLabel.setText(null);
            }
            vh.mFocusableView.setContentDescription(null);
        }

        @Override
        public void setOnClickListener(ViewHolder viewHolder,
                                       View.OnClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnClickListener(listener);
        }

        public void setOnLongClickListener(ViewHolder viewHolder,
                                       View.OnLongClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnLongClickListener(listener);
        }
    }
}
