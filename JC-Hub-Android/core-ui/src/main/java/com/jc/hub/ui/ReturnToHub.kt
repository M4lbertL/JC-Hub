package com.jc.hub.ui

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

fun returnToHub(context:Context){context.startActivity(pluginHubIntent().putExtra("hub_home",true));(context as? Activity)?.finish()}
@Composable fun ReturnToHubButton(enabled:Boolean=true,beforeReturn:()->Unit={}){val c=LocalContext.current;TextButton(onClick={beforeReturn();returnToHub(c)},enabled=enabled,modifier=Modifier.semantics{contentDescription="Return to JC Hub"}){ProfessionalIcon(ProSymbol.HOME,18.dp);Spacer(Modifier.width(6.dp));Text("JC Hub")}}
@Composable fun HubPluginFrame(content:@Composable BoxScope.()->Unit){Column(Modifier.fillMaxSize()){ReturnToHubButton();Box(Modifier.weight(1f).fillMaxWidth(),content=content)}}
