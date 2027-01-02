import com.liskovsoft.smartyoutubetv2.common.utils.TubeRequestEpoch;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeStartupTasks;
public class JavaAbiTest {
    public static void main(String[] args) {
        TubeRequestEpoch e = new TubeRequestEpoch();
        long token = e.token(); e.invalidate();
        if (e.current(token)) throw new AssertionError();
        // Compile-check the exact Java API used by SplashPresenter. Main dispatcher is Android-only.
        if (false) { TubeStartupTasks s = new TubeStartupTasks(); s.schedule(() -> {}, 0); s.close(); }
        System.out.println("PASS: Java 8 ABI compile and epoch smoke check");
    }
}
