package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val weekNames=listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
fun dayName(d:Long) = LocalDate.ofEpochDay(d).format(DateTimeFormatter.ofPattern("d MMMM",Locale.forLanguageTag("ru")))
fun num(i:Int) = (i+1).toString().padStart(2,'0')
private fun series(n:Int) = when { n%100 in 11..14 -> "дней";n%10==1 -> "день";n%10 in 2..4 -> "дня";else -> "дней" }
private data class Cover(val meta:String,val title:String,val section:String,val sample:String,val cue:String,val action:String)
private fun cover(p:Progress):Cover {
    val next=p.next ?: 0
    val l=lessons[next]
    return when(p.home) {
        HomeState.DRAFT -> with(p.draft!!) {
            Cover(if(mode==Mode.COURSE) "Урок "+num(index)+"  ·  "+lessons[index].minutes+" мин" else "В процессе",
                title,if(!writing) "Разминка" else if(reviewing) "Вторая попытка" else "Твой черновик",
                if(!writing) drills.getValue(index).task else text.ifBlank { plan.ifBlank { question } },
                when {!writing -> "Выбор сохранён. Продолжи упражнение."
                    reviewing -> "Сравни ответ и сохрани свою работу."
                    deadline>0 -> "Идёт отсчёт времени. Вернись к эссе."
                    mode==Mode.COURSE -> lessons[index].cue
                    else -> "Продолжи с того места, где остановился."}, "Продолжить")
        }
        HomeState.REPEAT -> with(p.due!!) {
            Cover("Повторение  ·  3 мин","На новой теме","Без подсказок",lessons[index].transfer,
                "Ещё раз выполни задание «$title».","Повторить")
        }
        HomeState.DONE -> with(p.finished.first { it.day==p.today }) {
            Cover("Цель выполнена","На сегодня всё","Твоя работа",text,
                if(mode==Mode.COURSE) "Завтра попробуешь на новой теме." else "Работа сохранена в тетради.","Посмотреть работу")
        }
        HomeState.GRADUATE -> Cover("Курс пройден","Напиши эссе","Новый шаг","쓰기 54",
            "Выбери тему и напиши 600–700 знаков.","Выбрать тему")
        else -> Cover(if(p.home==HomeState.FIRST) "Первое занятие  ·  5 мин" else "Урок "+num(next)+"  ·  "+l.minutes+" мин",
            l.title,if(next==0) "Вопрос" else "Задание",
            l.question,l.cue,if(p.home==HomeState.FIRST)"Начать" else "Начать урок")
    }
}

@Composable fun Home(vm:Studio,p:Progress) {
    val c=paint
    val info=cover(p)
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Label("한 줄",24,true)
        Label(" 54",25,true,color=c.accent,serif=true)
        Spacer(Modifier.weight(1f))
        IconButton({vm.sheet=Sheet.SETTINGS},Modifier.semantics { contentDescription="Настройки" }){
            Glyph("settings",25)
        }
    }
    Gap(7)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        repeat(7){i ->
            val day=monday(p.today)+i
            val current=day==p.today
            val n=p.days[day] ?: 0
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                .semantics { contentDescription=dayName(day)+", работ: "+n }
                .clickable {vm.pickedDay=day;vm.sheet=Sheet.DAY}.padding(vertical=3.dp),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Label(weekNames[i],12,true,color=if(current) c.ink else c.dim)
                Gap(4)
                Box(Modifier.size(34.dp).clip(CircleShape)
                    .background(when {current-> c.accent;n>0->c.soft;else->Color.White.copy(.53f)}),
                    contentAlignment=Alignment.Center) {
                    if(n>0) Glyph("check",19,if(current) Color.White else c.ink)
                    else Label(LocalDate.ofEpochDay(day).dayOfMonth.toString(),14,true,color=if(current) Color.White else c.ink)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min=50.dp).clip(RoundedCornerShape(16.dp))
        .clickable {vm.sheet=Sheet.GOAL},verticalAlignment=Alignment.CenterVertically) {
        Canvas(Modifier.size(19.dp)){
            drawCircle(c.hair,style=Stroke(3.dp.toPx()))
            drawArc(c.accent,-90f,360f*(p.todayCount.toFloat()/p.goal).coerceAtMost(1f),false,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
        }
        Gap(8)
        Label("Цель  "+p.todayCount+" / "+p.goal,14,true)
        Spacer(Modifier.weight(1f))
        Glyph("fire",19,if(p.streak>0) Color(0xffc0521c) else c.dim)
        Gap(4)
        Label("Серия · "+p.streak+" "+series(p.streak),14,true)
    }
    DividerLine()
    Gap(17)
    Label(info.meta,14,true,color=c.dim)
    Gap(3)
    BoxWithConstraints(Modifier.fillMaxWidth().zIndex(1f)) {
        val wide=maxWidth>=340.dp
        val hero=(maxWidth*.46f).coerceAtMost(184.dp)
        val size=when {maxWidth<300.dp -> 25;wide -> 32;else -> 28}
        Box(Modifier.fillMaxWidth().heightIn(min=hero*.55f)) {
            Label(info.title,size,true,Modifier.fillMaxWidth(.60f).padding(bottom=9.dp).align(Alignment.CenterStart))
            Image(painterResource(R.drawable.moa),null,Modifier.width(hero).align(Alignment.BottomEnd).offset(x=10.dp,y=22.dp).zIndex(2f))
        }
    }
    NotebookPage(info,vm::continueToday)
    Gap(14)
    Action(info.action,onClick={vm.continueToday()})
    if(p.draft!=null && p.due!=null) {
        Tile("repeat","Повторить · 3 мин",p.due.title) { vm.practice(p.due) }
    }
    Heading("Для тебя")
    val extra = p.course.firstOrNull { lesson -> lesson.assistance && lesson!=p.due && p.finished.none {it.parent==lesson.id} }
    val pick = if(extra!=null) extra.index else if(p.next==null) 0 else if(p.home==HomeState.NEXT || p.home==HomeState.FIRST || p.draft?.index==p.next) ((p.next+1)%lessons.size) else p.next
    Paper(Modifier.clickable {if(extra!=null) vm.practice(extra) else vm.choose(pick)}) {
        Label(when { extra!=null -> "Закрепи навык"; p.course.isEmpty() -> "На старте";else -> "Расширь практику"},13,true,color=c.accent)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Label(lessons[pick].title,20,true,Modifier.weight(1f));Glyph("arrow")
        }
        Gap(5)
        Label(when { extra?.assistance==true -> "В прошлый раз пригодилась помощь. Попробуй на другой теме без подсказок."
            extra!=null -> "На новой теме проверь, что запомнилось."
            pick==8 -> "Потренируйся отличать вопрос о причине от вопроса о решении."
            else -> lessons[pick].cue},14,color=c.dim)
    }
    Heading("Короткая практика")
    Tile("pen","Смени стиль","6 мин · Письменные окончания") {vm.start(Mode.COURSE,16)}
    DividerLine()
    Tile("bulb","Уточни мысль","8 мин · Вместо общих слов") {vm.start(Mode.COURSE,24)}
    Heading("За эту неделю")
    val week=p.finished.filter { it.day!! in monday(p.today)..p.today }
    Paper {
        Row(Modifier.fillMaxWidth()) {
            Metric(week.map{it.day}.distinct().size,"Дни",Modifier.weight(1f))
            Metric(week.count(),"Работы",Modifier.weight(1f))
            Metric(week.sumOf {lengthOf(it.text)},"Знаки",Modifier.weight(1.2f))
        }
        Gap()
        DividerLine()
        Tile("note","Открыть тетрадь", "Уроков пройдено · "+p.course.size+" из "+lessons.size) {vm.tab=3}
    }
    Gap(18)
}
@Composable private fun Metric(n:Int,t:String,mod:Modifier) {
    Column(mod,horizontalAlignment=Alignment.CenterHorizontally){ Label(n.toString(),23,true);Label(t,13,color=paint.dim) }
}

@Composable private fun NotebookPage(info:Cover,open:()->Unit) {
    val c=paint
    val edge=RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().shadow(3.dp,edge).clip(edge).background(c.paper)
        .clickable(onClick=open).drawBehind {
            val x=21.dp.toPx()
            drawLine(c.accent.copy(alpha=.18f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
            for(i in 1..3){
                val y=size.height*(i-.5f)/3f
                drawLine(c.accent,Offset(1f,y),Offset(11.dp.toPx(),y),4.dp.toPx(),StrokeCap.Round)
                drawCircle(c.accent,3.dp.toPx(),Offset(11.dp.toPx(),y))
            }
        }.padding(start=34.dp,end=16.dp,top=21.dp,bottom=17.dp)) {
        Label(info.section,14,true,color=c.accent,serif=true)
        Gap(8)
        DividerLine()
        Gap(9)
        Label(info.sample,22,lines=3,serif=true)
        Gap(10)
        DividerLine()
        Gap(9)
        Label(info.cue,15,color=c.dim)
    }
}
