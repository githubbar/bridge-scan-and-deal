package android.graphics;
import java.util.*;
public class Bitmap { public java.awt.image.BufferedImage i; public enum Config {ARGB_8888} public static Bitmap createBitmap(int[] p,int w,int h,Config c){ Bitmap b=new Bitmap(); b.i=new java.awt.image.BufferedImage(w,h,2); b.i.setRGB(0,0,w,h,p,0,w); return b; } }
