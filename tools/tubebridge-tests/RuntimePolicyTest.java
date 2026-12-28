import com.liskovsoft.smartyoutubetv2.common.utils.TubeRuntimePolicy;
public class RuntimePolicyTest {
 static int n; static void c(boolean v){ if(!v)throw new AssertionError("case "+n);n++; }
 public static void main(String[] a){
  for(int x:new int[]{10,15,60,80})c(TubeRuntimePolicy.memoryPressure(x));
  for(int x:new int[]{0,5,20,40})c(!TubeRuntimePolicy.memoryPressure(x));
  c(!TubeRuntimePolicy.recentlyPressured(0,-1));c(TubeRuntimePolicy.recentlyPressured(60000,1));c(!TubeRuntimePolicy.recentlyPressured(60001,1));c(!TubeRuntimePolicy.recentlyPressured(10,11));
  long[] ms={1000,2000,4000,8000,10000,10000}; for(int i=0;i<ms.length;i++)c(TubeRuntimePolicy.networkDelay(i)==ms[i]);
  c(TubeRuntimePolicy.networkDelay(-5)==1000);c(TubeRuntimePolicy.networkDelay(Integer.MAX_VALUE)==10000);
  c(!TubeRuntimePolicy.stableNetwork(0));c(!TubeRuntimePolicy.stableNetwork(1));c(TubeRuntimePolicy.stableNetwork(2));
  for(int ip:new int[]{0x0a000001,0xac100001,0xac1fffff,0xc0a80001})c(TubeRuntimePolicy.privateAddress(ip));
  for(int ip:new int[]{0x7f000001,0xac200001,0x08080808,0xc0a90001})c(!TubeRuntimePolicy.privateAddress(ip));
  c(TubeRuntimePolicy.sameSubnet(0xc0a80101,0xc0a801fe,24));c(!TubeRuntimePolicy.sameSubnet(0xc0a80101,0xc0a80201,24));c(!TubeRuntimePolicy.sameSubnet(1,1,0));c(!TubeRuntimePolicy.sameSubnet(1,1,32));
  c(TubeRuntimePolicy.videoId("dQw4w9WgXcQ"));c(TubeRuntimePolicy.videoId("ab_cd-12345"));c(!TubeRuntimePolicy.videoId("https://x"));c(!TubeRuntimePolicy.videoId("a bcd123456"));c(!TubeRuntimePolicy.videoId(null));c(!TubeRuntimePolicy.videoId("123456789012"));
  for(int ip:new int[]{0x64400000,0x64400001,0x647fffff})c(TubeRuntimePolicy.tailAddress(ip));
  for(int ip:new int[]{0x643fffff,0x64800000,0x0a000001,0xc0a80101,0x7f000001,0x08080808})c(!TubeRuntimePolicy.tailAddress(ip));
  System.out.println("PASS: "+n+" runtime policy checks");
 }
}