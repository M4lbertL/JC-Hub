package com.jc.hub

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class WidgetSpec(val type:String,val title:String,val app:String,val defaultSize:String)
val widgetCatalog=listOf(
 WidgetSpec("budget_quick","Account quick actions","budget","wide"),WidgetSpec("vault_actions","Password shortcuts","passwords","wide"),
 WidgetSpec("quick_tools","Quick Tools dock","hub","wide"),
 WidgetSpec("budget_week","Weekly expenses","budget","half"),WidgetSpec("budget_month","Monthly expenses","budget","half"),
 WidgetSpec("budget_upcoming","Subscriptions & financing","budget","wide"),WidgetSpec("vault_frequent","Most used logins","passwords","wide"),
 WidgetSpec("tasks_list","Task checklist","tasks","wide"),WidgetSpec("tasks_summary","Tasks summary","tasks","half"),WidgetSpec("tasks_add","Quick add task","tasks","half"),
 WidgetSpec("budget_balance","Budget balance","budget","half"),WidgetSpec("budget_chart","Spending by category","budget","wide"),WidgetSpec("budget_recent","Recent transactions","budget","wide"),
 WidgetSpec("budget_account","Account balance","budget","half"),WidgetSpec("budget_credit","Credit overview","budget","wide"),WidgetSpec("budget_due","Upcoming bills","budget","wide"),WidgetSpec("budget_remaining","Budget remaining","budget","half"),
 WidgetSpec("notes_recent","Recent notes","notes","half"),WidgetSpec("notes_pinned","Latest note","notes","wide"),WidgetSpec("notes_add","Capture an idea","notes","half"),
 WidgetSpec("game_continue","Continue playing","pocketpipes","wide"),WidgetSpec("game_time","Game playtime","pocketpipes","half"),
 WidgetSpec("scroll_status","Auto Scroll helper","autoscroll","wide")
)
data class Panel(val id:String=UUID.randomUUID().toString(),val type:String,val size:String="wide",val account:String="",val hideBalances:Boolean=false)
data class HomeStyle(val palette:String="navy",val accent:String="cyan",val raised:Boolean=true)
data class HomeLayout(val id:String=UUID.randomUUID().toString(),val name:String,val widgets:List<Panel>,val shortcuts:List<String> = listOf("autoscroll","tasks","notes","budget"),val style:HomeStyle=HomeStyle())
private object LayoutRevision{val value=mutableIntStateOf(0)}
fun newPreset(name:String):HomeLayout{
 val types=when(name){
  "Quick Access"->listOf("budget_week","budget_month","budget_upcoming","vault_frequent")
  "Orbit Flow"->listOf("budget_week","budget_month","budget_upcoming","quick_tools","vault_frequent")
  "Focus"->listOf("tasks_summary","game_time","tasks_list","notes_pinned","budget_balance")
  "Gaming"->listOf("game_continue","game_time","tasks_summary","notes_add")
  "Budget"->listOf("budget_balance","tasks_summary","budget_chart","budget_recent","notes_pinned")
  else->listOf("tasks_list","budget_balance","notes_recent","game_continue","scroll_status")
 }
 return HomeLayout(name=name,widgets=types.map{type->Panel(type=type,size=widgetCatalog.first{it.type==type}.defaultSize)},shortcuts=if(name=="Orbit Flow")emptyList()else listOf("autoscroll","tasks","notes","budget"),style=if(name=="Orbit Flow")HomeStyle(palette="charcoal",accent="cyan")else HomeStyle())
}
/** All named arrangements and their themes are committed as one private preference value. */
class HomeLayouts(c:Context){
 private val p=c.getSharedPreferences("home-layouts-v1",0)
 private fun decode():Pair<String,List<HomeLayout>>{
  return runCatching{
   val root=JSONObject(p.getString("document",null)?:error("No saved layouts"))
   val rows=root.getJSONArray("layouts");val layouts=buildList{
    for(i in 0 until minOf(rows.length(),50)){
     val row=rows.getJSONObject(i);val widgets=row.getJSONArray("widgets")
     val cards=buildList{for(j in 0 until minOf(widgets.length(),100)){val w=widgets.getJSONObject(j);if(widgetCatalog.any{it.type==w.getString("type")})add(Panel(w.getString("id"),w.getString("type"),w.optString("size","wide").takeIf{it in listOf("half","wide","compact")}?:"wide",w.optString("account"),w.optBoolean("hideBalances")))}}.distinctBy{it.id}
     val st=row.optJSONObject("style")?:JSONObject()
     val shortcuts=row.optJSONArray("shortcuts")?:JSONArray()
     add(HomeLayout(row.getString("id"),row.getString("name"),cards,buildList{for(j in 0 until shortcuts.length())if(optionalCatalog.any{it.id==shortcuts.getString(j)})add(shortcuts.getString(j))}.distinct(),HomeStyle(st.optString("palette","navy"),st.optString("accent","cyan"),st.optBoolean("raised",true))))
    }
   }.distinctBy{it.id};require(layouts.isNotEmpty());root.optString("active",layouts.first().id) to layouts
  }.getOrElse{val first=newPreset("Everyday").let{it.copy(id="everyday-default",widgets=it.widgets.map{w->w.copy(id="default-${w.type}")})};first.id to listOf(first)}
 }
 init{if(!p.contains("document")){val first=newPreset("Everyday");write(first.id,listOf(first))}}
 fun all():List<HomeLayout>{LayoutRevision.value.intValue;return decode().second}
 fun active():HomeLayout{LayoutRevision.value.intValue;val(active,all)=decode();return all.firstOrNull{it.id==active}?:all.first()}
 private fun write(active:String,all:List<HomeLayout>){
  val rows=JSONArray();all.forEach{l->val widgets=JSONArray();l.widgets.forEach{w->widgets.put(JSONObject().put("id",w.id).put("type",w.type).put("size",w.size).put("account",w.account).put("hideBalances",w.hideBalances))};rows.put(JSONObject().put("id",l.id).put("name",l.name).put("widgets",widgets).put("shortcuts",JSONArray(l.shortcuts)).put("style",JSONObject().put("palette",l.style.palette).put("accent",l.style.accent).put("raised",l.style.raised)))}
  check(p.edit().putString("document",JSONObject().put("active",active).put("layouts",rows).toString()).commit()){"Could not save layout"};LayoutRevision.value.intValue++
 }
 fun save(layout:HomeLayout,asNew:Boolean=false):HomeLayout{
  val (active,all)=decode();val name=layout.name.trim();require(name.isNotEmpty()&&name.length<=32){"Use a name from 1 to 32 characters"}
  val result=layout.copy(id=if(asNew)UUID.randomUUID().toString() else layout.id,name=name)
  require(all.none{it.id!=result.id&&it.name.equals(name,true)}){"That layout name is already used"}
  require(result.widgets.size<=100){"Maximum 100 widgets per layout"}
  val exists=all.any{it.id==result.id};require(exists||all.size<50){"Maximum 50 layouts"}
  val updated=if(exists)all.map{if(it.id==result.id)result else it} else all+result
  write(if(asNew||result.id==active)result.id else active,updated);return result
 }
 fun apply(id:String){val all=all();require(all.any{it.id==id});write(id,all)}
 fun delete(id:String){val(active,all)=decode();require(all.size>1){"Keep at least one layout"};val remaining=all.filterNot{it.id==id};require(remaining.isNotEmpty());write(if(active==id)remaining.first().id else active,remaining)}
 fun duplicate(id:String):HomeLayout{val old=all().first{it.id==id};var i=1;var name="${old.name.take(22)} copy";while(all().any{it.name.equals(name,true)}){i++;name="${old.name.take(20)} copy $i"};return save(old.copy(name=name),true)}
}
