import com.liskovsoft.smartyoutubetv2.common.utils.*;
public class SpeedPolicyTest {
    static int n;
    static void ok(boolean condition){ if(!condition)throw new AssertionError("Case "+(n+1)); n++; }
    public static void main(String[] args){
        String[] profiles={"lite","balanced","performance","auto",null};
        long[] estimates={-1,0,1,7999999,8000000,24999999,25000000,100000000};
        for(String p:profiles)for(long b:estimates)for(boolean adaptive:new boolean[]{false,true})for(boolean network:new boolean[]{false,true})for(boolean stalled:new boolean[]{false,true}){
            int t=TubeFastStartPolicy.startMs(adaptive,network,p,b,stalled);
            int expected=!adaptive||!network||stalled||(b>0&&b<8000000)?2500:
                    "lite".equals(p)?(b>=25000000?1500:1800):
                    ("balanced".equals(p)||"performance".equals(p))?(b>=25000000?1200:1500):2500;
            ok(t==expected);ok(t<=TubeFastStartPolicy.REBUFFER_MS&&t>=1200);
        }
        for(int i=-3;i<=20;i++){
            long a=TubeRuntimePolicy.recoveryDelay(i,false), l=TubeRuntimePolicy.recoveryDelay(i,true);
            ok(a>=1000&&a<=10000);ok(l>=1000&&l<=4000&&l<=a);
        }
        ok(TubeRuntimePolicy.recoveryDelay(Integer.MIN_VALUE,true)==1000);
        ok(TubeRuntimePolicy.recoveryDelay(Integer.MAX_VALUE,true)==4000);
        ok(TubeRuntimePolicy.recoveryDelay(1,false)==1000);
        ok(TubeRuntimePolicy.recoveryDelay(2,false)==2000);
        ok(TubeRuntimePolicy.recoveryDelay(3,false)==4000);
        ok(TubeRuntimePolicy.recoveryDelay(4,true)==4000);
        Object a="wifi-a", b="wifi-b";
        ok(TubeSpeedStats.lastReady()==-1);ok(TubeSpeedStats.averageReady()==-1);
        TubeSpeedStats.ready(-1);TubeSpeedStats.ready(120001);ok(TubeSpeedStats.samples()==0);
        for(int i=1;i<=12;i++)TubeSpeedStats.ready(i*100);
        ok(TubeSpeedStats.samples()==10);ok(TubeSpeedStats.lastReady()==1200);ok(TubeSpeedStats.averageReady()==750);
        TubeSpeedStats.format(123);TubeSpeedStats.firstFrame(234);ok(TubeSpeedStats.lastFormat()==123);ok(TubeSpeedStats.lastFirstFrame()==234);
        TubeSpeedStats.bandwidth(a,1000,20,200000,30000000);ok(TubeSpeedStats.bandwidth(a,1000)==-1);
        TubeSpeedStats.bandwidth(a,1000,200,1000,30000000);ok(TubeSpeedStats.bandwidth(a,1000)==-1);
        TubeSpeedStats.bandwidth(a,1000,200,200000,30000000);
        ok(TubeSpeedStats.bandwidth(a,1001)==30000000);ok(TubeSpeedStats.bandwidth(b,1001)==-1);ok(TubeSpeedStats.bandwidth(a,121001)==-1);ok(TubeSpeedStats.bandwidth(a,999)==-1);
        TubeSpeedStats.rebuffer(a,1500);ok(TubeSpeedStats.recentRebuffer(a,1500));ok(!TubeSpeedStats.recentRebuffer(b,1500));ok(!TubeSpeedStats.recentRebuffer(a,121501));
        long m=1048576L;ok(TubeCachePolicy.diskBytes(255*m,true)==8*m);ok(TubeCachePolicy.diskBytes(2047*m,true)==16*m);ok(TubeCachePolicy.diskBytes(2048*m,true)==32*m);
        ok(TubePlaybackPolicy.CHECKPOINT_MS==20000L);
        System.out.println("PASS: "+n+" speed policy checks");
    }
}
