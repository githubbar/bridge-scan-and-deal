package android.graphics;
import java.util.*;
public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){ p=new java.awt.TexturePaint(b.i,new java.awt.Rectangle(0,0,b.i.getWidth(),b.i.getHeight())); } }
