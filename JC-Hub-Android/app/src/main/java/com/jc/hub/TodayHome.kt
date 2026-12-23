package com.jc.hub

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import com.jc.hub.model.Money
import com.jc.hub.ui.JCBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Navy=Color(0xFF0B1728)
private val Muted=Color(0xFFA7B8D1)

/** Original generated artwork is sampled at runtime; labels remain accessible native text. */
@Composable internal fun Art(index:Int, size:Dp=48.dp) {
    val atlas=ImageBitmap.imageResource(com.jc.hub.ui.R.drawable.jc_tactile_atlas)
    val xs=listOf(80,316,552,788,1024,1260)
    Canvas(Modifier.size(size).clip(RoundedCornerShape(12.dp))) {
        val x=if(index==6)965 else xs[index]
        val y=if(index==6)545 else 104
        val w=if(index==6)282 else 195
        val h=if(index==6)267 else 195
        drawImage(atlas,srcOffset=IntOffset(x,y),srcSize=IntSize(w,h),dstSize=IntSize(this.size.width.toInt(),this.size.height.toInt()))
    }
}

@Composable internal fun RaisedCard(modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit) {
    Column(modifier.shadow(7.dp,RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFF20334B),Color(0xFF142438))))
        .border(1.dp,Color(0xFF354B65),RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}

@Composable internal fun TactileButton(label:String, action:()->Unit) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(Modifier.shadow(if(pressed)1.dp else 5.dp,RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(
            if(pressed)listOf(Color(0xFF064492),Color(0xFF0B5AC0)) else listOf(Color(0xFF2BA9FF),Color(0xFF075CE0))))
        .border(1.dp,Color(0xFF47ACFF),RoundedCornerShape(14.dp))
        .clickable(source,null,role=androidx.compose.ui.semantics.Role.Button,onClick=action)
        .heightIn(min=48.dp).padding(horizontal=20.dp,vertical=12.dp),contentAlignment=Alignment.Center) {
        Text(label,color=Color.White,fontWeight=FontWeight.SemiBold)
    }
}

@Composable internal fun TodayHome(open:(String)->Unit) {ThumbDockHome(open)}

@Composable internal fun ToolDirectory(open:(String)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(vertical=16.dp)) {
        item {Text("Your tools",style=MaterialTheme.typography.headlineLarge)}
        listOf(Triple("Notes","notes",0),Triple("Tasks","tasks",1),Triple("Budget","budget",2),Triple("Auto Scroll","autoscroll",3)).forEach { (title,key,icon)->
            item {RaisedCard(Modifier.fillMaxWidth().clickable{open(key)}) {Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){Art(icon);Text(title,style=MaterialTheme.typography.titleMedium)}}}
        }
        listOf("Passwords" to "passwords","Authenticator" to "authenticator","Dual apps" to "dual").forEach {(title,key)->item {OutlinedCard(onClick={open(key)},modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp)){Text(title,modifier=Modifier.weight(1f));Text("Soon",color=Muted)}}}}
    }
}
