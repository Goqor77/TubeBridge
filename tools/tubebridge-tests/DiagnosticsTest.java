import com.liskovsoft.smartyoutubetv2.common.utils.TubePlaybackDiagnostics;

public class DiagnosticsTest {
    private static int checks;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("case " + (checks + 1)); checks++; }
    public static void main(String[] args) {
        TubePlaybackDiagnostics.BufferTracker a = new TubePlaybackDiagnostics.BufferTracker();
        TubePlaybackDiagnostics.BufferTracker b = new TubePlaybackDiagnostics.BufferTracker();
        a.update(false, 10);
        check(TubePlaybackDiagnostics.bufferingCount() == 0);
        a.update(true, 100);
        a.update(true, 150);
        check(TubePlaybackDiagnostics.bufferingCount() == 1);
        b.update(true, 200);
        check(TubePlaybackDiagnostics.bufferingCount() == 2);
        a.update(false, 600);
        check(TubePlaybackDiagnostics.bufferMillis() == 500);
        b.update(false, 1100);
        check(TubePlaybackDiagnostics.bufferMillis() == 1400);
        check(TubePlaybackDiagnostics.longestBufferMillis() == 900);
        b.update(false, 1200);
        check(TubePlaybackDiagnostics.bufferMillis() == 1400);
        a.update(true, 1400);
        a.update(false, 1300);
        check(TubePlaybackDiagnostics.bufferMillis() == 1400);
        a.update(true, 2000);
        a.update(false, 4000);
        check(TubePlaybackDiagnostics.longestBufferMillis() == 2000);
        check(TubePlaybackDiagnostics.bufferMillis() == 3400);
        for (int i=0;i<5;i++) TubePlaybackDiagnostics.error(i);
        TubePlaybackDiagnostics.error(999);
        TubePlaybackDiagnostics.error();
        check(TubePlaybackDiagnostics.errors() == 7);
        for (int i=0;i<5;i++) check(TubePlaybackDiagnostics.errorsOfType(i) == 1);
        check(TubePlaybackDiagnostics.errorsOfType(-1) == 2);
        check(TubePlaybackDiagnostics.errorsOfType(999) == 2);
        System.out.println("PASS: " + checks + " diagnostics checks");
    }
}
