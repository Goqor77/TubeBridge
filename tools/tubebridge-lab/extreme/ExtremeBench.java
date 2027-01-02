import java.util.*;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeRuntimePolicy;
public class ExtremeBench {
    static native boolean cppValid(String s);
    static native int cppBatch(byte[] b);
    static native boolean rustValid(String s);
    static native int rustBatch(byte[] b);
    static volatile long sink;
    static final int SIZE=4096;
    static final String[] ids=new String[SIZE];
    static final byte[] packed=new byte[SIZE*11];
    static boolean validChar(int c) {return c>='A'&&c<='Z'||c>='a'&&c<='z'||c>='0'&&c<='9'||c=='_'||c=='-';}
    static boolean maskChar(int c) {
        return c < 64 ? c >= 0 && ((0x03ff200000000000L >>> c)&1L)!=0 : c <128 && ((0x07fffffe87fffffeL >>> (c-64))&1L)!=0;
    }
    static boolean rangeValid(String s) {if(s==null||s.length()!=11)return false;for(int i=0;i<11;i++)if(!validChar(s.charAt(i)))return false;return true;}
    static boolean maskValid(String s) { if(s==null||s.length()!=11)return false; for(int i=0;i<11;i++)if(!maskChar(s.charAt(i)))return false;return true; }
    static int javaBatch(byte[] b) {int n=0; for(int i=0;i<b.length;i+=11){boolean ok=true;for(int j=0;j<11;j++)if(!validChar(b[i+j]&255)){ok=false;break;}if(ok)n++;}return n;}
    static int maskBatch(byte[] b) {int n=0;for(int i=0;i<b.length;i+=11){boolean ok=true;for(int j=0;j<11;j++)if(!maskChar(b[i+j]&255)){ok=false;break;}if(ok)n++;}return n;}
    static long timed(int mode, boolean batch, int loops) {
        long n=0, start=System.nanoTime();
        for(int k=0;k<loops;k++) {
            if(batch) switch(mode){case 0:n+=javaBatch(packed);break;case 1:n+=KotlinProbe.batch(packed);break;case 2:n+=cppBatch(packed);break;case 3:n+=maskBatch(packed);break;case 4:n+=rustBatch(packed);break;default:throw new AssertionError();}
            else for(String s:ids) {boolean ok;switch(mode){case 0:ok=rangeValid(s);break;case 1:ok=KotlinProbe.valid(s);break;case 2:ok=cppValid(s);break;case 3:ok=TubeRuntimePolicy.videoId(s);break;case 4:ok=rustValid(s);break;default:throw new AssertionError();}if(ok)n++;}
        }
        sink=n;
        if(n!=(long)expected*loops)throw new AssertionError("checksum "+mode+" "+n);
        return System.nanoTime()-start;
    }
    static int expected;
    static void eq(String s, boolean rust) {
        boolean x=rangeValid(s);
        if(x!=TubeRuntimePolicy.videoId(s))throw new AssertionError("production mismatch");
        if(x!=KotlinProbe.valid(s)||x!=cppValid(s)||x!=maskValid(s)||(rust&&x!=rustValid(s)))throw new AssertionError("validation mismatch");
    }
    public static void main(String[] args) {
        System.loadLibrary("extreme"); boolean rust=args.length>0&&args[0].equals("rust");
        for(int i=0;i<65536;i++)eq("abcdefghij"+(char)i,rust);
        eq(null,rust);eq("",rust);eq("abcdefghijkl",rust);
        Random r=new Random(74);String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-";
        for(int i=0;i<SIZE;i++) {StringBuilder s=new StringBuilder();for(int j=0;j<11;j++)s.append(alphabet.charAt(r.nextInt(alphabet.length())));if(i%4==0)s.setCharAt(r.nextInt(11),'!');ids[i]=s.toString();eq(ids[i],rust);for(int j=0;j<11;j++)packed[i*11+j]=(byte)ids[i].charAt(j);if(TubeRuntimePolicy.videoId(ids[i]))expected++;}
        if(expected!=javaBatch(packed)||expected!=KotlinProbe.batch(packed)||expected!=cppBatch(packed)||expected!=maskBatch(packed)||(rust&&expected!=rustBatch(packed)))throw new AssertionError("batch mismatch");
        System.out.println("PASS: 69635 single-ID cases + batch checksum; expected="+expected);
        String[] names={"Java range (2.0.1)","Kotlin","C++ JNI","Java mask","Rust JNI"};int modes=rust?5:4;
        for(boolean batch:new boolean[]{false,true}) {
            for(int round=0;round<5;round++)for(int m=0;m<modes;m++)timed(m,batch,60);
            double[][] runs=new double[modes][9];
            for(int round=0;round<9;round++) {for(int j=0;j<modes;j++){int m=(j+round)%modes;runs[m][round]=timed(m,batch,180)/(180.0*SIZE);}}
            System.out.println(batch?"TASK batch: packed ASCII IDs, one JNI call / 4096":"TASK single: Java String, one JNI call / ID");
            for(int m=0;m<modes;m++){Arrays.sort(runs[m]);System.out.printf(Locale.ROOT,"%s median %.2f ns/ID; min %.2f; max %.2f%n",names[m],runs[m][4],runs[m][0],runs[m][8]);}
        }
        if(!rust)System.out.println("Rust NOT RUN: rustc missing; no result.");
    }
}
