package com.jc.budget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.*
import com.jc.hub.data.BSettings
import com.jc.hub.ui.ProSymbol
import com.jc.hub.ui.ProfessionalIcon
import androidx.compose.ui.res.painterResource

internal data class BudgetColors(val bg:Color,val panel:Color,val top:Color,val text:Color,val muted:Color,val cyan:Color,val red:Color=Color(0xFFFF8D99),val mint:Color=Color(0xFF58E2BC),val raised:Boolean=true,val orbit:Boolean=false,val motion:Boolean=true)
internal fun budgetColors(s:BSettings):BudgetColors{
 val accent=when(s.accent){"blue"->Color(0xFF419DFF);"mint"->Color(0xFF45DDB5);"violet"->Color(0xFFB69AFF);"amber"->Color(0xFFFFC45E);else->Color(0xFF36D7F5)}
 if(s.layout=="orbit"){
  val icy=if(s.accent=="cyan")Color(0xFF5BE8F9)else accent
  return BudgetColors(Color(0xFF071526),Color(0xFF102A40),Color(0xFF16374E),Color(0xFFF0F8FF),Color(0xFFA9C7D8),icy,Color(0xFFFF9C86),Color(0xFF66E3C4),s.raised,true,s.motion)
 }
 return if(s.palette=="light")BudgetColors(Color(0xFFFAFAF8),Color.White,Color(0xFFF0F0EE),Color(0xFF202326),Color(0xFF626970),when(s.accent){"blue"->Color(0xFF1666AF);"mint"->Color(0xFF087C65);"violet"->Color(0xFF6C4DB0);"amber"->Color(0xFF8A5A05);else->Color(0xFF007F9D)},Color(0xFFB62E49),Color(0xFF087C65),s.raised,motion=s.motion)
 else BudgetColors(if(s.palette=="charcoal")Color(0xFF141719)else Color(0xFF202326),if(s.palette=="charcoal")Color(0xFF1C2023)else Color(0xFF262A2E),if(s.palette=="charcoal")Color(0xFF24292D)else Color(0xFF30363B),Color(0xFFF3F7FF),Color(0xFFAEB4BA),accent,raised=s.raised,motion=s.motion)
}
internal val LocalBudget=staticCompositionLocalOf{budgetColors(BSettings())}
@Composable internal fun BudgetTheme(settings:BSettings,content: @Composable () -> Unit){val c=budgetColors(settings);CompositionLocalProvider(LocalBudget provides c){MaterialTheme(colorScheme=if(settings.palette=="light"&&settings.layout=="slate")lightColorScheme(primary=c.cyan,onPrimary=Color.White,secondary=c.cyan,surface=c.panel,background=c.bg,onSurface=c.text,onSurfaceVariant=c.muted,secondaryContainer=c.cyan.copy(alpha=.15f),onSecondaryContainer=c.cyan)else darkColorScheme(primary=c.cyan,onPrimary=c.bg,secondary=c.cyan,surface=c.panel,surfaceContainer=c.panel,surfaceContainerHigh=c.top,surfaceContainerHighest=c.top,background=c.bg,onSurface=c.text,onSurfaceVariant=c.muted,secondaryContainer=c.cyan.copy(alpha=.15f),onSecondaryContainer=c.cyan)){CompositionLocalProvider(LocalContentColor provides c.text,content=content)}}}
@Composable internal fun BLogo(){Image(painterResource(com.jc.hub.ui.R.drawable.jc_brand_flat),"JC logo",Modifier.size(48.dp,28.dp),contentScale=ContentScale.Fit,colorFilter=ColorFilter.tint(LocalBudget.current.text))}
internal fun budgetSymbol(index:Int):ProSymbol=when(index){
 0->ProSymbol.WALLET;1->ProSymbol.CARD;2->ProSymbol.COINS;3->ProSymbol.SCAN;4->ProSymbol.DOWN;5->ProSymbol.GRID;6->ProSymbol.UP;7->ProSymbol.HOME;8->ProSymbol.LIST;9->ProSymbol.CHART;10->ProSymbol.TRANSFER;11->ProSymbol.DOWNLOAD;12->ProSymbol.CALENDAR;13->ProSymbol.SETTINGS;14->ProSymbol.CLOSE;15->ProSymbol.HOME;16->ProSymbol.PLUS;else->ProSymbol.MORE
}
@Composable internal fun BIcon(index:Int,size:Dp=24.dp,tint:Color=LocalBudget.current.muted){ProfessionalIcon(budgetSymbol(index),size,tint)}
@Composable internal fun BCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){Column(modifier.padding(vertical=4.dp),verticalArrangement=Arrangement.spacedBy(4.dp),content=content)}
@Composable internal fun BDivider(){HorizontalDivider(color=LocalBudget.current.muted.copy(alpha=.16f),thickness=1.dp)}
@Composable internal fun BMenuRow(label:String,icon:Int,onClick:()->Unit){Column{Row(Modifier.fillMaxWidth().heightIn(min=58.dp).clickable(onClick=onClick).semantics{contentDescription=label}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){BIcon(icon,25.dp);Text(label,Modifier.weight(1f),color=LocalBudget.current.text,fontSize=15.sp);Text("›",color=LocalBudget.current.muted,fontSize=22.sp)};BDivider()}}
@Composable internal fun BText(text:String,large:Boolean=false,muted:Boolean=false){val c=LocalBudget.current;Text(text,color=if(muted)c.muted else c.text,fontSize=if(large)20.sp else 14.sp,fontWeight=if(large)FontWeight.Bold else FontWeight.Normal)}
@Composable internal fun BAction(label:String,modifier:Modifier=Modifier,icon:Int?=null,enabled:Boolean=true,primary:Boolean=false,onClick:()->Unit){val c=LocalBudget.current;Surface(onClick=onClick,enabled=enabled,modifier=modifier.heightIn(min=48.dp).semantics{contentDescription=label},shape=RoundedCornerShape(16.dp),color=if(primary)c.cyan.copy(alpha=.18f)else if(c.orbit)c.top.copy(alpha=.45f)else Color.Transparent,shadowElevation=if(primary&&enabled&&c.raised)2.dp else 0.dp){Row(Modifier.padding(horizontal=12.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){icon?.let{BIcon(it,22.dp)};Text(label,color=if(enabled)c.cyan else c.muted,fontWeight=FontWeight.SemiBold,fontSize=14.sp)}}}
@Composable internal fun BField(label:String,value:String,onChange:(String)->Unit,number:Boolean=false,password:Boolean=false,money:Boolean=number){
 val c=LocalBudget.current
 val focusManager=LocalFocusManager.current
 var wasFocused by remember{mutableStateOf(false)}
 val latestValue by rememberUpdatedState(value)
 val latestChange by rememberUpdatedState(onChange)
 val invalidMoney=money&&value.isNotBlank()&&normalizedMoneyInput(value)==null
 TextField(value,onValueChange={onChange(it.take(if(label=="Notes")20000 else 500))},
  label={Text(label)},singleLine=label!="Notes",maxLines=if(label=="Notes")4 else 1,isError=invalidMoney,
  supportingText=if(invalidMoney)({Text("Use a decimal point and up to two decimal places")})else null,
  shape=RoundedCornerShape(12.dp),
  modifier=Modifier.fillMaxWidth().onFocusChanged{
   if(wasFocused&&!it.isFocused&&money)normalizedMoneyInput(latestValue)?.let{formatted->if(formatted!=latestValue)latestChange(formatted)}
   wasFocused=it.isFocused
  }.semantics{contentDescription=label},
  keyboardOptions=KeyboardOptions(keyboardType=if(password)KeyboardType.Password else if(money)KeyboardType.Decimal else if(number)KeyboardType.Number else KeyboardType.Text,imeAction=if(label=="Notes")ImeAction.Default else ImeAction.Done),
  keyboardActions=KeyboardActions(onDone={focusManager.clearFocus()}),
  visualTransformation=if(password)PasswordVisualTransformation()else VisualTransformation.None,
  colors=TextFieldDefaults.colors(focusedContainerColor=if(c.orbit)c.top else Color.Transparent,unfocusedContainerColor=if(c.orbit)c.bg.copy(alpha=.55f)else Color.Transparent,disabledContainerColor=Color.Transparent))
}
@Composable internal fun BChoice(label:String,value:String,options:List<Pair<String,String>>,onChoose:(String)->Unit){var open by remember{mutableStateOf(false)};Column{Text(label,color=LocalBudget.current.muted,fontSize=12.sp);Box{TextButton(onClick={open=true},modifier=Modifier.fillMaxWidth().then(if(LocalBudget.current.orbit)Modifier.clip(RoundedCornerShape(12.dp)).background(LocalBudget.current.bg.copy(alpha=.45f)).border(1.dp,LocalBudget.current.cyan.copy(alpha=.18f),RoundedCornerShape(12.dp))else Modifier).semantics{contentDescription=label}){Text(options.firstOrNull{it.first==value}?.second?:"Choose",Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis);Text("⌄")};DropdownMenu(open,{open=false}){options.forEach{(id,name)->DropdownMenuItem(text={Text(name)},onClick={open=false;onChoose(id)})}}}}}
@Composable internal fun BToggle(label:String,checked:Boolean,onChange:(Boolean)->Unit,enabled:Boolean=true){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),color=LocalBudget.current.text,fontSize=14.sp);Switch(checked,onChange,enabled=enabled,modifier=Modifier.semantics{contentDescription=label})}}
@Composable internal fun BCheck(label:String,checked:Boolean,onChange:(Boolean)->Unit,enabled:Boolean=true){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(checked,onChange,enabled=enabled,modifier=Modifier.semantics{contentDescription=label});Text(label,Modifier.weight(1f),color=LocalBudget.current.text,fontSize=14.sp)}}
@Composable internal fun BSheet(title:String,busy:Boolean=false,error:String?=null,close:()->Unit,scrollState:ScrollState=rememberScrollState(),footer:(@Composable ()->Unit)?=null,protectDismiss:Boolean=false,content:@Composable ColumnScope.()->Unit){val c=LocalBudget.current
 if(protectDismiss){ProtectedBudgetSheet(title,busy,error,close,scrollState,footer,content);return}
 key(title){com.jc.hub.ui.JcModalSheet(onDismissRequest=close,enabled=!busy,containerColor=c.panel){dismiss->
  Column(Modifier.fillMaxHeight(.93f).padding(horizontal=18.dp).padding(bottom=18.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),color=c.text,fontSize=22.sp,fontWeight=FontWeight.Bold);TextButton(onClick=dismiss,enabled=!busy){Text("Close")}}
   error?.let{Text(it,color=c.red)};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
   Column(Modifier.weight(1f).verticalScroll(scrollState).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content);footer?.invoke()
  }
 }
 }
}
