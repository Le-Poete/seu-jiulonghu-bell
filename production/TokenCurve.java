package seu;

import java.util.Arrays;
import java.util.Locale;

/** Token amounts are independent of the drop check. The sketch uses an expanded
 * low-value axis. Its ordinate is draw weight per equal horizontal interval. */
public final class TokenCurve {
    static final int MIN=10_000, PEAK=2_000_000, MAX=100_000_000, UNIT=4_000_000;
    static final int FIRST=280, LAST=283;
    private static final int[] OLD_UNITS={1,3,8,20};
    private static final int STEPS=10_000;
    private static final double[] WEIGHTS={
        .215,.310,.470,.670,.860,.972,1.000,.935,.847,.757,.685,
        .612,.530,.440,.360,.273,.208,.175,.168,.170,.226
    };
    private static final double[] CDF=new double[STEPS+1];
    static {
        for(int j=0;j<STEPS;j++)CDF[j+1]=CDF[j]+weight((j+.5)/STEPS);
        for(int j=1;j<=STEPS;j++)CDF[j]/=CDF[STEPS];
    }
    private static double slope(int i){
        int last=WEIGHTS.length-1;
        if(i==0)return WEIGHTS[1]-WEIGHTS[0];
        if(i==last)return WEIGHTS[last]-WEIGHTS[last-1];
        double l=WEIGHTS[i]-WEIGHTS[i-1],r=WEIGHTS[i+1]-WEIGHTS[i];
        return l*r<=0?0:2*l*r/(l+r);
    }
    // Shape-preserving cubic interpolation. No overshoot at the peak or tail.
    static double weight(double u){
        double a=u*(WEIGHTS.length-1);
        int i=Math.min(WEIGHTS.length-2,(int)a);
        double t=a-i,b=1-t;
        return WEIGHTS[i]*(1+2*t)*b*b+t*b*b*slope(i)
             + WEIGHTS[i+1]*(3-2*t)*t*t-b*t*t*slope(i+1);
    }
    static double amountAt(double u){
        double rise=(PEAK-MIN)/.30;
        double v=Math.max(0,(u-.30)/.70);
        return MIN+rise*u+(MAX-MIN-rise)*v*v*v;
    }
    public static int roll(double probability){
        if(!(probability>=0 && probability<=1))throw new IllegalArgumentException("invalid quantile");
        if(probability==1)return MAX;
        int j=Arrays.binarySearch(CDF,probability);
        if(j<0)j=-j-2;
        double offset=(probability-CDF[j])/(CDF[j+1]-CDF[j]);
        return (int)Math.clamp(Math.round(amountAt((j+offset)/STEPS)),MIN,MAX);
    }
    public static int tier(int n){
        return n<9_000_000?280:n<20_000_000?281:n<45_000_000?282:283;
    }
    static boolean api(int k){return FIRST<=k && k<=LAST;}
    static int amount(int k,int recorded){
        if(!api(k))return 0;
        return recorded>=MIN && recorded<=MAX && tier(recorded)==k?recorded:OLD_UNITS[k-FIRST]*UNIT;
    }
    public static int price(int n){return Math.max(1,(int)((65L*n+UNIT/2)/UNIT));}
    static String digits(int n){return String.format(Locale.ROOT,"%,d",n);}
    static String label(int n){return digits(n)+" Token";}
    private TokenCurve(){}
}
