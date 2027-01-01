package com.musicsofter
import kotlin.math.*
import java.util.Locale
object PlaylistIdeas {
 private val whitespace = Regex("\\s+")
 fun identity(s:Song)=identity(s.title+" — "+s.artist)
 fun identity(s:String)=s.lowercase(Locale.ROOT).replace('ё','е').trim().replace(whitespace," ")
 data class Track(val song:Song,val v:DoubleArray,val mood:DoubleArray?)
 data class Idea(val name:String,val description:String,val tracks:List<Track>,val similarity:Double)
 private class Group(val tracks:MutableList<Track>,val sum:DoubleArray)
 private fun dot(a:DoubleArray,b:DoubleArray):Double{var s=0.0;for(i in a.indices)s+=a[i]*b[i];return s}
 fun build(input:List<Track>):List<Idea>{
  val groups=mutableListOf<Group>()
  for(t in input.distinctBy{identity(it.song)}.sortedBy{identity(it.song)}){
   var best:Group?=null;var score=0.64
   for(g in groups){
    val sound=dot(t.v,g.sum)/sqrt(dot(g.sum,g.sum)).coerceAtLeast(1e-9)
    if(sound<0.58)continue
    val ms=g.tracks.mapNotNull{it.mood}
    val tm=t.mood
    val combined=if(tm!=null&&ms.size>=3)0.85*sound+0.15*(1-tm.indices.map{i->abs(tm[i]-ms.map{it[i]}.average())}.average())else sound
    if(combined>score){best=g;score=combined}
   }
   if(best==null)groups.add(Group(mutableListOf(t),t.v.copyOf()))
   else{best.tracks.add(t);for(i in t.v.indices)best.sum[i]+=t.v[i]}
  }
  return groups.filter{it.tracks.size>=4}.map{g->
   val ms=g.tracks.mapNotNull{it.mood}
   val v=if(ms.size>=3&&ms.size*2>=g.tracks.size)DoubleArray(5){i->ms.map{it[i]}.average()}else null
   val baseName=when{v==null->"Похожее звучание";v[2]>=0.65->"На максималках";v[1]>=0.65->"Меланхолия";v[3]>=0.65&&v[4]>=0.65->"Спокойный грув";v[3]>=0.65->"На расслабоне";v[4]>=0.65->"В ритме";v[0]>=0.65->"На позитиве";else->"Свой вайб"}
   val genres=g.tracks.map{it.song.genre.trim().lowercase(Locale.ROOT)}.filter{it.isNotBlank()}.groupingBy{it}.eachCount().entries.sortedByDescending{it.value}
   val genre=genres.firstOrNull()?.takeIf{it.value*2>=g.tracks.size}?.key
   val name=baseName+(genre?.let{" • "+it}?:(" • "+g.tracks.maxByOrNull{dot(it.v,g.sum)}!!.song.artist))
   val desc=if(v==null)"Группа по звучанию; мало оценок настроения." else Mood.report(v)
   val norm=sqrt(dot(g.sum,g.sum)).coerceAtLeast(1e-9)
   Idea(name,desc,g.tracks.sortedByDescending{dot(it.v,g.sum)},g.tracks.map{dot(it.v,g.sum)/norm}.average())
  }.sortedByDescending{it.tracks.size}.take(30)
 }
}
