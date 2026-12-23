package com.jc.hub

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive

@Composable internal fun HelperEditor(options:ScrollOptions,modifier:Modifier=Modifier,refresh:()->Unit) {
 val list=rememberLazyListState()
 val density=LocalDensity.current
 var order by remember{mutableStateOf(options.buttonOrder)}
 var dragging by remember{mutableStateOf<String?>(null)}
 var dragMoved by remember{mutableStateOf(false)}
 var dragCenter by remember{mutableFloatStateOf(0f)}
 val active=options.activeButtons()
 val edge=with(density){60.dp.toPx()}
 LaunchedEffect(options.buttonOrder){if(dragging==null)order=options.buttonOrder}
 fun shift(id:String,to:Int){val from=order.indexOf(id);if(from>=0&&to in order.indices&&from!=to){val first=list.firstVisibleItemIndex;val scroll=list.firstVisibleItemScrollOffset;order=order.toMutableList().apply{removeAt(from);add(to,id)};list.requestScrollToItem(first,scroll)}}
 fun reorderAtPointer(){
  val id=dragging?:return
  val candidate=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key!=id&&it.key in HelperButtons.ids&&dragCenter in it.offset.toFloat()..(it.offset+it.size).toFloat()}?:return
  shift(id,order.indexOf(candidate.key))
 }
 fun finish(){if(dragging!=null){options.buttonOrder=order;refresh()};dragging=null}
 LaunchedEffect(dragging){
  if(dragging!=null)while(isActive){
   withFrameNanos{ }
   if(!dragMoved)continue
   val info=list.layoutInfo
   val speed=when {dragCenter<info.viewportStartOffset+edge->-8f;dragCenter>info.viewportEndOffset-edge->8f;else->0f}
   if(speed!=0f){list.scrollBy(speed);reorderAtPointer()}
  }
 }
 LazyColumn(modifier.fillMaxWidth().semantics{contentDescription="Helper customization list"}.pointerInput(list){
  detectDragGesturesAfterLongPress(onDragStart={point->
   val item=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key in HelperButtons.ids&&point.y in it.offset.toFloat()..(it.offset+it.size).toFloat()}
   if(item!=null){dragMoved=false;dragging=item.key as String;dragCenter=item.offset+item.size/2f}
  },onDragCancel={order=options.buttonOrder;dragging=null},onDragEnd={finish()}){change,amount->if(dragging!=null){dragMoved=true;change.consume();dragCenter+=amount.y;reorderAtPointer()}}
 },state=list,userScrollEnabled=dragging==null,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
  item(key="heading"){
   Column(verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Your helper",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text("Choose your controls, then hold and drag a card to reorder.",color=ConsoleMuted)}
  }
  item(key="preview"){
   ConsoleCard(Modifier.fillMaxWidth()){
    Text("Button order preview",color=ConsoleMuted)
    HelperPreview(options,order.filter{it in active})
    Text("Play and Close always available",color=ConsoleMuted,style=MaterialTheme.typography.bodySmall)
   }
  }
  item(key="appearance"){
   ConsoleCard(Modifier.fillMaxWidth()){
    Text("Appearance",style=MaterialTheme.typography.titleMedium)
    Text("Helper size · ${options.helperDp} dp",color=ConsoleMuted)
    Slider(options.helperDp.toFloat(),{v->val next=v.toInt();if(next!=options.helperDp){options.helperDp=next;AutoScrollService.connected?.showControls()}},modifier=Modifier.semantics{contentDescription="Helper size"},valueRange=24f..72f)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Compact",color=ConsoleMuted,style=MaterialTheme.typography.labelSmall);Text("Large",color=ConsoleMuted,style=MaterialTheme.typography.labelSmall)}
    Text(if(AutoScrollService.connected!=null)"The floating helper appears live as you resize." else "Enable the service to see the floating helper while resizing.",style=MaterialTheme.typography.bodySmall,color=ConsoleMuted)
    Text("Opacity · ${(options.opacity*100).toInt()}%",color=ConsoleMuted)
    Slider(options.opacity,{v->options.opacity=v;refresh()},modifier=Modifier.semantics{contentDescription="Helper opacity"},valueRange=.35f..1f)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(!options.horizontal,{options.horizontal=false;refresh()},label={Text("Vertical")});FilterChip(options.horizontal,{options.horizontal=true;refresh()},label={Text("Horizontal")})}
   }
  }
  item(key="dragHint"){Text("Drag to reorder",color=ConsoleMuted)}
  items(order,key={it}){id->
   val lifted=dragging==id
   val offset=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key==id}?.let{dragCenter-it.offset-it.size/2f}?:0f
   val translation by animateFloatAsState(if(lifted)offset else 0f,animationSpec=if(lifted)snap() else spring(stiffness=Spring.StiffnessMediumLow),label="Card settle")
   val elevation by animateDpAsState(if(lifted)14.dp else 2.dp,label="Card lift")
   val scale by animateFloatAsState(if(lifted)1.025f else 1f,label="Card lift scale")
   Row(Modifier.fillMaxWidth().heightIn(min=68.dp)
    .animateItem(placementSpec=if(lifted)null else spring(stiffness=Spring.StiffnessMediumLow))
    .zIndex(if(lifted)1f else 0f)
    .graphicsLayer{translationY=translation;scaleX=scale;scaleY=scale}
    .shadow(elevation,RoundedCornerShape(16.dp)).background(if(lifted)Color(0xFF1B4564) else Color(0xFF14283B),RoundedCornerShape(16.dp))
    .border(1.dp,if(lifted)ConsoleCyan else Color(0xFF2B4B62),RoundedCornerShape(16.dp))
    .semantics{
     contentDescription="Helper card $id"
     stateDescription=if(lifted)"Moving" else "Ready"
     customActions=listOf(CustomAccessibilityAction("Move earlier"){shift(id,(order.indexOf(id)-1).coerceAtLeast(0));options.buttonOrder=order;refresh();true},CustomAccessibilityAction("Move later"){shift(id,(order.indexOf(id)+1).coerceAtMost(order.lastIndex));options.buttonOrder=order;refresh();true})
    }.padding(start=12.dp,end=8.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically) {
    HelperArt(HelperButtons.icon(id),36.dp)
    Text(HelperButtons.label(id),Modifier.weight(1f).padding(horizontal=10.dp),style=MaterialTheme.typography.bodyMedium)
    Checkbox(id in active,{checked->options.showButton(id,checked);refresh()},enabled=id !in listOf("play","close"),modifier=Modifier.semantics{contentDescription="Show $id"})
    Box(Modifier.size(36.dp).semantics{contentDescription="Drag $id"},contentAlignment=Alignment.Center){HelperArt(11,22.dp)}
   }
  }
  item(key="footer"){Text("Play tucks the helper into a small bubble. Tap the bubble to pause and expand.",style=MaterialTheme.typography.bodySmall,color=ConsoleMuted)}
 }
}

@Composable private fun HelperPreview(options:ScrollOptions,active:List<String>) {
 val extent=HelperDimensions.button(options).dp
 val pad=HelperDimensions.padding(options).dp
 val inset=HelperDimensions.inset(options).dp
 val shell=Modifier.alpha(options.opacity).clip(RoundedCornerShape((extent+pad*2)/2)).background(Color(0xFF101923)).border(1.dp,Color(0xFF354754),RoundedCornerShape((extent+pad*2)/2)).padding(pad)
 @Composable fun control(index:Int){Box(Modifier.size(extent),contentAlignment=Alignment.Center){HelperArt(index,extent-inset*2)}}
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
  Row(shell,verticalAlignment=Alignment.CenterVertically){control(11);active.forEach{control(HelperButtons.icon(it))}}
 }
}
