import com.liskovsoft.smartyoutubetv2.common.utils.TubePerformancePolicy;
public class PerformanceTest {
    static int tests;
    static void check(boolean ok) { tests++; if (!ok) throw new AssertionError("test " + tests); }
    public static void main(String[] args) {
        long m = TubePerformancePolicy.MIB;
        check(TubePerformancePolicy.constrained(false, 2048*m, 1000*m, false));
        check(TubePerformancePolicy.constrained(false, 3072*m, 1000*m, true));
        check(!TubePerformancePolicy.constrained(false, 3072*m, 1000*m, false));
        check(TubePerformancePolicy.constrained(false, 8192*m, 200*m, false));
        check(TubePerformancePolicy.constrained(true, 8192*m, 4000*m, false));
        check(TubePerformancePolicy.bufferBytes(3072*m, 1000*m, true) == 32*m);
        check(TubePerformancePolicy.bufferBytes(8192*m, 4000*m, false) == 96*m);
        check(TubePerformancePolicy.bufferBytes(1024*m, 128*m, true) == 16*m);
        check(TubePerformancePolicy.bufferBytes(1024*m, 8*m, true) == 8*m);
        check(TubePerformancePolicy.bufferMillis(true) == 15000);
        check(TubePerformancePolicy.bufferMillis(false) == 30000);
        check(TubePerformancePolicy.lower(1280,720,30,1920,1080,30));
        check(TubePerformancePolicy.lower(1920,1080,30,1920,1080,60));
        check(!TubePerformancePolicy.lower(1920,1080,60,1280,720,30));
        check(!TubePerformancePolicy.lower(0,0,30,1280,720,30));
        check(!TubePerformancePolicy.lower(1280,720,30,1280,720,30));
        check(TubePerformancePolicy.qualityScore(1280,720,Float.NaN) == 1280L*720*30);
        TubePerformancePolicy.RetryBudget b = new TubePerformancePolicy.RetryBudget();
        for(int i=0;i<4;i++) check(b.take(i*1000));
        check(!b.take(4000)); b.playing(5000); check(!b.take(6000));
        b.playing(7000); check(b.take(127000)); b.reset(); check(b.take(127001));
        check(TubePerformancePolicy.fade(0.8f,0,10)==0.8f);
        check(Math.abs(TubePerformancePolicy.fade(0.8f,5,10)-0.4f)<0.001f);
        check(TubePerformancePolicy.fade(0.8f,10,10)==0);
        check(TubePerformancePolicy.fade(0.8f,20,10)==0);
        System.out.println("PASS: "+tests+" performance policy checks");
    }
}
