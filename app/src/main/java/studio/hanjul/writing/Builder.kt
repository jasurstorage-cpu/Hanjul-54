package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject

data class Lab(val topic:String,val question:String,val skill:Skill,val transfer:String){
    val sentence get()=skill==Skill.CLARITY
    val title get()=if(sentence)"Расширь фразу" else "Собери аргумент"
    val cue get()=if(sentence)"Напиши одно предложение. Уточни, кому и при каком условии полезно действие, объясни, как оно помогает."
        else "Напиши абзац из четырёх предложений. Сформулируй тезис, объясни механизм, приведи пример, свяжи результат с тезисом."
}
val labs=listOf(
    Lab("Чтение","독서는 유익하다.",Skill.CLARITY,"외국어 공부는 유익하다."),
    Lab("Школьные клубы","동아리 활동은 학생들에게 어떤 도움이 되는가?",Skill.LOGIC,"학생들에게 현장 학습이 필요한 이유는 무엇인가?"),
    Lab("Велосипед","자전거는 편리하다.",Skill.CLARITY,"지하철은 편리하다."),
    Lab("Уведомления","공부할 때 알림을 꺼 두면 왜 좋은가?",Skill.LOGIC,"수업 중에 휴대전화를 따로 보관하면 어떤 장점이 있는가?"),
    Lab("Видеоуроки","동영상 강의는 도움이 된다.",Skill.CLARITY,"전자책은 도움이 된다."),
    Lab("Инициативы жителей","주민이 마을의 문제 해결에 참여해야 하는 이유는 무엇인가?",Skill.LOGIC,"학생이 학교 규칙을 정하는 데 참여하면 어떤 장점이 있는가?"),
    Lab("Гибкий график","유연 근무제는 유용하다.",Skill.CLARITY,"공유 사무실은 유용하다."),
    Lab("Информация","뉴스를 공유하기 전에 출처를 확인해야 하는 이유는 무엇인가?",Skill.LOGIC,"제품을 구입하기 전에 여러 후기를 비교해야 하는 이유는 무엇인가?")
)
private data class Step(val name:String,val ask:String,val example:String)
private val expand=listOf(
    Step("Польза","Замени общую оценку конкретным результатом. Что меняется?","산책은 긴장을 풀어 준다."),
    Step("Адресат","Перепиши предыдущую фразу. Кому это помогает и в какой ситуации?","산책은 시험을 앞둔 학생들의 긴장을 풀어 준다."),
    Step("Объяснение","Объедини всё в одном предложении. За счёт чего возникает эффект?","시험을 앞둔 학생들은 산책을 하면서 걱정에서 잠시 벗어나 긴장을 풀 수 있다.")
)
private val argue=listOf(
    Step("Тезис","Ответь на вопрос одним предложением. Выбери только один эффект.","산책은 학습에 도움이 된다."),
    Step("Механизм","За счёт чего возникает этот эффект? Назови действие или изменение, которое его объясняет.","잠시 걸으며 머리를 식히면 다시 공부에 집중하기 쉽다."),
    Step("Пример","Покажи тот же механизм в конкретной ситуации. Кто что делает и что меняется?","예를 들어 어려운 문제를 풀다가 잠깐 걷고 나면 놓쳤던 조건이 보일 수 있다."),
    Step("Вывод","Что этот пример говорит о тезисе? Заверши мысль без нового довода.","따라서 집중력이 떨어질 때 짧은 산책을 하는 것이 좋다.")
)
fun Work.labIndex()=if(mode==Mode.TARGET && parent.startsWith("lab7:"))
    parent.substringAfter(':').substringBefore(':').toIntOrNull()?.takeIf{it in labs.indices} else null

fun Studio.openLab(index:Int,session:String=""){
    val lab=labs[index]
    addTarget(Target(lab.title+" · "+lab.topic,lab.question,lab.cue,lab.skill),"lab7:$index:$session")
}
fun Studio.recommendLab(skill:Skill) {
    val candidates=labs.indices.filter{labs[it].skill==skill}
    val works=progress.all
    val draft=works.firstOrNull{!it.submitted && it.labIndex() in candidates}
    if(draft!=null)open(draft.id)
    else openLab(candidates.minBy{index->works.count{it.labIndex()==index}})
}

data class LabDraft(val step:Int,val lines:List<String>){
    fun encode()=JSONObject().put("step",step).put("lines",JSONArray(lines)).toString()
    fun output(sentence:Boolean)=if(sentence)lines.last().trim() else lines.joinToString(" "){it.trim()}
    fun replace(value:String)=copy(lines=lines.mapIndexed{i,line->if(i==step)value else line})
}
fun Lab.restore(raw:String):LabDraft {
    val count=if(sentence)expand.size else argue.size
    val obj=runCatching{JSONObject(raw)}.getOrNull()
    val items=obj?.optJSONArray("lines")
    return LabDraft((obj?.optInt("step") ?: 0).coerceIn(0,count-1),List(count){items?.optString(it).orEmpty()})
}
@Composable fun Builder(vm:Studio,w:Work,lab:Lab) {
    val draft=remember(w.plan,lab){lab.restore(w.plan)}
    val steps=if(lab.sentence)expand else argue
    val pos=draft.step
    val step=steps[pos]
    val answer=draft.lines[pos]
    val c=paint
    val focus=LocalFocusManager.current
    val scroll=rememberScrollState()
    LaunchedEffect(pos){focus.clearFocus();scroll.scrollTo(0)}
    Column(Modifier.widthIn(max=640.dp).fillMaxSize().padding(horizontal=18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(vm::back,Modifier.semantics{contentDescription="Назад"}){Glyph("back")}
            Label(lab.title,19,true,Modifier.weight(1f))
            IconButton({vm.sheet=Sheet.REMOVE},Modifier.semantics{contentDescription="Удалить"}){Glyph("delete",19)}
        }
        Column(Modifier.weight(1f).paperEnter(pos).verticalScroll(scroll)){
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                steps.indices.forEach{n->Box(Modifier.weight(1f).height(4.dp).background(if(n<=pos)c.accent else c.hair))}
            }
            Gap(18);Label("Шаг "+(pos+1)+" из "+steps.size+"  /  "+lab.topic,14,true,color=c.accent)
            Gap(5);Label(step.name,28,true);Gap(10)
            Label(w.question,19,true)
            if(pos>0) {
                Gap(14);Paper{
                    Label(if(lab.sentence)"Предыдущая версия" else "Твой абзац",13,true,color=c.accent)
                    Gap(4);Label(if(lab.sentence)draft.lines[pos-1] else draft.lines.take(pos).joinToString(" "),17)
                }
            }
            Gap(12);Label(step.ask,16);Gap(10)
            key(pos,w.id){
                BasicTextField(value=answer,onValueChange={vm.edit(draft.replace(it).encode(),true)},
                    modifier=Modifier.fillMaxWidth().semantics{contentDescription="Фраза"}.background(c.page,androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .heightIn(min=116.dp).padding(14.dp),textStyle=TextStyle(color=c.ink,fontSize=vm.writingSize.sp,lineHeight=(vm.writingSize+11).sp),
                    cursorBrush=SolidColor(c.accent),decorationBox={inner->Box{
                        if(answer.isEmpty())Label("Напиши по-корейски…",16,color=c.dim)
                        inner()
                    }})
                var show by remember{mutableStateOf(false)}
                TextButton({show=!show}){Label(if(show)"Скрыть пример" else "Пример на другой теме",15,true,color=c.accent)}
                if(show){Label(step.example,17);Gap(8)}
            }
            if(pos>0 && answer.trim().isNotEmpty() && draft.lines.take(pos).any{it.trim()==answer.trim()})
                Label("Эта фраза уже была. Добавь новую деталь.",14,color=c.accent)
            if(pos>0)TextButton({vm.edit(draft.copy(step=pos-1).encode(),true)}){Label("К предыдущему шагу",15,true)}
            Gap(14)
        }
        val last=pos==steps.lastIndex
        val ready=hasKorean(answer) && draft.lines.take(pos).none{it.trim()==answer.trim()} &&
            (!last || draft.lines.all(::hasKorean) && draft.lines.distinctBy{it.trim()}.size==steps.size)
        Gap(6)
        Action(if(last)"К самопроверке" else "Дальше",ready){
            if(last){
                vm.edit(draft.output(lab.sentence))
                vm.review()
            }else vm.edit(draft.copy(step=pos+1).encode(),true)
        }
        Gap(10)
    }
}

@Composable fun LabReview(w:Work,lab:Lab){
    val lines=remember(w.plan){lab.restore(w.plan).lines}
    Paper{
        if(lab.sentence){
            Label("Как менялась фраза",14,true,color=paint.accent)
            lines.dropLast(1).forEachIndexed{i,s->Gap(5);Label((i+1).toString()+"   "+s,16)}
            Gap(8);Label("В финале сохранились адресат и польза? Убери лишний оборот, если он затрудняет чтение.",15)
        }else{
            Label("Проверь связь",14,true,color=paint.accent)
            Gap(4);Label(lines[1]+" → "+lines[2],17)
            Gap(8);Label("В примере виден именно этот механизм? Если нет, исправь пример в абзаце ниже.",15)
        }
    }
    Gap(12)
}
