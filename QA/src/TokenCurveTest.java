package seu;

import java.util.Arrays;
import java.util.Random;

/** Standalone checks against the sketch, the target tail and the legacy prices. */
public class TokenCurveTest {
 public static void main(String[] args){
  check(TokenCurve.roll(0)==10000 && TokenCurve.roll(1)==100000000,"bounds");
  check(TokenCurve.amountAt(.30)==2000000 && TokenCurve.weight(.30)==1,"peak");
  check(TokenCurve.weight(.9)<TokenCurve.weight(.95) && TokenCurve.weight(.95)<TokenCurve.weight(1),"tail upturn");
  int[] edges={10000,9000000,20000000,45000000,100000000};
  for(int i=1;i<4;i++){
   check(TokenCurve.tier(edges[i]-1)==279+i&&TokenCurve.tier(edges[i])==280+i,"tier boundary");
  }
  int[] old={1,3,8,20};
  for(int i=0;i<4;i++){
   int t=TokenCurve.amount(280+i,0);
   check(t==old[i]*TokenCurve.UNIT && TokenCurve.price(t)==65*old[i] && TokenCurve.tier(t)==280+i,"legacy");
  }
  int[] counts=new int[4];
  int size=1_000_000,tail=0,quantileTail=0;
  int[] sample=new int[size];
  Random rng=new Random(20261221);
  long sum=0,coins=0;int previous=0;
  for(int j=0;j<size;j++){
   int n=TokenCurve.roll(rng.nextDouble());
   check(n>=edges[0]&&n<=edges[4],"support");
   sample[j]=n;sum+=n;coins+=TokenCurve.price(n);counts[TokenCurve.tier(n)-280]++;
   if(n>=90_000_000)tail++;
   double u=(j+.5)/size;
   int a=TokenCurve.roll(u);
   check(a>=previous,"inverse CDF");previous=a;
   if(a>=90_000_000)quantileTail++;
   check(TokenCurve.weight(u)>0 && TokenCurve.weight(u)<1,"peak dominates");
  }
  Arrays.sort(sample);
  check(Math.abs(quantileTail-10_000)<25,"target 1 percent");
  check(Math.abs(tail-10_000)<550,"random tail");
  check(Math.abs(sample[size/2]-2615113)<30000,"median");
  check(Math.abs((double)sum/size-9700087)<100000,"mean");
  System.out.println("PASS samples="+size+" tiers="+Arrays.toString(counts)+" tail90M="+tail+" quantileTail="+quantileTail);
  System.out.println("median="+sample[size/2]+" p90="+sample[size*9/10]+" mean="+(double)sum/size+" meanCoins="+(double)coins/size);
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
