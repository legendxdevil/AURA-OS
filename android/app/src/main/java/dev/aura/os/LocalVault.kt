package dev.aura.os

import android.app.KeyguardManager
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/** A small, explicit user notebook. Both names and values are encrypted. */
class LocalVault(private val ctx: Context, voice: Boolean = false) {
    private val file = AtomicFile(File(ctx.noBackupFilesDir, if (voice) "aura-voice-v1" else "aura-notes-v1"))
    private val alias = if (voice) "dev.aura.os.voice.v1" else "dev.aura.os.notes.v1"
    private fun requireOpen() {
        check(ctx.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false)
    }
    private fun key(create: Boolean): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create)
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return generator.generateKey()
    }
    fun loadBytes(): ByteArray? {
        requireOpen()
        if (!file.baseFile.exists()) return null
        val bytes = file.readFully()
        check(bytes.size in 29..65536)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,bytes,0,12))
        val clear = cipher.doFinal(bytes,12,bytes.size-12)
        requireOpen()
        return clear
    }
    fun read(): Map<String,String> {
        val data = JSONObject(String(loadBytes() ?: return emptyMap(), Charsets.UTF_8))
        return data.keys().asSequence().associateWith { data.getString(it) }.toSortedMap()
    }
    fun change(name: String, value: String?): Map<String,String> {
        val k = requireNotNull(MemoryRule.key(name))
        val notes = read().toMutableMap()
        if (value == null) notes.remove(k)
        else {
            require(MemoryRule.canSave(notes.keys,k,value))
            notes[k] = value.trim()
        }
        if (notes.isEmpty()) {
            erase()
            return emptyMap()
        }
        saveBytes(JSONObject(notes).toString().toByteArray())
        return read()
    }
    fun saveBytes(clear: ByteArray) {
        requireOpen()
        require(clear.size in 1..65508)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key(true))
        check(cipher.iv.size == 12)
        val bytes = cipher.iv + cipher.doFinal(clear)
        requireOpen()
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
    fun erase() {
        requireOpen()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        file.delete()
        check(!file.baseFile.exists())
    }
}
