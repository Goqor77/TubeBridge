import com.liskovsoft.smartyoutubetv2.common.utils.TubeRuntimePolicy;
import java.util.regex.Pattern;
public class ExtremePolicyTest {
    public static void main(String[] args) {
        Pattern expected=Pattern.compile("[A-Za-z0-9_-]{11}");
        char[] value="abcdefghijk".toCharArray(); int tests=0;
        for(int pos=0;pos<11;pos++) {
            char saved=value[pos];
            for(int c=0;c<65536;c++) {
                value[pos]=(char)c;String s=new String(value);
                if(TubeRuntimePolicy.videoId(s)!=expected.matcher(s).matches())throw new AssertionError(pos+":"+c);
                tests++;
            }
            value[pos]=saved;
        }
        if(TubeRuntimePolicy.videoId(null))throw new AssertionError("null");tests++;
        for(int size=0;size<32;size++){String s=new String(new char[size]).replace('\0','a');if(TubeRuntimePolicy.videoId(s)!=expected.matcher(s).matches())throw new AssertionError(size);tests++;}
        System.out.println("PASS: "+tests+" exhaustive position/UTF-16 and length/null checks");
    }
}
