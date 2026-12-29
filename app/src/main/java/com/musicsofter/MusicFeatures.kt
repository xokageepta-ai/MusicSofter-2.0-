package com.musicsofter
import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object MusicFeatures {
 private fun mel(h:Double)=if(h<1000) h/ (200.0/3) else 15+ln(h/1000)/(ln(6.4)/27)
 private fun hz(m:Double)=if(m<15) m*(200.0/3) else 1000*exp((m-15)*ln(6.4)/27)
 fun analyze(context:Context,pcm:FloatArray,rate:Int,onVector:((DoubleArray)->Unit)?=null,onMood:((DoubleArray)->Unit)?=null):String {
  val start=System.nanoTime()
  val samples=FloatArray((pcm.size.toLong()*16000/rate).toInt()){i->
   val a=i*rate.toDouble()/16000;val j=a.toInt().coerceAtMost(pcm.lastIndex)
   val f=a-j; (pcm[j]*(1-f)+pcm[min(j+1,pcm.lastIndex)]*f).toFloat()
  }
  val edges=DoubleArray(98){hz(mel(8000.0)*it/97)}
  val weights=Array(96){m->DoubleArray(257){k->
   val f=k*16000.0/512
   max(0.0,min((f-edges[m])/(edges[m+1]-edges[m]),(edges[m+2]-f)/(edges[m+2]-edges[m+1])))*2/(edges[m+2]-edges[m])
  }}
  val win=DoubleArray(512){0.5-0.5*cos(2*PI*it/511)}
  val cosines=Array(257){k->DoubleArray(512){j->cos(2*PI*k*j/512)}}
  val sines=Array(257){k->DoubleArray(512){j->sin(2*PI*k*j/512)}}
  val count=max(1,1+ceil((samples.size-256)/256.0).toInt())
  val bands=Array(count){i->
   val frame=DoubleArray(512){j->(samples.getOrNull(i*256+j-256)?:0f)*win[j]}
   val power=DoubleArray(257){k->var re=0.0;var im=0.0;for(j in 0 until 512){re+=frame[j]*cosines[k][j];im+=frame[j]*sines[k][j]};re*re+im*im}
   FloatArray(96){m->var v=0.0;for(k in 0..256)v+=power[k]*weights[m][k];log10(1+10000*v).toFloat()}
  }
  val patches=max(1,1+(count-128).coerceAtLeast(0)/62).coerceAtMost(64)
  val input=ByteBuffer.allocateDirect(64*128*96*4).order(ByteOrder.nativeOrder())
  for(p in 0 until 64)for(t in 0 until 128)for(m in 0 until 96)input.putFloat(bands.getOrNull(min(p,patches-1)*62+t)?.get(m)?:0f)
  input.rewind()
  val bytes=context.assets.open("music.tflite").use{it.readBytes()}
  val model=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply{put(bytes);rewind()}
  Interpreter(model,Interpreter.Options().setNumThreads(2)).use{engine->
   val out=mutableMapOf<Int,Any>()
   for(i in 0 until engine.outputTensorCount)out[i]=ByteBuffer.allocateDirect(engine.getOutputTensor(i).numBytes()).order(ByteOrder.nativeOrder())
   engine.runForMultipleInputsOutputs(arrayOf<Any>(input),out)
   val idx=(0 until engine.outputTensorCount).first{engine.getOutputTensor(it).shape().last()==1280}
   val b=out[idx] as ByteBuffer;b.rewind()
   val mean=DoubleArray(1280)
   val raw=Array(patches){FloatArray(1280){j->val v=b.float;check(v.isFinite());mean[j]+=v/patches;v}}
   val norm=sqrt(mean.sumOf{it*it});require(norm>1e-9);onVector?.invoke(DoubleArray(1280){mean[it]/norm})
   val mood=try{Mood.analyze(context,raw).also{onMood?.invoke(it)}.let{Mood.report(it)}}catch(e:Exception){"Ошибка оценки настроения: "+e.javaClass.simpleName}
   return mood+"\n\n"+"Discogs-EffNet • экспериментальный анализ\nФрагментов: "+patches+"\nПризнаков: 1280\nНорма вектора: "+String.format(java.util.Locale.US,"%.4f",norm)+"\nПервые 8 признаков: "+mean.take(8).joinToString(", "){String.format(java.util.Locale.US,"%.3f",it)}+"\nВремя: "+((System.nanoTime()-start)/1000000)+" мс\nОкно сверено на тестовых сигналах; полная обработка ещё проверяется."
  }
 }
}
