package com.jc.hub

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.jc.hub.data.HubStore
import kotlin.math.*

/** Real resources load independently of the optional brand animation. */
@Composable internal fun StartupGate(content:@Composable ()->Unit) {
    val context=LocalContext.current
    var mark by remember { mutableStateOf<ImageBitmap?>(null) }
    var ready by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var skipped by remember { mutableStateOf(false) }
    val progress=remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f,tween(3600,easing=LinearEasing)) }
    LaunchedEffect(attempt) {
        failure=false
        try {
            val result=withContext(Dispatchers.IO) {
                HubArtwork.preload(context.resources)
                val logo=HubArtwork.logo(context.resources).asImageBitmap()
                BitmapFactory.decodeResource(context.resources,com.jc.hub.ui.R.drawable.jc_tactile_atlas)?.recycle()
                HubStore(context.applicationContext).use { store -> listOf("notes","tasks","budget").forEach {store.list(it)} }
                logo
            }
            mark=result;ready=true
        } catch(e:Exception) {failure=true}
    }
    if(ready&&(skipped||progress.value>=1f)) {content();return}
    val t=progress.value
    val canSkip=t>=0.48f
    val loop=rememberInfiniteTransition(label="Loading dots")
    val phase by loop.animateFloat(0f,3f,infiniteRepeatable(tween(1000,easing=LinearEasing)),label="Dot sequence")
    Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)
        .semantics { contentDescription="JC Hub startup animation" }
        .clickable(enabled=canSkip&&!failure) {skipped=true},horizontalAlignment=Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Canvas(Modifier.fillMaxWidth().padding(horizontal=32.dp).aspectRatio(2f).semantics { if(mark!=null) contentDescription="Controller artwork loaded" }) {
            val panel=((t-0.08f)/0.2f).coerceIn(0f,1f)
            val stamp=((t-0.28f)/0.13f).coerceIn(0f,1f)
            val clear=((t-0.42f)/0.12f).coerceIn(0f,1f)

            mark?.let { bitmap ->
                val scale=1f+0.15f*(1-stamp)
                val width=(size.width*scale).toInt();val height=(size.height*scale).toInt()
                drawImage(bitmap,dstSize=androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt()),colorFilter=ColorFilter.tint(Color(0xFF22CEFF)),alpha=panel*(1-stamp),filterQuality=FilterQuality.High)
                drawImage(bitmap,dstOffset=androidx.compose.ui.unit.IntOffset(((size.width-width)/2).toInt(),((size.height-height)/2).toInt()),dstSize=androidx.compose.ui.unit.IntSize(width,height),alpha=stamp,filterQuality=FilterQuality.High)
                // The original controller recesses are sequentially exposed after stamping.
                val fill=Color(0xFF24BFFF).copy(alpha=stamp)
                if(t<0.56f) {
                    val cx=size.width*.35f;val cy=size.height*.47f;val u=size.width*.034f
                    drawRect(fill,Offset(cx-u,cy-u*2),Size(u*2,u*4))
                    drawRect(fill,Offset(cx-u*2,cy-u),Size(u*4,u*2))
                }
                val holes=listOf(.753f to .292f,.704f to .37f,.807f to .37f,.753f to .45f)
                holes.forEachIndexed {index,(x,y)->if(t<.61f+index*.055f)drawCircle(fill,size.width*.029f,Offset(size.width*x,size.height*y))}
            }
        }
        Spacer(Modifier.height(30.dp))
        Text("JC Hub",fontSize=32.sp,color=Color.White,modifier=Modifier.alpha(((t-.75f)/.15f).coerceIn(0f,1f)))
        Text("Your tools. Your games.",color=Color(0xFF89BBED),modifier=Modifier.alpha(((t-.78f)/.15f).coerceIn(0f,1f)))
        Spacer(Modifier.weight(1f))
        if(failure) {
            Text("Could not prepare JC Hub.",color=Color.White)
            TextButton(onClick={attempt++}) {Text("Retry")}
        } else {
            Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {repeat(3) {i->Canvas(Modifier.size(6.dp)){drawCircle(if(phase.toInt()==i)Color(0xFF35D5FF) else Color(0xFF28415C))}}}
            Spacer(Modifier.height(16.dp))
            Text(if(skipped&&!ready)"Preparing your tools…" else if(canSkip)"Tap anywhere to skip" else "",color=Color(0xFFA1B7D0),fontSize=13.sp)
        }
        Spacer(Modifier.height(36.dp))
    }
}
