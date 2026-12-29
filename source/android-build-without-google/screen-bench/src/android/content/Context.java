package android.content;
import java.util.*;
public class Context { public static java.io.File ROOT=new java.io.File("/tmp/rel/bench/data"); public static List<Intent> STARTED=new ArrayList<>();
 public static final int MODE_PRIVATE=0; static android.content.res.Resources R=new android.content.res.Resources(); static Map<String,SharedPreferences> P=new HashMap<>();
 public android.content.res.Resources getResources(){return R;} public java.io.File getFilesDir(){java.io.File f=new java.io.File(ROOT,"files");f.mkdirs();return f;} public java.io.File getCacheDir(){java.io.File f=new java.io.File(ROOT,"cache");f.mkdirs();return f;}
 public android.content.res.AssetManager getAssets(){return new android.content.res.AssetManager();} public String getPackageName(){return "com.leykin.bridgescan";} public android.content.pm.PackageManager getPackageManager(){return new android.content.pm.PackageManager();}
 public SharedPreferences getSharedPreferences(String n,int m){return P.computeIfAbsent(n,k->new PrefsImpl());} public void startActivity(Intent i){STARTED.add(i);} public Context getApplicationContext(){return this;} public ContentResolver getContentResolver(){return new ContentResolver();} public Object getSystemService(Class c){return null;} }
