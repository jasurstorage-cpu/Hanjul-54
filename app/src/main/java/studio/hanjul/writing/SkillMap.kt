package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*

internal data class ActivitySummary(val days:Int,val works:Int,val essays:Int,val revised:Int)
internal fun Progress.activity(period:Int):ActivitySummary{
    val rows=finished.filter{it.day!! in (today-period+1)..today}
    return ActivitySummary(rows.distinctBy{it.day}.size,rows.size,rows.count{it.essayTask()},
        rows.count{it.first!=null && it.first!=it.text})
}

internal fun Skill.instruction()=when(this){
    Skill.TASK -> "Ответь прямо на вопрос и поясни свой ответ."
    Skill.IDEAS -> "Предложи две разные идеи и поясни каждую."
    Skill.LOGIC -> "Обоснуй позицию и приведи конкретный пример."
    Skill.WORDS -> "Используй два точных тематических словосочетания."
    Skill.GRAMMAR -> "Свяжи причину и следствие. Проверь частицы и окончания."
    Skill.STYLE -> "Ответь в письменном стиле с окончаниями на 다."
    Skill.STRUCTURE -> "Построй абзац из тезиса, пояснения и вывода."
    Skill.CLARITY -> "Уточни, кто действует и к какому результату это приводит."
}

internal fun reviewTarget(skill:Skill,works:List<Work>):Target?{
    val used=works.mapTo(mutableSetOf()){it.question.filter(Char::isLetterOrDigit)}
    val question=topics.asSequence().flatMap{it.tasks.asSequence()}
        .firstOrNull{it.filter(Char::isLetterOrDigit) !in used} ?: return null
    return Target("Повторение · "+skill.label,question,skill.instruction(),skill)
}

internal fun Studio.skillDetails(skill:Skill){
    skillPick=skill
    skillParent=coach.due.find{it.skill==skill}?.originId.orEmpty()
    sheet=Sheet.SKILL
}

internal fun Coaching.reason(skill:Skill,today:Long):String{
    val count=evidence[skill] ?: 0
    val d=due.find{it.skill==skill}
    return when{
        d!=null && d.nextDay<=today -> "Пора повторить на новой теме · шаг ${d.step+1} из 4"
        skill in strengths -> "4 самостоятельных повторения"
        count>0 -> "Ошибка в ${count} из ${minOf(reviews,6)} последних работ с проверкой"
        d!=null -> "Следующее повторение · "+dayName(d.nextDay)
        skill==focus -> "Рекомендация из последнего разбора"
        reviews==0 -> "Пока нет проверок"
        else -> "Нет отметок об ошибках в последних проверках"
    }
}

@Composable internal fun ProgressOverview(vm:Studio,p:Progress,data:Coaching){
    val c=paint
    var period by remember{mutableIntStateOf(7)}
    val summary=remember(p,period){p.activity(period)}
    Row(verticalAlignment=Alignment.CenterVertically){
        Label("Прогресс",30,true,Modifier.weight(1f))
        TextButton({vm.tab=3}){Label("Тетрадь",15,true,color=c.accent);Glyph("next",16)}
    }
    Gap(10)
    val skill=data.focus
    Label("Мои занятия",21,true)
    Gap(10)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf(7,30).forEach{days->ChipLine("За $days дней",period==days,Modifier.weight(1f)){period=days}}
    }
    Gap(8)
    Paper{
        Row {
            listOf("Дней" to summary.days,"Работ" to summary.works,"Эссе" to summary.essays,"С правкой" to summary.revised).forEach{(name,value)->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                    Label(value.toString(),24,true);Label(name,12,color=c.dim)
                }
            }
        }
    }
    Heading("Что потренировать")
    Paper{
        if(skill!=null){
            Label(skill.label,20,true)
            Gap(6);Label(data.reason(skill,p.today),15,color=c.dim)
            Gap(10);Action("Открыть задание"){vm.skillDetails(skill)}
        }else{
            Label(if(p.draft!=null)"Закончи начатый текст." else if(data.reviews==0)
                "Напиши ответ и проверь его самостоятельно. Если отправишь текст в Gemini на проверку, здесь появятся советы."
                else "Попробуй написать эссе на новую тему.",15,color=c.dim)
            Gap(10)
            Action(if(p.draft!=null)"Вернуться к черновику" else if(data.reviews==0)"К занятию" else "Выбрать тему"){
                when{p.draft!=null->vm.open(p.draft.id);data.reviews==0->vm.tab=0;else->vm.tab=2}
            }
        }
    }
    Gap(8)
    var expanded by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(false)}
    TextButton({expanded=!expanded}){
        Label(if(expanded)"Скрыть навыки" else "Все навыки · 8",16,true,color=c.accent)
    }
    PaperReveal(expanded){
        Label(if(data.reviews==0)"Выбери, что хочешь улучшить. После проверки здесь появятся примеры из твоих работ."
            else "Учтено проверок · ${minOf(data.reviews,6)}. Для каждого навыка работу считаем один раз.",14,color=c.dim)
        Gap(10)
        val order=remember(data){Skill.entries.sortedWith(compareByDescending<Skill>{it==skill}
            .thenBy{item->data.due.find{it.skill==item}?.nextDay ?: Long.MAX_VALUE}
            .thenByDescending{data.evidence[it] ?: 0})}
        Paper{
            order.forEachIndexed{i,item->
                if(i>0)DividerLine()
                Row(Modifier.fillMaxWidth().paperClick{vm.skillDetails(item)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Label(item.label,16,true)
                        val d=data.due.find{it.skill==item}
                        if(d!=null || item in data.strengths || data.evidence.containsKey(item)){
                            Gap(4)
                            Label(if(d==null)data.reason(item,p.today) else
                                (if(d.nextDay<=p.today)"Сегодня" else dayName(d.nextDay))+" · Повторения ${d.step}/4",13,color=c.dim)
                            if(d!=null){
                                Gap(6)
                                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    repeat(4){j->Box(Modifier.weight(1f).height(5.dp).background(if(j<d.step)c.gold else c.hair,CircleShape))}
                                }
                            }
                        }
                    }
                    Gap(10);Glyph(if(item in data.strengths)"check" else "next",18,c.accent)
                }
            }
        }
    }
}
