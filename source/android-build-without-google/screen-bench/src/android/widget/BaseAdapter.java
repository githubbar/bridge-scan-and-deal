package android.widget;
import java.util.*;
public abstract class BaseAdapter implements ListAdapter { public void notifyDataSetChanged(){} public abstract Object getItem(int i); public abstract long getItemId(int i); }
