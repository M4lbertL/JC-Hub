package com.jc.hub.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jc.hub.model.ArcadeMotion
import com.jc.hub.model.GaragePuzzle
import com.jc.hub.model.EchoMemory
import kotlinx.coroutines.delay
import kotlin.math.*

private val ProtoInk=Color(0xff111923)
private val ProtoBlue=Color(0xff83c8ff)
private val ProtoGold=Color(0xffffcf78)
private val ProtoWhite=Color(0xffe8edf3)
private val ProtoMuted=Color(0xff9caebf)
private val protoTitles=mapOf("flipdistrict" to "Flip District","rooftoprush" to "Rooftop Rush","shadowvault" to "Shadow Vault","swipegarage" to "Swipe Garage","echosteps" to "Echo Steps")

/** Functional graybox builds: temporary geometry, no generated art, music, or monetisation. */
@Composable fun PrototypeArcade(id:String,onSound:(String)->Unit={},onAudioScene:(String,Int)->Unit={_,_->}){
 val ctx=LocalContext.current
 val prefs=remember(id){ctx.getSharedPreferences("prototype-$id-v1",0)}
 var page by remember { mutableStateOf("menu") }
 var attempt by remember { mutableIntStateOf(0) }
 var stage by remember { mutableIntStateOf(1) }
 var best by remember { mutableIntStateOf(prefs.getInt("best",0)) }
 var paused by remember { mutableStateOf(false) }
 val owner=LocalLifecycleOwner.current
 DisposableEffect(owner){val obs=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_PAUSE)paused=true};owner.lifecycle.addObserver(obs);onDispose{owner.lifecycle.removeObserver(obs)}}
 LaunchedEffect(page,paused,stage){onAudioScene(if(paused&&page=="play")"paused"else page,stage)}
 BackHandler(page!="menu"){onSound("tap");paused=true}
 fun record(value:Int){if(value>best){best=value;prefs.edit().putInt("best",value).apply()}}
 Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(protoTitles[id]?:id,style=MaterialTheme.typography.headlineMedium)
  Text("PLAYABLE PROTOTYPE · temporary shapes",style=MaterialTheme.typography.labelSmall,color=ProtoGold)
  if(page=="menu"){
   Spacer(Modifier.weight(.3f))
   Text(when(id){
    "flipdistrict"->"Hold for about one second to charge a jump. Release to launch. Hold in the air to flip; release to stop turning. Land upright on five rooftops."
    "rooftoprush"->"An automatic rooftop run. Tap Jump before the gaps and reach 300 metres."
    "shadowvault"->"A parkour timing test. Jump the low crates and slide under the alternating overhead beams. Reach 300 metres."
    "swipegarage"->"Slide cars along their lane. Clear a route for the red car and move it out through the right-hand exit. Three test boards."
    else->"Watch the glowing route, then tap its tiles in the same order. Ten rounds grow from four steps to thirteen."},style=MaterialTheme.typography.titleLarge)
   Text("Best: $best ${if(id=="swipegarage"||id=="echosteps")"rounds cleared"else"points"}",color=ProtoBlue)
   Spacer(Modifier.weight(.4f))
   Button(onClick={onSound("tap");stage=1;attempt++;paused=false;page="play"},modifier=Modifier.fillMaxWidth().height(56.dp)){Text("Start prototype")}
   Text("Testing focus: controls, difficulty and whether the core loop is fun. Progression and final assets come after your feedback.",color=ProtoMuted,style=MaterialTheme.typography.bodySmall)
   Spacer(Modifier.height(16.dp))
  }else{
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("${if(id=="swipegarage")"Board $stage / 3"else if(id=="echosteps")"Round $stage / 10"else "Best $best"}",color=ProtoMuted);TextButton(onClick={onSound("tap");paused=true}){Text("Pause")}}
   key(attempt,stage){when(id){
    "swipegarage"->GaragePrototype(stage,paused,{onSound("win");record(stage)},{onSound("tap");if(stage<3)stage++ else page="menu"},{onSound("tap");attempt++},Modifier.weight(1f),onSound)
    "echosteps"->EchoPrototype(stage,paused,{record(stage)},{if(stage<10)stage++ else page="menu"},{attempt++},Modifier.weight(1f))
    else->MotionPrototype(id,paused,{record(it)},{attempt++},Modifier.weight(1f))
   }}
  }
 }
 if(paused&&page=="play")AlertDialog(onDismissRequest={},title={Text("Paused")},text={Text("The game stops here, including when you leave the app.")},confirmButton={TextButton(onClick={onSound("tap");paused=false}){Text("Resume")}},dismissButton={Row{TextButton(onClick={onSound("tap");attempt++;paused=false}){Text("Restart")};TextButton(onClick={onSound("tap");page="menu";paused=false}){Text("Menu")}}})
}

@Composable private fun MotionPrototype(id:String,paused:Boolean,onRecord:(Int)->Unit,onRetry:()->Unit,modifier:Modifier){
 val run=remember{ArcadeMotion(id)};var frame by remember{mutableIntStateOf(0)}
 var running by remember{mutableStateOf(id!="flipdistrict")}
 LaunchedEffect(paused,running){if(paused)run.cancelInput();if(!paused&&running){var last=0L;var accumulated=0.0
  while(true){withFrameNanos{now->if(last!=0L){accumulated+=((now-last)/1e9).coerceAtMost(.08);while(accumulated>=1.0/120){run.step(1.0/120);accumulated-=1.0/120}};last=now;frame++};if(run.failed||run.won){onRecord(run.score);running=false;break};if(id=="flipdistrict"&&!run.air&&!run.held){running=false;break}}
 }}
 Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(if(run.won)"Complete!" else if(run.failed)"${if(id=="flipdistrict")"Missed landing"else"Run ended"}" else if(id=="flipdistrict")"Landings ${run.landings} / 5 · ${run.score} pts" else "${run.score} / 300 m",color=if(run.failed)Color(0xffff9898)else ProtoBlue)
  val redraw=frame
  Canvas(Modifier.fillMaxWidth().weight(1f).background(ProtoInk).semantics{contentDescription="${protoTitles[id]} game board"}){
   @Suppress("UNUSED_VARIABLE")val read=redraw
   val scale=size.width/400f;val floor=size.height*.73f;val camera=max(0.0,run.x-95)
   fun sx(x:Double)=((x-camera)*scale).toFloat()
   fun sy(y:Double)=floor-(y*scale).toFloat()
   // Background grid makes motion speed and distance easy to judge without assets.
   for(i in 0..10){val xx=((i*60-(camera*.25%60))*scale).toFloat();drawLine(Color(0xff1d2b3b),Offset(xx,0f),Offset(xx,size.height))}
   if(id=="flipdistrict"){
    for(i in max(0,(camera/235).toInt())..(camera/235).toInt()+3){val x=sx(i*235.0);drawRect(Color(0xff425368),Offset(x,floor),Size(170*scale,size.height-floor));drawLine(ProtoBlue,Offset(x,floor),Offset(x+170*scale,floor),4*scale)}
   }else if(id=="rooftoprush"){
    var start=camera-100
    for(i in max(0,((camera-500)/300).toInt())..(camera/300).toInt()+3){val gap=420+i*300.0;if(gap>=start){drawRect(Color(0xff425368),Offset(sx(start),floor),Size(((gap-start)*scale).toFloat(),size.height-floor));start=gap+70}}
   }else{
    drawRect(Color(0xff425368),Offset(0f,floor),Size(size.width,size.height-floor))
    for(i in max(0,((camera-450)/300).toInt())..(camera/300).toInt()+3){val x=sx(420+i*300.0);if(i%2==0)drawRect(ProtoGold,Offset(x,sy(43.0)),Size(32*scale,43*scale))else drawRect(Color(0xffcc8cff),Offset(x,sy(100.0)),Size(32*scale,66*scale))}
   }
   if(id=="flipdistrict"&&!run.air){
    val predicted=run.x+(180+50*run.charge)*(2*(380+120*run.charge)/900)
    drawCircle(ProtoGold,9*scale,Offset(sx(predicted),floor-3*scale),style=Stroke(2*scale))
   }
   val feet=Offset(sx(run.x),sy(run.y));val center=feet-Offset(0f,23*scale)
   rotate(run.angle.toFloat(),center){
    if(run.slide)drawRoundRect(ProtoBlue,feet-Offset(18*scale,18*scale),Size(40*scale,16*scale),androidx.compose.ui.geometry.CornerRadius(6*scale))
    else {drawCircle(ProtoWhite,7*scale,feet-Offset(0f,43*scale));drawLine(ProtoBlue,feet-Offset(0f,34*scale),feet-Offset(0f,15*scale),5*scale);drawLine(ProtoBlue,feet-Offset(0f,16*scale),feet+Offset(-10*scale,0f),4*scale);drawLine(ProtoBlue,feet-Offset(0f,16*scale),feet+Offset(10*scale,0f),4*scale);drawLine(ProtoWhite,feet-Offset(12*scale,28*scale),feet+Offset(12*scale,-25*scale),3*scale)}
   }
  }
  if(id=="flipdistrict"){
   LinearProgressIndicator(progress={run.charge.toFloat()},modifier=Modifier.fillMaxWidth())
   Box(Modifier.fillMaxWidth().height(72.dp).background(ProtoBlue.copy(alpha=.2f)).semantics{contentDescription="Hold to charge or flip"}.pointerInput(paused){detectTapGestures(onPress={if(!paused){run.press();running=true;if(tryAwaitRelease())run.release()else run.cancelInput()}})},contentAlignment=Alignment.Center){Text(if(run.air)"HOLD to flip · RELEASE to stop"else "HOLD to charge · RELEASE to jump")}
   Text("Gold ring predicts your landing. Land upright; five rooftop advances wins.",style=MaterialTheme.typography.bodySmall,color=ProtoMuted)
  }else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Button(onClick={if(!paused)run.jump();frame++},enabled=!run.failed&&!run.won,modifier=Modifier.weight(1f).height(64.dp)){Text("Jump")}
   if(id=="shadowvault")Button(onClick={if(!paused)run.duck();frame++},enabled=!run.failed&&!run.won,modifier=Modifier.weight(1f).height(64.dp)){Text("Slide")}
  }
  if(run.failed||run.won)Button(onClick=onRetry,modifier=Modifier.fillMaxWidth()){Text("Try again")}
  Spacer(Modifier.height(8.dp))
 }
}

@Composable private fun GaragePrototype(stage:Int,paused:Boolean,onWin:()->Unit,onNext:()->Unit,onRetry:()->Unit,modifier:Modifier,onSound:(String)->Unit){
 val game=remember{GaragePuzzle(stage-1)};var tick by remember{mutableIntStateOf(0)};var selected by remember{mutableIntStateOf(0)}
 val undo=remember{mutableListOf<Pair<String,Int>>()}
 fun move(index:Int,delta:Int){if(paused||game.won||delta==0)return;val old=game.encode() to game.moves;if(game.move(index,delta)){undo.add(old);tick++;if(game.won)onWin()else onSound("move")}else onSound("blocked")}
 Column(modifier,verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(if(game.won)"Exit cleared!" else "${game.moves} moves · selected car ${selected+1}",color=ProtoBlue)
  val redraw=tick
  Canvas(Modifier.fillMaxWidth().aspectRatio(1f).background(ProtoInk).semantics{contentDescription="Garage puzzle board"}
   .pointerInput(paused){val cell=size.width/6f;awaitEachGesture{
    val down=awaitFirstDown(requireUnconsumed=false)
    val c=(down.position.x/cell).toInt();val r=(down.position.y/cell).toInt()
    var index=-1
    game.cars.forEachIndexed{i,v->if(r>=v.row&&r<v.row+(if(v.horizontal)1 else v.length)&&c>=v.col&&c<v.col+(if(v.horizontal)v.length else 1))index=i}
    if(index>=0&&!paused){selected=index;onSound("tap")}
    var drag=Offset.Zero
    do{val event=awaitPointerEvent();val change=event.changes.firstOrNull{it.id==down.id}?:break;drag+=change.position-change.previousPosition;change.consume()}while(event.changes.any{it.id==down.id&&it.pressed})
    if(index>=0&&!paused){val car=game.cars[index];move(index,((if(car.horizontal)drag.x else drag.y)/cell).roundToInt().coerceIn(-6,6))}
   }}
  ){
   @Suppress("UNUSED_VARIABLE")val read=redraw;val cell=size.width/6
   for(i in 0..6){drawLine(Color(0xff304050),Offset(i*cell,0f),Offset(i*cell,size.height));drawLine(Color(0xff304050),Offset(0f,i*cell),Offset(size.width,i*cell))}
   drawLine(Color.Green,Offset(size.width-3,2*cell),Offset(size.width-3,3*cell),6f)
   game.cars.forEachIndexed{i,c->val pos=Offset(c.col*cell+5,c.row*cell+5);val dimensions=Size(cell*(if(c.horizontal)c.length else 1)-10,cell*(if(c.horizontal)1 else c.length)-10)
    drawRoundRect(if(i==0)Color(0xffed747b)else if(i%2==0)ProtoGold else ProtoBlue,pos,dimensions,androidx.compose.ui.geometry.CornerRadius(8f))
    if(i==selected)drawRoundRect(ProtoWhite,pos,dimensions,androidx.compose.ui.geometry.CornerRadius(8f),style=Stroke(3f))
   }
  }
  Text("Drag along a car's lane, or tap a car and use the buttons. Red car exits right →",color=ProtoMuted,style=MaterialTheme.typography.bodySmall)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={move(selected,-1)},enabled=!game.won,modifier=Modifier.weight(1f)){Text(if(game.cars[selected].horizontal)"← Left"else"↑ Up")};Button(onClick={move(selected,1)},enabled=!game.won,modifier=Modifier.weight(1f)){Text(if(game.cars[selected].horizontal)"Right →"else"Down ↓")}}
  Row{TextButton(onClick={if(undo.isNotEmpty()){onSound("undo");val v=undo.removeAt(undo.lastIndex);game.won=false;game.restore(v.first,v.second);tick++}},enabled=undo.isNotEmpty()){Text("Undo")};TextButton(onClick=onRetry){Text("Reset board")}}
  if(game.won)Button(onClick=onNext,modifier=Modifier.fillMaxWidth()){Text(if(stage<3)"Next board"else"Finish prototype")}
  Spacer(Modifier.weight(1f))
 }
}

@Composable private fun EchoPrototype(stage:Int,paused:Boolean,onWin:()->Unit,onNext:()->Unit,onRetry:()->Unit,modifier:Modifier){
 val game=remember{EchoMemory(stage)};var light by remember{mutableIntStateOf(-1)};var tick by remember{mutableIntStateOf(0)};var showing by remember{mutableStateOf(true)};var elapsed by remember{mutableIntStateOf(0)}
 LaunchedEffect(paused,showing){if(showing&&!paused){while(elapsed<game.path.size*850+400){light=if(elapsed>=400&&((elapsed-400)/850)<game.path.size&&((elapsed-400)%850)<600)game.path[((elapsed-400)/850).coerceAtMost(game.path.lastIndex)]else -1;delay(50);elapsed+=50};light=-1;showing=false}}
 Column(modifier,verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(when{game.failed->"Wrong tile. Watch and try again.";game.won->"Route remembered!";showing->"Watch the route…";else->"Your turn · ${game.progress} / ${game.path.size}"},color=ProtoBlue)
  val redraw=tick
  Canvas(Modifier.fillMaxWidth().aspectRatio(1f).background(ProtoInk).semantics{contentDescription="Echo memory tile board"}.pointerInput(paused,showing){detectTapGestures{p->if(!paused&&!showing){val c=(p.x/size.width*4).toInt();val r=(p.y/size.height*4).toInt();if(c in 0..3&&r in 0..3){game.tap(r*4+c);tick++;if(game.won)onWin()}}}}){
   @Suppress("UNUSED_VARIABLE")val read=redraw;val cell=size.width/4
   for(i in 0..15){val completed=!showing&&(0 until game.progress).any{game.path[it]==i};val fill=when{light==i->ProtoGold;completed->ProtoBlue;else->Color(0xff304050)}
    drawRoundRect(fill,Offset(i%4*cell+5,i/4*cell+5),Size(cell-10,cell-10),androidx.compose.ui.geometry.CornerRadius(10f))
    if(completed)drawCircle(ProtoInk,5f,Offset((i%4+.5f)*cell,(i/4+.5f)*cell))
   }
  }
  Text("Remember the order, including the first tile. Taps are disabled while the path is playing.",color=ProtoMuted,style=MaterialTheme.typography.bodySmall)
  if(game.failed)Button(onClick=onRetry,modifier=Modifier.fillMaxWidth()){Text("Replay route")}
  if(game.won)Button(onClick=onNext,modifier=Modifier.fillMaxWidth()){Text(if(stage<10)"Next round"else"Finish prototype")}
  Spacer(Modifier.weight(1f))
 }
}
