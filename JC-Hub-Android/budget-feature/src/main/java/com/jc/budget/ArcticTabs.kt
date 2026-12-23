package com.jc.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import kotlin.math.abs

private val Night = Color(0xFF071526)
private val Aqua = Color(0xFF66E3C4)
private val Coral = Color(0xFFFF9C86)
private val round = RoundedCornerShape(18.dp)

@Composable internal fun ArcticBanner(title:String, subtitle:String, art:Int, modifier:Modifier=Modifier){
    Box(modifier.fillMaxWidth().height(87.dp).clip(round).background(Night)){
        Image(painterResource(art),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,alignment=Alignment.CenterEnd)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Night,Night.copy(alpha=.88f),Night.copy(alpha=.16f)))))
        Column(Modifier.align(Alignment.CenterStart).padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(title,color=Color.White,fontSize=23.sp,lineHeight=28.sp,fontWeight=FontWeight.Bold)
            Text(subtitle,color=Color(0xFFC0DFED),fontSize=11.sp,lineHeight=15.sp,maxLines=2)
        }
    }
}

@Composable internal fun ArcticSection(title:String,subtitle:String?=null){
    val c=LocalBudget.current
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.size(4.dp,22.dp).clip(RoundedCornerShape(4.dp)).background(c.cyan))
        Column(Modifier.weight(1f)){
            Text(title,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold,color=c.text)
            subtitle?.let{Text(it,fontSize=11.sp,lineHeight=15.sp,color=c.muted)}
        }
    }
}

@Composable internal fun OrbitGauge(fraction:Float?,color:Color,modifier:Modifier=Modifier,centerContent:@Composable ()->Unit){
    val c=LocalBudget.current
    val value by animateFloatAsState((fraction?:0f).coerceIn(0f,1f),animationSpec=if(c.motion)tween(650)else snap(),label="Orbit gauge")
    Box(modifier.aspectRatio(1f),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            val stroke=6.dp.toPx()
            val radius=(size.minDimension-stroke*2)/2
            drawCircle(c.muted.copy(alpha=.17f),radius=radius,style=Stroke(stroke))
            drawCircle(color.copy(alpha=.12f),radius=radius-stroke*1.6f,style=Stroke(1.dp.toPx()))
            if(value>0f)drawArc(Brush.sweepGradient(listOf(color.copy(alpha=.55f),color,Color.White.copy(alpha=.85f),color)), -90f,360f*value,false,
                Offset(center.x-radius,center.y-radius),Size(radius*2,radius*2),style=Stroke(stroke,cap=StrokeCap.Round))
        }
        centerContent()
    }
}

@Composable internal fun ArcticAccountsSummary(state:BState,accounts:List<BAccount>){
    val c=LocalBudget.current
    accounts.map{it.currency}.distinct().forEach{currency->
        val rows=accounts.filter{it.currency==currency}
        val cash=rows.filter{it.type!="credit"}.sumOf{state.recorded(it)}
        val owed=rows.filter{it.type=="credit"}.sumOf{state.recorded(it)}
        val scale=abs(cash.toDouble())+abs(owed.toDouble())
        ArcticPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                OrbitGauge(if(scale>0)(abs(cash.toDouble())/scale).toFloat()else null,Aqua,Modifier.width(82.dp)){
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        Text(rows.size.toString(),fontWeight=FontWeight.Bold,fontSize=23.sp,lineHeight=26.sp,color=c.text)
                        Text("accounts",fontSize=10.sp,lineHeight=13.sp,color=c.muted)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                    Text("Net balance · $currency",fontSize=11.sp,lineHeight=15.sp,color=c.muted)
                    Text(visualMoney(cash-owed),fontSize=24.sp,lineHeight=29.sp,fontWeight=FontWeight.Bold,color=if(cash-owed<0)c.red else c.text,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text("Ring shows cash share of cash + credit owed",fontSize=10.sp,lineHeight=14.sp,color=c.muted)
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                ArcticMetric("Available",cash,c.mint,Modifier.weight(1f))
                ArcticMetric("Credit owed",owed,c.red,Modifier.weight(1f))
            }
        }
    }
}

@Composable internal fun ArcticBudgetSummary(state:BState,month:String,onMonth:(String)->Unit){
    val c=LocalBudget.current
    val currency=state.settings.currency
    val room=state.monthRoom(month,currency)
    val limit=state.limits["$currency|$month"]?:0L
    val raw=if(limit>0)room.spending.toDouble()/limit else 0.0
    ArcticBanner("Budgets","Your spending plan",R.drawable.arctic_fox)
    ArcticMonthControl(month,Modifier.fillMaxWidth(),onMonth)
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)){
            OrbitGauge(if(limit>0)raw.toFloat()else null,if(raw>1)Coral else Aqua,Modifier.width(100.dp)){
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(limit>0)"${(raw.coerceAtLeast(0.0)*100).toLong()}%" else "—",fontSize=22.sp,lineHeight=27.sp,fontWeight=FontWeight.Bold,color=c.text,maxLines=1)
                    Text(if(limit>0)"used" else "No limit",fontSize=10.sp,lineHeight=13.sp,color=c.muted)
                }
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Spending this month",color=c.muted,fontSize=12.sp,lineHeight=16.sp)
                Text(bmoney(room.spending,currency),fontWeight=FontWeight.Bold,fontSize=22.sp,lineHeight=27.sp,color=c.text,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(limit>0)"${bmoney(abs(limit-room.spending),currency)} ${if(room.spending>limit)"over budget"else"remaining"}"else "Set a monthly limit to track progress.",fontSize=12.sp,lineHeight=17.sp,color=if(room.spending>limit&&limit>0)c.red else c.muted)
            }
        }
        HorizontalDivider(color=c.muted.copy(alpha=.16f))
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            ArcticMetric("Income",room.income,c.mint,Modifier.weight(1f))
            ArcticMetric("Net cash flow",room.income-room.spending,if(room.income>=room.spending)c.mint else c.red,Modifier.weight(1f))
        }
        if(state.financing.any{p->p.currency==currency&&p.payments.any{it.tx.isBlank()&&it.date.startsWith(month)}})Text("Includes tracker-only financing payments; categories use posted ledger entries.",color=c.muted,fontSize=11.sp,lineHeight=16.sp)
    }
}

@Composable internal fun ArcticCategoryCard(category:BCategory,spent:Long,limit:Long,click:()->Unit){
    val c=LocalBudget.current
    val rate=if(limit>0)spent.toFloat()/limit else 0f
    val color=if(limit>0&&spent>limit)c.red else c.mint
    ArcticPanel(Modifier.fillMaxWidth().clickable(onClick=click)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            OrbitGauge(if(limit>0)rate else null,color,Modifier.width(56.dp)){ArcticCategoryIcon(category,Modifier.size(41.dp))}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(category.name,color=c.text,fontWeight=FontWeight.SemiBold,fontSize=15.sp,lineHeight=19.sp)
                Text(bmoney(spent,category.currency),color=c.text,fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.Bold)
                Text(if(limit>0)"${bmoney(abs(limit-spent),category.currency)} ${if(spent>limit)"over"else"left"} of ${bmoney(limit,category.currency)}"else "No category limit set",fontSize=11.sp,lineHeight=15.sp,color=c.muted)
            }
            Text("›",color=c.cyan,fontSize=23.sp)
        }
        if(limit>0){
            val fraction by animateFloatAsState(rate.coerceIn(0f,1f),animationSpec=if(c.motion)tween(600)else snap(),label="Category progress")
            LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),color=color,trackColor=c.muted.copy(alpha=.15f))
        }
    }
}

internal data class ArcticTool(val title:String,val destination:String,val art:Int,val subtitle:String)
internal val arcticToolGroups=listOf(
    "Plan & track" to listOf(
        ArcticTool("Payment calendar","calendar",R.drawable.arctic_icon_receipt,"All upcoming obligations in one agenda"),
        ArcticTool("Financing tracker","financing",R.drawable.category_icon_financing,"Provider accounts and multiple plans"),
        ArcticTool("Subscription manager","subscriptions",R.drawable.category_icon_subscriptions,"Regular charges and annual fees"),
        ArcticTool("Monthly leeway","monthlyplan",R.drawable.arctic_icon_investment,"Cash after planned payments"),
        ArcticTool("Bills and reminders","bills",R.drawable.arctic_icon_receipt,"Upcoming payments"),
        ArcticTool("Reports","reports",R.drawable.card_icon_savings,"Monthly spending analysis")),
    "Import & backup" to listOf(
        ArcticTool("Scanner profiles","profiles",R.drawable.arctic_icon_bank,"Bank screenshot recognition"),
        ArcticTool("Import transaction CSV","csv",R.drawable.arctic_icon_receipt,"Import ledger records"),
        ArcticTool("Export and encrypted backup","export",R.drawable.category_icon_insurance,"Save your ledger securely"),
        ArcticTool("Restore backup","restore",R.drawable.card_icon_frost,"Recover saved data"),
        ArcticTool("Recent imports / undo","imports",R.drawable.category_icon_subscriptions,"Review import history")),
    "Make it yours" to listOf(
        ArcticTool("Appearance and privacy","settings",R.drawable.card_icon_constellation,"Layouts, animations and security"),
        ArcticTool("JC Hub widgets","widgets",R.drawable.arctic_icon_wallet,"Customize Hub shortcuts"))
)

@Composable internal fun ArcticToolRow(tool:ArcticTool,open:(String)->Unit){
    val c=LocalBudget.current
    Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clip(RoundedCornerShape(15.dp))
        .background(Brush.horizontalGradient(listOf(c.panel,c.top.copy(alpha=.45f)))).border(1.dp,c.cyan.copy(alpha=.13f),RoundedCornerShape(15.dp))
        .clickable{open(tool.destination)}.semantics{contentDescription=tool.title}.padding(10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
        ArcticIcon(tool.art,Modifier.size(40.dp))
        Column(Modifier.weight(1f)){
            Text(tool.title,color=c.text,fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=19.sp)
            Text(tool.subtitle,color=c.muted,fontSize=11.sp,lineHeight=15.sp)
        }
        Text("›",color=c.cyan,fontSize=22.sp)
    }
}

@Composable internal fun ArcticEmptyTransactions(filtered:Boolean){
    val c=LocalBudget.current
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)){
            ArcticIcon(R.drawable.arctic_icon_receipt,Modifier.size(55.dp))
            Column(Modifier.weight(1f)){
                Text(if(filtered)"No matching transactions"else"No transactions yet",fontWeight=FontWeight.Bold,color=c.text,fontSize=15.sp,lineHeight=20.sp)
                Text(if(filtered)"Adjust filters or choose another month."else"Use the floating Add menu to record or import your first transaction.",color=c.muted,fontSize=12.sp,lineHeight=17.sp)
            }
        }
    }
}

@Composable internal fun ArcticSettingsHeading(title:String,subtitle:String,art:Int){
    if(LocalBudget.current.orbit)ArcticBanner(title,subtitle,art)else ArcticSection(title,subtitle)
}

@Composable internal fun ArcticOverviewInsights(state:BState,month:String,onBudgets:()->Unit,onAccount:(String)->Unit){
    val c=LocalBudget.current
    val currency=state.settings.currency
    val categories=state.categories.filter{it.currency==currency}.map{it to state.categorySpent(it.name,month,currency)}.filter{it.second>0}.sortedByDescending{it.second}
    val spending=state.monthRoom(month,currency).spending
    val limit=state.limits["$currency|$month"]?:0L
    ArcticPanel(Modifier.fillMaxWidth().clickable(onClick=onBudgets).semantics{contentDescription="Open budget pulse"}){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            OrbitGauge(if(limit>0)spending.toFloat()/limit else null,if(limit>0&&spending>limit)Coral else Aqua,Modifier.width(74.dp)){
                ArcticIcon(R.drawable.card_icon_savings,Modifier.size(44.dp))
            }
            Column(Modifier.weight(1f)){
                Text("Budget pulse",fontSize=16.sp,lineHeight=21.sp,fontWeight=FontWeight.Bold,color=c.text)
                Text(if(limit>0)"${bmoney(spending,currency)} of ${bmoney(limit,currency)}"else "Monthly limit not set",fontSize=12.sp,lineHeight=17.sp,color=c.muted)
                Text(if(limit>0)"${bmoney(abs(limit-spending),currency)} ${if(spending>limit)"over"else"left"}"else "Set a limit in Budgets ›",fontSize=12.sp,lineHeight=17.sp,color=c.cyan)
            }
            Text("›",color=c.cyan,fontSize=22.sp)
        }
        if(categories.isNotEmpty()){
            HorizontalDivider(color=c.muted.copy(alpha=.16f))
            Text("Top spending categories",fontWeight=FontWeight.SemiBold,fontSize=12.sp,lineHeight=16.sp,color=c.text)
            val max=categories.first().second.toFloat()
            categories.take(3).forEach{(category,amount)->
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ArcticCategoryIcon(category,Modifier.size(28.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(category.name,color=c.text,fontSize=11.sp,lineHeight=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        LinearProgressIndicator(progress={(amount/max).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),color=c.cyan,trackColor=c.muted.copy(alpha=.15f))
                    }
                    Text(visualMoney(amount),fontSize=12.sp,color=c.text)
                }
            }
        }
    }
    // Latest statement per card; payment attribution uses the existing ledger rules.
    val due=state.accounts.filter{!it.hidden&&it.type=="credit"&&it.currency==currency}.mapNotNull{account->
        state.statements.filter{it.account==account.id}.maxByOrNull{it.closed}?.let{st->
            val remaining=(st.balance-state.statementPayments(st).sumOf{it.amount}).coerceAtLeast(0L)
            Triple(account,st,remaining).takeIf{remaining>0}
        }
    }.sortedBy{it.second.due}.firstOrNull()
    due?.let{(account,statement,remaining)->
        ArcticPanel(Modifier.fillMaxWidth().clickable{onAccount(account.id)}.semantics{contentDescription="Open upcoming statement"}){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                ArcticIcon(accountIcon(account),Modifier.size(46.dp))
                Column(Modifier.weight(1f)){
                    Text("Next statement payment",color=c.muted,fontSize=11.sp,lineHeight=15.sp)
                    Text("${account.bank} · ${account.name}",color=c.text,fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=19.sp)
                    Text("Due ${statement.due}",color=c.cyan,fontSize=12.sp,lineHeight=16.sp)
                }
                Column(horizontalAlignment=Alignment.End){
                    Text(bmoney(remaining,currency),color=c.red,fontWeight=FontWeight.Bold,fontSize=14.sp,maxLines=1)
                    Text("unpaid statement",color=c.muted,fontSize=10.sp,lineHeight=14.sp)
                }
            }
        }
    }
}

@Composable internal fun ArcticReports(state:BState,month:String,onMonth:(String)->Unit){
    val c=LocalBudget.current
    val currency=state.settings.currency
    ArcticBanner("Reports","A clearer view of your monthly activity",R.drawable.arctic_cafe)
    ArcticMonthControl(month,Modifier.fillMaxWidth(),onMonth)
    ArcticPanel(Modifier.fillMaxWidth()){
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            ArcticMetric("Income",state.income(month,currency),c.mint,Modifier.weight(1f))
            ArcticMetric("Spending",state.spending(month,currency),c.red,Modifier.weight(1f))
        }
        Text("Posted ledger entries · transfers and credit payments excluded",color=c.muted,fontSize=11.sp,lineHeight=16.sp)
    }
    WeeklySpending(state,state.transactions,month)
    ArcticSection("Category breakdown")
    val categories=state.categories.filter{it.currency==currency}.map{it to state.categorySpent(it.name,month,currency)}.sortedByDescending{it.second}
    val maximum=categories.maxOfOrNull{abs(it.second)}?.coerceAtLeast(1L)?:1L
    ArcticPanel(Modifier.fillMaxWidth()){
        categories.forEach{(category,amount)->
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                ArcticCategoryIcon(category,Modifier.size(36.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Row(Modifier.fillMaxWidth()){
                        Text(category.name,Modifier.weight(1f),color=c.text,fontSize=12.sp)
                        Text(bmoney(amount,currency),color=if(amount<0)c.mint else c.text,fontSize=12.sp)
                    }
                    LinearProgressIndicator(progress={(abs(amount).toFloat()/maximum).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),color=if(amount<0)c.mint else c.cyan,trackColor=c.muted.copy(alpha=.15f))
                }
            }
        }
        if(categories.isEmpty())Text("No categories in $currency",color=c.muted,fontSize=12.sp)
    }
}
