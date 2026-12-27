package ua.loop.gp;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.hardware.usb.*;
import android.net.Uri;


import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static java.nio.charset.StandardCharsets.*;
public class Main extends Activity {
 static{System.loadLibrary("gp");}
 static native int control(int k,int v);
 static native String stream(int fd,int ch,int mask,int n,boolean useMidi);
 static native void resetMidi();
 static native int getMidi(byte[] packet);
 static native String test(byte[] data);
 static native String model(byte[] json);
 static final String PERM="ua.loop.gp.USB";
 static final int green=0xff46d667,ink=0xff090a0c,gray=0xff9ca6b2,field=0xff191e24,cyan=0xff2eb8ef,amber=0xfff1d04b,red=0xffff554c,white=0xfff3f5ff,teal=0xff46ddcf,edge=0xff303840;
 UsbManager usb; UsbDevice device;
 LinearLayout page,live,setup;
 TextView status,active,stats,midist,labelG,labelM,usbLight,midiLight,hint,total,number;
 Button start,listen,liveTab,setupTab,save;
 Button[] pads=new Button[20];
 SeekBar gain,master;Spinner channel,buffer,files;
 CheckBox midi;CheckBox[] outs=new CheckBox[4];
 ProgressBar[] meters=new ProgressBar[6];
 Handler main=new Handler(Looper.getMainLooper());
 volatile boolean running,closing,playing;
 volatile int gv=50,mv=0;volatile String current="";
 volatile List<Entry> library=Collections.emptyList();
 final AtomicBoolean loading=new AtomicBoolean();
 Typeface lcd;
 ScrollView scroll;
 int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
 GradientDrawable box(int color,int stroke){GradientDrawable b=new GradientDrawable();b.setColor(color);if(stroke!=0)b.setStroke(dp(1),stroke);return b;}
 LinearLayout panel(){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.VERTICAL);r.setPadding(dp(9),dp(5),dp(9),dp(16));return r;}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);page.addView(r,-1,-2);return r;}
 <T extends View>T put(LinearLayout r,T v,int h){
 boolean col=r.getOrientation()==LinearLayout.VERTICAL;
 LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(col?-1:0,h<0?h:dp(h),col?0:1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));r.addView(v,lp);return v;}
 int cell(int size){return Math.max(1,Math.round(dp(size)/10f));}
 void pixel(TextView t,int size){
 t.setTypeface(lcd);t.setLetterSpacing(0f);t.setTextScaleX(1f);
 t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,cell(size)*10);
 t.getPaint().setAntiAlias(false);t.getPaint().setSubpixelText(false);t.getPaint().setHinting(Paint.HINTING_OFF);
 }
 void styleDialog(View v){
 if(v instanceof TextView){TextView t=(TextView)v;pixel(t,16);t.setLineSpacing(dp(2),1);}
 if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)styleDialog(group.getChildAt(i));}
 }
 class DialogBuilder extends AlertDialog.Builder{
 DialogBuilder(){super(Main.this);}
 @Override public AlertDialog show(){AlertDialog a=super.show();View root=a.getWindow().getDecorView();root.post(()->styleDialog(root));return a;}
 }
 void face(TextView t,int size,int color){
 pixel(t,size);t.setTextColor(color);
 t.setIncludeFontPadding(false);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
 t.setPadding(dp(4),dp(2),dp(4),dp(2));
 }
 TextView text(LinearLayout r,String s,int size,int color){TextView t=new TextView(this);face(t,size,color);t.setText(s);return put(r,t,-2);}
 TextView info(String s){TextView t=text(page,s,16,gray);t.setSingleLine(false);t.setMaxLines(9);pixel(t,15);t.setLineSpacing(dp(2),1);return t;}
 void style(Button b,int color,boolean selected){
 b.setTextColor(selected?ink:color);
 android.graphics.drawable.StateListDrawable bg=new android.graphics.drawable.StateListDrawable();
 bg.addState(new int[]{android.R.attr.state_pressed},box(0xff426177,white));
 bg.addState(new int[]{},box(selected?color:field,selected?white:color));
 b.setBackground(bg);
 }
 Button btn(LinearLayout r,String s,int color,View.OnClickListener fn){
 Button b=new Button(this);b.setStateListAnimator(null);b.setAllCaps(false);face(b,19,color);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setText(s);b.setGravity(Gravity.CENTER);style(b,color,false);b.setOnClickListener(fn);return put(r,b,46);}
 void choices(Spinner s,String... values){
 ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
 public View getView(int p,View old,ViewGroup parent){TextView t=new TextView(Main.this);face(t,19,white);t.setText(getItem(p));t.setGravity(Gravity.CENTER_VERTICAL);return t;}
 public View getDropDownView(int p,View old,ViewGroup parent){TextView t=(TextView)getView(p,old,parent);t.setMinHeight(dp(48));t.setPadding(dp(12),0,dp(8),0);t.setBackgroundColor(p==s.getSelectedItemPosition()?0xff263846:field);return t;}
 };s.setAdapter(a);}
 Spinner spin(LinearLayout r,String... items){Spinner s=new Spinner(this,Spinner.MODE_DROPDOWN);s.setBackground(box(field,edge));s.setPopupBackgroundDrawable(box(field,edge));s.setPadding(dp(5),0,dp(4),0);choices(s,items);return put(r,s,44);}
 SeekBar slider(boolean m){
 SeekBar bar=put(page,new SeekBar(this),34);bar.setMax(100);
 GradientDrawable thumb=box(m?amber:cyan,white);thumb.setSize(dp(14),dp(23));bar.setThumb(thumb);bar.setThumbOffset(dp(7));bar.setPadding(dp(12),0,dp(12),0);
 android.graphics.drawable.ClipDrawable fill=new android.graphics.drawable.ClipDrawable(box(m?amber:cyan,0),Gravity.LEFT,android.graphics.drawable.ClipDrawable.HORIZONTAL);
 android.graphics.drawable.LayerDrawable track=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{box(0xff30383e,0),fill});
 track.setId(0,android.R.id.background);track.setId(1,android.R.id.progress);track.setLayerHeight(0,dp(5));track.setLayerHeight(1,dp(5));track.setLayerGravity(0,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);track.setLayerGravity(1,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);bar.setProgressDrawable(track);
 bar.setContentDescription(m?"Master":"Gain");
 bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
 public void onStartTrackingTouch(SeekBar s){}
 public void onStopTrackingTouch(SeekBar s){}
 public void onProgressChanged(SeekBar s,int v,boolean user){if(m){mv=v;getPreferences(0).edit().putInt("master",v).apply();}else gv=v;control(m?1:0,v);(m?labelM:labelG).setText((m?"MASTER":"GAIN")+"   "+db(v,m)+"    "+v+"%");}});
 int initial=m?getPreferences(0).getInt("master",0):50;bar.setProgress(initial);control(m?1:0,initial);return bar;}
 void tab(boolean home){
 live.setVisibility(home?View.VISIBLE:View.GONE);setup.setVisibility(home?View.GONE:View.VISIBLE);
 style(liveTab,cyan,home);style(setupTab,cyan,!home);scroll.scrollTo(0,0);
 }
 void paintBank(){
 Entry item=selected;int k=item==null?-1:item.slot;
 number.setText(k>=0?code(k):item!=null?"NAM":"THRU");
 active.setText(item==null?(activeBytes==null?"Bypass":current):k>=0?item.preset.name:item.name);
 int used=0;
 for(int i=0;i<20;i++){
 Button b=pads[i];Bank.Preset p=slots[i];if(p!=null)used++;
 boolean on=k==i;int color=on?amber:p==null?(saving?teal:gray):green;
 b.setBackground(box(on?0xff393018:p==null?0xff101418:0xff162422,on?white:p==null?(saving?teal:edge):0xff306549));
 b.setTextColor(color);
 String title=p==null?(saving?"SAVE":"+"):p.name;
 String line=code(i)+"\n"+title;
 android.text.SpannableString span=new android.text.SpannableString(line);
 span.setSpan(new android.text.style.ForegroundColorSpan(on?white:p==null?gray:cyan),0,4,0);
 span.setSpan(new android.text.style.AbsoluteSizeSpan(cell(15)*10),0,4,0);
 b.setText(span);b.setContentDescription(code(i)+" "+(p==null?"Empty":title));
 }
 total.setText(String.format(Locale.US,"BANK  %02d/20",used));save.setText(saving?"CANCEL":"SAVE AMP");style(save,amber,saving);
 hint.setText(saving?"Select slot: Gain + Master":"Tap to load / Hold to edit");
 }
 void buildUI(){
 lcd=Typeface.createFromAsset(getAssets(),"lcd.ttf");
 LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(ink);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 setContentView(root);
 LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(dp(9),0,dp(9),0);head.setBackgroundColor(0xff11151a);root.addView(head,-1,dp(47));
 number=text(head,"THRU",23,amber);number.setLayoutParams(new LinearLayout.LayoutParams(24*cell(23)+dp(10),-2));
 active=text(head,"Bypass",23,white);active.setOnClickListener(v->message(active.getText().toString()));
 usbLight=text(head,"USB",15,gray);usbLight.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
 midiLight=text(head,"MIDI",15,gray);midiLight.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
 LinearLayout tabs=new LinearLayout(this);tabs.setPadding(dp(9),dp(4),dp(9),0);root.addView(tabs,-1,-2);
 liveTab=btn(tabs,"AMP BANK",cyan,v->tab(true));setupTab=btn(tabs,"USB FX LOOP",cyan,v->tab(false));
 scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);
 live=panel();setup=panel();body.addView(live,-1,-2);body.addView(setup,-1,-2);page=live;
 LinearLayout r=row();
 btn(r,"FILES",teal,v->choose());btn(r,"LOAD",green,v->{int k=files.getSelectedItemPosition();if(k>=0&&k<imports.size())loadAsync(imports.get(k));else choose();});
 btn(r,"BYPASS",red,v->loadAsync(null));
 files=spin(page,"Select .nam files");
 labelG=text(page,"GAIN   0.0 dB    50%",19,cyan);labelG.setBackgroundColor(field);gain=slider(false);
 labelM=text(page,"MASTER   -40.0 dB    0%",19,amber);labelM.setBackgroundColor(field);master=slider(true);
 r=row();total=text(r,"AMP BANK",18,white);save=btn(r,"SAVE AMP",amber,v->setSaving(!saving));
 for(int i=0;i<20;i++){
 if(i%4==0)r=row();final int index=i;
 Button pad=pads[i]=btn(r,"",gray,v->tap(index));pad.getLayoutParams().height=dp(52);pixel(pad,17);
 pad.setSingleLine(false);pad.setMaxLines(2);pad.setEllipsize(android.text.TextUtils.TruncateAt.END);pad.setPadding(dp(2),0,dp(2),0);
 pad.setOnLongClickListener(v->{menu(index);return true;});
 }
 hint=text(page,"",16,gray);paintBank();
 page=setup;
 text(page,"USB FX LOOP  /  48 kHz",20,teal).setBackgroundColor(field);
 r=row();text(r,"INPUT",16,amber);text(r,"BUFFER",16,amber);
 r=row();channel=spin(r,"IN 1  /  FX","IN 2  /  FX","IN 3  /  DI","IN 4  /  DI");buffer=spin(r,"1 ms","2 ms","3 ms");buffer.setSelection(1);
 text(page,"USB OUTPUTS",17,cyan);r=row();
 for(int j=0;j<4;j++){CheckBox c=outs[j]=put(r,new CheckBox(this),45);face(c,19,white);c.setText(""+(j+1));c.setChecked(j<2);c.setBackground(box(field,edge));c.setButtonTintList(android.content.res.ColorStateList.valueOf(green));}
 r=row();for(int j=0;j<6;j++)text(r,"IN"+(j+1),15,gray);
 r=row();for(int j=0;j<6;j++){ProgressBar p=meters[j]=put(r,new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal),14);p.setProgressTintList(android.content.res.ColorStateList.valueOf(green));}
 stats=info("1-2 FX    3-4 DI    5-6 Wet (meters only)");
 midi=put(page,new CheckBox(this),46);face(midi,18,green);midi.setText("Native USB MIDI");midi.setChecked(true);midi.setButtonTintList(android.content.res.ColorStateList.valueOf(green));
 midist=info("MIDI offline");
 btn(page,"COPY MIDI DIAGNOSTICS",teal,v->{
 ClipboardManager clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
 clipboard.setPrimaryClip(ClipData.newPlainText("GP-150","Loop 1.2 / Android "+Build.VERSION.SDK_INT+" / Native USB / "+midist.getText()+" / "+stats.getText()));
 Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();});
 info("Power cycle the pedal before connecting if MIDI is silent. Check the saved Master level before enabling output.");
 btn(page,"OFFLINE SELF-TEST",cyan,v->{
 if(running||!loading.compareAndSet(false,true)){message("Stop audio first");return;}
 status.setText("Testing NAM and routing...");
 new Thread(()->{
 String msg;
 try{String err=test(read(getAssets().open("test.nam")));msg=err==null?"NAM and 60 routes passed. USB was not tested.":err;}catch(Exception ex){msg=ex.toString();}
 final String result=msg;loading.set(false);main.post(()->message(result));}).start();});
 btn(page,"LICENSES",gray,v->{try{new DialogBuilder().setTitle("Loop Studio 1.2").setMessage(new String(read(getAssets().open("licenses.txt")),UTF_8)+"\n"+new String(read(getAssets().open("GPL-3.0.txt")),UTF_8)).setPositiveButton("OK",null).show();}catch(Exception ignored){}});
 status=text(root,"USB offline / 48 kHz / v1.2",16,gray);status.setPadding(dp(12),dp(3),dp(12),dp(3));status.setSingleLine(false);status.setMaxLines(2);status.setBackgroundColor(0xff11151a);
 LinearLayout fixed=new LinearLayout(this);fixed.setPadding(dp(9),dp(2),dp(9),dp(7));root.addView(fixed,-1,-2);
 start=btn(fixed,"CONNECT",teal,v->connect());
 listen=btn(fixed,"OUTPUT",green,v->{if(!running||closing||switching)return;playing=!playing;control(2,playing?1:0);listen.setText(playing?"MUTE":"OUTPUT");style(listen,green,playing);});
 listen.setEnabled(false);btn(fixed,"STOP",red,v->stopAudio());tab(true);
 }


 BroadcastReceiver events=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
 if(PERM.equals(i.getAction())){if(device!=null&&usb.hasPermission(device))open();else status.setText("USB permission denied");}
 else if(UsbManager.ACTION_USB_DEVICE_DETACHED.equals(i.getAction())){UsbDevice d=i.getParcelableExtra(UsbManager.EXTRA_DEVICE);if(d!=null&&d.equals(device))stopAudio();}
 }};
 public void onCreate(Bundle state){
 super.onCreate(state);usb=(UsbManager)getSystemService(USB_SERVICE);
 buildUI();
 IntentFilter f=new IntentFilter(PERM);f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
 if(Build.VERSION.SDK_INT>=33)registerReceiver(events,f,RECEIVER_NOT_EXPORTED);else registerReceiver(events,f);
 try{
 org.json.JSONArray saved=new org.json.JSONArray(getPreferences(0).getString("library","[]"));
 ArrayList<Entry> restored=new ArrayList<>();String[] names=new String[saved.length()];
 for(int j=0;j<names.length;j++){org.json.JSONArray rec=saved.getJSONArray(j);names[j]=rec.getString(0);restored.add(new Entry(names[j],Uri.parse(rec.getString(1))));}
 if(names.length>0){restored.sort((a,b)->a.name.compareToIgnoreCase(b.name));for(int j=0;j<names.length;j++)names[j]=restored.get(j).name;imports=restored;choices(files,names);}
 }catch(Exception ignored){}
 restoreBank();main.post(tick);
 }
 Runnable tick=new Runnable(){public void run(){
 usbLight.setTextColor(running&&!closing&&control(11,0)>0?green:gray);
 midiLight.setTextColor(running&&!closing&&SystemClock.elapsedRealtime()-lastReply<2200&&lastReply!=0?green:gray);
 listen.setAlpha(listen.isEnabled()?1f:.45f);
 if(running&&!closing){for(int j=0;j<6;j++){int peak=control(4+j,0);meters[j].setProgress((int)Math.max(0,100+33*Math.log10((peak+0.01)/32768)));}int pk=control(11,0);listen.setEnabled(pk>0);stats.setText("USB  /  "+pk+" packets    /    errors "+control(10,0));}
 main.postDelayed(this,140);
 }};
 void connect(){
 if(running)return;
 if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},10);return;}
 device=null;for(UsbDevice d:usb.getDeviceList().values())if(d.getVendorId()==0x84ef&&d.getProductId()==0x0186)device=d;
 if(device==null){status.setText("GP-150 not found. Check OTG and the USB data cable.");return;}
 if(usb.hasPermission(device))open();else usb.requestPermission(device,PendingIntent.getBroadcast(this,1,new Intent(PERM).setPackage(getPackageName()),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
 }
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==10&&g.length>0&&g[0]==0)connect();else status.setText("Allow audio recording for the USB input.");}
 UsbInterface iface(int id,int alt){for(int j=0;j<device.getInterfaceCount();j++){UsbInterface i=device.getInterface(j);if(i.getId()==id&&i.getAlternateSetting()==alt)return i;}return null;}
 void freeze(boolean b){for(CheckBox c:outs)c.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);midi.setEnabled(!b);start.setEnabled(!b);start.setText(b?"LINKED":"CONNECT");start.setAlpha(b?.55f:1f);listen.setEnabled(false);listen.setText("OUTPUT");style(listen,green,false);if(b)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void open(){
 if(running||isFinishing()||isDestroyed())return;
 int bits=0;for(int j=0;j<4;j++)if(outs[j].isChecked())bits|=1<<j;
 if(bits==0){status.setText("Select at least one output");return;}
 final int mask=bits,ch=channel.getSelectedItemPosition(),n=(1+buffer.getSelectedItemPosition())*8;
 final boolean useMidi=midi.isChecked();lastReply=0;final int session=++generation;
 control(3,0);closing=playing=false;running=true;freeze(true);status.setText("Opening USB...");
 new Thread(()->{
 String err=null;UsbDeviceConnection c=null;Thread mt=null;UsbInterface claimed=null;
 try{
 UsbInterface in=iface(1,1),out=iface(2,1),mi=iface(3,0);
 if(in==null||out==null||iface(1,2)==null||iface(2,2)==null||in.getEndpoint(0).getAddress()!=129||out.getEndpoint(0).getAddress()!=1||in.getEndpoint(0).getInterval()!=1)throw new IOException("High-speed USB required / 6 inputs / 4 outputs");
 c=usb.openDevice(device);if(c==null)throw new IOException("USB access denied");
 if(!c.claimInterface(in,true)||!c.claimInterface(out,true))throw new IOException("USB interface busy");
 if(!c.setInterface(in)||!c.setInterface(out))throw new IOException("Could not set USB audio mode");
 resetMidi();
 if(useMidi){
 if(mi!=null){
 UsbEndpoint ep=null;boolean inputFound=false;
 for(int k=0;k<mi.getEndpointCount();k++){UsbEndpoint p=mi.getEndpoint(k);if(p.getAddress()==3)ep=p;if(p.getAddress()==131)inputFound=true;}
 if(inputFound&&ep!=null&&c.claimInterface(mi,true)){
 claimed=mi;final UsbEndpoint output=ep;final UsbDeviceConnection conn=c;
 mt=new Thread(()->{try{nativeLoop(session,conn,output);}catch(Exception e){report(session,"Native MIDI / "+e.getMessage());}},"GP MIDI native");
 }}
 if(mt!=null)mt.start();else main.post(()->midist.setText("Native USB MIDI busy or unavailable"));}
 else main.post(()->midist.setText("MIDI disabled or unavailable"));
 main.post(()->status.setText("6 IN > 4 OUT    /    PCM 16 bit    /    48 kHz"));
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
 err=stream(c.getFileDescriptor(),ch,mask,n,claimed!=null);
 }catch(Exception e){err=e.toString();}
 finally{closing=true;playing=false;control(2,0);
 if(mt!=null)try{mt.join(350);}catch(Exception ignored){}
 if(c!=null){if(claimed!=null)try{c.releaseInterface(claimed);}catch(Exception ignored){}for(int j:new int[]{2,1})try{UsbInterface z=iface(j,0);if(z!=null){c.setInterface(z);c.releaseInterface(z);}}catch(Exception ignored){}c.close();}
 String message=err==null?"Stopped":err;
 main.post(()->{running=false;freeze(false);status.setText(message);midist.setText("MIDI / off");for(ProgressBar p:meters)p.setProgress(0);});}
 },"GP Audio").start();
 }
 void stopAudio(){closing=true;playing=false;control(3,1);listen.setEnabled(false);}
 protected void onStop(){super.onStop();if(running)stopAudio();}
 protected void onDestroy(){stopAudio();main.removeCallbacks(tick);unregisterReceiver(events);super.onDestroy();}
 static class Entry{
 final String name;final Uri uri;final int id,slot;final Bank.Preset preset;
 Entry(Bank.Preset p){preset=p;slot=p.slot;name=code(slot)+" "+p.name;uri=null;id=p.id;}
 Entry(String n,Uri u){name=n;uri=u;preset=null;slot=-1;id=Math.max(1,u.toString().hashCode()&0x7ffffff);}
 }
 void choose(){if(running)stopAudio();Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,5);}
 protected void onActivityResult(int r,int code,Intent i){
 super.onActivityResult(r,code,i);if(r!=5||code!=RESULT_OK||i==null)return;
 try{
 ArrayList<Entry> list=new ArrayList<>();Set<Integer> ids=new HashSet<>();ClipData clip=i.getClipData();
 for(int j=0;j<(clip==null?1:clip.getItemCount());j++){
 Uri uri=clip==null?i.getData():clip.getItemAt(j).getUri();String name=uri.getLastPathSegment();
 try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));}
 if(name==null||!name.toLowerCase(Locale.ROOT).endsWith(".nam"))continue;
 Entry entry=new Entry(name.substring(0,name.length()-4),uri);if(ids.add(entry.id)&&list.size()<16383)list.add(entry);
 }
 if(list.isEmpty())throw new IOException("Select .nam files");
 org.json.JSONArray saved=new org.json.JSONArray();
 for(Entry item:list){try{getContentResolver().takePersistableUriPermission(item.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);saved.put(new org.json.JSONArray().put(item.name).put(item.uri.toString()));}catch(SecurityException ignore){}}
 getPreferences(0).edit().putString("library",saved.toString()).apply();
 list.sort((a,b)->a.name.compareToIgnoreCase(b.name));imports=list;rebuild();String[] names=new String[list.size()];for(int j=0;j<names.length;j++)names[j]=list.get(j).name;choices(files,names);
 status.setText("Models: "+list.size()+". Tap LOAD, then SAVE AMP.");if(list.size()==1)loadAsync(list.get(0));}
 catch(Exception e){status.setText(e.toString());}
 }
 static byte[] read(InputStream is)throws IOException{try(InputStream input=is;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=input.read(b))!=-1){if(o.size()+n>33554432)throw new IOException("Maximum file size: 32 MB");o.write(b,0,n);}return o.toByteArray();}}
 static final class Bank {
 static final int SIZE=20,MAGIC=0x47503135,MAX=33554432;
 final File dir;
 static class Preset {
 final int slot,gain,master,id;final String name;final byte[] data;
 Preset(int s,String n,int g,int m,int key,byte[] bytes){slot=s;name=n;gain=g;master=m;id=key;data=bytes;}
 }
 Bank(File folder)throws IOException{dir=folder;if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot open amp bank");}
 File path(int s){if(s<0||s>=SIZE)throw new IllegalArgumentException("Slot out of range");return new File(dir,"amp-"+s+".gp");}
 synchronized Preset read(int s,boolean full)throws IOException{
 File f=path(s);if(!f.isFile())return null;
 try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
 if(d.readInt()!=MAGIC)throw new IOException("Unknown preset");
 int id=d.readInt(),g=d.readUnsignedByte(),m=d.readUnsignedByte();String name=d.readUTF();int len=d.readInt();
 if(id<=0||g>100||m>100||len<1||len>MAX||len>d.available())throw new IOException("Damaged preset");
 byte[] data=null;if(full){data=new byte[len];d.readFully(data);}
 return new Preset(s,name,g,m,id,data);
 }}
 synchronized Preset save(int s,String name,int g,int m,byte[] bytes)throws IOException{
 File dest=path(s);name=name.trim();
 if(name.isEmpty()||name.length()>48||g<0||g>100||m<0||m>100||bytes==null||bytes.length<1||bytes.length>MAX)throw new IOException("Invalid amp or name");
 int key=0x08000000|(s<<22)|(UUID.randomUUID().hashCode()&0x3fffff);
 File tmp=File.createTempFile("slot-",".tmp",dir);
 try{
 try(FileOutputStream file=new FileOutputStream(tmp);DataOutputStream d=new DataOutputStream(new BufferedOutputStream(file))){
 d.writeInt(MAGIC);d.writeInt(key);d.writeByte(g);d.writeByte(m);d.writeUTF(name);d.writeInt(bytes.length);d.write(bytes);d.flush();file.getFD().sync();
 }
 java.nio.file.Files.move(tmp.toPath(),dest.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
 return new Preset(s,name,g,m,key,null);
 }finally{if(tmp.exists())tmp.delete();}
 }
 synchronized void remove(int s)throws IOException{java.nio.file.Files.deleteIfExists(path(s).toPath());}
 }
 Bank bank;
 Bank.Preset[] slots=new Bank.Preset[Bank.SIZE];
 volatile Entry selected;
 volatile byte[] activeBytes;
 volatile boolean switching;
 boolean saving;
 List<Entry> imports=Collections.emptyList();
 static String code(int i){return String.format(Locale.US,"P%03d",i+1);}
 static String db(int v,boolean master){return String.format(Locale.US,"%+.1f dB",(v-(master?100:50))*.4);}
 void message(String s){status.setText(s);Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void rebuild(){
 ArrayList<Entry> next=new ArrayList<>();
 for(Bank.Preset p:slots)if(p!=null)next.add(new Entry(p));
 for(Entry item:imports)if(next.size()<16383)next.add(item);
 library=Collections.unmodifiableList(next);paintBank();
 }
 void restoreBank(){
 try{bank=new Bank(new File(getFilesDir(),"amps"));
 for(int k=0;k<Bank.SIZE;k++)try{slots[k]=bank.read(k,false);}catch(IOException exc){message(code(k)+" could not be read");}
 rebuild();int k=getPreferences(0).getInt("lastAmp",-1);
 if(k>=0&&k<20&&slots[k]!=null)loadAsync(new Entry(slots[k]));
 }catch(Exception e){message(e.toString());}
 }
 void setSaving(boolean state){
 if(state&&activeBytes==null){message("Load a NAM model first");return;}
 saving=state;paintBank();
 }
 void tap(int k){
 if(loading.get()){message("Please wait for the current model");return;}
 if(saving){saveDialog(k);return;}
 if(slots[k]!=null){loadAsync(new Entry(slots[k]));return;}
 if(activeBytes!=null)saveDialog(k);else message("Tap FILES, load a model, then tap an empty slot.");
 }
 void menu(int k){
 Bank.Preset p=slots[k];if(p==null){tap(k);return;}
 String title=code(k)+"   "+p.name;
 String[] actions=activeBytes==null?new String[]{"Load","Delete"}:new String[]{"Load","Delete","Replace with current amp"};
 new DialogBuilder().setTitle(title).setItems(actions,(d,i)->{
 if(i==0){setSaving(false);tap(k);}
 if(i==2)saveDialog(k);
 if(i==1)new DialogBuilder().setTitle("Delete "+title+"?").setMessage("Only the saved copy will be removed.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,b)->{
 if(loading.get()){message("Model busy");return;}
 try{bank.remove(k);slots[k]=null;
 if(selected!=null&&selected.slot==k){selected=null;getPreferences(0).edit().remove("lastAmp").apply();}
 saving=false;rebuild();message(code(k)+" deleted");
 }catch(Exception e){message(e.toString());}
 }).show();
 }).show();
 }
 void saveDialog(int k){
 final byte[] bytes=activeBytes;if(bytes==null||bank==null){message("Load a NAM model first");return;}
 final int g=gv,m=mv;
 EditText fieldName=new EditText(this);fieldName.setSingleLine(true);fieldName.setTextColor(white);
 fieldName.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
 fieldName.setText(selected!=null&&selected.slot>=0?selected.preset.name:current);fieldName.selectAll();
 new DialogBuilder().setTitle((slots[k]==null?"Save ":"Replace ")+code(k))
 .setMessage((slots[k]==null?"":slots[k].name+" will be replaced.\n")+"Gain "+db(g,false)+"    Master "+db(m,true))
 .setView(fieldName).setNegativeButton("Cancel",null).setPositiveButton(slots[k]==null?"Save":"Replace",(dialog,b)->{
 String name=fieldName.getText().toString().trim();if(name.isEmpty()){message("Enter an amp name");return;}
 if(!loading.compareAndSet(false,true)){message("Model busy");return;}
 new Thread(()->{
 try{Bank.Preset p=bank.save(k,name,g,m,bytes);
 main.post(()->{slots[k]=p;if(activeBytes==bytes){selected=new Entry(p);current=selected.name;getPreferences(0).edit().putInt("lastAmp",k).apply();}
 saving=false;rebuild();loading.set(false);message("Saved "+code(k)+"  "+name);});
 }catch(Exception e){main.post(()->{loading.set(false);message("Save failed: "+e.getMessage());});}
 },"Save amp").start();
 }).show();
 }
 boolean load(Entry item){
 if(!loading.compareAndSet(false,true))return false;
 try{
 Bank.Preset p=item!=null&&item.slot>=0?bank.read(item.slot,true):null;
 if(item!=null&&item.slot>=0&&(p==null||p.id!=item.id))throw new IOException("Slot changed. Select again.");
 byte[] data=item==null?null:p!=null?p.data:read(getContentResolver().openInputStream(item.uri));
 switching=true;control(2,0);
 String error=model(data);if(error!=null)throw new IOException(error);
 if(p!=null){setFromPedal(0,p.gain);setFromPedal(1,p.master);}
 activeBytes=data;selected=item;current=item==null?"":item.name;
 getPreferences(0).edit().putInt("lastAmp",item==null?-1:item.slot).apply();
 main.post(()->{saving=false;paintBank();if(item!=null&&item.slot<0&&imports.contains(item))files.setSelection(imports.indexOf(item));});
 return true;
 }catch(Exception e){main.post(()->message("Load failed: "+e.getMessage()));return false;}
 finally{if(switching){switching=false;if(playing&&running&&!closing)control(2,1);}loading.set(false);}
 }
 void loadAsync(Entry item){
 if(loading.get()){message("Model busy");return;}
 new Thread(()->load(item),"Load amp").start();
 }

 void setFromPedal(int k,int value){
 if(k==0)gv=value;else mv=value;
 control(k,value);
 if(k==1)getPreferences(0).edit().putInt("master",value).apply();
 main.post(()->{if((k==0?gv:mv)==value)(k==0?gain:master).setProgress(value);});
 }
 static void num(ByteArrayOutputStream o,int v,int n){for(int i=0;i<n;i++)o.write((v>>(7*i))&127);}
 static void txt(ByteArrayOutputStream o,String s,int n){for(int i=0;i<n;i++){int c=i<s.length()?s.charAt(i):32;o.write(c>=32&&c<=126?c:63);}}
 byte[] reply(byte[] d){
 if(d.length<10||d[0]!=-16||d[1]!=125||d[2]!=79||d[3]!=71||d[4]!=72||d[5]!=1||d[d.length-1]!=-9)return null;
 for(int j=1;j<d.length-1;j++)if(d[j]<0)return null;
 int op=d[6];if(op<1||op>4||d.length!=new int[]{0,10,12,14,12}[op])return null;
 List<Entry> list=library;ByteArrayOutputStream o=new ByteArrayOutputStream();d[6]|=64;o.write(d,0,9);
 int x=0;for(int j=d.length-2;j>=9;j--)x=x*128+d[j];
 switch(op){
 case 1:int rev=1;for(Entry e:list)rev=rev*31+e.id+e.name.hashCode();
 num(o,list.size(),2);o.write(127);num(o,rev,4);txt(o,current,20);txt(o,"Gain",7);o.write(gv);txt(o,"Master",7);o.write(mv);for(int j=0;j<3;j++){txt(o,"",7);o.write(127);}break;
 case 2:if(x>=list.size())return null;Entry e=list.get(x);num(o,x,2);num(o,e.id,4);txt(o,e.name,20);break;
 case 3:Entry found=null;for(Entry a:list)if(a.id==x)found=a;o.write(found!=null&&load(found)?0:1);break;
 case 4:if(d[9]>1||d[10]>100)o.write(1);else{setFromPedal(d[9],d[10]);o.write(0);}break;
 }
 o.write(247);return o.toByteArray();
 }
 static byte[] encode(byte[] frame){
 byte[] msg=new byte[(frame.length+2)/3*4];int k=0;
 for(int i=0;i<frame.length;i+=3){int n=Math.min(3,frame.length-i);msg[k]=(byte)(i+n==frame.length?4+n:4);System.arraycopy(frame,i,msg,k+1,n);k+=4;}return msg;
 }
 static class Decoder{
 final ByteArrayOutputStream frame=new ByteArrayOutputStream();
 boolean active;
 byte[] feed(int b){
 b&=255;
 if(b>=248)return null;
 if(b==240){frame.reset();active=true;}
 if(!active)return null;
 if((b>=128&&b!=240&&b!=247)||frame.size()>255){active=false;return null;}
 frame.write(b);
 if(b!=247)return null;
 active=false;return frame.toByteArray();
 }
 final byte[] event=new byte[4];int pos;
 byte[] usb(int b){
 event[pos++]=(byte)b;if(pos<4)return null;pos=0;
 int cin=event[0]&15;if(cin<4||cin>7)return null;
 int len=cin==4?3:cin-4;
 for(int k=1;k<=len;k++){byte[] f=feed(event[k]);if(f!=null)return f;}
 return null;
 }
 }
 static int crc(byte[] data,int start,int end){
 int v=0;
 for(int k=start;k<end;k++){v^=data[k]&255;for(int bit=0;bit<8;bit++)v=((v<<1)^((v&128)==0?0:49))&255;}
 return v;
 }
 // Read-only OpenGP150 custom firmware information (command 0x330F0).
 static byte[] inquiry(){
 byte[] msg={1,0,4,0,3,3,(byte)240,48};
 msg[1]=(byte)crc(msg,4,8);
 byte[] frame=new byte[26];frame[0]=-16;frame[1]=127;frame[3]=8;frame[7]=37;
 for(int i=0;i<8;i++){frame[9+2*i]=(byte)((msg[i]&255)>>4);frame[10+2*i]=(byte)(msg[i]&15);}
 frame[2]=(byte)(crc(frame,3,25)&127);frame[25]=-9;return frame;
 }
 static String firmware(byte[] f){
 if(f.length<40||f[1]!=127||f[5]!=0||f[6]!=0||(crc(f,3,f.length-1)&127)!=f[2])return null;
 int[] b=new int[15];
 for(int j=0;j<b.length;j++)b[j]=16*f[9+2*j]+f[10+2*j];
 if(b[8]!=79||b[9]!=71||b[10]!=80||b[11]!=70)return null;
 return b[12]+"."+b[13]+"."+b[14];
 }

 volatile int generation;volatile long lastReply;
 boolean valid(int id){return id==generation&&!closing&&running;}
 void report(int id,String msg){main.post(()->{if(valid(id))midist.setText(msg);});}
 interface Send{void write(byte[] bytes)throws IOException;}
 class Bridge{
 final int id;final String name;
 int rx,tx,bytesIn,frames;long last=0,started=SystemClock.elapsedRealtime(),lastShown=0;
 String version="",opName="",prefix="";boolean queried;
 void show(){
 long now=SystemClock.elapsedRealtime();lastShown=now;
 String state=rx>0?(now-last>2200?"Requests stopped":opName):!version.isEmpty()?"MIDI OK / check Global > USB Mode > FX Loop":queried?"No host request / firmware query sent":"Listening";
 report(id,name+" / "+state+"\nIN "+bytesIn+" B / SysEx "+frames+" / RX "+rx+" / TX "+tx+(version.isEmpty()?"":"\nOpenGP150 "+version)+(prefix.isEmpty()?"":"\nFirst bytes: "+prefix));
 }
 void watch(Send send)throws IOException{
 long now=SystemClock.elapsedRealtime();
 if(!queried&&rx==0&&now-started>1600&&valid(id)){queried=true;send.write(inquiry());}
 if(now-lastShown>800)show();
 }
 final Decoder decoder=new Decoder();
 Bridge(int i,String s){id=i;name=s;report(i,s+" / waiting for GP-150");}
 void accept(byte[] bytes,boolean usbPacket,Send send)throws IOException{
 bytesIn+=bytes.length;
 if(prefix.isEmpty()){StringBuilder sample=new StringBuilder();for(int j=0;j<Math.min(16,bytes.length);j++)sample.append(String.format(Locale.ROOT,"%02X ",bytes[j]&255));prefix=sample.toString();}
 for(byte b:bytes){
 byte[] f=usbPacket?decoder.usb(b):decoder.feed(b);
 if(f==null||!valid(id))continue;
 frames++;String v=firmware(f);if(v!=null){version=v;show();continue;}
 int op=f.length>6?f[6]:0;
 byte[] response=reply(f);
 if(response==null||!valid(id))continue;
 rx++;last=SystemClock.elapsedRealtime();
 send.write(response);tx++;lastReply=SystemClock.elapsedRealtime();
 opName=new String[]{"","Status","Entry","Load","Set"}[op];show();
 }watch(send);}
 }

 void nativeLoop(int id,UsbDeviceConnection conn,UsbEndpoint out)throws Exception{
 byte[] buf=new byte[512];
 Bridge bridge=new Bridge(id,"Native USB");
 Send send=raw->{byte[] msg=encode(raw);int result=conn.bulkTransfer(out,msg,msg.length,350);
 if(result!=msg.length)throw new IOException("EP03 TX "+result+" / "+msg.length);};
 while(valid(id)){
 int n=getMidi(buf);
 if(n<0)throw new IOException("EP83 read error "+n);
 if(n>0)bridge.accept(Arrays.copyOf(buf,n),true,send);
 else{bridge.watch(send);SystemClock.sleep(3);}
 }
 }

}
