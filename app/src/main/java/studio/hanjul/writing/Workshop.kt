package studio.hanjul.writing

import androidx.compose.material3.*
import androidx.compose.runtime.*

private data class ModelParagraph(val title:String,val text:String,val analysis:String,val question:String,val cue:String)
private val paragraphs=listOf(
    ModelParagraph("Причина → результат","수면 부족은 학생들의 학습에 부정적인 영향을 미친다. 잠을 충분히 자지 못하면 수업 시간에 중요한 설명을 놓치기 쉽다. 그 결과 배운 내용을 이해하는 데 더 많은 시간이 필요해진다.","Первое предложение даёт тезис. Второе раскрывает механизм. 그 결과 вводит последствие. Каждый шаг объясняет предыдущий.","운동 부족은 학생들의 생활에 어떤 영향을 미치는가?","Напиши 3 предложения по схеме: тезис, причина, результат."),
    ModelParagraph("Мера → эффект","일회용품 사용을 줄이기 위해서는 개인과 기업의 노력이 모두 필요하다. 개인은 물건을 살 때 장바구니를 이용하고 기업은 재사용할 수 있는 포장재를 제공해야 한다. 이러한 노력이 이어지면 쓰레기 발생량을 줄일 수 있다.","В тезисе два участника. Затем каждому назначено действие. Последнее предложение связывает меры с результатом.","음식물 쓰레기를 줄이기 위해 어떤 노력이 필요한가?","Назови действия двух участников, объясни ожидаемый эффект."),
    ModelParagraph("Позиция → возражение","온라인 수업은 장소의 제약을 줄여 준다는 장점이 있다. 그러나 학생이 모르는 내용을 바로 질문하기 어려울 수도 있다. 따라서 온라인 수업을 확대할 때에는 학생과 교사가 실시간으로 소통할 수 있는 환경을 마련해야 한다.","Первое предложение называет пользу. 그러나 признаёт ограничение. 따라서 предлагает меру, которая отвечает на это ограничение.","재택근무의 장단점을 고려할 때 어떤 제도가 필요한가?","Напиши три связанные фразы: польза, ограничение, решение.")
)
@Composable fun Workshop(vm:Studio) {
    Label("Короткие упражнения",28,true);Gap(7)
    Label("От короткой мысли к абзацу. Каждый шаг сохраняется.",15,color=paint.dim)
    Gap(12);Action("Расширь фразу"){vm.recommendLab(Skill.CLARITY)}
    Gap(8);Action("Собери аргумент",secondary=true){vm.recommendLab(Skill.LOGIC)}
    Gap(18);Label("Разбери образец, затем используй его структуру на другой теме.",15,color=paint.dim)
    var selected by remember{mutableIntStateOf(0)}
    paragraphs.forEachIndexed{i,p->
        ChipLine(p.title,selected==i){selected=i};Gap(5)
    }
    val p=paragraphs[selected]
    Paper {
        Label(p.text,LocalWritingSize.current);Gap(14);DividerLine();Gap(14);Label(p.analysis,15,color=paint.dim)
        Gap(12);Action("Написать без образца"){vm.addTarget(Target(p.title,p.question,p.cue,Skill.LOGIC))}
    }
    Gap(12);Action("Открыть лексику",secondary=true){vm.sheet=null;vm.words.current=null;vm.tab=4}
}
