import java.util.*;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeSpeedStats;
public class MedianTest {
 public static void main(String[] args) {
  Random r=new Random(31); ArrayDeque<Long> q=new ArrayDeque<>(); int n=0;
  if(TubeSpeedStats.medianReady()!=-1)throw new AssertionError();
  for(int i=0;i<20000;i++) {
   long v=r.nextInt(140000)-10000; TubeSpeedStats.ready(v);
   if(v>=0&&v<=120000){if(q.size()==10)q.removeFirst();q.addLast(v);}
   long expected=-1;
   if(!q.isEmpty()){ArrayList<Long> a=new ArrayList<>(q);Collections.sort(a);int s=a.size();expected=s%2==1?a.get(s/2):(a.get(s/2-1)+a.get(s/2))/2;}
   if(TubeSpeedStats.medianReady()!=expected||TubeSpeedStats.medianReady()!=expected||TubeSpeedStats.samples()!=q.size())throw new AssertionError(i);
   n++;
  }
  System.out.println("PASS: "+n+" randomized rolling median sequences; repeated reads, invalid samples, ring wrap.");
 }
}
