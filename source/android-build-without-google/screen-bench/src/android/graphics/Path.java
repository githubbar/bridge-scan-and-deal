package android.graphics;
import java.util.*;
public class Path { public java.awt.geom.Path2D.Float p=new java.awt.geom.Path2D.Float(); public void rewind(){p.reset();} public void moveTo(float a,float b){p.moveTo(a,b);} public void lineTo(float a,float b){p.lineTo(a,b);} public void close(){p.closePath();} }
