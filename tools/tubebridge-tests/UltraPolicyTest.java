import com.liskovsoft.smartyoutubetv2.common.utils.*;
import java.util.Random;
public class UltraPolicyTest {
    static int checks;
    static void check(boolean b) { ++checks; if (!b) throw new AssertionError("case " + checks); }
    static boolean old(long d,long p,boolean playing,boolean constrained,boolean metered) {
        return playing && !constrained && !metered && d>=60000 && p>=0 && p<d && d-p<=45000 && d-p>=8000;
    }
    public static void main(String[] args) {
        for(long d:new long[]{Long.MIN_VALUE,-1,0,59999,60000,60001,120000,3600000,Long.MAX_VALUE}) {
            for(long p:new long[]{Long.MIN_VALUE,-1,0,1,15000,52000,59999,d,d-1,d-7999,d-8000,d-8001,d-44999,d-45000,d-45001,Long.MAX_VALUE})
                for(int f=0;f<8;f++){
                    boolean playing=(f&1)!=0, c=(f&2)!=0,m=(f&4)!=0;
                    check(TubeNextPolicy.preload(d,p,playing,c,m)==old(d,p,playing,c,m));
                    check((TubeNextPolicy.preloadWindow(d,p,playing)&&!c&&!m)==old(d,p,playing,c,m));
                }
        }
        Random random=new Random(31);
        for(int i=0;i<50000;i++) {
            long d=random.nextInt(7200000)-1000, p=random.nextInt(7200000)-1000;
            boolean playing=random.nextBoolean(),c=random.nextBoolean(),m=random.nextBoolean();
            check(TubeNextPolicy.preload(d,p,playing,c,m)==old(d,p,playing,c,m));
        }
        for(boolean eligible:new boolean[]{false,true}) for(boolean constrained:new boolean[]{false,true})
            for(long speed:new long[]{-1,0,9999999,10000000,25000000,Long.MAX_VALUE})
                check(TubeTurboPolicy.warm(true,true,eligible,constrained,speed)==(eligible&&speed>=10000000L&&!constrained));
        // Count *potential* guard invocations, not elapsed time. Assumes no successful preload,
        // one tick per second, all earlier gates pass, next candidate valid and network eligible.
        int oldProbes=0,newProbes=0;
        for(int pos=0;pos<1800000;pos+=1000){ oldProbes++; if(TubeNextPolicy.preloadWindow(1800000,pos,true))newProbes++; }
        check(oldProbes==1800);check(newProbes==38);
        System.out.println("PASS: "+checks+" Ultra policy checks");
        System.out.printf("Synthetic 30-minute scenario: guard opportunities %d -> %d (%.2f%% fewer). Not device timing.%n",oldProbes,newProbes,100.0*(oldProbes-newProbes)/oldProbes);
    }
}
