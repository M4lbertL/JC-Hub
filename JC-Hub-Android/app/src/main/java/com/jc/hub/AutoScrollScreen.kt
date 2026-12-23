package com.jc.hub

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*

internal val ConsoleCyan=Color(0xFF45DAFF)
internal val ConsoleMuted=Color(0xFFA6BFD3)
@Composable internal fun ConsoleCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
 Surface(modifier,shape=RoundedCornerShape(20.dp),color=Color(0xFF122436),border=BorderStroke(1.dp,Color(0xFF2E4F66)),shadowElevation=4.dp) {
  Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF1B3045),Color(0xFF102131)))).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
 }
}
@Composable internal fun ConsoleAction(label:String,index:Int,action:()->Unit) {
 Surface(onClick=action,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=ConsoleCyan,shadowElevation=7.dp,border=BorderStroke(1.dp,Color(0xFF99F1FF))) {
  Row(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF56E7F9),Color(0xFF03AEEA)))).padding(14.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){HelperArt(index,30.dp);Spacer(Modifier.width(12.dp));Text(label,color=Color(0xFF04263A),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)}
 }
}
@Composable fun AutoScrollScreen() {
 val context=androidx.compose.ui.platform.LocalContext.current
 val options=remember{ScrollOptions(context)}
 var helper by rememberSaveable{mutableStateOf(false)}
 var disclosure by remember{mutableStateOf(false)}
 var numeric by remember{mutableStateOf<String?>(null)}
 var input by remember{mutableStateOf("")}
 var inputError by remember{mutableStateOf(false)}
 var notice by remember{mutableStateOf("")}
 var advanced by rememberSaveable{mutableStateOf(false)}
 val service=AutoScrollService.connected
 fun change(action:()->Unit){action();AutoScrollService.connected?.refreshOptions()}
 fun edit(which:String){numeric=which;input=(if(which=="maximum")options.maxRate else options.rate).toString();inputError=false}
 fun open(){if(service==null)disclosure=true else {service.configure("com.jc.global",options.direction,options.rate);service.showControls();notice="Leave JC Hub, then tap Play in the helper."}}
 androidx.activity.compose.BackHandler(numeric!=null){numeric=null}
 Box(Modifier.fillMaxSize()) {
 Column(Modifier.fillMaxSize().background(Color(0xFF091522)).then(if(numeric!=null)Modifier.clearAndSetSemantics{} else Modifier)) {
  if(helper)HelperEditor(options,Modifier.weight(1f)){service?.refreshOptions()}
  else LazyColumn(Modifier.weight(1f).fillMaxWidth().semantics{contentDescription="Scroll settings list"},contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
   item{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Auto Scroll",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text(if(service==null)"Setup needed" else "Service connected • ready",color=if(service==null)ConsoleMuted else Color(0xFF75E2B8))};Art(3,44.dp)}}
   if(service==null)item{ConsoleCard(Modifier.fillMaxWidth()){Text("Accessibility service is not connected",color=ConsoleMuted);TextButton(onClick={disclosure=true}){Text("Open accessibility settings")}}}
   item{ConsoleCard(Modifier.fillMaxWidth()){
    Text("Scrolling behavior",color=ConsoleMuted)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf(false to "Smooth",true to "Step-by-step").forEach{(pages,label)->
      Surface(onClick={change{options.pages=pages}},modifier=Modifier.weight(1f).semantics{selected=options.pages==pages},shape=RoundedCornerShape(12.dp),color=if(options.pages==pages)ConsoleCyan else Color(0xFF0B1A29),border=BorderStroke(1.dp,Color(0xFF345A72))){Text(label,Modifier.padding(vertical=13.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=if(options.pages==pages)Color(0xFF042539) else ConsoleMuted,fontWeight=FontWeight.SemiBold)}
     }
    }
   }}
   item{ConsoleCard(Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Column(Modifier.weight(1.1f)){
      Text("Speed",color=ConsoleMuted)
      Text(options.rate.toString(),modifier=Modifier.clickable{edit("speed")}.semantics{contentDescription="Enter scroll speed"},fontSize=if(options.rate.toString().length>5)30.sp else 52.sp,fontWeight=FontWeight.Bold,color=ConsoleCyan,maxLines=1)
      Text(if(options.pages)"steps/min" else "dp/s",color=ConsoleMuted)
      Text("Tap number to edit",style=MaterialTheme.typography.labelSmall,color=ConsoleMuted)
     }
     Column(Modifier.weight(1f)){
      Text("Maximum speed",color=ConsoleMuted,style=MaterialTheme.typography.labelLarge)
      Surface(onClick={edit("maximum")},modifier=Modifier.fillMaxWidth().semantics{contentDescription="Edit maximum speed"},shape=RoundedCornerShape(12.dp),color=Color(0xFF091B2B),border=BorderStroke(1.dp,Color(0xFF3C6B83))){Text(options.maxRate.toString(),Modifier.padding(14.dp),color=Color.White,fontSize=22.sp,maxLines=1)}
      Text("Sets slider range",style=MaterialTheme.typography.labelSmall,color=ConsoleMuted)
     }
    }
    Slider(options.rate.toFloat(),{v->change{options.rate=v.toInt()}},modifier=Modifier.semantics{contentDescription="Scroll speed"},enabled=options.maxRate>10,valueRange=10f..maxOf(11,options.maxRate).toFloat())
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("10",color=ConsoleMuted);Text(options.maxRate.toString(),color=ConsoleMuted)}
   }}
   item{ConsoleCard(Modifier.fillMaxWidth()){
    Text("Scroll direction",color=ConsoleMuted)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("Up" to 2,"Down" to 3,"Left" to 14,"Right" to 15).forEach{(d,icon)->
      Surface(onClick={change{options.direction=d}},modifier=Modifier.weight(1f).height(54.dp).semantics{contentDescription="Direction $d";selected=options.direction==d},shape=RoundedCornerShape(14.dp),color=if(options.direction==d)Color(0xFF19618A) else Color(0xFF0B1A29),border=BorderStroke(1.dp,if(options.direction==d)ConsoleCyan else Color(0xFF28485E))){Box(contentAlignment=Alignment.Center){HelperArt(icon,34.dp)}}
     }
    }
   }}
   item{ConsoleAction("Open helper",0,::open)}
   item{ConsoleCard(Modifier.fillMaxWidth()){
    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Stop timer",color=ConsoleMuted);Text(if(options.timeout==0)"Off" else "${options.timeout} seconds")};Switch(options.timeout>0,{v->change{options.timeout=if(v)60 else 0}})}
    if(options.timeout>0)Slider(options.timeout.toFloat(),{v->change{options.timeout=v.toInt()}},valueRange=1f..1800f)
    TextButton(onClick={advanced=!advanced}){Text(if(advanced)"Hide more settings" else "More settings")}
    if(advanced){
     if(options.pages){Text("Page delay · ${options.delay} seconds");Slider(options.delay.toFloat(),{v->change{options.delay=v.toInt()}},valueRange=0f..10f)}
     Text("Vertical swipe lane · ${(options.area*100).toInt()}%");Slider(options.area,{v->change{options.area=v}},valueRange=.15f.. .85f)
     TextButton(onClick={change{options.area=.5f}}){Text("Reset scroll area")}
     TextButton(onClick={service?.hideControls()}){Text("Hide and pause helper")}
     TextButton(onClick={disclosure=true}){Text("How Auto Scroll works")}
    }
   }}
   item{Text(if(notice.isBlank())"Works across apps. Open the helper, leave JC Hub, then tap Play." else notice,color=ConsoleMuted,style=MaterialTheme.typography.bodySmall)}
  }
  Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),shape=RoundedCornerShape(28.dp),color=Color(0xFF122336),border=BorderStroke(1.dp,Color(0xFF2B4F69)),shadowElevation=8.dp){
   Row(Modifier.padding(6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf(false to "Scroll",true to "Customize").forEach{(isHelper,label)->
     Surface(onClick={helper=isHelper},modifier=Modifier.weight(1f).semantics{contentDescription=if(isHelper)"Customize helper" else "Scroll tab";selected=helper==isHelper},shape=RoundedCornerShape(22.dp),color=if(helper==isHelper)Color(0xFF134367) else Color.Transparent,border=if(helper==isHelper)BorderStroke(1.dp,ConsoleCyan) else null){Column(Modifier.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){HelperArt(if(isHelper)7 else 0,26.dp);Text(label,color=if(helper==isHelper)Color.White else ConsoleMuted,style=MaterialTheme.typography.labelLarge)}}
    }
   }
  }
 }
 if(numeric!=null){
  val max=numeric=="maximum"
  Box(Modifier.matchParentSize().background(Color.Black.copy(alpha=.65f)).clickable{numeric=null})
  Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding(),shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp),color=Color(0xFF122436),border=BorderStroke(1.dp,Color(0xFF365A74))) {
   Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()).semantics{paneTitle=if(max)"Maximum speed" else "Scroll speed"},verticalArrangement=Arrangement.spacedBy(16.dp)){
   Text(if(max)"Maximum speed" else "Scroll speed",style=MaterialTheme.typography.titleLarge)
   Text(if(max)"Set the slider's upper limit. Your current speed is kept unless it exceeds this limit." else "Enter an exact speed from 10 to ${options.maxRate}.",color=ConsoleMuted)
   androidx.compose.foundation.text.BasicTextField(input,{input=it.filter(Char::isDigit).take(10);inputError=false},
    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,
    textStyle=androidx.compose.ui.text.TextStyle(color=Color.White,fontSize=28.sp),cursorBrush=SolidColor(ConsoleCyan),
    modifier=Modifier.fillMaxWidth().semantics{contentDescription="Speed number input"},
    decorationBox={inner->Surface(shape=RoundedCornerShape(12.dp),color=Color(0xFF091B2B),border=BorderStroke(1.dp,if(inputError)MaterialTheme.colorScheme.error else ConsoleCyan)){
     Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){inner()};Text(if(options.pages)"steps/min" else "dp/s",color=ConsoleMuted)}
    }})

   if(inputError)Text(if(max)"Enter a whole number of 10 or more (up to ${Int.MAX_VALUE})." else "Enter a whole number from 10 to ${options.maxRate}.",color=MaterialTheme.colorScheme.error)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
    TextButton(onClick={numeric=null}){Text("Cancel")}
    Button(onClick={val n=input.toIntOrNull();if(n==null||n<10||(!max&&n>options.maxRate)){inputError=true}else{change{if(max)options.maxRate=n else options.rate=n};numeric=null}}){Text("Save")}
   }
   }
  }
 }
 }
 if(disclosure)com.jc.hub.ui.JcModalSheet(onDismissRequest={disclosure=false}){close->
  Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("Auto Scroll accessibility",style=MaterialTheme.typography.titleLarge)
   Text("Performs swipe gestures across apps after you tap Play. Switching apps does not pause scrolling. JC Hub itself is excluded. No screen text or content is read or sent. Screen off, locking or interrupted gestures pause scrolling. Enable the optional service yourself in Android accessibility settings. A swipe already dispatched may finish before pause takes effect.")
   Row{TextButton(onClick=close){Text("Close")};TextButton(onClick={disclosure=false;runCatching{context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}}){Text("Open settings")}}
  }
 }
}
