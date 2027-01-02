package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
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

@Composable fun Today(vm:Studio,p:Progress) {
    val c=paint
    val draft=p.draft
    val done=draft==null && p.todayCount>=vm.goal
    val coach=vm.coach
    val due=coach.due.firstOrNull{it.nextDay<=p.today && vm.training=="adaptive"}
    val focus=if(vm.training=="adaptive") due?.skill ?: coach.focus else null
    val index=focus?.let{lessonFor(it,p)} ?: p.next
    val lesson=index?.let{lessons[it]}
    val intense=vm.training=="intensive"
    val title=when {
        draft!=null -> draft.title
        done -> "Цель выполнена"
        intense -> "Интенсив · 30 дней"
        else -> focus?.label ?: lesson?.title ?: "Свободное письмо"
    }
    val stage=when {
        done -> 3
        draft==null -> 0
        draft.reviewing -> 2
        draft.paper!=null -> if(draft.paper.step<2)0 else 1
        draft.writing -> 1
        else -> 0
    }
    fun resume(){
        when {
            draft!=null -> vm.open(draft.id)
            done -> vm.tab=6
            intense -> vm.tab=5
            due!=null -> vm.skillDetails(due.skill)
            index!=null -> vm.choose(index)
            else -> vm.tab=2
        }
    }
    var page by androidx.compose.runtime.saveable.rememberSaveable{mutableIntStateOf(0)}

    Garland()
    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Label("Hanjul54",30,true)
                Label(vm.displayName.trim().takeIf{it.isNotEmpty()}?.let{"Привет, $it"} ?: "TOPIK II  ·  쓰기 54",14,color=c.dim)
            }
            IconButton({vm.settings=true},Modifier.semantics{contentDescription="Настройки"}.border(1.dp,c.hair,CircleShape)){
                Glyph("settings",21)
            }
        }
        Gap(16)
        val weeks=rememberPagerState(initialPage=52,pageCount={53})
        val scope=rememberCoroutineScope()
        if(weeks.currentPage!=52){
            val monday=monday(p.today)+(weeks.currentPage-52)*7
            Row(verticalAlignment=Alignment.CenterVertically){
                Label(dayName(monday)+" — "+dayName(monday+6),14,true,Modifier.weight(1f))
                TextButton({scope.launch{weeks.scrollToPage(52)}}){Label("К этой неделе",13,true)}
            }
        }
        HorizontalPager(weeks,Modifier.fillMaxWidth(),pageSpacing=12.dp){week->
            val monday=monday(p.today)+(week-52)*7
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            weekNames.forEachIndexed{i,name->
                val day=monday+i
                val checked=day in p.days
                val today=day==p.today
                Column(Modifier.weight(1f).clip(CircleShape).background(if(today)c.accent else c.soft)
                    .semantics{contentDescription=dayName(day)+", работ: "+(p.days[day] ?: 0);selected=today}
                    .paperClick{vm.pickedDay=day;vm.sheet=Sheet.DAY}.padding(vertical=8.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    Label(name,11,color=if(today)c.onAccent else c.dim)
                    Gap(3)
                    Label(LocalDate.ofEpochDay(day).dayOfMonth.toString(),16,true,color=if(today)c.onAccent else c.ink)
                    Gap(3)
                    Box(Modifier.size(5.dp).background(if(!checked)Color.Transparent else if(today)c.onAccent else c.gold,CircleShape))
                }
            }
        }
        }
        Gap(14)
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                SectionTag("Цель на день")
                Label("Работ · ${p.todayCount} из ${vm.goal}",20,true,serif=true)
            }
            TextButton({vm.sheet=Sheet.GOAL}){Label("Изменить",14,true,color=c.dim)}
        }
        Gap(7)
        Box(Modifier.fillMaxWidth().height(5.dp).background(c.hair,CircleShape)){
            Box(Modifier.paperFill(p.todayCount.toFloat()/vm.goal).fillMaxHeight().background(c.gold,CircleShape))
        }
        Gap(12)
        Row(verticalAlignment=Alignment.CenterVertically){
            Glyph("fire",16,c.gold);Gap(6)
            Label(if(p.streak==0)"Начни серию сегодня" else "${p.streak} ${series(p.streak)} подряд",13,true,Modifier.weight(1f))
            Label("Уроки · ${p.course.size} / 96",13,color=c.dim)
        }
    }
    Gap(20)
    Column(Modifier.fillMaxWidth().background(c.paper,RoundedCornerShape(topStart=27.dp,topEnd=27.dp)).padding(horizontal=18.dp,vertical=10.dp)){
        PageTabs(listOf("Занятие","История","Повтор"),page){page=it}
        Gap(10)
        Column(Modifier.fillMaxWidth().paperEnter(page, initial=false)){
            when(page){
                0->{
                    Column(Modifier.fillMaxWidth().background(c.page,RoundedCornerShape(18.dp)).border(1.dp,c.hair,RoundedCornerShape(18.dp)).padding(16.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Label(when{
                                done->"Итоги дня"
                                draft!=null->"Черновик"
                                intense->"Интенсив"
                                due!=null->"Повторение"
                                index!=null->"Урок "+num(index)
                                else->"Практика"
                            },13,true,Modifier.weight(1f),c.gold)
                            if(!done && draft==null && !intense && due==null && lesson!=null)Label("${lesson.minutes} мин",13,color=c.dim)
                        }
                        Gap(7);Label(title,24,true)
                        Gap(6)
                        Label(when {
                            done -> "Ты выполнил план. Посмотри, что изменилось в твоих работах."
                            draft!=null -> if(draft.reviewing)"Проверь текст и внеси правки" else draft.text.ifBlank{"Черновик сохранён"}
                            intense -> "Открыть занятие по плану"
                            focus!=null -> coach.reason(focus,p.today)
                            else -> lesson?.cue ?: "Выбери тему для эссе"
                        },15,color=c.dim,lines=if(draft!=null)3 else Int.MAX_VALUE)
                        Gap(15)
                        Action(when{done->"Итоги";draft!=null->"Продолжить";due!=null->"Повторить";else->"Начать"}){resume()}
                    }
                    Gap(18)
                    Label("План на сегодня",20,true,serif=true)
                    Gap(6)
                    val steps=when {
                        draft?.paper!=null -> listOf("Загрузить страницы","Сверить текст","Проверить и исправить")
                        draft?.mode==Mode.ESSAY -> listOf("Разобрать тему","Написать эссе","Проверить и исправить")
                        else -> listOf("Разобрать задание","Написать ответ","Проверить и исправить")
                    }
                    steps.forEachIndexed{i,name->
                        val current=i==stage
                        Row(Modifier.fillMaxWidth().heightIn(min=46.dp).paperClick(enabled=current){resume()}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                            if(i<stage)Glyph("check",19,c.gold) else Label(num(i),14,true,color=if(current)c.gold else c.dim)
                            Gap(10);Label(name,15,current,Modifier.weight(1f),if(current)c.ink else c.dim)
                            if(current)Glyph("next",16)
                        }
                        if(i<2)DividerLine()
                    }
                }
                1->{
                    val recent=remember(p){p.all.filter{it.hasContent}.sortedByDescending{it.time}.take(4)}
                    if(recent.isEmpty())Label("Здесь появятся черновики и завершённые работы.",15,color=c.dim)
                    recent.forEach{WorkTile(vm,it)}
                    Gap(10);Action("Вся тетрадь",secondary=true){vm.tab=3}
                }
                else->{
                    val scheduled=coach.due.filter{it.nextDay<=p.today}
                    if(scheduled.isEmpty() && p.due==null)Label("Сегодня повторять тексты не нужно. Можно поучить слова для эссе.",15,color=c.dim)
                    scheduled.forEach{item->Tile("repeat",item.skill.label,"Применить на новой теме"){vm.skillDetails(item.skill)}}
                    p.due?.let{job->Tile("book",job.title,"Повтор урока"){vm.practice(job)}}
                    Gap(10)
                    Tile("lex","Слова для эссе","Пора повторить · "+vm.words.records.values.count{it.due<=p.today}){
                        vm.words.current=null;vm.words.filter="Повторить";vm.words.query="";vm.words.group="Все темы";vm.tab=4
                    }
                }
            }
        }
        Gap(10)
    }
}

@Composable fun PracticeHub(vm:Studio,p:Progress){
    Label("Практика",30,true);Gap(5);SectionTag("TOPIK II · 쓰기 54");Gap(16)
    if(vm.training=="intensive"){IntensivePanel(vm,p);Gap()}
    Paper {
        Tile("book","Уроки","От фразы до эссе · ${p.course.size} из ${lessons.size}"){vm.tab=1}
        DividerLine();Tile("pen","Написать текст","Выбери тему, загрузи фото или пиши без таймера"){vm.tab=2}
        DividerLine();Tile("lex","Слова для эссе","Выучи выражения и вставь их в предложения"){vm.words.current=null;vm.tab=4}
        DividerLine();Tile("note","Короткие упражнения","Допиши фразу или собери абзац по примеру"){vm.sheet=Sheet.WORKSHOP}
    }
    Gap()
    if(vm.training!="intensive")Action("Пробное эссе · 30 минут",secondary=true){vm.start(Mode.ESSAY,diagnosticIndex,30)}
    Heading("Задание с Gemini")
    Label("Что хочешь потренировать? При запросе Google получит задание и недавние темы.",14,color=paint.dim)
    Gap()
    Paper{
        Skill.entries.forEachIndexed{i,skill->
            if(i>0)DividerLine()
            Tile("plus",skill.label){vm.skillPick=skill;vm.skillParent="";vm.sheet=Sheet.SKILL}
        }
    }
    if(vm.aiError.isNotBlank())Label(vm.aiError)
    Gap()
}
