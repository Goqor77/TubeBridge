import com.liskovsoft.smartyoutubetv2.common.utils.*;
import java.util.Random;
public class KotlinMigrationTest {
 static int n; static void ok(boolean v){ if(!v)throw new AssertionError("case "+n); n++; }
 static int oldStart(boolean a, boolean e, String p, long b, boolean r){
  if(!a||!e||r||(b>0&&b<8000000L))return 2500;
  if("lite".equals(p))return b>=25000000L?1500:1800;
  if("balanced".equals(p)||"performance".equals(p))return b>=25000000L?1200:1500;
  return 2500;
 }
 static long oldDisk(long f, boolean c){long m=1048576L;if(f<256*m)return 8*m;if(f>=8192*m)return(c?96:128)*m;if(f>=4096*m)return 64*m;if(c)return f>=2048*m?32*m:16*m;return f>=1024*m?32*m:16*m;}
 public static void main(String[] args){
  Random rng=new Random(400);String[] p={null,"lite","balanced","performance","auto",""};
  for(int i=0;i<100000;i++){boolean a=rng.nextBoolean(),e=rng.nextBoolean(),r=rng.nextBoolean();String profile=p[rng.nextInt(p.length)];long b=rng.nextInt(50000000)-100;
   ok(oldStart(a,e,profile,b,r)==TubeFastStartPolicy.startMs(a,e,profile,b,r));long f=(rng.nextLong()&Long.MAX_VALUE)% (20L<<30);ok(oldDisk(f,a)==CacheCandidate.diskBytes(f,a));}
  for(long m:new long[]{Long.MIN_VALUE,-1,0,256L<<20,1024L<<20,2048L<<20,4096L<<20,8192L<<20,Long.MAX_VALUE})for(boolean c:new boolean[]{true,false})for(int d=-1;d<=1;d++)ok(oldDisk(m+d,c)==CacheCandidate.diskBytes(m+d,c));
  TubeSearchSession s=new TubeSearchSession();Object view=new Object(),other=new Object(),account=new String("a"),equalAccount=new String("a");
  ok(!s.matches(view,"cat",1,false,account));long token=s.begin(view,"cat",1,false,account);ok(s.current(token,view));ok(s.matches(view,new String("cat"),1,false,account));ok(!s.matches(view,"cat",1,false,equalAccount));ok(!s.matches(other,"cat",1,false,account));ok(!s.matches(view,"dog",1,false,account));ok(!s.matches(view,"cat",2,false,account));ok(!s.matches(view,"cat",1,true,account));s.invalidate();ok(!s.current(token,view));ok(!s.matches(view,"cat",1,false,account));long next=s.begin(other,null,0,true,null);ok(s.current(next,other));ok(!s.current(token,other));ok(s.matches(other,null,0,true,null));ok(!s.current(next,view));
  System.out.println("PASS: "+n+" migration assertions");
  // Simple microbenchmark; no Android, no I/O; data varies to avoid constant-folding.
  long[] free=new long[4096];boolean[] c=new boolean[4096];for(int i=0;i<4096;i++){free[i]=(rng.nextLong()&Long.MAX_VALUE)%(20L<<30);c[i]=rng.nextBoolean();}
  long[] j=new long[7],k=new long[7];for(int round=-5;round<7;round++){for(int pass=0;pass<2;pass++){boolean kotlin=(pass+(round&1))%2==0;long sum=0,start=System.nanoTime();for(int i=0;i<2000000;i++){int x=i&4095;sum+=kotlin?CacheCandidate.diskBytes(free[x],c[x]):oldDisk(free[x],c[x]);}long dt=System.nanoTime()-start;if(round>=0)(kotlin?k:j)[round]=dt; if(sum==0)throw new AssertionError(); }}
  java.util.Arrays.sort(j);java.util.Arrays.sort(k);System.out.printf(java.util.Locale.ROOT,"Disk policy median: Java %.2f ns/op; Kotlin static candidate %.2f ns/op%n",j[3]/2000000.0,k[3]/2000000.0);
 }
}
