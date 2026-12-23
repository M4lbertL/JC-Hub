package com.jc.budget

import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.*

private val Ice = Color(0xFF5BE8F9)
private val ArcticBlue = Color(0xFF9FB8FF)
private val Seafoam = Color(0xFF66E3C4)
private val Expense = Color(0xFFFF9C86)
private val DarkOcean = Color(0xFF071526)
private val ArcColors = listOf(Ice, Seafoam, ArcticBlue)
private val panelShape = RoundedCornerShape(18.dp)
private val moneyFormat = NumberFormat.getNumberInstance(Locale.CANADA).apply { minimumFractionDigits=2; maximumFractionDigits=2 }
internal fun visualMoney(value:Long):String = synchronized(moneyFormat){moneyFormat.format(java.math.BigDecimal.valueOf(value,2))}

@Composable internal fun ArcticPanel(modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit) {
    val c=LocalBudget.current
    Column(modifier.clip(panelShape).background(Brush.verticalGradient(listOf(c.panel,c.bg.copy(alpha=.95f))))
        .border(1.dp,c.cyan.copy(alpha=.20f),panelShape).padding(11.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
}

@Composable private fun ArtImage(id:Int,modifier:Modifier=Modifier,scale:ContentScale=ContentScale.Crop,alignment:Alignment=Alignment.Center) {
    Image(painterResource(id),null,modifier,contentScale=scale,alignment=alignment)
}

@Composable internal fun ArcticIcon(id:Int,modifier:Modifier=Modifier) {
    Image(painterResource(id),null,modifier,contentScale=ContentScale.Fit)
}

internal fun accountIcon(a:BAccount)=cardIconResource(a.iconStyle,a.type)

internal fun cardIconResource(style:String,type:String):Int=when(style){
    "ice"->R.drawable.card_icon_ice
    "graphite"->R.drawable.card_icon_graphite
    "platinum"->R.drawable.card_icon_platinum
    "gold"->R.drawable.card_icon_gold
    "emerald"->R.drawable.card_icon_emerald
    "purple"->R.drawable.card_icon_purple
    "copper"->R.drawable.card_icon_copper
    "frost"->R.drawable.card_icon_frost
    "constellation"->R.drawable.card_icon_constellation
    "coral"->R.drawable.card_icon_coral
    "wallet"->R.drawable.card_icon_wallet
    "savings"->R.drawable.card_icon_savings
    else->when(type){
        "credit"->R.drawable.arctic_icon_credit
        "savings"->R.drawable.arctic_icon_investment
        else->R.drawable.arctic_icon_wallet
    }
}


@Composable internal fun ArcticTransactionIcon(t:BTx,state:BState,modifier:Modifier=Modifier) {
    val category=state.categories.firstOrNull{it.currency==state.account(t.account).currency&&it.name.equals(t.category,true)}
    val icon=when {
        t.kind=="payment"||t.kind=="transfer"->R.drawable.arctic_icon_credit
        category!=null&&category.iconStyle!="auto"->categoryIconResource(category.iconStyle,t.category)
        t.kind=="income"||t.kind=="interest"->R.drawable.arctic_icon_investment
        else->categoryIconResource("auto",t.category)
    }
    ArcticIcon(icon,modifier)
}

@Composable internal fun ArcticCategoryIcon(category:BCategory,modifier:Modifier=Modifier) {
    ArcticIcon(categoryIconResource(category.iconStyle,category.name),modifier)
}

/** The art is decorative; every monetary figure is rendered from BState. */
@Composable internal fun ArcticOverview(
    state:BState, month:String, onAccount:(String)->Unit, onAccounts:()->Unit, onMonth:(String)->Unit, onCompactChange:(Boolean)->Unit={}, onCalendar:()->Unit={}, onFinancePayments:((FinancePaymentFilters)->Unit)?=null,onTransaction:((BTx)->Unit)?=null,onCalendarMonth:((String)->Unit)?=null,onForecastMatch:((String,String)->Unit)?=null,includeOutlook:Boolean=true
) {
    val c=LocalBudget.current
    val currency=state.settings.currency
    val accounts=state.accounts.filter{!it.hidden&&it.currency==currency}
    val cash=accounts.filter{it.type!="credit"}.sumOf{state.recorded(it)}
    val owed=accounts.filter{it.type=="credit"}.sumOf{state.recorded(it)}
    var flowPeriod by remember{mutableStateOf("month")}
    val flowDates=cashFlowDates(flowPeriod,month)
    val flow=state.cashFlow(flowDates.first,flowDates.second,currency)
    val income=flow.income
    val spending=flow.expenses
    val net=cash-owed
    var page by remember(accounts.map{it.id}){mutableIntStateOf(0)}
    val pages=(accounts.size+2)/3
    val currentAccounts=accounts.drop(page*3).take(3)
    val progress=remember{Animatable(if(c.motion)0f else 1f)}
    LaunchedEffect(c.motion,page,net){
        if(c.motion){progress.snapTo(.15f);progress.animateTo(1f,tween(720,easing=FastOutSlowInEasing))}
        else progress.snapTo(1f)
    }
    var compact by remember{mutableStateOf(state.settings.compactOverview)}
    LaunchedEffect(state.settings.compactOverview){compact=state.settings.compactOverview}
    if(compact)ArcticPanel(Modifier.fillMaxWidth().semantics{contentDescription="Compact account overview"}){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text("Net money",color=c.muted,fontSize=11.sp);Text(bmoney(net,currency),color=c.text,fontSize=22.sp,fontWeight=FontWeight.Bold)}
            TextButton(onClick={compact=false;onCompactChange(false)},modifier=Modifier.semantics{contentDescription="Expand account orbit"}){Text("Orbit ›",fontSize=12.sp)}
        }
        Text("Cash ${bmoney(cash,currency)} · credit owed ${bmoney(owed,currency)}",color=c.muted,fontSize=12.sp)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            items(accounts,key={it.id}){a->Row(Modifier.clip(RoundedCornerShape(12.dp)).background(c.bg).clickable{onAccount(a.id)}.semantics{contentDescription="Open ${a.name}"}.padding(8.dp),verticalAlignment=Alignment.CenterVertically){ArcticIcon(accountIcon(a),Modifier.size(24.dp));Text(a.name,color=c.text,fontSize=12.sp,modifier=Modifier.padding(start=5.dp))}}
        }
    }
    if(!compact){
    TextButton(onClick={compact=true;onCompactChange(true)},modifier=Modifier.semantics{contentDescription="Collapse account orbit"}){Text("Compact overview")}
    var swiped by remember{mutableFloatStateOf(0f)}
    BoxWithConstraints(Modifier.fillMaxWidth().height(360.dp).clip(panelShape).background(DarkOcean)
        .then(if(pages>1)Modifier.pointerInput(pages,page){detectHorizontalDragGestures(
            onDragStart={swiped=0f},
            onHorizontalDrag={change,amount->change.consume();swiped+=amount},
            onDragEnd={if(swiped< -60f)page=(page+1).coerceAtMost(pages-1)else if(swiped>60f)page=(page-1).coerceAtLeast(0)}
        )}else Modifier)) {
        val w=maxWidth
        ArtImage(R.drawable.arctic_lake,Modifier.fillMaxWidth().height(196.dp).align(Alignment.TopCenter),alignment=Alignment.TopCenter)
        Box(Modifier.fillMaxWidth().height(196.dp).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(DarkOcean.copy(alpha=.21f),Color.Transparent,DarkOcean))))
        ArtImage(R.drawable.arctic_fox,Modifier.fillMaxWidth().height(145.dp).align(Alignment.BottomCenter),alignment=Alignment.BottomEnd)
        Box(Modifier.fillMaxWidth().height(145.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(DarkOcean,DarkOcean.copy(alpha=.34f),Color.Transparent))))
        LakeShimmer(Modifier.fillMaxWidth().height(80.dp).align(Alignment.BottomCenter))
        Column(Modifier.align(Alignment.TopCenter).padding(top=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text("Your accounts",fontSize=20.sp,fontWeight=FontWeight.SemiBold,color=c.text)
            Text("$currency · Tap an account to explore",fontSize=12.sp,lineHeight=15.sp,color=c.muted)
        }
        val diameter=(w*.60f).coerceAtMost(224.dp)
        val centerY=216.dp
        val node=(w*.265f).coerceIn(82.dp,96.dp)
        Canvas(Modifier.size(diameter).offset(x=(w-diameter)/2,y=centerY-diameter/2)) {
            val stroke=8.dp.toPx()
            val radius=size.minDimension/2-stroke
            val top=Offset(stroke,stroke)
            val extent=Size(radius*2,radius*2)
            drawCircle(Ice.copy(alpha=.15f),radius=radius,style=Stroke(19.dp.toPx()))
            drawArc(Brush.sweepGradient(ArcColors+ArcColors.first()),-90f,360f*progress.value,false,top,extent,style=Stroke(stroke,cap=StrokeCap.Round))
            for(i in 0..2) {
                val a=(30+i*120)*PI/180
                drawCircle(Color.White.copy(alpha=.85f),3.dp.toPx(),Offset(center.x+cos(a).toFloat()*radius,center.y+sin(a).toFloat()*radius))
            }
        }
        Column(Modifier.width(w*.40f).offset(x=w*.30f,y=centerY-48.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text("Net money",color=c.muted,fontSize=12.sp,lineHeight=16.sp)
            Text(visualMoney(net),color=c.text,fontSize=if(visualMoney(net).length>11)21.sp else 30.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(currency,color=c.muted,fontSize=11.sp,lineHeight=13.sp)
            Text("${when(flowPeriod){"day"->"Day";"week"->"Week";else->"Month"}}  ${if(income>=spending)"+" else "−"}${visualMoney(abs(income-spending))}",fontSize=11.sp,lineHeight=15.sp,color=if(income>=spending)c.mint else c.red,maxLines=1)
        }
        val positions=listOf(Offset(.50f,0f),Offset(.19f,0f),Offset(.81f,0f))
        currentAccounts.forEachIndexed{ i,a->
            val y=if(i==0)centerY-diameter/2 else centerY+diameter*.24f
            val x=w*positions[i].x
            OrbitAccountNode(a,state.recorded(a),ArcColors[i],Modifier.offset(x=x-node/2,y=y-node/2).size(node).graphicsLayer{scaleX=.92f+.08f*progress.value;scaleY=.92f+.08f*progress.value;alpha=.55f+.45f*progress.value},{onAccount(a.id)})
        }
        if(currentAccounts.isEmpty()) Text("Add an account to begin",Modifier.align(Alignment.BottomCenter).padding(bottom=45.dp),color=c.text,fontSize=14.sp)
        if(pages>1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom=2.dp).height(36.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={page=(page-1).coerceAtLeast(0)},enabled=page>0,modifier=Modifier.semantics{contentDescription="Previous account group"}){Text("‹")}
            Text("${page+1} / $pages · ${accounts.size} accounts",color=c.text,fontSize=11.sp)
            TextButton(onClick={page=(page+1).coerceAtMost(pages-1)},enabled=page<pages-1,modifier=Modifier.semantics{contentDescription="Next account group"}){Text("›")}
        }
    }
    }
    if(includeOutlook)UpcomingPaymentStrip(state,onCalendar,onFinancePayments,onTransaction,onCalendarMonth,month,onMonth,onForecastMatch)

}

@Composable private fun OrbitAccountNode(a:BAccount,amount:Long,accent:Color,modifier:Modifier,click:()->Unit) {
    Box(modifier.clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF17445C),DarkOcean)))
        .border(3.dp,accent,CircleShape).clickable(onClick=click).semantics{contentDescription="Open ${a.name}"},contentAlignment=Alignment.Center) {
        Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.padding(6.dp)) {
            ArcticIcon(accountIcon(a),Modifier.size(25.dp))
            if(a.bank.isNotBlank())Text(a.bank,color=accent,fontSize=9.sp,lineHeight=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(a.name,color=Color.White,fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(visualMoney(amount),color=Color.White,fontSize=if(visualMoney(amount).length>10)10.sp else 13.sp,lineHeight=16.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(a.type=="credit")Text("owed",color=accent,fontSize=9.sp,lineHeight=11.sp)
        }
    }
}

@Composable internal fun ArcticMetric(label:String,value:Long,color:Color,modifier:Modifier=Modifier) {
    Column(modifier) {
        Text(label,color=LocalBudget.current.muted,fontSize=11.sp,lineHeight=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        Text(visualMoney(value),color=color,fontWeight=FontWeight.Bold,fontSize=if(visualMoney(value).length>12)13.sp else if(visualMoney(value).length>9)16.sp else 20.sp,lineHeight=24.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

@Composable private fun AnimatedFraction(target:Float,animationKey:Any=target):Float {
    val c=LocalBudget.current
    val anim=remember{Animatable(if(c.motion)0f else target)}
    LaunchedEffect(target,c.motion,animationKey){if(c.motion){if(target==1f)anim.snapTo(0f);anim.animateTo(target,tween(650,easing=FastOutSlowInEasing))}else anim.snapTo(target)}
    return anim.value
}

@Composable internal fun Waterfall(income:Long,spending:Long,emptyLabel:String="No posted income or spending this month") {
    val c=LocalBudget.current
    val net=income-spending
    val fraction=AnimatedFraction(1f,income to spending)
    val high=maxOf(0L,income,net).toDouble()
    val low=minOf(0L,income,net).toDouble()
    val range=(high-low).coerceAtLeast(1.0)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ArcticMetric("Income",income,c.mint,Modifier.weight(1f))
        ArcticMetric("Expenses",spending,c.red,Modifier.weight(1f))
    }
    if(income==0L&&spending==0L){
        Text(emptyLabel,fontSize=12.sp,color=c.muted)
        return
    }
    val bars=listOf(Triple(0L,income,c.mint),Triple(income,net,c.red),Triple(0L,net,c.cyan))
    Canvas(Modifier.fillMaxWidth().height(82.dp).semantics{contentDescription="Cash flow. Income ${visualMoney(income)}, spending ${visualMoney(spending)}, net ${visualMoney(net)}"}) {
        fun y(v:Double)=(size.height*(1.0-(v-low)/range)).toFloat()
        drawLine(c.muted.copy(alpha=.4f),Offset(0f,y(0.0)),Offset(size.width,y(0.0)),1.dp.toPx())
        val cell=size.width/3
        val bw=cell*.55f
        bars.forEachIndexed{index,(from,to,color)->
            val start=y(from.toDouble());val end=y(from+(to-from)*fraction.toDouble())
            drawRoundRect(color,Offset(cell*index+(cell-bw)/2,min(start,end)),Size(bw,abs(start-end).coerceAtLeast(2.dp.toPx())),cornerRadius=androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
            if(index<2)drawLine(c.muted.copy(alpha=.6f),Offset(cell*index+(cell+bw)/2,end),Offset(cell*(index+1)+(cell-bw)/2,end),1.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(5f,5f)))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        listOf("Income","Expenses","Net flow").forEach { Text(it,Modifier.weight(1f),color=c.muted,fontSize=11.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center) }
    }
    Text("Net flow · ${visualMoney(net)}",color=if(net>=0)c.mint else c.red,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
}

@Composable internal fun VisualCard(a:BAccount,state:BState,modifier:Modifier=Modifier,onClick:(()->Unit)?=null) {
    val shape=RoundedCornerShape(18.dp)
    val c=LocalBudget.current
    Box(modifier.height(164.dp).clip(shape).background(c.panel)
        .then(if(onClick!=null)Modifier.clickable(onClick=onClick)else Modifier)
        .border(1.dp,c.cyan.copy(alpha=.45f),shape)) {
        ArtImage(if(a.type=="credit")R.drawable.arctic_card_credit else R.drawable.arctic_card_debit,Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xB2071526),Color(0x33071526),Color(0xA6071526)))))
        Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.SpaceBetween) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(a.bank.ifBlank{"JC Budget"},Modifier.weight(1f),fontSize=15.sp,fontWeight=FontWeight.Bold,color=Color.White,maxLines=1)
                ArcticIcon(accountIcon(a),Modifier.size(32.dp))
            }
            Box(Modifier.size(38.dp,26.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFE7C47A))){
                Canvas(Modifier.fillMaxSize()){
                    val gold=Color(0xFF8D6B32)
                    drawLine(gold,Offset(size.width*.33f,0f),Offset(size.width*.33f,size.height),1.dp.toPx())
                    drawLine(gold,Offset(size.width*.66f,0f),Offset(size.width*.66f,size.height),1.dp.toPx())
                    drawLine(gold,Offset(0f,size.height*.5f),Offset(size.width,size.height*.5f),1.dp.toPx())
                }
            }
            Row(verticalAlignment=Alignment.Bottom) {
                Column(Modifier.weight(1f)){
                    Text(a.name,color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(a.last4.isBlank())a.type.replaceFirstChar{it.uppercase()}else"•••• ${a.last4}",color=Color(0xFFB6D5E7),fontSize=12.sp)
                }
                Column(horizontalAlignment=Alignment.End){
                    Text(visualMoney(state.recorded(a)),color=Color.White,fontSize=if(visualMoney(state.recorded(a)).length>11)16.sp else 22.sp,fontWeight=FontWeight.Bold,maxLines=1)
                    Text(if(a.type=="credit")"${a.currency} owed"else a.currency,color=Color(0xFFB6D5E7),fontSize=11.sp)
                }
            }
        }
    }
}

@Composable internal fun AccountVisualSummary(state:BState,a:BAccount) {
    val c=LocalBudget.current
    VisualCard(a,state,Modifier.fillMaxWidth())
    if(a.type=="credit"&&a.limit>0){
        val ratio=(state.recorded(a).toDouble()/a.limit).toFloat().coerceIn(0f,1f)
        val animated=AnimatedFraction(ratio)
        ArcticPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(80.dp),contentAlignment=Alignment.Center){
                    Canvas(Modifier.fillMaxSize()){
                        val stroke=8.dp.toPx()
                        drawCircle(c.muted.copy(alpha=.18f),radius=size.minDimension/2-stroke,style=Stroke(stroke))
                        drawArc(c.cyan,-90f,360f*animated,false,Offset(stroke,stroke),Size(size.width-2*stroke,size.height-2*stroke),style=Stroke(stroke,cap=StrokeCap.Round))
                    }
                    Text("${(ratio*100).roundToInt()}%",color=c.text,fontWeight=FontWeight.Bold,fontSize=17.sp)
                }
                Column(Modifier.weight(1f)){Text("Credit utilization",color=c.text,fontWeight=FontWeight.SemiBold);Text("Limit ${bmoney(a.limit,a.currency)}",color=c.muted,fontSize=12.sp);Text("Available ${bmoney(a.limit-state.recorded(a),a.currency)}",color=c.mint,fontSize=13.sp)}
            }
        }
    }
}

@Composable internal fun ArcticStatement(state:BState,account:BAccount,st:BStatement) {
    val c=LocalBudget.current
    val paid=state.statementPayments(st).sumOf{it.amount}
    val ratio=if(st.balance==0L)1f else (paid.toDouble()/st.balance).toFloat().coerceIn(0f,1f)
    val animated=AnimatedFraction(ratio)
    val due=LocalDate.parse(st.due)
    val status=when{paid>=st.balance->"Paid";paid>=st.minimum->"Minimum met";due<LocalDate.now()->"Past due";else->"Payment due"}
    Box(Modifier.fillMaxWidth().height(202.dp).clip(panelShape).background(c.panel).border(1.dp,c.cyan.copy(alpha=.25f),panelShape)){
        ArtImage(R.drawable.arctic_lighthouse,Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(DarkOcean.copy(alpha=.96f),DarkOcean.copy(alpha=.85f),DarkOcean.copy(alpha=.12f)))))
        Box(Modifier.offset(x=28.dp,y=52.dp).width(2.dp).height(94.dp).background(Ice.copy(alpha=.48f)))
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("Billing cycle",color=Color.White,fontWeight=FontWeight.Bold,fontSize=17.sp,lineHeight=22.sp)
            listOf("Opened" to st.opened,"Closed" to st.closed,"Due" to st.due).forEachIndexed{i,(label,date)->
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Box(Modifier.size(30.dp).clip(CircleShape).background(listOf(ArcticBlue,Seafoam,Ice)[i]),contentAlignment=Alignment.Center){BIcon(12,17.dp,DarkOcean)}
                    Column{Text(label,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=13.sp,lineHeight=16.sp);Text(date,color=Color(0xFFBED8E7),fontSize=12.sp,lineHeight=15.sp)}
                }
            }
            Text(status,color=if(status=="Past due")Expense else Seafoam,fontSize=12.sp,lineHeight=15.sp,fontWeight=FontWeight.SemiBold)
        }
    }
    ArcticPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment=Alignment.CenterVertically){Text("Payment progress",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text("${(ratio*100).roundToInt()}%",color=c.mint,fontWeight=FontWeight.Bold)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            repeat(10){i->
                val fill=(animated*10-i).coerceIn(0f,1f)
                Box(Modifier.weight(1f).height(15.dp).clip(RoundedCornerShape(4.dp)).background(c.muted.copy(alpha=.18f))){
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(c.mint))
                }
            }
        }
        Text("${bmoney(paid,account.currency)} of ${bmoney(st.balance,account.currency)}",fontSize=12.sp,color=c.muted)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ArcticMetric("Previous",st.previous,c.text,Modifier.weight(1f))
            ArcticMetric("Statement",st.balance,c.cyan,Modifier.weight(1f))
            ArcticMetric("Minimum",st.minimum,c.text,Modifier.weight(1f))
        }
    }
}

@Composable internal fun ArcticTransactionHeader() { CompactHeading("Transactions") }

/** Totals use the currently filtered posted expenses/refunds and the report currency only. */
@Composable internal fun WeeklySpending(state:BState,rows:List<BTx>,month:String) {
    val c=LocalBudget.current
    val ym=YearMonth.parse(month)
    val weekCount=(ym.lengthOfMonth()+6)/7
    val amounts=remember(rows,month,state.settings.currency,state.accounts){
        List(weekCount){week->rows.filter{it.status=="posted"&&it.date.startsWith(month)&&state.account(it.account).currency==state.settings.currency&&(LocalDate.parse(it.date).dayOfMonth-1)/7==week}
            .sumOf{when(it.kind){"expense"->it.amount;"refund"->-it.amount;else->0L}}}
    }
    val maximum=maxOf(0L,amounts.maxOrNull()?:0L).toDouble()
    val minimum=minOf(0L,amounts.minOrNull()?:0L).toDouble()
    val range=(maximum-minimum).coerceAtLeast(1.0)
    val fraction=AnimatedFraction(1f,amounts)
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically){Text("Weekly spending",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text(bmoney(amounts.sum(),state.settings.currency),color=c.red,fontSize=12.sp)}
        if(amounts.all{it==0L})Text("No posted spending in this selection",color=c.muted,fontSize=12.sp)
        else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            amounts.forEachIndexed{i,amount->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(visualMoney(amount),color=c.text,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Canvas(Modifier.fillMaxWidth().height(88.dp)){
                        val zero=(size.height*(1.0-(0.0-minimum)/range)).toFloat()
                        val actual=(size.height*(1.0-(amount.toDouble()-minimum)/range)).toFloat()
                        val end=zero+(actual-zero)*fraction
                        val col=if(amount<0)c.mint else listOf(ArcticBlue,Expense,Seafoam,Ice,ArcticBlue)[i%5]
                        drawLine(c.muted.copy(alpha=.35f),Offset(0f,zero),Offset(size.width,zero),1.dp.toPx())
                        if(amount!=0L)drawRoundRect(col,Offset(size.width*.14f,min(zero,end)),Size(size.width*.72f,abs(end-zero).coerceAtLeast(1f)),cornerRadius=androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
                    }
                    Text("${i*7+1}–${min((i+1)*7,ym.lengthOfMonth())}",color=c.muted,fontSize=10.sp)
                }
            }
        }
    }
}

@Composable internal fun SlateOverview(state:BState,month:String,onAccount:(String)->Unit,onAccounts:()->Unit){
    val c=LocalBudget.current
    val accounts=state.accounts.filter{!it.hidden&&it.currency==state.settings.currency}
    val cash=accounts.filter{it.type!="credit"}.sumOf{state.recorded(it)}
    val debt=accounts.filter{it.type=="credit"}.sumOf{state.recorded(it)}
    val monthRows=state.transactions.filter{it.date.startsWith(month)&&it.status=="posted"}
    ArcticPanel(Modifier.fillMaxWidth()){
        Text("Your accounts",color=c.muted,fontSize=12.sp)
        Text(bmoney(cash-debt,state.settings.currency),fontSize=30.sp,fontWeight=FontWeight.Bold,color=c.text)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            ArcticMetric("Cash · ${state.settings.currency}",cash,c.mint,Modifier.weight(1f))
            ArcticMetric("Credit owed · ${state.settings.currency}",debt,c.red,Modifier.weight(1f))
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically){Text("Cards & accounts",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);TextButton(onClick=onAccounts){Text("View all ›")}}
    LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){items(accounts,key={it.id}){a->VisualCard(a,state,Modifier.width(278.dp)){onAccount(a.id)}}}
    val budgets=state.categories.filter{it.currency==state.settings.currency&&state.effectiveLimit(it,month)>0}.take(3)
    if(budgets.isNotEmpty())ArcticPanel(Modifier.fillMaxWidth()){
        Text("Budgets this month",fontWeight=FontWeight.SemiBold)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            budgets.forEach{category->
                val limit=state.effectiveLimit(category,month);val spent=state.categorySpent(category.name,month,category.currency)
                val ratio=(spent.toDouble()/limit).toFloat()
                val animated=AnimatedFraction(ratio.coerceIn(0f,1f))
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                    Box(Modifier.size(78.dp),contentAlignment=Alignment.Center){
                        Canvas(Modifier.fillMaxSize()){
                            val stroke=6.dp.toPx()
                            drawCircle(c.muted.copy(alpha=.20f),radius=size.minDimension/2-stroke,style=Stroke(stroke))
                            drawArc(if(ratio>1)c.red else c.cyan,-90f,360f*animated,false,Offset(stroke,stroke),Size(size.width-2*stroke,size.height-2*stroke),style=Stroke(stroke,cap=StrokeCap.Round))
                        }
                        Text("${(ratio*100).roundToInt()}%",color=c.text,fontWeight=FontWeight.Bold,fontSize=15.sp)
                    }
                    Text(category.name,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun BudgetFloatingAdd(enabled:Boolean,click:()->Unit){
    val c=LocalBudget.current
    Surface(onClick=click,enabled=enabled,modifier=Modifier.semantics{contentDescription="Add"},shape=RoundedCornerShape(22.dp),
        color=if(enabled)c.cyan else c.panel,shadowElevation=if(enabled)7.dp else 0.dp,
        border=BorderStroke(1.dp,c.cyan.copy(alpha=.65f))){
        Row(Modifier.heightIn(min=48.dp).padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
            BIcon(16,18.dp,if(enabled)c.bg else c.muted)
            Text("Add",fontSize=14.sp,fontWeight=FontWeight.Bold,color=if(enabled)c.bg else c.muted)
        }
    }
}

@Composable private fun LakeShimmer(modifier:Modifier){
    val c=LocalBudget.current
    val progress=remember{Animatable(0f)}
    LaunchedEffect(c.motion){
        if(c.motion){progress.snapTo(0f);progress.animateTo(1f,tween(2400,easing=LinearEasing))}
        else progress.snapTo(1f)
    }
    Canvas(modifier){
        val fade=sin(progress.value*PI).toFloat().coerceAtLeast(0f)
        for(i in 0..5){
            val y=size.height*(.20f+i*.105f)
            val x=size.width*(.28f+i*.024f)
            val length=size.width*(.09f+i*.013f)
            drawLine(Ice.copy(alpha=fade*(.10f+i*.012f)),Offset(x,y),Offset(x+length,y),1.dp.toPx(),StrokeCap.Round)
        }
    }
}

@Composable private fun SlateSpendingTrend(state:BState,rows:List<BTx>,month:String) {
    val c=LocalBudget.current
    val ym=YearMonth.parse(month)
    val daily=remember(rows,state.accounts,state.settings.currency,month){
        val result=LongArray(ym.lengthOfMonth())
        rows.filter{it.status=="posted"&&it.date.startsWith(month)&&state.account(it.account).currency==state.settings.currency}.forEach{t->
            result[LocalDate.parse(t.date).dayOfMonth-1]+=when(t.kind){"expense"->t.amount;"refund"->-t.amount;else->0L}
        }
        result.runningFold(0L){sum,n->sum+n}
    }
    val low=minOf(0L,daily.minOrNull()?:0)
    val high=maxOf(0L,daily.maxOrNull()?:0)
    val range=(high-low).coerceAtLeast(1L)
    val progress=AnimatedFraction(1f,daily)
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically){Text("Spending trend",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text(bmoney(daily.last(),state.settings.currency),color=c.cyan,fontWeight=FontWeight.Bold)}
        Canvas(Modifier.fillMaxWidth().height(110.dp).semantics{contentDescription="Cumulative net spending chart"}){
            fun y(value:Long)=size.height*(1f-((value-low).toDouble()/range).toFloat())
            for(i in 0..4)drawLine(c.muted.copy(alpha=.16f),Offset(0f,size.height*i/4),Offset(size.width,size.height*i/4),1.dp.toPx())
            val path=Path()
            val step=size.width/(daily.size-1)
            val zero=y(0L)
            daily.forEachIndexed{i,value->
                val point=Offset(i*step,zero+(y(value)-zero)*progress)
                if(i==0)path.moveTo(point.x,point.y)else path.lineTo(point.x,point.y)
            }
            val area=Path().apply{addPath(path);lineTo(size.width,zero);lineTo(0f,zero);close()}
            drawPath(area,Brush.verticalGradient(listOf(c.cyan.copy(alpha=.53f),c.cyan.copy(alpha=.06f))))
            drawPath(path,c.cyan,style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("1 ${ym.month.name.take(3)}",fontSize=10.sp,color=c.muted);Text("${ym.lengthOfMonth()} ${ym.month.name.take(3)}",fontSize=10.sp,color=c.muted)}
    }
}

@Composable internal fun ArcticHistoryRow(state:BState,account:BAccount,statement:BStatement,edit:()->Unit) {
    val c=LocalBudget.current
    var expanded by remember(statement.id){mutableStateOf(false)}
    val payments=state.statementPayments(statement)
    val paid=payments.sumOf{it.amount}
    val status=when{paid>=statement.balance->"Paid";paid>=statement.minimum->"Minimum met";statement.due<LocalDate.now().toString()->"Past due";else->"Payment due"}
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().clickable{expanded=!expanded}.semantics{contentDescription="Statement ${statement.closed}";stateDescription=if(expanded)"Expanded"else"Collapsed"},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
            ArcticIcon(R.drawable.arctic_icon_receipt,Modifier.size(42.dp))
            Column(Modifier.weight(1f)){
                Text("${statement.opened} – ${statement.closed}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                Text(bmoney(statement.balance,account.currency),fontSize=16.sp,fontWeight=FontWeight.Bold,color=c.text)
            }
            Text(status,fontSize=11.sp,color=if(status=="Past due")c.red else c.mint)
            Text(if(expanded)"⌃"else"›",fontSize=20.sp,color=c.cyan)
        }
        AnimatedVisibility(expanded,enter=if(c.motion)expandVertically()+fadeIn()else EnterTransition.None,exit=if(c.motion)shrinkVertically()+fadeOut()else ExitTransition.None){
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                BDivider()
                BText("Previous balance: ${bmoney(statement.previous,account.currency)}")
                BText("Minimum payment: ${bmoney(statement.minimum,account.currency)}")
                BText("Due: ${statement.due}")
                BText("Paid: ${bmoney(paid,account.currency)} · Remaining: ${bmoney((statement.balance-paid).coerceAtLeast(0),account.currency)}")
                if(payments.isNotEmpty())BText("Recorded payments",muted=true)
                payments.forEach{BText("${it.date} · ${bmoney(it.amount,account.currency)}",muted=true)}
                BAction("Edit statement",icon=13,onClick=edit)
            }
        }
    }
}

@Composable internal fun ArcticChoice(label:String,value:String,options:List<Pair<String,String>>,modifier:Modifier=Modifier,onSelect:(String)->Unit){
    var expanded by remember{mutableStateOf(false)}
    val c=LocalBudget.current
    Box(modifier){
        Row(Modifier.fillMaxWidth().heightIn(min=44.dp).clip(RoundedCornerShape(16.dp)).background(c.panel)
            .border(1.dp,c.cyan.copy(alpha=.23f),RoundedCornerShape(16.dp)).clickable{expanded=true}
            .semantics{contentDescription=label}.padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Text(options.firstOrNull{it.first==value}?.second?:"Choose",Modifier.weight(1f),fontSize=12.sp,lineHeight=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=c.text)
            Text("⌄",color=c.cyan,fontSize=16.sp)
        }
        DropdownMenu(expanded,{expanded=false}){options.forEach{(id,name)->DropdownMenuItem(text={Text(name)},onClick={expanded=false;onSelect(id)})}}
    }
}

@Composable internal fun ArcticMonthControl(month:String,modifier:Modifier=Modifier,change:(String)->Unit){
    val c=LocalBudget.current
    val ym=YearMonth.parse(month)
    Row(modifier.heightIn(min=48.dp).clip(RoundedCornerShape(16.dp)).background(c.panel).border(1.dp,c.cyan.copy(alpha=.23f),RoundedCornerShape(16.dp)),verticalAlignment=Alignment.CenterVertically){
        IconButton(onClick={change(ym.minusMonths(1).toString())},modifier=Modifier.size(48.dp).semantics{contentDescription="Previous month"}){Text("‹",fontSize=21.sp,color=c.cyan)}
        Text(ym.format(DateTimeFormatter.ofPattern("MMM yyyy")),Modifier.weight(1f),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=c.text)
        IconButton(onClick={change(ym.plusMonths(1).toString())},modifier=Modifier.size(48.dp).semantics{contentDescription="Next month"}){Text("›",fontSize=21.sp,color=c.cyan)}
    }
}

private val cardIconNames=mapOf(
    "auto" to "Automatic","ice" to "Ice cyan","graphite" to "Graphite","platinum" to "Platinum",
    "gold" to "Gold","emerald" to "Emerald","purple" to "Amethyst","copper" to "Copper",
    "frost" to "Frost glass","constellation" to "Constellation","coral" to "Coral","wallet" to "Wallet","savings" to "Savings"
)

@Composable internal fun CardIconPicker(selectedStyle:String,type:String,initiallyExpanded:Boolean,onSelect:(String)->Unit){
    val c=LocalBudget.current
    var expanded by remember{mutableStateOf(initiallyExpanded)}
    if(!initiallyExpanded){
        ArcticPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                ArcticIcon(cardIconResource(selectedStyle,type),Modifier.size(48.dp))
                Column(Modifier.weight(1f)){
                    Text("Card icon",fontWeight=FontWeight.SemiBold,color=c.text)
                    Text(cardIconNames[selectedStyle]?:"Automatic",fontSize=12.sp,color=c.muted)
                }
                TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide"else"Choose",color=c.cyan)}
            }
        }
    }else{
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            ArcticIcon(cardIconResource(selectedStyle,type),Modifier.size(72.dp))
            Column(Modifier.weight(1f)){
                Text(cardIconNames[selectedStyle]?:"Automatic",fontSize=20.sp,fontWeight=FontWeight.Bold,color=c.text)
                Text("Choose any icon for this account.",fontSize=12.sp,color=c.muted)
            }
        }
    }
    AnimatedVisibility(expanded,enter=if(c.motion)expandVertically()+fadeIn()else EnterTransition.None,exit=if(c.motion)shrinkVertically()+fadeOut()else ExitTransition.None){
        IllustratedIconGrid(budgetCardIconStyles,cardIconNames,selectedStyle,"Card icon",{cardIconResource(it,type)},onSelect)
    }
}

@Composable private fun IllustratedIconGrid(
    styles:List<String>,names:Map<String,String>,selectedStyle:String,label:String,resource:(String)->Int,onSelect:(String)->Unit
){
    val c=LocalBudget.current
    Column(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()){
        styles.chunked(3).forEach{row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                row.forEach{style->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if(selectedStyle==style)c.cyan.copy(alpha=.13f)else c.panel)
                        .border(if(selectedStyle==style)2.dp else 1.dp,if(selectedStyle==style)c.cyan else c.muted.copy(alpha=.20f),RoundedCornerShape(14.dp))
                        .clickable{onSelect(style)}
                        .semantics{contentDescription="$label: ${names.getValue(style)}";selected=selectedStyle==style}
                        .padding(horizontal=5.dp,vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        ArcticIcon(resource(style),Modifier.size(53.dp))
                        Text(names.getValue(style),fontSize=11.sp,lineHeight=14.sp,color=if(selectedStyle==style)c.cyan else c.text,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
                repeat(3-row.size){Spacer(Modifier.weight(1f))}
            }
        }
    }
}

private val categoryIconNames=mapOf(
    "auto" to "Automatic","grocery" to "Groceries","coffee" to "Coffee","fuel" to "Transport",
    "shopping" to "Shopping","home" to "Housing","health" to "Health","games" to "Gaming",
    "receipt" to "Receipt","income" to "Income","bank" to "Banking",
    "subscriptions" to "Subscriptions","utilities" to "Utilities","phone" to "Phone & internet",
    "insurance" to "Insurance","education" to "Education","travel" to "Travel","gifts" to "Gifts",
    "clothing" to "Clothing","pets" to "Pets","personal" to "Personal care","pharmacy" to "Pharmacy",
    "car" to "Car maintenance","tax" to "Taxes","restaurant" to "Restaurants","entertainment" to "Entertainment","financing" to "Financing"
)

internal fun categoryIconResource(style:String,name:String):Int{
    val text=name.lowercase(Locale.ROOT)
    val chosen=if(style!="auto")style else when{
        listOf("subscription","streaming","membership","netflix").any{text.contains(it)}->"subscriptions"
        listOf("electric","utility","utilities","water bill").any{text.contains(it)}->"utilities"
        listOf("phone","internet","mobile").any{text.contains(it)}->"phone"
        text.contains("insurance")->"insurance"
        text.contains("education")||text.contains("school")->"education"
        text.contains("travel")||text.contains("flight")->"travel"
        text.contains("gift")->"gifts"
        text.contains("cloth")||text.contains("fashion")->"clothing"
        text.contains("pet")->"pets"
        text.contains("personal")||text.contains("beauty")->"personal"
        text.contains("pharmacy")||text.contains("medicine")->"pharmacy"
        text.contains("maintenance")||text.contains("repair")->"car"
        text.contains("tax")->"tax"
        text.contains("restaurant")||text.contains("dining")->"restaurant"
        text.contains("coffee")->"coffee"
        text.contains("food")||text.contains("grocer")->"grocery"
        text.contains("transport")||text.contains("fuel")->"fuel"
        text.contains("shopping")->"shopping"
        text.contains("housing")||text.contains("home")||text.contains("rent")->"home"
        text.contains("health")||text.contains("fitness")->"health"
        text.contains("game")->"games"
        text.contains("entertain")||text.contains("movie")->"entertainment"
        listOf("financ","debt","interest","fee","loan").any{text.contains(it)}->"financing"
        text.contains("income")||text.contains("salary")->"income"
        else->"receipt"
    }
    return when(chosen){
        "grocery"->R.drawable.arctic_icon_grocery
        "coffee"->R.drawable.arctic_icon_coffee
        "fuel"->R.drawable.arctic_icon_fuel
        "shopping"->R.drawable.arctic_icon_shopping
        "home"->R.drawable.arctic_icon_home
        "health"->R.drawable.arctic_icon_health
        "games"->R.drawable.arctic_icon_games
        "income"->R.drawable.arctic_icon_investment
        "bank"->R.drawable.arctic_icon_bank
        "subscriptions"->R.drawable.category_icon_subscriptions
        "utilities"->R.drawable.category_icon_utilities
        "phone"->R.drawable.category_icon_phone
        "insurance"->R.drawable.category_icon_insurance
        "education"->R.drawable.category_icon_education
        "travel"->R.drawable.category_icon_travel
        "gifts"->R.drawable.category_icon_gifts
        "clothing"->R.drawable.category_icon_clothing
        "pets"->R.drawable.category_icon_pets
        "personal"->R.drawable.category_icon_personal
        "pharmacy"->R.drawable.category_icon_pharmacy
        "car"->R.drawable.category_icon_car
        "tax"->R.drawable.category_icon_tax
        "restaurant"->R.drawable.category_icon_restaurant
        "entertainment"->R.drawable.category_icon_entertainment
        "financing"->R.drawable.category_icon_financing
        else->R.drawable.arctic_icon_receipt
    }
}

@Composable internal fun CategoryIconPicker(selectedStyle:String,name:String,onSelect:(String)->Unit){
    val c=LocalBudget.current
    var expanded by remember{mutableStateOf(false)}
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            ArcticIcon(categoryIconResource(selectedStyle,name),Modifier.size(48.dp))
            Column(Modifier.weight(1f)){
                Text("Category icon",fontWeight=FontWeight.SemiBold)
                Text(categoryIconNames[selectedStyle]?:"Automatic",fontSize=12.sp,color=c.muted)
            }
            TextButton(onClick={expanded=!expanded},modifier=Modifier.semantics{contentDescription="Choose category icon"}){Text(if(expanded)"Hide"else"Choose")}
        }
        AnimatedVisibility(expanded,enter=if(c.motion)expandVertically()+fadeIn()else EnterTransition.None,exit=if(c.motion)shrinkVertically()+fadeOut()else ExitTransition.None){
            IllustratedIconGrid(budgetCategoryIconStyles,categoryIconNames,selectedStyle,"Category icon",{categoryIconResource(it,name)},onSelect)
        }
    }
}

@Composable internal fun IllustratedCategoryChoice(label:String,value:String,categories:List<BCategory>,onSelect:(String)->Unit){
    val c=LocalBudget.current
    var expanded by remember{mutableStateOf(false)}
    val names=(categories.map{it.name}+"Other"+value).distinct()
    fun resource(name:String)=categoryIconResource(categories.firstOrNull{it.name==name}?.iconStyle?:"auto",name)
    Column{
        Text(label,color=c.muted,fontSize=12.sp)
        Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clip(RoundedCornerShape(15.dp)).background(c.panel)
            .border(1.dp,c.cyan.copy(alpha=.2f),RoundedCornerShape(15.dp)).clickable{expanded=true}
            .semantics{contentDescription=label}.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
            ArcticIcon(resource(value),Modifier.size(34.dp));Text(value,Modifier.weight(1f),fontSize=14.sp,color=c.text);Text("⌄",color=c.cyan)
        }
        DropdownMenu(expanded,{expanded=false}){
            names.forEach{name->DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                ArcticIcon(resource(name),Modifier.size(32.dp));Text(name)
            }},onClick={expanded=false;onSelect(name)})}
        }
    }
}
