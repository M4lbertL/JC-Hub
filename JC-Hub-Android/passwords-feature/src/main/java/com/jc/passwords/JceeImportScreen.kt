package com.jc.passwords

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

@Composable internal fun JceeImportDialog(a:PasswordsActivity,current:VaultContents){
 var password by remember{mutableStateOf("")};var payload by remember{mutableStateOf<JceePayload?>(null)};var listIndex by remember{mutableIntStateOf(0)};var mapping by remember{mutableStateOf(JceeMapping())}
 var rows by remember{mutableStateOf<List<JceeDraft>>(emptyList())};var confirmed by remember{mutableStateOf(false)};var edit by remember{mutableStateOf<Int?>(null)};var mappingVisible by remember{mutableStateOf(false)}
 fun rebuild(index:Int,m:JceeMapping){val p=payload?:return;listIndex=index;mapping=m;rows=JceeImport.preview(p.lists[index],m,current.logins);confirmed=false}
 VaultSheet("Import from JCEE Pass",{payload=null;a.dismissJceeImport()}){
  if(payload==null){
   Text("Decrypt this export on your phone using its JCEE Pass master password. Your JC vault password can be different.")
   SecretField("JCEE Pass master password",password,{password=it})
   Button(onClick={
    val chars=password.toCharArray();val encrypted=a.jceeEncrypted?.copyOf()?:return@Button;password="";var result:JceePayload?=null
    a.perform(action={try{result=JceeImport.decrypt(encrypted,chars)}finally{chars.fill('\u0000');encrypted.fill(0)}},done={payload=result;val p=result?:return@perform;val m=JceeImport.mapping(p.lists.first().records);rebuild(0,m)})
   },enabled=!a.busy&&password.isNotEmpty()){Text(if(a.busy)"Decrypting…"else"Decrypt and preview")}
  }else{
   val p=requireNotNull(payload);val list=p.lists[listIndex];val valid=rows.count{it.issue.isEmpty()};val selected=rows.count{it.selected}
   Text("${rows.size} records · $valid recognised · ${rows.count{it.duplicate}} duplicates",style=MaterialTheme.typography.titleMedium)
   p.declaredCount?.let{count->if(count!=rows.size)Text("Export reports $count items. This list contains ${rows.size}; check the selected record list.")}
   if(p.lists.size>1)ImportChoice("Record list",listIndex.toString(),p.lists.mapIndexed{i,r->i.toString() to "${r.path} (${r.records.size})"}){key->val index=key.toInt();rebuild(index,JceeImport.mapping(p.lists[index].records))}
   TextButton(onClick={mappingVisible=!mappingVisible},enabled=!a.busy){Text(if(mappingVisible)"Hide field mapping"else"Review field mapping")}
   if(mappingVisible){
    val keys=listOf("" to "Not mapped")+list.records.flatMap{JceeImport.fields(it).keys}.distinct().sorted().map{it to it}
    Text("Changing the mapping rebuilds the preview and clears unsaved row edits.",style=MaterialTheme.typography.bodySmall)
    ImportChoice("Name",mapping.title,keys){rebuild(listIndex,mapping.copy(title=it))};ImportChoice("Username",mapping.username,keys){rebuild(listIndex,mapping.copy(username=it))};ImportChoice("Password field",mapping.password,keys){rebuild(listIndex,mapping.copy(password=it))};ImportChoice("Website",mapping.website,keys){rebuild(listIndex,mapping.copy(website=it))};ImportChoice("Folder",mapping.folder,keys){rebuild(listIndex,mapping.copy(folder=it))};ImportChoice("Notes",mapping.notes,keys){rebuild(listIndex,mapping.copy(notes=it))}
   }
   Text("Passwords stay masked. Original JCEE entry fields are retained inside the encrypted vault for backup compatibility.",style=MaterialTheme.typography.bodySmall)
   Row{TextButton(onClick={rows=rows.map{it.copy(selected=it.issue.isEmpty()&&!it.duplicate)};confirmed=false},enabled=!a.busy){Text("Select all new")};TextButton(onClick={rows=rows.map{it.copy(selected=false)};confirmed=false},enabled=!a.busy){Text("Deselect all")}}
   LazyColumn(Modifier.fillMaxWidth().heightIn(min=100.dp,max=LocalConfiguration.current.screenHeightDp.dp*.38f)){
    items(rows,key={it.index}){row->Column(Modifier.padding(vertical=8.dp)){
     Row{Checkbox(row.selected,{checked->rows=rows.map{if(it.index==row.index)it.copy(selected=checked)else it};confirmed=false},enabled=!a.busy&&row.issue.isEmpty());Column(Modifier.weight(1f)){Text(row.login.title.ifBlank{"Unnamed record ${row.index+1}"});Text(row.login.username,style=MaterialTheme.typography.bodySmall);Text("••••••••••••")}}
     if(row.issue.isNotEmpty())Text(row.issue,color=MaterialTheme.colorScheme.error)
     if(row.duplicate)Text("Matching login already saved — select only to keep another copy.",style=MaterialTheme.typography.bodySmall)
     TextButton(onClick={edit=row.index},enabled=!a.busy){Text("Review / edit")};HorizontalDivider()
    }}
   }
   Row{Checkbox(confirmed,{confirmed=it},enabled=!a.busy);Text("I reviewed the preview and will keep my original export.",Modifier.weight(1f).padding(top=10.dp))}
   Button(onClick={val snapshot=rows.toList();a.perform(action={a.vault.save(JceeImport.merge(a.vault.read(),snapshot))},done={payload=null;a.dismissJceeImport();a.message("$selected JCEE Pass logins imported")})},enabled=!a.busy&&confirmed&&selected>0,modifier=Modifier.fillMaxWidth()){Text("Import $selected selected logins")}
  }
  if(a.notice.isNotEmpty())Text(a.notice,style=MaterialTheme.typography.bodySmall)
 }
 edit?.let{index->rows.firstOrNull{it.index==index}?.let{row->LoginEditor(row.login,current.generator,dismiss={edit=null},busy=false,error="",save={login->rows=rows.map{if(it.index==index)it.copy(login=login,issue="",selected=true)else it};confirmed=false;edit=null},savedOptions={})}}
}
@Composable private fun ImportChoice(label:String,value:String,options:List<Pair<String,String>>,change:(String)->Unit){
 var expanded by remember{mutableStateOf(false)}
 Column{
  Text(label,style=MaterialTheme.typography.labelMedium)
  Box{
   OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){Text(options.firstOrNull{it.first==value}?.second?:"Not mapped")}
   DropdownMenu(expanded,{expanded=false}){
    options.forEach{(key,title)->DropdownMenuItem(text={Text(title)},onClick={expanded=false;change(key)})}
   }
  }
 }
}
