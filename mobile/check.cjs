const fs=require('fs'),s=fs.readFileSync('mobile/Main.java','utf8')
if(s.includes('master.setProgress(0)')||!s.includes('getInt("master",0)'))throw Error("Master reset")
fs.writeFileSync('mobile/ProtocolCheck.java',`import java.io.*;import java.util.*;
public class ProtocolCheck{
 static class Entry{int id=123456;String name="Amp";}
 List<Entry> library=Arrays.asList(new Entry());
 String current="";int gv=50,mv=0;boolean playing=false;
 boolean load(Entry e){current=e.name;return true;}
 static class H{int value;Runnable later;void post(Runnable r){later=r;}void setProgress(int n){value=n;}H edit(){return this;}H putInt(String k,int x){value=x;return this;}void apply(){}}
 H main=new H(),gain=new H(),master=new H(),prefs=new H();
 int[] applied={0,0};
 H getPreferences(int n){return prefs;}
 void control(int k,int v){applied[k]=v;}
 ${s.slice(s.indexOf('void setFromPedal('),s.indexOf('volatile int generation'))}
 static class SystemClock{static long t;static long elapsedRealtime(){return t;}}
 boolean valid(int id){return true;}
 void report(int id,String msg){}
 ${s.slice(s.indexOf('interface Send{'),s.indexOf('MidiDeviceInfo findMidi('))}
 static byte[] request(int op,int param){
 ByteArrayOutputStream o=new ByteArrayOutputStream();for(int b:new int[]{240,125,79,71,72,1,op,11,12})o.write(b);
 if(op==3)num(o,123456,4);if(op==2||op==4)num(o,param,2);o.write(247);return o.toByteArray();}
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 ProtocolCheck app=new ProtocolCheck();
 Bridge bridge=app.new Bridge(1,"Native");
 List<byte[]> sent=new ArrayList<>();
 byte[] status={4,-16,125,79,4,71,72,1,4,1,1,0,5,-9,0,0};
 for(byte b:status)bridge.accept(new byte[]{b},true,sent::add);
 check(bridge.rx==1&&bridge.tx==1&&sent.get(0).length==77&&sent.get(0)[7]==1);
 Bridge info=app.new Bridge(2,"Info");
 SystemClock.t=2000;info.watch(sent::add);info.watch(sent::add);
 check(sent.size()==2&&sent.get(1).length==26);
 byte[] sample=new byte[178];sample[0]=-16;sample[1]=127;sample[3]=84;sample[7]=37;sample[177]=-9;
 int i=25;for(int v:new int[]{79,71,80,70,0,6,0}){sample[i++]=(byte)(v>>4);sample[i++]=(byte)(v&15);}
 sample[2]=(byte)(crc(sample,3,177)&127);
 info.accept(encode(sample),true,sent::add);check(info.version.equals("0.6.0")&&info.rx==0);
 System.out.println("PASS: fragmented EP83 status request, single firmware inquiry, OGPF reply");

 for(int op=1;op<=4;op++){
 byte[] original=request(op,0);
 Decoder decoder=new Decoder();byte[] frame=null;
 for(byte v:encode(original))frame=decoder.usb(v);
 check(Arrays.equals(original,frame));
 byte[] r=app.reply(frame);
 check(r.length==new int[]{0,77,36,11,11}[op]&&r[6]==64+op&&r[7]==11&&r[8]==12&&(op<3||r[9]==0));
 for(byte v:encode(r))frame=decoder.usb(v);
 check(Arrays.equals(frame,r));
 for(byte v:original){decoder.feed(248);frame=decoder.feed(v);}
 check(Arrays.equals(frame,original));
 }
 for(int val=0;val<=100;val++){
 check(app.reply(request(4,1+128*val))[9]==0);
 check(app.applied[1]==val&&app.prefs.value==val&&app.reply(request(1,0))[51]==val&&!app.playing);
 app.main.later.run();check(app.master.value==val);
 }
 check(app.reply(request(4,1+128*101))[9]==1&&app.mv==100);
 check(app.reply(request(4,2))[9]==1);
 System.out.println("PASS: raw MIDI, USB packets, Status/Entry/Load/Set, 101 Master values while muted, immediate status, storage and UI updates");
 }
}`)
