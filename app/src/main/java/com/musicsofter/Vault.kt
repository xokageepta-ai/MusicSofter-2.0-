package com.musicsofter
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
class Vault(context:Context){
 private val prefs=context.getSharedPreferences("vault",0)
 private val alias="music_softer_token"
 private fun key():SecretKey {
 val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 (ks.getKey(alias,null) as? SecretKey)?.let{return it}
 return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey()
 }
 fun save(s:String){val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());prefs.edit().putString("iv",Base64.encodeToString(c.iv,Base64.NO_WRAP)).putString("data",Base64.encodeToString(c.doFinal(s.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)).apply()}
 fun read():String?=try{val d=prefs.getString("data",null);val iv=prefs.getString("iv",null);if(d==null||iv==null)null else {val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));String(c.doFinal(Base64.decode(d,Base64.NO_WRAP)),Charsets.UTF_8)}}catch(e:Exception){null}
 fun clear(){prefs.edit().clear().apply()}
}