package com.liskovsoft.smartyoutubetv2.common.utils;
import java.security.MessageDigest;
public final class TubePerformanceProbe {
    private TubePerformanceProbe(){}
    public static long hashBytesPerSecond() throws Exception {byte[] b=new byte[65536];MessageDigest digest=MessageDigest.getInstance("SHA-256");for(int i=0;i<8;i++)digest.update(b);digest.digest();long start=System.nanoTime();for(int i=0;i<128;i++)digest.update(b);digest.digest();long elapsed=Math.max(1,System.nanoTime()-start);return (long)(8388608.0*1000000000.0/elapsed);}
}
