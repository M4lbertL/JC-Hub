package com.jc.hub.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*

/** Original Hub artwork, shared without recoloring, redraws, or extra icon backgrounds. */
enum class HubSymbol(val helper:Boolean,val cell:Int){
 NOTES(false,0),TASKS(false,1),BUDGET(false,2),HOME(false,3),TOOLS(false,4),CHECK(false,6),EDIT(false,7),
 DOWN(true,3),PLUS(true,5),TRANSFER(true,6),SETTINGS(true,7),CLOSE(true,10),MORE(true,11),DOWNLOAD(true,12)
}
private object SharedIconCache {
 private val images=mutableMapOf<Boolean,Bitmap>()
 private val regions=mutableMapOf<HubSymbol,Rect>()
 @Synchronized fun bitmap(r:Resources,helper:Boolean):Bitmap=images.getOrPut(helper){
  BitmapFactory.decodeResource(r,if(helper)R.drawable.helper_icons else R.drawable.home_icons,BitmapFactory.Options().apply{inScaled=false;inPreferredConfig=Bitmap.Config.ARGB_8888})?:error("Hub artwork missing")
 }
 @Synchronized fun region(bitmap:Bitmap,symbol:HubSymbol):Rect=regions.getOrPut(symbol){
  val w=bitmap.width/4;val h=bitmap.height/(if(symbol.helper)4 else 2);val x=symbol.cell%4*w;val y=symbol.cell/4*h
  var left=w;var top=h;var right=0;var bottom=0
  val pixels=IntArray(w*h);bitmap.getPixels(pixels,0,w,x,y,w,h)
  pixels.forEachIndexed{i,p->if(android.graphics.Color.alpha(p)>100){left=minOf(left,i%w);top=minOf(top,i/w);right=maxOf(right,i%w+1);bottom=maxOf(bottom,i/w+1)}}
  if(right<=left)Rect(x,y,x+w,y+h)else Rect(x+left,y+top,x+right,y+bottom)
 }
}
@Composable fun HubIcon(symbol:HubSymbol,size:Dp=28.dp){
 val c=LocalContext.current;val bitmap=remember(symbol.helper){SharedIconCache.bitmap(c.resources,symbol.helper)}
 val atlas=remember(bitmap){bitmap.asImageBitmap()};val region=remember(bitmap,symbol){SharedIconCache.region(bitmap,symbol)}
 Canvas(Modifier.size(size)){
  val scale=minOf(this.size.width/region.width(),this.size.height/region.height())*.9f
  val w=(region.width()*scale).toInt();val h=(region.height()*scale).toInt()
  drawImage(atlas,srcOffset=IntOffset(region.left,region.top),srcSize=IntSize(region.width(),region.height()),dstOffset=IntOffset((this.size.width.toInt()-w)/2,(this.size.height.toInt()-h)/2),dstSize=IntSize(w,h),filterQuality=FilterQuality.High)
 }
}
