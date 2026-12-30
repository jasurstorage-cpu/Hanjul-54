package studio.hanjul.writing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlin.math.max

private fun token()=UUID.randomUUID().toString().replace("-","")
class PaperImages(private val context:Context){
    private val pages get()=File(context.filesDir,"handwriting")
    private val temp get()=File(context.cacheDir,"capture")
    fun file(page:Page)=File(pages,page.id+".jpg")
    fun cameraFile(id:String)=File(temp,Page(id).id+".jpg")
    fun camera():Pair<String,Uri>{
        temp.mkdirs()
        val id=token()
        return id to FileProvider.getUriForFile(context,context.packageName+".capture",cameraFile(id))
    }
    fun cleanup(keep:Set<String>){
        val now=System.currentTimeMillis()
        for(dir in listOf(temp,pages))dir.listFiles()?.forEach{
            if(it.isFile && it.nameWithoutExtension !in keep && now-it.lastModified()>86400000L)it.delete()
        }
    }
    fun ingest(uri:Uri?,camera:String?=null):Page {
        val input=camera?.let(::cameraFile)
        temp.mkdirs()
        val tmp=File(temp,token()+".tmp")
        try{
            if(input==null){
                require(uri!=null && uri.scheme=="content")
                context.contentResolver.openInputStream(uri)!!.use{src->
                    tmp.outputStream().use{out->copyBounded(src,out)}
                }
            }
            val source=input ?: tmp
            require(source.length() in 1L..32_000_000L)
            val exif=runCatching{ExifInterface(source.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)}.getOrDefault(1)
            val orientation=Matrix().apply{
                when(exif){
                    2->setScale(-1f,1f)
                    3->setRotate(180f)
                    4->setScale(1f,-1f)
                    5->{setRotate(90f);postScale(-1f,1f)}
                    6->setRotate(90f)
                    7->{setRotate(270f);postScale(-1f,1f)}
                    8->setRotate(270f)
                }
            }
            val bitmap=decode(source,2048,orientation)
            val page=Page(token())
            try{
                pages.mkdirs()
                file(page).writeBytes(compress(bitmap))
            }catch(e:Exception){file(page).delete();throw e}finally{bitmap.recycle()}
            return page
        }finally{input?.delete();tmp.delete()}
    }
    fun preview(page:Page,size:Int)=decode(file(page),size,Matrix().apply{setRotate(page.turns*90f)})
    fun upload(page:Page):ByteArray{
        if(!file(page).isFile)throw CoachFailure("Снимок отсутствует. Удали этот лист и добавь его заново.")
        if(page.turns==0)return file(page).readBytes()
        val b=preview(page,2048)
        return try{compress(b)}finally{b.recycle()}
    }
}
private fun copyBounded(src:InputStream,out:java.io.OutputStream){
    val buf=ByteArray(32768)
    var used=0
    while(true){
        val n=src.read(buf)
        if(n<0)break
        used+=n
        if(used>32_000_000)throw CoachFailure("Файл больше 32 МБ. Выбери меньший снимок.")
        out.write(buf,0,n)
    }
}
private fun decode(file:File,limit:Int,matrix:Matrix):Bitmap {
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeFile(file.path,opts)
    val edge=max(opts.outWidth,opts.outHeight)
    require(edge in 1..32000 && opts.outWidth>0 && opts.outHeight>0)
    opts.inJustDecodeBounds=false
    opts.inSampleSize=1
    while(edge/opts.inSampleSize>limit*1.4f)opts.inSampleSize*=2
    val b=requireNotNull(BitmapFactory.decodeFile(file.path,opts))
    val ratio=(limit.toFloat()/max(b.width,b.height)).coerceAtMost(1f)
    matrix.postScale(ratio,ratio)
    val result=Bitmap.createBitmap(b,0,0,b.width,b.height,matrix,true)
    if(result!==b)b.recycle()
    return result
}
private fun compress(b:Bitmap):ByteArray{
    val stream=ByteArrayOutputStream()
    for(q in listOf(90,80,68,52)){
        stream.reset()
        check(b.compress(Bitmap.CompressFormat.JPEG,q,stream))
        if(stream.size()<=950000)return stream.toByteArray()
    }
    throw CoachFailure("Слишком много деталей. Сними только лист крупным планом.")
}
