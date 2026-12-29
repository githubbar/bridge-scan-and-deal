package android.net;
import java.util.*;
public class Uri { public String p; public Uri(String p){this.p=p;} public String getLastPathSegment(){return p.substring(p.lastIndexOf(47)+1);} public String toString(){return p;} }
