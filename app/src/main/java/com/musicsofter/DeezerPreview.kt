package com.musicsofter
import java.net.URL
import java.net.URLEncoder
import java.io.File
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject
import java.util.Locale
object DeezerPreview{
 private fun norm(s:String)=s.lowercase(Locale.ROOT).replace('ё','е').replace(Regex("[^\\p{L}\\p{N}]"),"")
 fun find(song:Song,report:(String)->Unit):String? {
 val queries=listOf(song.artist+" "+song.title,song.title+" "+song.artist,song.title,song.artist).map{it.trim()}.filter{it.isNotEmpty()}.distinct()
 for(q in queries){val found=search(song,report,q);if(found!=null)return found}
 return null
 }
 private fun search(song:Song,report:(String)->Unit,query:String):String?{
 val term=URLEncoder.encode(query,"UTF-8")
 val c=URL("https://api.deezer.com/search?limit=25&q="+term).openConnection() as HttpsURLConnection
 c.connectTimeout=10000;c.readTimeout=15000;c.instanceFollowRedirects=false
 try{
 val http=c.responseCode;report("Deezer HTTP "+http);if(http !in 200..299)error("Deezer HTTP "+http)
 val json=JSONObject(c.inputStream.bufferedReader().use{it.readText()})
 json.optJSONObject("error")?.let{error("Deezer API error "+it.optInt("code"))}
 val arr=json.optJSONArray("data")?:return null
 report("Найдено: "+arr.length())
 for(i in 0 until arr.length()){
 val o=arr.getJSONObject(i);val artist=o.optJSONObject("artist")?.optString("name").orEmpty();val title=o.optString("title");val url=o.optString("preview")
 if(i<5)report(artist+" — "+title+" • превью: "+url.startsWith("https://"))
 if(norm(artist)==norm(song.artist)&&norm(title)==norm(song.title)&&url.startsWith("https://"))return url
 }
 return null
 }finally{c.disconnect()}
 }
 fun download(url:String,file:File){
 val u=URL(url);val host=u.host.lowercase(Locale.ROOT)
 require(u.protocol=="https"&&u.userInfo==null&&(host.endsWith(".dzcdn.net")||host.endsWith(".deezer.com")))
 val c=u.openConnection() as HttpsURLConnection;c.connectTimeout=10000;c.readTimeout=15000;c.instanceFollowRedirects=false
 try{if(c.responseCode !in 200..299)throw IllegalStateException("Deezer preview HTTP "+c.responseCode)
 c.inputStream.use{input->file.outputStream().use{out->val b=ByteArray(8192);var total=0;while(true){val n=input.read(b);if(n<0)break;total+=n;require(total<=8*1024*1024);out.write(b,0,n)}}}
 }finally{c.disconnect()}
 }
}