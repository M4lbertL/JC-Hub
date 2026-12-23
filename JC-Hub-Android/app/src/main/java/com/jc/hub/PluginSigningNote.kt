package com.jc.hub

import android.content.Context
import com.jc.hub.data.Entry
import com.jc.hub.data.HubStore
import com.jc.hub.ui.Plugins

/** User-requested development signing reference. Never contains a vault master password. */
internal object PluginSigningNote {
    const val ID = "jc-plugin-signing-reference-v1"
    fun ensure(context: Context, store: HubStore) {
        val prefs = context.getSharedPreferences("reference-notes", Context.MODE_PRIVATE)
        if (prefs.getBoolean(ID, false)) return
        val body = """
            JC Hub Android — plugin signing reference

            These plugins do not have individual sign-in keys. Hub access uses Android signature permissions and the matching signing certificate.

            Development keystore: signing/preview-debug.keystore in the complete JC Hub source package.
            Key alias: androiddebugkey
            Keystore password: android
            Key password: android
            Certificate SHA-256: c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0

            All packages below share that signing key:
            JC Hub: com.jc.hub.preview
            ${Plugins.all.joinToString("\n            ") { "${it.id}: ${it.packageName}" }}

            Budget standalone and plugin editions use the same com.jc.tools.budget package and certificate; install one edition at a time.

            Keep the original keystore file with the source backup. This note, its passwords and the certificate fingerprint cannot recreate a lost private signing key. The key above is the existing development key, not a production Play signing key.

            Passwords tool: its vault master password is chosen by you. It is separate from APK signing and is not recorded here. Biometric unlock does not reveal that password.

            Future chats can inspect this note if you export/share it or provide access to the device. They cannot automatically read private phone Notes data.
        """.trimIndent()
        store.importEntries(listOf(Entry(ID, "notes", "JC Hub — plugin signing keys and access", body, 0, false, System.currentTimeMillis())))
        check(prefs.edit().putBoolean(ID, true).commit())
    }
}
