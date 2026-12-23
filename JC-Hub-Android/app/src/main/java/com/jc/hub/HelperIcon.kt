package com.jc.hub

import android.graphics.*
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.*

/** Center each generated icon by its painted bounds, rather than its atlas cell. */
internal fun iconRegion(atlas:Bitmap,index:Int,columns:Int=4,rows:Int=4):Rect {
 val w=atlas.width/columns;val h=atlas.height/rows;val ox=index%columns*w;val oy=index/columns*h
 var left=w;var top=h;var right=0;var bottom=0
 val pixels=IntArray(w*h);atlas.getPixels(pixels,0,w,ox,oy,w,h)
 pixels.forEachIndexed {i,p->if(Color.alpha(p)>100){val x=i%w;val y=i/w;left=minOf(left,x);top=minOf(top,y);right=maxOf(right,x+1);bottom=maxOf(bottom,y+1)}}
 if(right<=left)return Rect(ox,oy,ox+w,oy+h)
 return Rect(ox+left,oy+top,ox+right,oy+bottom)
}
internal class HelperIconDrawable(private val atlas:Bitmap,index:Int):Drawable() {
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val region=iconRegion(atlas,index)
 override fun draw(canvas:android.graphics.Canvas){
  val scale=minOf(bounds.width().toFloat()/region.width(),bounds.height().toFloat()/region.height())*.88f
  val w=region.width()*scale;val h=region.height()*scale
  canvas.drawBitmap(atlas,region,RectF(bounds.exactCenterX()-w/2,bounds.exactCenterY()-h/2,bounds.exactCenterX()+w/2,bounds.exactCenterY()+h/2),paint)
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
 @Deprecated("Android opacity API") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
@Composable internal fun HelperArt(index:Int,size:Dp=32.dp) {
 val atlas=ImageBitmap.imageResource(com.jc.hub.ui.R.drawable.helper_icons)
 val r=remember(atlas,index){iconRegion(atlas.asAndroidBitmap(),index)}
 Canvas(Modifier.size(size)) {
  val scale=minOf(this.size.width/r.width(),this.size.height/r.height())*.88f
  val w=(r.width()*scale).toInt();val h=(r.height()*scale).toInt()
  drawImage(atlas,srcOffset=IntOffset(r.left,r.top),srcSize=IntSize(r.width(),r.height()),dstOffset=IntOffset((this.size.width.toInt()-w)/2,(this.size.height.toInt()-h)/2),dstSize=IntSize(w,h))
 }
}
