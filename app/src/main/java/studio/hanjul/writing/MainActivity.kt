package studio.hanjul.writing

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.content.Intent
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

class MainActivity:ComponentActivity() {
    private val studio by viewModels<Studio> {
        viewModelFactory { initializer { Studio(application) } }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val style=SystemBarStyle.light(AndroidColor.TRANSPARENT,AndroidColor.TRANSPARENT)
        enableEdgeToEdge(style,style)
        if(savedInstanceState==null) importShared(intent)
        else savedInstanceState.getString("paperId")?.let{if(studio.progress.all.any{w->w.id==it && w.paper!=null})studio.open(it)}
        setContent { App(studio) }
    }
    override fun onSaveInstanceState(outState:Bundle){
        studio.current?.takeIf{it.paper!=null}?.let{outState.putString("paperId",it.id)}
        super.onSaveInstanceState(outState)
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        importShared(intent)
    }
    private fun importShared(incoming:Intent){
        if(incoming.action==Intent.ACTION_SEND && incoming.type=="text/plain"){
            val text=incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
            if(text.length in 1..12000 && hasKorean(text))studio.importText(text)
        }
    }
    override fun onResume() {super.onResume(); studio.tick()}
    override fun onPause() {studio.flush();super.onPause()}
}

@Composable fun App(vm:Studio) {
    val c=apricot
    val work=vm.current
    val p=if(work==null || vm.sheet==Sheet.DAY) vm.progress else null
    val scrolls=List(4) {rememberScrollState()}
    LaunchedEffect(vm.tab,vm.active) { if(vm.active==null && vm.tab==0) scrolls[0].scrollTo(0) }
    LaunchedEffect(vm) { while(true) {vm.tick();delay(if((vm.current?.deadline ?: 0)>0) 500L else 5000L)} }
    BackHandler(vm.sheet!=null || work!=null || vm.tab!=0) {
        when {vm.sheet!=null -> vm.sheet=null; work!=null -> vm.back();vm.tab==4 && vm.words.current!=null -> vm.words.current=null;else -> vm.tab=0}
    }
    CompositionLocalProvider(LocalPalette provides c) {
        MaterialTheme(colorScheme=lightColorScheme(primary=c.accent,onPrimary=Color.White,surface=c.paper,
            background=c.base,onSurface=c.ink,onBackground=c.ink,onSurfaceVariant=c.dim,outline=c.dim,
            secondaryContainer=c.soft,onSecondaryContainer=c.ink,surfaceContainer=c.paper)) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.base,c.base,c.paper.copy(alpha=.88f)))).safeDrawingPadding(),
                contentAlignment=Alignment.TopCenter) {
                if(work!=null) key(work.id) { Editor(vm,work) }
                else Column(Modifier.widthIn(max=620.dp).fillMaxSize()) {
                    if(vm.tab==4)Lexicon(vm,p!!,Modifier.weight(1f))
                    else if(vm.tab==3)Journal(vm,p!!,Modifier.weight(1f))
                    else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scrolls[vm.tab])
                        .padding(horizontal=20.dp,vertical=8.dp)) {
                        when(vm.tab) {
                            0 -> if(vm.training=="guided") Home(vm,p!!) else CoachHome(vm,p!!)
                            1 -> Course(vm,p!!)
                            2 -> WritePage(vm)
                            else -> Unit
                        }
                    }
                    DividerLine()
                    Row(Modifier.fillMaxWidth().background(c.paper.copy(.7f))) {
                        listOf("Сегодня","Курс","Писать","Тетрадь","Лексика").forEachIndexed { i,label ->
                            val chosen=vm.tab==i
                            val color=if(chosen) c.accent else c.dim
                            Column(Modifier.weight(1f).semantics{selected=chosen}.clickable(role=Role.Tab){if(vm.tab==4 && i==4)vm.words.current=null;vm.tab=i}
                                .padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Glyph(listOf("home","book","pen","note","lex")[i],22,color,chosen && i==0)
                                Gap(3)
                                Label(label,12,true,color=color)
                            }
                        }
                    }
                }
            }
            vm.sheet?.let { Panels(vm,it,vm.progress) }
        }
    }
}

@Composable fun PageIntro(title:String,desc:String) {
    Gap(10);Label(title,32,true);Gap(5);Label(desc,15,color=paint.dim);Gap(8)
}
@Composable fun Course(vm:Studio,p:Progress) {
    PageIntro("Курс","От первой фразы до эссе. В конце каждой главы — самостоятельная работа.")
    Gap(10)
    Label("Пройдено  "+p.course.size+" / "+lessons.size,15,true)
    Gap(7)
    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(paint.hair)){
        Box(Modifier.fillMaxWidth(p.course.size.toFloat()/lessons.size).fillMaxHeight().background(paint.accent))
    }
    if(p.due!=null) {
        Gap(14)
        Paper {Tile("repeat","Пора повторить",p.due.title){vm.practice(p.due)}}
    }
    val current=if(vm.chapter<0) (p.next ?: 95)/8 else vm.chapter
    Gap(14)
    p.next?.let { i ->
        Action("Урок "+num(i)+" · "+lessons[i].title){vm.choose(i)}
    }
    Heading("12 глав")
    chapters.forEachIndexed { chapter, name ->
        val count=p.course.count {it.index/8==chapter}
        val expanded=chapter==current
        Tile(if(expanded)"note" else "book",num(chapter)+"  "+name,
            "$count / 8   ·   "+if(expanded)"Свернуть" else "Открыть",count==8) {
            vm.chapter=if(expanded) 12 else chapter
        }
        if(expanded) Paper {
            for(i in chapter*8 until chapter*8+8) {
                val l=lessons[i]
                val draft=p.all.any{it.mode==Mode.COURSE && it.index==i && !it.submitted && it.hasContent}
                val type=when {draft->"Продолжить"; i%8==7->"Контрольная"; i>=88->"Проба";else->drills[i]?.kind?.title ?: "Практика"}
                Tile("pen",num(i)+"   "+l.title,type+" · "+l.minutes+" мин",p.course.any {it.index==i}) {vm.choose(i)}
                if(i%8!=7) DividerLine()
            }
        }
        DividerLine()
    }
    Gap(20);Action("Попробовать эссе"){vm.tab=2};Gap(10)
}
@Composable fun WritePage(vm:Studio){
    PageIntro("Писать","Свободный текст или тренировка задания 54 на авторской теме.")
    Gap()
    Action("Рукописное эссе"){vm.newPaper()}
    Gap(7);Label("Камера или галерея · 원고지 и обычная бумага",14,color=paint.dim)
    Gap(12);Action("Свободное письмо",secondary=true){vm.start(Mode.FREE)}
    Gap(8);Action("Мастерская письма",secondary=true){vm.sheet=Sheet.WORKSHOP}
    Heading("Эссе · 600–700 знаков")
    Label("Выбери тему. Внутри есть три вопроса, место для плана и необязательный таймер.",14,color=paint.dim)
    Gap(10)
    topics.forEachIndexed { i,t ->
        Tile("book",t.title,t.korean){vm.pickedTopic=i;vm.sheet=Sheet.TIMER}
        DividerLine()
    }
    Gap(14)
    Label("Чтобы проверить текст с листа, открой «Рукописное эссе» и выбери ту же тему.",14,color=paint.dim)
    Gap(20)
}
@Composable fun WorkTile(vm:Studio,w:Work) {
    val detail = if(w.submitted) dayName(w.day!!)+(if(w.assistance)" · с помощью" else " · без подсказок")
        else if(w.reviewing)"Самопроверка" else "Черновик"
    Tile(if(w.submitted)"note" else "pen",w.title,detail+"\n"+w.text.ifBlank {if(!w.writing) drills.getValue(w.index).task else w.question}.replace('\n',' ')) {vm.open(w.id)}
}
@Composable fun Journal(vm:Studio,p:Progress,modifier:Modifier=Modifier) {
    val drafts=remember(p){p.all.filter {it.hasContent && !it.submitted}.sortedByDescending{it.time}}
    LazyColumn(modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp)){
        item(key="header",contentType="header"){PageIntro("Тетрадь","Работы хранятся на этом устройстве.")}
        if(drafts.isEmpty() && p.finished.isEmpty()){
            item(key="empty",contentType="empty"){Gap(20);Paper {
                Label("Здесь будет твой первый текст.",19,true)
                Gap(8);Label("Закончи урок, чтобы сравнить первую и последнюю версии ответа.")
                Gap(18);Action("Написать первую фразу"){vm.start(Mode.COURSE)}
            }}
        }else{
            if(drafts.isNotEmpty()){
                item(key="draftHeading",contentType="section"){Heading("В работе · "+drafts.size)}
                items(drafts,key={it.id},contentType={"work"}){WorkTile(vm,it);DividerLine()}
            }
            if(p.finished.isNotEmpty()){
                item(key="doneHeading",contentType="section"){
                    Heading("Завершено · "+p.finished.size)
                    Label("Без подсказок в приложении · "+p.finished.count{!it.assistance},14,color=paint.dim)
                }
                items(p.finished,key={it.id},contentType={"work"}){WorkTile(vm,it);DividerLine()}
            }
        }
        item(key="bottom",contentType="space"){Gap(22)}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Panels(vm:Studio,sheet:Sheet,p:Progress) {
    val c=paint
    ModalBottomSheet(onDismissRequest={vm.sheet=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=c.paper,contentColor=c.ink,tonalElevation=0.dp) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start=22.dp,end=22.dp,bottom=24.dp)) {
            when(sheet) {
                Sheet.AI_SETTINGS -> KeySettings(vm)
                Sheet.SKILL -> SkillPanel(vm)
                Sheet.WORKSHOP -> Workshop(vm)
                Sheet.SETTINGS,Sheet.GOAL -> {
                    if(sheet==Sheet.SETTINGS){
                        RouteChoice(vm)
                        Gap(12);Tile("settings","Gemini API",if(vm.keyReady)"Ключ сохранён" else "Личный ключ"){vm.sheet=Sheet.AI_SETTINGS}
                    }
                    Heading("Цель на день")
                    Label("Сколько работ хочешь завершить? Каждая засчитывается один раз. Черновики не учитываются.")
                    Gap(14)
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        (1..5).forEach { i -> ChipLine(i.toString(),vm.goal==i,Modifier.weight(1f)){vm.daily(i)} }
                    }
                    Gap(17)
                    Label("Серия — дни подряд хотя бы с одной завершённой работой. Можно выполнить цель за несколько коротких занятий.",14,color=c.dim)
                    Gap(18);Action("Готово"){vm.sheet=null}
                }
                Sheet.DAY -> {
                    Label(dayName(vm.pickedDay),26,true)
                    val items=p.finished.filter{it.day==vm.pickedDay}
                    Gap(8)
                    if(items.isEmpty()) Label(when {
                        vm.pickedDay>p.today -> "Это будущий день. Цель на день · "+vm.goal
                        vm.pickedDay==p.today -> "Сегодня пока нет завершённых работ."
                        else -> "В этот день не было завершённых работ."
                    }) else items.forEach{WorkTile(vm,it)}
                    Gap(16);Action("Закрыть"){vm.sheet=null}
                }
                Sheet.REMOVE -> {
                    Label("Удалить работу?",25,true)
                    Gap();Label("Версии, снимки и заметки будут удалены из приложения. Показатели пересчитаются.")
                    Gap(18);Action("Удалить"){vm.current?.let{vm.discard(it)}}
                    Gap(8);Action("Оставить",secondary=true){vm.sheet=null}
                }
                Sheet.CONFIRM -> {
                    val lesson=lessons[vm.chosen]
                    Label(lesson.title,24,true); Gap()
                    Label("Тренировка задания 54 · "+lesson.timer+" мин. Таймер продолжит идти в фоне. Ответ на момент сигнала сохранится отдельно.")
                    Gap(16); Action("Запустить таймер"){vm.start(Mode.COURSE,vm.chosen)}
                }
                Sheet.TIMER -> {
                    val t=topics[vm.pickedTopic]
                    Label(t.title,24,true);Gap()
                    t.tasks.forEachIndexed { i,q->Label((i+1).toString()+".  "+q,16);Gap(8)}
                    Heading("Сколько времени выделить?")
                    Label("Это учебный лимит. Таймер продолжит идти в фоне. После сигнала исходный ответ фиксируется.",14,color=c.dim)
                    Gap(12)
                    var minutes by remember {mutableIntStateOf(0)}
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        listOf(0,25,30,35).forEach { i ->ChipLine(if(i==0)"Без" else "$i мин",i==minutes,Modifier.weight(1f)){minutes=i} }
                    }
                    Gap(16)
                    val old=p.all.firstOrNull{it.mode==Mode.ESSAY && it.parent.isEmpty() && it.index==vm.pickedTopic && it.timed==(minutes>0) && !it.submitted}
                    if(old!=null){Label("Уже есть черновик в этом режиме. Продолжишь с сохранённого места.",14);Gap()}
                    Action(if(old==null)"Начать эссе" else "Продолжить"){vm.start(Mode.ESSAY,vm.pickedTopic,minutes)}
                }
                Sheet.HINT -> {
                    vm.current?.let{w->
                        val l=lessons[w.index]
                        val step=w.hints.coerceIn(1,3)
                        Label("Подсказка "+step+" из 3",15,true,color=c.accent)
                        Gap(12);Label(listOf(l.hint,l.words,l.start)[step-1],23,true)
                        Gap(18);Action("Попробовать самому"){vm.sheet=null}
                        if(step<3) {Gap(8);Action(if(step==1)"Показать слова" else "Показать начало",secondary=true){
                            vm.save(w.copy(hints=step+1))
                        }}
                    }
                }
            }
        }
    }
}
