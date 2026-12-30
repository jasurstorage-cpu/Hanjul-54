package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable fun Warmup(vm:Studio,w:Work,d:Drill) {
    val c=paint
    val order=d.kind==Kind.ORDER
    val picks=w.picks.map { it.digitToInt() }
    val right=d.correct(picks)
    val scroll=rememberScrollState()
    LaunchedEffect(w.checked){scroll.scrollTo(0)}
    fun change(ids:List<Int>) {
        vm.save(w.copy(picks=ids.joinToString(""),checked=false,time=System.currentTimeMillis()))
    }
    fun proceed(){ vm.save(w.copy(writing=true)) }
    Column(Modifier.widthIn(max=640.dp).fillMaxSize().padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(vm::back,Modifier.semantics{contentDescription="Назад"}){Glyph("back")}
            Label("Урок "+num(w.index),18,true,Modifier.weight(1f))
            TextButton({proceed()}){Label("К письму",15,true,color=c.accent)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf(c.accent,c.hair).forEach {Box(Modifier.weight(1f).height(4.dp).background(it,RoundedCornerShape(4.dp)))}
        }
        Column(Modifier.weight(1f).verticalScroll(scroll)){
            Gap(18)
            Label("Разминка   ·   "+d.kind.title,14,true,color=c.accent)
            Gap(6);Label(w.title,25,true);Gap()
            if(w.checked) {
                Paper {
                    Label(if(right)"Верно!" else "Попробуй ещё раз",20,true,color=c.accent)
                    Gap(6);Label(d.why,16)
                    if(right){Gap();Label(d.answer(),18,true)}
                }
                Gap()
            }
            Label(d.task,18,true);Gap(8)
            if(order) Label("Нажимай по порядку. Повторное нажатие снимает номер.",14,color=c.dim)
            if(d.kind==Kind.GAP) Label("Выбери вариант для пропуска.",14,color=c.dim)
            if(d.kind==Kind.ODD) Label("Выбери лишнюю фразу.",14,color=c.dim)
            Gap()
            d.layout(w.index).forEachIndexed { pos,id->
                val selectedId=picks.indexOf(id)
                val active=selectedId>=0
                val shape=RoundedCornerShape(16.dp)
                Row(Modifier.fillMaxWidth().clip(shape).background(if(active)c.soft else c.paper)
                    .border(1.dp,if(active)c.accent else c.hair,shape)
                    .semantics{selected=active}
                    .clickable(enabled=!w.checked){
                        change(if(!order) listOf(id) else if(active) picks-id else picks+id)
                    }.heightIn(min=60.dp).padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                    Label(if(order) if(active) "${selectedId+1}" else "·" else "АБВ"[pos].toString(),17,true,Modifier.width(30.dp),c.accent)
                    Label(d.parts[id],17,active,Modifier.weight(1f))
                }
                Gap(9)
            }
            if(!w.checked && picks.isNotEmpty() && (order || d.kind==Kind.GAP)){
                Label(if(order)picks.joinToString(" "){d.parts[it]} else d.task.replace("___",d.parts[picks.first()]),17,color=c.dim)
            }
            Gap()
        }
        Gap(8)
        when {
            !w.checked -> Action("Проверить",picks.size==if(order)3 else 1){vm.save(w.copy(checked=true))}
            right -> Action("Перейти к письму"){proceed()}
            else -> Action("Повторить"){change(emptyList())}
        }
        Gap()
    }
}
