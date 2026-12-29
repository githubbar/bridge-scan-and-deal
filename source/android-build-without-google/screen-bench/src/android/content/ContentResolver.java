package android.content;
import java.util.*;
public class ContentResolver { public java.io.InputStream openInputStream(android.net.Uri u) throws java.io.IOException {return new java.io.FileInputStream(u.p);} public java.io.OutputStream openOutputStream(android.net.Uri u,String m) throws java.io.IOException {return new java.io.FileOutputStream(u.p);} public android.database.Cursor query(android.net.Uri u,String[] a,String b,String[] c,String d){return null;} }
