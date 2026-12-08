package mw.malawihub.keyboard;
import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.LinearLayout;

public class SmartKeyboardService extends InputMethodService {
 private LinearLayout root;
 private String layout="ABC";
 private boolean shift=false;
 @Override public View onCreateInputView(){
  root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(5,5,5,5); root.setBackgroundColor(Color.rgb(25,25,29)); build(); return root;
 }
 private void build(){
  root.removeAllViews();
  LinearLayout t=row();
  key(t,"ABC",1,()->change("ABC"),layout.equals("ABC")); key(t,"MATH",1,()->change("MATH"),layout.equals("MATH")); key(t,"CHEM",1,()->change("CHEM"),layout.equals("CHEM")); key(t,"COMPUTER",1.4f,()->change("COMPUTER"),layout.equals("COMPUTER")); add(t,40);
  if(layout.equals("MATH")) math(); else if(layout.equals("CHEM")) chem(); else if(layout.equals("COMPUTER")) computer(); else abc();
 }
 private void change(String s){layout=s;shift=false;build();}
 private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);return r;}
 private void add(LinearLayout r,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h);p.topMargin=2;root.addView(r,p);}
 private void key(LinearLayout r,String s,float w,Runnable a,boolean active){
  Button b=new Button(this);b.setText(s);b.setTextSize(s.length()>3?9:14);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(1,0,1,0);b.setTextColor(active?Color.WHITE:Color.rgb(35,35,40));
  GradientDrawable d=new GradientDrawable();d.setColor(active?Color.rgb(170,20,30):Color.rgb(245,245,248));d.setCornerRadius(8);b.setBackground(d);b.setOnClickListener(v->a.run());
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,w);p.setMargins(2,2,2,2);r.addView(b,p);
 }
 private void abc(){
  letters("qwertyuiop");letters("asdfghjkl");
  LinearLayout r=row();key(r,"⇧",1.3f,()->{shift=!shift;build();},false);
  for(char c:"zxcvbnm".toCharArray()){String s=""+(shift?Character.toUpperCase(c):c);key(r,s,1,()->{put(s);if(shift){shift=false;build();}},false);}
  key(r,"⌫",1.3f,this::del,false);add(r,47);
  r=row();key(r,"?123",1.2f,()->change("MATH"),false);key(r,",",.8f,()->put(","),false);key(r,"space",4,()->put(" "),false);key(r,".",.8f,()->put("."),false);key(r,"↵",1.2f,this::enter,false);add(r,48);
 }
 private void letters(String s){LinearLayout r=row();for(char c:s.toCharArray()){String v=""+(shift?Character.toUpperCase(c):c);key(r,v,1,()->{put(v);if(shift){shift=false;build();}},false);}add(r,47);}
 private void math(){symbols("π √ ∛ ∞ ≠ ≈ ≤ ≥ ± ×");symbols("÷ − + = ^ % ∑ ∫ ∂ ∆");symbols("α β γ θ λ μ σ ω ° !");symbols("( ) [ ] { } | → ← ⌫");LinearLayout r=row();key(r,"ABC",1.2f,()->change("ABC"),false);key(r,"space",3.5f,()->put(" "),false);key(r,"↵",1.2f,this::enter,false);add(r,48);}
 private void symbols(String line){LinearLayout r=row();for(String s:line.split(" ")){key(r,s,1,()->{if(layout.equals("COMPUTER"))computerKey(s);else if(s.equals("⌫"))del();else put(s);},false);}add(r,46);}
 private void chem(){
  symbols("H₂ O₂ N₂ H₂O CO₂ HCl NaCl NH₃ CH₄");
  symbols("Na⁺ K⁺ Ca²⁺ Mg²⁺ Cl⁻ OH⁻ H⁺ NH₄⁺ SO₄²⁻");
  symbols("NO₃⁻ CO₃²⁻ HCO₃⁻ PO₄³⁻ Fe²⁺ Fe³⁺ Cu²⁺ Zn²⁺");
  symbols("→ ⇌ ⇄ ⇒ ⇐ ↑ ↓ Δ hv");
  symbols("₀ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉");
  symbols("⁰ ¹ ² ³ ⁴ ⁺ ⁻ ± °C");
  symbols("α β γ λ μ π ∑ ∆ ∞");
  LinearLayout r=row();key(r,"ABC",1,()->change("ABC"),false);key(r,"MATH",1,()->change("MATH"),false);key(r,"space",2.5f,()->put(" "),false);key(r,"⌫",1,()->del(),false);key(r,"↵",1,()->enter(),false);add(r,46);
 }
 private void computer(){
  symbols("Esc F1 F2 F3 F4 F5 F6 F7 F8 F9 F10 F11 F12");
  symbols("` 1 2 3 4 5 6 7 8 9 0 - = ⌫");
  symbols("Tab q w e r t y u i o p [ ] Backslash");
  symbols("Caps a s d f g h j k l ; ' ↵");
  symbols("Shift z x c v b n m , . / ↑");
  LinearLayout r=row();key(r,"Ctrl",1,()->{},false);key(r,"Alt",1,()->{},false);key(r,"Win",1,()->{},false);key(r,"space",3,()->put(" "),false);key(r,"←",1,()->move(-1),false);key(r,"↓",1,()->move(1),false);key(r,"→",1,()->move(1),false);add(r,46);
 }
 private void computerKey(String s){
  if(s.equals("⌫")){del();return;}
  if(s.equals("↵")){enter();return;}
  if(s.equals("Tab")){put(String.valueOf((char)9));return;}
  if(s.equals("Backslash")){put(String.valueOf((char)92));return;}
  if(s.length()==1){put(shift?s.toUpperCase():s);return;}
  // Function and modifier keys are presented as computer controls; they do not type their labels.
 }
 private void put(String s){InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.commitText(s,1);}
 private void del(){InputConnection ic=getCurrentInputConnection();if(ic==null)return;CharSequence s=ic.getSelectedText(0);if(s!=null&&s.length()>0)ic.commitText("",1);else ic.deleteSurroundingText(1,0);}
 private void move(int d){InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.sendKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,d<0?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT));}
 private void enter(){InputConnection ic=getCurrentInputConnection();if(ic==null)return;EditorInfo e=getCurrentInputEditorInfo();int a=e==null?EditorInfo.IME_ACTION_NONE:e.imeOptions&EditorInfo.IME_MASK_ACTION;if(a!=EditorInfo.IME_ACTION_NONE&&a!=EditorInfo.IME_ACTION_UNSPECIFIED)ic.performEditorAction(a);else ic.commitText("\n",1);shift=false;build();}
 @Override public void onStartInput(EditorInfo a,boolean restarting){super.onStartInput(a,restarting);shift=false;}
}