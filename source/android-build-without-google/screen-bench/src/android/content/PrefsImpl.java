package android.content;
import java.util.*;
public class PrefsImpl implements SharedPreferences { Map<String,Object> m=new HashMap<>(); public boolean getBoolean(String k,boolean d){return (Boolean)m.getOrDefault(k,d);} public String getString(String k,String d){return (String)m.getOrDefault(k,d);} public Editor edit(){return new E();} class E implements Editor { public Editor putBoolean(String k,boolean v){m.put(k,v);return this;} public Editor putString(String k,String v){m.put(k,v);return this;} public void apply(){} } }
