package android.os;
import java.util.*;
public class Handler { public static List<Runnable> Q=new ArrayList<>(); public Handler(Looper l){} public boolean post(Runnable r){Q.add(r);return true;} public boolean postDelayed(Runnable r,long t){Q.add(r);return true;} public void removeCallbacks(Runnable r){Q.remove(r);} public void removeCallbacksAndMessages(Object o){Q.clear();} public static void drain(){ List<Runnable> q=new ArrayList<>(Q); Q.clear(); for(Runnable r:q) r.run(); } }
