package studio.hanjul.writing

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONObject
import java.util.UUID

private fun Work.encode() = JSONObject().apply {
    paper?.let{put("paper",it.encode())}
    put("courseVersion",2); put("id",id); put("mode",mode.name); put("index",index)
    put("text",text); put("first",first); put("hints",hints); put("time",time)
    put("day",day); put("deadline",deadline); put("timed",timed)
    put("plan",plan); put("parent",parent)
    put("aiFirst",aiFirst); put("aiRevision",aiRevision); put("reviewedText",reviewedText)
    put("targetTitle",targetTitle);put("targetQuestion",targetQuestion);put("targetCue",targetCue);put("targetSkill",targetSkill)
    put("ignoredNotes",ignoredNotes);put("excluded",excluded);put("picks",picks); put("writing",writing); put("checked",checked)
}.toString()

private fun decode(s:String) = JSONObject(s).run {
    val mode=Mode.valueOf(getString("mode"))
    val position=optInt("index")
    val mapped=if(optInt("courseVersion")<2 && (mode==Mode.COURSE || mode==Mode.REPEAT)) oldPositions[position] else position
    Work(getString("id"),mode,mapped,optString("text"),
        if(isNull("first")) null else getString("first"),optInt("hints"),optLong("time"),
        if(isNull("day")) null else getLong("day"),optLong("deadline"),optBoolean("timed"),
        optString("plan"),optString("parent"),optString("picks"),optBoolean("writing",true),optBoolean("checked"),optString("aiFirst"),optString("aiRevision"),optString("reviewedText"),
        optString("targetTitle"),optString("targetQuestion"),optString("targetCue"),optString("targetSkill"),optBoolean("excluded"),
        optJSONObject("paper")?.let(Manuscript::decode),optInt("ignoredNotes"))
}

enum class Sheet { DAY, HINT, REMOVE, TIMER, GOAL, CONFIRM, AI_SETTINGS, SKILL, WORKSHOP }

class Studio(app:Application): AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("writing_v1",0)
    var darkPaper by mutableStateOf(prefs.getBoolean("darkPaper",false))
        private set
    var reduceMotion by mutableStateOf(prefs.getBoolean("reduceMotion",false))
        private set
    fun setMotionReduced(reduced:Boolean){
        reduceMotion=reduced
        prefs.edit().putBoolean("reduceMotion",reduced).apply()
    }
    var writingSize by mutableIntStateOf(prefs.getInt("writingSize",19).coerceIn(17,22))
        private set
    fun appearance(dark:Boolean){
        darkPaper=dark
        prefs.edit().putBoolean("darkPaper",dark).apply()
    }
    fun resizeText(size:Int){
        writingSize=size.coerceIn(17,22)
        prefs.edit().putInt("writingSize",writingSize).apply()
    }
    var displayName by mutableStateOf(prefs.getString("name","").orEmpty())
        private set
    fun rename(s:String){displayName=s.take(32);prefs.edit().putString("name",displayName).apply()}
    var goal by mutableIntStateOf(prefs.getInt("goal",1).coerceIn(1,5))
        private set
    var tab by mutableIntStateOf(0)
    var sheet by mutableStateOf<Sheet?>(null)
    var pickedDay by mutableLongStateOf(todayNumber())
    var pickedTopic by mutableIntStateOf(0)
    var active by mutableStateOf<String?>(null)
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    var today by mutableLongStateOf(todayNumber())
        private set
    private val entries = mutableStateMapOf<String,Work>()
    val progress by derivedStateOf { Progress(entries.values.toList(),today,goal) }
    val current:Work? get() = entries[active]
    val words=WordStore(app)
    val photos=PaperImages(app)
    private val vault=KeyVault(app)
    private val gemini=Gemini(vault)
    var keyReady by mutableStateOf(vault.exists())
        private set
    var modelName by mutableStateOf(prefs.getString("gemini_model","").orEmpty())
        private set
    var busy by mutableStateOf<String?>(null)
        private set
    var aiError by mutableStateOf("")
        private set
    var training by mutableStateOf(prefs.getString("training","adaptive").orEmpty())
        private set
    val coach by derivedStateOf { coaching(entries.values.toList(),today) }
    private val writes = mutableMapOf<String,Job>()

    var settings by mutableStateOf(false)
    var welcome by mutableStateOf(prefs.all.isEmpty() && !keyReady && words.records.isEmpty() && words.favorites.isEmpty())
        private set
    fun showWelcome(){welcome=true}
    fun closeWelcome(){
        welcome=false
        if(!prefs.contains("introduced"))prefs.edit().putBoolean("introduced",true).apply()
    }
    fun quickStart(diagnostic:Boolean){
        closeWelcome()
        settings=false
        tab=0
        if(diagnostic)start(Mode.ESSAY,diagnosticIndex,30) else choose(0)
    }

    init {
        prefs.all.filterKeys { it.startsWith("entry:") }.values.forEach { value ->
            runCatching { decode(value as String) }.onFailure { android.util.Log.w("HanJul", "Could not load entry", it) }.getOrNull()?.let { entries[it.id]=it }
        }
        if(!welcome)closeWelcome()
        val keep=entries.values.flatMap{it.paper?.pages.orEmpty()}.map{it.id}.toSet()
        viewModelScope.launch(Dispatchers.IO){photos.cleanup(keep)}
        tick()
    }

    fun track(value:String) {
        training=value
        prefs.edit().putString("training",value).apply()
    }
    fun openConnection(){aiError="";sheet=Sheet.AI_SETTINGS}
    fun configure(key:String,model:String) {
        if(busy!=null)return
        if(model.isNotBlank() && !model.removePrefix("models/").matches(Regex("gemini-[a-zA-Z0-9.\\-]{1,100}"))) {
            aiError="Укажи имя модели вида gemini-…";return
        }
        aiError=""
        busy="settings"
        viewModelScope.launch {
            try {
                if(key.isNotBlank()) withContext(Dispatchers.IO){vault.save(key.trim())}
                keyReady=vault.exists()
                modelName=model.trim();prefs.edit().putString("gemini_model",modelName).apply()
                sheet=null
            }catch(e:CancellationException){throw e}
            catch(e:Exception){aiError="Не удалось сохранить ключ. Проверь ввод и защищённое хранилище устройства."}
            finally{busy=null}
        }
    }
    fun removeKey(){
        if(busy!=null)return
        vault.clear()
        keyReady=false
        modelName=""
        prefs.edit().remove("gemini_model").apply()
        aiError=""
    }
    private fun launchAI(id:String,block:suspend ()->Unit){
        if(busy!=null)return
        if(!keyReady){sheet=Sheet.AI_SETTINGS;return}
        aiError="";busy=id
        viewModelScope.launch {
            try{block()}catch(e:CancellationException){throw e}
            catch(e:CoachFailure){aiError=e.message.orEmpty()}
            catch(e:java.io.IOException){aiError="Нет связи с Gemini. Текст сохранён. Попробуй позже."}
            catch(e:Exception){aiError="Не удалось проверить формат ответа Gemini. Повтори запрос."}
            finally{busy=null}
        }
    }
    fun analyze(w:Work,revision:Boolean){
        if(w.paper!=null && w.first==null)return
        val source=if(revision)w.text else w.first ?: w.text
        if(!hasKorean(source))return
        if(source.length>12000){aiError="Для проверки сократи текст до 12 000 символов.";return}
        launchAI(w.id){
            val prior=if(revision)w.learningReview() else null
            val past=if(w.essayTask())progress.all.filter{it.id!=w.id && it.time<w.time} else emptyList()
            val prompt=withContext(Dispatchers.Default){
                reviewPrompt(w,source,prior,if(past.isEmpty())emptySet() else wordHistory(past).errors.keys)
            }
            val response=gemini.generate(prompt,modelName,responseShape(w,prior))
            val raw=withContext(Dispatchers.Default){checkedReview(response,w,source,prior)}
            val latest=entries[w.id] ?: return@launchAI
            if(revision && (latest.text!=source || latest.ignoredNotes!=w.ignoredNotes || latest.aiFirst!=w.aiFirst)){aiError="Текст изменился. Проверь новую версию.";return@launchAI}
            if(!revision && (latest.first ?: latest.text)!=source)return@launchAI
            save(if(revision)latest.copy(aiRevision=raw,reviewedText=source) else latest.copy(aiFirst=raw))
        }
    }
    fun generate(skill:Skill,theme:String="",parent:String=""){
        val requestTab=tab; val requestSheet=sheet; val requestActive=active
        launchAI("generate"){
            val context=generationContext(skill,coach,progress.all)
            val raw=gemini.generate(targetPrompt(skill,theme)+" Учитывай уровень, тренируй указанную трудность и не повторяй темы avoid. Данные: "+context,modelName,responseShape(null))
            val task=parseTarget(raw)
            require(task.skill==skill)
            if(entries.values.any{it.question.trim()==task.question.trim()})throw CoachFailure("Gemini повторил тему. Попробуй другую.")
            // Keep task in journal even if user moved away during the request.
            val canOpen=active==requestActive && tab==requestTab && sheet==requestSheet
            addTarget(task,parent,canOpen)
        }
    }
    fun newPaper(topic:Int?=null){
        aiError=""
        val w=Work(UUID.randomUUID().toString(),Mode.ESSAY,index=topic ?: 0,parent="hand8",time=System.currentTimeMillis(),paper=Manuscript(step=if(topic==null)0 else 1))
        save(w)
        open(w.id)
    }
    fun updatePaper(w:Work,m:Manuscript,index:Int=w.index,reset:Boolean=false){
        if(w.paper==null || w.first!=null || current!=w || busy=="photo:"+w.id || busy=="read:"+w.id)return
        require(index in topics.indices && m.pages.size<=MAX_PAGES)
        val removed=w.paper.pages.filter{a->m.pages.none{b->a.id==b.id}}
        save(w.copy(index=index,paper=m,text=if(reset)"" else w.text,time=System.currentTimeMillis()))
        if(removed.isNotEmpty())viewModelScope.launch(Dispatchers.IO){removed.forEach{photos.file(it).delete()}}
        aiError=""
    }
    fun importPage(id:String,uri:android.net.Uri?,camera:String?=null){
        val old=entries[id] ?: return
        val m=old.paper ?: return
        if(busy!=null || m.step!=1 || old.first!=null || m.pages.size>=MAX_PAGES)return
        busy="photo:"+id;aiError=""
        viewModelScope.launch{
            try{
                val page=withContext(Dispatchers.IO){photos.ingest(uri,camera)}
                if(entries[id]!=old){withContext(Dispatchers.IO){photos.file(page).delete()};return@launch}
                save(old.copy(paper=m.copy(pages=m.pages+page),time=System.currentTimeMillis()))
            }catch(e:CancellationException){throw e}
            catch(e:CoachFailure){aiError=e.message.orEmpty()}
            catch(e:Exception){aiError="Снимок не открывается. Попробуй JPEG или сделай новое фото."}
            finally{busy=null}
        }
    }
    fun readPages(w:Work){
        val m=w.paper ?: return
        if(current!=w || w.first!=null || m.step!=1 || m.pages.isEmpty() || !m.validTask)return
        launchAI("read:"+w.id){
            val images=withContext(Dispatchers.IO){m.pages.map{photos.upload(it)}}
            if(entries[w.id]!=w)return@launchAI
            val raw=gemini.generate(transcriptionPrompt(m.grid,images.size),modelName,transcriptionShape(images.size),images)
            acceptPages(w,raw)
        }
    }
    internal fun acceptPages(snapshot:Work,raw:String){
        val m=snapshot.paper ?: return
        if(entries[snapshot.id]!=snapshot || snapshot.first!=null || m.step!=1)return
        val lines=parsePages(raw,m.pages.size)
        save(snapshot.copy(text=lines.joinToString(""),paper=m.copy(step=2,original=lines),time=System.currentTimeMillis()))
    }
    fun recheckPaper(){
        val w=current ?: return
        if(w.paper==null || !w.reviewing || busy!=null)return
        aiError=""
        save(w.copy(text=w.first ?: return,first=null,aiFirst="",aiRevision="",reviewedText="",
            ignoredNotes=0,excluded=false,time=System.currentTimeMillis()))
    }
    fun confirmPaper(){
        val w=current ?: return
        if(w.first==null && w.canConfirm())save(w.copy(first=w.text,time=System.currentTimeMillis()))
    }

    fun importText(text:String){
        if(!hasKorean(text) || text.length>12000)return
        closeWelcome();settings=false
        val work=Work(UUID.randomUUID().toString(),Mode.FREE,text=text,time=System.currentTimeMillis())
        save(work)
        open(work.id)
    }
    fun transfer(w:Work){
        val f=w.firstReview() ?: return
        addTarget(Target("Новая тема · "+f.focus.label,f.challenge,f.cue,f.focus),w.id,true)
    }
    fun addTarget(task:Target,parent:String="",openNow:Boolean=true){
        val draft=entries.values.firstOrNull{it.mode==Mode.TARGET && !it.submitted && it.parent==parent && it.targetQuestion==task.question}
        if(draft!=null){if(openNow)open(draft.id);return}
        val w=Work(UUID.randomUUID().toString(),Mode.TARGET,time=System.currentTimeMillis(),parent=parent,
            hints=if(parent.startsWith("lab7:"))1 else 0,targetTitle=task.title,targetQuestion=task.question,targetCue=task.cue,targetSkill=task.skill.name)
        save(w)
        if(openNow)open(w.id)
    }
    fun daily(i:Int) { goal=i; prefs.edit().putInt("goal",i).apply() }
    fun tick() {
        now=System.currentTimeMillis()
        today=todayNumber()
        entries.values.filter { it.deadline>0 && it.deadline<=now }.forEach { save(it.expire(now)) }
    }
    fun open(id:String) { tick(); sheet=null; active=id }
    fun back() {
        flush()
        current?.takeIf { !it.hasContent || (it.paper==Manuscript() && it.index==0) }?.let { discard(it) }
        sheet=null
        active=null
    }
    fun start(mode:Mode, index:Int=0, minutes:Int=0, parent:String="") {
        tick()
        val duration=if(mode==Mode.COURSE) lessons[index].timer else minutes
        val old = entries.values.firstOrNull { !it.submitted && it.mode==mode &&
            it.index==index && it.parent==parent && it.timed==(duration>0) }
        if(old!=null) { open(old.id);return }
        val w=Work(UUID.randomUUID().toString(),mode,index,time=now,
            deadline=if(duration>0) now+duration*60000L else 0,timed=duration>0,parent=parent,writing=mode!=Mode.COURSE || index !in drills)
        entries[w.id]=w
        if(w.timed) save(w)
        open(w.id)
    }
    fun practice(job:Work) = start(Mode.REPEAT,job.index,parent=job.id)
    var skillPick by mutableStateOf(Skill.LOGIC)
    var skillParent by mutableStateOf("")
    var chosen by mutableIntStateOf(0)
    var chapter by mutableIntStateOf(-1)
    fun choose(index:Int) {
        val old=progress.all.firstOrNull{it.mode==Mode.COURSE && it.index==index && !it.submitted}
        if(old!=null) open(old.id)
        else if(lessons[index].timer>0) { chosen=index;sheet=Sheet.CONFIRM }
        else start(Mode.COURSE,index)
    }
    fun continueToday()=resumeHome()
    fun resumeHome() {
        val p=progress
        when (p.home) {
            HomeState.DRAFT -> open(p.draft!!.id)
            HomeState.REPEAT -> practice(p.due!!)
            HomeState.DONE -> open(p.finished.first { it.day==today }.id)
            HomeState.GRADUATE -> tab=2
            else -> choose(p.next ?: 0)
        }
    }
    private fun persist(w:Work) {
        val key="entry:"+w.id
        if(w.hasContent) prefs.edit().putString(key,w.encode()).apply()
        else prefs.edit().remove(key).apply()
    }
    fun save(w:Work,slow:Boolean=false) {
        writes.remove(w.id)?.cancel()
        entries[w.id]=w
        if(slow) writes[w.id]=viewModelScope.launch {
            delay(320)
            persist(w)
            writes.remove(w.id)
        } else persist(w)
    }
    fun flush() {
        writes.keys.toList().forEach { id ->
            writes.remove(id)?.cancel()
            entries[id]?.let { persist(it) }
        }
    }
    fun edit(value:String,plan:Boolean=false) {
        val w=current ?: return
        val at=System.currentTimeMillis()
        if(w.submitted) return
        if(w.expire(at)!=w) { tick();return }
        save(if(plan) w.copy(plan=value,time=at) else w.copy(text=value,time=at),true)
    }
    fun review() {
        tick()
        val w=current ?: return
        if(w.paper==null && w.first==null && hasKorean(w.text))
            save(w.copy(first=w.text,time=now,deadline=0))
    }
    fun finish() {
        tick()
        val w=current ?: return
        if(w.reviewing) save(w.finish(today,now))
    }
    fun discard(w:Work) {
        writes.remove(w.id)?.cancel()
        val old=entries.remove(w.id)
        old?.paper?.pages?.let{pages->viewModelScope.launch(Dispatchers.IO){pages.forEach{photos.file(it).delete()}}}
        prefs.edit().remove("entry:"+w.id).apply()
        sheet=null
        if(active==w.id) active=null
    }
}
