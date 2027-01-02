import com.liskovsoft.smartyoutubetv2.common.utils.TubeRuntimePolicy;
import java.util.Arrays;
import java.util.Random;
import java.util.Locale;
public class NativeProbe {
    static native boolean valid(String s);
    static volatile long sink;
    static long run(String[] values, int loops, boolean nativeMode) {
        long count=0, start=System.nanoTime();
        for(int j=0;j<loops;j++) for(String s:values)
            if(nativeMode ? valid(s) : TubeRuntimePolicy.videoId(s)) count++;
        sink=count;
        return System.nanoTime()-start;
    }
    public static void main(String[] args) {
        System.loadLibrary("tubeprobe");
        for(int i=0;i<=65535;i++) {
            String s="abcdefghij"+(char)i;
            if(valid(s)!=TubeRuntimePolicy.videoId(s)) throw new AssertionError(i);
        }
        if(valid(null)||valid("")||valid("abcdefghijkl")) throw new AssertionError("length/null");
        String[] values=new String[4096]; Random r=new Random(74);
        String chars="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-";
        for(int i=0;i<values.length;i++) {
            StringBuilder b=new StringBuilder();
            for(int j=0;j<11;j++) b.append(chars.charAt(r.nextInt(chars.length())));
            if(i%4==0)b.setCharAt(r.nextInt(11),'!'); values[i]=b.toString();
        }
        for(int i=0;i<4;i++){run(values,80,false);run(values,80,true);}
        double[] java=new double[7], cpp=new double[7];
        for(int i=0;i<7;i++) {
            if(i%2==0){java[i]=run(values,200,false)/819200.0;cpp[i]=run(values,200,true)/819200.0;}
            else{cpp[i]=run(values,200,true)/819200.0;java[i]=run(values,200,false)/819200.0;}
            System.out.printf(Locale.ROOT,"Run %d: Java %.2f ns/op; C++ JNI %.2f ns/op%n",i+1,java[i],cpp[i]);
        }
        Arrays.sort(java);Arrays.sort(cpp);
        System.out.printf(Locale.ROOT,"Median Java %.2f ns/op; C++ JNI %.2f ns/op; JNI/Java %.2fx%n",java[3],cpp[3],cpp[3]/java[3]);
        System.out.println("PASS: 65539 equality/edge checks; desktop JVM only, not ART or TV playback.");
    }
}
