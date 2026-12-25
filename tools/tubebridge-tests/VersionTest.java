import com.liskovsoft.smartyoutubetv2.common.utils.TubeReleaseVersion;
public class VersionTest {
 public static void main(String[] args) {
  String[][] cases={{"v1.0.0","0.9.9","1"},{"v0.9.10","0.9.9","1"},{"0.9.9","v0.9.9","0"},{"v0.9.8","0.9.9","-1"},{"v2.1.0","1.99.999","1"},{"0.0.0","0.0.1","-1"},{"v1.0.0","1.0.0","0"},{"1.0.1","v1.0.0","1"},{"1.0.0","1.0.1","-1"}};
  for (String[] c:cases) if(TubeReleaseVersion.compare(c[0],c[1])!=Integer.parseInt(c[2])) throw new AssertionError();
  for(String s:new String[]{"v1.0.0-beta","v01.0.0","1.2","https://evil.example/","9999999.0.0","1.0.0\n","v1.2.3/../../","","1.0.0-rc.1","1.0.0.0"}) {
   try {TubeReleaseVersion.parse(s); throw new AssertionError(s);}catch(IllegalArgumentException ok){}
  }
  System.out.println("19 version comparison / invalid-tag tests passed");
 }
}
