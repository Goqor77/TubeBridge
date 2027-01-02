package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.SystemClock;
import com.liskovsoft.smartyoutubetv2.common.prefs.TubePlaybackOptions;
import com.liskovsoft.smartyoutubetv2.common.utils.TubePlaybackDiagnostics;
import com.liskovsoft.smartyoutubetv2.common.utils.TubePlaybackPolicy;
import com.liskovsoft.smartyoutubetv2.common.utils.TubePerformancePolicy;

import com.google.android.exoplayer2.source.sabr.parser.exceptions.PoTokenError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrBackoffError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrReloadPlayerError;
import com.google.android.exoplayer2.source.sabr.parser.exceptions.SabrStreamError;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.misc.BufferingDetector;
import com.liskovsoft.smartyoutubetv2.common.misc.BufferingDetector.OnLongBuffering;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.List;

public class ErrorFixerController extends BasePlayerController implements OnLongBuffering {
    private static final String TAG = ErrorFixerController.class.getSimpleName();
    private static final long STREAM_END_THRESHOLD_MS = 180_000;
    private static final long VIDEO_END_THRESHOLD_MS = 3_000;
    private static final int MAX_SABR_ERROR_FIX_ATTEMPTS = 1;
    private final BufferingDetector mBufferingDetector = new BufferingDetector(this);
    private VideoLoaderController mVideoLoaderController;
    private String mSabrErrorFixVideoId;
    private int mSabrErrorFixAttempts;
    private final TubePerformancePolicy.RetryBudget mTubeRetryBudget = new TubePerformancePolicy.RetryBudget();
    private String mTubeIncidentVideo;
    private int mTubeQualityChanges;
    private final com.liskovsoft.smartyoutubetv2.common.utils.TubeTurboPolicy.Freeze mTubeFreeze = new com.liskovsoft.smartyoutubetv2.common.utils.TubeTurboPolicy.Freeze();
    private boolean mTubeForeground = true;
    private final Runnable mTubeFreezePoll = this::pollTubeFreeze;
    private void stopTubeFreeze() { Utils.removeCallbacks(mTubeFreezePoll); mTubeFreeze.reset(false); }
    private void scheduleTubeFreeze() {
        Utils.removeCallbacks(mTubeFreezePoll);
        Video video = getVideo();
        if (mTubeForeground && video != null && !video.isLive && !video.isLiveEnd && !video.isUpcoming && !isEmbedPlayer() &&
                getPlayer() != null && getPlayer().getPlayWhenReady() && getPlayer().isPlaying() &&
                TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.RECONNECT, true) && !getPlayerTweaksData().isNetworkErrorFixingDisabled())
            Utils.postDelayed(mTubeFreezePoll, 3000);
    }
    private void pollTubeFreeze() {
        if (!checkTubeFreeze()) scheduleTubeFreeze();
    }
    @Override public void onViewPaused() { mTubeForeground = false; stopTubeFreeze(); }
    @Override public void onViewResumed() { mTubeForeground = true; stopTubeFreeze(); scheduleTubeFreeze(); }
    private boolean checkTubeFreeze() {
        Video video = getVideo();
        boolean eligible = mTubeForeground && video != null && video.videoId != null && !video.isLive && !video.isLiveEnd && !video.isUpcoming && !isEmbedPlayer() &&
                getPlayer() != null && getPlayer().isEngineInitialized() && getPlayer().getPlayWhenReady() && getPlayer().isPlaying() &&
                !mBufferingDetector.isBuffering() && !isVideoNearEnd() && !isKnownDisconnected() && mTubeOfflineVideo == null &&
                mVideoLoaderController != null && TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.RECONNECT, true) &&
                !getPlayerTweaksData().isNetworkErrorFixingDisabled();
        long position = eligible ? getPlayer().getPositionMs() : -1;
        if (!mTubeFreeze.sample(eligible, position, SystemClock.elapsedRealtime())) return false;
        if (!allowTubeRetry()) return true;
        com.liskovsoft.smartyoutubetv2.common.utils.TubeSpeedStats.freezeRecovery();
        android.util.Log.i("TubeTurbo", "freeze_recovery");
        mVideoLoaderController.cancelTubeRecovery();
        mVideoLoaderController.reloadVideo();
        return true;
    }
    private boolean mTubeCodecAttempt;
    private long mTubeLastQualityChange = -60000;
    private String mTubeOfflineVideo;
    private long mTubeOfflineStart;
    private int mTubeNetworkMisses;
    private int mTubeOnlineSamples;
    private final Runnable mTubeReconnect = this::pollTubeReconnect;

    // Return false on unknown status (no permission or missing service), preserving upstream recovery.
    @SuppressWarnings("deprecation")
    private boolean isKnownDisconnected() {
        try {
            ConnectivityManager manager = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) return false;
            NetworkInfo network = manager.getActiveNetworkInfo();
            return network == null || !network.isConnected();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean isTubeNetworkValidated() {
        if (android.os.Build.VERSION.SDK_INT < 23) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network net = cm == null ? null : cm.getActiveNetwork();
            android.net.NetworkCapabilities caps = net == null ? null : cm.getNetworkCapabilities(net);
            return caps == null || caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException ignored) { return true; }
    }

    private boolean waitForTubeNetwork() {
        Video video = getVideo();
        if (video == null || video.videoId == null || getPlayer() == null || mVideoLoaderController == null || isEmbedPlayer() ||
                !getPlayer().getPlayWhenReady() || getPlayer().isPlaying() || getPlayerTweaksData().isNetworkErrorFixingDisabled() ||
                !TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.RECONNECT, true) || !isKnownDisconnected()) return false;
        if (mTubeOfflineVideo == null) {
            mTubeOfflineVideo = video.videoId;
            mTubeOfflineStart = SystemClock.elapsedRealtime();
            mTubeNetworkMisses = 0;
            mTubeOnlineSamples = 0;
            Utils.removeCallbacks(mTubeReconnect);
            Utils.postDelayed(mTubeReconnect, 1000);
        }
        return true;
    }

    private void cancelTubeReconnect() {
        Utils.removeCallbacks(mTubeReconnect);
        mTubeOfflineVideo = null;
    }

    private void pollTubeReconnect() {
        Video video = getVideo();
        if (mTubeOfflineVideo == null || video == null || !mTubeOfflineVideo.equals(video.videoId) ||
                getPlayer() == null || mVideoLoaderController == null || !getPlayer().getPlayWhenReady() || getPlayer().isPlaying() ||
                !getPlayer().isEngineInitialized() || isEmbedPlayer() ||
                getPlayerTweaksData().isNetworkErrorFixingDisabled() ||
                !TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.RECONNECT, true) ||
                TubePlaybackPolicy.retryExpired(SystemClock.elapsedRealtime() - mTubeOfflineStart)) {
            cancelTubeReconnect();
            return;
        }
        if (isKnownDisconnected()) {
            mTubeOnlineSamples = 0;
            Utils.postDelayed(mTubeReconnect, com.liskovsoft.smartyoutubetv2.common.utils.TubeRuntimePolicy.recoveryDelay(++mTubeNetworkMisses, video.isLive));
            return;
        }
        boolean validated = !video.isLive || isTubeNetworkValidated();
        if (!validated) mTubeOnlineSamples = 0;
        if (!com.liskovsoft.smartyoutubetv2.common.utils.TubeTurboPolicy.confirmedNetwork(true, validated, video.isLive, ++mTubeOnlineSamples)) {
            Utils.postDelayed(mTubeReconnect, video.isLive ? com.liskovsoft.smartyoutubetv2.common.utils.TubeTurboPolicy.livePollMs(validated) : 1500);
            return;
        }
        cancelTubeReconnect();
        if (!allowTubeRetry()) return;
        TubePlaybackDiagnostics.reconnect();
        mVideoLoaderController.reloadVideo();
    }

    private boolean allowTubeRetry() {
        if (isEmbedPlayer() || !TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.RETRY_LIMIT, true)) return true;
        if (mTubeRetryBudget.take(SystemClock.elapsedRealtime())) return true;
        TubePlaybackDiagnostics.retryLimit();
        if (mVideoLoaderController != null) mVideoLoaderController.cancelTubeRecovery();
        if (getPlayer() != null) getPlayer().setPlayWhenReady(false);
        MessageHelpers.showLongMessage(getContext(), R.string.tube_retry_limit_reached);
        return false;
    }

    // Opt-in temporary downshift after prolonged buffering; no persisted format changes.
    private boolean tryTubeCodecFallback() {
        if (android.os.Build.VERSION.SDK_INT < 21 || mTubeCodecAttempt || getPlayer() == null || getVideo() == null || getVideo().isLive || isEmbedPlayer() ||
                !TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.CODEC_FALLBACK, false)) return false;
        FormatItem current = getPlayer().getVideoFormat();
        List<FormatItem> formats = getPlayer().getVideoFormats();
        if (current == null || current.getTrack() == null || current.getTrack().format == null || formats == null) return false;
        String failed = current.getTrack().format.sampleMimeType;
        FormatItem best = null; long bestScore = -1;
        try {
            android.media.MediaCodecList decoders = new android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS);
            for (FormatItem item : formats) {
                if (item == null || item.getTrack() == null || item.getTrack().format == null) continue;
                String mime = item.getTrack().format.sampleMimeType;
                long score = com.liskovsoft.smartyoutubetv2.common.utils.TubeNextPolicy.codecScore(failed, mime,
                        item.getWidth(), item.getHeight(), item.getFrameRate(), current.getWidth(), current.getHeight(), current.getFrameRate());
                if (score < 0) continue;
                android.media.MediaFormat format = android.media.MediaFormat.createVideoFormat(mime, item.getWidth(), item.getHeight());
                // Android 5 decoder lookup rejects a frame-rate key. On newer devices check it too.
                if (android.os.Build.VERSION.SDK_INT >= 23 && item.getFrameRate() > 0) format.setFloat(android.media.MediaFormat.KEY_FRAME_RATE, item.getFrameRate());
                String decoder = decoders.findDecoderForFormat(format);
                if (decoder == null) continue;
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    for (android.media.MediaCodecInfo codec : decoders.getCodecInfos()) {
                        if (decoder.equals(codec.getName())) {
                            if (codec.isHardwareAccelerated()) score += 1000000000000L;
                            break;
                        }
                    }
                }
                if (score > bestScore) { best = item; bestScore = score; }
            }
        } catch (RuntimeException ignored) { return false; }
        if (best == null) return false;
        mTubeCodecAttempt = true;
        com.liskovsoft.smartyoutubetv2.common.utils.TubeSpeedStats.decoderRecovery();
        getPlayerData().setTempVideoFormat(best);
        return true;
    }

    private boolean tryTubeDownshift() {
        Video video = getVideo();
        if (video == null || video.isLive || video.isLiveEnd || isEmbedPlayer() || getPlayer() == null ||
                !getPlayer().isEngineInitialized() || mTubeQualityChanges >= 2 ||
                !TubePlaybackOptions.enabled(getContext(), TubePlaybackOptions.QUALITY_FALLBACK, false)) return false;
        long now = SystemClock.elapsedRealtime();
        if (now - mTubeLastQualityChange < 60000) return false;
        FormatItem current = getPlayer().getVideoFormat();
        List<FormatItem> formats = getPlayer().getVideoFormats();
        if (current == null || formats == null) return false;
        FormatItem best = null;
        long score = 0;
        for (FormatItem item : formats) {
            if (item == null || item.getTrack() == null || item.getTrack().format == null ||
                    !TubePerformancePolicy.lower(item.getWidth(), item.getHeight(), item.getFrameRate(),
                            current.getWidth(), current.getHeight(), current.getFrameRate())) continue;
            // Keep the current codec for bandwidth downshift; decoder fallback remains upstream.
            if (current.getTrack() == null || current.getTrack().format == null ||
                    !java.util.Objects.equals(current.getTrack().format.sampleMimeType, item.getTrack().format.sampleMimeType)) continue;
            long value = TubePerformancePolicy.qualityScore(item.getWidth(), item.getHeight(), item.getFrameRate());
            if (value > score) { best = item; score = value; }
        }
        if (best == null) return false;
        mTubeQualityChanges++;
        mTubeLastQualityChange = now;
        getPlayerData().setTempVideoFormat(best);
        getPlayer().setFormat(best);
        TubePlaybackDiagnostics.qualityDownshift();
        return true;
    }

    @Override
    public void onInit() {
        mVideoLoaderController = getController(VideoLoaderController.class);
    }

    @Override
    public void onEngineError(int type, int rendererIndex, Throwable error) {
        stopTubeFreeze();
        Log.e(TAG, "Player error occurred: %s. Trying to fix…", type);

        mBufferingDetector.reset();
        if (type == com.google.android.exoplayer2.ExoPlaybackException.TYPE_SOURCE && waitForTubeNetwork()) return;
        runEngineErrorAction(type, rendererIndex, error);
    }

    @Override
    public void onTickle() {
        if (mTubeOfflineVideo == null && !waitForTubeNetwork()) handleTickleErrorsIfNeeded();
    }

    private void handleTickleErrorsIfNeeded() {
        // Handle only those errors that happened without a buffering
        if (getPlayer() == null || !getPlayer().getPlayWhenReady() || getPlayer().isPlaying() || mBufferingDetector.isBuffering()) {
            return;
        }

        handleUnthrownErrors();
    }

    @Override
    public void onLongBuffering() {
        if (getPlayer() == null || !getPlayer().getPlayWhenReady()) {
            return;
        }

        if (waitForTubeNetwork()) return;

        if (handleUnthrownErrors()) {
            return;
        }

        if (isStreamEnded() || isVideoNearEnd()) {
            // SABR may never deliver the tail of the last segment, so the engine never reaches STATE_ENDED.
            // Reloading here restarts the video from 0 (position near the end is treated as 'watched').
            getMainController().onPlayEnd();
            return;
        }
        if (!allowTubeRetry()) return;
        if (isOfflineVideo() && isSubtitlesEnabled()) {
            // Long loading subtitles cause hangs
            disableSubtitles();
            mVideoLoaderController.reloadVideo();
        } else if (isOfflineVideo() && !mBufferingDetector.isPlayable()) {
            int requiredEngine = PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP;
            int customDns = PlayerTweaksData.DNS_TYPE_GOOGLE;
            boolean isCustomEngineEnabled = getPlayerTweaksData().getPlayerDataSource() == requiredEngine;
            boolean isCustomDnsEnabled = getPlayerTweaksData().getPreferredDnsType() == customDns;
            boolean isCustomDnsActive = isCustomEngineEnabled && isCustomDnsEnabled;
            if (getPlayer().getPositionMs() == 0 && !isCustomDnsActive && !getPlayerTweaksData().isNetworkErrorFixingDisabled()) {
                // Exclude possible PoToken errors. Upon resume there's no 60 sec PoToken attestation window, so a resumed video fails instantly.
                // Wrong DNS resolving could cause hanging at start
                // Do switch to only engine that respects custom DNS settings
                MessageHelpers.showLongMessage(getContext(), "Fixing incorrect DNS resolution. App restart needed...");
                getPlayerTweaksData().setPlayerDataSource(requiredEngine);
                getPlayerTweaksData().setPreferredDnsType(customDns);
                if (!isCustomDnsEnabled) {
                    // Restart app to reinit OkHttp internal objects
                    Utils.restartTheApp(getContext());
                } else {
                    mVideoLoaderController.restartEngine();
                }
            } else {
                // Also, some clients like ANDROID_REEL may just hang at start
                MessageHelpers.showLongMessage(getContext(), "Fixing stalled client...");
                YouTubeServiceManager.instance().switchNextClientNow();
                mVideoLoaderController.reloadVideo();
            }
        } else {
            // NOTE: The bug. Avoid calling reloadVideo() after lowering the quality.
            // This will change current format to 'Disabled'. Do restartEngine() instead.
            //lowerVideoQuality();
            //mVideoLoaderController.restartEngine();

            if (tryTubeDownshift()) return;
            YouTubeServiceManager.instance().invalidateFormatCache();
            mVideoLoaderController.reloadVideo();
        }
    }

    @Override
    public void onBuffering() {
        stopTubeFreeze();
        mTubeRetryBudget.interrupted(SystemClock.elapsedRealtime());
        mBufferingDetector.onStartBuffering();
    }

    @Override
    public void onSeekEnd() {
        stopTubeFreeze();
        mBufferingDetector.reset();
        // Needed to detect additional buffering (e.g. hanged clients).
        // Don't worry this event will be canceled by subsequent onPlay() or onPause() if everything is ok.
        mBufferingDetector.onStartBuffering();
    }

    @Override
    public void onPlay() {
        scheduleTubeFreeze();
        cancelTubeReconnect();
        mBufferingDetector.onStopBuffering();
        mSabrErrorFixAttempts = 0;
        mTubeRetryBudget.playing(SystemClock.elapsedRealtime());
    }

    @Override
    public void onPause() {
        stopTubeFreeze();
        mTubeRetryBudget.interrupted(SystemClock.elapsedRealtime());
        cancelTubeReconnect();
        mBufferingDetector.onStopBuffering();
    }

    @Override
    public void onNewVideo(Video item) {
        stopTubeFreeze();
        String id = item == null ? null : item.videoId;
        if (!java.util.Objects.equals(id, mTubeIncidentVideo)) {
            mTubeIncidentVideo = id;
            mTubeFreeze.reset(true);
            mTubeRetryBudget.reset();
            mTubeQualityChanges = 0;
            mTubeCodecAttempt = false;
            mTubeLastQualityChange = -60000;
        }
        cancelTubeReconnect();
        mBufferingDetector.start();
    }

    @Override
    public void onFinish() {
        stopTubeFreeze();
        mTubeIncidentVideo = null;
        mTubeFreeze.reset(true);
        mTubeRetryBudget.reset();
        cancelTubeReconnect();
        mBufferingDetector.reset();
    }

    @Override
    public void onEngineReleased() {
        stopTubeFreeze();
        cancelTubeReconnect();
        mBufferingDetector.reset();
    }

    private void runEngineErrorAction(int type, int rendererIndex, Throwable error) {
        // Hide begin errors in embed mode (e.g. wrong date/time: unable to connect to...)
        if (isEmbedPlayer() && getPlayer() != null && getPlayer().getPositionMs() == 0) {
            getPlayer().finish();
            return;
        }

        // Url no longer works (e.g. live stream ended) or error on the last segment of a regular video.
        if (isStreamEnded() || isVideoNearEnd()) {
            getMainController().onPlayEnd();
            return;
        }

        // The real error usually is wrapped inside ExoPlayer error wrapper
        if (error != null && error.getCause() != null) {
            error = error.getCause();
        }

        if (!allowTubeRetry()) return;
        if (applySabrErrorAction(error)) {
            return;
        }

        applyEngineErrorAction(type, rendererIndex, error);
    }
    
    private boolean applySabrErrorAction(Throwable error) {
        Video video = getVideo();

        if (!(error instanceof SabrStreamError) || video == null || checkAttempts(video)) {
            return false;
        }

        if (error instanceof SabrReloadPlayerError) {
            // SABR server sent ReloadPlayerResponse. It won't send any media until the player response is re-fetched with the token.
            SabrReloadPlayerError reloadError = (SabrReloadPlayerError) error;
            YouTubeServiceManager.instance().reloadPlayerResponse(video.videoId, reloadError.reloadPlaybackToken);
        } else if (error instanceof SabrBackoffError) {
            // The server told us to back off, honor it instead of re-requesting
            // immediately - otherwise we burn exactly the waiting period the server asked for.
            // SABR may hang if the server issues a high backoffTime
            YouTubeServiceManager.instance().invalidateFormatCache();
        } else if (error instanceof PoTokenError) {
            // SABR server stopped sending media pending the poToken's attestation
            YouTubeServiceManager.instance().switchNextClient();
        } else {
            return false;
        }

        MessageHelpers.showLongMessage(getContext(), "%s. Attempt: %s", error.getMessage(), mSabrErrorFixAttempts);
        mVideoLoaderController.reloadVideo();
        return true;
    }

    private boolean checkAttempts(Video video) {
        if (!Helpers.equals(video.videoId, mSabrErrorFixVideoId)) {
            mSabrErrorFixVideoId = video.videoId;
            mSabrErrorFixAttempts = 0;
        }

        // Reload doesn't help. Fallback to the common error handling (switch the client).
        return ++mSabrErrorFixAttempts > MAX_SABR_ERROR_FIX_ATTEMPTS;
    }

    private void applyEngineErrorAction(int type, int rendererIndex, Throwable error) {
        boolean restartEngine = true;
        boolean showMessage = true;
        String errorContent = error != null ? error.getMessage() : null;
        String errorTitle = getErrorTitle(type, rendererIndex);
        String errorMessage = errorTitle + "\n" + errorContent;

        if (Helpers.startsWithAny(errorContent, "Unable to connect to")) {
            // No internet connection or WRONG DATE on the device
            // Recently this message starting to show for other unknown reasons
            if (!getPlayerTweaksData().isNetworkErrorFixingDisabled()) {
                switchNextEngine();
            }
        } else if (error instanceof OutOfMemoryError) {
            if (getPlayerTweaksData().getPlayerDataSource() == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                // OkHttp has memory leak problems
                enableFasterDataSource();
            } else if (getPlayerData().getVideoBufferType() == PlayerData.BUFFER_HIGH || getPlayerData().getVideoBufferType() == PlayerData.BUFFER_HIGHEST) {
                getPlayerData().setVideoBufferType(PlayerData.BUFFER_MEDIUM);
            } else {
                lowerVideoQuality(); // NOTE: restart engine required
            }
        } else if (Helpers.containsAny(errorContent, "Exception in CronetUrlRequest") && !getPlayerTweaksData().isNetworkErrorFixingDisabled()) {
            if (getVideo() != null && !getVideo().isLive) { // Finished live stream may provoke errors in Cronet
                getPlayerTweaksData().setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT);
            } else {
                restartEngine = false;
            }
        } else if (type == PlayerEventListener.ERROR_TYPE_SOURCE && rendererIndex == PlayerEventListener.RENDERER_INDEX_UNKNOWN) {
            // NOTE: Starts with any (url deciphered incorrectly)
            // "Response code: 403" (poToken error, forbidden)
            // "Response code: 404" (not sure whether below helps)
            // "Response code: 503" (not sure whether below helps)
            // "Response code: 400" (not sure whether below helps)
            // "Response code: 429" (subtitle error, too many requests)
            // "Response code: 500" (subtitle error, generic server error)

            // NOTE: Fixing too many requests or network issues
            // NOTE: All these errors have unknown renderer (-1)
            // "Unable to connect to", "Invalid NAL length", "Response code: 421",
            // "Response code: 404", "Response code: 429", "Invalid integer size",
            // "Unexpected ArrayIndexOutOfBoundsException", "Unexpected IndexOutOfBoundsException"

            restartEngine = false;
            showMessage = false;

            boolean isGeneralError = Helpers.startsWithAny(errorContent, "Response code: 429", "Response code: 500");
            if (isGeneralError && isSubtitlesEnabled()) {
                disableSubtitles(); // Response code: 429
            } else if (isGeneralError && getPlayerTweaksData().isHighBitrateFormatsEnabled()) {
                getPlayerTweaksData().setHighBitrateFormatsEnabled(false); // Response code: 429
            } else if (!mBufferingDetector.isPlayable()) { // Response code: 403
                // The stream fails instantly if nParam isn't correct.
                // Note, nParam generation strictly tied to the client but some reported that OkHttp could help.
                YouTubeServiceManager.instance().switchNextClientNow();
                showMessage = true;
            } else {
                YouTubeServiceManager.instance().switchNextClient(); // Response code: 403
            }
        } else if (type == PlayerEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEventListener.RENDERER_INDEX_SUBTITLE) {
            // "Response code: 429" (subtitle error)
            // "Response code: 500" (subtitle error)
            disableSubtitles();
            restartEngine = false;
        } else if (type == PlayerEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEventListener.RENDERER_INDEX_VIDEO) {
            boolean smartCodec = tryTubeCodecFallback();
            if (!smartCodec) getPlayerData().setTempVideoFormat(FormatItem.VIDEO_FHD_AVC_30);
            if (getPlayerTweaksData().isSWDecoderForced()) {
                getPlayerTweaksData().setSWDecoderForced(false);
            } else {
                restartEngine = smartCodec;
            }
        } else if (type == PlayerEventListener.ERROR_TYPE_RENDERER && rendererIndex == PlayerEventListener.RENDERER_INDEX_AUDIO) {
            getPlayerData().setFormat(FormatItem.AUDIO_HQ_MP4A);
            restartEngine = false;
        } else if (type == PlayerEventListener.ERROR_TYPE_UNEXPECTED) {
            if (error instanceof PoTokenError) {
                YouTubeServiceManager.instance().switchNextClient();
            } else if (error instanceof NullPointerException) {
                // SABR extractor throws NPE on subtitle error
                // NOTE: the engine should be restarted
                disableSubtitles();
            } else if (Helpers.startsWithAny(errorContent,
                    "Buffer too small", "Invalid to call at Released state; only valid in executing state")) {
                // IllegalStateException: Buffer too small (5242880 < 7208383)
                // NOTE: The bug. Avoid calling reloadVideo() after lowering the quality.
                // This will change current format to 'Disabled'. Do restartEngine() instead.
                lowerVideoQuality(); // NOTE: restart engine required
            }
        }

        if (showMessage) {
            MessageHelpers.showLongMessage(getContext(), errorMessage);
            if (getPlayer() != null) {
                getPlayer().setTitle(errorContent);
            }
        }

        if (restartEngine) {
            mVideoLoaderController.restartEngine();
        } else {
            // Need at least to reload the video because the player becomes idle after error
            mVideoLoaderController.reloadVideo();
        }
    }

    @SuppressLint("StringFormatMatches")
    private String getErrorTitle(int type, int rendererIndex) {
        String errorTitle;
        int msgResId;

        switch (type) {
            // Some ciphered data could be outdated.
            // Might happen when the app wasn't used quite a long time.
            case PlayerEventListener.ERROR_TYPE_SOURCE:
                switch (rendererIndex) {
                    case PlayerEventListener.RENDERER_INDEX_VIDEO:
                        msgResId = R.string.msg_player_error_video_source;
                        break;
                    case PlayerEventListener.RENDERER_INDEX_AUDIO:
                        msgResId = R.string.msg_player_error_audio_source;
                        break;
                    case PlayerEventListener.RENDERER_INDEX_SUBTITLE:
                        msgResId = R.string.msg_player_error_subtitle_source;
                        break;
                    default:
                        msgResId = R.string.unknown_source_error;
                }
                errorTitle = getContext().getString(msgResId);
                break;
            case PlayerEventListener.ERROR_TYPE_RENDERER:
                switch (rendererIndex) {
                    case PlayerEventListener.RENDERER_INDEX_VIDEO:
                        msgResId = R.string.msg_player_error_video_renderer;
                        break;
                    case PlayerEventListener.RENDERER_INDEX_AUDIO:
                        msgResId = R.string.msg_player_error_audio_renderer;
                        break;
                    case PlayerEventListener.RENDERER_INDEX_SUBTITLE:
                        msgResId = R.string.msg_player_error_subtitle_renderer;
                        break;
                    default:
                        msgResId = R.string.unknown_renderer_error;
                }
                errorTitle = getContext().getString(msgResId);
                break;
            case PlayerEventListener.ERROR_TYPE_UNEXPECTED:
                errorTitle = getContext().getString(R.string.player_unexpected_error);
                break;
            default:
                errorTitle = getContext().getString(R.string.msg_player_error, type);
                break;
        }

        return errorTitle;
    }

    public void runFormatErrorAction(Throwable error) {
        if (getPlayer() == null) {
            return;
        }

        if (isEmbedPlayer()) {
            getPlayer().finish();
            return;
        }

        String message = error.getMessage();
        String className = error.getClass().getSimpleName();
        String fullMsg = String.format("loadFormatInfo error: %s: %s", className, Utils.getStackTraceAsString(error));
        Log.e(TAG, fullMsg);

        if (!Helpers.containsAny(message, "fromNullable result is null")) {
            MessageHelpers.showLongMessage(getContext(), fullMsg);
            if (getPlayer() != null) {
                getPlayer().setTitle(fullMsg);
            }
        }

        if (Utils.fixRetrofitErrors(getContext(), error)) {
            return;
        }

        if (Helpers.containsAny(message, "Unexpected token", "Syntax error", "invalid argument") || // temporal fix
                Helpers.equalsAny(className, "PoTokenException", "BadWebViewException")) {
            YouTubeServiceManager.instance().switchNextClient();
            mVideoLoaderController.reloadVideo();
        } else if (Helpers.containsAny(message, "is not defined")) {
            YouTubeServiceManager.instance().invalidateCache();
            mVideoLoaderController.reloadVideo();
        } else {
            Log.e(TAG, "Probably no internet connection");
            mVideoLoaderController.reloadVideo();
        }
    }

    /**
     * Bad idea. Faster source is different among devices
     */
    private void enableFasterDataSource() {
        if (isFasterDataSourceEnabled()) {
            return;
        }

        getPlayerTweaksData().setPlayerDataSource(Utils.getFasterDataSource());
    }

    /**
     * Bad idea. Faster source is different among devices
     */
    private boolean isFasterDataSourceEnabled() {
        int fasterDataSource = Utils.getFasterDataSource();
        return getPlayerTweaksData().getPlayerDataSource() == fasterDataSource;
    }

    private void switchNextEngine() {
        getPlayerTweaksData().setPlayerDataSource(getNextEngine());
    }

    private int getNextEngine() {
        int currentEngine = getPlayerTweaksData().getPlayerDataSource();
        Integer[] engineList = Utils.skipCronet() ?
                new Integer[] { PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT, PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP } :
                new Integer[] { PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET, PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT, PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP };
        return Helpers.getNextValue(engineList, currentEngine);
    }

    private boolean isSubtitlesEnabled() {
        return getPlayer() != null && !FormatItem.SUBTITLE_NONE.equals(getPlayer().getSubtitleFormat());
    }

    private void disableSubtitles() {
        getPlayerData().setSubtitlesPerChannelEnabled(false); // Important!
        getPlayerData().setFormat(FormatItem.SUBTITLE_NONE);
    }

    private boolean isStreamEnded() {
        if (getPlayer() == null || getVideo() == null || !getVideo().isLiveEnd) {
            return false;
        }

        long durationMs = getPlayer().getDurationMs();
        return durationMs > 0 && durationMs - getPlayer().getPositionMs() < STREAM_END_THRESHOLD_MS;
    }

    private boolean isVideoNearEnd() {
        if (getPlayer() == null || !isOfflineVideo()) {
            return false;
        }

        long durationMs = getPlayer().getDurationMs();
        return durationMs > 0 && durationMs - getPlayer().getPositionMs() < VIDEO_END_THRESHOLD_MS;
    }

    private boolean isOfflineVideo() {
        if (getPlayer() == null || getVideo() == null) {
            return false;
        }

        return !getVideo().isLive && !getVideo().isLiveEnd;
    }

    /**
     * NOTE: The bug. Avoid calling reloadVideo() after lowering the quality.<br/>
     * This will change current format to 'Disabled'. Do reloadEngine() instead.
     */
    private void lowerVideoQuality() {
        if (getPlayer() == null) {
            return;
        }

        List<FormatItem> videoFormats = getPlayer().getVideoFormats();

        if (videoFormats == null) {
            return;
        }

        FormatItem videoFormat = getPlayer().getVideoFormat();

        // Limit by 720p
        if (Math.max(videoFormat.getWidth(), videoFormat.getHeight()) <= 1280) {
            return;
        }

        int idx = videoFormats.indexOf(videoFormat);
        int nextIdx = idx + 1;

        if (videoFormats.size() > nextIdx) {
            FormatItem formatItem = videoFormats.get(nextIdx);
            // This helps to persist the format between engine restart
            getPlayerData().setTempVideoFormat(formatItem);
        }
    }

    private boolean handleUnthrownErrors() {
        if (getPlayer() == null) {
            return false;
        }

        Throwable error = getPlayer().getUnthrownError();

        if (error != null) {
            if (error instanceof PoTokenError && getPlayer().getPositionMs() < 58_000) {
                return true;
            }
            runEngineErrorAction(PlayerEventListener.ERROR_TYPE_UNEXPECTED, PlayerEventListener.RENDERER_INDEX_UNKNOWN, error);
            return true;
        }

        return false;
    }
}
