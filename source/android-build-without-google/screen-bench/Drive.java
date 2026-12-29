import android.app.*; import android.content.*; import android.view.*; import androidx.activity.*; import com.leykin.cardscan.*; import java.awt.*; import java.awt.image.*; import java.io.*; import java.lang.reflect.*; import java.nio.file.*; import java.util.*; import java.util.List;
public class Drive {
 static int W=1080,H=2424; static List<BufferedImage> shots=new ArrayList<>(); static List<String> names=new ArrayList<>();
 static void shot(Activity a,String n){ View v=a.content; v.measure(W,2,H,2); v.layout(0,0); BufferedImage b=new BufferedImage(W,H,1); Graphics2D g=b.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON); g.setColor(Color.WHITE); g.fillRect(0,0,W,H); opaque(v); v.paint(new android.graphics.Canvas(g)); g.setColor(Color.BLACK); g.fillOval(510,40,60,60); shots.add(b); names.add(n); System.out.println("shot "+n+(android.widget.ScrollView.CONTENT>0?" content "+(int)(android.widget.ScrollView.CONTENT/2.625)+"dp of 923":"")); android.widget.ScrollView.CONTENT=0; }
static void opaque(View v){ if(v instanceof ArrowView) v.al=1; if(v instanceof ViewGroup) for(View k:((ViewGroup)v).ch) opaque(k); }
 static <T extends ComponentActivity> T open(Class<T> c,Intent i) throws Exception { T a=c.getDeclaredConstructor().newInstance(); if(i!=null) a.in=i; a.create(); if(!a.fin) a.resume(); return a; }
 static Object f(Object o,String n) throws Exception { Field f=o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
 static void set(Object o,String n,Object v) throws Exception { Field f=o.getClass().getDeclaredField(n); f.setAccessible(true); f.set(o,v); }
 static Object call(Object o,String n,Object... a) throws Exception { for(Method m:o.getClass().getDeclaredMethods()) if((m.getName().equals(n)||m.getName().startsWith(n+"$"))&&m.getParameterCount()==a.length&&!Modifier.isStatic(m.getModifiers())){ m.setAccessible(true); try { return m.invoke(o,a);} catch(InvocationTargetException e){ throw new RuntimeException(e.getCause()); } } throw new NoSuchMethodException(n); }
 static View find(View v,String s){ if(v.vis!=0) return null; if(v instanceof android.widget.TextView&&((android.widget.TextView)v).getText().toString().startsWith(s)) return v; if(v instanceof ViewGroup) for(View k:((ViewGroup)v).ch){ View r=find(k,s); if(r!=null) return r; } return null; }
 static Intent click(Activity a,String s){ View v=find(a.content,s); if(v==null) throw new RuntimeException("no button: "+s); int n=Context.STARTED.size(); while(v!=null&&v.cl==null) v=v.parent; v.cl.onClick(v); return Context.STARTED.size()>n?Context.STARTED.get(Context.STARTED.size()-1):null; }
 static void hold(Activity a,String s){ View v=find(a.content,s); v.ll.onLongClick(v); }
 static void pick(int i){ AlertDialog.LAST.on.onClick(null,i); }
 static void ready(Object a) throws Exception { Thread.sleep(500); set(a,"problem",null); set(a,"loaded",true); if(a instanceof LiveActivity){ ((View)f(a,"start")).setAlpha(1f); ((android.widget.TextView)f(a,"status")).setText(""); } else { set(a,"cameraReady",true); call(a,"showStatus"); } }
 static String code(Card c){ return ""+c.getRank()+c.getSuit().getCode(); }
 static void deal(LiveActivity a,List<Card> cs) throws Exception { for(Card c:cs) call(a,"onEvent",new Decoder.Logged(code(c))); }
 static Library lib(){ return new Library(new File(Context.ROOT,"files/library")); }
 static void check(boolean b,String s){ System.out.println((b?"ok   ":"FAIL ")+s); }
 public static void main(String[] z) { try { go(z); } catch(Throwable t){ t.printStackTrace(); System.exit(1);} }
 static void go(String[] z) throws Exception {
  List<Card> deck=new ArrayList<>(Card.Companion.getDECK()); Collections.shuffle(deck,new Random(5));
  MainActivity m=open(MainActivity.class,null); shot(m,"home-empty");
  // file -> library
  String sample=new String(Files.readAllBytes(Paths.get("/home/claude/out/CardScan/samples/sample-boards.pbn"))); Files.write(Paths.get("/tmp/rel/bench/Tuesday club 5 Jan.pbn"),big().getBytes());
  Files.write(Paths.get("/tmp/rel/bench/sample-boards.pbn"),sample.getBytes());
  call(m,"open",new android.net.Uri("/tmp/rel/bench/sample-boards.pbn")); Thread.sleep(700); call(m,"open",new android.net.Uri("/tmp/rel/bench/Tuesday club 5 Jan.pbn")); Thread.sleep(700); call(m,"open",new android.net.Uri("/tmp/rel/bench/sample-boards.pbn")); Thread.sleep(700);
  check(lib().list().size()==2,"two sets after opening three files, one of them twice"); check(Context.STARTED.size()==3,"each opened file goes to its boards");
  Intent toSet=Context.STARTED.get(1); String big=toSet.getStringExtra("set"); BoardSet s=lib().load(big); for(int i=0;i<4;i++) s.getBoards().get(i).setDealt(true); lib().save(s);
  BoardsActivity b=open(BoardsActivity.class,toSet); shot(b,"boards");
  // deal the next board
  Intent live=click(b,"Deal Board 5"); LiveActivity d=open(LiveActivity.class,live); ready(d); shot(d,"deal-setup"); call(d,"startRun"); call(d,"ready"); shot(d,"deal-first");
  deal(d,deck.subList(0,14)); shot(d,"dealing"); hold(d,"Hold to stop"); shot(d,"deal-stopped"); click(d,"Keep dealing"); call(d,"ready"); hold(d,"Hold to undo"); deal(d,deck.subList(13,14));
  // every arrow matches the file
  s=lib().load(big); Board b5=s.getBoards().get(4); boolean right=true; for(int i=14;i<52;i++){ deal(d,deck.subList(i,i+1)); String said=((android.widget.TextView)f(d,"cardView")).getText().toString(); right&=said.equals(b5.getPlan().get(deck.get(i)).getWord()); } check(right,"each card is sent to the seat in the file");
  android.os.Handler.drain(); shot(d,"deal-done"); check(lib().load(big).getBoards().get(4).getDealt(),"Board 5 is marked as dealt"); check(find(d.content,"Deal Board 6")!=null,"next board is offered");
  Intent hands=click(d,"Show the hands"); HandsActivity h=open(HandsActivity.class,hands); shot(h,"hands");
  // swap two cards and swap back
  click(h,"Swap two cards"); pick(0); pick(0); pick(0); pick(0); Board after=lib().load(big).getBoards().get(4); int diff=0; for(Card c:deck) if(after.getPlan().get(c)!=b5.getPlan().get(c)) diff++; check(diff==2,"swapping changes exactly two cards"); 
  // table -> file: shuffled pack
  Intent rec=click(m,"Deal a pack"); LiveActivity r=open(LiveActivity.class,rec); ready(r); shot(r,"record-setup"); call(r,"startRun"); call(r,"ready"); deal(r,deck); android.os.Handler.drain(); shot(r,"record-done");
  BoardSet mine=lib().list().get(0); check(mine.getName().startsWith("My boards,")&&mine.getBoards().size()==1,"the dealt pack is saved in "+mine.getName()); boolean turn=true; Seat[] ss={Seat.W,Seat.N,Seat.E,Seat.S}; for(int i=0;i<52;i++) turn&=mine.getBoards().get(0).getPlan().get(deck.get(i))==ss[i%4]; check(turn,"cards dealt round the table land in the right seats");
  // fans
  Intent fan=click(m,"Scan hands"); FanActivity fa=open(FanActivity.class,fan); ready(fa); shot(fa,"fan-setup"); call(fa,"begin");
  List<Set<Card>> four=new ArrayList<>(); for(int i=0;i<4;i++) four.add(new LinkedHashSet<>(deck.subList(i*13,i*13+13)));
  for(int k=0;k<4;k++){ Object col=null; for(Method q:FanActivity.class.getDeclaredMethods()) if(q.getName().startsWith("getCollectorForTest")){ q.setAccessible(true); col=q.invoke(fa);} List<kotlin.Pair<Float,Float>> dots=new ArrayList<>(); for(int i=0;i<13;i++) dots.add(new kotlin.Pair<>((float)(.5+.36*Math.sin((i-6)*.13)),(float)(.62-.32*Math.cos((i-6)*.13))));
    Map<Card,Float> seen=new HashMap<>(); int j=0; for(Card c:four.get(k)) if(j++<11) seen.put(c,.95f); for(int t=0;t<4;t++) call(fa,"onFrame",col,(long)t*200,seen,dots.subList(0,11)); if(k==1) shot(fa,"fan-reading"); for(Card c:four.get(k)) seen.put(c,.95f); for(int t=4;t<16&&((Boolean)f(fa,"active"));t++) call(fa,"onFrame",col,(long)t*200,seen,dots); }
  shot(fa,"fan-done"); mine=lib().list().get(0); check(mine.getBoards().size()==2,"the fanned hands became Board 2 of the same set"); boolean fr=true; for(int k=0;k<4;k++) for(Card c:four.get(k)) fr&=mine.getBoards().get(1).getPlan().get(c)==Seat.values()[k]; check(fr,"each fanned hand is in its seat");
  // save, then open again
  BoardsActivity mb=open(BoardsActivity.class,click(fa,"Save or share")); shot(mb,"my-boards"); File out=new File("/tmp/rel/bench/saved.pbn"); call(mb,"writeTo",new android.net.Uri(out.getPath())); BoardFile.Result back=BoardFile.INSTANCE.parse(new String(Files.readAllBytes(out.toPath()))); boolean same=back.getBoards().size()==2; for(int i=0;i<2&&same;i++) same=back.getBoards().get(i).getPlan().equals(mine.getBoards().get(i).getPlan()); check(same,"the saved file reads back with the same hands");
  // unfinished pack finished by hand
  LiveActivity u=open(LiveActivity.class,LiveActivity.Companion.record(m,mine.getId())); ready(u); call(u,"startRun"); call(u,"ready"); List<Card> miss=new ArrayList<>(deck); miss.remove(20); miss.remove(30); deal(u,miss); hold(u,"Hold to stop"); shot(u,"record-stopped"); Intent fix=click(u,"Enter the rest"); HandsActivity hx=open(HandsActivity.class,fix); shot(hx,"fix");
  for(int q=0;q<2;q++){ click(hx,"Add a card"); String lab=AlertDialog.LAST.items[0].toString(); int at=-1; for(int i=0;i<52;i++) if(deck.get(i).getLabel().equals(lab)) at=i; int place=at; if(q==0&&at==20) {} pick(0); int idx=0; HandLog lg=(HandLog)f(hx,"draft"); for(Card c:lg.getCards()) if(deck.indexOf(c)<at) idx++; pick(idx); } click(hx,"Save as a board"); mine=lib().load(mine.getId()); boolean fx=mine.getBoards().size()==3; for(int i=0;i<52&&fx;i++) fx=mine.getBoards().get(2).getPlan().get(deck.get(i))==ss[i%4]; check(fx,"a pack with two missed cards can be completed by hand and saved");
  LiveActivity p=open(LiveActivity.class,LiveActivity.Companion.practice(m)); ready(p); call(p,"startRun"); call(p,"ready"); deal(p,deck.subList(0,9)); shot(p,"practice");
  SettingsActivity st=open(SettingsActivity.class,null); shot(st,"settings"); m=open(MainActivity.class,null); shot(m,"home");
  for(int i=0;i<shots.size();i++) javax.imageio.ImageIO.write(shots.get(i),"png",new File("/tmp/rel/bench/shots/"+names.get(i)+".png"));
  sheet("a","home-empty","home","boards","deal-setup","dealing"); sheet("b","deal-stopped","deal-done","hands","record-setup","record-done"); sheet("c","fan-setup","fan-reading","fan-done","my-boards","fix"); sheet("d","settings","practice","record-stopped","deal-first"); System.exit(0);
 }
 static void sheet(String n,String... k) throws Exception { BufferedImage o=new BufferedImage(k.length*400,900,1); Graphics2D g=o.createGraphics(); g.setColor(new Color(120,120,120)); g.fillRect(0,0,9999,9999); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC); int x=0; for(String s:k){ BufferedImage b=shots.get(names.indexOf(s)); Image t=b.getScaledInstance(390,875,Image.SCALE_AREA_AVERAGING); g.drawImage(t,x+5,12,null); x+=400; } javax.imageio.ImageIO.write(o,"png",new File("/tmp/rel/bench/sheet-"+n+".png")); }
 static String big(){ StringBuilder b=new StringBuilder(); Random r=new Random(3); for(int i=1;i<=24;i++){ List<Card> d=new ArrayList<>(Card.Companion.getDECK()); Collections.shuffle(d,r); Map<Card,Seat> p=new HashMap<>(); for(int k=0;k<52;k++) p.put(d.get(k),Seat.values()[k%4]); Board x=new Board(""+i,Seat.N,"None",p,false); b.append("[Board \""+i+"\"]\n[Deal \"N:"); for(Seat s:Seat.values()){ b.append(String.join(".",x.hand(s).values())); if(s!=Seat.W) b.append(" "); } b.append("\"]\n\n"); } return b.toString(); }
}
