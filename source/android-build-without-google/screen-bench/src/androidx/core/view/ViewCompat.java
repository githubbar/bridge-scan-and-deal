package androidx.core.view;
import java.util.*;
public class ViewCompat { public static void setOnApplyWindowInsetsListener(android.view.View v,OnApplyWindowInsetsListener l){ l.onApplyWindowInsets(v,new WindowInsetsCompat()); } }
