const fs=require('fs'),s=fs.readFileSync('mobile/Main.java','utf8')
fs.writeFileSync('mobile/ProtocolCheck.java',`import java.io.*;import java.util.*;
public class ProtocolCheck{
 static class Entry{int id=123456;String name="Amp";}
 List<Entry> library=Arrays.asList(new Entry());
 String current="";int gv=50,mv=0;boolean playing=true;
 boolean load(Entry e){current=e.name;return true;}
 static class H{void post(Runnable r){r.run();}void setProgress(int n){}}
 H main=new H(),gain=main,master=main;
 ${s.slice(s.indexOf('static void num('),s.indexOf('void midiLoop('))}
 public static void main(String[] args){
 ProtocolCheck app=new ProtocolCheck();
 for(int op=1;op<=4;op++){
 ByteArrayOutputStream o=new ByteArrayOutputStream();for(int b:new int[]{240,125,79,71,72,1,op,11,12})o.write(b);
 if(op==3)num(o,123456,4);if(op==2||op==4)num(o,0,2);o.write(247);
 byte[] r=app.reply(o.toByteArray());
 if(r.length!=new int[]{0,77,36,11,11}[op]||r[6]!=64+op||r[7]!=11||r[8]!=12||op>2&&r[9]!=0)throw new Error();
 byte[] msg=encode(r);ByteArrayOutputStream out=new ByteArrayOutputStream();
 for(int i=0;i<msg.length;i+=4)out.write(msg,i+1,msg[i]==4?3:msg[i]-4);
 if(!Arrays.equals(out.toByteArray(),r))throw new Error();
 }
 System.out.println("PASS MIDI status, entry, load, set and USB-MIDI packet roundtrip");
 }
}`)
