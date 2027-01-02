package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.SystemClock;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.DefaultLoadControl;
import com.google.android.exoplayer2.upstream.DefaultAllocator;
import com.google.android.exoplayer2.util.Util;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFastStartPolicy;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeSpeedStats;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeTurboPolicy;

/** Keeps existing memory/format choices; reduces only stable-network read-ahead. */
final class TubeAdaptiveLoadControl extends DefaultLoadControl {
    private final Context context;
    private final int normalMs;
    private final String profile;
    private final boolean memoryOk;
    private long sampledAt = -1;
    private boolean eligible, stalled, capped;
    private long bps = -1;
    TubeAdaptiveLoadControl(Context context, int normalMs, int bytes, String profile, boolean memoryOk) {
        super(new DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE), normalMs, normalMs, normalMs,
                TubeFastStartPolicy.DEFAULT_START_MS, TubeFastStartPolicy.REBUFFER_MS, bytes, true, 0, false);
        this.context = context.getApplicationContext(); this.normalMs = normalMs;
        this.profile = profile; this.memoryOk = memoryOk;
    }
    private void sampleNetwork() {
        long now = SystemClock.elapsedRealtime();
        if (sampledAt >= 0 && now >= sampledAt && now-sampledAt < 2000) return;
        sampledAt = now; eligible = false; stalled = false; bps = -1;
        // Permanently ineligible instances need no heap inspection.
        if (!memoryOk || Build.VERSION.SDK_INT < 23) return;
        if (com.liskovsoft.smartyoutubetv2.common.utils.TubeMemoryGuard.immediatePressure()) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network net = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities cap = net == null ? null : cm.getNetworkCapabilities(net);
            eligible = cap != null && TubeFastStartPolicy.eligibleNetwork(cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED), cm.isActiveNetworkMetered(), cap.getLinkDownstreamBandwidthKbps());
            if (eligible) { bps = TubeSpeedStats.bandwidth(net, now); stalled = TubeSpeedStats.recentRebuffer(net, now); }
        } catch (RuntimeException ignored) { eligible = false; }
    }
    @Override public void onPrepared() { super.onPrepared(); capped = false; sampledAt = -1; }
    @Override public boolean shouldContinueLoading(long bufferedDurationUs, float playbackSpeed) {
        boolean upstream = super.shouldContinueLoading(bufferedDurationUs, playbackSpeed);
        if (!memoryOk || Build.VERSION.SDK_INT < 23) return upstream;
        sampleNetwork();
        int target = TubeTurboPolicy.streamTarget(normalMs, eligible && TubeTurboPolicy.fast(bps, stalled), playbackSpeed);
        if (target == normalMs || bufferedDurationUs < 0) { capped = false; return upstream; }
        if (!TubeTurboPolicy.keepLoading(bufferedDurationUs, target, capped)) { capped = true; return false; }
        capped = false; return upstream;
    }
    @Override public boolean shouldStartPlayback(long bufferedDurationUs, float playbackSpeed, boolean rebuffering) {
        if (rebuffering || playbackSpeed <= 0 || !memoryOk || Build.VERSION.SDK_INT < 23)
            return super.shouldStartPlayback(bufferedDurationUs, playbackSpeed, rebuffering);
        sampleNetwork();
        int target = TubeFastStartPolicy.startMs(true, eligible, profile, bps, stalled);
        return Util.getPlayoutDurationForMediaDuration(bufferedDurationUs, playbackSpeed) >= target * 1000L;
    }
}
