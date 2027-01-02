package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*

internal fun essayLengthHint(n:Int)=when{
    n<600 -> "Ещё ${600-n} до 600"
    n<=700 -> "В пределах цели"
    else -> "Сверх цели · ${n-700}"
}

@Composable fun ColumnScope.EssayDesk(vm:Studio,w:Work){
    val c=paint
    val focus=LocalFocusManager.current
    val course=w.mode==Mode.COURSE
    val prompts=remember(w.id){
        if(course)w.question.lines() else listOf(w.question)+w.essayTopic.tasks
    }
    var page by rememberSaveable(w.id){mutableIntStateOf(if(w.text.isNotEmpty())2 else if(w.plan.isNotEmpty())1 else 0)}
    var pin by rememberSaveable(w.id){mutableIntStateOf(0)}
    var answer by remember(w.id){mutableStateOf(TextFieldValue(w.text,TextRange(w.text.length)))}
    var plan by remember(w.id){mutableStateOf(TextFieldValue(w.plan,TextRange(w.plan.length)))}
    val n=remember(w.text){lengthOf(w.text)}
    val keyboard=WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    fun select(i:Int){focus.clearFocus();page=i}
    PageTabs(listOf("Задание","План","Текст"),page,::select)
    DividerLine()
    Gap(10)
    if(page==0){
        Column(Modifier.weight(1f).paperEnter(page).verticalScroll(rememberScrollState()).padding(horizontal=4.dp)){
            Label(w.title,26,true)
            Gap(6);Label(prompts.first(),19,true,color=c.gold)
            Gap(12)
            prompts.drop(1).forEachIndexed{i,q->
                DividerLine()
                Row(Modifier.fillMaxWidth().paperClick{pin=i+1;select(2)}.padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
                    if(!course){Label("${i+1}",16,true,color=c.accent);Gap(10)}
                    Label(q,17,modifier=Modifier.weight(1f));Glyph("next",17)
                }
            }
            DividerLine();Gap()
            Label(if(course)lessons[w.index].cue else "Раскрой все три вопроса в одном эссе. Ориентир — 600–700 знаков.",15,color=c.dim)
            Gap(8);Label("Нажми на вопрос, чтобы видеть его во время письма.",14,color=c.dim)
            Gap(16)
        }
        Action("Начать писать"){pin=0;select(2)}
    }else{
        val writing=page==2
        var menu by remember{mutableStateOf(false)}
        Box{
            Row(Modifier.fillMaxWidth().background(c.soft,RoundedCornerShape(14.dp)).paperClick{menu=true}.padding(11.dp),verticalAlignment=Alignment.CenterVertically){
                Label(prompts[pin],16,true,Modifier.weight(1f),lines=if(keyboard)1 else 3)
                Glyph("next",16)
            }
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                prompts.forEachIndexed{i,q->DropdownMenuItem(text={Label(q,15)},onClick={pin=i;menu=false})}
            }
        }
        Gap(8)
        key(page){
            BasicTextField(value=if(writing)answer else plan,onValueChange={value->
                val previous=if(writing)answer else plan
                if(writing)answer=value else plan=value
                if(value.text!=previous.text)vm.edit(value.text,plan=!writing)
            },modifier=Modifier.weight(1f).fillMaxWidth().paperEnter(page).background(c.page,RoundedCornerShape(18.dp)).border(1.dp,c.hair,RoundedCornerShape(18.dp))
                .semantics{contentDescription=if(writing)"Ответ" else "Заметки к эссе"}.padding(14.dp),
                textStyle=TextStyle(fontSize=vm.writingSize.sp,lineHeight=(vm.writingSize+12).sp,color=c.ink),
                cursorBrush=SolidColor(c.accent),decorationBox={inner->
                    Box(Modifier.fillMaxSize()){
                        if((if(writing)answer else plan).text.isEmpty())
                            Label(if(writing)"Начни первый абзац…" else "Запиши тезис, доводы и пример. План останется в черновике.",16,color=c.dim)
                        inner()
                    }
                })
        }
        Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
            Label(if(writing)"$n / 700" else "Заметки",15,true,Modifier.weight(1f))
            Label(if(writing)essayLengthHint(n) else "В ответ не входит",13,color=if(writing && n>700)c.caution else c.dim)
        }
        if(writing){
            Box(Modifier.fillMaxWidth().height(4.dp).background(c.hair,CircleShape)){
                Box(Modifier.paperFill(n/700f).fillMaxHeight().background(c.gold,CircleShape))
            }
            Gap(8)
        }
        if(!keyboard){
            if(writing)Action(if(w.timed)"Сдать эссе" else "К самопроверке",hasKorean(w.text)){focus.clearFocus();vm.review()}
            else Action("К тексту"){select(2)}
        }
    }
    Gap(8)
}
