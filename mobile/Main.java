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
 static native String stream(int fd,int ch,int mask,int n);
 static native String test(byte[] data);
 static native String model(byte[] json);
 static final String PERM="ua.loop.gp.USB";
 static final int green=0xffb0f39c,ink=0xff12191c,gray=0xffa4b8be,field=0xff29363b;
 UsbManager usb; UsbDevice device;
 LinearLayout page;TextView status,active,stats,midist,labelG,labelM;
 Button start,listen;SeekBar gain,master;Spinner channel,buffer,files;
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
 public void onProgressChanged(SeekBar s,int v,boolean user){if(m)mv=v;else gv=v;control(m?1:0,v);(m?labelM:labelG).setText(String.format(Locale.US,"%s    %.1f dB",m?"Master":"Gain",(v-(m?100:50))*.4));}});
 bar.setProgress(m?0:50);return bar;}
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
 text(page,"Loop Studio",29,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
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
 midist=text(page,"PARA / K1   •   Waiting",14,gray);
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
 listen=btn(fixed,"Enable output",field,v->{if(!running||closing)return;master.setProgress(0);playing=!playing;control(2,playing?1:0);listen.setText(playing?"Mute output":"Enable output");});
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
 void freeze(boolean b){for(CheckBox c:outs)c.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);midi.setEnabled(!b);start.setEnabled(!b);start.setText(b?"USB • connected":"Connect USB · muted");listen.setEnabled(false);listen.setText("Enable output");if(b)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void open(){
 if(running||isFinishing()||isDestroyed())return;
 int bits=0;for(int j=0;j<4;j++)if(outs[j].isChecked())bits|=1<<j;
 if(bits==0){status.setText("Select at least one output");return;}
 final int mask=bits,ch=channel.getSelectedItemPosition(),n=(1+buffer.getSelectedItemPosition())*8;
 final boolean useMidi=midi.isChecked();
 master.setProgress(0);control(3,0);closing=playing=false;running=true;freeze(true);status.setText("Opening USB…");
 new Thread(()->{
 String err=null;UsbDeviceConnection c=null;Thread mt=null;
 try{
 UsbInterface in=iface(1,1),out=iface(2,1),mi=iface(3,0);
 if(in==null||out==null||iface(1,2)==null||iface(2,2)==null||in.getEndpoint(0).getAddress()!=129||out.getEndpoint(0).getAddress()!=1||in.getEndpoint(0).getInterval()!=1)throw new IOException("High-speed USB required • 6 inputs / 4 outputs");
 c=usb.openDevice(device);if(c==null)throw new IOException("USB access denied");
 if(!c.claimInterface(in,true)||!c.claimInterface(out,true))throw new IOException("USB interface busy");
 if(!c.setInterface(in)||!c.setInterface(out))throw new IOException("Could not set USB audio mode");
 final UsbDeviceConnection conn=c;
 if(useMidi&&mi!=null&&c.claimInterface(mi,true)){mt=new Thread(()->midiLoop(conn,mi));mt.start();}
 else main.post(()->midist.setText("MIDI disabled or unavailable"));
 main.post(()->status.setText("6 IN → 4 OUT    •    PCM 16 bit    •    48 kHz"));
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
 err=stream(c.getFileDescriptor(),ch,mask,n);
 }catch(Exception e){err=e.toString();}
 finally{closing=true;playing=false;control(2,0);
 if(mt!=null)try{mt.join(350);}catch(Exception ignored){}
 if(c!=null){for(int j:new int[]{2,1,3})try{UsbInterface z=iface(j,0);if(z!=null){if(j!=3)c.setInterface(z);c.releaseInterface(z);}}catch(Exception ignored){}c.close();}
 String message=err==null?"Stopped":err;
 main.post(()->{running=false;freeze(false);status.setText(message);midist.setText("MIDI • off");for(ProgressBar p:meters)p.setProgress(0);});}
 },"GP Audio").start();
 }
 void stopAudio(){closing=true;playing=false;control(3,1);listen.setEnabled(false);master.setProgress(0);}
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
 case 4:if(d[9]>1||d[10]>100||d[9]==1&&!playing)o.write(1);else{main.post(()->{if(d[9]==0)gain.setProgress(d[10]);else if(playing)master.setProgress(d[10]);});o.write(0);}break;
 }
 o.write(247);return o.toByteArray();
 }
 static byte[] encode(byte[] frame){
 byte[] msg=new byte[(frame.length+2)/3*4];int k=0;
 for(int i=0;i<frame.length;i+=3){int n=Math.min(3,frame.length-i);msg[k]=(byte)(i+n==frame.length?4+n:4);System.arraycopy(frame,i,msg,k+1,n);k+=4;}return msg;
 }
 void midiLoop(UsbDeviceConnection c,UsbInterface iface){
 try{
 UsbEndpoint in=iface.getEndpoint(0),out=iface.getEndpoint(1);if(in.getDirection()==0){UsbEndpoint tmp=in;in=out;out=tmp;}
 byte[] buf=new byte[512];ByteArrayOutputStream frame=new ByteArrayOutputStream();
 main.post(()->midist.setText("MIDI • waiting for PARA"));
 while(!closing){int n=c.bulkTransfer(in,buf,buf.length,100);
 if(n<0){SystemClock.sleep(4);continue;}
 for(int j=0;j+3<n;j+=4){
 int cin=buf[j]&15;if(cin<4||cin>7)continue;
 if(buf[j+1]==-16)frame.reset();int len=cin==4?3:cin-4;
 if(frame.size()+len>256){frame.reset();continue;}frame.write(buf,j+1,len);
 if(cin!=4){byte[] rep=reply(frame.toByteArray());frame.reset();if(rep!=null&&!closing){byte[] b=encode(rep);if(c.bulkTransfer(out,b,b.length,200)==b.length)main.post(()->midist.setText("MIDI • GP-150 connected"));}}
 }}
 }catch(Exception e){main.post(()->midist.setText("MIDI • unavailable"));}
 }
}


