package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

@Composable fun Welcome(vm:Studio){
    var step by rememberSaveable{mutableIntStateOf(0)}
    var route by rememberSaveable{mutableStateOf(vm.training)}
    var count by rememberSaveable{mutableIntStateOf(vm.goal)}
    fun back(){ if(step>0)step-- else vm.closeWelcome() }
    androidx.activity.compose.BackHandler { back() }
    Column(Modifier.widthIn(max=540.dp).fillMaxSize().padding(horizontal=22.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Glyph("pen",22,paint.gold);Gap(8)
            Label("Hanjul54",24,true,Modifier.weight(1f))
            TextButton({back()}){Label(if(step>0 || vm.settings)"Назад" else "Пропустить",14,color=paint.dim)}
        }
        key(step){
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).paperEnter(step)){
                Garland();Gap(18)
                SectionTag("Шаг ${step+1} из 3")
                Gap(12)
                when(step){
                    0->{
                        Label("Добро пожаловать!",32,true)
                        Gap(12)
                        Label("Здесь ты научишься писать эссе на корейском для задания 54 экзамена TOPIK II.",17)
                        Gap(24)
                        Paper{
                            Label("Как проходит занятие",20,true)
                            Gap(14);Label("01   Разбери вопрос")
                            Gap(12);Label("02   Напиши свой ответ")
                            Gap(12);Label("03   Проверь и исправь текст")
                        }
                        Gap(16);Label("Уроки и самопроверка работают без интернета. Gemini можно подключить позже.",15,color=paint.dim)
                    }
                    1->{
                        Label("Как хочешь учиться?",30,true)
                        Gap(16);Paper{RouteChoice(route){route=it}}
                    }
                    else->{
                        Label("Сколько заданий в день?",30,true)
                        Gap(18);Paper{GoalSelector(count){count=it}}
                        Gap(14);Label(if(route=="intensive")"Начнёшь с эссе на 30 минут. Таймер запустится только после нажатия на кнопку в задании."
                            else "Начни с одного задания. Режим и цель можно изменить в настройках.",15,color=paint.dim)
                    }
                }
                Gap(16)
            }
        }
        Gap(10)
        Action(when(step){0->"Давай начнём";1->"Дальше";else->"Сохранить план"}){
            if(step<2)step++ else {
                vm.track(route);vm.daily(count);vm.closeWelcome()
                vm.settings=false;vm.tab=0
            }
        }
        Gap(16)
    }
}

@Composable fun GoalSelector(goal:Int, select:(Int)->Unit){
    Label("Цель на день",18,true)
    Gap(5);Label("Одна завершённая работа считается за одно задание.",14,color=paint.dim)
    Gap(10)
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        (1..5).forEach{i->
            Box(Modifier.weight(1f).heightIn(min=48.dp).background(if(goal==i)paint.accent else paint.soft,CircleShape)
                .semantics{selected=goal==i}.paperClick(role=Role.RadioButton){select(i)},contentAlignment=Alignment.Center){
                Label("$i",16,true,color=if(goal==i)paint.paper else paint.ink)
            }
        }
    }
}

@Composable fun RouteChoice(training:String, select:(String)->Unit){
    val options=listOf(
        Triple("adaptive","Мой план","Начни с урока. Если подключишь Gemini, получишь задания по своим ошибкам."),
        Triple("guided","Уроки по порядку","96 уроков от первой фразы до эссе. Подойдёт для старта."),
        Triple("intensive","30 дней","Пиши эссе на время и тренируйся между ними. Задания открываются по порядку.")
    )
    Label("Режим обучения",18,true)
    Gap(4)
    options.forEachIndexed{i,(id,name,detail)->
        val chosen=training==id
        if(i>0)DividerLine()
        Row(Modifier.fillMaxWidth().semantics{selected=chosen}.paperClick(role=Role.RadioButton){select(id)}.padding(vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Label(name,16,true)
                Gap(3);Label(detail,14,color=paint.dim)
            }
            Gap(10)
            Box(Modifier.size(21.dp).border(2.dp,if(chosen)paint.accent else paint.hair,CircleShape)
                .padding(5.dp).background(if(chosen)paint.accent else androidx.compose.ui.graphics.Color.Transparent,CircleShape))
        }
    }
}

@Composable fun PreferencesPage(vm:Studio){
    Column(Modifier.widthIn(max=560.dp).fillMaxSize().padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Label("Настройки",28,true,Modifier.weight(1f))
            TextButton({vm.settings=false}){Label("Готово",16,true,color=paint.accent)}
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
            Garland()
            Gap(12);SectionTag("Оформление");Gap(8)
            Paper{
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf(cream,coal).forEach{sample->
                        val active=sample.dark==vm.darkPaper
                        val shape=androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                        Column(Modifier.weight(1f).background(sample.base,shape)
                            .border(if(active)2.dp else 1.dp,if(active)paint.ink else paint.hair,shape)
                            .semantics{selected=active}.paperClick(role=Role.RadioButton){vm.appearance(sample.dark)}
                            .padding(12.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Label("한",22,true,Modifier.weight(1f),sample.ink)
                                if(active)Glyph("check",18,sample.ink)
                            }
                            Gap(6);Label(sample.name,14,true,color=sample.ink)
                        }
                    }
                }
                Gap(15);DividerLine();Gap(12)
                Label("Размер текста при письме",17,true,serif=true)
                Gap(8)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf(17,19,22).forEachIndexed{i,n->
                        ChipLine(listOf("S","M","L")[i],vm.writingSize==n,Modifier.weight(1f)){vm.resizeText(n)}
                    }
                }
                Gap(12)
                Label("한 줄씩 써 봐요.",vm.writingSize,modifier=Modifier.paperEnter(vm.writingSize))
                Gap(12);DividerLine();Gap(4)
                Row(Modifier.fillMaxWidth().toggleable(vm.reduceMotion,role=Role.Switch,
                    onValueChange=vm::setMotionReduced).heightIn(min=52.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Label("Уменьшить анимацию",16,true,Modifier.weight(1f))
                    Gap(6)
                    Switch(checked=vm.reduceMotion,onCheckedChange=null)
                }
            }
            Gap(18);SectionTag("Мои занятия");Gap(8)
            Paper{
                OutlinedTextField(vm.displayName,vm::rename,label={Text("Имя для приветствия")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Gap(16);GoalSelector(vm.goal,vm::daily)
            }
            Gap(12)
            Paper{RouteChoice(vm.training,vm::track)}
            Gap(8)
            Label("Изменения сохраняются сразу. При смене режима работы остаются в тетради.",14,color=paint.dim)
            Gap(12)
            Paper{
                Tile("settings","Gemini",if(vm.keyReady)"Ключ сохранён · управление" else "Не подключён · по желанию"){vm.openConnection()}
                DividerLine()
                Tile("book","Как начать","Выбрать режим и цель заново"){vm.showWelcome()}
            }
            Gap(16)
            Label("Hanjul54 · 0.14.3",13,color=paint.dim)
            Gap(20)
        }
    }
}
