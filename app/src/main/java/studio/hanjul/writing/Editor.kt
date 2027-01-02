package studio.hanjul.writing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*


@Composable private fun Input(w:Work,vm:Studio,plan:Boolean=false,requester:FocusRequester?=null) {
    val initial=if(plan) w.plan else w.text
    var value by remember(w.id,plan,w.reviewing) {
        mutableStateOf(TextFieldValue(initial,TextRange(initial.length)))
    }
    val title=if(plan) "План" else "Ответ"
    val c=paint
    BasicTextField(value=value,onValueChange={
        if(it.text!=value.text) vm.edit(it.text,plan)
        value=it
    },textStyle=TextStyle(color=c.ink,fontSize=if(plan)16.sp else vm.writingSize.sp,lineHeight=if(plan)25.sp else (vm.writingSize+12).sp),
        modifier=Modifier.fillMaxWidth().then(if(requester==null)Modifier else Modifier.focusRequester(requester)).semantics {contentDescription=title}
            .clip(RoundedCornerShape(17.dp)).background(c.page)
            .border(1.dp,c.hair,RoundedCornerShape(17.dp))
            .heightIn(min=if(plan)100.dp else if(w.mode==Mode.ESSAY || w.mode==Mode.COURSE && w.index>=80)250.dp else 164.dp)
            .padding(16.dp),
        cursorBrush=SolidColor(c.accent),
        decorationBox={ inner ->
            Box {
                if(value.text.isEmpty()) Label(if(plan)"Ключевые слова по каждому пункту…" else "Напиши по-корейски…",17,color=c.dim)
                inner()
            }
        })
}

@Composable fun Editor(vm:Studio,w:Work) {
    if(w.paper!=null && w.first==null){ManuscriptEditor(vm,w,w.paper);return}
    val lab=w.labIndex()?.let{labs[it]}
    if(lab!=null && !w.reviewing && !w.submitted){Builder(vm,w,lab);return}
    if(!w.writing && w.mode==Mode.COURSE && !w.submitted && !w.reviewing && w.index in drills) { Warmup(vm,w,drills.getValue(w.index));return }
    val c=paint
    val focus=LocalFocusManager.current
    val essay=w.mode==Mode.ESSAY
    val l=lessons.getOrNull(w.index) ?: lessons.first()
    val course=w.mode==Mode.COURSE
    val exam=course && (w.index%8==7 || w.index>=88)
    val large=course && l.min>0
    val scroll=rememberScrollState()
    val reviewed=remember(w.aiFirst,w.first){w.firstReview()}
    val hasRevision=w.aiRevision.isNotEmpty() && w.reviewedText==w.text
    val count=remember(w.text){lengthOf(w.text)}
    val inputFocus=remember{androidx.compose.ui.focus.FocusRequester()}
    var details by remember(w.id,w.reviewing){mutableStateOf(false)}
    LaunchedEffect(w.aiFirst,w.aiRevision){if(w.reviewing && w.aiFirst.isNotBlank()){focus.clearFocus();scroll.scrollTo(0)}}
    LaunchedEffect(w.reviewing,w.submitted) {
        focus.clearFocus()
        scroll.scrollTo(0)
    }
    Column(Modifier.widthIn(max=640.dp).fillMaxSize().padding(horizontal=16.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconButton(vm::back,Modifier.semantics { contentDescription="Назад" }) {Glyph("back")}
            Label(when {w.submitted -> "Моя работа";w.reviewing -> if(reviewed!=null)"Разбор ответа" else "Самопроверка";essay -> "Эссе · 쓰기 54"
                w.mode==Mode.COURSE -> "Урок "+num(w.index);else -> "Практика"},18,true,Modifier.weight(1f))
            if(w.deadline>0) ExamClock(vm,w.deadline)
            IconButton({vm.sheet=Sheet.REMOVE},Modifier.semantics { contentDescription="Удалить" }){Glyph("delete",19)}
        }
        if(w.essayTask() && !w.reviewing && !w.submitted){
            EssayDesk(vm,w)
            return@Column
        }
        if(course && !w.submitted)LessonStep(if(w.reviewing)3 else 2)
        Column(Modifier.weight(1f).paperEnter(w.reviewing to w.submitted).verticalScroll(scroll).padding(horizontal=4.dp)) {
            Gap(8)
            if(course) {
                Label("Глава "+(w.index/8+1)+" · "+chapters[w.index/8],14,true,color=c.dim)
                Gap(5)
            }
            Label(w.title,28,true)
            w.paper?.let{PaperArchive(vm,it)}
            if(course && !w.submitted && !w.reviewing) {
                Gap(12)
                if(exam) Label("Самостоятельная работа · без подсказок",14,true,color=c.accent)
                else Paper {
                    SectionTag("Как выполнить")
                    Gap(5); Label(l.theory,16);TechniqueCard(vm,w)
                }
                Gap(6)
                Label("Задание",15,true,color=c.accent)
            }
            Gap()
            if(w.reviewing && reviewed!=null)TextButton({details=!details}){Label(if(details)"Скрыть задание" else "Показать задание",15,true)}
            if(w.mode!=Mode.FREE && (!w.reviewing || reviewed==null || details)) {
                Label(w.question,19,true)
                Gap(8)
                if(essay) {
                    w.essayTopic.tasks.forEachIndexed {i,v->Label("${i+1}.  "+v,16);Gap(6)}
                    Label("Ответь на все три вопроса своими словами. Ориентир · 600–700 знаков.",14,color=c.dim)
                    Gap(10)
                    if(w.plan.isNotBlank()) { Label("План · "+w.plan,14,color=c.dim) }
                } else if(w.mode==Mode.TARGET) {
                    Label(w.targetCue,16,color=c.dim)
                } else if(w.mode==Mode.REPEAT) {
                    Label(when(w.index) {
                        16,17,18,19,20,21,22,23,25,26,30,32,33,34,35,36,37,38,39,50,54,65,72,78 -> l.cue
                        in 80..95 -> "Сформулируй тезис и обоснуй его в трёх фразах."
                        0 -> "Назови один плюс или минус электронных книг."
                        else -> "Примени навык «"+l.title+"» на новой теме. Напиши свой вариант по-корейски."
                    },16,color=c.dim)
                } else {
                    Label(l.cue,16,color=c.dim)
                    if(large) {
                        if(!w.reviewing && !w.submitted){
                            var show by remember { mutableStateOf(w.plan.isNotEmpty()) }
                            TextButton({show=!show}) {Label(if(show)"Скрыть план" else "+ Набросать план",16,true)}
                            if(show) Input(w,vm,true)
                        } else if(w.plan.isNotBlank()) Label("План · "+w.plan,14,color=c.dim)
                    }
                }
                Gap(14)
            }
            if(w.submitted) {
                AiReview(vm,w)
                Completed(vm,w)
            }else {
                if(w.reviewing) {
                    if(reviewed==null || details){
                    if(w.timed) {Label("Текст на момент сдачи зафиксирован. Изменения сохранятся отдельно.",15,true);Gap()}
                    Paper {
                        Label("Первая версия",14,true,color=c.accent)
                        Gap(8);Label(w.first.orEmpty().ifBlank {"Ответ не введён"},18)
                    }
                    Gap(14)
                    Label(when(w.mode) {
                        Mode.FREE,Mode.TARGET -> "Проверь окончания, частицы и смысл ответа."
                        Mode.ESSAY -> "На каждый вопрос есть ответ? Аргументы связаны с выводом? Проверь стиль и окончания."
                        else -> l.check
                    },18,true)
                    Gap(8)
                    val session=remember(w.parent){month.firstOrNull{it.key==w.parent}}
                    if(session!=null){
                        Label("Задача дня",14,true,color=c.accent)
                        Gap(4);Label(session.edit,16)
                        Gap(10)
                    }
                    if(course) {
                        if(exam) { Label(l.theory,15,color=c.dim);Gap(8) }
                        TechniqueCard(vm,w)
                        if(large) {
                            Label("Первая версия · "+lengthOf(w.first.orEmpty())+" знаков. Цель "+l.min+"–"+l.max+".",14,true)
                            Gap(8)
                        }
                        var shown by remember { mutableStateOf(w.hints==4) }
                        if(shown) Paper(Modifier.paperEnter(shown)) {
                            Label(if(large)"Пример фрагмента" else "Один из вариантов",14,true,color=c.accent);Gap(6);Label(l.example,17)
                        } else TextButton({ shown=true;vm.save(w.copy(hints=4)) }) {Label("Сравнить с примером",16,true)}
                    }
                    if(w.mode==Mode.TARGET && w.parent.startsWith("lex:")){
                        val ko=w.parent.removePrefix("lex:")
                        val card=remember(ko){bank.find{it.ko==ko}}
                        Paper{
                            Label("Выражение для этой практики",14,true,color=c.accent)
                            Label(ko,18,true)
                            if(card!=null){
                                Gap(5)
                                Label(if(card.occurs(w.first.orEmpty()))"Форма найдена. Проверь связь с остальной фразой." else "Знакомая форма не найдена. Проверь частицу и окончание. Возможны другие формы.",14)
                                Gap(6);Label(card.example,16)
                            }
                        }
                    }
                    if(lab!=null)LabReview(w,lab)
                    }
                    AiReview(vm,w)
                    if(reviewed!=null && !hasRevision)TextButton({inputFocus.requestFocus()}){Label("Исправить фрагмент",16,true)}
                    Gap(12)
                    Label("Твоя правка",20,true,serif=true);Gap(3)
                    Label("Исправь, если нужно, или оставь исходный текст.",14,color=c.dim);Gap(10)
                }
                Input(w,vm,requester=inputFocus)
                Gap(7)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Label(if(large) "${count} / ${l.max}" else if(essay) "${count} / 700 знаков" else "Знаков · "+count,13,color=c.dim)
                    Spacer(Modifier.weight(1f))
                    Label("Автосохранение",13,color=c.gold)
                }
                if(large && count !in l.min..l.max) {
                    Label(if(count<l.min) "До минимума ещё "+(l.min-count)+" зн." else "Сократи на "+(count-l.max)+" зн.",14,true)
                }
                if(course && !exam && !w.reviewing) {
                    TextButton({focus.clearFocus();vm.save(w.copy(hints=w.hints.coerceAtLeast(1)));vm.sheet=Sheet.HINT}){
                        Glyph("bulb",19);Gap(6);Label("Подсказка",16,true)
                    }
                }
                if(!hasKorean(w.text) && w.text.isNotBlank()) Label("В ответе нужна фраза на корейском.",14)
            }
            Gap(20)
        }
        if(!w.submitted) {
            Gap(7)
            Action(if(w.reviewing && hasRevision)"Завершить урок" else if(w.reviewing)"Сохранить работу" else if(w.timed)"Сдать эссе" else "К самопроверке",hasKorean(w.text) && (!large || !w.reviewing || count in l.min..l.max)) {
                focus.clearFocus()
                if(w.reviewing) vm.finish() else vm.review()
            }
            Gap(9)
        }
    }
}

@Composable private fun Completed(vm:Studio,w:Work){
    val ctx=LocalContext.current
    val p=vm.progress
    val first=w.first
    if(w.essayTask() && !w.assistance && !w.excluded){
        val matches by produceState<List<Pair<Phrase,Evidence>>>(emptyList(),p,w.id){
            value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){
                val history=wordHistory(p.all.filter{it.time<=w.time})
                (history.extra+bank).mapNotNull{v->
                    history.transfers[v.ko]?.takeIf{it.work.id==w.id}?.let{v to it}
                }
            }
        }
        if(matches.isNotEmpty()){
            Paper{
                Label("Из прошлых ошибок",17,true)
                matches.forEach{(v,e)->
                    Tile("pen",v.ko,if(e.verified)"Уместно по оценке Gemini" else "Совпадение по форме"){
                        vm.back();vm.tab=4;vm.words.open(v)
                    }
                }
            }
            Gap(12)
        }
    }
    if(first!=null && (first!=w.text || w.timed)){
        Paper {
            Label(if(w.timed)"На момент сдачи" else "До правки",14,true,color=paint.accent)
            Gap(8);Label(first.ifEmpty{"Без ответа"},17)
            if(w.timed)Label("Знаков · "+lengthOf(first),14)
        }
        Gap(12)
    }
    Paper {
        Label("Сохранено · "+dayName(w.day!!),14,true,color=paint.accent)
        Gap(10)
        androidx.compose.foundation.text.selection.SelectionContainer {Label(w.text,19)}
        Gap(10)
        Label("Знаков · "+lengthOf(w.text)+(if(w.assistance)"   /   С помощью" else "   /   Без подсказок"),14,color=paint.dim)
    }
    Row {
        TextButton({
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("한 줄 54",w.text))
            Toast.makeText(ctx,"Текст скопирован",Toast.LENGTH_SHORT).show()
        }) {Label("Копировать",15,true)}
        TextButton({
            val share=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,w.text)}
            ctx.startActivity(Intent.createChooser(share,"Поделиться текстом"))
        }){Label("Поделиться",15,true)}
    }
    Gap(12)
    w.labIndex()?.let{i->
        val lab=labs[i]
        Action("Без опоры на новой теме",secondary=true){
            vm.addTarget(Target("Перенос · "+lab.title,lab.transfer,lab.cue,lab.skill),w.id)
        }
        Gap(8)
    }
    if(w.mode==Mode.COURSE && !w.parent.startsWith("path7:")) {
        p.next?.let { next ->
            Action("Дальше · "+lessons[next].title) { vm.choose(next) }
            Gap(8)
        }
        Action("Попробовать на новой теме",secondary=true){vm.practice(w)}
        Gap(8)
    }
    Action("На главную",secondary=w.mode==Mode.COURSE){vm.back();vm.tab=0}
    Gap(12)
    Label("Сегодня завершено · "+p.todayCount+" из "+vm.goal,15,true)
}

@Composable private fun ExamClock(vm:Studio,deadline:Long){
    val seconds=((deadline-vm.now+999)/1000).coerceAtLeast(0)
    Label("%02d:%02d".format(seconds/60,seconds%60),18,true,color=paint.accent)
}
