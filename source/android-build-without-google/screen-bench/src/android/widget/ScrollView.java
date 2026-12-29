package android.widget;
import java.util.*;
import android.view.*; public class ScrollView extends FrameLayout { boolean f; public static int CONTENT; public ScrollView(android.content.Context c){super(c);} protected ViewGroup.LayoutParams def(){return new LayoutParams(-1,-2);} public void setFillViewport(boolean b){f=b;}
 public void measure(int w,int wm,int h,int hm){ W=w;H=h; for(View v:ch){ child(v,w-pl-pr,2,0,0); CONTENT=v.H+pt+pb; if(f&&v.H<h-pt-pb) v.measure(w-pl-pr,2,h-pt-pb,2); } } protected void kids(android.graphics.Canvas c){ java.awt.Shape s=c.g.getClip(); c.g.clipRect(0,0,W,H); super.kids(c); c.g.setClip(s);} }
