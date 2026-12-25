import com.liskovsoft.smartyoutubetv2.common.utils.TubeUpdatePolicy;
import java.net.URL;
public class UpdatePolicyTest {
 static int n;
 static void check(boolean v) { if (!v) throw new AssertionError("case " + n); n++; }
 static void reject(Runnable r) { try { r.run(); } catch (IllegalArgumentException e) { n++; return; } throw new AssertionError("accepted bad input " + n); }
 public static void main(String[] args) throws Exception {
  String hash = new String(new char[64]).replace('\0','a');
  String apk = "TubeBridge-1.2.0-arm64-v8a.apk";
  check(TubeUpdatePolicy.assetName("1.2.0","arm64-v8a").equals(apk));
  check(TubeUpdatePolicy.assetName("1.2.0","armeabi-v7a").endsWith("armeabi-v7a.apk"));
  reject(() -> TubeUpdatePolicy.assetName("../1.2.0","universal"));
  reject(() -> TubeUpdatePolicy.assetName("1.2.0","x86"));
  check(TubeUpdatePolicy.allowed(new URL("https://github.com/Goqor77/TubeBridge/releases/download/v1.2.0/"+apk)));
  check(TubeUpdatePolicy.allowed(new URL("https://release-assets.githubusercontent.com/foo")));
  check(!TubeUpdatePolicy.allowed(new URL("http://github.com/Goqor77/TubeBridge/releases/download/x")));
  check(!TubeUpdatePolicy.allowed(new URL("https://github.com/Other/TubeBridge/releases/download/x")));
  check(!TubeUpdatePolicy.allowed(new URL("https://release-assets.githubusercontent.com.evil.org/foo")));
  check(!TubeUpdatePolicy.allowed(new URL("https://user@release-assets.githubusercontent.com/foo")));
  check(!TubeUpdatePolicy.allowed(new URL("https://release-assets.githubusercontent.com:444/foo")));
  check(TubeUpdatePolicy.checksum(hash+"  "+apk+"\n",apk).equals(hash));
  check(TubeUpdatePolicy.checksum(hash.toUpperCase()+" *"+apk+"\r\n",apk).equals(hash));
  reject(() -> TubeUpdatePolicy.checksum(hash+"  "+apk+"\n"+hash+"  "+apk,apk));
  reject(() -> TubeUpdatePolicy.checksum(hash+"  other.apk",apk));
  reject(() -> TubeUpdatePolicy.checksum("aaaa  "+apk,apk));
  check(TubeUpdatePolicy.certificate("Signing mode: persistent\nCertificate SHA-256: "+hash).equals(hash));
  reject(() -> TubeUpdatePolicy.certificate("Signing mode: test\nCertificate SHA-256: "+hash));
  reject(() -> TubeUpdatePolicy.certificate("Certificate SHA-256: "+hash));
  reject(() -> TubeUpdatePolicy.certificate("Signing mode: persistent\nCertificate SHA-256: "+hash+"\nCertificate SHA-256: "+hash));
  check(TubeUpdatePolicy.hex(new byte[]{0,1,15,16,-1}).equals("00010f10ff"));
  System.out.println("PASS " + n + " update policy checks");
 }
}
