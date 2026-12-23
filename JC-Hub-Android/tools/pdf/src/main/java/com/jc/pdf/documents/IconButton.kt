package com.jc.pdf.documents

import android.content.Context
import android.graphics.Canvas
import android.text.Layout
import android.text.StaticLayout
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Coordinates relative to the padded content box. */
internal object IconAlignment {
 data class Placement(val iconX:Float,val iconY:Float,val textX:Float,val textY:Float)
 fun place(w:Float,h:Float,icon:Float,tw:Float,th:Float,gap:Float,vertical:Boolean,only:Boolean,start:Boolean,rtl:Boolean=false):Placement {
  if(only)return Placement((w-icon)/2,(h-icon)/2,0f,0f)
  if(vertical){val y=(h-icon-gap-th)/2;return Placement((w-icon)/2,y,(w-tw)/2,y+icon+gap)}
  val total=icon+gap+tw
  val x=if(start){if(rtl)w-total else 0f}else (w-total)/2
  return if(rtl)Placement(x+tw+gap,(h-icon)/2,x,(h-th)/2)
  else Placement(x,(h-icon)/2,x+icon+gap,(h-th)/2)
 }
}

/** Native button semantics, click, focus and background; icon and text drawn as one group. */
internal class IconButton(context:Context):Button(context) {
 private var glyph:JcIcon?=null
 private var verticalIcon=false
 private var iconOnly=false
 private var iconPx=0
 private fun dp(v:Float)=v*resources.displayMetrics.density
 fun setIcon(symbol:String,tint:Int,vertical:Boolean,only:Boolean,size:Int){
  verticalIcon=vertical;iconOnly=only;iconPx=dp(size.toFloat()).roundToInt()
  glyph=JcIcon(symbol,tint,iconPx).apply{setBounds(0,0,iconPx,iconPx)}
  if(only)text=""
  if(vertical||only)setCompoundDrawables(null,glyph,null,null)else setCompoundDrawablesRelative(glyph,null,null,null)
  compoundDrawablePadding=dp(if(vertical)4f else 6f).roundToInt()
  includeFontPadding=false
  requestLayout();invalidate()
 }
 override fun onDraw(canvas:Canvas){
  val icon=glyph ?: return super.onDraw(canvas)
  val w=(width-paddingLeft-paddingRight).coerceAtLeast(1).toFloat()
  val h=(height-paddingTop-paddingBottom).coerceAtLeast(1).toFloat()
  val start=(gravity and Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK)==Gravity.START || (gravity and Gravity.HORIZONTAL_GRAVITY_MASK)==Gravity.LEFT
  val rtl=layoutDirection==View.LAYOUT_DIRECTION_RTL
  val p=paint.apply{color=currentTextColor;drawableState=this@IconButton.drawableState}
  val gap=dp(if(verticalIcon)4f else 6f)
  val size=minOf(iconPx.toFloat(),w,h).coerceAtLeast(1f)
  val avail=(if(verticalIcon)w else w-size-gap).toInt().coerceAtLeast(1)
  val value=text ?: ""
  val textWidth=if(iconOnly)1 else minOf(avail,ceil(Layout.getDesiredWidth(value,p).toDouble()).toInt().coerceAtLeast(1))
  val layout=if(iconOnly)null else StaticLayout.Builder.obtain(value,0,value.length,p,textWidth)
   .setIncludePad(false).setAlignment(if(start&&!verticalIcon)Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
   .setMaxLines(maxLines.coerceIn(1,2)).setEllipsize(TextUtils.TruncateAt.END).build()
  val th=layout?.height?.toFloat()?:0f
  val place=IconAlignment.place(w,h,size,textWidth.toFloat(),th,gap,verticalIcon,iconOnly,start,rtl)
  canvas.save();canvas.translate(paddingLeft.toFloat(),paddingTop.toFloat())
  canvas.save();canvas.translate(place.iconX,place.iconY);icon.setBounds(0,0,size.roundToInt(),size.roundToInt());icon.draw(canvas);canvas.restore()
  if(layout!=null){canvas.save();canvas.translate(place.textX,place.textY);layout.draw(canvas);canvas.restore()}
  canvas.restore()
 }
}
