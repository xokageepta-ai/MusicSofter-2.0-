package com.musicsofter
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable

class MainActivity:Activity(){
 private val bg=Color.rgb(16,16,22)
 private val panel=Color.rgb(36,36,47)
 private val accent=Color.rgb(185,167,255)
 private lateinit var root:LinearLayout
 private lateinit var vault:Vault
 private var library:Library?=null
 private var busy=false
 private var generation=0
 private val prefs by lazy{getSharedPreferences("playlist_rules",0)}
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun shape(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(14).toFloat()}
 private fun label(s:String,size:Float=16f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(dp(4),dp(8),dp(4),dp(8))}
 private fun action(s:String,run:()->Unit)=Button(this).apply{text=s;isAllCaps=false;setTextColor(bg);background=shape(accent);setPadding(dp(12),dp(10),dp(12),dp(10));setOnClickListener{run()};layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)}}
 private fun screen(title:String){root.removeAllViews();root.addView(label("Music Softer 2.0",26f).apply{setTypeface(null,Typeface.BOLD)});root.addView(label(title,18f))}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);vault=Vault(this);root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(16),dp(16),dp(16));setBackgroundColor(bg)}
 setContentView(ScrollView(this).apply{setBackgroundColor(bg);isFillViewport=true;addView(root)})
 home()
 }
 private fun home(){screen("0.2 • Музыкальная коллекция");val lib=library
 if(lib!=null){root.addView(label("Любимые: "+lib.likes.size+" / "+lib.total+"   •   Плейлисты: "+lib.lists.size,20f));root.addView(action("Любимые треки"){songs("Любимые треки",lib.likes){home()}});root.addView(action("Плейлисты и настройки"){playlists(lib)})}
 val saved=vault.read()
 if(saved!=null){root.addView(action("Синхронизировать коллекцию"){sync(saved)});root.addView(action("Выйти из аккаунта"){generation++;busy=false;vault.clear();library=null;home()})}
 else{val input=EditText(this).apply{hint="OAuth-токен";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;isSaveEnabled=false;setSingleLine(true)};root.addView(input);root.addView(action("Подключить Яндекс Музыку"){val key=input.text.toString().trim();if(key.isNotBlank()){(getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken,0);input.text.clear();sync(key)}})}
 root.addView(label("Только чтение. Настройки сортировки сохраняются на телефоне. Автоматическое изменение плейлистов пока отключено.",14f))
 }
 private fun sync(key:String){if(busy)return;busy=true;val g=++generation;screen("Синхронизация");val status=label("Подключение…");root.addView(status);root.addView(action("Отмена"){generation++;busy=false;home()})
 Thread{try{val result=MusicApi(key).load{msg->runOnUiThread{if(g==generation)status.text=msg}}
 runOnUiThread{if(g==generation){busy=false;library=result;try{vault.save(key)}catch(e:Exception){Toast.makeText(this,"Не удалось сохранить токен",Toast.LENGTH_LONG).show()};home()}}
 }catch(e:Exception){runOnUiThread{if(g==generation){busy=false;status.text="Ошибка синхронизации: "+(if(e is IllegalStateException)e.message else e.javaClass.simpleName);root.addView(action("Назад"){home()})}}}}.start()
 }
 private fun playlists(lib:Library){screen("Плейлисты");root.addView(action("На главную"){home()});for(p in lib.lists){root.addView(action(p.title+" • "+p.songs.size+" треков"+(if(p.error!=null)" ⚠" else "")){details(lib,p)})}}
 private fun details(lib:Library,p:MusicList){screen(p.title);root.addView(action("Назад"){playlists(lib)});val key=lib.uid.toString()+"_"+p.kind
 val enabled=Switch(this).apply{text="Участвует в будущей сортировке";setTextColor(Color.WHITE);isChecked=prefs.getBoolean(key+"_enabled",false);setOnCheckedChangeListener{_,v->prefs.edit().putBoolean(key+"_enabled",v).apply()}};root.addView(enabled)
 root.addView(label("Описание атмосферы (локальное)"));val desc=EditText(this).apply{setText(prefs.getString(key+"_desc",p.description));hint="Какие треки сюда подходят?"};root.addView(desc)
 root.addView(action("Сохранить описание"){prefs.edit().putString(key+"_desc",desc.text.toString()).apply();Toast.makeText(this,"Сохранено на телефоне",Toast.LENGTH_SHORT).show()})
 p.error?.let{root.addView(label(it))};root.addView(action("Посмотреть треки ("+p.songs.size+")"){songs(p.title,p.songs){details(lib,p)}})
 }
 private fun songs(title:String,items:List<Song>,back:()->Unit){screen(title);root.addView(action("Назад",back));val search=EditText(this).apply{hint="Поиск по названию или исполнителю";setSingleLine(true)};root.addView(search);val count=label("");root.addView(count);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
 var page=0
 fun render(){val q=search.text.toString().trim();val filtered=items.filter{it.title.contains(q,true)||it.artist.contains(q,true)};val maxPage=((filtered.size-1).coerceAtLeast(0))/50;page=page.coerceIn(0,maxPage);list.removeAllViews();count.text="Найдено: "+filtered.size+" • Страница "+(page+1)+" / "+(maxPage+1)
 for(s in filtered.drop(page*50).take(50)){list.addView(label(s.title+"\n"+s.artist+(if(s.genre.isNotBlank())" • "+s.genre else ""),15f).apply{background=shape(panel);layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(5)};setPadding(dp(12),dp(8),dp(12),dp(8))})}
 if(page>0)list.addView(action("Предыдущая страница"){page--;render()});if(page<maxPage)list.addView(action("Следующая страница"){page++;render()})}
 search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){page=0;render()};override fun afterTextChanged(s:Editable?){} });render()
 }
}