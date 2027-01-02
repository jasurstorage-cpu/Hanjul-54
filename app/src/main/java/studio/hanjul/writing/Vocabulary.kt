package studio.hanjul.writing

import android.content.Context
import androidx.compose.runtime.*
import java.text.Normalizer
import org.json.JSONObject

data class Phrase(val ko:String,val ru:String,val example:String,val group:String,
    val simple:String="",val questions:List<String> = emptyList()) {
    val written get()=example.trimEnd('.').split(" ").takeLast(ko.count{it==' '}+1).joinToString(" ")
    fun recall(input:String)=canonical(input)==canonical(ko)
    fun occurs(text:String):Boolean {
        if(!text.contains(ko.substringBeforeLast(' ')))return false
        if(text.contains(ko) || (questions.isNotEmpty() && text.contains(written))) return true
        val root=ko.dropLast(1)
        return listOf("고","는","기","면","지","도록","며","므로","을").any{text.contains(root+it)} ||
            (ko.endsWith("하다") && listOf("해","한","할","했","합").any{text.contains(ko.dropLast(2)+it)})
    }
}
fun canonical(text:String)=Normalizer.normalize(text,Normalizer.Form.NFC).trim().trimEnd('.','。').trim().replace(Regex("\\s+")," ")
fun readGroup(raw:String):List<Phrase> {
    val lines=raw.lines()
    val header=lines.first().drop(1).split('|')
    return lines.drop(1).map {row->
        val a=row.split('|')
        Phrase(a[0],a[1],a[2],header[0],a.getOrElse(3){""},header.drop(1))
    }
}
val bank by lazy {builtInWords()}
private val wordIntervals=listOf(1,3,7,14,30)
data class Recall(val stage:Int=0,val due:Long=0,val started:Long=0,val lapses:Int=0){
    fun attempt(day:Long,correct:Boolean):Recall{
        if(!correct)return Recall(0,day+1,started.takeIf{it>0} ?: day,lapses+1)
        if(day<due)return this
        val next=if(started==0L)0 else (stage+1).coerceAtMost(4)
        return Recall(next,day+wordIntervals[next],started.takeIf{it>0} ?: day,lapses)
    }
    fun serialize()="$stage|$due|$started|$lapses"
    companion object {
        fun load(s:String):Recall?=runCatching {
            val a=s.split("|")
            Recall(a[0].toInt().coerceIn(0,4),a[1].toLong(),a[2].toLong(),a[3].toInt())
        }.getOrNull()
    }
}
data class Evidence(val work:Work,val text:String,val verified:Boolean=false)
data class WordHistory(val errors:Map<String,Pair<Work,Note>>,val corrections:List<Pair<Work,Note>>,
    val uses:Map<String,Evidence>,val extra:List<Phrase>,val transfers:Map<String,Evidence> = emptyMap())
private fun Work.topicKey()=question.filter{it.isLetterOrDigit()}.lowercase()
fun wordHistory(works:List<Work>):WordHistory{
    val errors=mutableMapOf<String,Pair<Work,Note>>()
    val corrections=mutableListOf<Pair<Work,Note>>()
    val uses=mutableMapOf<String,Evidence>()
    val cards=bank.associateBy{it.ko}.toMutableMap()
    val extra=mutableListOf<Phrase>()
    val ordered=works.filter{!it.excluded}.sortedByDescending{it.time}
    val reviews=ordered.associateBy({it.id},{it.learningReview()})
    ordered.forEach{w->
        val f=reviews[w.id] ?: return@forEach
        f.notes.filter{it.type=="error" && it.skill==Skill.WORDS}.forEach{n->
            val pair=w to n
            val matches=bank.filter{it.occurs(n.correction)}
            val custom=f.audit?.terms?.firstOrNull{it.example==n.correction}
            if(matches.isEmpty() && custom==null)corrections.add(pair)
            (matches+listOfNotNull(custom)).forEach{v->
                if(v.ko !in cards){cards[v.ko]=v;extra.add(v)}
                errors.putIfAbsent(v.ko,pair)
            }
        }
    }
    val transfers=mutableMapOf<String,Evidence>()
    val origins=errors.mapValues{it.value.first.topicKey()}
    for(w in ordered){
        if(!w.submitted || !w.essayTask() || w.assistance)continue
        val text=w.first ?: continue
        val f=reviews[w.id]
        val topic=w.topicKey()
        for((ko,v) in cards){
            val origin=errors[ko]?.first
            val eligible=origin!=null && origin.id!=w.id && w.time>origin.time &&
                topic.isNotEmpty() && topic!=origins[ko] && transfers[ko]?.verified!=true
            if(!eligible && uses[ko]?.verified==true)continue
            val quote=f?.audit?.uses?.get(ko)
            val found=when{
                quote!=null && text.contains(quote) && v.occurs(quote)->Evidence(w,quote,true)
                v.occurs(text)->Evidence(w,text.split('.','?','!','\n').firstOrNull{v.occurs(it)}?.trim() ?: ko)
                else->continue
            }
            if(ko !in uses || (found.verified && uses[ko]?.verified!=true))uses[ko]=found
            if(eligible && (ko !in transfers || found.verified))transfers[ko]=found
        }
    }
    return WordHistory(errors,corrections,uses,extra,transfers)
}
class WordStore(context:Context){
    private val prefs=context.getSharedPreferences("lexicon_v1",0)
    val records=mutableStateMapOf<String,Recall>()
    var favorites by mutableStateOf(prefs.getStringSet("saved",emptySet()).orEmpty().toSet())
        private set
    var current by mutableStateOf<Phrase?>(null)
    var blind by mutableStateOf(false)
    var filter by mutableStateOf("Все")
    var query by mutableStateOf("")
    var group by mutableStateOf("Все темы")
    init {
        for((k,v) in prefs.all) if(k.startsWith("card:") && v is String)Recall.load(v)?.let{records[k.drop(5)]=it}
    }
    fun star(ko:String){
        favorites=if(ko in favorites)favorites-ko else favorites+ko
        prefs.edit().putStringSet("saved",favorites).apply()
    }
    fun open(v:Phrase,test:Boolean=false){blind=test;current=v}
    fun record(v:Phrase,day:Long,correct:Boolean){
        val r=(records[v.ko] ?: Recall()).attempt(day,correct)
        records[v.ko]=r
        prefs.edit().putString("card:"+v.ko,r.serialize()).apply()
    }
}
fun dueList(cards:List<Phrase>,records:Map<String,Recall>,day:Long,errors:Set<String>)=
    cards.filter{(records[it.ko]?.due ?: Long.MAX_VALUE)<=day}
        .sortedWith(compareByDescending<Phrase>{it.ko in errors}.thenBy{records[it.ko]?.due})
fun WordStore.practiceNext(cards:List<Phrase>,day:Long,errors:Set<String>):Phrase? {
    val due=dueList(cards,records,day,errors)
    if(due.isNotEmpty())return due.first()
    return newPhrase(cards,records.keys,errors,favorites)
}
fun newPhrase(cards:List<Phrase>,seen:Set<String>,errors:Set<String>,favorites:Set<String>):Phrase?{
    val unseen=cards.filter{it.ko !in seen}
    val totals=cards.filter{it.ko in seen}.groupingBy{it.group}.eachCount()
    return unseen.firstOrNull{it.ko in errors} ?: unseen.firstOrNull{it.ko in favorites}
        ?: unseen.minByOrNull{totals[it.group] ?: 0}
}
fun phraseTask(v:Phrase,count:Int):Target{
    val topics=v.questions.drop(1)
    val prompts=listOf("Опиши случай из учёбы или работы.","Объясни одно последствие.","Предложи меру и объясни результат.","Сравни две ситуации и сделай вывод.")
    val question=if(count==0 || topics.isEmpty())"«"+v.ru+"»" else topics[(count-1)%topics.size]
    val cue=prompts[count%prompts.size]+" Напиши 1–2 предложения. Используй изученный оборот в естественной форме."
    return Target("Лексика · "+v.ru,question,cue,Skill.WORDS)
}
fun Studio.writePhrase(v:Phrase){
    val parent="lex:"+v.ko
    val previous=progress.all.filter{it.parent==parent}
    previous.firstOrNull{!it.submitted}?.let{open(it.id);return}
    addTarget(phraseTask(v,previous.size),parent)
}
fun parseTerms(j:JSONObject):List<Phrase>{
    val a=j.optJSONArray("terms") ?: return emptyList()
    return (0 until minOf(3,a.length())).mapNotNull{i->
        val row=a.optJSONObject(i) ?: return@mapNotNull null
        val ko=row.optString("ko").trim()
        val ru=row.optString("ru").trim()
        val ex=row.optString("example").trim()
        if(ko.length !in 3..50 || !ko.endsWith("다") || !ko.contains(' ') || !hasKorean(ko) ||
            ru.length !in 2..140 || !ru.any{it in 'а'..'я'} || ex.length !in 3..180 || !ex.contains(ko.substringBeforeLast(" ")))null
        else Phrase(ko,ru,ex,"Мои исправления")
    }
}
fun parseUsage(j:JSONObject,source:String):Map<String,String>{
    val arr=j.optJSONArray("uses") ?: return emptyMap()
    return buildMap{
        for(i in 0 until minOf(arr.length(),8)){
            val row=arr.optJSONObject(i) ?: continue
            val quote=row.optString("quote")
            val ko=row.optString("ko")
            if(quote.length in 2..400 && hasKorean(quote) && ko.length in 3..60 && source.contains(quote)
                && bank.any{it.ko==ko && it.occurs(quote)})put(ko,quote)
        }
    }
}
