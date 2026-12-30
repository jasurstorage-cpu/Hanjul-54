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
    val busy=vm.busy=="settings"
    Label("Gemini",27,true)
    Gap(8)
    Label(if(vm.keyReady)"Личный ключ сохранён на устройстве." else "Добавь личный ключ из Google AI Studio.",16)
    Gap()
    Label("При нажатии «Проверить» или «Создать задание» выбранный текст и условие отправляются напрямую в Google. Возможны ограничения и платные запросы. Ключ хранится зашифрованным на телефоне, но локальное хранение не исключает риск компрометации.",14,color=paint.dim)
    Gap()
    OutlinedTextField(key,{key=it},label={Text(if(vm.keyReady)"Заменить ключ" else "API-ключ")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),enabled=!busy)
    Gap(8)
    OutlinedTextField(model,{model=it},label={Text("Модель (необязательно)")},placeholder={Text("Автоматический выбор Flash")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
    Gap(6);Label("Пустое поле — выбор доступной стабильной Flash-модели из списка Google.",13,color=paint.dim)
    if(vm.aiError.isNotEmpty()){Gap(8);Label(vm.aiError,14,true,color=paint.accent)}
    Gap(16)
    Action(if(busy)"Сохранение…" else "Сохранить",!busy && (vm.keyReady || key.isNotBlank())){vm.configure(key,model)}
    if(vm.keyReady){Gap(8);TextButton({vm.removeKey();key=""},enabled=!busy){Label("Удалить ключ",15,true,color=paint.accent)}}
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
        ReviewDetails(initial,"Первая версия")
        if(!w.excluded && initial.notes.any{it.skill==Skill.WORDS && it.type=="error"}){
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
                else ReviewDetails(revision,"После правки")
            }
        } else {
            if(revision!=null){Gap();ReviewDetails(revision,"После правки")}
            else if(w.text!=(w.first ?: "")){Gap();Action(if(working)"Проверяю…" else "Проверить исправленный текст",vm.busy==null){vm.analyze(w,true)}}
            Gap(10);Action("Применить навык на новой теме",vm.busy==null,secondary=true){vm.transfer(w)}
        }
    }
    if(vm.aiError.isNotBlank() && vm.busy==null){Gap(8);Label(vm.aiError,14,true,color=c.accent)}
    Gap()
}

@Composable private fun ReviewDetails(f:Feedback,title:String){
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
                    Box(Modifier.fillMaxWidth(scores[i].toFloat()/max).fillMaxHeight().background(c.accent,RoundedCornerShape(4.dp)))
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
    val displayed=if(all)f.notes else f.notes.take(3)
    displayed.forEachIndexed{i,n->
        Gap(8)
        Paper {
            Label(n.skill.label+" · "+if(n.type=="error")"Ошибка" else "Улучшение",13,true,color=c.accent)
            Gap(5);Label(n.quote,19,true)
            Gap(5);Label(n.hint,15)
            var level by remember(n){mutableIntStateOf(0)}
            if(level>=1){Gap(6);Label(n.explanation,14,color=c.dim)}
            if(level>=2){Gap(6);Label(n.correction,18,true)}
            if(level<2)TextButton({level++}){Label(if(level==0)"Объяснение" else "Показать вариант",14,true,color=c.accent)}
        }
    }
    if(f.notes.size>3)TextButton({all=!all}){Label(if(all)"Свернуть" else "Все замечания · "+f.notes.size,14,true,color=c.accent)}
    Gap(8);Label(f.next,15,true)
}

@Composable fun CoachHome(vm:Studio,p:Progress) {
    val c=paint
    val data=vm.coach
    val due=data.due.firstOrNull{it.nextDay<=p.today}
    Row(verticalAlignment=Alignment.CenterVertically){
        Label("한 줄 54",26,true,Modifier.weight(1f))
        IconButton({vm.sheet=Sheet.SETTINGS},Modifier.semantics{contentDescription="Настройки"}){Glyph("settings")}
    }
    Gap(8)
    Label("Моя студия",31,true)
    Label("Твой персональный план письма.",15,color=c.dim)
    Gap(12)
    RouteChoice(vm)
    Gap(14)
    val intensive=vm.training=="intensive"
    if(intensive)IntensivePanel(vm,p)
    p.draft?.takeUnless{intensive && (it.parent.startsWith("path7:") || it.parent.endsWith(":path7"))}?.let{w->
        Paper {Label("Продолжить",13,true,color=c.accent);Gap(5);Label(w.title,20,true);Gap(8);Action("Открыть черновик"){vm.open(w.id)}}
        Gap(12)
    }
    if(data.reviews==0 && !intensive){
        Paper {
            Label("Начни с диагностики",23,true)
            Gap(5);Label("Три вопроса · 30 минут. Напиши столько, сколько сможешь. Разбор определит слабые места.",15)
            Gap(12);Action("Диагностическое эссе"){vm.start(Mode.ESSAY,diagnosticIndex,30)}
            if(!vm.keyReady){Gap(7);TextButton({vm.sheet=Sheet.AI_SETTINGS}){Label("Подключить Gemini для проверки",14,true,color=c.accent)}}
        }
    }else if(data.reviews>0){
        Paper {
            Label(if(due!=null)"Повторение по расписанию" else "Следующий шаг",13,true,color=c.accent)
            Gap(5);Label((due?.skill ?: data.focus ?: Skill.LOGIC).label,22,true)
            Gap(5)
            Label(if(due!=null)"Новая тема для проверки освоенного навыка." else "Рекомендация по последним проверенным работам.",15,color=c.dim)
            Gap(12)
            val skill=due?.skill ?: data.focus ?: Skill.LOGIC
            val count=data.evidence[skill] ?: 0
            if(count>0)Label("Работ с этой ошибкой · $count",14,true)
            Label(levelCue(data.stages[skill] ?: 0),15)
            Gap(8);Label("В Gemini уйдут подсказка и недавние темы.",13,color=c.dim);Gap(6)
            Action(if(vm.busy=="generate")"Создаю…" else "Новая практика",vm.busy==null){vm.generate(skill,if(due!=null)"Новая тема, проверка без подсказок. Предыдущая практика: "+(p.all.firstOrNull{it.id==due.originId}?.question ?: "") else "",due?.originId ?: "")}
            Gap(8);Action("Урок по навыку",secondary=true){vm.choose(lessonFor(skill,p))}
        }
    }
    if(vm.aiError.isNotBlank() && vm.busy==null){Gap(8);Label(vm.aiError,14,true,color=c.accent)}
    val repeatCount=vm.words.records.values.count{it.due<=p.today}
    if(repeatCount>0 || data.focus==Skill.WORDS){
        Tile("lex","Активная лексика",if(repeatCount>0)"Повторить сегодня · "+repeatCount else "От выражения к абзацу"){
            vm.words.current=null;vm.tab=4
        }
    }
    Heading("Карта навыков")
    Label(if(data.reviews==0)"Появится после первой проверки. Сейчас данных о твоих навыках нет." else "Число работ с ошибкой среди последних шести проверок. Каждая работа учитывается один раз на навык.",14,color=c.dim)
    Gap(8)
    Skill.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
            for(skill in pair){
                val n=data.evidence[skill] ?: 0
                val selected=skill==data.focus && data.reviews>0
                val shape=RoundedCornerShape(12.dp)
                Column(Modifier.weight(1f).clip(shape).background(if(selected)c.soft else c.paper)
                    .border(1.dp,if(selected)c.accent else c.hair,shape)
                    .clickable{vm.skillPick=skill;vm.skillParent="";vm.sheet=Sheet.SKILL}
                    .heightIn(min=76.dp).padding(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Label(if(data.reviews==0)"—" else "$n",20,true,Modifier.weight(1f),c.accent)
                        Glyph("next",16,c.dim)
                    }
                    Gap(3);Label(skill.label,14,true)
                    val step=data.stages[skill]
                    if(step!=null) Label("Перенос · $step/4",13,color=c.dim)
                }
            }
        }
        Gap(7)
    }
    if(data.due.isNotEmpty()){
        Heading("Повторения")
        data.due.take(5).forEach{d->
            Tile("repeat",d.skill.label,if(d.nextDay<=p.today)"Сегодня · попытка ${d.step+1}/4" else dayName(d.nextDay)){
                vm.skillPick=d.skill;vm.skillParent=d.originId;vm.sheet=Sheet.SKILL
            }
        }
    }
    Heading("Мои эссе")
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
    Gap(10);Action("Написать эссе",secondary=true){vm.tab=2}
    Gap(8);Action("Мастерская письма",secondary=true){vm.sheet=Sheet.WORKSHOP}
    Gap(20)
}
@Composable fun RouteChoice(vm:Studio){
    Column {
        Label("Режим обучения",13,true,color=paint.dim);Gap(4)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf("guided" to "Курс","adaptive" to "Мой план","intensive" to "30 дней").forEach{(mode,t)->
                ChipLine(t,vm.training==mode,Modifier.weight(1f)){vm.track(mode)}
            }
        }
    }
}
@Composable fun SkillPanel(vm:Studio){
    val skill=vm.skillPick
    var theme by remember(skill){mutableStateOf("")}
    Label(skill.label,25,true)
    val data=vm.coach
    if(skill==Skill.LOGIC || skill==Skill.CLARITY){
        Gap(12)
        Action(if(skill==Skill.LOGIC)"Собери аргумент" else "Расширь фразу"){vm.recommendLab(skill)}
    }
    val stage=data.stages[skill]
    Gap(8)
    Label(when(stage){null->"Пока нет подтверждённых повторений";4->"Четыре переноса на новые темы";else->"Самостоятельное применение · $stage из 4"},15,true,color=paint.accent)
    data.due.find{it.skill==skill}?.let{Label(if(it.nextDay<=vm.today)"Пора повторить" else "Повторение · "+dayName(it.nextDay),14)}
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
        if(show)a.reasons.forEachIndexed{i,r->Label(listOf("Содержание","Структура","Язык")[i],14,true);Label(r,14);Gap(6)}
    }
    f.applied?.let{ok->
        Gap();Label(if(ok)"Навык применён по оценке AI" else "Навык ещё нужно показать",15,true)
        if(ok)Label(a.proof,17)
    }
}
