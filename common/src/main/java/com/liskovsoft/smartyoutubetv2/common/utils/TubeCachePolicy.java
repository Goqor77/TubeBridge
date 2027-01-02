package com.liskovsoft.smartyoutubetv2.common.utils;
public final class TubeCachePolicy {
    private TubeCachePolicy(){}
    public static long diskBytes(long free, boolean constrained) {
        long m = 1048576L;
        if (free < 256*m) return 8*m;
        if (free >= 8192*m) return (constrained ? 96 : 128)*m;
        if (free >= 4096*m) return 64*m;
        if (constrained) return free >= 2048*m ? 32*m : 16*m;
        return free >= 1024*m ? 32*m : 16*m;
    }
}
