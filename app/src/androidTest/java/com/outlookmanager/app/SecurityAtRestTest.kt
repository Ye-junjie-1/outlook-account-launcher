package com.outlookmanager.app

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.outlookmanager.app.data.AddAccountResult
import com.outlookmanager.app.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore

/** 验证敏感数据静态保护：邮箱在数据库中为 Keystore 加密密文，且 Keystore 中存在对应密钥。 */
@RunWith(AndroidJUnit4::class)
class SecurityAtRestTest {

    @Test
    fun emailIsEncryptedInDatabase_andKeystoreKeyExists() {
        val app = testApp()
        resetAppData(app)
        val email = "secret.mail@outlook.com"
        val result = runBlocking { app.repository.addAccount("EncTest", email, "安全") }
        assertTrue("添加账号失败：$result", result is AddAccountResult.Success)

        // 1) 数据库列是 v1: 前缀的密文，且不含明文
        val db = AppDatabase.getInstance(app).openHelper.readableDatabase
        var cipher = ""
        db.query("SELECT emailCipher FROM accounts WHERE name = ?", arrayOf("EncTest")).use { c ->
            assertTrue("应能查到 EncTest 行", c.moveToFirst())
            cipher = c.getString(0)
        }
        Log.i(TAG, "emailCipher prefix=${cipher.take(3)}, length=${cipher.length}")
        assertTrue("密文应以 v1: 开头", cipher.startsWith("v1:"))
        assertFalse("密文不应包含邮箱片段", cipher.contains("secret.mail"))
        assertFalse("密文不应包含 @", cipher.contains("@"))

        // 2) 数据库文件（含 -wal / -shm）的原始字节里找不到明文邮箱
        val dbFile: File = app.getDatabasePath("outlook_manager.db")
        assertTrue("数据库文件应存在", dbFile.exists())
        listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm")).filter { it.exists() }.forEach { f ->
            val raw = String(f.readBytes(), Charsets.ISO_8859_1)
            assertFalse("文件 ${f.name} 中出现了明文邮箱", raw.contains("secret.mail"))
            assertFalse("文件 ${f.name} 中出现了明文邮箱 @outlook.com", raw.contains("@outlook.com"))
        }

        // 3) Keystore 中存在 AES 密钥别名
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertTrue("AndroidKeyStore 中应存在 outlook_manager_account_vault_v1", keyStore.containsAlias("outlook_manager_account_vault_v1"))
    }

    companion object {
        private const val TAG = "SecurityAtRestTest"
    }
}