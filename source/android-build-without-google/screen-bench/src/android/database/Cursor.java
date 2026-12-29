package android.database;
import java.util.*;
public interface Cursor extends java.io.Closeable { boolean moveToFirst(); String getString(int i); void close(); }
