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
import androidx.compose.foundation.selection.selectableGroup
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
    val c=if(vm.darkPaper)coal else cream
    val view=androidx.compose.ui.platform.LocalView.current
    val window=(view.context as? android.app.Activity)?.window
    if(window!=null)SideEffect{
        val bars=androidx.core.view.WindowCompat.getInsetsController(window,view)
        bars.isAppearanceLightStatusBars=!c.dark
        bars.isAppearanceLightNavigationBars=!c.dark
    }
    val work=vm.current
    val p=if(work==null || vm.sheet==Sheet.DAY) vm.progress else null
    val scrolls=List(7) {rememberScrollState()}
    LaunchedEffect(vm.tab,vm.active) { if(vm.active==null && vm.tab==0) scrolls[0].scrollTo(0) }
    LaunchedEffect(vm) { while(true) {vm.tick();delay(if((vm.current?.deadline ?: 0)>0) 500L else 5000L)} }
    BackHandler(vm.settings || vm.welcome || vm.sheet!=null || work!=null || vm.tab!=0) {
        when {vm.sheet!=null -> vm.sheet=null; work!=null -> vm.back();vm.welcome -> vm.closeWelcome();vm.settings -> vm.settings=false;vm.tab==4 && vm.words.current!=null -> vm.words.current=null;vm.tab in listOf(1,2,4) -> vm.tab=5;vm.tab==3 -> vm.tab=6;else -> vm.tab=0}
    }
    CompositionLocalProvider(LocalMotion provides !vm.reduceMotion,LocalPalette provides c,LocalWritingSize provides vm.writingSize){
        MaterialTheme(colorScheme=c.scheme(),shapes=Shapes(small=RoundedCornerShape(14.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(24.dp))){
            Box(Modifier.fillMaxSize().background(c.base).safeDrawingPadding()
                .paperEnter(when {
                    work!=null -> work.id
                    vm.welcome -> "welcome"
                    vm.settings -> if(c.dark)"settingsDark" else "settingsLight"
                    else -> "main"
                }),
                contentAlignment=Alignment.TopCenter) {
                if(work!=null) key(work.id) { Editor(vm,work) }
                else if(vm.welcome) Welcome(vm)
                else if(vm.settings) PreferencesPage(vm)
                else Column(Modifier.widthIn(max=620.dp).fillMaxSize()) {
                    val content = Modifier.weight(1f).paperEnter(vm.tab, initial=false)
                    if(vm.tab==4)Lexicon(vm,p!!,content)
                    else if(vm.tab==3)Journal(vm,p!!,content)
                    else Column(content.fillMaxWidth().verticalScroll(scrolls[vm.tab])
                        .padding(horizontal=if(vm.tab==0)0.dp else 18.dp,vertical=8.dp)) {
                        if(vm.tab!=0)Garland()
                        when(vm.tab) {
                            0 -> Today(vm,p!!)
                            5 -> PracticeHub(vm,p!!)
                            6 -> CoachHome(vm,p!!)
                            1 -> Course(vm,p!!)
                            2 -> WritePage(vm)
                            else -> Unit
                        }
                    }
                    DividerLine()
                    Row(Modifier.fillMaxWidth().background(c.base).selectableGroup().padding(horizontal=6.dp)) {
                        listOf(0 to "Сегодня",5 to "Практика",6 to "Прогресс").forEachIndexed { index,(i,label) ->
                            val chosen=when(vm.tab){1,2,4->5;3->6;else->vm.tab}==i
                            val color=if(chosen)c.onAccent else c.dim
                            Column(Modifier.weight(1f).paperTab(chosen, bottom=true){
                                if(vm.tab==4)vm.words.current=null
                                vm.tab=i
                            }.heightIn(min=48.dp).padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Glyph(listOf("home","pen","chart")[index],19,color,chosen && i==0)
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
    PageIntro("Уроки","От первой фразы до эссе. В конце каждой главы — самостоятельная работа.")
    Gap(10)
    SectionTag("Пройдено  "+p.course.size+" / "+lessons.size)
    Gap(7)
    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(paint.hair)){
        Box(Modifier.paperFill(p.course.size.toFloat()/lessons.size).fillMaxHeight().background(paint.gold))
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
        if(expanded) Paper(Modifier.paperEnter(chapter)) {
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
    PageIntro("Написать текст","Свободный текст или тренировка задания 54 на авторской теме.")
    Gap()
    Paper{
        Tile("note","Рукописное эссе","Камера или галерея · 원고지"){vm.newPaper()}
        DividerLine()
        Tile("pen","Свободное письмо","Свой текст без таймера"){vm.start(Mode.FREE)}
        DividerLine()
        Tile("book","Короткие упражнения","От одной фразы до абзаца"){vm.sheet=Sheet.WORKSHOP}
    }
    Heading("Эссе · 600–700 знаков")
    Label("Выбери тему. Внутри есть три вопроса, место для плана и необязательный таймер.",14,color=paint.dim)
    Gap(10)
    topics.forEachIndexed { i,t ->
        Tile("book",t.title,t.korean){vm.pickedTopic=i;vm.sheet=Sheet.TIMER}
        DividerLine()
    }
    Gap(14)
    Label("Для фото выбери тему без таймера или открой «Рукописное эссе» со своим заданием.",14,color=paint.dim)
    Gap(20)
}
@Composable fun WorkTile(vm:Studio,w:Work) {
    val detail = if(w.submitted) dayName(w.day!!)+(if(w.assistance)" · с помощью" else " · без подсказок")
        else if(w.reviewing)"Самопроверка" else "Черновик"
    val c=paint
    val shape=RoundedCornerShape(17.dp)
    val sample=w.text.ifBlank {if(!w.writing)drills[w.index]?.task ?: w.question else w.question}
    Column(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(shape).background(c.page)
        .border(1.dp,c.hair,shape).paperClick{vm.open(w.id)}.padding(14.dp)){
        Label(detail,13,true,color=c.gold)
        Gap(7);Label(w.title,17,true)
        Gap(4);Label(sample.replace('\n',' '),15,color=c.dim,lines=2)
        Gap(7)
        Row(Modifier.align(Alignment.End),verticalAlignment=Alignment.CenterVertically){
            Label(if(w.submitted)"Разбор" else "К работе",13,true);Gap(4);Glyph("arrow",15)
        }
    }
}
@Composable fun Journal(vm:Studio,p:Progress,modifier:Modifier=Modifier) {
    val drafts=remember(p){p.all.filter {it.hasContent && !it.submitted}.sortedByDescending{it.time}}
    LazyColumn(modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp)){
        item(key="header",contentType="header"){Garland();PageIntro("Тетрадь","Работы хранятся на этом устройстве.")}
        if(drafts.isEmpty() && p.finished.isEmpty()){
            item(key="empty",contentType="empty"){Gap(20);Paper {
                Label("Здесь будет твой первый текст.",19,true)
                Gap(8);Label("Закончи урок, чтобы сравнить первую и последнюю версии ответа.")
                Gap(18);Action("Написать первую фразу"){vm.start(Mode.COURSE)}
            }}
        }else{
            if(drafts.isNotEmpty()){
                item(key="draftHeading",contentType="section"){Heading("В работе · "+drafts.size)}
                items(drafts,key={it.id},contentType={"work"}){WorkTile(vm,it)}
            }
            if(p.finished.isNotEmpty()){
                item(key="doneHeading",contentType="section"){
                    Heading("Завершено · "+p.finished.size)
                    Label("Без подсказок в приложении · "+p.finished.count{!it.assistance},14,color=paint.dim)
                }
                items(p.finished,key={it.id},contentType={"work"}){WorkTile(vm,it)}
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
                Sheet.GOAL -> {
                    Heading("План на сегодня")
                    GoalSelector(vm.goal,vm::daily)
                    Gap();RouteChoice(vm.training,vm::track)
                    Gap();Action("Готово"){vm.sheet=null}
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
                    if(minutes==0){Gap(8);Action("Загрузить фото по этой теме",secondary=true){vm.newPaper(vm.pickedTopic)}}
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
