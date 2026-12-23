package com.jc.hub

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*

/** Decode original-resolution artwork once before the optional loading animation completes. */
internal object HubArtwork {
 @Volatile private var logoCache:Bitmap?=null
 @Volatile private var iconsCache:Bitmap?=null
 @Volatile private var bannerCache:Bitmap?=null
 private fun read(r:Resources,id:Int)=BitmapFactory.decodeResource(r,id,BitmapFactory.Options().apply{inScaled=false;inPreferredConfig=Bitmap.Config.ARGB_8888})?:error("Artwork unavailable")
 @Synchronized fun preload(r:Resources){logo(r);icons(r);banner(r)}
 @Synchronized fun logo(r:Resources):Bitmap=logoCache?:read(r,com.jc.hub.ui.R.drawable.jc_controller_hd).also{logoCache=it}
 @Synchronized fun icons(r:Resources):Bitmap=iconsCache?:read(r,com.jc.hub.ui.R.drawable.home_icons).also{iconsCache=it}
 @Synchronized fun banner(r:Resources):Bitmap=bannerCache?:read(r,com.jc.hub.ui.R.drawable.pocket_pipes_banner).also{bannerCache=it}
}
@Composable internal fun HubArt(index:Int,size:Dp=36.dp,alpha:Float=1f){
 val context=LocalContext.current
 val bitmap=remember{HubArtwork.icons(context.resources)}
 val atlas=remember(bitmap){bitmap.asImageBitmap()}
 val region=remember(bitmap,index){iconRegion(bitmap,index,4,2)}
 Canvas(Modifier.size(size)){
  val scale=minOf(this.size.width/region.width(),this.size.height/region.height())*.9f
  val w=(region.width()*scale).toInt();val h=(region.height()*scale).toInt()
  drawImage(atlas,srcOffset=IntOffset(region.left,region.top),srcSize=IntSize(region.width(),region.height()),dstOffset=IntOffset((this.size.width.toInt()-w)/2,(this.size.height.toInt()-h)/2),dstSize=IntSize(w,h),alpha=alpha,filterQuality=FilterQuality.High)
 }
}
@Composable internal fun BrandMark(modifier:Modifier=Modifier){
 Image(androidx.compose.ui.res.painterResource(com.jc.hub.ui.R.drawable.jc_brand_flat),"JC controller logo",modifier,contentScale=ContentScale.Fit,colorFilter=ColorFilter.tint(androidx.compose.material3.MaterialTheme.colorScheme.onSurface))
}
@Composable internal fun PipeBanner(modifier:Modifier=Modifier){
 val context=LocalContext.current
 val image=remember{HubArtwork.banner(context.resources).asImageBitmap()}
 Image(image,null,modifier,contentScale=ContentScale.Crop,filterQuality=FilterQuality.High)
}
