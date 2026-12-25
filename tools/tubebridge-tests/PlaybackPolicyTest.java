import com.liskovsoft.smartyoutubetv2.common.utils.TubePlaybackPolicy;
import com.liskovsoft.smartyoutubetv2.common.utils.TubePlaybackDiagnostics;
public class PlaybackPolicyTest {
    private static int count;
    private static void check(boolean ok) { count++; if (!ok) throw new AssertionError("case " + count); }
    public static void main(String[] args) {
        check(TubePlaybackPolicy.seekStep(5000,0)==5000);
        check(TubePlaybackPolicy.seekStep(10000,1999)==10000);
        check(TubePlaybackPolicy.seekStep(5000,2000)==15000);
        check(TubePlaybackPolicy.seekStep(10000,3999)==30000);
        check(TubePlaybackPolicy.seekStep(5000,4000)==30000);
        check(TubePlaybackPolicy.seekStep(10000,4000)==60000);
        check(TubePlaybackPolicy.seekTarget(3000,20000,5000,false)==0);
        check(TubePlaybackPolicy.seekTarget(18000,20000,5000,true)==20000);
        check(TubePlaybackPolicy.seekTarget(8000,20000,5000,false)==3000);
        check(TubePlaybackPolicy.seekTarget(8000,-1,5000,true)==8000);
        check(TubePlaybackPolicy.validCheckpoint(1500,10000));
        check(!TubePlaybackPolicy.validCheckpoint(0,10000));
        check(!TubePlaybackPolicy.validCheckpoint(9500,10000));
        check(!TubePlaybackPolicy.validCheckpoint(5000,-1));
        check(!TubePlaybackPolicy.retryExpired(119999));
        check(TubePlaybackPolicy.retryExpired(120000));
        TubePlaybackDiagnostics.dropped(4); TubePlaybackDiagnostics.dropped(-1);
        check(TubePlaybackDiagnostics.dropped()==4);
        TubePlaybackDiagnostics.buffering(); TubePlaybackDiagnostics.error(); TubePlaybackDiagnostics.reconnect();
        check(TubePlaybackDiagnostics.bufferingCount()==1 && TubePlaybackDiagnostics.errors()==1 && TubePlaybackDiagnostics.reconnects()==1);
        TubePlaybackDiagnostics.decoder("test.decoder"); check(TubePlaybackDiagnostics.decoder().equals("test.decoder"));
        System.out.println("PASS: " + count + " checks");
    }
}
