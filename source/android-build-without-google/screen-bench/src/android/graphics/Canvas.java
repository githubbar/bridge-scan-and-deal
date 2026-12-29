package android.graphics;
import java.util.*;
import java.awt.*; import java.awt.geom.*;
public class Canvas { public Graphics2D g; Deque<AffineTransform> t=new ArrayDeque<>(); public Canvas(Graphics2D g){this.g=g;} public int save(){t.push(g.getTransform());return 0;} public void restore(){g.setTransform(t.pop());} public void translate(float x,float y){g.translate(x,y);} public void rotate(float d){g.rotate(Math.toRadians(d));} public void scale(float a,float b){g.scale(a,b);}
 void fill(Shape s,Paint p){ g.setPaint(p.sh!=null?p.sh.p:new java.awt.Color(p.c,true)); if(p.st==Paint.Style.STROKE){ g.setStroke(new BasicStroke(p.sw)); g.draw(s);} else g.fill(s);} 
 public void drawPath(Path p,Paint q){fill(p.p,q);} public void drawRect(Rect r,Paint p){fill(new Rectangle(r.left,r.top,r.width(),r.height()),p);} public void drawRoundRect(float a,float b,float c,float d,float rx,float ry,Paint p){fill(new RoundRectangle2D.Float(a,b,c-a,d-b,2*rx,2*ry),p);} public void drawCircle(float x,float y,float r,Paint p){fill(new Ellipse2D.Float(x-r,y-r,2*r,2*r),p);}
 public void drawText(String s,float x,float y,Paint p){ g.setFont(Txt.font(p.tf==null?400:p.tf.w,p.ts)); g.setPaint(new java.awt.Color(p.c,true)); float w=(float)g.getFont().getStringBounds(s,g.getFontRenderContext()).getWidth(); g.drawString(s,p.al==Paint.Align.CENTER?x-w/2:x,y);} }
