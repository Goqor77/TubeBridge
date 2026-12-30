import com.liskovsoft.smartyoutubetv2.common.utils.*;
public class UltimatePolicyTest {
 static int n; static void ok(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
 public static void main(String[] a)throws Exception{
 for(String k:TubeRemoteSettingsPolicy.keys()){ok(TubeRemoteSettingsPolicy.allowed(k,"true"));ok(TubeRemoteSettingsPolicy.allowed(k,"false"));ok(!TubeRemoteSettingsPolicy.allowed(k,"1"));ok(!TubeRemoteSettingsPolicy.allowed(k,"TRUE"));}
 for(String k:new String[]{"private_history","remote_allowed","master_password","profile","token","account","","../../x"})ok(!TubeRemoteSettingsPolicy.allowed(k,"true"));
 ok(TubeRemoteSettingsPolicy.allowed("seek","5"));ok(TubeRemoteSettingsPolicy.allowed("seek","10"));ok(!TubeRemoteSettingsPolicy.allowed("seek","50"));ok(!TubeRemoteSettingsPolicy.allowed("seek","05"));
 long m=1048576;ok(TubeCachePolicy.diskBytes(100*m,false)==8*m);ok(TubeCachePolicy.diskBytes(5120*m,true)==16*m);ok(TubeCachePolicy.diskBytes(512*m,false)==16*m);ok(TubeCachePolicy.diskBytes(2048*m,false)==32*m);ok(TubeCachePolicy.diskBytes(5120*m,false)==64*m);ok(TubePerformanceProbe.hashBytesPerSecond()>0);
 System.out.println(n+" checks passed");}
}