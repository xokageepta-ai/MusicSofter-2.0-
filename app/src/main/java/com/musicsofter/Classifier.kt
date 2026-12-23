package com.musicsofter
data class Track(val id:String,val title:String,val artist:String,val genre:String="")
data class Playlist(val name:String,val description:String,val tracks:List<Track>)
data class Match(val playlist:Playlist,val score:Int)
object Classifier {
 private fun words(s:String)=s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter{it.length>2}.toSet()
 fun rank(t:Track, playlists:List<Playlist>):List<Match> = playlists.filter{p->p.tracks.none{it.id==t.id}}.map { p ->
 val artist = t.artist.isNotBlank() && p.tracks.any{it.artist.equals(t.artist,true)}
 val genre = t.genre.isNotBlank() && p.tracks.any{it.genre.equals(t.genre,true)}
 val overlap = words(t.title+" "+t.genre).intersect(words(p.description)).size
 Match(p, ((if(artist) 55 else 0)+(if(genre) 20 else 0)+minOf(overlap*10,20)).coerceAtMost(95))
 }.sortedByDescending{it.score}
 fun automatic(matches:List<Match>):Match? = matches.firstOrNull()?.takeIf{it.score>=85 && it.score-(matches.getOrNull(1)?.score?:0)>=20}
}