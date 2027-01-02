package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.*

fun changedSpan(before:String,after:String):IntRange? {
    val start=before.commonPrefixWith(after).length
    val end=after.length-before.drop(start).commonSuffixWith(after.drop(start)).length
    if(start>=end)return null
    return (if(after[start].isLowSurrogate())start-1 else start) until
        (if(after[end-1].isHighSurrogate() && end<after.length)end+1 else end)
}

@Composable fun ReviewExcerpt(source:String,note:Note?,before:String?=null){
    val range=remember(source,note,before){
        if(before!=null)changedSpan(before,source)
        else note?.quote?.let{q->source.indexOf(q).takeIf{it>=0}?.let{it until it+q.length}}
    }
    val c=paint
    val line=remember(source,range,before,c){
        buildAnnotatedString {
            append(source)
            if(range!=null)addStyle(SpanStyle(background=if(before==null)c.highlight else c.edit,
                textDecoration=if(before==null)TextDecoration.Underline else TextDecoration.None),range.first,range.last+1)
        }
    }
    Text(line,Modifier.fillMaxWidth().background(c.page,RoundedCornerShape(16.dp)).padding(16.dp),
        color=paint.ink,fontSize=LocalWritingSize.current.sp,lineHeight=(LocalWritingSize.current+12).sp)
}

@Composable fun LessonStep(step:Int){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        repeat(3){i->Box(Modifier.weight(1f).height(4.dp).background(if(i<step)paint.gold else paint.hair,RoundedCornerShape(3.dp)))}
    }
    Gap(6)
    Label(listOf("1 из 3 · Разбор","2 из 3 · Письмо","3 из 3 · Правка")[step-1],14,true,color=paint.dim)
}
