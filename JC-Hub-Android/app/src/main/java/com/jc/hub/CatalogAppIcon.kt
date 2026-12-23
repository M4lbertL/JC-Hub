package com.jc.hub

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import com.jc.hub.ui.*

/** The same branded assets are declared in the optional apps' Android manifests. Never recolor app identities. */
internal fun catalogIconResource(id:String):Int?=when(id){
 "authenticator"->com.jc.hub.ui.R.drawable.app_authenticator; "pdf"->com.jc.hub.ui.R.drawable.app_pdf;
 "hub"->com.jc.hub.ui.R.drawable.jc_logo;
 "passwords"->com.jc.hub.ui.R.drawable.app_passwords;"notes"->com.jc.hub.ui.R.drawable.app_notes;"tasks"->com.jc.hub.ui.R.drawable.app_tasks;"budget"->com.jc.hub.ui.R.drawable.app_budget;"autoscroll"->com.jc.hub.ui.R.drawable.app_autoscroll;"pocketpipes"->com.jc.hub.ui.R.drawable.app_pocketpipes;else->null
}
@Composable internal fun CatalogAppIcon(id:String,size:Dp=40.dp){
 val resource=catalogIconResource(id)
 if(resource!=null)Image(painterResource(resource),"${(optionalCatalog+gameCatalog).firstOrNull{it.id==id}?.title?:id} app icon",Modifier.size(size))
 else ProfessionalIcon(ProSymbol.GAME,size,MaterialTheme.colorScheme.onSurfaceVariant)
}
