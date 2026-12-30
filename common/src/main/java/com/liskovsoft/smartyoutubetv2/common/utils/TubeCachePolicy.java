package com.liskovsoft.smartyoutubetv2.common.utils;
public final class TubeCachePolicy {
    private TubeCachePolicy(){}
    public static long diskBytes(long free, boolean constrained){long m=1048576L;if(free<256*m)return 8*m;if(constrained)return 16*m;if(free>=4096*m)return 64*m;if(free>=1024*m)return 32*m;return 16*m;}
}
