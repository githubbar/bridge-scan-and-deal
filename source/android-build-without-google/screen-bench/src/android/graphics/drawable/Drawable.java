package android.graphics.drawable;
import java.util.*;
public abstract class Drawable { android.graphics.Rect b=new android.graphics.Rect(); public void setBounds(int l,int t,int r,int o){b.left=l;b.top=t;b.right=r;b.bottom=o;} public final android.graphics.Rect getBounds(){return b;} public abstract void draw(android.graphics.Canvas c); public void setAlpha(int a){} public void setColorFilter(android.graphics.ColorFilter f){} public int getOpacity(){return 0;} }
