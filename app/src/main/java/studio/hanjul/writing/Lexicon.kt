package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val views=listOf("Все","Повторить","Из ошибок","Избранное","В эссе","Стиль")
@Composable fun Lexicon(vm:Studio,p:Progress,modifier:Modifier){
    val store=vm.words
    val loaded by produceState<WordHistory?>(null,p){
        value=withContext(Dispatchers.Default){wordHistory(p.all)}
    }
    val h=loaded
    val listState=rememberLazyListState()
    Column(modifier.fillMaxWidth().padding(horizontal=18.dp)){
        if(h==null){Gap(20);Label("Открываю словарь…",18);return@Column}
        val cards=remember(h){h.extra+bank}
        val selected=store.current
        if(selected!=null){
            key(selected.ko){StudyCard(vm,selected,h,cards)}
        } else LibraryList(vm,p,h,cards,listState)
    }
}
@Composable private fun LibraryList(vm:Studio,p:Progress,h:WordHistory,cards:List<Phrase>,list:LazyListState){
    val store=vm.words
    val records=store.records.toMap()
    val fav=store.favorites
    val today=p.today
    val c=paint
    val due=remember(cards,records,today,h){dueList(cards,records,today,h.errors.keys)}
    val newCount=records.values.count{it.started==today}
    val queue=remember(cards,records,fav,h,today){store.practiceNext(cards,today,h.errors.keys)}
    val filter=store.filter
    val query=store.query
    val group=store.group
    val groups=remember(cards){listOf("Все темы")+cards.map{it.group}.distinct()}
    val shown=remember(filter,query,group,records,fav,cards,due,h){
        val term=query.trim()
        val source=when(filter){
            "Повторить"->due
            "Из ошибок"->cards.filter{it.ko in h.errors}
            "Избранное"->cards.filter{it.ko in fav}
            "В эссе"->cards.filter{it.ko in h.uses}
            "Стиль"->cards.filter{it.simple.isNotEmpty()}
            else->cards
        }
        source.filter{v->(group=="Все темы" || v.group==group) && (term.isEmpty() ||
            v.ko.contains(term) || v.ru.contains(term,true) || v.simple.contains(term) || v.example.contains(term))}
    }
    var pick by remember{mutableStateOf(false)}
    LaunchedEffect(filter,group,query){list.scrollToItem(0)}
    Gap(6)
    Row(verticalAlignment=Alignment.CenterVertically){
        Label("Слова для эссе",28,true,Modifier.weight(1f))
        Box{
            TextButton({pick=true}){Label(group,14,true,Modifier.widthIn(max=155.dp),c.accent,2);Glyph("next",15)}
            DropdownMenu(pick,{pick=false}){
                groups.forEach{g->DropdownMenuItem(text={Text(g)},onClick={store.group=g;pick=false})}
            }
        }
    }
    OutlinedTextField(query,{store.query=it.take(90)},singleLine=true,modifier=Modifier.fillMaxWidth(),
        placeholder={Text("Поиск по-корейски или по-русски")},shape=RoundedCornerShape(16.dp),
        trailingIcon=if(query.isEmpty())null else {{IconButton({store.query=""},Modifier.semantics{contentDescription="Очистить"}){Glyph("close")}}})
    Gap(8)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        views.forEach{title->ChipLine(title,filter==title){store.filter=title}}
    }
    Gap(8)
    LazyColumn(Modifier.fillMaxSize().paperEnter(filter to group),state=list,verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)){
        if(filter=="Все" && query.isBlank() && group=="Все темы"){
            item(key="session",contentType="session"){
                Paper{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Label("Сегодня",20,true,Modifier.weight(1f))
                        Label("Повторить · "+due.size,14,true,color=c.accent)
                    }
                    Gap(8);Label(if(newCount<=5)"Новых выражений · $newCount из 5" else "Цель выполнена · $newCount новых выражений",14)
                    Gap(7)
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        repeat(5){Box(Modifier.weight(1f).height(5.dp).background(if(it<newCount)c.accent else c.soft,RoundedCornerShape(3.dp)))}
                    }
                    Gap(12)
                    if(queue!=null)Action(when{due.isNotEmpty()->"Вспомнить без подсказки";newCount>=5->"Ещё одно выражение";else->"Начать практику"}){
                        store.open(queue,due.isNotEmpty())
                    } else Label("Повторения на сегодня закончены.")
                    Gap(6);Label("В эссе · "+h.uses.size+"     Подтвердил AI · "+h.uses.values.count{it.verified},13,color=c.dim)
                }
            }
        }
        if(filter=="Из ошибок" && group=="Все темы" && query.isBlank()){
            if(h.errors.isNotEmpty())item(key="transfer",contentType="summary"){
                Label("На новой теме · ${h.transfers.size} из ${h.errors.size}",18,true)
                Label("Учитываем первую версию эссе без подсказок после последней ошибки. Подтверждено Gemini · ${h.transfers.values.count{it.verified}}",14,color=c.dim)
            }
            itemsIndexed(h.corrections,key={i,a->"fix"+a.first.id+"-"+i},contentType={_,_->"fix"}){_,pair->
                Paper(Modifier.paperClick{vm.open(pair.first.id)}){
                    Label("Из разбора · открыть работу",13,true,color=c.accent)
                    Label(pair.second.quote,16);Label(pair.second.correction,17,true);Label(pair.second.explanation,14,color=c.dim)
                }
            }
        }
        item(key="count",contentType="count"){
            Label(if(shown.isNotEmpty())"Выражения · "+shown.size else when{
                query.isNotEmpty() || group!="Все темы"->"По этим условиям ничего нет. Попробуй другую тему."
                filter=="Повторить"->"На сегодня повторений нет."
                filter=="Из ошибок"->if(h.corrections.isEmpty())"После разбора Gemini здесь появятся исправления лексических ошибок." else "Для этих исправлений пока нет карточек."
                filter=="Избранное"->"Открой выражение и добавь его в избранное."
                else->"Здесь появятся обороты из первых версий самостоятельных эссе."
            },14,true,color=c.dim)
            if(filter=="В эссе")Label("Совпадение по форме ещё не подтверждает правильность. Уместность оценивает Gemini при проверке.",13,color=c.dim)
        }
        items(shown,key={it.ko},contentType={"phrase"}){v->
            val r=records[v.ko]
            val test=r!=null && r.due<=today
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(c.page).border(1.dp,c.hair,RoundedCornerShape(17.dp))
                .paperClick{store.open(v,test || filter=="Стиль")}.padding(14.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Label(if(test)"Пора вспомнить" else v.group,13,true,Modifier.weight(1f),c.accent)
                    if(v.ko in fav)Label("★ ",15,true,color=c.accent)
                    if(r!=null)Label(if(test)"${r.stage}/4" else dayName(r.due),13,color=c.dim)
                    Glyph("next",16,c.dim)
                }
                Gap(4)
                if(!test && filter!="Стиль")Label(v.ko,19,true)
                else if(filter=="Стиль")Label(v.simple,18,true)
                Label(v.ru,15,color=c.dim)
                if(filter=="Из ошибок")Label(when(h.transfers[v.ko]?.verified){
                    true->"Уместно по оценке Gemini"
                    false->"Найдено в новом эссе"
                    null->"Попробуй на другой теме"
                },13,true,color=c.gold)
            }
        }
    }
}

@Composable private fun ColumnScope.StudyCard(vm:Studio,v:Phrase,h:WordHistory,cards:List<Phrase>){
    val store=vm.words
    val today=vm.today
    val c=paint
    var phase by rememberSaveable(v.ko){mutableIntStateOf(if(store.blind)1 else 0)}
    var entry by rememberSaveable(v.ko){mutableStateOf("")}
    val error=h.errors[v.ko]
    val usage=h.uses[v.ko]
    val record=store.records[v.ko]
    val cloze=rememberSaveable(v.ko){store.blind && store.filter!="Стиль" && record?.stage in listOf(0,2) && v.questions.isNotEmpty()}
    val starred=v.ko in store.favorites
    val scroll=rememberScrollState()
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(phase){focus.clearFocus();scroll.scrollTo(0)}
    Row(verticalAlignment=Alignment.CenterVertically){
        IconButton({store.current=null},Modifier.semantics{contentDescription="К словарю"}){Glyph("back")}
        Label(v.group,15,true,Modifier.weight(1f),c.dim)
        TextButton({store.star(v.ko)}){Label(if(starred)"★ В избранном" else "☆ Сохранить",14,true,color=c.accent)}
    }
    Column(Modifier.weight(1f).paperEnter(phase).verticalScroll(scroll)){
        Gap(10);Label(when(phase){0->"Знакомство";1->"По памяти";2->"Точно";else->"Сверь написание"},14,true,color=c.accent)
        Gap(6);Label(v.ru,24,true)
        Gap(15)
        if(phase==1){
            if(cloze){
                Label(v.example.removeSuffix(v.written+".")+"_____.",19,true)
                Gap(8);Label("Заполни пропуск целым оборотом в письменной форме настоящего времени на 다.",15)
            }else{
            if(v.simple.isNotEmpty()){Label("Замени близкое выражение изученным оборотом",15,color=c.dim);Gap(6);Label(v.simple,20,true);Gap(12)}
            Label("Введи выражение целиком в словарной форме на 다. Учитывай частицы и пробелы.",15)
            }
            Gap(8)
            OutlinedTextField(entry,{entry=it.take(100)},modifier=Modifier.fillMaxWidth().semantics{contentDescription="Выражение"},singleLine=true,placeholder={Text("한국어")})
            Gap(12)
            Action("Сверить с карточкой",hasKorean(entry)){
                val ok=if(cloze)canonical(entry)==v.written else v.recall(entry)
                store.record(v,today,ok);phase=if(ok)2 else 3
            }
            TextButton({store.record(v,today,false);phase=3}){Label("Не помню · показать",15,true,color=c.accent)}
        } else {
            if(phase==3){
                if(entry.isNotBlank()){Label("Твоя запись",14,color=c.dim);Label(entry,18)}
                Label(if(cloze)"Ожидалось · "+v.written else "Для этой карточки нужен именно изученный оборот. Другой вариант может быть допустим.",14,color=c.dim);Gap(10)
            }
            Paper{
                Box(Modifier.fillMaxWidth().heightIn(min=112.dp),contentAlignment=Alignment.Center){
                    Label(v.ko,26,true,color=c.ink)
                }
                if(v.simple.isNotEmpty()){Gap(6);Label("Близко по смыслу · "+v.simple,15)}
                Gap(12);DividerLine();Gap(12)
                Label(v.example,LocalWritingSize.current)
                if(v.group!="Мои исправления"){Gap(8);Label("В письменной форме · "+v.written,14,true,color=c.dim)}
            }
            if(record!=null){Gap(10);Label("Следующая проверка · "+dayName(record.due)+"   ·   "+record.stage+"/4",14,true,color=c.accent)}
            if(error!=null){
                Heading("Из твоей работы");Label(error.second.quote,17)
                Gap(4);Label(error.second.explanation,15)
                TextButton({vm.open(error.first.id)}){Label("Открыть разбор",15,true)}
                Paper{
                    Label("После ошибки",19,true,serif=true)
                    Gap(6)
                    val evidence=h.transfers[v.ko]
                    if(evidence==null){
                        Label("Выбери другую тему. Напиши эссе без подсказок и используй оборот, только если он подходит по смыслу.",15)
                        TextButton({vm.tab=2}){Label("Выбрать тему эссе",15,true,color=c.accent)}
                    }else{
                        Label(if(evidence.verified)"Gemini подтвердил уместность" else "Совпадение по форме · уместность не проверена",14,true,color=c.gold)
                        Gap(8);Label(evidence.text,17)
                        TextButton({vm.open(evidence.work.id)}){Label("Открыть эссе",15,true)}
                    }
                }
            }else if(usage!=null){
                Heading(if(usage.verified)"Уместно по оценке AI" else "Совпадение в эссе")
                Label(usage.text,17);TextButton({vm.open(usage.work.id)}){Label("Открыть эссе",15,true)}
            }
            Gap(12)
            if(phase==0)Action("Скрыть и вспомнить"){phase=1}
            else {
                Action("Написать свою фразу"){vm.writePhrase(v)}
                if(phase==3)TextButton({entry="";phase=1}){Label("Ввести ещё раз",15,true,color=c.accent)}
                Gap(6)
                val next=store.practiceNext(cards,today,h.errors.keys)
                if(next!=null)Action(if(store.records.values.count{it.started==today}>=5 && store.records[next.ko]==null)"Продолжить сверх цели" else "Следующее выражение",secondary=true){store.open(next,store.records[next.ko]!=null)}
            }
            if(v.questions.isNotEmpty()){
                Heading("Перенос в текст")
                Label(v.questions.first(),15,color=c.dim);Gap(6)
                for(q in v.questions.drop(1)){
                    Tile("pen",q,"Написать абзац"){vm.addTarget(Target("Абзац · "+v.group,q,"Ответь в 3–4 предложениях. Попробуй передать смысл «"+v.ru+"», если он подходит к теме.",Skill.WORDS),"topic:"+v.ko)}
                }
            }
        }
        Gap(24)
    }
}
