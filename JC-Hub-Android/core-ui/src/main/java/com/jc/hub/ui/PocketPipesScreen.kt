package com.jc.hub.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.jc.hub.model.Pipes

@Composable fun PocketPipesScreen() {
    var seed by rememberSaveable { mutableLongStateOf(1L) }
    // Keep rotations across activity recreation by saving the turn list.
    var turns by rememberSaveable(seed) { mutableStateOf(List(16) { 0 }) }
    val game=remember(seed,turns) { Pipes(4,seed).apply { turns.forEachIndexed { i,n->repeat(n) { turn(i) } } } }
    val powered=game.powered()
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Pocket Pipes",style=MaterialTheme.typography.headlineLarge)
        Text("Rotate pipes to carry blue power from the source to every lamp.")
        Text("Seed $seed • ${powered.count { it }}/16 connected",color=JCBlue)
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            repeat(4) { y-> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                repeat(4) { x->
                    val cell=y*4+x;val mask=game.tile(cell)
                    val color=if(powered[cell]) JCBlue else Color(0xFF61758C)
                    Canvas(Modifier.weight(1f).aspectRatio(1f)
                        .semantics { contentDescription="Tile ${cell+1}, ${if(powered[cell]) "powered" else "unpowered"}, connections $mask"; role=Role.Button }
                        .clickable { turns=turns.toMutableList().also { it[cell]=(it[cell]+1)%4 } }) {
                        drawRect(Color(0xFF152537))
                        val center=Offset(size.width/2,size.height/2)
                        repeat(4) { d-> if(mask and (1 shl d)!=0) {
                            val end=Offset(center.x+Pipes.DX[d]*size.width/2,center.y+Pipes.DY[d]*size.height/2)
                            drawLine(color,center,end,10.dp.toPx())
                        } }
                        drawCircle(if(cell==0)Color.White else color,7.dp.toPx(),center)
                    }
                }
            } }
        }
        if(game.isSolved()) Text("All lamps connected!",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.secondary)
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick={turns=List(16){0}}) { Text("Restart") }
            Button(onClick={seed++}) { Text("Next seed") }
        }
        Text("Prototype • 4 × 4 is a provisional difficulty. Every generated board starts as a connected solution.")
    }
}
