package android.widget;
import java.util.*;
import android.view.*; public class FrameLayout extends ViewGroup { public static class LayoutParams extends ViewGroup.MarginLayoutParams { public LayoutParams(int w,int h){super(w,h);} } public FrameLayout(android.content.Context c){super(c);} protected ViewGroup.LayoutParams def(){return new LayoutParams(-1,-1);}
 public void measure(int w,int wm,int h,int hm){ int mw=0,mh=0; for(View v:ch){ child(v,w-pl-pr,wm,h-pt-pb,hm); mw=Math.max(mw,v.W+m(v,0)+m(v,2)); mh=Math.max(mh,v.H+m(v,1)+m(v,3)); } W=wm==2?w:mw+pl+pr; H=hm==2?h:Math.max(minH,mh+pt+pb); } protected void place(){ for(View v:ch) v.layout(pl+m(v,0),pt+m(v,1)); } }
