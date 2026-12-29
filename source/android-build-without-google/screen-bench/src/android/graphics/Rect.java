package android.graphics;
import java.util.*;
public class Rect { public int left,top,right,bottom; public boolean isEmpty(){return right<=left||bottom<=top;} public int width(){return right-left;} public int height(){return bottom-top;} public float exactCenterX(){return (left+right)/2f;} public float exactCenterY(){return (top+bottom)/2f;} }
