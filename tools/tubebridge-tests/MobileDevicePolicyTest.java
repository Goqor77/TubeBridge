import com.liskovsoft.smartyoutubetv2.common.utils.TubeMobileDevicePolicy;

public class MobileDevicePolicyTest {
    private static int checks;
    private static void check(String name, boolean expected, boolean touch, boolean phone,
            boolean portrait, int dp, boolean mode, boolean tv, boolean leanbackOnly) {
        if (TubeMobileDevicePolicy.isPhone(touch, phone, portrait, dp, mode, tv, leanbackOnly) != expected)
            throw new AssertionError(name);
        checks++;
    }
    public static void main(String[] args) {
        check("phone portrait", true,true,true,true,393,false,false,false);
        check("phone landscape", true,true,true,true,393,false,false,false);
        check("phone vendor TV flags", true,true,true,true,393,true,true,true);
        check("phone lacking telephony feature", true,true,false,true,393,false,false,false);
        check("small vendor TV mode", true,true,false,true,393,true,false,false);
        check("wifi tablet", true,true,false,true,800,false,false,false);
        check("TV box with leanback only", false,false,false,false,960,true,false,true);
        check("TV box without leanback only", false,false,false,false,960,true,false,false);
        check("TV reports portrait", false,false,false,true,360,true,false,false);
        check("TV hardware touch", false,true,false,true,400,true,true,false);
        check("TV leanback only touch", false,true,false,true,400,true,false,true);
        check("unknown non-touch", false,false,false,true,400,false,false,false);
        check("large touch television mode", false,true,false,true,800,true,false,false);
        check("unknown width TV mode", false,true,false,true,0,true,false,false);
        check("small landscape-only display", false,true,false,false,400,true,false,false);
        check("Yandex/Skyworth no touch", false,false,false,false,540,false,false,false);
        System.out.println("PASS: " + checks + " device cases");
    }
}
