package com.jc.passwords

/** Installed application artwork only. No favicon request ever sends vault domains over a network. */
internal fun siteIconPackage(website:String):String? {
 val value=website.trim();if(value.isBlank())return null
 val host=runCatching{android.net.Uri.parse(if("://" in value)value else "https://$value").host?.lowercase()}.getOrNull()?:return null
 val sites=listOf("google.com" to "com.google.android.googlequicksearchbox","gmail.com" to "com.google.android.googlequicksearchbox","github.com" to "com.github.android","microsoft.com" to "com.microsoft.office.outlook","outlook.com" to "com.microsoft.office.outlook","amazon.com" to "com.amazon.mShop.android.shopping","amazon.ca" to "com.amazon.mShop.android.shopping","steampowered.com" to "com.valvesoftware.android.steam.community","steamcommunity.com" to "com.valvesoftware.android.steam.community","spotify.com" to "com.spotify.music","netflix.com" to "com.netflix.mediaclient","paypal.com" to "com.paypal.android.p2pmobile")
 return sites.firstOrNull{(domain,_)->host==domain||host.endsWith(".$domain")}?.second
}
