package com.musicsofter
import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID
class IdeaDrafts(context:Context,uid:String){
 private val prefs=context.getSharedPreferences("idea_drafts_"+uid,0)
 data class Draft(val id:String,val name:String,val description:String,val members:Set<String>,val rejected:Set<String>,val approved:Set<String>)
 private fun set(a:JSONArray?):Set<String> = if(a==null)emptySet() else (0 until a.length()).map{a.getString(it)}.toSet()
 fun all():List<Draft> = prefs.all.mapNotNull{(id,value)->try{val j=JSONObject(value as String);Draft(id,j.getString("name"),j.getString("description"),set(j.optJSONArray("members")),set(j.optJSONArray("rejected")),set(j.optJSONArray("approved")))}catch(e:Exception){null}}
 fun match(members:Set<String>,used:Set<String>):Draft? = all().filter{it.id !in used}.map{d->d to (d.members.intersect(members).size.toDouble()/d.members.union(members).size.coerceAtLeast(1))}.filter{it.second>=0.5}.maxByOrNull{it.second}?.first
 fun save(d:Draft){prefs.edit().putString(d.id,JSONObject().put("name",d.name).put("description",d.description).put("members",JSONArray(d.members.toList())).put("rejected",JSONArray(d.rejected.toList())).put("approved",JSONArray(d.approved.toList())).toString()).apply()}
 fun fresh(name:String,description:String,members:Set<String>)=Draft(UUID.randomUUID().toString(),name,description,members,emptySet(),emptySet())
 fun delete(id:String){prefs.edit().remove(id).apply()}
}
