package android.graphics.drawable;
import java.util.*;
public class RippleDrawable extends Drawable { Drawable d; public RippleDrawable(android.content.res.ColorStateList c,Drawable d,Drawable m){this.d=d;} public void draw(android.graphics.Canvas c){ d.setBounds(b.left,b.top,b.right,b.bottom); d.draw(c);} }
