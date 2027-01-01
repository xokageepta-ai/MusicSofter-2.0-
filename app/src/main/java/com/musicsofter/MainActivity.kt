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
 private var backAction:(()->Unit)?=null
 @Suppress("DEPRECATION")
 override fun onBackPressed(){if(playbackDialog!=null){stopPreview();return};val back=backAction;if(back!=null){back();return};android.app.AlertDialog.Builder(this).setMessage("Выйти из приложения?").setNegativeButton("Отмена",null).setPositiveButton("Выйти"){_,_->finish()}.show()}
 private fun action(s:String,run:()->Unit)=Button(this).apply{if(s=="Назад"||s=="На главную"||s=="Отмена")backAction=run;text=s;isAllCaps=false;setTextColor(bg);background=shape(accent);setPadding(dp(12),dp(10),dp(12),dp(10));setOnClickListener{run()};layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)}}
 private var playbackGeneration=0
 private var player:android.media.MediaPlayer?=null
 private var previewFile:java.io.File?=null
 private var playbackDialog:android.app.Dialog?=null
 private fun stopPreview(){
  playbackGeneration++;player?.release();player=null;previewFile?.delete();previewFile=null
  val d=playbackDialog;playbackDialog=null;d?.dismiss()
 }
 private fun listen(song:Song){
  stopPreview()
  val gen=playbackGeneration
  val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8));setBackgroundColor(bg)}
  val status=label("Поиск аудиофрагмента…");body.addView(status)
  val seek=SeekBar(this);seek.isEnabled=false;body.addView(seek)
  val toggle=action("Пауза"){player?.let{if(it.isPlaying){it.pause()}else{if(it.currentPosition>=it.duration-100)it.seekTo(0);it.start()}}};toggle.isEnabled=false;body.addView(toggle)
  body.addView(action("Открыть в Яндекс Музыке"){try{startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://music.yandex.ru/track/"+android.net.Uri.encode(song.id))))}catch(e:Exception){status.text="Не удалось открыть ссылку"}})
  val dialog=android.app.AlertDialog.Builder(this).setTitle(song.title+" — "+song.artist).setView(body).setNegativeButton("Закрыть",null).create()
  playbackDialog=dialog;dialog.setOnDismissListener{if(gen==playbackGeneration)stopPreview()};dialog.show()
  val token=vault.read()
  Thread{var file:java.io.File?=null
   try{
    val api=token?.let{MusicApi(it)}
    val url=try{api?.preview(song.id)}catch(e:Exception){null}
    if(url!=null&&api!=null){file=java.io.File.createTempFile("listen_",".audio",cacheDir);api.downloadPreview(url,file)}
    else{val dz=DeezerPreview.find(song){};if(dz!=null){file=java.io.File.createTempFile("listen_",".mp3",cacheDir);DeezerPreview.download(dz,file)}}
    val ready=file;file=null
    runOnUiThread{
     if(gen!=playbackGeneration||isDestroyed){ready?.delete();return@runOnUiThread}
     if(ready==null){status.text="Превью недоступно. Можно открыть песню в Яндекс Музыке.";return@runOnUiThread}
     previewFile=ready
     try{
      val p=android.media.MediaPlayer();player=p
      p.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
      p.setDataSource(ready.absolutePath)
      p.setOnErrorListener{_,_,_->status.text="Ошибка воспроизведения";toggle.isEnabled=false;seek.isEnabled=false;true}
      p.setOnPreparedListener{
       if(gen==playbackGeneration){seek.max=p.duration;seek.isEnabled=true;toggle.isEnabled=true;p.start()
        val handler=android.os.Handler(mainLooper)
        val tick=object:Runnable{override fun run(){if(gen!=playbackGeneration||player!==p)return;try{seek.progress=p.currentPosition;status.text=(p.currentPosition/1000).toString()+" / "+p.duration/1000+" сек.";toggle.text=if(p.isPlaying)"Пауза" else "Воспроизвести";handler.postDelayed(this,250)}catch(e:Exception){}}};handler.post(tick)
       }
      }
      seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,v:Int,user:Boolean){if(user&&gen==playbackGeneration)p.seekTo(v)};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){}})
      p.prepareAsync()
     }catch(e:Exception){status.text="Ошибка проигрывателя: "+e.javaClass.simpleName;player?.release();player=null;previewFile?.delete();previewFile=null}
    }
   }catch(e:Exception){runOnUiThread{if(gen==playbackGeneration)status.text="Ошибка загрузки: "+e.javaClass.simpleName}}finally{file?.delete()}
  }.start()
 }
 private fun screen(title:String){backAction=null;stopPreview();root.removeAllViews();root.addView(label("Music Softer 2.0",26f).apply{setTypeface(null,Typeface.BOLD)});root.addView(label(title,18f))}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);vault=Vault(this);root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(16),dp(16),dp(16));setBackgroundColor(bg)}
 setContentView(ScrollView(this).apply{setBackgroundColor(bg);isFillViewport=true;addView(root)})
 home()
 }
 private fun home(){screen("0.20 • План сортировки");val lib=library
 if(lib!=null){root.addView(label("Любимые: "+lib.likes.size+" / "+lib.total+"   •   Плейлисты: "+lib.lists.size,20f));root.addView(action("Любимые треки"){songs("Любимые треки",lib.likes){home()}});root.addView(action("Плейлисты и настройки"){playlists(lib)});root.addView(action("Предварительная сортировка"){preview(lib)});root.addView(planButton(lib));root.addView(action("Массовый анализ"){batch(lib)});root.addView(action("Профили плейлистов"){profiles(lib)});root.addView(action("Предложить новые плейлисты"){ideas(lib)})}
 root.addView(action("Проверить нейросеть"){screen("Тест Discogs-EffNet");val status=label("Вычисление…");root.addView(status);root.addView(action("На главную"){home()});Thread{try{val report=NeuralProbe.run(this);runOnUiThread{status.text=report}}catch(e:Throwable){runOnUiThread{status.text="Ошибка: "+e.javaClass.simpleName+": "+e.message}}}.start()});root.addView(action("Анализ аудиофайла"){startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply{type="audio/*";addCategory(android.content.Intent.CATEGORY_OPENABLE)},42)});val saved=vault.read()
 if(saved!=null){root.addView(action("Синхронизировать коллекцию"){sync(saved)});root.addView(action("Выйти из аккаунта"){generation++;busy=false;vault.clear();library=null;home()})}
 else{val input=EditText(this).apply{hint="OAuth-токен";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;isSaveEnabled=false;setSingleLine(true)};root.addView(input);root.addView(action("Подключить Яндекс Музыку"){val key=input.text.toString().trim();if(key.isNotBlank()){(getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken,0);input.text.clear();sync(key)}})}
 root.addView(label("Только чтение. Настройки сортировки сохраняются на телефоне. Автоматическое изменение плейлистов пока отключено.",14f))
 }
 private fun sync(key:String){if(busy)return;busy=true;val g=++generation;screen("Синхронизация");val status=label("Подключение…");root.addView(status);root.addView(action("Отмена"){generation++;busy=false;home()})
 Thread{try{val result=MusicApi(key).load{msg->runOnUiThread{if(g==generation)status.text=msg}}
 runOnUiThread{if(g==generation){busy=false;library=result;if(!prefs.getBoolean(result.uid.toString()+"_auto_enabled_v17",false)){val edit=prefs.edit();result.lists.forEach{edit.putBoolean(result.uid.toString()+"_"+it.kind+"_enabled",true)};edit.putBoolean(result.uid.toString()+"_auto_enabled_v17",true).apply()};try{vault.save(key)}catch(e:Exception){Toast.makeText(this,"Не удалось сохранить токен",Toast.LENGTH_LONG).show()};home()}}
 }catch(e:Exception){runOnUiThread{if(g==generation){busy=false;status.text="Ошибка синхронизации: "+(if(e is IllegalStateException)e.message else e.javaClass.simpleName);root.addView(action("Назад"){home()})}}}}.start()
 }
 private fun playlists(lib:Library){screen("Плейлисты");root.addView(action("На главную"){home()});for(p in lib.lists){root.addView(action(lib.displayTitle(p)+" • "+p.songs.size+" треков"+(if(p.error!=null)" ⚠" else "")){details(lib,p)})}}
 private fun details(lib:Library,p:MusicList){screen(p.title);root.addView(action("Назад"){playlists(lib)});val key=lib.uid.toString()+"_"+p.kind
 val enabled=Switch(this).apply{text="Участвует в сортировке";setTextColor(Color.WHITE);isChecked=prefs.getBoolean(key+"_enabled",true);setOnCheckedChangeListener{_,v->prefs.edit().putBoolean(key+"_enabled",v).apply()}};root.addView(enabled)
 root.addView(label("Описание атмосферы (локальное)"));val desc=EditText(this).apply{setText(prefs.getString(key+"_desc",p.description));hint="Какие треки сюда подходят?"};root.addView(desc)
 root.addView(action("Сохранить описание"){prefs.edit().putString(key+"_desc",desc.text.toString()).apply();Toast.makeText(this,"Сохранено на телефоне",Toast.LENGTH_SHORT).show()})
 p.error?.let{root.addView(label(it))};root.addView(action("Посмотреть треки ("+p.songs.size+")"){songs(p.title,p.songs){details(lib,p)}})
 }
 private fun songs(title:String,items:List<Song>,back:()->Unit){screen(title);root.addView(action("Назад",back));val search=EditText(this).apply{hint="Поиск по названию или исполнителю";setSingleLine(true)};root.addView(search);val count=label("");root.addView(count);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
 var page=0
 fun render(){val q=search.text.toString().trim();val filtered=items.filter{it.title.contains(q,true)||it.artist.contains(q,true)};val maxPage=((filtered.size-1).coerceAtLeast(0))/50;page=page.coerceIn(0,maxPage);list.removeAllViews();count.text="Найдено: "+filtered.size+" • Страница "+(page+1)+" / "+(maxPage+1)
 for(s in filtered.drop(page*50).take(50)){list.addView(label(s.title+"\n"+s.artist+(if(s.genre.isNotBlank())" • "+Sorter.genre(s.genre) else ""),15f).apply{background=shape(panel);layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(5)};setPadding(dp(12),dp(8),dp(12),dp(8));setOnClickListener{onlineAudio(s,back)}})}
 if(page>0)list.addView(action("Предыдущая страница"){page--;render()});if(page<maxPage)list.addView(action("Следующая страница"){page++;render()})}
 search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){page=0;render()};override fun afterTextChanged(s:Editable?){} });render()
 }

 private fun activePlaylists(lib: Library) = lib.lists.filter {
  it.error == null && it.kind.isNotBlank() && prefs.getBoolean("${lib.uid}_${it.kind}_enabled", true)
 }

 private fun openPlan(lib: Library): SortPlan {
  val storage = getSharedPreferences("sort_plan_${lib.uid}", MODE_PRIVATE)
  return SortPlan(
   duplicateReleases = lib.duplicateReleases,
   read = { storage.getStringSet(it, emptySet()).orEmpty() },
   write = { kind, ids ->
    val edit = storage.edit()
    if (ids.isEmpty()) edit.remove(kind) else edit.putStringSet(kind, ids)
    edit.apply()
   }
  )
 }

 private fun planCheck(plan: SortPlan, playlist: MusicList, song: Song, caption: String) =
  CheckBox(this).apply {
   text = caption
   setTextColor(Color.WHITE)
   minHeight = dp(48)
   isChecked = plan.selected(playlist.kind, song)
   setOnCheckedChangeListener { _, checked -> plan.select(playlist.kind, song, checked) }
  }

 private fun planButton(lib: Library) = action("План сортировки") { showPlan(lib) }

 private fun showPlan(lib: Library) {
  screen("План сортировки")
  root.addView(action("На главную") { home() })
  val status = label("Проверяю состав плейлистов…")
  root.addView(status)
  val plan = openPlan(lib)
  val active = activePlaylists(lib)
  Thread {
   val groups = plan.groups(lib.likes, active)
   runOnUiThread {
    if (isDestroyed || status.parent != root) return@runOnUiThread
    status.text = if (groups.isEmpty()) {
     "Пока нечего добавить. Отметь треки в предварительной сортировке или в профилях плейлистов."
    } else {
     "К добавлению: ${groups.sumOf { it.songs.size }} • Плейлистов: ${groups.size}"
    }
    root.addView(label("План хранится на телефоне. Треки, которые уже есть в плейлисте, скрыты. Отключённые и не полностью загруженные плейлисты тоже скрыты.", 14f))
    for (group in groups) {
     val title = lib.displayTitle(group.playlist)
     root.addView(action("$title • ${group.songs.size}") { planDetails(lib, plan, group, title) })
    }
    root.addView(action("Предварительная сортировка") { preview(lib) })
    root.addView(action("Профили плейлистов") { profiles(lib) })
   }
  }.start()
 }

 private fun planDetails(lib: Library, plan: SortPlan, group: SortPlan.Group, title: String) {
  screen(title)
  root.addView(action("Назад") { showPlan(lib) })
  val songs = group.songs.toMutableList()
  val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
  root.addView(body)
  var page = 0
  fun render() {
   body.removeAllViews()
   val last = songs.lastIndex / 20
   page = page.coerceIn(0, last)
   body.addView(label("К добавлению: ${songs.size} • Страница ${page + 1} / ${last + 1}"))
   val visible = songs.drop(page * 20).take(20)
   val text = group.copy(songs = songs).copyText(title)
   // Keep the clipboard transaction well below Android's Binder size limit.
   val whole = text.length <= 100_000
   body.addView(action(if (whole) "Скопировать список со ссылками" else "Скопировать эту страницу") {
    val clip = if (whole) text else group.copy(songs = visible).copyText(title)
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(title, clip))
    Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show()
   })
   for (song in visible) {
    body.addView(action("▶ ${song.title} — ${song.artist}") { listen(song) })
    body.addView(action("Убрать из плана") {
     plan.select(group.playlist.kind, song, false)
     songs.remove(song)
     if (songs.isEmpty()) showPlan(lib) else render()
    }.apply { background = shape(panel); setTextColor(Color.WHITE) })
   }
   if (page > 0) body.addView(action("Предыдущая страница") { page--; render() })
   if (page < last) body.addView(action("Далее") { page++; render() })
  }
  render()
 }

 private fun preview(lib:Library){
 val rules=activePlaylists(lib).map{Rule(it,prefs.getString(lib.uid.toString()+"_"+it.kind+"_desc",it.description).orEmpty())}
 screen("Предварительная сортировка");root.addView(action("На главную"){home()})
 if(rules.isEmpty()){root.addView(label("Включи нужные плейлисты в настройках."));root.addView(action("Настроить плейлисты"){playlists(lib)});return}
 val status=label("Анализ…");root.addView(status);val gen=++generation
 Thread{val results=Sorter.analyze(lib.likes,rules);runOnUiThread{if(gen==generation&&status.parent==root){showResults(lib,results)}}}.start()
 }
 private fun showResults(lib:Library,results:List<Suggestion>){
 val plan=openPlan(lib)
 screen("Результаты анализа");root.addView(action("На главную"){home()})
 root.addView(label("Проанализировано: "+results.size+" • Сильные совпадения: "+results.count{it.matches.any{m->m.score>=75}}+" • Без предложений: "+results.count{it.matches.isEmpty()}))
 root.addView(label("Отметь плейлисты для каждого трека. Баллы — ориентир. Выбор сохраняется только на телефоне.",14f))
 root.addView(planButton(lib))
 val filter=Spinner(this);filter.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("Все предложения","Сильные совпадения","Требуют проверки","Без предложений"));root.addView(filter)
 val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(body);var page=0
 fun render(){val rows=results.filter{when(filter.selectedItemPosition){1->it.matches.any{m->m.score>=75};2->it.matches.isNotEmpty()&&it.matches.none{m->m.score>=75};3->it.matches.isEmpty();else->it.matches.isNotEmpty()}};body.removeAllViews();val max=((rows.size-1).coerceAtLeast(0))/20;page=page.coerceIn(0,max);body.addView(label("Найдено: "+rows.size+" • "+(page+1)+"/"+(max+1)))
 for (r in rows.drop(page*20).take(20)) {
  val card = LinearLayout(this).apply {
   orientation = LinearLayout.VERTICAL
   background = shape(panel)
   setPadding(dp(10), dp(6), dp(10), dp(6))
   layoutParams = LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(12) }
  }
  card.addView(action("▶ ${r.song.title} — ${r.song.artist}") { listen(r.song) })
  if (r.matches.isEmpty()) card.addView(label("Недостаточно данных"))
  for (m in r.matches) {
   card.addView(planCheck(plan, m.playlist, r.song,
    "${lib.displayTitle(m.playlist)} • ${m.score} баллов\n${m.reason}"))
  }
  body.addView(card)
 }
 if(page>0)body.addView(action("Назад по списку"){page--;render()});if(page<max)body.addView(action("Далее"){page++;render()})}
 filter.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(p:android.widget.AdapterView<*>?,v:View?,position:Int,id:Long){page=0;render()};override fun onNothingSelected(p:android.widget.AdapterView<*>?){} };render()
 }

 override fun onActivityResult(requestCode:Int,resultCode:Int,data:android.content.Intent?){super.onActivityResult(requestCode,resultCode,data)
 if(requestCode!=42||resultCode!=RESULT_OK)return
 val uri=data?.data?:return
 screen("Анализ звучания");val status=label("Декодирование аудио…");root.addView(status);root.addView(action("На главную"){home()})
 Thread{try{val report=AudioLab.analyze(this,uri);runOnUiThread{status.text=report}}catch(e:Exception){runOnUiThread{status.text="Ошибка анализа: "+e.javaClass.simpleName}}}.start()
 }

 private fun onlineAudio(song:Song,back:()->Unit){
 val token=vault.read()?:return
 val uid=library?.uid?.toString()?:return
 val store=FeatureStore(this,uid)
 screen(song.title+" — "+song.artist)
 val status=label("Проверка доступности аудиофрагмента…");root.addView(status);root.addView(action("Назад",back));root.addView(action("▶ Прослушать"){listen(song)})
 val cached=store.get(song.id)
 if(cached!=null&&store.mood(song.id)!=null){status.text=store.report(song.id,cached);return}
 val save:(DoubleArray)->Unit={store.put(song,it)}
 Thread{var file:java.io.File?=null
 try{val api=MusicApi(token);val url=api.preview(song.id)
 if(url==null){
 val dzLogs=mutableListOf<String>()
 val dz=try{DeezerPreview.find(song){dzLogs.add(it)}}catch(e:Exception){dzLogs.add("Deezer: "+e.javaClass.simpleName);null}
 if(dz!=null){file=java.io.File.createTempFile("deezer_",".mp3",cacheDir);DeezerPreview.download(dz,file);val report=AudioLab.analyze(this,android.net.Uri.fromFile(file),{store.putMood(song.id,it)},save);runOnUiThread{status.text="Источник: Deezer\n\n"+report+"\n\n"+store.summary(song.id,false)};return@Thread}
 runOnUiThread{status.text="Яндекс: превью не найдено.\n"+dzLogs.joinToString("\n")};return@Thread
 }
 if(url==null){val logs=mutableListOf<String>();val match=PreviewCatalog.find(song){logs.add(it)};if(match==null){runOnUiThread{status.text="Яндекс: превью не найдено.\n\n"+logs.joinToString("\n")};return@Thread};if(match!=null){file=java.io.File.createTempFile("preview_",".m4a",cacheDir);PreviewCatalog.download(match,file);val report=AudioLab.analyze(this,android.net.Uri.fromFile(file),{store.putMood(song.id,it)},save);runOnUiThread{status.text="Источник: iTunes • совпадение названия и исполнителя\n\n"+report};return@Thread}}
 if(url==null){runOnUiThread{status.text="Аудиопревью не найдено ни в Яндексе, ни в каталоге iTunes. Полная песня не запрашивалась."}}
 else{file=java.io.File.createTempFile("preview_",".audio",cacheDir);api.downloadPreview(url,file);val report=AudioLab.analyze(this,android.net.Uri.fromFile(file),{store.putMood(song.id,it)},save);runOnUiThread{status.text=report+"\n\n"+store.summary(song.id,false)}}
 }catch(e:Exception){runOnUiThread{status.text="Ошибка проверки: "+(if(e is IllegalStateException)e.message else e.javaClass.simpleName)}}finally{file?.delete()}
 }.start()
 }

 @Volatile private var batchStop=false
 @Volatile private var batchRunning=false
 override fun onStop(){stopPreview();super.onStop()}
 override fun onDestroy(){stopPreview();batchStop=true;super.onDestroy()}
 private fun batch(lib:Library){
  if(batchRunning){android.widget.Toast.makeText(this,"Анализ уже выполняется",android.widget.Toast.LENGTH_SHORT).show();return}
  val token=vault.read()?:return
  val store=FeatureStore(this,lib.uid.toString())
  val items=(activePlaylists(lib).flatMap{it.songs}+lib.likes).distinctBy{it.id}
  screen("Массовый анализ")
  val status=label("Всего: "+items.size+" • Сначала выбранные плейлисты")
  root.addView(status)
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=items.size};root.addView(progress)
  val start=action("Начать / продолжить"){}
  val pause=action("Пауза после текущего трека"){batchStop=true;status.text="Остановка после текущего трека…"}
  val back=action("На главную"){home()}
  val retry=action("Повторить недоступные и ошибки"){if(!batchRunning){store.retry();status.text="Неудачные попытки сброшены. Нажми продолжить."}};root.addView(start);root.addView(pause);root.addView(retry);root.addView(action("Недоступные треки"){if(!batchRunning){screen("Недоступные треки");root.addView(action("Назад"){batch(lib)});val result=label("Загрузка…");root.addView(result);Thread{val rows=items.mapNotNull{s->if(store.get(s.id)!=null&&store.mood(s.id)!=null)null else when(store.state(s.id)){"missing"->"Нет превью: "+s.title+" — "+s.artist;"error"->"Ошибка: "+s.title+" — "+s.artist;else->null}};runOnUiThread{result.text=rows.joinToString("\n").ifEmpty{"Нет неудачных попыток"}}}.start()}});root.addView(back);pause.isEnabled=false
  start.setOnClickListener{
   if(batchRunning)return@setOnClickListener
   batchRunning=true;batchStop=false;start.isEnabled=false;back.isEnabled=true;pause.isEnabled=true
   window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
   Thread{
    var saved=0;var updated=0;var skipped=0;var failed=0;var missing=0;var processed=0;var consecutive=0;var attempted=0;val started=android.os.SystemClock.elapsedRealtime();var lastError=""
    val api=MusicApi(token)
    try{
     for(song in items){
      if(batchStop)break
      if(store.get(song.id)!=null&&store.mood(song.id)!=null){skipped++;processed++;continue}
      when(store.state(song.id)){"missing"->{missing++;processed++;continue};"error"->{failed++;processed++;continue}}
      val existed=store.get(song.id)!=null
      attempted++
      runOnUiThread{status.text="Обработано: "+processed+"/"+items.size+"\nНовых: "+saved+" • Обновлено: "+updated+" • Из базы: "+skipped+" • Ошибок: "+failed+" • Нет превью: "+missing+"\nОсталось примерно: "+(((android.os.SystemClock.elapsedRealtime()-started)/1000.0/attempted)*(items.size-processed)/60).toInt()+" мин.\n"+song.title+" — "+song.artist;progress.progress=processed}
      var file:java.io.File?=null
      try{
       val url=try{api.preview(song.id)}catch(e:Exception){lastError="Яндекс: "+e.javaClass.simpleName;null}
       if(url!=null){file=java.io.File.createTempFile("batch_",".audio",cacheDir);api.downloadPreview(url,file)}
       else{val dz=DeezerPreview.find(song){};if(dz!=null){file=java.io.File.createTempFile("batch_",".mp3",cacheDir);DeezerPreview.download(dz,file)}}
       if(file!=null)AudioLab.analyze(this,android.net.Uri.fromFile(file),{store.putMood(song.id,it)}){store.put(song,it)}
       if(store.get(song.id)!=null&&store.mood(song.id)!=null){if(existed)updated++ else saved++;consecutive=0}else if(file==null){missing++;store.mark(song.id,"missing");consecutive=0}else{failed++;store.mark(song.id,"error");lastError="Ошибка декодирования / нейроанализа";consecutive++}
      }catch(e:Exception){failed++;consecutive++;lastError=e.message?.take(120)?:e.javaClass.simpleName;store.mark(song.id,"error")}finally{file?.delete()}
      processed++
      if(consecutive>=10){batchStop=true;break}
      if(!batchStop)Thread.sleep(750)
     }
    }finally{
     batchRunning=false
     runOnUiThread{window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);progress.progress=processed;status.text=(if(batchStop)"Пауза" else "Завершено")+"\nОбработано: "+processed+"/"+items.size+"\nНовых: "+saved+" • Обновлено: "+updated+" • Из базы: "+skipped+" • Ошибок: "+failed+" • Нет превью: "+missing+"\nПоследняя ошибка: "+lastError+(if(consecutive>=10)"\nОстановка: 10 неудач подряд. Проверь сеть." else "");start.isEnabled=true;back.isEnabled=true;pause.isEnabled=false}
    }
   }.start()
  }
 }
 private fun ideas(lib:Library){
  screen("Новые плейлисты")
  root.addView(action("На главную"){home()})
  val status=label("Поиск групп похожих песен…");root.addView(status)
  val target=root
  Thread{try{
   val store=FeatureStore(this,lib.uid.toString())
   val tracks=lib.likes.distinctBy{it.id}.mapNotNull{s->store.get(s.id)?.let{PlaylistIdeas.Track(s,it,store.mood(s.id))}}.distinctBy{PlaylistIdeas.identity(it.song)}
   val groups=PlaylistIdeas.build(tracks)
   val drafts=IdeaDrafts(this,lib.uid.toString())
   runOnUiThread{
    status.text="Уникальных проанализированных любимых: "+tracks.size+" / "+lib.likes.distinctBy{PlaylistIdeas.identity(it)}.size+"\nПредложений: "+groups.size+"\nМинимум 4 песни в группе. Только локальный предпросмотр."
    if(status.parent!=root)return@runOnUiThread
    val used=mutableSetOf<String>()
    groups.forEachIndexed{i,g->
     val ids=g.tracks.map{PlaylistIdeas.identity(it.song)}.toSet()
     val overlap=lib.lists.filter{it.error==null}.map{p->p.title to p.songs.map{PlaylistIdeas.identity(it)}.toSet().count{it in ids}}.maxByOrNull{it.second}
     val existing=drafts.match(ids,used);if(existing!=null)used.add(existing.id)
     val duplicate=overlap!=null&&overlap.second*10>=g.tracks.size*8
     val initial=existing?:drafts.fresh(g.name,g.description,ids)
     target.addView(action((i+1).toString()+". "+(if(duplicate)"Дополнить "+overlap!!.first else initial.name)+" • "+g.tracks.size+" треков"+(if(existing!=null)" • черновик" else "")){
      screen("Предложение плейлиста")
      root.addView(action("Назад"){ideas(lib)})
      val name=EditText(this).apply{setText(initial.name);hint="Название"};root.addView(name)
      val desc=EditText(this).apply{setText(initial.description);hint="Описание"};root.addView(desc)
      root.addView(label("Средняя близость к центру: "+String.format(java.util.Locale.US,"%.3f",g.similarity)+(if(overlap!=null&&overlap.second>0)"\nПересечение с "+overlap.first+": "+overlap.second+"/"+g.tracks.size else "")))
      val ordered=g.tracks.sortedBy{if(PlaylistIdeas.identity(it.song) in initial.approved)0 else if(PlaylistIdeas.identity(it.song) in initial.rejected)2 else 1}
      if(duplicate)root.addView(label("Похоже на существующий плейлист. Рекомендуем дополнить его вместо создания копии. Запись пока отключена."))
      val checks=ordered.map{t->val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL};val play=action("▶"){listen(t.song)};row.addView(play,LinearLayout.LayoutParams(dp(54),-2));val check=CheckBox(this).apply{text=t.song.title+" — "+t.song.artist;setTextColor(Color.WHITE);isChecked=PlaylistIdeas.identity(t.song) !in initial.rejected};row.addView(check,LinearLayout.LayoutParams(0,-2,1f));root.addView(row);check}
      fun saveDraft(){val rejected=initial.rejected.toMutableSet();val approved=initial.approved.toMutableSet();ordered.forEachIndexed{j,t->val id=PlaylistIdeas.identity(t.song);if(checks[j].isChecked){rejected.remove(id)}else{rejected.add(id);approved.remove(id)}};drafts.save(initial.copy(name=name.text.toString(),description=desc.text.toString(),members=ids,rejected=rejected,approved=approved))}
      checks.forEachIndexed{j,c->c.setOnCheckedChangeListener{_,checked->saveDraft()}}
      val watcher=object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){saveDraft()};override fun afterTextChanged(s:Editable?){}}
      name.addTextChangedListener(watcher);desc.addTextChangedListener(watcher)
      root.addView(action("Сохранить и одобрить выбранные"){saveDraft();val d=drafts.all().first{it.id==initial.id};drafts.save(d.copy(approved=d.approved+ordered.filterIndexed{j,_->checks[j].isChecked}.map{PlaylistIdeas.identity(it.song)}));Toast.makeText(this,"Решения сохранены",Toast.LENGTH_SHORT).show()})
      root.addView(action("Сбросить черновик"){drafts.delete(initial.id);ideas(lib)})
      root.addView(action("Скопировать предложение"){saveDraft();val selected=ordered.filterIndexed{j,_->checks[j].isChecked};val text=name.text.toString()+"\n"+desc.text+"\n\n"+selected.joinToString("\n"){it.song.title+" — "+it.song.artist};(getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Плейлист",text));Toast.makeText(this,"Скопировано",Toast.LENGTH_SHORT).show()})
     })
    }
   }
  }catch(e:Exception){runOnUiThread{status.text="Ошибка группировки: "+e.javaClass.simpleName}}}.start()
 }
 private fun profiles(lib: Library) {
  screen("Профили плейлистов")
  root.addView(action("На главную") { home() })
  root.addView(planButton(lib))
  val status = label("Расчёт…")
  root.addView(status)
  val active = activePlaylists(lib)
  if (active.isEmpty()) {
   status.text = "Включи плейлисты в настройках."
   return
  }
  val plan = openPlan(lib)
  Thread {
   try {
    val store = FeatureStore(this, lib.uid.toString())
    val likes = uniqueLikes(lib.likes)
    val vectors = (likes + active.flatMap { it.songs }).distinctBy { it.id }.mapNotNull { song ->
     store.get(song.id)?.let { song.id to it }
    }.toMap()
    val moods = vectors.keys.mapNotNull { id -> store.mood(id)?.let { id to it } }.toMap()
    val profiles = active.map { SoundProfile.build(it, likes, vectors, moods) }
    runOnUiThread {
     if (isDestroyed || status.parent != root) return@runOnUiThread
     status.text = "Отметь треки для плана сортировки. Выбор сохраняется только на телефоне."
     root.addView(label("Близость по звучанию: 40% средний профиль, 60% три ближайших трека. Если известно настроение, его вес — 15%. Порог: 0,55.", 14f))
     for (profile in profiles) {
      val p = profile.playlist
      root.addView(label("${lib.displayTitle(p)} • ${profile.analyzed}/${profile.total}", 18f)
       .apply { setTextColor(accent) })
      if (profile.analyzed < SoundProfile.MIN_TRACKS) {
       root.addView(label("Нужно проанализировать минимум 3 трека из плейлиста."))
      } else if (profile.matches.isEmpty()) {
       root.addView(label("Нет подходящих треков среди проанализированных."))
      }
      for ((song, score) in profile.matches) {
       val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
       row.addView(action("▶") { listen(song) }.apply {
        contentDescription = "Прослушать ${song.title}"
       }, LinearLayout.LayoutParams(dp(54), -2))
       val value = String.format(java.util.Locale("ru"), "%.3f", score)
       row.addView(planCheck(plan, p, song, "${song.title} — ${song.artist} • $value"),
        LinearLayout.LayoutParams(0, -2, 1f))
       root.addView(row)
      }
     }
    }
   } catch (e: Exception) {
    runOnUiThread { status.text = "Ошибка расчёта: " + e.javaClass.simpleName }
   }
  }.start()
 }
}
