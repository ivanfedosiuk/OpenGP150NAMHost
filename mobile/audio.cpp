#include <jni.h>
#include <sys/ioctl.h>
#include <linux/usbdevice_fs.h>
#include <poll.h>
#include <atomic>
#include <mutex>
#include <cmath>
#include <array>
#include <cstring>
#include <algorithm>
#include "get_dsp.h"
using namespace std;
#define API(x) extern "C" JNIEXPORT auto JNICALL Java_ua_loop_gp_Main_##x
static mutex modelLock;
static unique_ptr<nam::DSP> amp;
static atomic<int> gain{50},level{0},peaks[6]{},errors{0},packets{0};
static atomic<bool> live{false},stopNow{false};
API(control)(JNIEnv*,jclass,int key,int value)->jint{
 if(key==0) gain=value;
 if(key==1) level=value;
 if(key==2) live=value!=0;
 if(key==3){stopNow=value!=0;live=false;if(!value){errors=0;packets=0;for(auto& p:peaks)p=0;}}
 if(key>=4&&key<=9)return peaks[key-4].exchange(0);
 return key==10?errors.load():packets.load();
}
API(model)(JNIEnv* env,jclass,jbyteArray data)->jstring{
 try{
 unique_ptr<nam::DSP> next;
 if(data){
 string s(env->GetArrayLength(data),' ');
 env->GetByteArrayRegion(data,0,s.size(),(jbyte*)s.data());
 next=nam::get_dsp(nlohmann::json::parse(s));
 if(!next||next->NumInputChannels()!=1||next->NumOutputChannels()!=1)throw runtime_error("Only mono NAM");
 double rate=next->GetExpectedSampleRate();
 if(rate>0&&rate!=48000)throw runtime_error("NAM: 48000 Hz required");
 next->Reset(48000,512);
 }
 {lock_guard<mutex> l(modelLock);amp.swap(next);}
 return nullptr;
 }catch(const exception& e){return env->NewStringUTF(e.what());}catch(...){return env->NewStringUTF("NAM error");}
}
struct Transfer{
 alignas(usbdevfs_urb) unsigned char storage[sizeof(usbdevfs_urb)+24*sizeof(usbdevfs_iso_packet_desc)]{};
 alignas(8) int16_t samples[24*128]{};
 bool pending=false;
 usbdevfs_urb* urb(){return reinterpret_cast<usbdevfs_urb*>(storage);}
 void setup(bool in,int n){
 memset(storage,0,sizeof storage);
 auto u=urb();u->type=USBDEVFS_URB_TYPE_ISO;u->endpoint=in?129:1;u->flags=USBDEVFS_URB_ISO_ASAP;
 u->buffer=samples;u->number_of_packets=n;u->usercontext=this;
 if(in){u->buffer_length=n*256;for(int j=0;j<n;j++)u->iso_frame_desc[j].length=256;}
 }
 void submit(int fd){
 if(ioctl(fd,USBDEVFS_SUBMITURB,urb())<0)throw runtime_error(string("USB ISO: ")+strerror(errno));
 pending=true;
 }
};
static void process(Transfer& in,Transfer& out,int n,int ch,int mask,bool testing=false){
 out.setup(false,n);
 float x[512]{},y[512]{};
 int maxima[6]{},frames=0;
 for(int k=0;k<n;k++){
 auto d=in.urb()->iso_frame_desc[k];
 bool ok=!d.status&&d.actual_length>=12&&d.actual_length<=252&&d.actual_length%12==0;
 int count=ok?d.actual_length/12:6;
 if(!testing){if(!ok)errors++;else packets++;}
 out.urb()->iso_frame_desc[k].length=count*8;
 for(int j=0;j<count;j++,frames++){
 auto p=in.samples+128*k+6*j;
 if(ok){for(int c=0;c<6;c++)maxima[c]=max(maxima[c],abs((int)p[c]));x[frames]=p[ch]/32768.f;}
 }}
 for(int c=0;c<6;c++)if(!testing&&maxima[c]>peaks[c])peaks[c]=maxima[c];
 float g=powf(10.f,(gain.load()-50)*.02f),m=powf(10.f,(level.load()-100)*.02f);
 if(testing)g=m=1;for(int i=0;i<frames;i++)x[i]*=g;
 float *src=x,*dst=y;
 {lock_guard<mutex> l(modelLock);if(amp&&!testing)amp->process(&src,&dst,frames);else dst=x;}
 bool on=testing||live.load();
 for(int i=0;i<frames;i++){
 float v=dst[i]*m;
 if(!isfinite(v))throw runtime_error("NAM: invalid output");
 auto sample=(int16_t)(clamp(v,-.94f,.94f)*32767.f);
 for(int j=0;j<4;j++)out.samples[i*4+j]=(on&&(mask&(1<<j)))?sample:0;
 }
 out.urb()->buffer_length=frames*8;
}
static atomic<unsigned> mHead{0},mTail{0};
static atomic<int> midiErr{0};
struct MidiPacket{int size;unsigned char bytes[512];};
static MidiPacket fifo[64];
API(resetMidi)(JNIEnv*,jclass)->void{mTail=0;mHead=0;midiErr=0;}
API(getMidi)(JNIEnv* env,jclass,jbyteArray buffer)->jint{
 unsigned t=mTail.load();
 if(t==mHead.load())return midiErr.load();
 auto& msg=fifo[t%64];int n=msg.size;
 if(n>env->GetArrayLength(buffer))return -EMSGSIZE;
 env->SetByteArrayRegion(buffer,0,n,(jbyte*)msg.bytes);
 mTail.store(t+1);return n;
}
static void queueMidi(Transfer& t,int fd){
 auto u=t.urb();memset(u,0,sizeof(*u));u->type=USBDEVFS_URB_TYPE_BULK;
 u->endpoint=0x83;u->usercontext=&t;u->buffer=t.samples;u->buffer_length=512;
 if(ioctl(fd,USBDEVFS_SUBMITURB,u)<0)midiErr=-errno;else t.pending=true;
}

API(stream)(JNIEnv* env,jclass,int fd,int ch,int mask,int n,jboolean useMidi)->jstring{
 if(ch<0||ch>=4||mask<1||mask>15||n<8||n>24)return env->NewStringUTF("Route");
 array<Transfer,2> midi;array<Transfer,4> ins;array<Transfer,10> outs;
 string failure;
 try{
 if(useMidi)for(auto& t:midi)queueMidi(t,fd);
 for(auto& t:ins){t.setup(true,n);t.submit(fd);}
 int silent=0;
 while(!stopNow){
 pollfd p{fd,POLLOUT,0};int ready=poll(&p,1,150);
 if(ready<0&&errno==EINTR)continue;
 if(ready<=0){if(++silent>8)throw runtime_error("USB timeout");continue;}
 usbdevfs_urb* u=nullptr;
 if(ioctl(fd,USBDEVFS_REAPURBNDELAY,&u)<0){if(errno==EAGAIN||errno==EINTR)continue;throw runtime_error(strerror(errno));}
 silent=0;
 auto t=(Transfer*)u->usercontext;t->pending=false;
 if(u->endpoint==0x83){
 if(u->status){midiErr=u->status;continue;}
 int size=u->actual_length;unsigned head=mHead.load();
 if(size>0&&size<=512&&head-mTail.load()<64){
 auto& msg=fifo[head%64];memcpy(msg.bytes,u->buffer,size);msg.size=size;mHead.store(head+1);
 }
 queueMidi(*t,fd);continue;
 }
 if(u->status)throw runtime_error(string("ISO: ")+strerror(-u->status));
 if(u->endpoint==1){errors+=u->error_count;continue;}
 auto it=find_if(outs.begin(),outs.end(),[](auto& o){return !o.pending;});
 if(it==outs.end())throw runtime_error("USB OUT stalled");
 process(*t,*it,n,ch,mask);
 t->setup(true,n);t->submit(fd);it->submit(fd);
 if(!packets&&errors>2000)throw runtime_error("USB IN: no frames");
 }
 }catch(const exception& e){failure=e.what();}catch(...){failure="DSP error";}
 live=false;
 for(auto& t:midi)if(t.pending)ioctl(fd,USBDEVFS_DISCARDURB,t.urb());
 for(auto& t:ins)if(t.pending)ioctl(fd,USBDEVFS_DISCARDURB,t.urb());
 for(auto& t:outs)if(t.pending)ioctl(fd,USBDEVFS_DISCARDURB,t.urb());
 usbdevfs_urb* done;
 while(!ioctl(fd,USBDEVFS_REAPURBNDELAY,&done)){}
 return failure.empty()?nullptr:env->NewStringUTF(failure.c_str());
}
API(test)(JNIEnv* env,jclass,jbyteArray data)->jstring{
 try{
 string s(env->GetArrayLength(data),' ');
 env->GetByteArrayRegion(data,0,s.size(),(jbyte*)s.data());
 auto testAmp=nam::get_dsp(nlohmann::json::parse(s));
 testAmp->Reset(48000,512);
 float in[128]{},out[128]{},*ip=in,*op=out;
 for(int i=0;i<128;i++)in[i]=.1f*sinf(i*.04f);
 testAmp->process(&ip,&op,128);
 float peak=0;for(float v:out){if(!isfinite(v))throw runtime_error("NAM: NaN");peak=max(peak,abs(v));}
 if(peak<=0)throw runtime_error("NAM: silence");
 Transfer source,dest;source.setup(true,8);
 for(int k=0;k<8;k++){
 source.urb()->iso_frame_desc[k].actual_length=72;
 for(int j=0;j<6;j++)for(int c=0;c<6;c++)source.samples[k*128+j*6+c]=1024*(c+1);
 }
 for(int ch=0;ch<4;ch++)for(int mask=1;mask<16;mask++){
 process(source,dest,8,ch,mask,true);
 if(dest.urb()->buffer_length!=384)throw runtime_error("USB size");
 for(int i=0;i<48*4;i++){
 int expected=(mask&(1<<(i%4)))?1024*(ch+1):0;
 if(abs((int)dest.samples[i]-expected)>1)throw runtime_error("USB channels");
 }}
 return nullptr;
 }catch(const exception& e){return env->NewStringUTF(e.what());}catch(...){return env->NewStringUTF("Test failed");}
}
