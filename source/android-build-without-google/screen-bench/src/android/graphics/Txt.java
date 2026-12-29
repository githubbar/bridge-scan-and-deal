package android.graphics;
import java.util.*;
import java.awt.*; import java.awt.font.*;
public class Txt { static Map<Integer,Font> F=new HashMap<>(); static Font SYM; static FontRenderContext C=new FontRenderContext(null,true,true);
 public static Font font(int w,float s){ return F.computeIfAbsent(w,k->{ try { return Font.createFont(Font.TRUETYPE_FONT,new java.io.File("/tmp/rel/bench/Roboto-"+k+".ttf")); } catch(Exception e){ throw new RuntimeException(e);} }).deriveFont(s); }
 static Font sym(float s){ if(SYM==null) try{ SYM=Font.createFont(Font.TRUETYPE_FONT,new java.io.File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")); }catch(Exception e){throw new RuntimeException(e);} return SYM.deriveFont(s); }
 public static Font pick(char c,int w,float s){ Font f=font(w,s); return f.canDisplay(c)?f:sym(s); }
 public static float width(CharSequence s,int a,int b,int w,float z){ float x=0; for(int i=a;i<b;i++) x+=(float)pick(s.charAt(i),w,z).getStringBounds(String.valueOf(s.charAt(i)),C).getWidth(); return x; } }
