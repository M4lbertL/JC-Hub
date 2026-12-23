package com.jc.hub.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.launch

/** One motion/gesture policy for Hub and plugin forms. Removal follows the hide animation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun JcModalSheet(
 onDismissRequest:()->Unit,
 enabled:Boolean=true,
 secure:Boolean=false,
 containerColor:Color=MaterialTheme.colorScheme.surface,
 maxHeightFraction:Float=.93f,
 content:@Composable ColumnScope.(close:()->Unit)->Unit
){
 val canClose by rememberUpdatedState(enabled)
 val dismissed by rememberUpdatedState(onDismissRequest)
 var finished by remember{mutableStateOf(false)}
 var closing by remember{mutableStateOf(false)}
 val state=rememberModalBottomSheetState(skipPartiallyExpanded=true,confirmValueChange={it!=SheetValue.Hidden||canClose})
 val scope=rememberCoroutineScope()
 fun finish(){if(!finished&&canClose){finished=true;dismissed()}}
 val close:()->Unit={if(canClose&&!closing&&!finished){closing=true;scope.launch{try{state.hide();if(!state.isVisible)finish()}finally{closing=false}}}}
 ModalBottomSheet(
  onDismissRequest={finish()},sheetState=state,
  modifier=Modifier.heightIn(max=LocalConfiguration.current.screenHeightDp.dp*maxHeightFraction.coerceIn(.3f,.96f)),
  containerColor=containerColor,scrimColor=Color.Black.copy(alpha=.60f),
  properties=ModalBottomSheetProperties(securePolicy=if(secure)SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit,shouldDismissOnBackPress=enabled),
  dragHandle={Box(Modifier.fillMaxWidth().height(48.dp).semantics{contentDescription="Sheet drag handle"},contentAlignment=androidx.compose.ui.Alignment.Center){BottomSheetDefaults.DragHandle(modifier=Modifier.padding(0.dp))}},
 ){content(close)}
}
