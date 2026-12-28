import com.liskovsoft.smartyoutubetv2.common.utils.TubeSystemPolicy;
public class SystemPolicyTest {
 static int n; static void c(boolean v){if(!v)throw new AssertionError("case "+n);n++;}
 public static void main(String[] args){
 c(TubeSystemPolicy.safe(100,200));c(!TubeSystemPolicy.safe(200,200));c(!TubeSystemPolicy.safe(100,1800101));
 c(TubeSystemPolicy.crashCount(100,0,0)==1);c(TubeSystemPolicy.crashCount(100,90,1)==2);c(TubeSystemPolicy.crashCount(200000,90,1)==1);c(TubeSystemPolicy.crashCount(80,90,1)==1);
 c(TubeSystemPolicy.profile(null).equals("auto"));c(TubeSystemPolicy.profile("invalid").equals("auto"));
 c(TubeSystemPolicy.effective("performance",true,false).equals("lite"));c(TubeSystemPolicy.effective("performance",false,true).equals("lite"));c(TubeSystemPolicy.effective("performance",false,false).equals("performance"));c(TubeSystemPolicy.effective("auto",false,false).equals("balanced"));c(TubeSystemPolicy.effective("lite",false,false).equals("lite"));
 c(TubeSystemPolicy.bufferMs("lite")==15000);c(TubeSystemPolicy.bufferMs("balanced")==30000);c(TubeSystemPolicy.bufferMs("performance")==45000);
 c(TubeSystemPolicy.stale(172800001,1,"verified-x.apk"));c(!TubeSystemPolicy.stale(172800000,1,"verified-x.apk"));c(!TubeSystemPolicy.stale(172800001,1,"settings.xml"));c(!TubeSystemPolicy.stale(1,2,"verified-x.apk"));
 c(TubeSystemPolicy.lowStorage(0));c(!TubeSystemPolicy.lowStorage(-1));c(!TubeSystemPolicy.lowStorage(256*TubeSystemPolicy.MIB));
 c(TubeSystemPolicy.rate(0,2048,2000)==1024);c(TubeSystemPolicy.rate(5,1,2000)==-1);c(TubeSystemPolicy.rate(-1,1,2000)==-1);c(TubeSystemPolicy.rate(0,1,999)==-1);
 c(TubeSystemPolicy.seek(10000,50)==5000);c(TubeSystemPolicy.seek(10000,100)==10000);c(TubeSystemPolicy.seek(10000,101)==-1);c(TubeSystemPolicy.seek(-1,0)==-1);
 c(TubeSystemPolicy.speed(1.5f));c(!TubeSystemPolicy.speed(Float.NaN));c(!TubeSystemPolicy.speed(100f));
 System.out.println("PASS: "+n+" system policy checks");
 }
}
