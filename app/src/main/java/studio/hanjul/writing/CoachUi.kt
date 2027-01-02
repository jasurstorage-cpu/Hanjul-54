package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable fun KeySettings(vm:Studio){
    var key by remember{mutableStateOf("")}
    var model by remember(vm.modelName){mutableStateOf(vm.modelName)}
    val busy=vm.busy!=null
    var advanced by remember{mutableStateOf(model.isNotBlank())}
    var confirm by remember{mutableStateOf(false)}
    Label("Gemini",27,true)
    Gap(8)
    Label(if(vm.keyReady)"Личный ключ сохранён на устройстве." else "Добавь личный ключ из Google AI Studio.",16)
    Gap()
    Label("По твоей команде Google получит текст для проверки, фото для распознавания или тему и недавние вопросы для генерации. Возможна плата по тарифу Google. Ключ хранится на телефоне в зашифрованном виде.",14,color=paint.dim)
    Gap()
    OutlinedTextField(key,{key=it},label={Text(if(vm.keyReady)"Заменить ключ" else "API-ключ")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),enabled=!busy)
    Gap(8)
    TextButton({advanced=!advanced}){Label(if(advanced)"Скрыть выбор модели" else if(model.isBlank())"Модель · автоматически" else "Модель · $model",14,true)}
    if(advanced){
    OutlinedTextField(model,{model=it},label={Text("Модель (необязательно)")},placeholder={Text("Автоматический выбор Flash")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
    Gap(6);Label("Пустое поле — выбор доступной стабильной Flash-модели из списка Google.",13,color=paint.dim)
    }
    if(vm.aiError.isNotEmpty()){Gap(8);Label(vm.aiError,14,true,color=paint.accent)}
    Gap(16)
    Action(if(busy)"Сохранение…" else "Сохранить",!busy && (vm.keyReady || key.isNotBlank())){vm.configure(key,model)}
    if(vm.keyReady)TextButton({confirm=true},enabled=!busy){Label("Удалить ключ",15,true,color=paint.caution)}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Label("Удалить ключ?",22,true)},
        text={Label("Работы и прогресс сохранятся. Для новой проверки понадобится ключ.")},
        confirmButton={TextButton({vm.removeKey();key="";confirm=false;vm.sheet=null},enabled=!busy){Label("Удалить",16,true)}},
        dismissButton={TextButton({confirm=false}){Label("Отмена")}})

}

@Composable fun AiReview(vm:Studio,w:Work) {
    val c=paint
    val initial=remember(w.aiFirst,w.first,w.mode,w.index){w.firstReview()}
    val revision=remember(w.aiRevision,w.reviewedText,w.text,w.mode,w.index){w.lastReview()}
    val working=vm.busy==w.id
    Gap(14)
    Label("Разбор письма",21,true)
    Label("Gemini · оценка приблизительная",13,color=c.dim)
    Gap(8)
    if(initial==null) {
        Paper {
            Label("Сначала найди проблему",18,true)
            Gap(5);Label(if(w.paper!=null)"В Google уйдут задание и сверенный текст без снимков. Оценка до 50 баллов учитывает содержание, структуру и язык." else "AI выделит важные ошибки и задаст вопросы для самостоятельной правки. Письменный ответ будет отправлен в Google.",14,color=c.dim)
            Gap(12);Action(if(working)"Проверяю…" else if(vm.keyReady)"Проверить с Gemini" else "Подключить Gemini",vm.busy==null && hasKorean(w.first ?: w.text)){vm.analyze(w,false)}
        }
    } else {
        val active=remember(initial,w.ignoredNotes){initial.notes.filterIndexed{i,_->!w.ignores(i)}}
        val toggle:(Int)->Unit={i->vm.save(w.copy(ignoredNotes=w.ignoredNotes xor (1 shl i)))}
        if(revision!=null) {
            Label("После правки",24,true)
            Gap(8);ReviewExcerpt(w.text,null,w.first.orEmpty())
            var compare by remember(w.id){mutableStateOf(false)}
            TextButton({compare=!compare}){Label(if(compare)"Скрыть исходный вариант" else "Исходный вариант",15,true)}
            if(compare){
                ReviewExcerpt(w.first.orEmpty(),active.firstOrNull())
                ReviewDetails(initial,"Первая версия",w,toggle)
            }
            if(initial.scores!=null && revision.scores!=null){
                Paper{
                    Label("Баллы до и после",20,true)
                    listOf("Содержание","Структура","Язык").forEachIndexed{i,name->
                        Gap(6)
                        Row{Label(name,15,modifier=Modifier.weight(1f));Label("${initial.scores[i]} → ${revision.scores[i]} / ${if(i==2)26 else 12}",15,true)}
                    }
                    Gap(6);Label("Оценки Gemini приблизительны. Правка не засчитывается как новая самостоятельная работа.",13,color=c.dim)
                }
                Gap(8)
            }
            ReviewDetails(revision,"Повторная проверка")
        } else {
            val main=active.firstOrNull()
            if(main!=null){
                ReviewExcerpt(w.first.orEmpty(),main)
                Gap(10)
            }
            ReviewDetails(initial,"Первая версия",w,toggle)
        }
        if(!w.excluded && active.any{it.skill==Skill.WORDS && it.type=="error"}){
            Gap(8);Action("Изучить лексику из ошибок",secondary=true){
                vm.back();vm.words.current=null;vm.words.query="";vm.words.group="Все темы";vm.words.filter="Из ошибок";vm.tab=4
            }
        }
        TextButton({vm.save(w.copy(excluded=!w.excluded))}){
            Label(if(w.excluded)"Вернуть разбор в карту" else "Исключить разбор из карты",14,true,color=c.accent)
        }
        if(w.excluded)Label("Эта работа не влияет на рекомендации и повторы.",14,color=c.dim)
        if(w.text!=w.first && revision==null)Label("При повторной проверке Gemini получит обе версии и прежние замечания.",14,color=c.dim)
        if(!w.submitted) {
            Gap(8)
            if(w.text!=(w.first ?: "")){
                if(revision==null) Action(if(working)"Проверяю…" else "Проверить исправленный текст",vm.busy==null){vm.analyze(w,true)}

            }
        } else {
            if(revision==null && w.text!=(w.first ?: "")){Gap();Action(if(working)"Проверяю…" else "Проверить исправленный текст",vm.busy==null){vm.analyze(w,true)}}
            Gap(10);Action("Применить навык на новой теме",vm.busy==null,secondary=true){vm.transfer(w)}
        }
    }
    if(vm.aiError.isNotBlank() && vm.busy==null){Gap(8);Label(vm.aiError,14,true,color=c.accent)}
    Gap()
}

@Composable private fun ReviewDetails(f:Feedback,title:String,work:Work?=null,toggle:((Int)->Unit)?=null){
    val c=paint
    Paper {
        Label(title,14,true,color=c.accent)
        Gap(6)
        f.scores?.let{scores->
            Row(verticalAlignment=Alignment.Bottom){Label(scores.sum().toString(),33,true);Label(" / 50",17,color=c.dim)}
            listOf("Содержание","Структура","Язык").forEachIndexed{i,t->
                val max=listOf(12,12,26)[i]
                Row(verticalAlignment=Alignment.CenterVertically){Label(t,14,modifier=Modifier.weight(1f));Label("${scores[i]}/$max",14,true)}
                Box(Modifier.fillMaxWidth().height(4.dp).background(c.hair,RoundedCornerShape(4.dp))){
                    Box(Modifier.paperFill(scores[i].toFloat()/max).fillMaxHeight().background(c.gold,RoundedCornerShape(4.dp)))
                }
                Gap(6)
            }
        }
        Gap(6);Label(f.summary,15)
        AuditView(f)
        Gap(6);Label("Фокус · "+f.focus.label,14,true,color=c.accent)
    }
    if(f.notes.isEmpty()){Gap(8);Label("AI не отметил конкретных ошибок. Это не гарантирует безошибочность текста.",14,color=c.dim)}
    var all by remember(f){mutableStateOf(false)}
    val displayed=if(all || work!=null && work.ignoredNotes!=0)f.notes else f.notes.take(1)
    displayed.forEachIndexed{i,n->
        Gap(8)
        Paper {
            Label(n.skill.label+" · "+if(n.type=="error")"Ошибка" else "Улучшение",13,true,color=c.accent)
            if(i>0 || title!="Первая версия" || work?.ignores(i)==true){Gap(5);Label(n.quote,19,true)}
            if(work!=null && toggle!=null){
                val ignored=work.ignores(i)
                TextButton({toggle(i)}){Label(if(ignored)"Вернуть замечание" else "Не учитывать в плане",14,true,color=c.accent)}
                if(ignored){
                    Label("Исключено из рекомендаций и повторений. Оценка сохранена.",14,color=c.dim)
                    return@Paper
                }
            }
            Gap(5);Label("Что уточнить",17,true);Label(n.hint,15)
            var level by remember(n){mutableIntStateOf(0)}
            if(level>=1){Gap(6);Label(n.explanation,14,color=c.dim)}
            if(level>=2){Gap(6);Label("Вариант исправления",14,true);Label(n.correction,18,true)}
            if(level<2)TextButton({level++}){Label(if(level==0)"Объяснение" else "Показать вариант",14,true,color=c.accent)}
        }
    }
    if(f.notes.size>1 && (work==null || work.ignoredNotes==0))TextButton({all=!all}){Label(if(all)"Свернуть" else "Все замечания · "+f.notes.size,14,true,color=c.accent)}
    Gap(8);Label(f.next,15,true)
}

@Composable fun CoachHome(vm:Studio,p:Progress) {
    val c=paint
    val data=vm.coach
    ProgressOverview(vm,p,data)
    Heading("Мои работы")
    val history=remember(p){p.finished.asSequence().filterNot{it.excluded}.flatMap{w->
        w.learningReview()?.notes.orEmpty().filter{it.type=="error"}.map{w to it}
    }.toList()}
    var errors by remember{mutableStateOf(false)}
    var essays by remember{mutableStateOf(false)}
    Paper{
        Tile("note","Мои эссе",if(essays)"Свернуть" else "Тексты и оценки за первые версии"){essays=!essays}
        PaperReveal(essays){
            if(data.recent.isEmpty())Label("Здесь появятся результаты самостоятельных эссе.",14,color=c.dim)
            else {
                val earliest=data.recent.last()
                val latest=data.recent.first()
                if(earliest.id!=latest.id)Paper {
                    Label("Динамика исходных работ",14,true,color=c.accent)
                    Gap(6)
                    Label("${earliest.firstReview()?.scores?.sum() ?: "—"} → ${latest.firstReview()?.scores?.sum() ?: "—"} / 50",26,true)
                    Label("Разные темы и условия; оценки AI приблизительные.",13,color=c.dim)
                }
                data.recent.take(4).forEach{w->
                val score=w.firstReview()?.scores?.sum()
                Tile("note",w.title,"Исходный текст · ${lengthOf(w.first.orEmpty())} знаков · "+(score?.let{"$it/50 AI"} ?: "Без оценки")){vm.open(w.id)}
            }
            }
        }
        DividerLine()
        Tile("repeat","Мои ошибки",if(errors)"Свернуть" else "Что исправить после проверки · ${history.size}"){errors=!errors}
        PaperReveal(errors){
            var showAll by remember{mutableStateOf(false)}
            if(history.isEmpty())Label("Здесь появятся фрагменты проверенных работ.",14,color=c.dim)
            (if(showAll)history else history.take(5)).forEach{(work,note)->
                Tile("repeat",note.quote,note.skill.label+" · "+dayName(work.day!!)){vm.open(work.id)}
            }
            if(history.size>5)TextButton({showAll=!showAll}){Label(if(showAll)"Свернуть" else "Все ошибки · "+history.size)}
        }
    }
    Gap(20)
}
@Composable fun SkillPanel(vm:Studio){
    val skill=vm.skillPick
    var theme by remember(skill){mutableStateOf("")}
    Label(skill.label,25,true)
    val data=vm.coach
    Gap(6);Label(data.reason(skill,vm.today),15,color=paint.dim)
    val due=data.due.find{it.skill==skill && it.nextDay<=vm.today}
    if(due!=null){
        val progress=vm.progress
        val draft=progress.all.firstOrNull{!it.submitted && it.mode==Mode.TARGET && it.targetSkill==skill.name && it.parent==due.originId && !it.assistance}
        val target=remember(progress,skill){reviewTarget(skill,progress.all)}
        Gap()
        if(draft!=null)Action("Продолжить повторение"){vm.open(draft.id)}
        else if(target!=null)Action("Повторить на новой теме"){vm.addTarget(target,due.originId)}
        Label("Для зачёта нужна проверка Gemini и самостоятельный ответ на новую тему.",14,color=paint.dim)
    }
    if(skill==Skill.LOGIC || skill==Skill.CLARITY){
        Gap(12)
        Action(if(skill==Skill.LOGIC)"Собери аргумент" else "Расширь фразу"){vm.recommendLab(skill)}
    }
    val stage=data.stages[skill]
    Gap(8)
    Label(when(stage){null->"Пока нет подтверждённых повторений";4->"Четыре переноса на новые темы";else->"Самостоятельное применение · $stage из 4"},15,true,color=paint.accent)
    data.due.find{it.skill==skill && it.nextDay>vm.today}?.let{Label("Повторение · "+dayName(it.nextDay),14)}
    data.examples[skill]?.let{(work,n)->
        Gap();Label("Из твоей работы",14,true,color=paint.accent)
        Label(n.quote,18,true);Gap(4);Label(n.hint,15)
        TextButton({vm.open(work.id)}){Label("Открыть разбор",15,true)}
    }
    Label(levelCue(stage ?: 0),17,true)
    Gap(8);Label("Напиши ответ на новую тему без вариантов. После проверки исправь ошибки и повтори навык позже.",15)
    Gap(12)
    OutlinedTextField(theme,{theme=it.take(180)},label={Text("Тема по желанию")},modifier=Modifier.fillMaxWidth())
    Gap(5);Label("Gemini получит навык, подсказку, тему и до пяти недавних вопросов.",13,color=paint.dim)
    Gap(12);Action(if(vm.busy=="generate")"Создаю…" else "Создать практику Gemini",vm.busy==null){vm.generate(skill,theme,vm.skillParent)}
    if(vm.aiError.isNotBlank()){Gap(8);Label(vm.aiError,14,true,color=paint.accent)}
    Gap(8);Action("Встроенный урок",secondary=true){vm.choose(lessonFor(skill,vm.progress))}
}

@Composable private fun AuditView(f:Feedback){
    val a=f.audit ?: return
    val c=paint
    if(a.uses.isNotEmpty()){
        Gap();Label("Уместная лексика · Gemini",16,true)
        a.uses.forEach{(ko,quote)->Gap(6);Label(ko,16,true,color=c.accent);Label(quote,14)}
    }
    if(a.changes.isNotEmpty()){
        Gap();Label("Что изменилось",17,true)
        a.changes.forEachIndexed{i,t->Gap(4);Label("${i+1}. $t",15)}
    }
    if(a.coverage.isNotEmpty()){
        Gap();Label("Три вопроса задания",17,true)
        a.coverage.forEachIndexed{i,item->
            Gap(8)
            Label("Вопрос ${i+1} · "+when(item.state){"full"->"Раскрыт";"partial"->"Частично";else->"Пропущен"},15,true,color=c.accent)
            if(item.quote.isNotBlank())Label(item.quote,16)
            Label(item.why,14,color=c.dim)
        }
        var show by remember(f){mutableStateOf(false)}
        TextButton({show=!show}){Label(if(show)"Скрыть обоснование" else "Почему такие баллы?",15,true,color=c.accent)}
        PaperReveal(show){
            a.reasons.forEachIndexed{i,r->Label(listOf("Содержание","Структура","Язык")[i],14,true);Label(r,14);Gap(6)}
        }
    }
    f.applied?.let{ok->
        Gap();Label(if(ok)"Навык применён по оценке AI" else "Навык ещё нужно показать",15,true)
        if(ok)Label(a.proof,17)
    }
}
