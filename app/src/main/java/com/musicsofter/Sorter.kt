package com.musicsofter
data class Rule(val list:MusicList,val description:String)
data class Candidate(val title:String,val score:Int,val reason:String)
data class Suggestion(val song:Song,val matches:List<Candidate>)
object Sorter{
 private val names=mapOf("rock" to "рок","rusrock" to "русский рок","alternative" to "альтернативный рок","metal" to "метал","pop" to "поп","ruspop" to "русская поп музыка","rap" to "рэп","rusrap" to "русский рэп","hip-hop" to "хип хоп","electronic" to "электронная музыка","dance" to "танцевальная музыка","techno" to "техно","local-indie" to "инди","indie" to "инди","punk" to "панк","hardrock" to "хард рок")
 fun genre(s:String)=names[s.lowercase()]?:s
 private fun norm(s:String)=s.lowercase().trim().replace(Regex("\\s+")," ")
 private fun identity(s:Song)=norm(s.title)+"|"+norm(s.artist)
 private fun artists(s:Song)=s.artist.split(",").map(::norm).filter{it.isNotBlank()}.toSet()
 private fun words(s:String)=norm(s).split(Regex("[^\\p{L}\\p{N}]+")).filter{it.length>=3}.toSet()
 private class Profile(val rule:Rule){
 val songs=rule.list.songs.distinctBy{identity(it)}
 val ids=rule.list.songs.map{it.id}.filter{it.isNotBlank()}.toSet()
 val keys=songs.map{identity(it)}.toSet()
 val artistSet=songs.flatMap{artists(it)}.toSet()
 val genres=songs.map{norm(it.genre)}.filter{it.isNotBlank()}.groupingBy{it}.eachCount()
 val description=words(rule.description+" "+rule.list.title)
 }
 fun analyze(songs:List<Song>,rules:List<Rule>):List<Suggestion>{
 val profiles=rules.map{Profile(it)}
 return songs.distinctBy{identity(it)}.map{s->
 val matches=profiles.mapNotNull{p->
 if(s.id in p.ids||identity(s) in p.keys)return@mapNotNull null
 val reasons=mutableListOf<String>();var score=0
 if(artists(s).any{it in p.artistSet}){score+=50;reasons.add("знакомый исполнитель")}
 val n=p.genres[norm(s.genre)]?:0
 if(n>0){score+=(10+30.0*n/p.songs.size.coerceAtLeast(1)).toInt();reasons.add("жанр: "+genre(s.genre))}
 val overlap=words(s.title+" "+s.genre+" "+genre(s.genre)).intersect(p.description)
 if(overlap.isNotEmpty()){score+=minOf(20,overlap.size*10);reasons.add("слова описания: "+overlap.joinToString(", "))}
 if(score<20)null else Candidate(p.rule.list.title,score.coerceAtMost(100),reasons.joinToString("; "))
 }.sortedByDescending{it.score}.take(5)
 Suggestion(s,matches)
 }.sortedByDescending{it.matches.firstOrNull()?.score?:0}
 }
}