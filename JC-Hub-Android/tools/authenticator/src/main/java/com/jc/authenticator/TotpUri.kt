package com.jc.authenticator

import android.net.Uri
import java.util.UUID

internal fun parseTotpUri(value:String):Token {
    require(value.length in 1..4096){"Unsupported setup code"}
    val u=Uri.parse(value)
    require(u.scheme=="otpauth"&&u.host=="totp"){"Only standard TOTP setup codes are supported"}
    val label=u.path.orEmpty().trimStart('/')
    val secret=u.getQueryParameter("secret")?:error("Missing setup secret")
    return Token(UUID.randomUUID().toString(),u.getQueryParameter("issuer")?:label.substringBefore(':',""),label.substringAfter(':'),secret,
        (u.getQueryParameter("algorithm")?:"SHA1").uppercase(java.util.Locale.ROOT),
        u.getQueryParameter("digits")?.toInt()?:6,u.getQueryParameter("period")?.toInt()?:30).validate()
}
