import com.liskovsoft.smartyoutubetv2.common.utils.*;
public class NativeEnginePolicyTest {
    static int n;
    static void check(boolean ok) { ++n; if (!ok) throw new AssertionError("case " + n); }
    public static void main(String[] args) {
        java.util.regex.Pattern old = java.util.regex.Pattern.compile("[A-Za-z0-9_-]{11}");
        check(!TubeRuntimePolicy.videoId(null));
        for (int i=0;i<=65535;i++) {
            String s="abcdefghij"+(char)i;
            check(TubeRuntimePolicy.videoId(s)==old.matcher(s).matches());
        }
        for(int len=0;len<=30;len++) { String s=new String(new char[len]).replace('\0','a'); check(TubeRuntimePolicy.videoId(s)==old.matcher(s).matches()); }
        for(int ms:new int[]{-1,0,99,100,1000}) for(long bytes:new long[]{-1,0,131071,131072,1000000}) for(long rate:new long[]{-1,0,1,30000000})
            check(TubeSpeedStats.usableBandwidthSample(ms,bytes,rate)==(ms>=100&&bytes>=131072&&rate>0));
        long m=1048576L;
        for(boolean constrained:new boolean[]{false,true}) {
            long last=0;
            for(long free:new long[]{-1,0,255,256,1023,1024,2047,2048,4095,4096,8191,8192,16384}) {
                long cap=TubeCachePolicy.diskBytes(free*m,constrained);
                check(cap>=last&&cap<=128*m); last=cap;
                if(free<256)check(cap==8*m);
            }
            check(TubeCachePolicy.diskBytes(8192*m,constrained)==(constrained?96:128)*m);
            check(TubeCachePolicy.diskBytes(4096*m,constrained)==64*m);
        }
        System.out.println("PASS: "+n+" native engine policy checks");
    }
}
