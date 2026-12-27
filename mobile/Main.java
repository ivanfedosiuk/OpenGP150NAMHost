package ua.loop.gp;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.hardware.usb.*;
import android.net.Uri;
import android.media.midi.*;
import java.nio.ByteBuffer;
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
 static final int green=0xffb0f39c,ink=0xff12191c,gray=0xffa4b8be,field=0xff29363b;
 UsbManager usb; UsbDevice device;
 LinearLayout page;TextView status,active,stats,midist,labelG,labelM;
 Button start,listen;SeekBar gain,master;Spinner channel,buffer,files,midiMode;
 CheckBox[] outs=new CheckBox[4];CheckBox midi;
 ProgressBar[] meters=new ProgressBar[6];
 Handler main=new Handler(Looper.getMainLooper());
 volatile boolean running,closing,playing;
 volatile int gv=50,mv=0;volatile String current="";
 volatile List<Entry> library=Collections.emptyList();
 final AtomicBoolean loading=new AtomicBoolean();
 int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
 GradientDrawable bg(int color){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(10));return b;}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);page.addView(r,-1,-2);return r;}
 <T extends View>T put(LinearLayout r,T v,int h){
 LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(r==page?-1:0,h<0?h:dp(h),r==page?0:1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));r.addView(v,lp);return v;}
 TextView text(LinearLayout r,String s,int size,int color){TextView t=new TextView(this);t.setTextColor(color);t.setTextSize(size);t.setText(s);t.setPadding(0,dp(3),0,dp(3));return put(r,t,-2);}
 Button btn(LinearLayout r,String s,int color,View.OnClickListener fn){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(14);b.setPadding(dp(4),0,dp(4),0);b.setTextColor(color==green?ink:Color.WHITE);b.setBackground(bg(color));b.setText(s);b.setOnClickListener(fn);return put(r,b,52);}
 void choices(Spinner s,String... values){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
 Spinner spin(LinearLayout r,String... items){Spinner s=new Spinner(this);s.setBackground(bg(field));s.setPopupBackgroundDrawable(bg(field));s.setPadding(dp(7),0,dp(4),0);choices(s,items);return put(r,s,46);}
 SeekBar slider(boolean m){SeekBar bar=put(page,new SeekBar(this),36);bar.setMax(100);
 bar.setProgressTintList(android.content.res.ColorStateList.valueOf(green));bar.setThumbTintList(android.content.res.ColorStateList.valueOf(green));
 bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
 public void onStartTrackingTouch(SeekBar s){}
 public void onStopTrackingTouch(SeekBar s){}
 public void onProgressChanged(SeekBar s,int v,boolean user){if(m){mv=v;getPreferences(0).edit().putInt("master",v).apply();}else gv=v;control(m?1:0,v);(m?labelM:labelG).setText(String.format(Locale.US,"%s    %.1f dB",m?"Master":"Gain",(v-(m?100:50))*.4));}});
 int initial=m?getPreferences(0).getInt("master",0):50;bar.setProgress(initial);control(m?1:0,initial);return bar;}
 BroadcastReceiver events=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
 if(PERM.equals(i.getAction())){if(device!=null&&usb.hasPermission(device))open();else status.setText("USB permission denied");}
 else if(UsbManager.ACTION_USB_DEVICE_DETACHED.equals(i.getAction())){UsbDevice d=i.getParcelableExtra(UsbManager.EXTRA_DEVICE);if(d!=null&&d.equals(device))stopAudio();}
 }};
 public void onCreate(Bundle state){
 super.onCreate(state);usb=(UsbManager)getSystemService(USB_SERVICE);
 ScrollView sv=new ScrollView(this);sv.setBackgroundColor(ink);page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(14),dp(18),dp(14),dp(30));sv.addView(page);
 sv.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
 LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(ink);
 root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
 LinearLayout fixed=new LinearLayout(this);fixed.setPadding(dp(12),0,dp(12),dp(14));root.addView(fixed,-1,-2);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 setContentView(root);
 text(page,"GP-150    /    USB  •  48 kHz",13,green).setTypeface(Typeface.DEFAULT_BOLD);
 text(page,"Loop Studio 1.3",29,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
 status=text(page,"Connect the GP-150 via USB OTG. Enable USB FX Loop and turn down the pedal volume.",15,gray);
 start=btn(page,"Connect USB · muted",green,v->connect());
 LinearLayout r=row();channel=spin(r,"IN 1  •  FX","IN 2  •  FX","IN 3  •  DI","IN 4  •  DI");buffer=spin(r,"USB  1 ms","USB  2 ms","USB  3 ms");buffer.setSelection(1);
 text(page,"USB OUTPUTS",12,gray);r=row();
 for(int j=0;j<4;j++){CheckBox c=outs[j]=put(r,new CheckBox(this),44);c.setText(""+(j+1));c.setChecked(j<2);c.setBackground(bg(field));c.setButtonTintList(android.content.res.ColorStateList.valueOf(green));}
 r=row();for(int j=0;j<6;j++)text(r,"IN "+(j+1),12,gray);
 r=row();for(int j=0;j<6;j++){ProgressBar p=meters[j]=put(r,new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal),12);p.setProgressTintList(android.content.res.ColorStateList.valueOf(green));}
 stats=text(page,"1–2  FX      3–4  DI      5–6  Wet • meters only",13,gray);
 active=text(page,"Bypass",19,green);
 files=spin(page,"Select .nam models");r=row();
 btn(r,"Files",field,v->choose());btn(r,"Load",field,v->{int k=files.getSelectedItemPosition();if(k>=0&&k<library.size())loadAsync(library.get(k));});btn(r,"Bypass",field,v->loadAsync(null));
 labelG=text(page,"Gain    0 dB",15,Color.WHITE);gain=slider(false);labelM=text(page,"Master    −40 dB",15,Color.WHITE);master=slider(true);
 midi=put(page,new CheckBox(this),46);midi.setText("Pedal control • USB MIDI");midi.setChecked(true);
 midiMode=spin(page,"MIDI • Native USB","MIDI • Android","MIDI • Direct USB","MIDI • Auto");
 midist=text(page,"MIDI • connect to test",14,gray);
 btn(page,"Copy MIDI diagnostics",field,v->{
 ClipboardManager clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
 clipboard.setPrimaryClip(ClipData.newPlainText("GP-150","Loop 1.3 / Android "+Build.VERSION.SDK_INT+" / "+midiMode.getSelectedItem()+" / "+midist.getText()+" / "+stats.getText()));
 Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();
 });
 text(page,"USB 1–3 ms sets the processing block size. Keep the app open. Tap STOP before leaving FX Loop mode.",14,gray);
 btn(page,"Run offline self-test",field,v->{
 if(running||!loading.compareAndSet(false,true)){status.setText("Stop audio processing first");return;}
 status.setText("Testing NAM and routing…");
 new Thread(()->{
 String msg;
 try{String err=test(read(getAssets().open("test.nam")));msg=err==null?"NAM and 60 routes passed. USB was not tested.":err;}catch(Exception ex){msg=ex.toString();}
 final String result=msg;loading.set(false);main.post(()->{status.setText(result);sv.smoothScrollTo(0,0);});
 }).start();
 });
 btn(page,"Licenses",field,v->{try{new AlertDialog.Builder(this).setTitle("Loop Studio").setMessage(new String(read(getAssets().open("licenses.txt")),UTF_8)).setPositiveButton("OK",null).show();}catch(Exception ignored){}});
 listen=btn(fixed,"Enable output",field,v->{if(!running||closing)return;playing=!playing;control(2,playing?1:0);listen.setText(playing?"Mute output":"Enable output");});
 listen.setEnabled(false);btn(fixed,"STOP",0xff913c34,v->stopAudio());
 IntentFilter f=new IntentFilter(PERM);f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
 if(Build.VERSION.SDK_INT>=33)registerReceiver(events,f,RECEIVER_NOT_EXPORTED);else registerReceiver(events,f);
 try{
 org.json.JSONArray saved=new org.json.JSONArray(getPreferences(0).getString("library","[]"));
 ArrayList<Entry> restored=new ArrayList<>();String[] names=new String[saved.length()];
 for(int j=0;j<names.length;j++){org.json.JSONArray rec=saved.getJSONArray(j);names[j]=rec.getString(0);restored.add(new Entry(names[j],Uri.parse(rec.getString(1))));}
 if(names.length>0){restored.sort((a,b)->a.name.compareToIgnoreCase(b.name));for(int j=0;j<names.length;j++)names[j]=restored.get(j).name;library=restored;choices(files,names);}
 }catch(Exception ignored){}
 main.post(tick);
 }
 Runnable tick=new Runnable(){public void run(){
 if(running&&!closing){for(int j=0;j<6;j++){int peak=control(4+j,0);meters[j].setProgress((int)Math.max(0,100+33*Math.log10((peak+0.01)/32768)));}int pk=control(11,0);listen.setEnabled(pk>0);stats.setText("USB  •  "+pk+" packets    /    errors "+control(10,0));}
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
 void freeze(boolean b){for(CheckBox c:outs)c.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);midi.setEnabled(!b);midiMode.setEnabled(!b);start.setEnabled(!b);start.setText(b?"USB • connected":"Connect USB · muted");listen.setEnabled(false);listen.setText("Enable output");if(b)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void open(){
 if(running||isFinishing()||isDestroyed())return;
 int bits=0;for(int j=0;j<4;j++)if(outs[j].isChecked())bits|=1<<j;
 if(bits==0){status.setText("Select at least one output");return;}
 final int mask=bits,ch=channel.getSelectedItemPosition(),n=(1+buffer.getSelectedItemPosition())*8;
 final boolean useMidi=midi.isChecked();final int mode=midiMode.getSelectedItemPosition();final int session=++generation;
 control(3,0);closing=playing=false;running=true;freeze(true);status.setText("Opening USB…");
 new Thread(()->{
 String err=null;UsbDeviceConnection c=null;Thread mt=null;UsbInterface claimed=null;
 try{
 UsbInterface in=iface(1,1),out=iface(2,1),mi=iface(3,0);
 if(in==null||out==null||iface(1,2)==null||iface(2,2)==null||in.getEndpoint(0).getAddress()!=129||out.getEndpoint(0).getAddress()!=1||in.getEndpoint(0).getInterval()!=1)throw new IOException("High-speed USB required • 6 inputs / 4 outputs");
 c=usb.openDevice(device);if(c==null)throw new IOException("USB access denied");
 if(!c.claimInterface(in,true)||!c.claimInterface(out,true))throw new IOException("USB interface busy");
 if(!c.setInterface(in)||!c.setInterface(out))throw new IOException("Could not set USB audio mode");
 resetMidi();
 if(useMidi){
 if(mode==0&&mi!=null){
 UsbEndpoint ep=null;boolean inputFound=false;
 for(int k=0;k<mi.getEndpointCount();k++){UsbEndpoint p=mi.getEndpoint(k);if(p.getAddress()==3)ep=p;if(p.getAddress()==131)inputFound=true;}
 if(inputFound&&ep!=null&&c.claimInterface(mi,true)){
 claimed=mi;final UsbEndpoint output=ep;final UsbDeviceConnection conn=c;
 mt=new Thread(()->{try{nativeLoop(session,conn,output);}catch(Exception e){report(session,"Native MIDI • "+e.getMessage());}},"GP MIDI native");
 }}
 if(mt==null)mt=new Thread(()->midiLoop(session,mode==0?3:mode,mi),"GP MIDI");
 mt.start();}
 else main.post(()->midist.setText("MIDI disabled or unavailable"));
 main.post(()->status.setText("6 IN → 4 OUT    •    PCM 16 bit    •    48 kHz"));
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
 err=stream(c.getFileDescriptor(),ch,mask,n,claimed!=null);
 }catch(Exception e){err=e.toString();}
 finally{closing=true;playing=false;control(2,0);
 if(mt!=null)try{mt.join(350);}catch(Exception ignored){}
 if(c!=null){if(claimed!=null)try{c.releaseInterface(claimed);}catch(Exception ignored){}for(int j:new int[]{2,1})try{UsbInterface z=iface(j,0);if(z!=null){c.setInterface(z);c.releaseInterface(z);}}catch(Exception ignored){}c.close();}
 String message=err==null?"Stopped":err;
 main.post(()->{running=false;freeze(false);status.setText(message);midist.setText("MIDI • off");for(ProgressBar p:meters)p.setProgress(0);});}
 },"GP Audio").start();
 }
 void stopAudio(){closing=true;playing=false;control(3,1);listen.setEnabled(false);}
 protected void onStop(){super.onStop();if(running)stopAudio();}
 protected void onDestroy(){stopAudio();main.removeCallbacks(tick);unregisterReceiver(events);super.onDestroy();}
 static class Entry{
 final String name;final Uri uri;final int id;
 Entry(String n,Uri u){name=n;uri=u;id=Math.max(1,u.toString().hashCode()&0xfffffff);}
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
 list.sort((a,b)->a.name.compareToIgnoreCase(b.name));library=list;String[] names=new String[list.size()];for(int j=0;j<names.length;j++)names[j]=list.get(j).name;choices(files,names);
 status.setText("Models: "+list.size()+". Tap Load.");}
 catch(Exception e){status.setText(e.toString());}
 }
 static byte[] read(InputStream is)throws IOException{try(InputStream input=is;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=input.read(b))!=-1){if(o.size()+n>33554432)throw new IOException("Maximum file size: 32 MB");o.write(b,0,n);}return o.toByteArray();}}
 boolean load(Entry item){
 if(!loading.compareAndSet(false,true))return false;
 try{
 String error=model(item==null?null:read(getContentResolver().openInputStream(item.uri)));if(error!=null)throw new IOException(error);
 current=item==null?"":item.name;
 main.post(()->{active.setText(item==null?"Bypass":"NAM  /  "+item.name);if(item!=null&&library.contains(item))files.setSelection(library.indexOf(item));});return true;
 }catch(Exception e){main.post(()->status.setText(e.getMessage()));return false;}finally{loading.set(false);}
 }
 void loadAsync(Entry item){new Thread(()->load(item)).start();}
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

 volatile int generation;
 boolean valid(int id){return id==generation&&!closing&&running;}
 void report(int id,String msg){main.post(()->{if(valid(id))midist.setText(msg);});}
 interface Send{void write(byte[] bytes)throws IOException;}
 class Bridge{
 final int id;final String name;
 int rx,tx,bytesIn,frames;long last=0,started=SystemClock.elapsedRealtime(),lastShown=0;
 String version="",opName="",prefix="";boolean queried;
 void show(){
 long now=SystemClock.elapsedRealtime();lastShown=now;
 String state=rx>0?(now-last>2200?"Requests stopped":opName):!version.isEmpty()?"MIDI OK • check Global → USB Mode → FX Loop":queried?"No host request • firmware query sent":"Listening";
 report(id,name+" • "+state+"\nIN "+bytesIn+" B • SysEx "+frames+" • RX "+rx+" / TX "+tx+(version.isEmpty()?"":"\nOpenGP150 "+version)+(prefix.isEmpty()?"":"\nFirst bytes: "+prefix));
 }
 void watch(Send send)throws IOException{
 long now=SystemClock.elapsedRealtime();
 if(!queried&&rx==0&&now-started>1600&&valid(id)){queried=true;send.write(inquiry());}
 if(now-lastShown>800)show();
 }
 final Decoder decoder=new Decoder();
 Bridge(int i,String s){id=i;name=s;report(i,s+" • waiting for GP-150");}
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
 send.write(response);tx++;
 opName=new String[]{"","Status","Entry","Load","Set"}[op];show();
 }watch(send);}
 }
 MidiDeviceInfo findMidi(MidiManager mgr){
 for(MidiDeviceInfo info:mgr.getDevices()){
 if(info.getType()!=MidiDeviceInfo.TYPE_USB||info.getInputPortCount()<1||info.getOutputPortCount()<1)continue;
 Bundle props=info.getProperties();
 UsbDevice usbDev=props.getParcelable(MidiDeviceInfo.PROPERTY_USB_DEVICE);
 String desc=(props.getString(MidiDeviceInfo.PROPERTY_NAME,"")+" "+props.getString(MidiDeviceInfo.PROPERTY_PRODUCT,"")).replaceAll("[^A-Za-z0-9]","").toLowerCase(Locale.ROOT);
 if(usbDev!=null?usbDev.equals(device):desc.contains("gp150"))return info;
 }
 return null;
 }
 void androidMidi(int id,boolean auto)throws Exception{
 MidiManager mgr=getSystemService(MidiManager.class);
 MidiDeviceInfo info=mgr==null?null:findMidi(mgr);
 if(info==null)throw new IOException("GP-150 not in Android MIDI");
 CompletableFuture<MidiDevice> opened=new CompletableFuture<>();
 mgr.openDevice(info,d->{if(!opened.complete(d)&&d!=null)try{d.close();}catch(IOException ignored){}},main);
 MidiDevice dev;
 try{dev=opened.get(1500,TimeUnit.MILLISECONDS);}finally{opened.cancel(false);}
 if(dev==null)throw new IOException("Cannot open Android MIDI");
 try(MidiDevice m=dev;MidiOutputPort from=m.openOutputPort(0);MidiInputPort to=m.openInputPort(0)){
 if(from==null||to==null)throw new IOException("MIDI port busy");
 ArrayBlockingQueue<byte[]> q=new ArrayBlockingQueue<>(128);
 MidiReceiver receiver=new MidiReceiver(){public void onSend(byte[] bytes,int off,int n,long ts){if(valid(id))q.offer(Arrays.copyOfRange(bytes,off,off+n));}};
 from.connect(receiver);
 Bridge bridge=new Bridge(id,"Android MIDI");
 long start=SystemClock.elapsedRealtime();
 try{while(valid(id)){
 byte[] data=q.poll(100,TimeUnit.MILLISECONDS);
 if(data!=null)bridge.accept(data,false,b->to.send(b,0,b.length));
 if(auto&&bridge.rx==0&&SystemClock.elapsedRealtime()-start>2500)throw new IOException("No Android MIDI requests");
 bridge.watch(b->to.send(b,0,b.length));
 }}finally{from.disconnect(receiver);}
 }
 }
 void directMidi(int id,UsbInterface mi)throws Exception{
 if(mi==null)throw new IOException("USB MIDI interface missing");
 UsbEndpoint input=null,output=null;
 for(int k=0;k<mi.getEndpointCount();k++){
 UsbEndpoint ep=mi.getEndpoint(k);if(ep.getType()!=UsbConstants.USB_ENDPOINT_XFER_BULK)continue;
 if(ep.getDirection()==UsbConstants.USB_DIR_IN)input=ep;else output=ep;
 }
 if(input==null||output==null)throw new IOException("USB MIDI endpoints missing");
 final UsbEndpoint out=output;
 // Keep MIDI requests on a separate usbfs file so the audio URB loop never reaps them.
 UsbDeviceConnection c=usb.openDevice(device);try{
 if(c==null||!c.claimInterface(mi,true))throw new IOException("USB MIDI busy • try Android mode");
 UsbRequest request=new UsbRequest();try{
 if(!request.initialize(c,input))throw new IOException("USB MIDI input unavailable");
 ByteBuffer buf=ByteBuffer.allocateDirect(input.getMaxPacketSize());
 Bridge bridge=new Bridge(id,"USB MIDI");
 if(!request.queue(buf))throw new IOException("MIDI read failed");
 try{while(valid(id)){
 UsbRequest ready;
 try{ready=c.requestWait(150);}catch(TimeoutException e){
 bridge.watch(raw->{byte[] packet=encode(raw);if(c.bulkTransfer(out,packet,packet.length,350)!=packet.length)throw new IOException("USB MIDI write failed");});continue;}
 if(ready!=request)throw new IOException("USB MIDI disconnected");
 int n=buf.position();byte[] part=new byte[n];buf.flip();buf.get(part);buf.clear();
 if(!request.queue(buf))throw new IOException("USB MIDI read failed");
 bridge.accept(part,true,reply->{byte[] msg=encode(reply);if(c.bulkTransfer(out,msg,msg.length,500)!=msg.length)throw new IOException("USB MIDI write failed");});
 }}finally{request.cancel();}
 }finally{request.close();c.releaseInterface(mi);}
 }finally{if(c!=null)c.close();}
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

 void midiLoop(int id,int mode,UsbInterface mi){
 if(mode!=2)try{androidMidi(id,mode==3);return;}catch(Exception ex){
 if(mode==1){report(id,"MIDI • "+ex.getMessage());return;}
 }
 if(valid(id))try{directMidi(id,mi);}catch(Exception e){report(id,"MIDI • "+e.getMessage());}
 }
}

