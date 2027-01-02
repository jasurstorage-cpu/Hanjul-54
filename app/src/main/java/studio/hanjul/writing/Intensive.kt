package studio.hanjul.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

data class Session(val mode:Mode,val index:Int,val goal:String,val edit:String,val minutes:Int=0) {
    val timer get()=if(mode==Mode.COURSE)lessons[index].timer else minutes
    val essay get()=mode==Mode.ESSAY || mode==Mode.COURSE && lessons[index].min==600
    val type get()=when {
        essay->"Эссе"
        mode==Mode.TARGET->labs[index].title
        else->"Урок "+num(index)
    }
    val title get()=when(mode){
        Mode.ESSAY->topics[index].korean
        Mode.TARGET->labs[index].topic
        else->if(essay)lessons[index].question.substringBefore('\n') else lessons[index].title
    }
    val key get()=if(mode==Mode.TARGET)"lab7:$index:path7" else "path7:$mode:$index"
    fun start(vm:Studio){
        if(mode==Mode.TARGET)vm.openLab(index,"path7") else vm.start(mode,index,minutes,key)
    }
}
private fun practice(index:Int,goal:String,edit:String)=Session(Mode.TARGET,index,goal,edit)
private fun course(index:Int,goal:String,edit:String)=Session(Mode.COURSE,index,goal,edit)
val month=listOf(
    Session(Mode.ESSAY,diagnosticIndex,"Напиши столько, сколько успеешь. Это исходная работа для сравнения в конце месяца.","Отметь вопрос, который было труднее всего раскрыть.",30),
    practice(0,"Преврати общую оценку чтения в точную фразу.","Прочти вслух. Кому и за счёт чего помогает чтение?"),
    course(15,"Раздели условие на три самостоятельных вопроса.","Сверь каждый пункт с отдельной фразой ответа."),
    Session(Mode.ESSAY,0,"Дай три прямых ответа. Один из них подкрепи примером.","Удали повтор вопроса, где нет новой информации."),
    practice(1,"Построй абзац о школьных клубах из четырёх фраз.","Проверь, что пример объясняет заявленный эффект."),
    course(23,"Переведи несколько фраз в единый письменный стиль.","Выпиши окончания, которые пришлось менять."),
    Session(Mode.ESSAY,2,"Проверь себя без опор. Оставь три минуты на вычитку.","Сравни с первым днём, сколько вопросов удалось раскрыть.",35),
    practice(2,"Укажи конкретную ситуацию, где полезен велосипед.","Замени общую оценку наблюдаемым результатом."),
    Session(Mode.ESSAY,4,"Проведи одну линию от причины через проблему к мере.","Проверь, устраняет ли мера именно эту причину."),
    course(39,"Различи основание и цель в двух предложениях.","Сверь порядок событий и выбор связок."),
    practice(3,"Раскрой механизм отвлечения и покажи его на примере.","Прочитай тезис и вывод вместе. Сохрани одну мысль."),
    course(86,"Собери полное эссе с планом из трёх пунктов.","Сверь каждый пункт плана с готовым абзацем."),
    course(54,"Подкрепи утверждение примером без мнимой статистики.","Убери неоправданные обобщения."),
    course(87,"Напиши полный текст без образца и подсказок.","Отметь слабейший переход между абзацами и перепиши его."),
    practice(4,"Свяжи особенность видеоурока с реальной потребностью ученика.","Проверь, что в предложении не потерялся адресат."),
    course(88,"Проследи, сколько времени занимает полный текст без таймера.","Выбери один абзац для сокращения."),
    course(65,"Перейди от проблемы к способу решения.","Уточни, на какое слово ссылается переход."),
    course(89,"Отведи пять минут на план, тридцать на текст и пять на правку.","Проверь, дан ли ответ на вопрос о добровольности."),
    practice(5,"Покажи эффект от участия жителей через одну ситуацию.","Сформулируй вывод без пересказа примера."),
    course(90,"Распредели время между тремя вопросами до начала письма.","Найди, как предложенная мера помогает совместной работе."),
    course(79,"Сохрани выгоду и ограничение в коротком выводе.","Удали довод, который появился лишь в конце."),
    course(91,"Оставь три минуты на проверку содержания и окончаний.","Найди самое длинное предложение. Упрости его, если смысл теряется."),
    practice(6,"Ограничь пользу гибкого графика конкретным случаем.","Убери лишнее придаточное без потери смысла."),
    course(92,"Попробуй ускоренный вариант. Сначала наметь три ответа.","Проверь, какой довод пострадал от спешки."),
    course(53,"Признай разумную часть чужой позиции и укажи её предел.","Проверь, что возражение отвечает на исходный довод."),
    course(93,"Объясни незнакомую тему через решения конкретных людей.","Замени одно абстрактное утверждение примером."),
    practice(7,"Обоснуй необходимость проверки источников.","Попробуй убрать связки. Логика всё ещё понятна?"),
    course(94,"Пиши 26 минут. Последние четыре оставь на вычитку.","Сначала проверь ответы, затем частицы и окончания."),
    course(85,"Собери позицию и возражение в одном тексте.","Сократи вступление, если оно дублирует первый довод."),
    course(95,"Повтори условия первого дня. Сохрани первую версию до правки.","Сравни дни 1 и 30. Что изменилось в полноте ответа, примерах и стиле?")
)

class MonthProgress(p:Progress){
    private val works=p.all.groupBy{it.parent}
    fun work(i:Int)=works[month[i].key]?.maxByOrNull{it.time}
    val done=month.indices.filter{work(it)?.submitted==true}.toSet()
    val next=month.indices.firstOrNull{it !in done}
    fun previewOnly(i:Int)=i!=next && work(i)==null
    val drafts=month.indices.filter{work(it)?.submitted==false}.sortedByDescending{work(it)?.time}

}

@Composable fun IntensivePanel(vm:Studio,p:Progress){
    val state=remember(p){MonthProgress(p)}
    var selected by remember(state.next){mutableIntStateOf(state.next ?: 29)}
    var expanded by remember{mutableStateOf(false)}
    val task=month[selected]
    val work=state.work(selected)
    val c=paint
    Row(verticalAlignment=Alignment.CenterVertically){
        Label(if(state.next==null)"План завершён" else "День "+(selected+1)+" из 30",21,true,Modifier.weight(1f))
        TextButton({expanded=!expanded}){Label(if(expanded)"Свернуть" else "Все дни",15,true,color=c.accent)}
    }
    Label("Выполнено "+state.done.size+" / 30   ·   14 эссе за курс",14,color=c.dim)
    Gap(9)
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){
        month.indices.forEach{n->Box(Modifier.weight(1f).height(5.dp).background(when(n){
            in state.done->c.gold
            selected->c.ink
            else->c.hair
        }))}
    }
    if(expanded){
        Gap(12);Label("Посмотри любой день. Выполняй задания по порядку.",14,color=c.dim)
        for(row in 0..5)Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            for(col in 0..4){
                val n=row*5+col
                val done=n in state.done
                Box(Modifier.weight(1f).heightIn(min=48.dp).padding(vertical=2.dp).clip(RoundedCornerShape(12.dp))
                    .background(if(n==selected)c.accent else if(done)c.soft else c.paper)
                    .semantics{contentDescription="День "+(n+1)+when{done->", выполнено";state.previewOnly(n)->", только просмотр";else->""}}
                    .paperClick{selected=n;expanded=false},contentAlignment=Alignment.Center){
                    Label((n+1).toString()+if(done)" ✓" else "",15,true,color=if(n==selected)c.onAccent else c.ink)
                }
            }
        }
    }
    Gap(14)
    Paper(Modifier.paperEnter(selected, initial=false)){
        Label(task.type+"   /   "+if(task.timer>0)"Таймер "+task.timer+" мин" else "Без таймера",14,true,color=c.accent)
        Gap(5);Label(task.title,23,true)
        Gap(7);Label(task.goal,16)
        Gap(12);SectionTag("После письма")
        Gap(4);Label(task.edit,15,color=c.dim)
        Gap(12)
        if(state.previewOnly(selected)){
            Label("Пока можно только посмотреть. Задания открываются по порядку.",15,true,color=c.accent)
            Gap(10)
            Action("К текущему дню · ${state.next!!+1}"){selected=state.next!!;expanded=false}
        }else Action(when{
            work?.submitted==true->"Открыть работу"
            work!=null->"Продолжить работу"
            task.timer>0->"Начать · "+task.timer+" мин"
            else->"Начать практику"
        }){if(work!=null)vm.open(work.id) else task.start(vm)}
        if(selected>0 && state.work(0)?.submitted==true && selected in listOf(6,29)){
            TextButton({vm.open(state.work(0)!!.id)}){Label("Посмотреть первый день",15,true,color=c.accent)}
        }
    }
    state.drafts.firstOrNull{it!=selected}?.let{n->
        Gap(10)
        val draft=state.work(n)!!
        Action("Продолжить день "+(n+1),secondary=true){vm.open(draft.id)}
    }
    if(0 in state.done && 29 in state.done){
        var compare by remember{mutableStateOf(false)}
        TextButton({compare=!compare}){Label(if(compare)"Скрыть сравнение" else "Сравнить дни 1 и 30",15,true)}
        if(compare)Paper{
            Label("Первые версии до правок",17,true)
            for(i in listOf(0,29)){
                val original=state.work(i)!!.first.orEmpty()
                Gap(10);Label("День "+(i+1)+" · "+lengthOf(original)+" знаков",14,true,color=c.accent)
                Gap(4);Label(original.ifBlank{"Нет текста на момент сдачи"},16)
            }
            Gap(10);Label("Темы разные. Сравни, где легче найти прямые ответы, обоснование и конкретный пример.",15)
        }
    }
    Gap(12)
}
