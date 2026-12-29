package com.musicsofter
import android.content.Context
import android.net.Uri
import android.media.MediaExtractor
import android.media.MediaCodec
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.*
object AudioLab{
 fun analyze(context:Context,uri:Uri,onMood:((DoubleArray)->Unit)?=null,onVector:((DoubleArray)->Unit)?=null):String{
 val ex=MediaExtractor();var decoder:MediaCodec?=null
 try{
 ex.setDataSource(context,uri,null)
 val index=(0 until ex.trackCount).firstOrNull{ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true}?:error("No audio")
 ex.selectTrack(index);val format=ex.getTrackFormat(index)
 val c=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!);decoder=c;c.configure(format,null,null,0);c.start()
 var rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE);var channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
 val pcm=FloatArray(30*192000);var encoding=2;var done=false;var inputDone=false;var frames=0L;var energy=0.0;var lowEnergy=0.0;var low=0.0;var peak=0.0;var window=0.0;var wn=0;val envelope=ArrayList<Double>();val info=MediaCodec.BufferInfo();val deadline=android.os.SystemClock.elapsedRealtime()+45000
 while(!done&&frames<rate*30L&&android.os.SystemClock.elapsedRealtime()<deadline){
 if(!inputDone){val i=c.dequeueInputBuffer(10000);if(i>=0){val buf=c.getInputBuffer(i)!!;buf.clear();val n=ex.readSampleData(buf,0);if(n<0){c.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true}else{c.queueInputBuffer(i,0,n,ex.sampleTime,0);ex.advance()}}}
 val o=c.dequeueOutputBuffer(info,10000)
 if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){val f=c.outputFormat;rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=if(f.containsKey("pcm-encoding"))f.getInteger("pcm-encoding") else 2}
 if(o>=0){val b=c.getOutputBuffer(o)!!;b.position(info.offset);b.limit(info.offset+info.size);b.order(ByteOrder.LITTLE_ENDIAN)
 require(encoding==2||encoding==4){"Unsupported PCM"}
 val bytes=if(encoding==4)4 else 2;val alpha=1-exp(-2*PI*150/rate)
 while(b.remaining()>=bytes*channels&&frames<rate*30L){var x=0.0;repeat(channels){x+=if(encoding==4)b.getFloat().toDouble() else b.getShort()/32768.0};x/=channels;if(frames<pcm.size)pcm[frames.toInt()]=x.toFloat();low+=alpha*(x-low);energy+=x*x;lowEnergy+=low*low;peak=max(peak,abs(x));window+=x*x;wn++;frames++;if(wn>=rate/100){envelope.add(sqrt(window/wn));window=0.0;wn=0}}
 done=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0;c.releaseOutputBuffer(o,false)}
 }
 require(frames>rate){"Too short"}
 val rms=sqrt(energy/frames);val bass=if(energy>1e-12)100*lowEnergy/energy else 0.0
 val onset=envelope.zipWithNext{a,b->max(0.0,b-a)};val mean=onset.average();var best=0.0;var lag=0
 if(onset.size>500&&mean>1e-6){for(k in 33..100){var xy=0.0;var xx=0.0;var yy=0.0;for(i in k until onset.size){val a=onset[i]-mean;val b=onset[i-k]-mean;xy+=a*b;xx+=a*a;yy+=b*b};val score=xy/sqrt(max(1e-12,xx*yy));if(score>best){best=score;lag=k}}}
 val tempo=if(best>0.25&&lag>0)(6000.0/lag).roundToInt().toString()+" уд/мин (приблизительно)" else "Не определён"
 val neural=try{MusicFeatures.analyze(context,pcm.copyOf(frames.toInt().coerceAtMost(pcm.size)),rate,onVector,onMood)}catch(e:Exception){"Ошибка нейроанализа: "+e.message}
 return "Обработано: "+(frames/rate)+" сек.\nТемп: "+tempo+"\nСредний уровень: "+(20*log10(max(rms,1e-9))).roundToInt()+" дБFS\nПиковый уровень: "+(20*log10(max(peak,1e-9))).roundToInt()+" дБFS\nДоля энергии низких частот (оценка): "+bass.roundToInt()+"%\n\nЭто измерения сигнала, не оценка настроения. Анализ локальный; файл не отправляется в сеть.\n\n"+neural
 }finally{try{decoder?.release()}finally{ex.release()}}
 }
}