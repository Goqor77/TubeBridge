import com.liskovsoft.smartyoutubetv2.common.utils.TubeFastStartPolicy;
public class FastStartPolicyTest {
    private static int checks;
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("check " + checks); }
    public static void main(String[] args) {
        for (boolean validated : new boolean[]{false,true})
            for (boolean metered : new boolean[]{false,true})
                for (int kbps : new int[]{-1,0,9999,10000,50000})
                    check(TubeFastStartPolicy.eligibleNetwork(validated,metered,kbps)==(validated&&!metered&&kbps>=10000));
        for (boolean adaptive : new boolean[]{false,true})
            for (boolean eligible : new boolean[]{false,true})
                for (String profile : new String[]{"lite","balanced","performance","auto",null}) {
                    int ms=TubeFastStartPolicy.startMs(adaptive,eligible,profile);
                    int expected=adaptive&&eligible?("lite".equals(profile)?1800:("balanced".equals(profile)||"performance".equals(profile)?1500:2500)):2500;
                    check(ms==expected);
                    check(ms>0&&ms<=5000);
                }
        check(TubeFastStartPolicy.REBUFFER_MS==5000);
        System.out.println("PASS: "+checks+" fast-start policy checks");
    }
}
