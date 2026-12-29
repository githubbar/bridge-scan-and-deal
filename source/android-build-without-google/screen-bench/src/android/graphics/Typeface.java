package android.graphics;
import java.util.*;
public class Typeface { public static final int NORMAL=0,BOLD=1; public int w; Typeface(int w){this.w=w;} public static final Typeface DEFAULT_BOLD=new Typeface(700); public static Typeface create(String f,int s){return new Typeface(f.contains("medium")?500:s==1?700:400);} }
