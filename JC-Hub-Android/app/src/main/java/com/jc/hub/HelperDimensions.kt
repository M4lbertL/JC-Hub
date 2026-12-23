package com.jc.hub
/** Shared continuous sizing for native overlay and Compose preview. */
internal object HelperDimensions {
 fun button(options:ScrollOptions)=options.helperDp
 fun padding(options:ScrollOptions)=(options.helperDp/10).coerceAtLeast(2)
 fun inset(options:ScrollOptions)=(options.helperDp/10).coerceAtLeast(2)
 fun bubble(options:ScrollOptions)=options.helperDp
}
