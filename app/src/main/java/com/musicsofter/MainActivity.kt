package com.musicsofter
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.*
import android.text.InputType
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class MainActivity:Activity(){
 private lateinit var root:LinearLayout
 private lateinit var status:TextView
 private lateinit var token:EditText
 private fun text(s:String,size:Float=16f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(0,12,0,12)}
 private fun button(s:String, action:()->Unit)=Button(this).apply{text=s;setOnClickListener{action()}}
 private fun get(path:String,key:String):JSONObject{
 val c=URL("https://api.music.yandex.net/$path").openConnection() as HttpsURLConnection
 c.connectTimeout=15000;c.readTimeout=20000;c.instanceFollowRedirects=false
 c.setRequestProperty("Authorization","OAuth $key")
 try{check(c.responseCode==200){"HTTP "+c.responseCode};return JSONObject(c.inputStream.bufferedReader().use{it.readText()})}finally{c.disconnect()}
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
 root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,32,32,32);setBackgroundColor(Color.rgb(20,20,24))}
 setContentView(ScrollView(this).apply{addView(root)})
 root.addView(text("Music Softer 2.0",28f));root.addView(text("0.1 • Проверка подключения"))
 token=EditText(this).apply{hint="OAuth-токен Яндекс Музыки";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setSingleLine(true);isSaveEnabled=false};root.addView(token)
 status=text("Токен не сохраняется. Запросы только на чтение.");root.addView(status)
 root.addView(button("Подключиться и загрузить коллекцию"){load()})
 root.addView(button("Демонстрация сортировки"){demo()})
 }
 private fun load(){val key=token.text.toString().trim();if(key.isEmpty()){status.text="Введите токен";return};status.text="Загрузка…"
 Thread{try{val uid=get("account/status",key).getJSONObject("result").getJSONObject("account").getLong("uid")
 val likes=get("users/$uid/likes/tracks",key).getJSONObject("result").getJSONObject("library").getJSONArray("tracks")
 val lists=get("users/$uid/playlists/list",key).getJSONArray("result")
 val names=(0 until lists.length()).map{lists.getJSONObject(it).optString("title")}
 runOnUiThread{status.text="Подключение успешно\nЛюбимых треков: "+likes.length()+"\nПлейлистов: "+lists.length()+"\n\n"+names.joinToString("\n");token.text.clear()}
 }catch(e:Exception){runOnUiThread{status.text="Не удалось загрузить: "+e.javaClass.simpleName}}}.start()
 }
 private fun demo(){val t=Track("1","Night drive","Example artist","rock");val p=Playlist("Рок","rock drive",listOf(Track("2","Other","Example artist","rock")));val matches=Classifier.rank(t,listOf(p));status.text="Демо на вымышленных данных\n"+t.title+"\n"+matches.joinToString("\n"){it.playlist.name+": "+it.score+" баллов"}+"\nАвто: "+(Classifier.automatic(matches)?.playlist?.name?:"ручная проверка")+"\nНикакие плейлисты не изменены."}
}