package studio.hanjul.writing

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

data class Palette(val name:String,val base:Color,val ink:Color,val accent:Color,val paper:Color,val soft:Color,
    val page:Color,val gold:Color,val caution:Color,val highlight:Color,val edit:Color,val dark:Boolean=false) {
    val dim get() = ink.copy(alpha=.76f)
    val hair get() = ink.copy(alpha=if(dark).20f else .16f)
    val onAccent get() = base
}
val cream=Palette("Кремовая бумага",Color(0xfff4eee5),Color(0xff2c211b),Color(0xff2a1d16),
    Color(0xffebe2d4),Color(0xffe0d6c6),Color(0xfffcf8f1),Color(0xff906125),Color(0xff994421),
    Color(0xffffd6af),Color(0xffc9dfc2))
val coal=Palette("Тёплый уголь",Color(0xff201a17),Color(0xfff0e8d8),Color(0xffe8deca),
    Color(0xff100e0d),Color(0xff352e29),Color(0xff1c1815),Color(0xffdfba79),Color(0xffffb389),
    Color(0xff653b22),Color(0xff324e3a),true)
val LocalPalette=staticCompositionLocalOf { cream }
val paint:Palette @Composable get()=LocalPalette.current
val LocalWritingSize=staticCompositionLocalOf{19}

@Composable fun Palette.scheme():ColorScheme {
    val defaults=if(dark)darkColorScheme() else lightColorScheme()
    return defaults.copy(primary=accent,onPrimary=onAccent,secondary=ink,onSecondary=base,
        primaryContainer=soft,onPrimaryContainer=ink,secondaryContainer=soft,onSecondaryContainer=ink,
        tertiary=gold,onTertiary=base,surface=paper,onSurface=ink,background=base,onBackground=ink,
        surfaceVariant=soft,onSurfaceVariant=dim,outline=dim,outlineVariant=hair,surfaceTint=Color.Transparent,
        surfaceContainer=paper,surfaceContainerHigh=page,surfaceContainerHighest=soft,
        surfaceContainerLow=page,surfaceContainerLowest=base,error=caution)
}

// A pencil line with paired fir sprigs. All geometry is built once for each width.
@Composable fun Garland(){
    val c=paint
    Spacer(Modifier.fillMaxWidth().height(22.dp).drawWithCache {
        val w=size.width
        val h=size.height
        val stems=Path()
        val sparks=Path()
        val ribbon=Path()
        fun star(x:Float,y:Float,r:Float){
            sparks.moveTo(x-r,y);sparks.quadraticBezierTo(x,y,x,y-r*1.4f)
            sparks.quadraticBezierTo(x,y,x+r,y);sparks.quadraticBezierTo(x,y,x,y+r*1.4f)
            sparks.quadraticBezierTo(x,y,x-r,y);sparks.close()
        }
        for(side in 0..1){
            fun x(t:Float)=w*(if(side==0)t else 1f-t)
            fun y(t:Float)=h*(.25f+.39f*kotlin.math.sin(t*6.1f))
            stems.moveTo(x(0f),y(0f))
            for(i in 1..48)stems.lineTo(x(i/100f),y(i/100f))
            ribbon.moveTo(x(0f),h*.34f)
            ribbon.cubicTo(x(.13f),h*1.09f,x(.28f),h*.18f,x(.48f),h*.39f)
            for(j in 0..4){
                val a=j*.093f+.008f
                val sign=if(j%2==0)1 else -1
                for(i in 0..8){
                    val t=a+i*.007f
                    val rise=(1-i*.064f)*h*.29f*sign
                    stems.moveTo(x(t),y(t))
                    stems.quadraticBezierTo(x(t+.015f),y(t)+rise*.8f,x(t+.034f),y(t+.012f)+rise)
                }
                star(x(a+.072f),y(a+.072f),h*(if(j%2==0).08f else .12f))
            }
        }
        star(w/2,h*.34f,h*.19f)
        val stroke=Stroke(.65.dp.toPx(),cap=StrokeCap.Round)
        onDrawBehind{
            drawPath(stems,c.ink.copy(alpha=.33f),style=stroke)
            drawPath(ribbon,c.gold.copy(.6f),style=stroke)
            drawPath(sparks,c.gold)
        }
    })
}

@Composable fun SectionTag(text:String){
    Label(text.uppercase(),12,true,color=paint.dim)
}

@Composable fun PageTabs(titles:List<String>,index:Int,select:(Int)->Unit){
    val c=paint
    Row(Modifier.fillMaxWidth().selectableGroup().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(19.dp)){
        titles.forEachIndexed{i,t->
            val selectedTab=i==index
            Column(Modifier.paperTab(selectedTab){select(i)}.heightIn(min=48.dp),
                verticalArrangement=Arrangement.Center){
                Gap(9)
                Label(t,18,true,color=if(selectedTab)c.ink else c.dim,serif=true)
                Gap(9)
                Box(Modifier.width(32.dp).height(2.dp)){
                    Box(Modifier.paperFill(if(selectedTab)1f else 0f).fillMaxHeight().background(c.ink,CircleShape))
                }
            }
        }
    }
}

@Composable fun Label(value:String,size:Int=15,bold:Boolean=false,modifier:Modifier=Modifier,
                      color:Color=paint.ink,lines:Int=Int.MAX_VALUE,serif:Boolean=false) {
    Text(value,modifier,style=TextStyle(lineBreak=if(size>=18) LineBreak.Heading else LineBreak.Simple),color=color,fontSize=size.sp,lineHeight=(size*1.27f).sp,
        fontFamily=when { serif || bold && size>=22 -> FontFamily.Serif; bold -> FontFamily.SansSerif;else -> FontFamily.SansSerif },
        fontWeight=if(bold) FontWeight.Bold else FontWeight.Normal,
        letterSpacing=if(size>=26) (-.65).sp else 0.sp,overflow=TextOverflow.Ellipsis,maxLines=lines)
}

private val paths=mapOf(
    "chart" to "M5 20 V13 M12 20 V4 M19 20 V9",
    "leaf" to "M12 21 V12 Q2 12 2 4 Q12 4 12 12 Q12 2 22 2 Q22 12 12 12",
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
    val fg=if(secondary) paint.ink else paint.onAccent
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clip(RoundedCornerShape(50.dp))
        .background(if(enabled) bg else paint.hair).paperClick(enabled=enabled,role=Role.Button,onClick=onClick)
        .padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Label(label,16,true,Modifier.weight(1f),if(enabled) fg else paint.dim)
        Glyph("arrow",19,if(enabled) fg else paint.dim)
    }
}
@Composable fun Tile(icon:String,title:String,desc:String="",done:Boolean=false,click:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).paperClick(onClick=click)
        .padding(vertical=11.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(40.dp).background(if(done) paint.accent else paint.soft,CircleShape),contentAlignment=Alignment.Center){
            Glyph(if(done) "check" else icon,20,if(done) paint.onAccent else paint.ink)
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
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(paint.paper).border(1.dp,paint.hair,RoundedCornerShape(20.dp))
        .padding(18.dp),content=body)
}
@Composable fun DividerLine() { HorizontalDivider(color=paint.hair) }
@Composable fun Heading(title:String) { Gap(20);Label(title,22,true);Gap(6) }
@Composable fun ChipLine(t:String,chosen:Boolean,modifier:Modifier=Modifier,click:()->Unit) {
    Box(modifier.heightIn(min=48.dp).clip(CircleShape).border(1.dp,paint.hair,CircleShape).semantics{selected=chosen}
        .background(if(chosen) paint.accent else Color.Transparent).paperClick(onClick=click).padding(10.dp),
        contentAlignment=Alignment.Center) {
        Label(t,15,true,color=if(chosen) paint.onAccent else paint.ink)
    }
}
