package com.musicsofter
import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
object Mood {
 private val tasks=listOf("mood_happy","mood_sad","mood_aggressive","mood_relaxed","danceability")
 private val indices=intArrayOf(0,1,0,1,0)
 private val names=listOf("Позитив","Грусть","Агрессивность","Спокойствие","Танцевальность")
 fun analyze(c:Context,patches:Array<FloatArray>):DoubleArray=DoubleArray(5){i->
  val bytes=c.assets.open("mood/"+tasks[i]+".tflite").use{it.readBytes()}
  val model=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply{put(bytes);rewind()}
  Interpreter(model,Interpreter.Options().setNumThreads(1)).use{engine->
   patches.map{p->val out=Array(1){FloatArray(2)};engine.run(arrayOf(p),out);out[0][indices[i]].toDouble().also{require(it.isFinite()&&it in 0.0..1.0)}}.average()
  }
 }
 fun report(v:DoubleArray):String="Настроение • экспериментально\n"+names.indices.joinToString("\n"){names[it]+": "+String.format(Locale.US,"%.2f",v[it])}+"\nНапряжённость (эвристика): "+String.format(Locale.US,"%.2f",(v[2]+1-v[3])/2)+"\nОценки модели, не измеренные вероятности настроения."
}
