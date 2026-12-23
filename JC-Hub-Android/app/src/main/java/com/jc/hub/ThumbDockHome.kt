package com.jc.hub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HomeMuted=Color(0xFFA0B7D2)
private val HomeCyan=Color(0xFF40D9FF)

@Composable private fun HomeCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
 Surface(modifier,shape=RoundedCornerShape(22.dp),color=Color(0xFF0A1A2D),border=BorderStroke(1.dp,Color(0xFF25476A)),shadowElevation=5.dp){
  Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF102641),Color(0xFF061425)))).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
 }
}
@Composable private fun HomePill(text:String,pencil:Boolean=false,onClick:()->Unit){
 Surface(onClick=onClick,shape=RoundedCornerShape(24.dp),color=Color(0xFF07558D),border=BorderStroke(1.dp,Color(0xFF2787C4)),shadowElevation=3.dp){
  Row(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF126CAA),Color(0xFF06365E)))).padding(horizontal=12.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
   if(pencil)HubArt(7,18.dp) else HelperArt(5,18.dp)
   Text(text,fontSize=12.sp,color=HomeCyan,maxLines=1)
  }
 }
}

@Composable internal fun ThumbDockHome(open:(String)->Unit){
 val context=LocalContext.current
 val usage=remember{ToolUsage(context)}
 val store=remember{HubStore(context.applicationContext)}
 val scope=rememberCoroutineScope()
 var tasks by remember{mutableStateOf<List<Entry>>(emptyList())}
 var notes by remember{mutableStateOf<List<Entry>>(emptyList())}
 var loaded by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf<String?>(null)}
 var saving by remember{mutableStateOf(false)}
 var settings by rememberSaveable{mutableStateOf(false)}
 val ranked=usage.ranked()
 LaunchedEffect(store){
  try{val data=withContext(Dispatchers.IO){listOf(store.list("tasks"),store.list("notes"))};tasks=data[0];notes=data[1];loaded=true}
  catch(e:Exception){error="Could not load your local entries. Reopen Home to try again."}
 }
 DisposableEffect(store){onDispose{store.close()}}
 BackHandler(settings){settings=false}
 BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF061321))){
  val compact=maxHeight<600.dp
  Column(Modifier.fillMaxSize().then(if(settings)Modifier.clearAndSetSemantics{} else Modifier)){
   Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=if(compact)8.dp else 14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
    BrandMark(Modifier.width(if(compact)58.dp else 72.dp).height(if(compact)34.dp else 44.dp))
    Column(Modifier.weight(1f)){
     Text("JC Hub",fontSize=if(compact)23.sp else 29.sp,fontWeight=FontWeight.Bold,color=Color.White)
     Text("Your tools. Your games.",fontSize=if(compact)10.sp else 13.sp,color=HomeMuted,maxLines=1)
    }
    Surface(onClick={settings=true},modifier=Modifier.size(44.dp).semantics{contentDescription="Home settings"},shape=RoundedCornerShape(22.dp),color=Color(0xFF102A46),border=BorderStroke(1.dp,Color(0xFF2D5175))){Box(contentAlignment=Alignment.Center){HelperArt(7,26.dp)}}
   }
   LazyColumn(Modifier.weight(1f).fillMaxWidth().semantics{contentDescription="Home cards"},contentPadding=PaddingValues(horizontal=14.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
    error?.let{item{Text(it,color=MaterialTheme.colorScheme.error)}}
    item{
     HomeCard(Modifier.fillMaxWidth()){
      Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
       Text("Today’s tasks",fontSize=if(compact)18.sp else 21.sp,fontWeight=FontWeight.SemiBold,color=Color.White,modifier=Modifier.weight(1f))
       HomePill("Add task"){open("tasks_new")}
      }
      if(!loaded)Text("Loading…",color=HomeMuted)
      else if(tasks.isEmpty())Column(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
       HubArt(6,if(compact)38.dp else 40.dp,.4f)
       Text("No tasks yet",color=Color.White,fontSize=16.sp)
       Text("Add a task to get started.",color=HomeMuted,fontSize=13.sp)
      }else{
       tasks.sortedBy{it.done}.take(3).forEach{entry->
        Row(verticalAlignment=Alignment.CenterVertically){
         Checkbox(entry.done,enabled=!saving,onCheckedChange={done->
          saving=true;scope.launch{
           try{withContext(Dispatchers.IO){store.save(entry.kind,entry.title,entry.body,entry.amount,done,entry.id)};tasks=tasks.map{if(it.id==entry.id)it.copy(done=done) else it}}
           catch(e:Exception){error="Could not save the task. Try again."}finally{saving=false}
          }
         },modifier=Modifier.semantics{contentDescription="Complete ${entry.title}"})
         Text(entry.title,color=if(entry.done)HomeMuted else Color.White,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
        }
       }
       TextButton(onClick={open("tasks")}){Text("View all tasks",color=HomeCyan)}
      }
     }
    }
    item{
     HomeCard(Modifier.fillMaxWidth()){
      Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
       Text("Notes",fontSize=21.sp,fontWeight=FontWeight.SemiBold,color=Color.White,modifier=Modifier.weight(1f))
       HomePill("Capture an idea",pencil=true){open("notes_new")}
      }
      Text(notes.firstOrNull()?.title?:"Capture thoughts, ideas or reminders.",color=HomeMuted,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=13.sp)
     }
    }
    item{
     Surface(onClick={open("games")},modifier=Modifier.fillMaxWidth().height(if(compact)180.dp else 200.dp).semantics{contentDescription="Browse Pocket Pipes and games"},shape=RoundedCornerShape(22.dp),color=Color(0xFF061321),border=BorderStroke(1.dp,Color(0xFF25476A)),shadowElevation=6.dp){
      Box{
       PipeBanner(Modifier.fillMaxSize())
       Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.Top){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
         Text("Pocket Pipes",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
         Text("A classic pipe puzzle, reimagined.",fontSize=13.sp,color=HomeMuted)
        }
        Box(Modifier.size(36.dp).background(Color(0xB31B3A5C),RoundedCornerShape(18.dp)),contentAlignment=Alignment.Center){HelperArt(15,23.dp)}
       }
      }
     }
    }
   }
   Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=5.dp).semantics{contentDescription="Most used tools"},shape=RoundedCornerShape(24.dp),color=Color(0xFF0D2037),border=BorderStroke(1.dp,Color(0xFF28496D)),shadowElevation=8.dp){
    Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF122D4B),Color(0xFF061425)))).padding(if(compact)8.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(if(compact)6.dp else 8.dp)){
     Text("Most used",fontSize=if(compact)17.sp else 21.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
     if(!compact)Text("Based on what you open most.",fontSize=12.sp,color=HomeMuted)
     Row(Modifier.fillMaxWidth().height(if(compact)64.dp else 86.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
      ranked.forEach{tool->
       val label=when(tool){"autoscroll"->"Auto Scroll";"notes"->"Notes";"tasks"->"Tasks";else->"Budget"}
       Surface(onClick={open(tool)},modifier=Modifier.weight(1f).fillMaxHeight().testTag("most-used-$tool").semantics{contentDescription="Open $label"},shape=RoundedCornerShape(16.dp),color=Color(0xFF0C223D),border=BorderStroke(1.dp,Color(0xFF2A5F87)),shadowElevation=3.dp){
        Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF173C60),Color(0xFF071628)))).padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
         val iconSize=if(compact)30.dp else 42.dp
         if(tool=="autoscroll")HelperArt(9,iconSize) else HubArt(when(tool){"notes"->0;"tasks"->1;else->2},iconSize)
         Spacer(Modifier.height(4.dp));Text(label,fontSize=if(compact)10.sp else 12.sp,color=Color.White,maxLines=1)
        }
       }
      }
     }
    }
   }
   Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=if(compact)5.dp else 8.dp),shape=RoundedCornerShape(26.dp),color=Color(0xFF0A1A2D),border=BorderStroke(1.dp,Color(0xFF28496D))){
    Row(Modifier.padding(5.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     listOf("Home" to 3,"Tools" to 4,"Games" to 5).forEach{(label,icon)->
      Surface(onClick={if(label!="Home")open(label.lowercase())},modifier=Modifier.weight(1f).semantics{contentDescription="$label tab";selected=label=="Home"},shape=RoundedCornerShape(22.dp),color=if(label=="Home")Color(0xFF153D62) else Color.Transparent){
       Column(Modifier.padding(vertical=if(compact)5.dp else 8.dp),horizontalAlignment=Alignment.CenterHorizontally){HubArt(icon,if(compact)23.dp else 27.dp,if(label=="Home")1f else .55f);Text(label,fontSize=11.sp,color=if(label=="Home")HomeCyan else HomeMuted)}
      }
     }
    }
   }
  }
  if(settings){
   Box(Modifier.matchParentSize().background(Color.Black.copy(alpha=.65f)).clickable{settings=false})
   Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp),color=Color(0xFF122436)){
    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
     Text("Home settings",style=MaterialTheme.typography.titleLarge,color=Color.White)
     Text("Most used puts the JC Hub tools you open most often first. Recent opens break ties. The history stays on this phone.",color=HomeMuted)
     TextButton(onClick={usage.reset();settings=false}){Text("Reset tool order")}
     TextButton(onClick={settings=false}){Text("Close")}
    }
   }
  }
 }
}
