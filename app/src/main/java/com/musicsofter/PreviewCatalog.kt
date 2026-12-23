package com.musicsofter
import java.net.URL
import java.net.URLEncoder
import java.io.File
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject
import java.util.Locale
object PreviewCatalog{
 private fun norm(s:String)=s.lowercase(Locale.ROOT).replace('ё','е').replace(Regex("[^\\p{L}\\p{N}]"),"")
 fun find(song:Song, report:(String)->Unit):String?{
 val term=URLEncoder.encode(song.artist+" "+song.title,"UTF-8")
 for(country in listOf("us","kz")){
 val c=URL("https://itunes.apple.com/search?entity=song&limit=25&country="+country+"&term="+term).openConnection() as HttpsURLConnection
 c.connectTimeout=10000;c.readTimeout=15000;c.instanceFollowRedirects=false
 try{
 val http=c.responseCode;report(country+": HTTP "+http);if(http !in 200..299)continue
 val arr=JSONObject(c.inputStream.bufferedReader().use{it.readText()}).getJSONArray("results")
 report(country+": результатов "+arr.length())
 for(i in 0 until arr.length()){
 val o=arr.getJSONObject(i)
 if(i<5)report(o.optString("artistName")+" — "+o.optString("trackName")+" • превью: "+(o.optString("previewUrl").startsWith("https://")))
 if(norm(o.optString("trackName"))==norm(song.title)&&norm(o.optString("artistName"))==norm(song.artist)){
 report("Точное совпадение");val url=o.optString("previewUrl");if(url.startsWith("https://"))return url
 }
 }
 }finally{c.disconnect()}
 }
 return null
 }
 fun download(url:String,file:File){
 val u=URL(url);val host=u.host.lowercase(Locale.ROOT)
 require(u.protocol=="https"&&u.userInfo==null&&(host.endsWith(".apple.com")||host.endsWith(".mzstatic.com")))
 val c=u.openConnection() as HttpsURLConnection;c.connectTimeout=10000;c.readTimeout=15000;c.instanceFollowRedirects=false
 try{if(c.responseCode !in 200..299)throw IllegalStateException("Preview HTTP "+c.responseCode)
 c.inputStream.use{input->file.outputStream().use{out->val b=ByteArray(8192);var total=0;while(true){val n=input.read(b);if(n<0)break;total+=n;require(total<=8*1024*1024);out.write(b,0,n)}}}
 }finally{c.disconnect()}
 }
}