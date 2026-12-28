import com.liskovsoft.smartyoutubetv2.common.utils.TubeNextPolicy;
public class NextPolicyTest {
 static int n; static void c(boolean v){if(!v)throw new AssertionError("case "+n);n++;}
 public static void main(String[] args){
  c(TubeNextPolicy.preload(120000,75000,true,false,false));
  c(TubeNextPolicy.preload(120000,112000,true,false,false));
  c(!TubeNextPolicy.preload(120000,74999,true,false,false));
  c(!TubeNextPolicy.preload(120000,112001,true,false,false));
  c(!TubeNextPolicy.preload(59999,40000,true,false,false));
  c(!TubeNextPolicy.preload(120000,90000,false,false,false));
  c(!TubeNextPolicy.preload(120000,90000,true,true,false));
  c(!TubeNextPolicy.preload(120000,90000,true,false,true));
  c(!TubeNextPolicy.preload(120000,-1,true,false,false));
  c(!TubeNextPolicy.preload(120000,120000,true,false,false));
  String a="video/avc", v="video/x-vnd.on2.vp9", x="video/av01";
  c(TubeNextPolicy.codecScore(v,a,1920,1080,30,1920,1080,30)>0);
  c(TubeNextPolicy.codecScore(v,x,1920,1080,30,1920,1080,30)>0);
  c(TubeNextPolicy.codecScore(v,v,1280,720,30,1920,1080,30)<0);
  c(TubeNextPolicy.codecScore(v,a,3840,2160,30,1920,1080,30)<0);
  c(TubeNextPolicy.codecScore(v,a,1920,1080,60,1920,1080,30)<0);
  c(TubeNextPolicy.codecScore(v,a,1280,720,30,1920,1080,60)>0);
  c(TubeNextPolicy.codecScore(v,"video/unknown",1280,720,30,1920,1080,60)<0);
  c(TubeNextPolicy.codecScore(null,a,1280,720,30,1920,1080,60)<0);
  c(TubeNextPolicy.codecScore(v,a,0,720,30,1920,1080,60)<0);
  c(TubeNextPolicy.codecScore(v,a,1920,1080,30,1920,1080,30)>TubeNextPolicy.codecScore(v,x,1920,1080,30,1920,1080,30));
  System.out.println("PASS: "+n+" next policy checks");
 }
}
