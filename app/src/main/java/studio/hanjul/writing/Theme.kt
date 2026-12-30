package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

data class Palette(val name:String,val base:Color,val ink:Color,val accent:Color,val paper:Color,val soft:Color) {
    val dim get() = ink.copy(alpha=.74f)
    val hair get() = ink.copy(alpha=.14f)
}
val apricot=Palette("Абрикос",Color(0xffffe7cf),Color(0xff462512),Color(0xffa33e17),Color(0xfffff8e9),Color(0xffffd3aa))
val LocalPalette=staticCompositionLocalOf { apricot }
val paint:Palette @Composable get()=LocalPalette.current
val rounded = FontFamily(Font(R.font.nunito_bold,FontWeight.Bold))

@Composable fun Label(value:String,size:Int=15,bold:Boolean=false,modifier:Modifier=Modifier,
                      color:Color=paint.ink,lines:Int=Int.MAX_VALUE,serif:Boolean=false) {
    Text(value,modifier,style=TextStyle(lineBreak=if(size>=18) LineBreak.Heading else LineBreak.Simple),color=color,fontSize=size.sp,lineHeight=(size*1.27f).sp,
        fontFamily=when { serif -> FontFamily.Serif; bold -> rounded;else -> FontFamily.SansSerif },
        fontWeight=if(bold) FontWeight.Bold else FontWeight.Normal,
        letterSpacing=if(size>=26) (-.65).sp else 0.sp,overflow=TextOverflow.Ellipsis,maxLines=lines)
}

private val paths=mapOf(
    "lex" to "M3 19 L8 5 L13 19 M5 14 H11 M15 8 H22 M15 12 H21 M15 16 H20",
    "home" to "M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z",
    "book" to "M12 6 Q8 3 2 4 V19 Q8 18 12 21 Q16 18 22 19 V4 Q16 3 12 6 V21",
    "pen" to "M4 16 L17 3 Q18.5 1.5 20 3 L21 4 Q22 5 21 6 L8 20 L3 21 Z M15 5 L19 9",
    "note" to "M6 3 H18 Q20 3 20 5 V19 Q20 21 18 21 H6 Q4 21 4 19 V5 Q4 3 6 3 Z M9 3 V21 M2 8 H6 M2 16 H6 M12 8 H17 M12 12 H15",
    "arrow" to "M3 12 H21 M14 5 L21 12 L14 19",
    "next" to "M9 5 L16 12 L9 19",
    "back" to "M20 12 H4 M11 5 L4 12 L11 19",
    "check" to "M4 12 L9 17 L20 6",
    "delete" to "M3 6 H21 M9 6 V3 H15 V6 M5 6 L6 21 H18 L19 6 M10 10 V17 M14 10 V17",
    "settings" to "M10 2 H14 L15 5 L17 6 L20 6 L22 10 L20 12 L20 14 L21 16 L18 20 L15 19 L13 22 L10 22 L8 19 L5 20 L2 16 L4 13 L4 11 L2 9 L5 5 L8 6 Z M15.5 12 A3.5 3.5 0 1 1 8.5 12 A3.5 3.5 0 1 1 15.5 12",
    "bulb" to "M9 18 C9 14 5 14 5 9 A7 7 0 1 1 19 9 C19 14 15 14 15 18 Z M10 21 H14",
    "repeat" to "M21 10 A9 9 0 0 0 5 6 L3 9 M3 3 V9 H9 M3 14 A9 9 0 0 0 19 18 L21 15 M21 21 V15 H15",
    "fire" to "M12 2 C12 9 3 10 5 17 Q7 22 12 22 Q23 20 18 9 L16 13 Q17 6 12 2 Z",
    "close" to "M5 5 L19 19 M5 19 L19 5",
    "plus" to "M4 12 H20 M12 4 V20"
)
@Composable fun Glyph(name:String,sz:Int=22,color:Color=paint.ink,fill:Boolean=false) {
    val path=remember(name) {PathParser().parsePathString(paths.getValue(name)).toPath()}
    Canvas(Modifier.size(sz.dp)) {
        scale(size.width/24f,size.height/24f,androidx.compose.ui.geometry.Offset.Zero) {
            if(fill) drawPath(path,color)
            drawPath(path,color,style=Stroke(1.85f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}

@Composable fun Gap(n:Int=12) { Spacer(Modifier.size(n.dp)) }
@Composable fun Action(label:String,enabled:Boolean=true,secondary:Boolean=false,onClick:()->Unit) {
    val bg=if(secondary) paint.soft else paint.accent
    val fg=if(secondary) paint.ink else Color.White
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clip(RoundedCornerShape(17.dp))
        .background(if(enabled) bg else paint.hair).clickable(enabled=enabled,onClick=onClick)
        .padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Label(label,18,true,Modifier.weight(1f),if(enabled) fg else paint.dim)
        Glyph("arrow",23,if(enabled) fg else paint.dim)
    }
}
@Composable fun Tile(icon:String,title:String,desc:String="",done:Boolean=false,click:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable(onClick=click)
        .padding(vertical=11.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(40.dp).background(if(done) paint.accent else paint.soft,CircleShape),contentAlignment=Alignment.Center){
            Glyph(if(done) "check" else icon,20,if(done) Color.White else paint.ink)
        }
        Gap(12)
        Column(Modifier.weight(1f)){
            Label(title,17,true)
            if(desc.isNotBlank()) Label(desc,13,color=paint.dim,lines=2)
        }
        Glyph("next",17,paint.dim)
    }
}
@Composable fun Paper(modifier:Modifier=Modifier,body:@Composable ColumnScope.()->Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(paint.paper)
        .padding(18.dp),content=body)
}
@Composable fun DividerLine() { HorizontalDivider(color=paint.hair) }
@Composable fun Heading(title:String) { Gap(20);Label(title,22,true);Gap(6) }
@Composable fun ChipLine(t:String,chosen:Boolean,modifier:Modifier=Modifier,click:()->Unit) {
    Box(modifier.heightIn(min=46.dp).clip(RoundedCornerShape(14.dp))
        .background(if(chosen) paint.accent else paint.paper).clickable(onClick=click).padding(10.dp),
        contentAlignment=Alignment.Center) {
        Label(t,15,true,color=if(chosen) Color.White else paint.ink)
    }
}
