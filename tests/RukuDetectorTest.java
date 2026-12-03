package com.namaztracker;
public final class RukuDetectorTest {
    private static long now;
    private static int counts;
    private static void hold(RukuDetector d, double angle, int millis) {
        for(int i=0;i<millis;i+=50) {now+=50; if(d.update(now,angle))counts++;}
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void reset(){now=0;counts=0;}
    public static void main(String[] args){
        reset(); RukuDetector d=new RukuDetector(true,45);
        hold(d,0,2000); hold(d,75,250);hold(d,0,2000);check(counts==0,"brief bend rejected");
        hold(d,75,2500);check(counts==0,"held bow not counted early");hold(d,0,2000);check(counts==1,"first Ruku counted once");
        for(int i=0;i<2;i++){hold(d,65,1700);hold(d,0,2000);}check(counts==1,"two possible Sajdah cycles skipped");
        hold(d,80,2000);hold(d,0,2000);check(counts==2,"next Ruku counted");
        reset(); d=new RukuDetector(false,45);hold(d,0,2000);hold(d,75,2000);hold(d,0,2000);hold(d,75,2000);hold(d,0,2000);check(counts==2,"simple mode counts both bows");
        reset();d=new RukuDetector(false,45);hold(d,0,2000);hold(d,75,400);now+=3000;hold(d,75,2000);hold(d,0,2000);check(counts==0,"gap invalidates stale bow");
        reset();d=new RukuDetector(false,45);hold(d,0,2000);hold(d,30,3000);hold(d,0,2000);check(counts==0,"shallow bow ignored");
        check(Math.abs(RukuDetector.angle(new float[]{0,9.8f,0},new float[]{0,0,9.8f})-90)<0.001,"orientation angle");
        System.out.println("PASS: 8 synthetic motion assertions.");
    }
}
