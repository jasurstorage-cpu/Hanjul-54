package studio.hanjul.writing

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

@Composable fun ManuscriptEditor(vm:Studio,w:Work,m:Manuscript){
    val c=paint
    val focus=LocalFocusManager.current
    val scroll=rememberScrollState()
    val pending=vm.busy!=null
    val reading=vm.busy=="read:"+w.id
    LaunchedEffect(m.step){focus.clearFocus();scroll.scrollTo(0)}
    Column(Modifier.widthIn(max=640.dp).fillMaxSize().padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(vm::back,Modifier.semantics{contentDescription="Назад"}){Glyph("back")}
            Label("Рукописное эссе",19,true,Modifier.weight(1f))
            IconButton({vm.sheet=Sheet.REMOVE},Modifier.semantics{contentDescription="Удалить"}){Glyph("delete",19)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("Задание","Снимки","Сверка").forEachIndexed{i,title->
                Column(Modifier.weight(1f)){
                    Box(Modifier.fillMaxWidth().height(4.dp).background(if(i<=m.step)c.gold else c.hair))
                    Gap(6);Label((i+1).toString()+"  "+title,14,true,color=if(i==m.step)c.gold else c.dim)
                }
            }
        }
        Gap(8)
        Column(Modifier.weight(1f).paperEnter(m.step).verticalScroll(scroll)){
            Gap(8)
            when(m.step){
                0->QuestionStep(vm,w,m)
                1->PhotoStep(vm,w,m)
                2->CompareStep(vm,w,m)
            }
            Gap(12)
        }
        if(vm.aiError.isNotEmpty() && m.step==1)Label(vm.aiError,14,true,color=c.accent)
        Gap(6)
        when(m.step){
            0->Action("К снимкам",m.validTask){vm.updatePaper(w,m.copy(step=1))}
            1->Action(when{
                reading->"Читаю рукопись…"
                vm.busy=="photo:"+w.id->"Готовлю снимок…"
                !vm.keyReady->"Подключить Gemini"
                else->"Распознать с Gemini"
            },!pending && (!vm.keyReady || m.pages.isNotEmpty())){
                if(!vm.keyReady)vm.sheet=Sheet.AI_SETTINGS else vm.readPages(w)
            }
            2->Action("Текст сверил · к разбору",w.canConfirm()){vm.confirmPaper()}
        }
        Gap(10)
    }
}
@Composable private fun QuestionStep(vm:Studio,w:Work,m:Manuscript){
    val c=paint
    Label("О чём эссе?",27,true)
    Gap(6);Label("Для проверки нужны тема и три вопроса. Выбери задание, по которому ты писал.",15,color=c.dim)
    Gap(12)
    var customDraft by remember{mutableStateOf(m.custom ?: Topic("Своё задание","",List(3){""}))}
    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
        ChipLine("Из курса",m.custom==null,Modifier.weight(1f)){vm.updatePaper(w,m.copy(custom=null))}
        ChipLine("Своё",m.custom!=null,Modifier.weight(1f)){vm.updatePaper(w,m.copy(custom=customDraft))}
    }
    Gap(14)
    val t=m.custom
    if(t!=null){
        fun update(topic:Topic){
            customDraft=topic
            vm.updatePaper(w,m.copy(custom=topic))
        }
        OutlinedTextField(t.korean,{if(it.length<=300)update(t.copy(korean=it))},Modifier.fillMaxWidth(),label={Text("Тема")})
        t.tasks.forEachIndexed{i,task->
            Gap(6)
            OutlinedTextField(task,{v->if(v.length<=600)update(t.copy(tasks=t.tasks.mapIndexed{n,s->if(i==n)v else s}))},
                Modifier.fillMaxWidth(),label={Text("Вопрос "+(i+1))})
        }
        Gap(8);Label("Скопируй три разных вопроса из условия. Не вводи имя и номер участника.",14,color=c.dim)
    }else{
        var picking by remember{mutableStateOf(false)}
        Paper{
            Label(w.essayTopic.korean,21,true)
            Gap(5);Label(w.essayTopic.title,15,color=c.dim)
            TextButton({picking=!picking}){Label(if(picking)"Закрыть список" else "Сменить тему",15,true,color=c.accent)}
            if(picking)topics.forEachIndexed{i,topic->
                Tile("book",topic.title,done=i==w.index){vm.updatePaper(w,m,index=i);picking=false}
            }else w.essayTopic.tasks.forEachIndexed{i,s->
                Gap(9);Label((i+1).toString()+".  "+s,16)
            }
        }
    }
    Gap(14);Label("Сначала сверишь текст со снимком. Оценка до 50 баллов доступна отдельным запросом.",14,color=c.dim)
}

@Composable private fun PhotoStep(vm:Studio,w:Work,m:Manuscript){
    val c=paint
    val idle=vm.busy==null
    var cameraId by rememberSaveable{mutableStateOf<String?>(null)}
    var error by remember{mutableStateOf("")}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)vm.importPage(w.id,uri)
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->
        val id=cameraId
        cameraId=null
        if(id!=null){
            if(ok)vm.importPage(w.id,null,id)
            else vm.viewModelScope.launch(Dispatchers.IO){vm.photos.cameraFile(id).delete()}
        }
    }
    Label("Листы по порядку",25,true)
    Gap(4);Label(w.essayTopic.korean,16,true,color=c.accent)
    TextButton({vm.updatePaper(w,m.copy(step=0))},enabled=idle){Label("Изменить задание",14,true)}
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        ChipLine("원고지",m.grid,Modifier.weight(1f)){if(idle)vm.updatePaper(w,m.copy(grid=true))}
        ChipLine("Бумага",!m.grid,Modifier.weight(1f)){if(idle)vm.updatePaper(w,m.copy(grid=false))}
    }
    Gap(12)
    if(m.pages.isEmpty()){
        Paper{
            Label("До трёх страниц",19,true)
            Gap(7);Label("Сними каждый лист сверху при ровном свете. Оставь все строки в кадре. Закрой имя и номер участника.",15)
            Gap(7);Label(if(m.grid)"На бланке должны быть видны границы клеток." else "Положи лист ровно и расправь сгибы.",14,color=c.dim)
        }
    }else PageViewer(vm,m,w)
    if(m.pages.size<MAX_PAGES){
        Gap(10)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f)){Action("Камера",idle,true){
                error=""
                vm.viewModelScope.launch{
                    try{
                        val (id,uri)=withContext(Dispatchers.IO){vm.photos.camera()}
                        if(vm.current?.id==w.id){cameraId=id;camera.launch(uri)}
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){error="Камера недоступна. Выбери фото из галереи."}
                }
            }}
            Box(Modifier.weight(1f)){Action("Галерея",idle,true){
                error=""
                try{gallery.launch("image/*")}catch(_:Exception){error="Не удалось открыть галерею."}
            }}
        }
    }
    if(error.isNotBlank())Label(error,14,true,color=c.accent)
    Gap(10)
    Label("Снимки сохраняются в приложении. При распознавании все выбранные листы отправятся в Google с твоим ключом Gemini.",14,color=c.dim)
    if(m.pages.isNotEmpty())TextButton({vm.updatePaper(w,m.copy(step=2))},enabled=idle){Label("Ввести текст вручную",15,true,color=c.accent)}
}

@Composable private fun CompareStep(vm:Studio,w:Work,m:Manuscript){
    val c=paint
    var reset by remember{mutableStateOf(false)}
    Label("Сверь с оригиналом",24,true)
    Gap(6);Label("Исправь только ошибки чтения. Сохрани свои окончания, пробелы и опечатки для разбора.",15,color=c.dim)
    if(m.pages.size>1){
        Gap(5);Label("Проверь стыки страниц и границы абзацев.",14,true,color=c.accent)
        if(m.original.size==m.pages.size){
            var seams by rememberSaveable{mutableStateOf(false)}
            TextButton({seams=!seams}){Label(if(seams)"Скрыть стыки" else "Сравнить края листов",15,true)}
            if(seams)Paper{
                Label("Как распознаны соседние листы",15,true)
                m.original.zipWithNext().forEachIndexed{i,(a,b)->
                    Gap(8);Label("Лист ${i+1} → ${i+2}",14,true,color=c.dim)
                    Label(a.takeLast(28)+" │ "+b.take(28),17)
                }
                Gap(6);Label("Черта обозначает границу фото. Если нужно, добавь пробел или перенос в тексте ниже.",14,color=c.dim)
            }
        }
    }
    PageViewer(vm,m)
    val count=w.text.count{it=='□' || it=='�'}
    Gap(8)
    Label(if(count>0)"Неразборчиво · $count   Замени каждый □" else "Текст · "+lengthOf(w.text)+" знаков",15,true,color=c.accent)
    val highlight=remember(c){VisualTransformation{source->
        val out=AnnotatedString.Builder(source)
        source.text.forEachIndexed{i,char->if(char=='□' || char=='�')out.addStyle(SpanStyle(background=c.accent,color=c.onAccent),i,i+1)}
        TransformedText(out.toAnnotatedString(),OffsetMapping.Identity)
    }}
    val field=remember{FocusRequester()}
    var value by remember(w.id){mutableStateOf(TextFieldValue(w.text))}
    if(count>0)TextButton({
        val next=value.text.indexOfAny(charArrayOf('□','�'),value.selection.max)
            .takeIf{it>=0} ?: value.text.indexOfAny(charArrayOf('□','�'))
        if(next>=0){
            field.requestFocus()
            value=value.copy(selection=TextRange(next,next+1),composition=null)
        }
    }){Label("Найти следующий □",15,true,color=c.accent)}
    Gap(8)
    OutlinedTextField(value,{if(it.text.length<=12000){
        if(it.text!=value.text)vm.edit(it.text)
        value=it
    }},Modifier.fillMaxWidth().focusRequester(field).semantics{contentDescription="Текст рукописи"},
        minLines=4,maxLines=9,visualTransformation=highlight,textStyle=TextStyle(color=c.ink,fontSize=vm.writingSize.sp,lineHeight=(vm.writingSize+11).sp),
        placeholder={Text("Перенеси текст с листа…")})
    Gap(8);Label("Даже без отметок □ возможны ошибки. После подтверждения эта версия станет исходной. Сеть пока не нужна.",14,color=c.dim)
    TextButton({if(w.text.isEmpty() && m.original.isEmpty())vm.updatePaper(w,m.copy(step=1)) else reset=true}){
        Label("Вернуться к снимкам",15,true)
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text("Начать сверку заново?")},
        text={Text("Текущая расшифровка и её правки удалятся. Снимки и задание останутся.")},
        confirmButton={TextButton({vm.updatePaper(w,m.copy(step=1,original=emptyList()),reset=true)}){Text("Начать заново")}},
        dismissButton={TextButton({reset=false}){Text("Отмена")}})
}

@Composable fun PaperArchive(vm:Studio,m:Manuscript){
    var open by remember{mutableStateOf(false)}
    TextButton({open=!open}){Label(if(open)"Скрыть рукопись" else "Открыть рукопись · "+m.pages.size+" стр.",15,true,color=paint.accent)}
    if(open){
        PageViewer(vm,m)
        val w=vm.current
        if(w!=null && w.reviewing){
            var confirm by remember{mutableStateOf(false)}
            TextButton({confirm=true},enabled=vm.busy==null){Label("Исправить ошибку распознавания",14,true,color=paint.accent)}
            if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Вернуться к сверке?")},
                text={Text("Снимки и сверенный текст останутся. Текущая правка и разбор этой версии удалятся из тетради и карты навыков.")},
                confirmButton={TextButton({vm.recheckPaper()}){Text("Вернуться к сверке")}},
                dismissButton={TextButton({confirm=false}){Text("Отмена")}})
        }
    }
}

@Composable private fun PageViewer(vm:Studio,m:Manuscript,edit:Work?=null){
    var selected by rememberSaveable(m.pages.size){mutableIntStateOf(if(edit==null)0 else m.pages.lastIndex.coerceAtLeast(0))}
    var full by remember{mutableStateOf(false)}
    var original by remember{mutableStateOf(false)}
    val pages=m.pages
    if(pages.isEmpty())return
    val pos=selected.coerceIn(pages.indices)
    val page=pages[pos]
    Row(verticalAlignment=Alignment.CenterVertically){
        Label("Лист "+(pos+1)+" из "+pages.size,15,true,Modifier.weight(1f))
        if(pages.size>1){
            TextButton({selected=pos-1},enabled=pos>0){Text("Назад")}
            TextButton({selected=pos+1},enabled=pos<pages.lastIndex){Text("Далее")}
        }
    }
    key(page){
        Snapshot(vm.photos,page,Modifier.fillMaxWidth().height(155.dp).clip(RoundedCornerShape(14.dp)).background(paint.paper).paperClick{full=true})
        if(full)Magnify(vm.photos,page){full=false}
    }
    m.original.getOrNull(pos)?.let{raw->
        val uncertain=raw.count{it=='□'}
        if(uncertain>0)Label("При распознавании на листе · □ $uncertain",14,true,color=paint.dim)
    }
    TextButton({full=true}){Label("Увеличить снимок",14,true,color=paint.accent)}
    if(edit!=null){
        val idle=vm.busy==null
        Row{
            TextButton({vm.updatePaper(edit,m.copy(pages=pages.map{if(it==page)it.copy(turns=(it.turns+1)%4) else it}))},enabled=idle){Text("Повернуть")}
            if(pos>0)TextButton({
                val moved=pages.toMutableList()
                moved.add(pos-1,moved.removeAt(pos))
                vm.updatePaper(edit,m.copy(pages=moved));selected=pos-1
            },enabled=idle){Text("Раньше")}
            TextButton({vm.updatePaper(edit,m.copy(pages=pages-page));selected=(pos-1).coerceAtLeast(0)},enabled=idle){Text("Убрать")}
        }
    }else m.original.getOrNull(pos)?.let{raw->
        TextButton({original=!original}){Label(if(original)"Скрыть расшифровку" else "Как прочитал Gemini",14,true)}
        if(original)Paper{Label(raw,16)}
    }
}
@Composable private fun Snapshot(images:PaperImages,page:Page,modifier:Modifier,large:Boolean=false){
    var failed by remember{mutableStateOf(false)}
    val image by produceState<Bitmap?>(null,page,large){
        try{value=withContext(Dispatchers.IO){images.preview(page,if(large)2048 else 720)}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }
    Box(modifier,contentAlignment=Alignment.Center){
        val b=image
        if(b!=null)Image(b.asImageBitmap(),"Снимок рукописи",Modifier.fillMaxSize())
        else Label(if(failed)"Не удалось открыть лист" else "Загружаю…",14)
    }
}
@Composable private fun Magnify(images:PaperImages,page:Page,close:()->Unit){
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        var scale by remember{mutableFloatStateOf(1f)}
        var shift by remember{mutableStateOf(Offset.Zero)}
        Column(Modifier.fillMaxSize().background(paint.paper).safeDrawingPadding()){
            Row(verticalAlignment=Alignment.CenterVertically){
                TextButton(close){Text("Закрыть")}
                Spacer(Modifier.weight(1f))
                TextButton({scale=1f;shift=Offset.Zero}){Text("Сбросить")}
                TextButton({scale=(scale+1f).coerceAtMost(6f)}){Text("Увеличить")}
            }
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().pointerInput(page){
                detectTransformGestures{_,pan,zoom,_->
                    scale=(scale*zoom).coerceIn(1f,6f)
                    val dx=size.width*(scale-1)/2
                    val dy=size.height*(scale-1)/2
                    shift=Offset((shift.x+pan.x).coerceIn(-dx,dx),(shift.y+pan.y).coerceIn(-dy,dy))
                }
            }){
                Snapshot(images,page,Modifier.fillMaxSize().graphicsLayer{
                    scaleX=scale;scaleY=scale;translationX=shift.x;translationY=shift.y
                },true)
            }
        }
    }
}
