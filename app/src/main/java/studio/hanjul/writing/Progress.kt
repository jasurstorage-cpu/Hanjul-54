package studio.hanjul.writing

import java.text.Normalizer
import java.time.LocalDate

enum class Mode { COURSE, REPEAT, ESSAY, FREE, TARGET }
data class Work(
    val id: String,
    val mode: Mode,
    val index: Int = 0,
    val text: String = "",
    val first: String? = null,
    val hints: Int = 0,
    val time: Long = 0,
    val day: Long? = null,
    val deadline: Long = 0,
    val timed: Boolean = false,
    val plan: String = "",
    val parent: String = "",
    val picks:String="", val writing:Boolean=true, val checked:Boolean=false,
    val aiFirst:String="", val aiRevision:String="", val reviewedText:String="",
    val targetTitle:String="", val targetQuestion:String="", val targetCue:String="", val targetSkill:String="", val excluded:Boolean=false,
    val paper:Manuscript?=null, val ignoredNotes:Int=0
) {
    val title get() = when(mode) {
        Mode.COURSE -> lessons[index].title
        Mode.REPEAT -> "Повторение · " + lessons[index].title.lowercase()
        Mode.ESSAY -> if(paper==null)topics[index].title else "Рукопись · "+(paper.custom?.korean?.take(45)?.ifBlank{"Своё задание"} ?: topics[index].title)
        Mode.FREE -> "Свободное письмо"
        Mode.TARGET -> targetTitle
    }
    val question get() = when(mode) {
        Mode.COURSE -> lessons[index].question
        Mode.REPEAT -> lessons[index].transfer
        Mode.ESSAY -> essayTopic.korean
        Mode.FREE -> "자유 쓰기"
        Mode.TARGET -> targetQuestion
    }
    val hasContent get() = paper!=null || text.isNotBlank() || plan.isNotBlank() || timed || first != null || picks.isNotEmpty() || mode==Mode.TARGET
    val submitted get() = day != null
    val reviewing get() = first != null && !submitted
    val assistance get() = hints > 0
    fun expire(now: Long): Work = if (deadline > 0 && now >= deadline && !submitted)
        copy(first=text,deadline=0,time=deadline) else this
    fun finish(today:Long, now:Long):Work =
        if (submitted || !hasKorean(text)) this else copy(first=first ?: text,day=today,time=now,deadline=0)
}

fun hasKorean(s:String) = Normalizer.normalize(s,Normalizer.Form.NFC).any { it in '가'..'힣' }
fun lengthOf(s:String):Int {
    val clean = Normalizer.normalize(s, Normalizer.Form.NFC).replace("\n","").replace("\r","")
    return clean.codePointCount(0,clean.length)
}
fun todayNumber() = LocalDate.now().toEpochDay()
fun monday(day:Long) = day - LocalDate.ofEpochDay(day).dayOfWeek.value + 1

enum class HomeState { DRAFT, REPEAT, DONE, FIRST, NEXT, GRADUATE }
class Progress(val all:List<Work>,val today:Long,val goal:Int) {
    val finished = all.filter { it.submitted }.sortedByDescending { it.time }
    val days = finished.groupingBy { it.day!! }.eachCount()
    val todayCount = days[today] ?: 0
    val draft = all.filter { !it.submitted && it.hasContent }.maxByOrNull { it.time }
    val course = finished.filter { it.mode==Mode.COURSE }.distinctBy { it.index }
    val next = lessons.indices.firstOrNull { i -> course.none { it.index==i } }
    val due = course.lastOrNull { job ->
        job.day!! < today && finished.none { it.parent==job.id && it.mode == Mode.REPEAT }
    }
    val streak:Int get() {
        var d = if(today in days) today else today - 1
        var count=0
        while(d in days) { count++; d-- }
        return count
    }
    val home = when {
        draft!=null -> HomeState.DRAFT
        due!=null -> HomeState.REPEAT
        todayCount>=goal -> HomeState.DONE
        finished.isEmpty() -> HomeState.FIRST
        next==null -> HomeState.GRADUATE
        else -> HomeState.NEXT
    }
}
