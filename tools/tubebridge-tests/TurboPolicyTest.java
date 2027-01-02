import com.liskovsoft.smartyoutubetv2.common.utils.*;
public class TurboPolicyTest {
    static int n;
    static void ok(boolean b) { ++n; if (!b) throw new AssertionError("case "+n); }
    public static void main(String[] args) {
        for (int normal : new int[]{5000,15000,30000,45000}) for (boolean fast : new boolean[]{false,true}) for (float speed : new float[]{0.5f,1f,1.5f,2f}) {
            int target = TubeTurboPolicy.streamTarget(normal,fast,speed);
            ok(target == (normal>=15000 && fast && speed==1f ? normal*2/3 : normal));
            ok(target<=normal && target>=5000);
            if(target<normal) {
                ok(TubeTurboPolicy.keepLoading((target-1)*1000L,target,false));
                ok(!TubeTurboPolicy.keepLoading(target*1000L,target,false));
                ok(!TubeTurboPolicy.keepLoading((target-2999)*1000L,target,true));
                ok(TubeTurboPolicy.keepLoading((target-3001)*1000L,target,true));
            }
        }
        for (long bps : new long[]{-1,0,9999999,10000000,24999999,25000000,100000000}) for(boolean stall:new boolean[]{false,true}) {
            ok(TubeTurboPolicy.fast(bps,stall)==(bps>=25000000L&&!stall));
            for(boolean fg:new boolean[]{false,true})for(boolean idle:new boolean[]{false,true})for(boolean net:new boolean[]{false,true})for(boolean constrained:new boolean[]{false,true})
                ok(TubeTurboPolicy.warm(fg,idle,net,constrained,bps)==(fg&&idle&&net&&!constrained&&bps>=10000000L));
        }
        for (boolean online:new boolean[]{false,true})for(boolean validated:new boolean[]{false,true})for(boolean live:new boolean[]{false,true})for(int samples=0;samples<=3;samples++)
            ok(TubeTurboPolicy.confirmedNetwork(online,validated,live,samples)==(online&&(!live||validated)&&samples>=2));
        ok(TubeTurboPolicy.livePollMs(true)==1000);ok(TubeTurboPolicy.livePollMs(false)==1500);
        TubeTurboPolicy.Freeze f=new TubeTurboPolicy.Freeze();
        for(int t=0;t<20000;t+=2000) ok(!f.sample(true,1000,t));
        ok(f.sample(true,1000,20000));
        for(int t=22000;t<50000;t+=2000) ok(!f.sample(true,1000,t));
        f.reset(false); for(int t=50000;t<=80000;t+=2000) ok(!f.sample(true,1000,t));
        f.reset(true);for(int t=0;t<=60000;t+=2000) ok(!f.sample(true,1000+t,t));
        f.reset(true);for(int t=0;t<=60000;t+=2000) ok(!f.sample(false,1000,t));
        f.reset(true);ok(!f.sample(true,1000,0));ok(!f.sample(true,1000,30000));
        f.reset(true);for(int t=0;t<20000;t+=2000)ok(!f.sample(true,1000,t));ok(!f.sample(true,100,20000));
        f.reset(true);for(int t=0;t<20000;t+=2000)ok(!f.sample(true,2000,t));ok(!f.sample(true,1000,20000));
        ok(TubeSpeedStats.medianReady()==-1);TubeSpeedStats.ready(100);ok(TubeSpeedStats.medianReady()==100);TubeSpeedStats.ready(300);ok(TubeSpeedStats.medianReady()==200);TubeSpeedStats.ready(200);ok(TubeSpeedStats.medianReady()==200);
        for(int i=1;i<=10;i++)TubeSpeedStats.ready(i*100);ok(TubeSpeedStats.medianReady()==550);ok(TubeSpeedStats.samples()==10);
        ok(TubeSpeedStats.freezeRecoveries()==0);TubeSpeedStats.freezeRecovery();ok(TubeSpeedStats.freezeRecoveries()==1);ok(TubeSpeedStats.decoderRecoveries()==0);TubeSpeedStats.decoderRecovery();ok(TubeSpeedStats.decoderRecoveries()==1);
        System.out.println("PASS: "+n+" turbo policy checks");
    }
}
