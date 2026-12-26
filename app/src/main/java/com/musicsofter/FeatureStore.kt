package com.musicsofter
import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.security.MessageDigest
import java.util.Locale

class FeatureStore(context:Context,uid:String){
 private val prefs=context.getSharedPreferences("features_v11_"+uid,Context.MODE_PRIVATE)
 private fun key(id:String)=MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString(""){ "%02x".format(it.toInt() and 255) }
 private fun decode(raw:String?):Pair<String,DoubleArray>?=try{
  val o=JSONObject(raw?:error("missing"));val a=o.getJSONArray("v")
  require(a.length()==1280)
  val v=DoubleArray(1280){a.getDouble(it)}
  require(v.all{it.isFinite()})
  o.getString("name") to v
 }catch(e:Exception){null}
 fun get(id:String):DoubleArray?=decode(prefs.getString(key(id),null))?.second
 fun put(song:Song,v:DoubleArray){
  require(v.size==1280&&v.all{it.isFinite()})
  val a=JSONArray();v.forEach{a.put(it)}
  check(prefs.edit().putString(key(song.id),JSONObject().put("name",song.title+" — "+song.artist).put("v",a).toString()).commit())
 }
 fun summary(id:String):String=get(id)?.let{report(id,it)}?:"Вектор не сохранён"
 fun report(id:String,v:DoubleArray):String{
  val all=prefs.all
  val matches=all.entries.asSequence().filter{it.key!=key(id)}.mapNotNull{decode(it.value as? String)}.map{(name,other)->name to v.indices.sumOf{v[it]*other[it]}.coerceIn(-1.0,1.0)}.sortedByDescending{it.second}.take(10).toList()
  return "Локальная база: "+all.size+" треков\nВектор сохранён (1280 признаков).\n\nПохожие по звучанию:\n"+matches.joinToString("\n"){it.first+" • "+String.format(Locale.US,"%.3f",it.second)}.ifEmpty{"Проанализируй ещё один трек."}+"\n\nКосинусная близость: от -1 до 1, не вероятность совпадения настроения."
 }
}
