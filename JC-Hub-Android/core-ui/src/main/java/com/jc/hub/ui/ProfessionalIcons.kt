package com.jc.hub.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.*

/** Neutral vector UI symbols. App artwork is rendered separately and is never tinted. */
enum class ProSymbol(val data:String){
 WALLET("M3 6 Q3 4 5 4 H19 V8 M3 6 V19 Q3 21 5 21 H20 Q22 21 22 19 V8 H5 Q3 8 3 6 Z M22 12 H16 V17 H22 M18 14.5 H18.1"),
 CARD("M4 4 H20 Q22 4 22 6 V18 Q22 20 20 20 H4 Q2 20 2 18 V6 Q2 4 4 4 Z M2 9 H22 M6 15 H10"),
 COINS("M4 6 C4 3 20 3 20 6 C20 9 4 9 4 6 Z M4 6 V11 C4 14 20 14 20 11 V6 M4 11 V16 C4 19 20 19 20 16 V11"),
 SCAN("M8 3 H4 Q3 3 3 4 V8 M16 3 H20 Q21 3 21 4 V8 M21 16 V20 Q21 21 20 21 H16 M8 21 H4 Q3 21 3 20 V16 M7 12 H17"),
 DOWN("M12 3 V20 M6 14 L12 20 L18 14"),
 UP("M12 21 V4 M6 10 L12 4 L18 10"),
 GRID("M3 3 H9 V9 H3 Z M15 3 H21 V9 H15 Z M3 15 H9 V21 H3 Z M15 15 H21 V21 H15 Z"),
 FILE("M6 3 H14 L20 9 V21 H4 V5 Q4 3 6 3 Z M14 3 V9 H20 M8 13 H16 M8 17 H14"),
 HOME("M3 10 L12 3 L21 10 M5 9 V21 H10 V15 H14 V21 H19 V9"),
 LIST("M9 5 H21 M9 12 H21 M9 19 H21 M3 5 H4 M3 12 H4 M3 19 H4"),
 CHART("M4 21 V13 H8 V21 M10 21 V8 H14 V21 M16 21 V3 H20 V21 M2 21 H22"),
 TRANSFER("M3 7 H20 M15 2 L20 7 L15 12 M21 17 H4 M9 12 L4 17 L9 22"),
 DOWNLOAD("M12 3 V16 M7 11 L12 16 L17 11 M4 16 V21 H20 V16"),
 CALENDAR("M5 5 H19 Q21 5 21 7 V20 Q21 22 19 22 H5 Q3 22 3 20 V7 Q3 5 5 5 Z M7 2 V8 M17 2 V8 M3 11 H21 M7 15 H9 M13 15 H15 M7 18 H9"),
 SETTINGS("M10 3 H14 L15 6 L18 7 L21 6 L23 10 L20 12 L20 15 L22 17 L19 21 L16 20 L14 21 L13 23 H9 L8 20 L5 19 L2 20 L0 16 L3 14 L3 11 L1 9 L4 5 L7 6 L9 5 Z M15.5 12.5 A4 4 0 1 1 7.5 12.5 A4 4 0 1 1 15.5 12.5"),
 CLOSE("M5 5 L19 19 M19 5 L5 19"),
 PLUS("M12 4 V20 M4 12 H20"),
 MORE("M4 12 H4.1 M12 12 H12.1 M20 12 H20.1"),
 GAME("M7 6 H17 Q20 6 21 11 L23 18 Q23 21 20 21 L16 17 H8 L4 21 Q1 21 1 18 L3 11 Q4 6 7 6 Z M7 10 V16 M4 13 H10 M16 11 H16.1 M19 14 H19.1"),
 CHECK("M5 12 L10 17 L20 6"),
 EDIT("M15 3 L21 9 M4 14 L16 2 Q17 1 18 2 L22 6 Q23 7 22 8 L10 20 L3 22 Z M4 14 L10 20"),
 GRIP("M8 5 H8.1 M16 5 H16.1 M8 12 H8.1 M16 12 H16.1 M8 19 H8.1 M16 19 H16.1"),
 LOCK("M6 10 H18 Q20 10 20 12 V20 Q20 22 18 22 H6 Q4 22 4 20 V12 Q4 10 6 10 Z M7 10 V7 A5 5 0 0 1 17 7 V10 M12 15 V18"),
 CHEVRON("M9 5 L16 12 L9 19"),
 SEARCH("M16 16 L22 22 M18 10 A8 8 0 1 1 2 10 A8 8 0 1 1 18 10"),
 BIOMETRIC("M3 11 C3 0 21 0 21 11 M6 12 C6 4 18 4 18 12 V15 M9 14 V11 C9 7 15 7 15 11 V16 C15 19 17 21 19 21 M12 11 V16 C12 20 14 23 16 23 M6 15 C6 18 5 20 3 21 M9 17 C9 20 8 22 7 23 M21 14 V17"),
 SCROLL("M7 21 V3 M3 7 L7 3 L11 7 M17 3 V21 M13 17 L17 21 L21 17")
}
private val proPaths=ProSymbol.entries.associateWith{PathParser().parsePathString(it.data).toPath()}
@Composable fun ProfessionalIcon(symbol:ProSymbol,size:Dp=24.dp,tint:Color=MaterialTheme.colorScheme.onSurface,modifier:Modifier=Modifier){
 Canvas(modifier.size(size)){
  val unitScale=minOf(this.size.width,this.size.height)/26f
  translate((this.size.width-24*unitScale)/2,(this.size.height-24*unitScale)/2){scale(unitScale,unitScale,pivot=Offset.Zero){drawPath(proPaths.getValue(symbol),tint,style=Stroke(1.65f,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
 }
}
