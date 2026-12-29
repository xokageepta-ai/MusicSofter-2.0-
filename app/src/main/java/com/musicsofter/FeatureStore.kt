package com.musicsofter
import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

class FeatureStore(context:Context,uid:String){
 private val prefs=context.getSharedPreferences("features_v11_"+uid,Context.MODE_PRIVATE)
 private val db=database(context.applicationContext)
 private val account=uid
 companion object{
  @Volatile private var helper:SQLiteOpenHelper?=null
  @Synchronized private fun database(c:Context):SQLiteDatabase{
   if(helper==null)helper=object:SQLiteOpenHelper(c,"music_features.db",null,2){
    override fun onCreate(d:SQLiteDatabase){createMood(d);d.execSQL("CREATE TABLE features(account TEXT NOT NULL,k TEXT NOT NULL,name TEXT NOT NULL,v BLOB NOT NULL,PRIMARY KEY(account,k))");d.execSQL("CREATE TABLE attempts(account TEXT NOT NULL,k TEXT NOT NULL,state TEXT NOT NULL,PRIMARY KEY(account,k))")}
    override fun onUpgrade(d:SQLiteDatabase,old:Int,new:Int){if(old<2)createMood(d)}
    private fun createMood(d:SQLiteDatabase){d.execSQL("CREATE TABLE IF NOT EXISTS moods(account TEXT NOT NULL,k TEXT NOT NULL,v BLOB NOT NULL,PRIMARY KEY(account,k))")}
   }
   return helper!!.writableDatabase
  }
 }
 private fun key(id:String)=MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}
 private fun pack(v:DoubleArray)=ByteBuffer.allocate(5120).order(ByteOrder.LITTLE_ENDIAN).apply{v.forEach{putFloat(it.toFloat())}}.array()
 private fun unpack(b:ByteArray):DoubleArray{require(b.size==5120);val buf=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);return DoubleArray(1280){buf.float.toDouble()}}
 private fun insert(k:String,name:String,v:DoubleArray){require(v.size==1280&&v.all{it.isFinite()});check(db.insertWithOnConflict("features",null,ContentValues().apply{put("account",account);put("k",k);put("name",name);put("v",pack(v))},SQLiteDatabase.CONFLICT_REPLACE)>=0)}
 init{
  if(!prefs.getBoolean("_sqlite_migrated",false)){
   db.beginTransaction()
   try{for((k,raw) in prefs.all){if(raw !is String)continue;val o=JSONObject(raw);val a=o.getJSONArray("v");require(a.length()==1280);insert(k,o.getString("name"),DoubleArray(1280){a.getDouble(it)})};db.setTransactionSuccessful()}finally{db.endTransaction()}
   prefs.edit().putBoolean("_sqlite_migrated",true).commit()
  }
 }
 fun mood(id:String):DoubleArray?=db.rawQuery("SELECT v FROM moods WHERE account=? AND k=?",arrayOf(account,key(id))).use{if(it.moveToFirst()){val b=ByteBuffer.wrap(it.getBlob(0)).order(ByteOrder.LITTLE_ENDIAN);DoubleArray(5){b.double}}else null}
 fun putMood(id:String,v:DoubleArray){require(v.size==5&&v.all{it.isFinite()&&it in 0.0..1.0});val b=ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN);v.forEach{b.putDouble(it)};check(db.insertWithOnConflict("moods",null,ContentValues().apply{put("account",account);put("k",key(id));put("v",b.array())},SQLiteDatabase.CONFLICT_REPLACE)>=0)}
 fun get(id:String):DoubleArray?=db.rawQuery("SELECT v FROM features WHERE account=? AND k=?",arrayOf(account,key(id))).use{if(it.moveToFirst())unpack(it.getBlob(0)) else null}
 fun put(song:Song,v:DoubleArray){insert(key(song.id),song.title+" — "+song.artist,v);mark(song.id,"saved")}
 fun mark(id:String,state:String){db.insertWithOnConflict("attempts",null,ContentValues().apply{put("account",account);put("k",key(id));put("state",state)},SQLiteDatabase.CONFLICT_REPLACE)}
 fun state(id:String):String?=db.rawQuery("SELECT state FROM attempts WHERE account=? AND k=?",arrayOf(account,key(id))).use{if(it.moveToFirst())it.getString(0) else null}
 fun retry(){db.delete("attempts","account=? AND state!='saved'",arrayOf(account))}
 fun summary(id:String,includeMood:Boolean=true):String=get(id)?.let{report(id,it,includeMood)}?:"Вектор не сохранён"
 fun report(id:String,v:DoubleArray,includeMood:Boolean=true):String{
  val matches=mutableListOf<Pair<String,Double>>();var count=0
  db.rawQuery("SELECT k,name,v FROM features WHERE account=?",arrayOf(account)).use{while(it.moveToNext()){count++;if(it.getString(0)!=key(id)){val other=unpack(it.getBlob(2));matches.add(it.getString(1) to v.indices.sumOf{v[it]*other[it]}.coerceIn(-1.0,1.0))}}}
  return (if(includeMood)(mood(id)?.let{Mood.report(it)}?:"Настроение ещё не рассчитано.")+"\n\n" else "")+"Локальная база: "+count+" треков\nВектор сохранён (1280 признаков).\n\nПохожие по звучанию:\n"+matches.sortedByDescending{it.second}.distinctBy{PlaylistIdeas.identity(it.first)}.take(10).joinToString("\n"){it.first+" • "+String.format(Locale.US,"%.3f",it.second)}.ifEmpty{"Проанализируй ещё один трек."}+"\n\nКосинусная близость: от -1 до 1."
 }
}
