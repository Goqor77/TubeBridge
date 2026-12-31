package com.liskovsoft.smartyoutubetv2.common.utils;

/** Device classification uses hardware capability; optional Leanback alone is not a TV. */
public final class TubeMobileDevicePolicy {
    private TubeMobileDevicePolicy() {}

    public static boolean isPhone(boolean touch, boolean telephony, boolean portraitCapable,
                                  int smallestWidthDp, boolean televisionMode,
                                  boolean televisionFeature, boolean leanbackOnly) {
        // A genuine touch phone can advertise TV compatibility in a vendor ROM.
        if (touch && telephony) return true;
        // TVs and TV boxes must retain the remote-driven interface.
        if (televisionFeature || leanbackOnly) return false;
        if (!touch) return false;
        // On a handheld, a vendor's UI mode is weaker evidence than touch and size.
        boolean handheld = portraitCapable && smallestWidthDp > 0 && smallestWidthDp < 600;
        return !televisionMode || handheld;
    }
}
