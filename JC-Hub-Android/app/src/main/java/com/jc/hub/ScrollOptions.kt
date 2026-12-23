package com.jc.hub
import android.content.Context
private object ScrollChanges { val revision=androidx.compose.runtime.mutableIntStateOf(0) }
class ScrollOptions(context:Context) {
 private fun <T> tracked(read:()->T):T { ScrollChanges.revision.intValue;return read() }
 private fun changed(){ScrollChanges.revision.intValue++}
 private val p=context.getSharedPreferences("scroll-options",0)
 var target:String get()=tracked { p.getString("target","")!! };set(v){p.edit().putString("target",v).apply();changed()}
 var direction:String get()=tracked { p.getString("direction","Down")!! };set(v){p.edit().putString("direction",v).apply();changed()}
 var maxRate:Int get()=tracked { p.getInt(if(pages) "max_steps" else "max_smooth",500).coerceAtLeast(10) }
  set(v){val max=v.coerceAtLeast(10);p.edit().putInt(if(pages)"max_steps" else "max_smooth",max).apply();rate=rate;changed()}
 var rate:Int get()=tracked { p.getInt(if(pages) "rate_steps" else "rate_smooth",p.getInt("rate",60)).coerceIn(10,maxRate) };set(v){p.edit().putInt(if(pages) "rate_steps" else "rate_smooth",v.coerceIn(10,maxRate)).apply();changed()}
 var horizontal:Boolean get()=tracked { p.getBoolean("horizontal",false) };set(v){p.edit().putBoolean("horizontal",v).apply();changed()}
 var size:Int get()=tracked { p.getInt("size",1) };set(v){p.edit().putInt("size",v).apply();changed()}
 var helperDp:Int get()=tracked { p.getInt("helper_dp",listOf(30,40,50,60)[size.coerceIn(0,3)]).coerceIn(24,72) };set(v){p.edit().putInt("helper_dp",v.coerceIn(24,72)).apply();changed()}
 var opacity:Float get()=tracked { p.getFloat("opacity",.9f) };set(v){p.edit().putFloat("opacity",v).apply();changed()}
 var timeout:Int get()=tracked { p.getInt("timeout",0) };set(v){p.edit().putInt("timeout",v).apply();changed()}
 var delay:Int get()=tracked { p.getInt("delay",0) };set(v){p.edit().putInt("delay",v).apply();changed()}
 var pages:Boolean get()=tracked { p.getBoolean("pages",false) };set(v){p.edit().putBoolean("pages",v).apply();changed()}
 var area:Float get()=tracked { p.getFloat("area",.5f) };set(v){p.edit().putFloat("area",v).apply();changed()}
 var buttonOrder:List<String>
  get()=tracked { val saved=p.getString("button_order",null)?.split(",")?.filter{it in HelperButtons.ids}?.distinct();saved?.let{it+HelperButtons.ids.filterNot(it::contains)}?:HelperButtons.ids }
  set(v){p.edit().putString("button_order",v.filter{it in HelperButtons.ids}.distinct().joinToString(",")).apply();changed()}
 fun activeButtons()=buttonOrder.filter { id->id in listOf("play","close") || tracked { p.getBoolean("button_"+id,enabled(HelperButtons.group(id))) } }
 fun enabled(key:String)=tracked { p.getBoolean(key,key in listOf("arrows","speed","collapse")) }
 fun enable(key:String,value:Boolean){val e=p.edit().putBoolean(key,value);HelperButtons.ids.filter{HelperButtons.group(it)==key}.forEach{e.remove("button_"+it)};e.apply();changed()}
 fun showButton(id:String,value:Boolean){if(id in listOf("play","close"))return;p.edit().putBoolean("button_"+id,value).apply();changed()}
 fun position(x:Int,y:Int){p.edit().putInt("x",x).putInt("y",y).apply();changed()}
 val x get()=p.getInt("x",0)
 val y get()=p.getInt("y",150)
}
