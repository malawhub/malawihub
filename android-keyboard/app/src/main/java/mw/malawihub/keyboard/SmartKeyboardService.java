package mw.malawihub.keyboard;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

public class SmartKeyboardService extends InputMethodService {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private android.content.SharedPreferences prefs;
 private LinearLayout root;
 private String mode="ABC", size="Medium", theme="Red";
 private boolean computer=false, shift=false, caps=false, settingsPage=false, ctrl=false, alt=false, win=false;
 private Runnable repeatTask;
 private int bg,keyColor,textColor,accent;
 private float scale=1f;

 @Override public View onCreateInputView(){
  prefs=getSharedPreferences("keyboard_prefs",MODE_PRIVATE);
  size=prefs.getString("size","Medium"); theme=prefs.getString("theme","Red");
  root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
  applyTheme(); build(); return root;
 }
 private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density*scale+.5f);}
 private void applyTheme(){
  scale=size.equals("Small")?.82f:size.equals("Large")?1.14f:1f;
  if(theme.equals("Dark")){bg=Color.rgb(25,27,31);keyColor=Color.rgb(57,61,68);textColor=Color.WHITE;accent=Color.rgb(111,190,183);}
  else if(theme.equals("Blue")){bg=Color.rgb(226,238,247);keyColor=Color.WHITE;textColor=Color.rgb(20,35,48);accent=Color.rgb(105,166,207);}
  else if(theme.equals("Red")){bg=Color.rgb(248,237,238);keyColor=Color.WHITE;textColor=Color.rgb(35,25,27);accent=Color.rgb(181,31,42);}
  else {bg=Color.rgb(235,240,239);keyColor=Color.WHITE;textColor=Color.rgb(20,25,24);accent=Color.rgb(190,226,222);}
  if(root!=null)root.setBackgroundColor(bg);
 }
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);return r;}
 private void addRow(LinearLayout r,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(h));p.topMargin=dp(2);root.addView(r,p);}
 private void feedback(View v){
  if(prefs.getBoolean("vibration",true))v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
  if(prefs.getBoolean("sound",false))try{android.media.AudioManager a=(android.media.AudioManager)getSystemService(AUDIO_SERVICE);if(a!=null)a.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK);}catch(Exception ignored){}
 }
 private void key(LinearLayout row,String label,float weight,int height,Runnable action,boolean active){
  Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(textColor);
  b.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);b.setTextSize(label.length()>5?10:19);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setPadding(dp(1),0,dp(1),0);b.setGravity(Gravity.CENTER);
  b.setBackground(shape(active?accent:keyColor,12));
  final boolean[] repeated={false}; final boolean[] held={false};
  final boolean repeatable=label.equals("⌫")||(label.length()==1&&Character.isLetterOrDigit(label.charAt(0)));
  final Runnable[] task={null};
  task[0]=()->{if(held[0]){action.run();repeated[0]=true;handler.postDelayed(task[0],75);}};
  b.setOnTouchListener((v,e)->{
   if(e.getAction()==MotionEvent.ACTION_DOWN){held[0]=repeatable;repeated[0]=false;if(repeatable)handler.postDelayed(task[0],430);}
   else if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){held[0]=false;handler.removeCallbacks(task[0]);}
   return false;
  });
  b.setOnClickListener(v->{if(repeated[0]){repeated[0]=false;return;}feedback(v);action.run();});
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),weight);p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,p);
 }
 private void build(){
  if(root==null)return;root.removeAllViews();root.setBackgroundColor(bg);
  if(settingsPage){buildSettings();return;}
  if(computer){buildComputer();return;}
  toolbar();
  if(mode.equals("Math"))buildMath();else if(mode.equals("Chem"))buildChem();else if(mode.equals("123"))buildNumbers();else buildAbc();
 }
 private void toolbar(){
  LinearLayout r=row();
  key(r,"▦",1,42,()->{computer=true;build();},false);
  key(r,"📋",1,42,this::paste,false);
  key(r,"🌐",1,42,()->{mode=mode.equals("ABC")?"Math":"ABC";build();},false);
  key(r,"⚙",1,42,()->{settingsPage=true;build();},false);
  key(r,"🎙",1,42,()->{},false);
  addRow(r,44);
 }
 private void buildAbc(){
  keys(new String[]{"1","2","3","4","5","6","7","8","9","0"},54);
  letters("qwertyuiop",66);letters("asdfghjkl",66);
  LinearLayout r=row();key(r,"⇧",1.35f,66,()->{shift=!shift;build();},shift||caps);
  for(String s:new String[]{"z","x","c","v","b","n","m"})key(r,(shift||caps)?s.toUpperCase():s,1,66,()->{type((shift||caps)?s.toUpperCase():s);if(shift&&!caps){shift=false;build();}},false);
  key(r,"⌫",1.35f,66,this::delete,false);addRow(r,68);
  LinearLayout b=row();
  key(b,"?123",1.25f,68,()->{mode="123";build();},false);
  key(b,",",.8f,68,()->type(","),false);
  key(b,"☺",.9f,68,()->type("😊"),false);
  key(b,"English",4.2f,68,()->type(" "),false);
  key(b,".",.8f,68,()->type("."),false);
  key(b,"↵",1.25f,68,this::enter,false);addRow(b,70);
  LinearLayout modes=row();
  key(modes,"Math",1,42,()->{mode="Math";build();},false);
  key(modes,"Chem",1,42,()->{mode="Chem";build();},false);
  key(modes,"Computer",1.4f,42,()->{computer=true;build();},false);
  addRow(modes,44);
 }
 private void letters(String s,int h){LinearLayout r=row();for(char c:s.toCharArray()){String v=""+c;key(r,(shift||caps)?v.toUpperCase():v,1,h,()->{type((shift||caps)?v.toUpperCase():v);if(shift&&!caps){shift=false;build();}},false);}addRow(r,h+2);}
 private void keys(String[] values,int h){LinearLayout r=row();for(String s:values)key(r,s,1,h,()->{if(s.equals("⌫"))delete();else type(s);},false);addRow(r,h+2);}
 private void buildNumbers(){
  keys(new String[]{"1","2","3","4","5","6","7","8","9","0"},62);
  keys(new String[]{"@","#","$","%","&","-","+","(",")","/"},62);
  keys(new String[]{"*","\"","' ",":",";","!","?","⌫"},62);
  LinearLayout r=row();key(r,"ABC",1,52,()->{mode="ABC";build();},false);key(r,"Math",1,52,()->{mode="Math";build();},false);key(r,"Chem",1,52,()->{mode="Chem";build();},false);addRow(r,54);
 }
 private void buildMath(){
  keys(new String[]{"π","√","∛","∞","≠","≈","≤","≥","±","×"},54);
  keys(new String[]{"÷","−","+","=","^","%","∑","∫","∂","∆"},54);
  keys(new String[]{"α","β","γ","θ","λ","μ","σ","ω","°","⌫"},54);
  keys(new String[]{"⁰","¹","²","³","⁴","⁵","⁶","⁷","⁸","⁹"},54);
  modeFooter();
 }
 private void buildChem(){
  keys(new String[]{"H₂","O₂","N₂","H₂O","CO₂","HCl","NaCl","NH₃"},54);
  keys(new String[]{"Na⁺","K⁺","Ca²⁺","Mg²⁺","Cl⁻","OH⁻","H⁺","NH₄⁺"},54);
  keys(new String[]{"NO₃⁻","CO₃²⁻","HCO₃⁻","PO₄³⁻","Fe²⁺","Fe³⁺","Cu²⁺","Zn²⁺"},54);
  keys(new String[]{"→","⇌","⇄","⇒","⇐","↑","↓","Δ","hv","⌫"},54);
  keys(new String[]{"₀","₁","₂","₃","₄","₅","₆","₇","₈","₉"},54);modeFooter();
 }
 private void modeFooter(){LinearLayout r=row();key(r,"ABC",1,48,()->{mode="ABC";build();},false);key(r,"Math",1,48,()->{mode="Math";build();},mode.equals("Math"));key(r,"Chem",1,48,()->{mode="Chem";build();},mode.equals("Chem"));key(r,"↵",1,48,this::enter,false);addRow(r,50);}
 private void buildComputer(){
  LinearLayout t=row();key(t,"ABC / Mobile",1.5f,42,()->{computer=false;mode="ABC";build();},false);key(t,"Math",1,42,()->{computer=false;mode="Math";build();},false);key(t,"Chem",1,42,()->{computer=false;mode="Chem";build();},false);key(t,"⚙",.7f,42,()->{settingsPage=true;build();},false);addRow(t,44);
  comp(new String[]{"Esc","F1","F2","F3","F4","F5","F6","F7","F8","F9","F10","F11","F12"},44);
  comp(new String[]{"~","1","2","3","4","5","6","7","8","9","0","-","=","⌫"},48);
  comp(new String[]{"Tab","q","w","e","r","t","y","u","i","o","p","[","]"},50);
  comp(new String[]{"Caps","a","s","d","f","g","h","j","k","l",";","'","↵"},50);
  comp(new String[]{"⇧","z","x","c","v","b","n","m",",",".","/","↑"},50);
  LinearLayout b=row();key(b,"Ctrl",1,52,()->{ctrl=!ctrl;build();},ctrl);key(b,"Alt",1,52,()->{alt=!alt;build();},alt);key(b,"Win",1,52,()->{win=!win;build();},win);key(b,"space",3,52,()->type(" "),false);key(b,"←",1,52,()->send(KeyEvent.KEYCODE_DPAD_LEFT),false);key(b,"↓",1,52,()->send(KeyEvent.KEYCODE_DPAD_DOWN),false);key(b,"→",1,52,()->send(KeyEvent.KEYCODE_DPAD_RIGHT),false);addRow(b,54);
 }
 private void comp(String[] a,int h){LinearLayout r=row();for(String s:a)key(r,s,s.length()>1?1.25f:1,h,()->computerKey(s),false);addRow(r,h+2);}
 private void computerKey(String s){
  if(s.equals("Ctrl")){ctrl=!ctrl;build();return;}if(s.equals("Alt")){alt=!alt;build();return;}if(s.equals("Win")){win=!win;build();return;}
  if(s.equals("⌫")){if(ctrl||alt||win)sendModified(KeyEvent.KEYCODE_DEL);else delete();return;}if(s.equals("↵")){enter();return;}
  if(s.equals("⇧")){shift=!shift;build();return;}if(s.equals("Caps")){caps=!caps;build();return;}
  if(s.equals("Tab")){sendModified(KeyEvent.KEYCODE_TAB);return;}if(s.equals("Esc")){sendModified(KeyEvent.KEYCODE_ESCAPE);return;}
  if(s.startsWith("F")&&s.length()<=3){try{sendModified(KeyEvent.KEYCODE_F1+Integer.parseInt(s.substring(1))-1);}catch(Exception ignored){}return;}
  if(s.equals("↑")){sendModified(KeyEvent.KEYCODE_DPAD_UP);return;}
  if(s.equals("↓")){sendModified(KeyEvent.KEYCODE_DPAD_DOWN);return;}
  if(s.equals("←")){sendModified(KeyEvent.KEYCODE_DPAD_LEFT);return;}
  if(s.equals("→")){sendModified(KeyEvent.KEYCODE_DPAD_RIGHT);return;}
  if(s.length()==1){
   if(ctrl||alt||win){int code=letterKeyCode(s);if(code!=0)sendModified(code);else type((shift||caps)?s.toUpperCase():s);}
   else type((shift||caps)?s.toUpperCase():s);
  }
 }
 private void buildSettings(){
  LinearLayout heading=row();key(heading,"← Back",1,48,()->{settingsPage=false;build();},false);key(heading,"Keyboard settings",3,48,()->{},false);addRow(heading,50);
  LinearLayout sizes=row();key(sizes,"Small",1,54,()->setSize("Small"),size.equals("Small"));key(sizes,"Medium",1,54,()->setSize("Medium"),size.equals("Medium"));key(sizes,"Large",1,54,()->setSize("Large"),size.equals("Large"));addRow(sizes,56);
  LinearLayout feedback=row();key(feedback,"Vibration: "+(prefs.getBoolean("vibration",true)?"ON":"OFF"),1.8f,58,()->toggle("vibration"),prefs.getBoolean("vibration",true));key(feedback,"Sound: "+(prefs.getBoolean("sound",false)?"ON":"OFF"),1.8f,58,()->toggle("sound"),prefs.getBoolean("sound",false));addRow(feedback,60);
  LinearLayout themes=row();for(String t:new String[]{"Red","Light","Dark","Blue"})key(themes,t,1,58,()->{theme=t;prefs.edit().putString("theme",t).apply();applyTheme();build();},theme.equals(t));addRow(themes,60);
  TextView note=new TextView(this);note.setText("Hold a key to repeat its action. Hold Backspace to delete continuously.");note.setTextColor(textColor);note.setTextSize(14);note.setPadding(dp(12),dp(16),dp(12),dp(12));root.addView(note);
 }
 private void setSize(String s){size=s;prefs.edit().putString("size",s).apply();applyTheme();build();}
 private void toggle(String s){boolean v=prefs.getBoolean(s,!s.equals("sound"));prefs.edit().putBoolean(s,!v).apply();build();}
 private void type(String s){InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.commitText(s,1);}
 private void delete(){InputConnection ic=getCurrentInputConnection();if(ic==null)return;CharSequence s=ic.getSelectedText(0);if(s!=null&&s.length()>0)ic.commitText("",1);else ic.deleteSurroundingText(1,0);}
 private void send(int code){InputConnection ic=getCurrentInputConnection();if(ic!=null){ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));}}
 private int letterKeyCode(String value){
  if(value.length()!=1)return 0;char c=Character.toUpperCase(value.charAt(0));
  if(c>='A'&&c<='Z')return KeyEvent.KEYCODE_A+(c-'A');
  if(c>='0'&&c<='9')return KeyEvent.KEYCODE_0+(c-'0');
  return 0;
 }
 private void sendModified(int code){
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;
  int meta=(shift?KeyEvent.META_SHIFT_ON:0)|(caps?KeyEvent.META_CAPS_LOCK_ON:0)|(ctrl?KeyEvent.META_CTRL_ON:0)|(alt?KeyEvent.META_ALT_ON:0)|(win?KeyEvent.META_META_ON:0);
  long eventTime=android.os.SystemClock.uptimeMillis();
  KeyEvent down=new KeyEvent(eventTime,eventTime,KeyEvent.ACTION_DOWN,code,0,meta);
  KeyEvent up=new KeyEvent(eventTime,eventTime,KeyEvent.ACTION_UP,code,0,meta);
  ic.sendKeyEvent(down);ic.sendKeyEvent(up);
  ctrl=false;alt=false;win=false;shift=false;build();
 }
 private void enter(){InputConnection ic=getCurrentInputConnection();if(ic==null)return;EditorInfo e=getCurrentInputEditorInfo();int a=e==null?EditorInfo.IME_ACTION_NONE:e.imeOptions&EditorInfo.IME_MASK_ACTION;if(a!=EditorInfo.IME_ACTION_NONE&&a!=EditorInfo.IME_ACTION_UNSPECIFIED)ic.performEditorAction(a);else ic.commitText("\n",1);}
 private void paste(){try{android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(c!=null&&c.hasPrimaryClip()){ClipData d=c.getPrimaryClip();if(d!=null&&d.getItemCount()>0){CharSequence s=d.getItemAt(0).coerceToText(this);if(s!=null)type(s.toString());}}}catch(Exception ignored){}}
 @Override public void onStartInput(EditorInfo info,boolean restarting){super.onStartInput(info,restarting);shift=false;caps=false;}
}
