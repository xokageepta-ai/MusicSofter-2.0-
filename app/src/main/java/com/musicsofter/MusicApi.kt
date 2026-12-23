package com.musicsofter
import org.json.*
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
data class Song(val id:String,val title:String,val artist:String,val genre:String)
data class MusicList(val kind:String,val title:String,val description:String,val songs:List<Song>,val error:String?=null)
data class Library(val uid:Long,val likes:List<Song>,val lists:List<MusicList>,val total:Int)
class MusicApi(private val token:String){
 private fun request(path:String,body:String?=null):Any{
 val c=URL("https://api.music.yandex.net/$path").openConnection() as HttpsURLConnection
 c.connectTimeout=20000;c.readTimeout=40000;c.instanceFollowRedirects=false
 c.setRequestProperty("Authorization","OAuth $token")
 try{if(body!=null){c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");c.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}}
 val code=c.responseCode;if(code !in 200..299)throw IllegalStateException("HTTP $code")
 return JSONObject(c.inputStream.bufferedReader().use{it.readText()}).get("result")
 }finally{c.disconnect()}
 }
 private fun objects(a:JSONArray)= (0 until a.length()).mapNotNull{a.optJSONObject(it)}
 private fun song(o:JSONObject):Song{
 val artists=objects(o.optJSONArray("artists")?:JSONArray()).map{it.optString("name")}.joinToString(", ")
 val album=o.optJSONArray("albums")?.optJSONObject(0)
 return Song(o.optString("id"),o.optString("title","Без названия"),artists,o.optString("genre",album?.optString("genre")?:""))
 }
 private fun ids(a:JSONArray)=objects(a).mapNotNull{val id=it.optString("id");val album=it.optString("albumId");if(id.isBlank())null else if(album.isNotBlank()&&album!="null")"$id:$album" else id}
 fun load(progress:(String)->Unit):Library{
 val uid=(request("account/status") as JSONObject).getJSONObject("account").getLong("uid")
 val raw=(request("users/$uid/likes/tracks") as JSONObject).getJSONObject("library").getJSONArray("tracks")
 val all=ids(raw);val likes=mutableListOf<Song>()
 for(batch in all.chunked(100)){val body="track-ids="+URLEncoder.encode(batch.joinToString(","),"UTF-8");likes+=objects(request("tracks",body) as JSONArray).map(::song);progress("Любимые треки: "+likes.size+" / "+raw.length())}
 val lists=objects(request("users/$uid/playlists/list") as JSONArray).mapIndexed{index,p->
 val kind=p.optString("kind");val title=p.optString("title");progress("Плейлист "+(index+1)+": "+title)
 try{val full=request("users/$uid/playlists/$kind") as JSONObject
 val tracks=objects(full.getJSONArray("tracks")).mapNotNull{it.optJSONObject("track")}.map(::song)
 val count=full.optInt("trackCount",tracks.size)
 MusicList(kind,title,full.optString("description",p.optString("description")),tracks,if(tracks.size<count)"Загружено не всё: "+tracks.size+" / "+count else null)
 }catch(e:Exception){MusicList(kind,title,p.optString("description"),emptyList(),e.message?:"Ошибка загрузки")}
 }
 return Library(uid,likes,lists,raw.length())
 }
}