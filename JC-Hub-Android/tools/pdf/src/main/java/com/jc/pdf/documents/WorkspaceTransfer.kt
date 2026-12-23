package com.jc.pdf.documents

/** Provider-neutral Google Drive workflow: no OAuth, credentials, or background sync. */
object WorkspaceTransfer {
 const val DOCX="application/vnd.openxmlformats-officedocument.wordprocessingml.document"
 const val XLSX="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
 const val PPTX="application/vnd.openxmlformats-officedocument.presentationml.presentation"
 const val MAX_COPY=25_000_000
 fun nativeLink(name:String,mime:String):Boolean =
   name.substringAfterLast('.').lowercase(java.util.Locale.ROOT) in setOf("gdoc","gsheet","gslides") ||
   mime in setOf("application/vnd.google-apps.document","application/vnd.google-apps.spreadsheet","application/vnd.google-apps.presentation")
 fun copyName(name:String):String{
   val safe=name.replace(Regex("[\\\\/\\p{Cntrl}]"),"_").trim().take(150)
   return safe.takeUnless{it.isBlank()||it=="."||it==".."}?:"Document"
 }
 fun exportMime(name:String,provider:String):String {
   return when(name.substringAfterLast('.').lowercase(java.util.Locale.ROOT)){
    "docx"->DOCX;"xlsx"->XLSX;"pptx"->PPTX;"pdf"->"application/pdf";"csv"->"text/csv"
    else->provider.takeIf{it.contains('/')&&!it.contains('*')}?:"application/octet-stream"
   }
 }
}
