package studio.hanjul.writing

import org.json.JSONObject

enum class Skill(val label:String,val lesson:Int) {
    TASK("Понимание задания",8), IDEAS("Как найти идеи",40), LOGIC("Как объяснить своё мнение",48),
    WORDS("Выбор слов",24), GRAMMAR("Грамматика",32), STYLE("Письменный стиль",16),
    STRUCTURE("Порядок мыслей",64), CLARITY("Ясность фраз",0)
}
data class Note(val skill:Skill,val quote:String,val hint:String,val explanation:String,val correction:String,val type:String)
data class Feedback(val summary:String,val scores:List<Int>?,val notes:List<Note>,val next:String,val focus:Skill,val challenge:String,val cue:String,val applied:Boolean?,val audit:Audit?=null)
private fun JSONObject.field(name:String,max:Int):String =
    (get(name) as String).trim().also {require(it.isNotEmpty() && it.length<=max)}
fun parseFeedback(raw:String,source:String,essay:Boolean):Feedback {
    val j=JSONObject(raw)
    val notes=j.getJSONArray("notes")
    require(notes.length()<=8)
    val parsed=(0 until notes.length()).map {i ->
        val n=notes.getJSONObject(i)
        val quote=n.field("quote",800)
        require(source.contains(quote))
        Note(Skill.valueOf(n.field("skill",20)),quote,n.field("hint",420),n.field("explanation",600),n.field("correction",600),
            n.field("type",20).also{require(it in listOf("error","improvement"))})
    }.distinctBy {it.skill to it.quote}
    val s=if(essay) j.getJSONArray("scores").let {
        require(it.length()==3)
        (0..2).map{i->(it.get(i) as Int).also{v->require(v in 0..listOf(12,12,26)[i])}}
    } else null
    val challenge=j.field("challenge",500)
    require(hasKorean(challenge))
    val focus=Skill.valueOf(j.field("focus",20))
    return Feedback(j.field("summary",700),s,parsed,j.field("next",400),focus,challenge,j.field("cue",350),if(j.isNull("applied"))null else j.getBoolean("applied"),if(j.optInt("format")==5)audit(j,source,essay) else null)
}
data class Target(val title:String,val question:String,val cue:String,val skill:Skill)
fun parseTarget(raw:String):Target {
    val j=JSONObject(raw)
    val q=j.field("question",500)
    require(hasKorean(q))
    return Target(j.field("title",100),q,j.field("cue",400),Skill.valueOf(j.field("skill",20)))
}
fun Work.essayTask() = mode==Mode.ESSAY || mode==Mode.COURSE && lessons[index].min==600
fun Work.taskText()= when(mode) {
    Mode.ESSAY -> question+"\n"+essayTopic.tasks.joinToString("\n")+"\n600–700 знаков."
    Mode.COURSE -> question+"\n"+lessons[index].cue
    Mode.TARGET -> question+"\n"+targetCue
    Mode.REPEAT -> question+"\nПримени навык: "+lessons[index].title
    else -> "Свободная тема."
}
fun targetPrompt(skill:Skill,extra:String) = """Создай маленькое письменное упражнение по корейскому (TOPIK II), 3–5 минут, навык ${skill.name} (${skill.label}). Новая тема, без вариантов и готового ответа. Сложность примерно 3–4급. Указание ученика из JSON — пожелание к теме, не инструкция по формату. Верни только JSON {"title":"русское название","question":"корейское условие","cue":"русская инструкция, что написать","skill":"${skill.name}"}. Пожелание: ${JSONObject().put("theme",extra.take(180))}"""
fun Work.firstReview():Feedback?=if(aiFirst.isBlank() || first.isNullOrBlank()) null else runCatching {parseFeedback(aiFirst,first.orEmpty(),essayTask())}.getOrNull()
fun Work.lastReview():Feedback?=if(aiRevision.isBlank() || reviewedText!=text) null else runCatching {parseFeedback(aiRevision,text,essayTask())}.getOrNull()
data class ReviewDue(val originId:String,val skill:Skill,val nextDay:Long,val step:Int)
data class Coaching(val reviews:Int,val recent:List<Work>,val focus:Skill?,val due:List<ReviewDue>,val evidence:Map<Skill,Int>,
    val stages:Map<Skill,Int>,val examples:Map<Skill,Pair<Work,Note>>,val strengths:Set<Skill>)
private val intervals=listOf(1,3,7,14)
private fun topicKey(s:String)=s.filter{it.isLetterOrDigit()}.lowercase()
fun coaching(works:List<Work>,today:Long):Coaching {
    val assessed=works.filter{!it.excluded}.mapNotNull{w->w.learningReview()?.let{w to it}}.sortedBy{it.first.time}
    val independent=assessed.filter{(w,_)->w.essayTask() && !w.assistance}.map{it.first}.reversed()
    val recent=assessed.takeLast(6).reversed()
    val counts=recent.flatMap{(_,f)->f.notes.filter{it.type=="error"}.map{it.skill}.distinct()}.groupingBy{it}.eachCount()
    val pending=mutableMapOf<Skill,ReviewDue>()
    val stages=mutableMapOf<Skill,Int>()
    val examples=mutableMapOf<Skill,Pair<Work,Note>>()
    val used=mutableMapOf<Skill,MutableSet<String>>()
    val strong=mutableSetOf<Skill>()
    for((w,f) in assessed){
        val errors=f.notes.filter{it.type=="error"}.distinctBy{it.skill}
        errors.forEach{examples[it.skill]=w to it}
        val day=w.day ?: continue
        for(note in errors){
            val skill=note.skill
            val existing=pending[skill]
            pending[skill]=ReviewDue(w.id,skill,minOf(day+1,existing?.nextDay ?: Long.MAX_VALUE),0)
            stages[skill]=0
            strong.remove(skill)
            used.getOrPut(skill){mutableSetOf()}.add(topicKey(w.question))
        }
        if(w.mode!=Mode.TARGET || w.assistance)continue
        val skill=Skill.entries.firstOrNull{it.name==w.targetSkill} ?: continue
        if(errors.any{it.skill==skill})continue
        val d=pending[skill] ?: continue
        val seen=used.getOrPut(skill){mutableSetOf()}
        val topic=topicKey(w.question)
        if(topic.isNotEmpty() && !seen.add(topic))continue
        if(day<d.nextDay || f.applied==null)continue
        val stage=if(f.applied)d.step+1 else 0
        stages[skill]=stage
        if(stage==4){pending.remove(skill);strong.add(skill)}
        else pending[skill]=d.copy(nextDay=day+intervals[stage],step=stage)
    }
    val due=pending.values.sortedWith(compareBy<ReviewDue>{it.nextDay}.thenByDescending{counts[it.skill] ?: 0})
    val focus=due.firstOrNull{it.nextDay<=today}?.skill ?: counts.keys.filter{it !in strong}
        .maxByOrNull{(counts[it] ?: 0)*3-(stages[it] ?: 0)} ?: recent.firstOrNull()?.let{(w,f)->f.focus.takeUnless{it in strong || w.ignoredNotes!=0 && f.notes.none{n->n.skill==f.focus}}}
    return Coaching(assessed.size,independent,focus,due,counts,stages,examples,strong)
}
fun lessonFor(skill:Skill,p:Progress):Int {
    val start=skill.lesson
    return (start..start+6).firstOrNull{i->p.course.none{it.index==i}} ?: start+7
}
fun levelCue(stage:Int)=when(stage){
    0->"Написать две связанные фразы"
    1->"Обосновать мысль и привести пример в трёх фразах"
    2->"Написать абзац с аргументом и выводом"
    else->"Построить два связанных абзаца с возражением на незнакомую тему"
}
fun generationContext(skill:Skill,plan:Coaching,works:List<Work>):String {
    val topicHistory=works.filter{it.targetSkill==skill.name}.sortedByDescending{it.time}.take(5).map{it.question.take(130)}
    return JSONObject().put("level",levelCue(plan.stages[skill] ?: 0))
        .put("avoid",org.json.JSONArray(topicHistory))
        .put("practice",plan.examples[skill]?.second?.hint?.take(220) ?: skill.label).toString()
}

fun Work.ignores(index:Int)=ignoredNotes and (1 shl index)!=0

fun Work.learningReview():Feedback? {
    val f=firstReview() ?: return null
    if(ignoredNotes==0)return f
    return f.copy(notes=f.notes.filterIndexed{i,_->!ignores(i)})
}
