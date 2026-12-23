package com.jc.passwords

import android.content.Context
import android.os.Bundle
import java.util.UUID

internal class VaultHubWrites(private val c:Context){
 fun status()=Bundle().apply{putInt("protocol",1);putBoolean("can_add",true);putBoolean("can_update",false);putBoolean("can_delete",false);putBoolean("exists",VaultStore(c).exists)}
 fun add(extras:Bundle):Bundle{
  val master=requireNotNull(extras.getCharArray("master")){"Master password required"};val confirm=extras.getCharArray("confirm_master");val store=VaultStore(c)
  try{
   require(master.size in 8..256){"Enter your Vault master password"}
   val id=extras.getString("request").orEmpty();require(runCatching{UUID.fromString(id)}.isSuccess){"Invalid save request"}
   val login=Login(id=id,title=extras.getString("title").orEmpty().trim(),username=extras.getString("username").orEmpty(),password=extras.getString("password").orEmpty(),website=extras.getString("website").orEmpty(),notes=extras.getString("notes").orEmpty(),favourite=extras.getBoolean("favourite"))
   VaultContents(listOf(login)).validate()
   if(!store.exists){require(extras.getBoolean("create_new")&&confirm?.contentEquals(master)==true){"Confirm a master password to create your Vault"};store.create(master)}else store.unlock(master)
   store.addOnly(login);VaultShortcuts.publish(c,store.read());return Bundle().apply{putBoolean("saved",true);putString("id",id)}
  }finally{master.fill('\u0000');confirm?.fill('\u0000');extras.remove("master");extras.remove("confirm_master");store.lock()}
 }
}
