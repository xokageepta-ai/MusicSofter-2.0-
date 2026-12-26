package com.musicsofter
import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

object NeuralProbe {
 fun run(context:Context):String {
  val bytes=context.assets.open("music.tflite").use{it.readBytes()}
  val model=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply{put(bytes);rewind()}
  val start=System.nanoTime()
  Interpreter(model,Interpreter.Options().setNumThreads(2)).use { engine ->
   val input=engine.getInputTensor(0)
   val data=ByteBuffer.allocateDirect(input.numBytes()).order(ByteOrder.nativeOrder())
   val outputs=mutableMapOf<Int,Any>()
   for(i in 0 until engine.outputTensorCount) outputs[i]=ByteBuffer.allocateDirect(engine.getOutputTensor(i).numBytes()).order(ByteOrder.nativeOrder())
   engine.runForMultipleInputsOutputs(arrayOf<Any>(data),outputs)
   val report=StringBuilder("Нейросеть запущена\nВход: "+input.shape().joinToString(" × "))
   for((i,value) in outputs){
    val b=value as ByteBuffer
    b.rewind()
    while(b.remaining()>=4) check(b.float.isFinite()){"Некорректный результат"}
    report.append("\nВыход "+i+": "+engine.getOutputTensor(i).shape().joinToString(" × "))
   }
   report.append("\nВремя с инициализацией: "+((System.nanoTime()-start)/1000000)+" мс\nИскусственный сигнал, не анализ песни.")
   return report.toString()
  }
 }
}
