package com.jc.budget

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import java.time.*
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun BDateField(label:String,value:String,onChange:(String)->Unit){
 var open by remember{mutableStateOf(false)}
 BField(label,value,onChange)
 TextButton(onClick={open=true},modifier=Modifier.semantics{contentDescription="Choose $label"}){Text("Choose date")}
 if(open){
  val initial=runCatching{LocalDate.parse(value)}.getOrElse{LocalDate.now()}
  val picker=rememberDatePickerState(initialSelectedDateMillis=initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),yearRange=1..9999)
  DatePickerDialog(onDismissRequest={open=false},confirmButton={TextButton(onClick={picker.selectedDateMillis?.let{onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())};open=false},enabled=picker.selectedDateMillis!=null){Text("Use date")}},dismissButton={TextButton(onClick={open=false}){Text("Cancel date")}}){DatePicker(picker,title={Text(label,Modifier.padding(start=20.dp,top=12.dp))})}
 }
}
